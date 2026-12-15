package com.clearpay.app.domain.statement

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.clearpay.app.data.db.TransactionEntity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Unified on-device document & statement processor handling single or multi-file uploads:
 * CSV/TSV, OFX/QFX, TXT/HTML/ICS, multi-page PDFs (text stream + PdfRenderer ML Kit OCR),
 * and JPG/PNG/WEBP/HEIC screenshots & photos via multi-pass ML Kit Text Recognition.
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

            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                warnings.add("Could not read $name.")
                continue
            }

            val isPdf = isPdfFile(lower, mime, bytes)
            val isExplicitImage = isImageFile(lower, mime, bytes)
            val isStructuredText = !isPdf && !isExplicitImage && (
                lower.endsWith(".csv") || lower.endsWith(".tsv") || lower.endsWith(".txt") ||
                    lower.endsWith(".ofx") || lower.endsWith(".qfx") || lower.endsWith(".html") ||
                    lower.endsWith(".htm") || mime.startsWith("text/") ||
                    mime.contains("csv") || mime.contains("ofx") || looksLikeText(bytes)
                )

            when {
                isPdf -> {
                    lastFormat = StatementFormat.PDF
                    val fastRows = BankStatementParser.parseBytes(name, bytes, existingTransactions)
                        .getOrNull()?.entries.orEmpty()
                    val ocrRows = if (fastRows.size < 3) ocrPdfPages(context, uri) else emptyList()
                    val chosen = when {
                        ocrRows.size > fastRows.size -> ocrRows
                        fastRows.isNotEmpty() -> fastRows
                        else -> ocrRows
                    }
                    allEntries.addAll(chosen)
                    if (chosen.isEmpty()) {
                        warnings.add("No transaction rows recognized in PDF $name.")
                    }
                }
                isExplicitImage || !isStructuredText -> {
                    val bmp = decodeScaledBitmap(bytes, maxDim = 2400)
                    if (bmp != null) {
                        lastFormat = StatementFormat.IMAGE_OCR
                        try {
                            val pass1 = runMlKitOcr(bmp)
                            var parsed = BankStatementParser.parseOcrFragments(pass1)
                            if (parsed.isEmpty()) {
                                val enhanced = buildHighContrastGrayBitmap(bmp, invert = isMostlyDark(bmp))
                                try {
                                    val pass2 = runMlKitOcr(enhanced)
                                    val parsed2 = BankStatementParser.parseOcrFragments(pass2)
                                    if (parsed2.isNotEmpty()) parsed = parsed2
                                } finally {
                                    enhanced.recycle()
                                }
                            }
                            allEntries.addAll(parsed)
                            if (parsed.isEmpty()) {
                                warnings.add("No transaction amounts recognized in $name. Try cropping closely around the transaction rows.")
                            }
                        } finally {
                            bmp.recycle()
                        }
                    } else {
                        val parsed = BankStatementParser.parseBytes(name, bytes, existingTransactions)
                        if (parsed.isSuccess) {
                            val r = parsed.getOrThrow()
                            lastFormat = r.format
                            allEntries.addAll(r.entries)
                            r.warningMessage?.let { warnings.add(it) }
                        } else {
                            warnings.add("Unsupported or unreadable file: $name.")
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
     * Extracts coordinate-aware OCR fragments (from images or rendered PDF pages) plus plain-text
     * files/streams so schedule, paystub, and receipt scanners handle arbitrary user uploads.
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
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) continue

            val isPdf = isPdfFile(lower, mime, bytes)
            val isImage = isImageFile(lower, mime, bytes)

            when {
                isPdf -> {
                    val pageFrags = extractPdfPageFragments(context, uri)
                    val pdfText = BankStatementParser.extractTextFromPdfBytes(bytes)
                    val textFrags = pdfText.split("\n")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .mapIndexed { idx, line ->
                            OcrFragment(line, 0f, idx * 24f, 600f, idx * 24f + 18f)
                        }
                    val chosen = if (pageFrags.size >= textFrags.size) pageFrags else textFrags
                    if (chosen.isNotEmpty()) docs.add(name to chosen)
                }
                isImage -> {
                    val bmp = decodeScaledBitmap(bytes, maxDim = 2400)
                    if (bmp != null) {
                        try {
                            val frags = runMlKitOcrRobust(bmp)
                            docs.add(name to frags)
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
                else -> {
                    // Try bitmap decode first in case of extensionless/mis-typed image, else decode as text
                    val bmp = if (!looksLikeText(bytes)) decodeScaledBitmap(bytes, maxDim = 2400) else null
                    if (bmp != null) {
                        try {
                            val frags = runMlKitOcrRobust(bmp)
                            docs.add(name to frags)
                        } finally {
                            bmp.recycle()
                        }
                    } else {
                        val text = BankStatementParser.decodeTextBytes(bytes)
                        val fake = text.replace("\r\n", "\n").replace("\r", "\n")
                            .split("\n")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .mapIndexed { idx, line ->
                                OcrFragment(line, 0f, idx * 24f, 600f, idx * 24f + 18f)
                            }
                        if (fake.isNotEmpty()) docs.add(name to fake)
                    }
                }
            }
        }
        return Result.success(docs)
    }

    private suspend fun runMlKitOcrRobust(bitmap: Bitmap): List<OcrFragment> {
        val pass1 = runMlKitOcr(bitmap)
        if (pass1.size >= 4) return pass1
        val enhanced = buildHighContrastGrayBitmap(bitmap, invert = isMostlyDark(bitmap))
        return try {
            val pass2 = runMlKitOcr(enhanced)
            if (pass2.size > pass1.size) pass2 else pass1
        } finally {
            enhanced.recycle()
        }
    }

    private suspend fun extractPdfPageFragments(context: Context, uri: Uri): List<OcrFragment> {
        val out = mutableListOf<OcrFragment>()
        var pageYOffset = 0f
        renderPdfPages(context, uri) { bmp, height ->
            val frags = runMlKitOcrRobust(bmp).map {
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
            out.addAll(BankStatementParser.parseOcrFragments(runMlKitOcrRobust(bmp)))
        }
        return out
    }

    private suspend fun renderPdfPages(
        context: Context,
        uri: Uri,
        onPageRendered: suspend (bitmap: Bitmap, height: Int) -> Unit
    ) {
        val pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull() ?: return
        pfd.use { fd ->
            val renderer = runCatching { PdfRenderer(fd) }.getOrNull() ?: return
            renderer.use { pdf ->
                val maxPages = minOf(pdf.pageCount, 20)
                for (pageIdx in 0 until maxPages) {
                    val page = pdf.openPage(pageIdx)
                    val scale = 2.4f
                    val w = (page.width * scale).roundToInt().coerceIn(900, 2400)
                    val h = (page.height * scale).roundToInt().coerceIn(1100, 3400)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val largest = max(w, h)
                    if (largest > maxDim) {
                        val ratio = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            max(1, (w * ratio).roundToInt()),
                            max(1, (h * ratio).roundToInt())
                        )
                    } else if (largest in 200..900) {
                        val scale = 1.6f
                        decoder.setTargetSize(
                            (w * scale).roundToInt(),
                            (h * scale).roundToInt()
                        )
                    }
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        var sample = 1
        val largest = max(opts.outWidth, opts.outHeight)
        while (largest / sample > maxDim) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return raw
        }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated != raw) raw.recycle()
        return rotated
    }

    private fun isMostlyDark(bmp: Bitmap): Boolean {
        var darkCount = 0
        var samples = 0
        val stepX = max(1, bmp.width / 16)
        val stepY = max(1, bmp.height / 16)
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                val lum = (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
                if (lum < 110) darkCount++
                samples++
                x += stepX
            }
            y += stepY
        }
        return samples > 0 && darkCount > samples * 0.55
    }

    private fun buildHighContrastGrayBitmap(src: Bitmap, invert: Boolean): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val c = 1.45f
        val t = (1f - c) * 128f
        val matrix = if (invert) {
            ColorMatrix(
                floatArrayOf(
                    -0.30f * c, -0.59f * c, -0.11f * c, 0f, 255f * c + t,
                    -0.30f * c, -0.59f * c, -0.11f * c, 0f, 255f * c + t,
                    -0.30f * c, -0.59f * c, -0.11f * c, 0f, 255f * c + t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        } else {
            ColorMatrix(
                floatArrayOf(
                    0.30f * c, 0.59f * c, 0.11f * c, 0f, t,
                    0.30f * c, 0.59f * c, 0.11f * c, 0f, t,
                    0.30f * c, 0.59f * c, 0.11f * c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun isPdfFile(lowerName: String, mime: String, bytes: ByteArray): Boolean {
        if (mime == "application/pdf" || lowerName.endsWith(".pdf")) return true
        if (bytes.size >= 4 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) return true
        return false
    }

    private fun isImageFile(lowerName: String, mime: String, bytes: ByteArray): Boolean {
        if (mime.startsWith("image/")) return true
        if (listOf(".jpg", ".jpeg", ".png", ".webp", ".heic", ".heif", ".bmp", ".gif", ".tif", ".tiff")
                .any { lowerName.endsWith(it) }
        ) return true
        if (bytes.size >= 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            // JPEG
            if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
            // PNG
            if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
            // GIF
            if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return true
            // BMP
            if (b0 == 0x42 && b1 == 0x4D) return true
        }
        if (bytes.size >= 12) {
            val sig = String(bytes, 4, 8, Charset.forName("US-ASCII"))
            if (sig.startsWith("ftyp")) return true // HEIC/HEIF/AVIF
            val riff = String(bytes, 0, 4, Charset.forName("US-ASCII"))
            val webp = String(bytes, 8, 4, Charset.forName("US-ASCII"))
            if (riff == "RIFF" && webp == "WEBP") return true
        }
        return false
    }

    private fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if ((b0 == 0xFF && b1 == 0xFE) || (b0 == 0xFE && b1 == 0xFF)) return true // UTF-16 BOM
        }
        val sampleSize = minOf(bytes.size, 512)
        var controlCount = 0
        for (i in 0 until sampleSize) {
            val c = bytes[i].toInt() and 0xFF
            if (c == 0) return false
            if (c < 0x09 || (c in 0x0E..0x1F && c != 0x1B)) controlCount++
        }
        return controlCount <= sampleSize * 0.05
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        var name = "upload"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx)
                }
            }
        }
        return name
    }
}
