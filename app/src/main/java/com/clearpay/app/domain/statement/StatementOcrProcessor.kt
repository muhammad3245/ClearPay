package com.clearpay.app.domain.statement

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.clearpay.app.data.db.TransactionEntity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Unified on-device statement processor handling single or multi-file uploads:
 * CSV/TSV, OFX/QFX, multi-page PDFs (text stream + PdfRenderer ML Kit OCR),
 * and JPG/PNG/WEBP screenshots via ML Kit Text Recognition.
 */
object StatementOcrProcessor {

    suspend fun processUris(
        context: Context,
        uris: List<Uri>,
        existingTransactions: List<TransactionEntity>
    ): Result<StatementParseResult> {
        if (uris.isEmpty()) return Result.failure(IllegalArgumentException("No files selected."))
        val allEntries = mutableListOf<ParsedStatementEntry>()
        val fileNames = mutableListOf<String>()
        var lastFormat = StatementFormat.CSV
        val warnings = mutableListOf<String>()

        for (uri in uris) {
            val name = queryDisplayName(context, uri)
            fileNames.add(name)
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val lower = name.lowercase()

            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null || bytes.isEmpty()) {
                warnings.add("Could not read $name.")
                continue
            }

            val isImage = mime.startsWith("image/") ||
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp")

            val isPdf = mime == "application/pdf" || lower.endsWith(".pdf") ||
                (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                    bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())

            when {
                isImage -> {
                    lastFormat = StatementFormat.IMAGE_OCR
                    val bmp = decodeScaledBitmap(bytes, maxDim = 2200)
                    if (bmp != null) {
                        val fragments = runMlKitOcr(bmp)
                        bmp.recycle()
                        val parsed = BankStatementParser.parseOcrFragments(fragments)
                        allEntries.addAll(parsed)
                        if (parsed.isEmpty()) warnings.add("No date + amount rows recognized in $name.")
                    } else {
                        warnings.add("Could not decode image $name.")
                    }
                }
                isPdf -> {
                    lastFormat = StatementFormat.PDF
                    val fastParse = BankStatementParser.parseBytes(name, bytes, existingTransactions)
                    val fastRows = fastParse.getOrNull()?.entries.orEmpty()
                    if (fastRows.isNotEmpty()) {
                        allEntries.addAll(fastRows)
                    } else {
                        val ocrRows = ocrPdfPages(context, uri)
                        allEntries.addAll(ocrRows)
                        if (ocrRows.isEmpty()) {
                            warnings.add("No transaction lines detected on PDF pages of $name.")
                        }
                    }
                }
                else -> {
                    val parsed = BankStatementParser.parseBytes(name, bytes, existingTransactions)
                    if (parsed.isSuccess) {
                        val r = parsed.getOrThrow()
                        lastFormat = r.format
                        allEntries.addAll(r.entries)
                        r.warningMessage?.let { warnings.add(it) }
                    } else {
                        warnings.add(parsed.exceptionOrNull()?.message ?: "Failed to parse $name.")
                    }
                }
            }
        }

        val uniqueEntries = allEntries.distinctBy { it.importHash }
        val combinedName = if (fileNames.size == 1) fileNames.first() else "${fileNames.size} files (${fileNames.first()}...)"
        val warn = warnings.takeIf { it.isNotEmpty() }?.joinToString(" ")
        return Result.success(
            BankStatementParser.finalizeResult(
                fileName = combinedName,
                format = lastFormat,
                rawRows = uniqueEntries,
                existingTransactions = existingTransactions,
                warning = warn
            )
        )
    }

    /**
     * Extracts coordinate-aware OCR fragments (from images or rendered PDF pages) plus optional
     * plain-text PDF streams so schedule, paystub, and receipt scanners share one clean pipeline.
     */
    suspend fun extractFragmentsFromUris(
        context: Context,
        uris: List<Uri>
    ): Result<List<Pair<String, List<OcrFragment>>>> {
        if (uris.isEmpty()) return Result.failure(IllegalArgumentException("No files selected."))
        val docs = mutableListOf<Pair<String, List<OcrFragment>>>()
        for (uri in uris) {
            val name = queryDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val lower = name.lowercase()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null || bytes.isEmpty()) continue

            val isImage = mime.startsWith("image/") ||
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp")
            val isPdf = mime == "application/pdf" || lower.endsWith(".pdf") ||
                (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
                    bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())

            when {
                isImage -> {
                    val bmp = decodeScaledBitmap(bytes, maxDim = 2200)
                    if (bmp != null) {
                        val frags = runMlKitOcr(bmp)
                        bmp.recycle()
                        docs.add(name to frags)
                    }
                }
                isPdf -> {
                    val pageFrags = extractPdfPageFragments(context, uri)
                    if (pageFrags.isNotEmpty()) {
                        docs.add(name to pageFrags)
                    } else {
                        val pdfText = BankStatementParser.extractTextFromPdfBytes(bytes)
                        val fake = pdfText.split("\n")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .mapIndexed { idx, line ->
                                OcrFragment(line, 0f, idx * 24f, 600f, idx * 24f + 18f)
                            }
                        if (fake.isNotEmpty()) docs.add(name to fake)
                    }
                }
                else -> {
                    val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                    val fake = text.split("\n")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .mapIndexed { idx, line ->
                            OcrFragment(line, 0f, idx * 24f, 600f, idx * 24f + 18f)
                        }
                    if (fake.isNotEmpty()) docs.add(name to fake)
                }
            }
        }
        return Result.success(docs)
    }

    private suspend fun extractPdfPageFragments(context: Context, uri: Uri): List<OcrFragment> {
        val out = mutableListOf<OcrFragment>()
        var pageYOffset = 0f
        renderPdfPages(context, uri) { bmp, height ->
            val frags = runMlKitOcr(bmp).map {
                it.copy(top = it.top + pageYOffset, bottom = it.bottom + pageYOffset)
            }
            out.addAll(frags)
            pageYOffset += height + 100f
        }
        return out
    }

    private suspend fun ocrPdfPages(context: Context, uri: Uri): List<ParsedStatementEntry> {
        val out = mutableListOf<ParsedStatementEntry>()
        renderPdfPages(context, uri) { bmp, _ ->
            out.addAll(BankStatementParser.parseOcrFragments(runMlKitOcr(bmp)))
        }
        return out
    }

    private suspend fun renderPdfPages(
        context: Context,
        uri: Uri,
        onPageRendered: suspend (bitmap: Bitmap, height: Int) -> Unit
    ) {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return
        pfd.use { fd ->
            val renderer = PdfRenderer(fd)
            renderer.use { pdf ->
                val maxPages = minOf(pdf.pageCount, 15)
                for (pageIdx in 0 until maxPages) {
                    val page = pdf.openPage(pageIdx)
                    val scale = 2.2f
                    val w = (page.width * scale).roundToInt().coerceIn(800, 2400)
                    val h = (page.height * scale).roundToInt().coerceIn(1000, 3400)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    try {
                        onPageRendered(bmp, h)
                    } finally {
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private suspend fun runMlKitOcr(bitmap: Bitmap): List<OcrFragment> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val input = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(input).await()
        val fragments = mutableListOf<OcrFragment>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                fragments.add(
                    OcrFragment(
                        text = line.text,
                        left = box.left.toFloat(),
                        top = box.top.toFloat(),
                        right = box.right.toFloat(),
                        bottom = box.bottom.toFloat()
                    )
                )
            }
        }
        return fragments
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        val largest = max(opts.outWidth, opts.outHeight)
        while (largest / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        var name = "statement"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
        return name
    }
}
