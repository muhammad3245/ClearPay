package com.clearpay.app.domain.statement

import com.clearpay.app.data.db.TransactionType
import java.time.LocalDate
import java.util.Locale

data class ParsedReceiptResult(
    val merchant: String,
    val totalAmount: Double?,
    val dateIso: String,
    val category: String,
    val paymentMethod: String,
    val confidenceNote: String
)

/**
 * On-device store/food receipt OCR extractor for pre-filling expenses in Activity.
 */
object ReceiptOcrParser {

    private val amountRegex = Regex("""\$?\s*([\d,]+\.\d{2})""")
    private val skipMerchantNoise = listOf(
        "receipt", "welcome", "store #", "store#", "order", "invoice", "gst", "hst", "pst",
        "subtotal", "sub-total", "total", "change", "cashier", "terminal", "approved", "thank you"
    )

    fun parseOcrFragments(fragments: List<OcrFragment>): ParsedReceiptResult {
        val rows = BankStatementParser.reconstructOcrRows(fragments)
        val lines = rows.map { row -> row.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        // 1. Merchant name: first meaningful header line without digits/phone/noise
        val merchant = lines.take(6).firstOrNull { line ->
            val lower = line.lowercase(Locale.ROOT)
            val letters = line.count { it.isLetter() }
            letters >= 3 &&
                skipMerchantNoise.none { lower.contains(it) } &&
                !Regex("""\d{3}[-.\s]\d{3}[-.\s]\d{4}""").containsMatchIn(line)
        }?.take(42) ?: "Receipt Purchase"

        // 2. Date: first valid date found anywhere on receipt, else today
        var resolvedDate: LocalDate? = null
        for (line in lines) {
            val found = BankStatementParser.findLeadingOrEmbeddedDate(line)?.first
            if (found != null) {
                resolvedDate = found
                break
            }
        }
        val dateIso = (resolvedDate ?: LocalDate.now()).toString()

        // 3. Total amount: prefer explicit TOTAL / AMOUNT DUE / CARD TENDER line over SUBTOTAL/TAX
        var explicitTotal: Double? = null
        var largestAmount: Double? = null
        for (line in lines) {
            val lower = line.lowercase(Locale.ROOT)
            val vals = amountRegex.findAll(line).mapNotNull {
                BankStatementParser.parseMoney(it.groupValues[1])?.takeIf { v -> v in 0.01..25000.0 }
            }.toList()
            if (vals.isEmpty()) continue
            val maxOnLine = vals.max()
            if (largestAmount == null || maxOnLine > largestAmount) largestAmount = maxOnLine

            val isTotalLine = (lower.contains("total") && !lower.contains("subtotal") && !lower.contains("sub-total")) ||
                lower.contains("amount due") || lower.contains("balance due") ||
                lower.contains("visa") || lower.contains("mastercard") || lower.contains("debit")
            if (isTotalLine) {
                explicitTotal = maxOnLine
            }
        }
        val total = explicitTotal ?: largestAmount

        // 4. Payment method & category inference
        val joinedLower = lines.joinToString(" ").lowercase(Locale.ROOT)
        val method = when {
            joinedLower.contains("interac") || joinedLower.contains("debit") -> "Debit card"
            joinedLower.contains("cash") && !joinedLower.contains("cashback") -> "Cash"
            else -> "Debit card"
        }
        val category = BankStatementParser.inferCategory(merchant, TransactionType.EXPENSE)

        val note = if (total != null) {
            "Scanned $merchant · $${String.format("%.2f", total)} on $dateIso"
        } else {
            "Scanned merchant $merchant; enter total manually if blurry."
        }
        return ParsedReceiptResult(
            merchant = merchant,
            totalAmount = total,
            dateIso = dateIso,
            category = category,
            paymentMethod = method,
            confidenceNote = note
        )
    }
}
