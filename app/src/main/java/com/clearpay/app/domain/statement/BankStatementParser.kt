package com.clearpay.app.domain.statement

import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.Inflater
import kotlin.math.abs

enum class StatementFormat(val label: String) {
    CSV("CSV / Spreadsheet"),
    OFX_QFX("OFX / QFX Bank File"),
    PDF("PDF Bank Statement"),
    IMAGE_OCR("Image / Screenshot OCR")
}

data class OcrFragment(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerY: Float get() = (top + bottom) / 2f
    val centerX: Float get() = (left + right) / 2f
    val height: Float get() = (bottom - top).coerceAtLeast(10f)
}

data class ParsedStatementEntry(
    val tempId: String,
    val dateIso: String,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val paymentMethod: String,
    val importHash: String,
    val isDuplicate: Boolean = false,
    val selected: Boolean = !isDuplicate
)

data class StatementParseResult(
    val fileName: String,
    val format: StatementFormat,
    val entries: List<ParsedStatementEntry>,
    val totalIncoming: Double,
    val totalOutgoing: Double,
    val duplicateCount: Int,
    val warningMessage: String? = null
)

/**
 * 100% on-device bank statement parser supporting CSV/TSV (TD, RBC, BMO, Scotiabank, CIBC,
 * Wealthsimple, Tangerine, Simplii), OFX/QFX, PDF text streams, and coordinate-clustered OCR rows
 * from JPG/PNG screenshots and rendered PDF pages.
 */
object BankStatementParser {

