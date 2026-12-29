package com.example.engine.document

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlin.math.abs

data class OcrLayoutReport(
    val width: Int,
    val height: Int,
    val detectedTextLines: Int,
    val detectedTableRegions: Int,
    val inkCoveragePercent: Float,
    val contrastScore: Int,
    val qualityLabel: String,
    val statusNote: String,
)

/**
 * Offline image preprocessing and layout segmentation engine for scanned textbook pages.
 * Runs grayscale conversion, contrast analysis, adaptive binarization estimation, and
 * horizontal projection line/table region detection strictly on-device.
 */
object OcrEngine {

    fun analyzePageImage(imagePath: String): OcrLayoutReport {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, bounds)
        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 512, 512)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = BitmapFactory.decodeFile(imagePath, opts)
            ?: return OcrLayoutReport(
                width = 0,
                height = 0,
                detectedTextLines = 0,
                detectedTableRegions = 0,
                inkCoveragePercent = 0f,
                contrastScore = 0,
                qualityLabel = "Unreadable",
                statusNote = "Could not decode image file locally.",
            )

        return try {
            analyzeBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    fun analyzeBitmap(bitmap: Bitmap): OcrLayoutReport {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minLum = 255
        var maxLum = 0
        var sumLum = 0L
        val gray = IntArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            gray[i] = lum
            if (lum < minLum) minLum = lum
            if (lum > maxLum) maxLum = lum
            sumLum += lum
        }

        val meanLum = (sumLum / pixels.size.coerceAtLeast(1)).toInt()
        val threshold = ((meanLum * 0.72f) + (minLum * 0.28f)).toInt().coerceIn(45, 210)
        val contrastScore = ((maxLum - minLum) * 100 / 255).coerceIn(0, 100)

        var darkPixels = 0
        val rowInk = IntArray(h)
        var tableCandidateRows = 0
        for (y in 0 until h) {
            var rowDark = 0
            var transitions = 0
            var prevDark = false
            val rowOffset = y * w
            for (x in 0 until w) {
                val isDark = gray[rowOffset + x] < threshold
                if (isDark) {
                    rowDark++
                    darkPixels++
                }
                if (isDark != prevDark) {
                    transitions++
                    prevDark = isDark
                }
            }
            rowInk[y] = rowDark
            if (rowDark > w * 0.55f || (transitions in 6..18 && rowDark > w * 0.12f)) {
                tableCandidateRows++
            }
        }

        // Count separated horizontal text bands
        var inLine = false
        var lineCount = 0
        var lineThickness = 0
        val minRowInk = (w * 0.03f).toInt().coerceAtLeast(2)
        for (y in 0 until h) {
            val active = rowInk[y] >= minRowInk
            if (active && !inLine) {
                inLine = true
                lineThickness = 1
            } else if (active && inLine) {
                lineThickness++
            } else if (!active && inLine) {
                if (lineThickness >= 2) lineCount++
                inLine = false
            }
        }
        if (inLine && lineThickness >= 2) lineCount++

        val inkCoverage = (darkPixels.toFloat() / pixels.size.coerceAtLeast(1)) * 100f
        val tableRegions = if (tableCandidateRows >= (h * 0.08f).toInt().coerceAtLeast(4)) {
            (tableCandidateRows / (h / 6).coerceAtLeast(1)).coerceIn(1, 5)
        } else 0

        val qualityLabel = when {
            contrastScore >= 65 && inkCoverage in 3f..35f && abs(meanLum - 180) < 90 -> "High Contrast (Ready)"
            contrastScore >= 40 -> "Moderate (Verify Text)"
            else -> "Low Contrast / Dark Scan"
        }

        return OcrLayoutReport(
            width = w,
            height = h,
            detectedTextLines = lineCount,
            detectedTableRegions = tableRegions,
            inkCoveragePercent = inkCoverage,
            contrastScore = contrastScore,
            qualityLabel = qualityLabel,
            statusNote = "Segmented $lineCount line band(s) and $tableRegions table zone(s) offline. " +
                "Verify or paste the page transcript below to generate grounded Persian, Dari, or English questions " +
                "(no bundled neural OCR weight pack is installed in this base APK).",
        )
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
