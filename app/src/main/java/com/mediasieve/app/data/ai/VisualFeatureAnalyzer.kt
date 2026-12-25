package com.mediasieve.app.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class VisualFeatureResult(
    val animeScore: Float,
    val screenshotScore: Float,
    val photoScore: Float,
    val vividRatio: Float,
    val tags: List<String>
)

/**
 * Pure local pixel-statistics visual feature analyzer (zero external model, millisecond speed).
 * Exact cross-platform parity with Rayline Desktop's Rust visual analyzer:
 * - Cel-shaded / anime illustration cue (high saturation + flat color regions + crisp line edges)
 * - UI / chat screenshot cue (strong uniform bright/dark UI bands + crisp contrast transitions)
 * - Natural photography cue (rich continuous tonal gradients)
 */
object VisualFeatureAnalyzer {

    fun analyzeArgbPixels(width: Int, height: Int, pixels: IntArray): VisualFeatureResult? {
        if (width < 16 || height < 16 || pixels.size < width * height) return null

        val total = (width * height).toFloat()
        var vividCount = 0f
        var flatNeighborCount = 0f
        var sharpEdgeCount = 0f
        var whiteOrDarkUiBg = 0f
        var neighborPairs = 0f

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val argb = pixels[rowOffset + x]
                val rInt = (argb shr 16) and 0xFF
                val gInt = (argb shr 8) and 0xFF
                val bInt = argb and 0xFF

                val r = rInt / 255f
                val g = gInt / 255f
                val b = bInt / 255f
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f

                if (sat > 0.42f && maxC > 0.25f) {
                    vividCount += 1f
                }
                if ((maxC > 0.92f && sat < 0.08f) || (maxC < 0.14f && sat < 0.18f)) {
                    whiteOrDarkUiBg += 1f
                }

                if (x + 1 < width) {
                    val next = pixels[rowOffset + x + 1]
                    val nr = (next shr 16) and 0xFF
                    val ng = (next shr 8) and 0xFF
                    val nb = next and 0xFF
                    val diff = abs(rInt - nr) + abs(gInt - ng) + abs(bInt - nb)
                    neighborPairs += 1f
                    if (diff <= 10) {
                        flatNeighborCount += 1f
                    } else if (diff >= 120) {
                        sharpEdgeCount += 1f
                    }
                }
            }
        }

        val vividRatio = vividCount / total
        val flatRatio = flatNeighborCount / max(1f, neighborPairs)
        val sharpRatio = sharpEdgeCount / max(1f, neighborPairs)
        val uiBgRatio = whiteOrDarkUiBg / total

        val screenshotScore = ((uiBgRatio * 1.1f) + (sharpRatio * 1.8f) + (flatRatio * 0.35f) - 0.55f)
            .coerceIn(0f, 1f)
        val animeScore = ((vividRatio * 1.15f) + (flatRatio * 0.55f) + (sharpRatio * 0.85f) -
            (uiBgRatio * 0.45f) - 0.30f)
            .coerceIn(0f, 1f)
        val photoScore = (1f - (screenshotScore * 0.7f + animeScore * 0.5f)).coerceIn(0f, 1f)

        val tags = buildList {
            if (screenshotScore >= 0.62f) add("疑似截图/多文字")
            if (animeScore >= 0.60f) add("疑似二次元/插画")
            if (photoScore >= 0.62f && isEmpty()) add("实拍画风")
            if (vividRatio >= 0.48f) add("高饱和色彩")
        }

        return VisualFeatureResult(
            animeScore = animeScore,
            screenshotScore = screenshotScore,
            photoScore = photoScore,
            vividRatio = vividRatio,
            tags = tags
        )
    }

    fun analyzeBitmap(source: Bitmap): VisualFeatureResult? {
        if (source.isRecycled || source.width < 16 || source.height < 16) return null
        val maxSide = 96
        val needsScale = source.width > maxSide || source.height > maxSide
        val small = if (needsScale) {
            val scale = maxSide.toFloat() / max(source.width, source.height).toFloat()
            val w = (source.width * scale).toInt().coerceAtLeast(16)
            val h = (source.height * scale).toInt().coerceAtLeast(16)
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source
        }
        return try {
            val w = small.width
            val h = small.height
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            analyzeArgbPixels(w, h, pixels)
        } finally {
            if (small !== source && !small.isRecycled) {
                small.recycle()
            }
        }
    }

    suspend fun analyzeMediaFile(item: MediaItem): VisualFeatureResult? = withContext(Dispatchers.Default) {
        val file = File(item.path)
        if (!file.exists()) return@withContext null

        val bitmap: Bitmap? = when (item.mediaType) {
            MediaType.VIDEO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val targetUs = if (item.durationMs > 4000L) (item.durationMs * 1000L) / 4L else 1_000_000L
                    retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L)
                } catch (_: Throwable) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            }

            MediaType.IMAGE, MediaType.ANIMATED_IMAGE -> {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while ((bounds.outWidth / sample) > 192 || (bounds.outHeight / sample) > 192) {
                        sample *= 2
                    }
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                    )
                }.getOrNull()
            }
        }

        if (bitmap == null) return@withContext null
        try {
            analyzeBitmap(bitmap)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }
}
