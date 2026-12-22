package com.mediasieve.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.palette.graphics.Palette
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

data class BackgroundImportResult(
    val savedFilePath: String,
    val isDarkBackground: Boolean,
    val averageLuminance: Float,
    val extractedColors: List<Long>
)

/**
 * Copies user-selected background image into internal storage (so organizing/moving
 * original photos never breaks the app background), extracts vibrant/dominant theme
 * swatches with AndroidX Palette, and measures average luminance for Light/Dark adaptation.
 */
object BackgroundImageManager {

    fun importFromUri(context: Context, uri: Uri): BackgroundImportResult? {
        return runCatching {
            // Pass 1: Read bounds
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxDim = 2160
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDim * 2 ||
                (bounds.outHeight / sampleSize) > maxDim * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val finalBitmap = scaleToMaxSide(decoded, maxDim)
            try {
                saveAndAnalyzeBitmap(context, finalBitmap)
            } finally {
                if (!finalBitmap.isRecycled) finalBitmap.recycle()
            }
        }.getOrNull()
    }

    fun importFromFile(context: Context, file: File): BackgroundImportResult? {
        if (!file.exists() || !file.isFile) return null
        return importFromUri(context, Uri.fromFile(file))
    }

    fun clearSavedBackgrounds(context: Context) {
        val dir = File(context.filesDir, "backgrounds")
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    private fun saveAndAnalyzeBitmap(context: Context, bitmap: Bitmap): BackgroundImportResult {
        val dir = File(context.filesDir, "backgrounds").apply { mkdirs() }
        // Remove previous background files to keep storage tidy
        dir.listFiles()?.forEach { runCatching { it.delete() } }

        val outFile = File(dir, "bg_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }

        // Analyze on a fast downscaled copy
        val analysisBmp = scaleToMaxSide(bitmap, 280, recycleSource = false)
        return try {
            val luminance = computeAverageLuminance(analysisBmp)
            val isDark = luminance < 0.48f
            val colors = extractThemeCandidates(analysisBmp)
            BackgroundImportResult(
                savedFilePath = outFile.absolutePath,
                isDarkBackground = isDark,
                averageLuminance = luminance,
                extractedColors = colors
            )
        } finally {
            if (analysisBmp !== bitmap && !analysisBmp.isRecycled) {
                analysisBmp.recycle()
            }
        }
    }

    private fun extractThemeCandidates(bitmap: Bitmap): List<Long> {
        val palette = Palette.from(bitmap)
            .maximumColorCount(16)
            .generate()

        val rawCandidates = buildList<Int> {
            palette.vibrantSwatch?.rgb?.let { add(it) }
            palette.lightVibrantSwatch?.rgb?.let { add(it) }
            palette.darkVibrantSwatch?.rgb?.let { add(it) }
            palette.mutedSwatch?.rgb?.let { add(it) }
            palette.dominantSwatch?.rgb?.let { add(it) }
            palette.swatches
                .sortedByDescending { it.population }
                .take(8)
                .forEach { add(it.rgb) }
        }

        val distinct = mutableListOf<Long>()
        for (rgb in rawCandidates) {
            val argb = 0xFF000000L or (rgb.toLong() and 0x00FFFFFFL)
            val hsl = ThemeColorEngine.argbToHsl(argb)
            // Skip near-pure-black or near-pure-white unless nothing else exists
            if (hsl[2] < 0.08f || hsl[2] > 0.94f) continue
            val isTooClose = distinct.any { existing ->
                val eh = ThemeColorEngine.argbToHsl(existing)
                val hueDiff = minOf(abs(hsl[0] - eh[0]), 360f - abs(hsl[0] - eh[0]))
                hueDiff < 18f && abs(hsl[1] - eh[1]) < 0.22f && abs(hsl[2] - eh[2]) < 0.22f
            }
            if (!isTooClose) {
                distinct.add(argb)
            }
            if (distinct.size >= 6) break
        }

        if (distinct.isEmpty()) {
            distinct.add(ThemePresets.DEFAULT_ACCENT_HEX)
        }
        return distinct
    }

    private fun computeAverageLuminance(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0.2f

        val stepX = (w / 32).coerceAtLeast(1)
        val stepY = (h / 32).coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val argb = 0xFF000000L or (pixel.toLong() and 0x00FFFFFFL)
                sum += ThemeColorEngine.perceivedLuminance(argb)
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count > 0) (sum / count).toFloat() else 0.2f
    }

    private fun scaleToMaxSide(
        source: Bitmap,
        maxSide: Int,
        recycleSource: Boolean = true
    ): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val scale = maxSide.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (recycleSource && scaled !== source && !source.isRecycled) {
            source.recycle()
        }
        return scaled
    }
}
