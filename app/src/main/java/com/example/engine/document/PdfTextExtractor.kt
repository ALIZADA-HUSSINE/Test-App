package com.example.engine.document

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.core.ExamForgeLogger
import com.example.core.LanguageUtils
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.zip.Inflater

data class ExtractedPage(
    val pageNumber: Int,
    val rawText: String,
    val isScannedSuspect: Boolean,
)

data class PdfExtractionResult(
    val pages: List<ExtractedPage>,
    val totalPages: Int,
    val extractedCharCount: Int,
    val isLikelyScanned: Boolean,
    val engineNotes: String,
)

/**
 * Fully offline pure-Kotlin PDF text extraction engine paired with Android's
 * native PdfRenderer for visual page inspection. Handles /FlateDecode streams,
 * BT/ET text blocks, Tj/TJ operators, UTF-16BE hex strings, and basic /ToUnicode CMaps.
 */
object PdfTextExtractor {

    fun extractFromBytes(bytes: ByteArray): PdfExtractionResult {
        if (bytes.isEmpty()) {
            return PdfExtractionResult(emptyList(), 0, 0, true, "Empty PDF file.")
        }
        val latin = String(bytes, Charsets.ISO_8859_1)
        val cMap = parseToUnicodeCMaps(bytes, latin)
        val streamRegex = Regex("""stream\r?\n""")
        val extractedStreams = mutableListOf<String>()

        var searchPos = 0
        while (searchPos < latin.length) {
            val match = streamRegex.find(latin, searchPos) ?: break
            val streamStart = match.range.last + 1
            val endIdx = latin.indexOf("endstream", streamStart)
            if (endIdx == -1) break
            var streamEnd = endIdx
            if (streamEnd > streamStart && bytes[streamEnd - 1] == '\n'.code.toByte()) streamEnd--
            if (streamEnd > streamStart && bytes[streamEnd - 1] == '\r'.code.toByte()) streamEnd--

            val headerWindow = latin.substring((match.range.first - 320).coerceAtLeast(0), match.range.first)
            val isFlate = headerWindow.contains("/FlateDecode")
            val isImage = headerWindow.contains("/Subtype /Image") || headerWindow.contains("/Subtype/Image")

            if (!isImage && streamEnd > streamStart) {
                val rawSlice = bytes.copyOfRange(streamStart, streamEnd)
                val decodedBytes = if (isFlate) inflateSafely(rawSlice) ?: rawSlice else rawSlice
                val contentStr = String(decodedBytes, Charsets.ISO_8859_1)
                if (contentStr.contains("BT") && contentStr.contains("ET")) {
                    val pageText = parseTextObjects(contentStr, cMap)
                    if (pageText.isNotBlank()) {
                        extractedStreams.add(LanguageUtils.normalizeText(pageText))
                    }
                }
            }
            searchPos = endIdx + 9
        }

        val pages = if (extractedStreams.isNotEmpty()) {
            extractedStreams.mapIndexed { idx, txt ->
                ExtractedPage(
                    pageNumber = idx + 1,
                    rawText = txt,
                    isScannedSuspect = txt.length < 25,
                )
            }
        } else {
            // Fallback for PDFs saved with uncompressed plain Unicode runs
            val fallbackPageCount = Regex("""/Type\s*/Page\b(?!s)""").findAll(latin).count().coerceAtLeast(1)
            (1..fallbackPageCount).map { ExtractedPage(it, "", true) }
        }

        val totalChars = pages.sumOf { it.rawText.length }
        val isScanned = totalChars < 40
        ExamForgeLogger.log("PdfTextExtractor", "Parsed ${pages.size} pages, $totalChars chars, scanned=$isScanned")

        return PdfExtractionResult(
            pages = pages,
            totalPages = pages.size,
            extractedCharCount = totalChars,
            isLikelyScanned = isScanned,
            engineNotes = if (isScanned) {
                "Detected image-only or heavily encoded PDF ($totalChars chars). Use OCR Preprocessing or paste verified transcript text."
            } else {
                "Extracted ${pages.size} text stream(s), $totalChars normalized characters offline."
            },
        )
    }

    private fun parseToUnicodeCMaps(bytes: ByteArray, latin: String): Map<Int, String> {
        val map = mutableMapOf<Int, String>()
        val streamRegex = Regex("""stream\r?\n""")
        var pos = 0
        while (pos < latin.length) {
            val match = streamRegex.find(latin, pos) ?: break
            val start = match.range.last + 1
            val end = latin.indexOf("endstream", start)
            if (end == -1) break
            var trimmedEnd = end
            if (trimmedEnd > start && bytes[trimmedEnd - 1] == '\n'.code.toByte()) trimmedEnd--
            if (trimmedEnd > start && bytes[trimmedEnd - 1] == '\r'.code.toByte()) trimmedEnd--
            val header = latin.substring((match.range.first - 240).coerceAtLeast(0), match.range.first)
            val slice = bytes.copyOfRange(start, trimmedEnd)
            val data = if (header.contains("/FlateDecode")) inflateSafely(slice) else slice
            if (data != null) {
                val text = String(data, Charsets.ISO_8859_1)
                if (text.contains("beginbfchar") || text.contains("beginbfrange")) {
                    Regex("""<([0-9A-Fa-f]{2,4})>\s*<([0-9A-Fa-f]{2,8})>""").findAll(text).forEach { m ->
                        val src = m.groupValues[1].toIntOrNull(16)
                        val dst = decodeHexToUnicode(m.groupValues[2])
                        if (src != null && dst.isNotEmpty()) map[src] = dst
                    }
                    Regex("""<([0-9A-Fa-f]{2,4})>\s*<([0-9A-Fa-f]{2,4})>\s*<([0-9A-Fa-f]{2,8})>""")
                        .findAll(text).forEach { m ->
                            val startCode = m.groupValues[1].toIntOrNull(16) ?: return@forEach
                            val endCode = m.groupValues[2].toIntOrNull(16) ?: return@forEach
                            val baseCode = m.groupValues[3].toIntOrNull(16) ?: return@forEach
                            if (endCode >= startCode && endCode - startCode <= 256) {
                                for (i in 0..(endCode - startCode)) {
                                    map[startCode + i] = String(Character.toChars(baseCode + i))
                                }
                            }
                        }
                }
            }
            pos = end + 9
        }
        return map
    }