    fun decodeTextBytes(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE).removePrefix("\uFEFF")
            }
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE).removePrefix("\uFEFF")
            }
        }
        return bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
    }

    fun parseBytes(
        fileName: String,
        bytes: ByteArray,
        existingTransactions: List<TransactionEntity>
    ): Result<StatementParseResult> {
        val lowerName = fileName.lowercase(Locale.ROOT)
        val isPdf = lowerName.endsWith(".pdf") ||
            (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())

        val rawText = if (!isPdf) decodeTextBytes(bytes) else ""
        val isOfx = !isPdf && (
            lowerName.endsWith(".ofx") || lowerName.endsWith(".qfx") ||
                rawText.contains("<STMTTRN>", ignoreCase = true)
            )
        val isHtml = !isPdf && !isOfx && (
            lowerName.endsWith(".html") || lowerName.endsWith(".htm") ||
                rawText.contains("<html", ignoreCase = true) || rawText.contains("<tr", ignoreCase = true)
            )

        val format: StatementFormat
        val rawRows: List<ParsedStatementEntry>
        var warning: String? = null

        when {
            isPdf -> {
                format = StatementFormat.PDF
                val extracted = extractTextFromPdfBytes(bytes)
                rawRows = if (extracted.isNotBlank()) parseStatementTextLines(extracted) else emptyList()
                if (rawRows.isEmpty()) {
                    return Result.failure(IllegalArgumentException("PDF requires visual OCR rendering."))
                }
            }
            isOfx -> {
                format = StatementFormat.OFX_QFX
                rawRows = parseOfxContent(rawText)
            }
            isHtml -> {
                format = StatementFormat.CSV
                val stripped = rawText
                    .replace(Regex("</t[dh]>", RegexOption.IGNORE_CASE), " | ")
                    .replace(Regex("</tr>|<br\\s*/?>|</p>|</div>|</li>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace("&amp;", "&")
                    .replace("&nbsp;", " ")
                val csvRows = parseCsvContent(stripped)
                rawRows = if (csvRows.isNotEmpty()) csvRows else parseStatementTextLines(stripped)
            }
            else -> {
                format = StatementFormat.CSV
                val csvRows = parseCsvContent(rawText)
                rawRows = if (csvRows.isNotEmpty()) csvRows else parseStatementTextLines(rawText)
                if (rawRows.isEmpty()) {
                    warning = "No valid transaction rows found in $fileName."
                }
            }
        }

        return Result.success(finalizeResult(fileName, format, rawRows, existingTransactions, warning))
    }

    fun finalizeResult(
        fileName: String,
        format: StatementFormat,
        rawRows: List<ParsedStatementEntry>,
        existingTransactions: List<TransactionEntity>,
        warning: String? = null
    ): StatementParseResult {
        val existingHashes = existingTransactions.mapNotNull { it.importHash }.toSet()
        val existingFingerprints = existingTransactions.map {
            computeFingerprint(it.dateIso, it.amount, it.type, it.title)
        }.toSet()

        val deduped = rawRows.mapIndexed { index, entry ->
            val dup = entry.importHash in existingHashes || entry.importHash in existingFingerprints
            entry.copy(
                tempId = "${index}_${entry.importHash.take(8)}",
                isDuplicate = dup,
                selected = !dup
            )
        }

        val incoming = CanadianPayrollEngine.round2(
            deduped.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        )
        val outgoing = CanadianPayrollEngine.round2(
            deduped.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        )
        val dupCount = deduped.count { it.isDuplicate }

        return StatementParseResult(
            fileName = fileName,
            format = format,
            entries = deduped,
            totalIncoming = incoming,
            totalOutgoing = outgoing,
            duplicateCount = dupCount,
            warningMessage = warning
        )
    }

    fun parseCsvContent(text: String): List<ParsedStatementEntry> {
        val cleanText = text.removePrefix("\uFEFF")
        val lines = cleanText.replace("\r\n", "\n").replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        // Find delimiter from the densest line in the first 15 rows (skipping preamble lines)
        val sampleLine = lines.take(15).maxByOrNull { l ->
            maxOf(l.count { it == ',' }, l.count { it == '\t' }, l.count { it == ';' }, l.count { it == '|' })
        } ?: lines.first()
        val delimiter = detectDelimiter(sampleLine)
        val rows = lines.map { splitDelimitedLine(it, delimiter) }

        // Scan first 25 rows for a true table header row
        var headerRowIdx = -1
        var dateIdx = -1
        val descIndices = mutableListOf<Int>()
        var debitIdx = -1
        var creditIdx = -1
        var amountIdx = -1
        var typeIdx = -1

        for (rIdx in 0 until minOf(25, rows.size)) {
            val colsLower = rows[rIdx].map { it.removePrefix("\uFEFF").lowercase(Locale.ROOT).trim() }
            val dIdx = colsLower.indexOfFirst {
                it == "date" || it == "transaction date" || it == "trans date" || it == "trans. date" ||
                    it == "posted date" || it == "posting date" || it == "post_date" ||
                    it == "posting_date" || it == "transaction_date" || it == "date posted" ||
                    it == "value date" || it == "booking date" || it == "created at" ||
                    it == "effective date" || it == "time" || it == "timestamp"
            }
            val amtIdx = colsLower.indexOfFirst {
                it == "amount" || it == "cad$" || it == "usd$" || it == "cad" || it == "usd" ||
                    it.contains("amount") || it == "value" || it == "net" || it == "total"
            }
            val debIdx = colsLower.indexOfFirst {
                it.contains("debit") || it.contains("withdraw") || it.contains("outflow") ||
                    it.contains("spent") || it.contains("paid out") || it == "money out" || it == "dr"
            }
            val credIdx = colsLower.indexOfFirst {
                it.contains("credit") || it.contains("deposit") || it.contains("inflow") ||
                    it.contains("paid in") || it == "money in" || it == "cr"
            }
            if (dIdx >= 0 && (amtIdx >= 0 || debIdx >= 0 || credIdx >= 0 || colsLower.size >= 3)) {
                headerRowIdx = rIdx
                dateIdx = dIdx
                debitIdx = debIdx
                creditIdx = credIdx
                amountIdx = amtIdx
                typeIdx = colsLower.indexOfFirst {
                    it == "type" || it.contains("transaction type") || it == "dr/cr"
                }
                colsLower.forEachIndexed { cIdx, col ->
                    if (col.contains("desc") || col.contains("merchant") || col.contains("payee") ||
                        col.contains("memo") || col.contains("detail") || col.contains("counterparty") ||
                        col == "name" || col == "transaction" || col == "narrative"
                    ) {
                        descIndices.add(cIdx)
                    }
                }
                break
            }
        }

        val hasHeader = headerRowIdx >= 0
        val dataRows = if (hasHeader) rows.drop(headerRowIdx + 1) else rows

        val out = mutableListOf<ParsedStatementEntry>()
        for (cols in dataRows) {
            if (cols.size < 2) continue

            val dateStr = if (dateIdx in cols.indices) cols[dateIdx] else cols[0]
            val parsedDate = parseFlexibleDate(dateStr) ?: continue

            val desc = when {
                descIndices.isNotEmpty() -> descIndices.mapNotNull { cols.getOrNull(it)?.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · ")
                cols.size >= 2 -> cols[1]
                else -> "Bank Transaction"
            }.trim().ifBlank { "Bank Transaction" }

            var amount = 0.0
            var txType: TransactionType? = null

            if (debitIdx >= 0 || creditIdx >= 0) {
                val debitVal = if (debitIdx in cols.indices) parseMoney(cols[debitIdx]) else null
                val creditVal = if (creditIdx in cols.indices) parseMoney(cols[creditIdx]) else null
                when {
                    creditVal != null && abs(creditVal) > 0.0 -> {
                        amount = abs(creditVal)
                        txType = TransactionType.INCOME
                    }
                    debitVal != null && abs(debitVal) > 0.0 -> {
                        amount = abs(debitVal)
                        txType = TransactionType.EXPENSE
                    }
                }
            } else if (amountIdx in cols.indices) {
                val signed = parseMoney(cols[amountIdx])
                if (signed != null && abs(signed) > 0.0) {
                    val typeHint = if (typeIdx in cols.indices) cols[typeIdx].lowercase(Locale.ROOT) else ""
                    txType = classifyTypeFromHintAndSign(typeHint, desc, signed)
                    amount = abs(signed)
                }
            } else if (!hasHeader) {
                // Headerless Canadian bank CSV (Date, Description, Debit, Credit[, Balance]) or (Date, Description, SignedAmount)
                if (cols.size >= 4) {
                    val debitVal = parseMoney(cols[2])
                    val creditVal = parseMoney(cols[3])
                    when {
                        creditVal != null && abs(creditVal) > 0.0 -> {
                            amount = abs(creditVal)
                            txType = TransactionType.INCOME
                        }
                        debitVal != null && abs(debitVal) > 0.0 -> {
                            amount = abs(debitVal)
                            txType = TransactionType.EXPENSE
                        }
                    }
                }
                if (txType == null && cols.size >= 3) {
                    val signed = parseMoney(cols[2])
                    if (signed != null && abs(signed) > 0.0) {
                        amount = abs(signed)
                        txType = if (signed < 0) TransactionType.EXPENSE else TransactionType.INCOME
                    }
                }
            }

            if (txType == null || amount <= 0.0) continue
            out.add(buildEntry(parsedDate.toString(), desc, amount, txType))
        }
        return out
    }

    private fun classifyTypeFromHintAndSign(typeHint: String, desc: String, signed: Double): TransactionType {
        if (signed < 0) return TransactionType.EXPENSE
        return when {
            typeHint.contains("debit") || typeHint == "dr" || typeHint.contains("spend") ||
                typeHint.contains("purchase") || typeHint.contains("withdraw") ||
                typeHint.contains("e_transfer_out") || typeHint.contains("out") ||
                typeHint.contains("fee") -> TransactionType.EXPENSE
            typeHint.contains("credit") || typeHint == "cr" || typeHint.contains("deposit") ||
                typeHint.contains("e_transfer_in") || typeHint.contains("interest") ||
                typeHint.contains("payroll") || typeHint.contains("refund") -> TransactionType.INCOME
            desc.contains("payroll", true) || desc.contains("direct dep", true) -> TransactionType.INCOME
            else -> TransactionType.INCOME
        }
    }

    fun parseOfxContent(text: String): List<ParsedStatementEntry> {
        val blockRegex = Regex("<STMTTRN>(.*?)</STMTTRN>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val matches = blockRegex.findAll(text).toList()
        val chunks = if (matches.isNotEmpty()) {
            matches.map { it.groupValues[1] }
        } else {
            text.split(Regex("<STMTTRN>", RegexOption.IGNORE_CASE)).drop(1)
        }

        val out = mutableListOf<ParsedStatementEntry>()
        for (chunk in chunks) {
            val dtRaw = extractOfxTag(chunk, "DTPOSTED") ?: continue
            val dateDigits = dtRaw.take(8)
            val date = parseFlexibleDate(dateDigits) ?: continue
            val amtRaw = extractOfxTag(chunk, "TRNAMT")?.let { parseMoney(it) } ?: continue
            if (abs(amtRaw) <= 0.0) continue

            val name = extractOfxTag(chunk, "NAME").orEmpty()
            val memo = extractOfxTag(chunk, "MEMO").orEmpty()
            val title = listOf(name, memo).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                .ifBlank { "Bank Transaction" }
            val trnType = extractOfxTag(chunk, "TRNTYPE")?.uppercase(Locale.ROOT).orEmpty()
            val type = when {
                amtRaw < 0 -> TransactionType.EXPENSE
                trnType in setOf("DEBIT", "POS", "ATM", "FEE", "PAYMENT", "CHECK") -> TransactionType.EXPENSE
                else -> TransactionType.INCOME
            }
            out.add(buildEntry(date.toString(), title, abs(amtRaw), type))
        }
        return out
    }

    private fun extractOfxTag(chunk: String, tag: String): String? {
        val regex = Regex("<$tag>([^<\\r\\n]+)", RegexOption.IGNORE_CASE)
        return regex.find(chunk)?.groupValues?.get(1)?.trim()
    }

    /**
     * Reconstructs aligned horizontal rows from bounding-box OCR fragments so Left-Date,
     * Middle-Description, and Right-Amount columns stay properly paired.
     */
    fun reconstructOcrRows(fragments: List<OcrFragment>): List<List<OcrFragment>> {
        if (fragments.isEmpty()) return emptyList()
        val sortedByY = fragments.sortedBy { it.centerY }
        val rows = mutableListOf<MutableList<OcrFragment>>()

        for (frag in sortedByY) {
            val lastRow = rows.lastOrNull()
            if (lastRow == null) {
                rows.add(mutableListOf(frag))
            } else {
                val avgY = lastRow.map { it.centerY }.average().toFloat()
                val avgH = lastRow.map { it.height }.average().toFloat()
                val tol = maxOf(14f, avgH * 0.65f)
                if (abs(frag.centerY - avgY) <= tol) {
                    lastRow.add(frag)
                } else {
                    rows.add(mutableListOf(frag))
                }
            }
        }
        return rows.map { it.sortedBy { f -> f.left } }
    }

    private val ocrAmountRegex = Regex(
        """(?<![A-Za-z0-9])([+-]?\s?\(?(?:CA|US)?\$\s?[+-]?[\d,]+(?:\.\d{2})?\)?-?|[+-]?\(?[\d,]+\.\d{2}\)?-?)(?:\s*(CR|DR|CAD|USD))?(?![A-Za-z0-9])""",
        RegexOption.IGNORE_CASE
    )

    private val ocrUiNoise = setOf(
        "activity", "transactions", "transaction", "recent", "recent activity", "all",
        "search", "filter", "see all", "view all", "export", "statement", "home",
        "shifts", "budgets", "goals", "transfer", "send", "request", "deposit",
        "clearpay", "safe to spend", "in goals", "next paycheque"
    )

    /**
     * Parses coordinate-clustered OCR rows, using column header X-positions (Debit vs Credit)
     * when present, supporting stacked mobile bank app cards (2-3 line cards),
     * and falling back cleanly when a cropped screenshot has no visible date headers.
     */
    fun parseOcrFragments(fragments: List<OcrFragment>): List<ParsedStatementEntry> {
        val clusteredRows = reconstructOcrRows(fragments)
        var debitColX: Float? = null
        var creditColX: Float? = null

        for (row in clusteredRows.take(25)) {
            for (frag in row) {
                val lower = frag.text.lowercase(Locale.ROOT)
                if (lower.contains("debit") || lower.contains("withdraw") || lower.contains("out")) {
                    if (debitColX == null) debitColX = frag.centerX
                }
                if (lower.contains("credit") || lower.contains("deposit") || lower == "in") {
                    if (creditColX == null) creditColX = frag.centerX
                }
            }
        }

        val rowData = clusteredRows.map { row ->
            val joined = row.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim()
            val lastMoneyFrag = row.lastOrNull { parseMoney(it.text) != null || extractAmounts(it.text).isNotEmpty() }
            Triple(joined, lastMoneyFrag?.centerX, row)
        }

        val datedOut = mutableListOf<ParsedStatementEntry>()
        val undatedOut = mutableListOf<ParsedStatementEntry>()
        var sectionDate: LocalDate? = null
        var pendingDescLine: String? = null
        var pendingDateFromDesc: LocalDate? = null

        for (i in rowData.indices) {
            val (trimmed, amtX, _) = rowData[i]
            if (trimmed.isBlank()) continue

            // Ignore obvious phone status bar / time / battery percentages
            if (Regex("""^\d{1,2}:\d{2}(?:\s*[AP]M)?$""", RegexOption.IGNORE_CASE).matches(trimmed) ||
                Regex("""^\d{1,3}%$""").matches(trimmed)
            ) {
                continue
            }

            // Skip header / balance summary lines
            val lower = trimmed.lowercase(Locale.ROOT)
            if (lower.contains("opening balance") || lower.contains("closing balance") ||
                lower.contains("previous balance") || lower.contains("ending balance") ||
                lower.contains("available balance") || lower.contains("current balance") ||
                lower.contains("statement balance") || lower.contains("total balance") ||
                lower.contains("unified bank & wallet balance") ||
                lower.contains("total deposits") || lower.contains("total withdrawals") ||
                lower.contains("credit limit") || lower.contains("minimum payment") ||
                lower.startsWith("page ") || lower.contains("account number")
            ) {
                pendingDescLine = null
                pendingDateFromDesc = null
                continue
            }

            // Check if this line is a standalone section date header (e.g., "December 8, 2026", "Today", "Yesterday")
            val amtMatches = ocrAmountRegex.findAll(trimmed).toList()
            val standaloneDate = parseSectionDateHeader(trimmed)
            if (standaloneDate != null && amtMatches.isEmpty()) {
                sectionDate = standaloneDate
                pendingDescLine = null
                pendingDateFromDesc = null
                continue
            }

            if (amtMatches.isEmpty()) {
                // Save meaningful non-noise line (or date+merchant line) in case the amount sits on the very next row
                val embeddedDate = findLeadingOrEmbeddedDate(trimmed)
                val cleanCandidate = (if (embeddedDate != null) trimmed.removeRange(embeddedDate.second) else trimmed)
                    .replace(Regex("^[\\-–|•·]+|[\\-–|•·]+$"), "").trim()
                if (cleanCandidate.length in 2..60 && cleanCandidate.any { it.isLetter() } &&
                    cleanCandidate.lowercase(Locale.ROOT) !in ocrUiNoise
                ) {
                    pendingDescLine = cleanCandidate
                    pendingDateFromDesc = embeddedDate?.first
                }
                continue
            }

            // If there are two amounts at the end (e.g. Transaction Amount + Running Balance), take the transaction amount
            val chosenMatch = if (amtMatches.size >= 2) amtMatches[amtMatches.size - 2] else amtMatches.last()
            val rawAmtToken = chosenMatch.groupValues[1]
            val crDr = chosenMatch.groupValues[2].uppercase(Locale.ROOT)
            val parsedMoney = parseMoney(rawAmtToken) ?: continue
            if (abs(parsedMoney) <= 0.0 || abs(parsedMoney) >= 500_000.0) continue

            // Find date on this line, previous line, immediate next line, or section header
            val dateOnLine = findLeadingOrEmbeddedDate(trimmed)
            val dateNextLine = if (dateOnLine == null && i + 1 < rowData.size && extractAmounts(rowData[i + 1].first).isEmpty()) {
                findLeadingOrEmbeddedDate(rowData[i + 1].first)
            } else null

            val resolvedDate = dateOnLine?.first ?: pendingDateFromDesc ?: dateNextLine?.first ?: sectionDate

            var desc = trimmed
            if (dateOnLine != null) {
                desc = desc.removeRange(dateOnLine.second).trim()
            }
            val amtStartInDesc = desc.indexOf(chosenMatch.value)
            if (amtStartInDesc >= 0) {
                desc = desc.substring(0, amtStartInDesc).trim()
            }
            desc = desc.replace(Regex("^[\\-–|•·]+|[\\-–|•·]+$"), "").trim()
            if (desc.isBlank() || desc.length < 2) {
                desc = pendingDescLine ?: "Bank Transaction"
            }
            pendingDescLine = null
            pendingDateFromDesc = null

            val txType = determineOcrTransactionType(
                rawToken = rawAmtToken,
                crDr = crDr,
                parsedMoney = parsedMoney,
                desc = desc,
                amountX = amtX,
                debitColX = debitColX,
                creditColX = creditColX
            )

            if (resolvedDate != null) {
                datedOut.add(buildEntry(resolvedDate.toString(), desc, abs(parsedMoney), txType))
            } else {
                undatedOut.add(buildEntry(LocalDate.now().toString(), desc, abs(parsedMoney), txType))
            }
        }
        return if (datedOut.isNotEmpty()) datedOut else undatedOut
    }

    fun parseStatementTextLines(text: String): List<ParsedStatementEntry> {
        val fakeFragments = text.replace("\r\n", "\n").replace("\r", "\n").split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, line ->
                OcrFragment(line, left = 0f, top = idx * 24f, right = 500f, bottom = idx * 24f + 18f)
            }
        return parseOcrFragments(fakeFragments)
    }

    private fun determineOcrTransactionType(
        rawToken: String,
        crDr: String,
        parsedMoney: Double,
        desc: String,
        amountX: Float?,
        debitColX: Float?,
        creditColX: Float?
    ): TransactionType {
        if (parsedMoney < 0 || rawToken.endsWith("-") || (rawToken.startsWith("(") && rawToken.endsWith(")")) || crDr == "DR") {
            return TransactionType.EXPENSE
        }
        if (rawToken.contains("+") || crDr == "CR") {
            return TransactionType.INCOME
        }
        if (amountX != null && debitColX != null && creditColX != null) {
            val distDebit = abs(amountX - debitColX)
            val distCredit = abs(amountX - creditColX)
            if (distCredit + 15f < distDebit) return TransactionType.INCOME
            if (distDebit + 15f < distCredit) return TransactionType.EXPENSE
        }
        val d = desc.lowercase(Locale.ROOT)
        return when {
            d.contains("payroll") || d.contains("direct dep") || d.contains("deposit") ||
                d.contains("e-transfer received") || d.contains("received") || d.contains("refund") ||
                d.contains("interest paid") || d.contains("paycheque") || d.contains("salary") -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
    }

    private fun extractAmounts(line: String): List<String> {
        return ocrAmountRegex.findAll(line).map { it.value }.toList()
    }

    private fun parseSectionDateHeader(line: String): LocalDate? {
        val clean = line.trim().lowercase(Locale.ROOT)
        return when (clean) {
            "today" -> LocalDate.now()
            "yesterday" -> LocalDate.now().minusDays(1)
            else -> parseFlexibleDate(line)
        }
    }

    internal fun findLeadingOrEmbeddedDate(line: String): Pair<LocalDate, IntRange>? {
        val patterns = listOf(
            Regex("\\b\\d{4}[-./]\\d{1,2}[-./]\\d{1,2}\\b"),
            Regex("\\b\\d{1,2}[-./]\\d{1,2}[-./]\\d{2,4}\\b"),
            Regex("\\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s*'?\\d{2,4})?\\b", RegexOption.IGNORE_CASE),
            Regex("\\b\\d{1,2}(?:st|nd|rd|th)?[\\s-]+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?(?:[\\s,]+'?\\d{2,4})?\\b", RegexOption.IGNORE_CASE)
        )
        for (rgx in patterns) {
            val m = rgx.find(line) ?: continue
            val parsed = parseFlexibleDate(m.value)
            if (parsed != null) return parsed to m.range
        }
        return null
    }

    /**
     * Lightweight pure-Kotlin PDF text stream extractor (handles uncompressed & FlateDecode streams).
     */
    fun extractTextFromPdfBytes(bytes: ByteArray): String {
        val rawLatin = String(bytes, Charsets.ISO_8859_1)
        val sb = StringBuilder()

        val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", RegexOption.DOT_MATCHES_ALL)
        for (m in streamRegex.findAll(rawLatin)) {
            val startIdx = m.groups[1]!!.range.first
            val endIdx = m.groups[1]!!.range.last + 1
            val slice = bytes.copyOfRange(startIdx, endIdx)
            val decoded = inflateSafely(slice) ?: slice
            val content = String(decoded, Charsets.ISO_8859_1)
            extractPdfOperators(content, sb)
        }

        if (sb.isBlank()) {
            extractPdfOperators(rawLatin, sb)
        }
        return sb.toString()
    }

    private fun inflateSafely(data: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                out.write(buf, 0, count)
            }
            inflater.end()
            out.toByteArray()
        }.getOrNull()
    }

    private fun extractPdfOperators(content: String, out: StringBuilder) {
        val tjRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val parenInArray = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")

        for (line in content.split("\n")) {
            var added = false
            for (m in tjRegex.findAll(line)) {
                out.append(unescapePdfString(m.groupValues[1])).append(' ')
                added = true
            }
            for (m in tjArrayRegex.findAll(line)) {
                for (inner in parenInArray.findAll(m.groupValues[1])) {
                    out.append(unescapePdfString(inner.groupValues[1]))
                    added = true
                }
                out.append(' ')
            }
            if (added) out.append('\n')
        }
    }

    private fun unescapePdfString(s: String): String =
        s.replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")
            .replace("\\n", " ")
            .replace("\\r", " ")

    private fun buildEntry(
        dateIso: String,
        rawTitle: String,
        amount: Double,
        type: TransactionType
    ): ParsedStatementEntry {
        val title = rawTitle.replace(Regex("\\s+"), " ").trim()
        val cleanAmount = CanadianPayrollEngine.round2(amount)
        val category = inferCategory(title, type)
        val method = inferPaymentMethod(title)
        val hash = computeFingerprint(dateIso, cleanAmount, type, title)
        return ParsedStatementEntry(
            tempId = hash.take(10),
            dateIso = dateIso,
            title = title,
            amount = cleanAmount,
            type = type,
            category = category,
            paymentMethod = method,
            importHash = hash
        )
    }

    fun inferCategory(title: String, type: TransactionType): String {
        val t = title.lowercase(Locale.ROOT)
        if (type == TransactionType.INCOME) {
            return when {
                t.contains("payroll") || t.contains("mcdonald") || t.contains("salary") ||
                    t.contains("wages") || t.contains("paycheque") || t.contains("direct dep") -> "Paycheque"
                t.contains("refund") || t.contains("rebate") -> "Refund"
                t.contains("bonus") -> "Bonus"
                else -> "Other"
            }
        }
        return when {
            t.contains("tim hortons") || t.contains("starbucks") || t.contains("mcdonald") ||
                t.contains("subway") || t.contains("pizza") || t.contains("coffee") ||
                t.contains("grocery") || t.contains("safeway") || t.contains("sobeys") ||
                t.contains("superstore") || t.contains("restaurant") || t.contains("cafe") ||
                t.contains("skip") || t.contains("doordash") || t.contains("ubereats") -> "Food"
            t.contains("transit") || t.contains("uber") || t.contains("lyft") ||
                t.contains("petro") || t.contains("shell") || t.contains("esso") ||
                t.contains("bus") || t.contains("presto") || t.contains("parking") -> "Transportation"
            t.contains("apple") || t.contains("spotify") || t.contains("netflix") ||
                t.contains("youtube") || t.contains("disney") || t.contains("prime") ||
                t.contains("subscription") || t.contains("icloud") -> "Subscriptions"
            t.contains("amazon") || t.contains("walmart") || t.contains("best buy") ||
                t.contains("shoppers") || t.contains("nike") || t.contains("indigo") -> "Shopping"
            t.contains("cineplex") || t.contains("steam") || t.contains("playstation") ||
                t.contains("xbox") || t.contains("nintendo") || t.contains("movie") -> "Entertainment"
            else -> "Other"
        }
    }

    fun inferPaymentMethod(title: String): String {
        val t = title.lowercase(Locale.ROOT)
        return when {
            t.contains("e-transfer") || t.contains("etransfer") || t.contains("interac") -> "Interac e-Transfer"
            t.contains("pos") || t.contains("debit") || t.contains("visa debit") -> "Debit card"
            t.contains("atm") || t.contains("cash") -> "Cash"
            else -> "Bank transfer"
        }
    }

    fun computeFingerprint(
        dateIso: String,
        amount: Double,
        type: TransactionType,
        title: String
    ): String {
        val normTitle = title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        val payload = "$dateIso|${String.format(Locale.US, "%.2f", amount)}|${type.name}|$normTitle"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun toTransactionEntity(entry: ParsedStatementEntry): TransactionEntity {
        return TransactionEntity(
            title = entry.title,
            amount = entry.amount,
            type = entry.type,
            category = entry.category,
            paymentMethod = entry.paymentMethod,
            dateIso = entry.dateIso,
            status = TransactionStatus.COMPLETED,
            notes = "Imported from bank statement",
            isDemo = false,
            importHash = entry.importHash
        )
    }

    private fun detectDelimiter(headerLine: String): Char {
        val commas = headerLine.count { it == ',' }
        val tabs = headerLine.count { it == '\t' }
        val semis = headerLine.count { it == ';' }
        val pipes = headerLine.count { it == '|' }
        return when {
            tabs >= commas && tabs >= semis && tabs >= pipes && tabs > 0 -> '\t'
            pipes >= commas && pipes >= semis && pipes > 0 -> '|'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun splitDelimitedLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        result.add(cur.toString().trim())
        return result
    }

    fun parseMoney(raw: String): Double? {
        var s = raw.trim()
        if (s.isBlank()) return null
        val isParenNeg = s.startsWith("(") && s.endsWith(")")
        val isTrailNeg = s.endsWith("-")
        val hasMinus = isParenNeg || isTrailNeg || s.contains("-")
        val hasPlus = s.contains("+")
        s = s.removePrefix("(").removeSuffix(")")
            .removeSuffix("-")
            .replace("CA$", "", ignoreCase = true)
            .replace("US$", "", ignoreCase = true)
            .replace("CAD", "", ignoreCase = true)
            .replace("USD", "", ignoreCase = true)
            .replace("CR", "", ignoreCase = true)
            .replace("DR", "", ignoreCase = true)
            .replace("$", "")
            .replace("+", "")
            .replace("-", "")
            .replace(" ", "")
        // Handle decimal comma like "12,40" when there's no '.'
        if (!s.contains(".") && Regex("""^\d+,\d{2}$""").matches(s)) {
            s = s.replace(",", ".")
        } else {
            s = s.replace(",", "")
        }
        val v = s.toDoubleOrNull() ?: return null
        return when {
            hasMinus -> -abs(v)
            hasPlus -> abs(v)
            else -> v
        }
    }

    fun parseFlexibleDate(raw: String): LocalDate? {
        var cleaned = raw.removePrefix("\uFEFF").trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return null
        // Strip leading weekday prefixes like "Mon, " or "Thursday "
        cleaned = cleaned.replace(
            Regex("""^(?:Mon|Tue|Tues|Wed|Thu|Thur|Thurs|Fri|Sat|Sun|Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)[,.]?\s+""", RegexOption.IGNORE_CASE),
            ""
        )
        // Strip trailing times/timezones like "12/14/2026 09:30 AM", "2026-12-14T16:00:00Z", "Dec 14, 2026 at 4:15 PM"
        cleaned = cleaned
            .replace(Regex("""[T\s]+(?:at\s+)?\d{1,2}:\d{2}(?::\d{2})?(?:\s*[AP]M)?(?:\s*[-+Z]\S*)?$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(\d{1,2})(?:st|nd|rd|th)\b""", RegexOption.IGNORE_CASE), "$1")
            .replace(".", " ")
            .replace(Regex("\\bSept\\b", RegexOption.IGNORE_CASE), "Sep")
            .replace(Regex("'(\\d{2})\\b"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
        // Restore dots for yyyy.MM.dd / dd.MM.yyyy if numeric dot date
        val rawDot = raw.trim().replace(Regex("""[T\s].*$"""), "")
        if (Regex("""^\d{1,4}\.\d{1,2}\.\d{1,4}$""").matches(rawDot)) {
            cleaned = rawDot.replace('.', '-')
        }

        val patterns = listOf(
            "yyyy-MM-dd",
            "yyyy-M-d",
            "yyyy/MM/dd",
            "yyyy/M/d",
            "MM/dd/yyyy",
            "M/d/yyyy",
            "dd/MM/yyyy",
            "d/M/yyyy",
            "MM-dd-yyyy",
            "dd-MM-yyyy",
            "M-d-yyyy",
            "d-M-yyyy",
            "MM/dd/yy",
            "M/d/yy",
            "dd/MM/yy",
            "d/M/yy",
            "dd-MMM-yyyy",
            "d-MMM-yyyy",
            "dd-MMM-yy",
            "d-MMM-yy",
            "MMM d, yyyy",
            "MMM dd, yyyy",
            "MMMM d, yyyy",
            "MMM d yyyy",
            "MMM d yy",
            "MMMM d yyyy",
            "dd MMM yyyy",
            "d MMM yyyy",
            "d MMM yy",
            "yyyyMMdd"
        )
        for (p in patterns) {
            val parsed = runCatching {
                LocalDate.parse(cleaned, DateTimeFormatter.ofPattern(p, Locale.ENGLISH))
            }.getOrNull()
            if (parsed != null) return parsed
        }
        val noYearPatterns = listOf("MMM d", "MMM dd", "MMMM d", "MMMM dd", "d MMM", "dd MMM", "d-MMM", "MMM-d")
        val year = LocalDate.now().year
        for (p in noYearPatterns) {
            val parsed = runCatching {
                LocalDate.parse("$cleaned $year", DateTimeFormatter.ofPattern("$p yyyy", Locale.ENGLISH))
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