    private fun parseTextObjects(stream: String, cMap: Map<Int, String>): String {
        val out = StringBuilder()
        val btRegex = Regex("""BT\b(.*?)ET\b""", RegexOption.DOT_MATCHES_ALL)
        btRegex.findAll(stream).forEach { blockMatch ->
            val block = blockMatch.groupValues[1]
            // Literal strings before Tj / ' / "
            var i = 0
            while (i < block.length) {
                when (block[i]) {
                    '(' -> {
                        val (str, nextIdx) = readLiteralString(block, i)
                        val lookahead = block.substring(nextIdx, (nextIdx + 12).coerceAtMost(block.length))
                        if (lookahead.contains("Tj") || lookahead.contains("'") || lookahead.contains("\"") || out.isNotEmpty()) {
                            out.append(str)
                            if (lookahead.contains("'") || lookahead.contains("\"")) out.append('\n')
                        }
                        i = nextIdx
                    }
                    '<' -> {
                        if (i + 1 < block.length && block[i + 1] != '<') {
                            val close = block.indexOf('>', i + 1)
                            if (close != -1) {
                                val hex = block.substring(i + 1, close)
                                out.append(decodePdfHexString(hex, cMap))
                                i = close + 1
                            } else {
                                i++
                            }
                        } else {
                            i += 2
                        }
                    }
                    'T' -> {
                        if (i + 1 < block.length && (block[i + 1] == 'd' || block[i + 1] == 'D' || block[i + 1] == '*')) {
                            out.append('\n')
                            i += 2
                        } else {
                            i++
                        }
                    }
                    ']' -> {
                        val lookahead = block.substring(i, (i + 8).coerceAtMost(block.length))
                        if (lookahead.contains("TJ")) out.append(' ')
                        i++
                    }
                    else -> i++
                }
            }
            out.append('\n')
        }
        return out.toString()
    }

    private fun readLiteralString(src: String, startIdx: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var depth = 0
        var i = startIdx
        while (i < src.length) {
            val c = src[i]
            if (c == '\\' && i + 1 < src.length) {
                val n = src[i + 1]
                when (n) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'b' -> sb.append('\b')
                    'f' -> Unit
                    '(', ')', '\\' -> sb.append(n)
                    else -> sb.append(n)
                }
                i += 2
                continue
            }
            if (c == '(') {
                depth++
                if (depth > 1) sb.append(c)
            } else if (c == ')') {
                depth--
                if (depth == 0) return sb.toString() to (i + 1)
                sb.append(c)
            } else {
                sb.append(c)
            }
            i++
        }
        return sb.toString() to i
    }

    private fun decodePdfHexString(rawHex: String, cMap: Map<Int, String>): String {
        val hex = rawHex.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        if (hex.isEmpty()) return ""
        val padded = if (hex.length % 2 == 1) hex + "0" else hex
        if (padded.startsWith("FEFF", ignoreCase = true) || padded.startsWith("FFFE", ignoreCase = true)) {
            return decodeHexToUnicode(padded.substring(4))
        }
        val bytes = ByteArray(padded.length / 2) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        if (cMap.isNotEmpty() && bytes.size % 2 == 0) {
            val mapped = StringBuilder()
            var hits = 0
            for (i in bytes.indices step 2) {
                val code = ((bytes[i].toInt() and 0xFF) shl 8) or (bytes[i + 1].toInt() and 0xFF)
                val replacement = cMap[code]
                if (replacement != null) {
                    mapped.append(replacement)
                    hits++
                } else if (code in 32..126) {
                    mapped.append(code.toChar())
                }
            }
            if (hits > 0) return mapped.toString()
        }
        return String(bytes, Charset.forName("ISO-8859-1"))
    }

    private fun decodeHexToUnicode(hex: String): String {
        if (hex.length < 4) {
            val code = hex.toIntOrNull(16) ?: return ""
            return code.toChar().toString()
        }
        val sb = StringBuilder()
        var i = 0
        while (i + 3 < hex.length) {
            val code = hex.substring(i, i + 4).toIntOrNull(16)
            if (code != null && code > 0) sb.append(code.toChar())
            i += 4
        }
        return sb.toString()
    }

    private fun inflateSafely(input: ByteArray): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(input)
            val bos = ByteArrayOutputStream(input.size * 2)
            val buffer = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 1200) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    bos.write(buffer, 0, count)
                }
                guard++
            }
            inflater.end()
            bos.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    fun getPdfPageCount(filePath: String): Int {
        return try {
            val file = File(filePath)
            if (!file.exists()) return 0
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        } catch (e: Exception) {
            ExamForgeLogger.error("PdfRenderer", "Could not read page count", e)
            0
        }
    }

    fun renderPdfPageBitmap(filePath: String, pageIndex: Int, targetWidth: Int = 900): Bitmap? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val height = (page.height * ratio).toInt().coerceIn(200, 1800)
                        val bitmap = Bitmap.createBitmap(targetWidth, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (e: Exception) {
            ExamForgeLogger.error("PdfRenderer", "Could not render page $pageIndex", e)
            null
        }
    }
}
