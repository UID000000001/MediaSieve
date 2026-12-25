package com.mediasieve.app.data.model

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class MediaType(val displayName: String) {
    IMAGE("图片"),
    ANIMATED_IMAGE("动图"),
    VIDEO("视频")
}

enum class MediaOrientation(val displayName: String) {
    PORTRAIT("竖屏"),
    LANDSCAPE("横屏"),
    SQUARE("方形"),
    UNKNOWN("未知")
}

data class AiSignals(
    val labels: List<String> = emptyList(),
    val faceCount: Int = 0,
    val textCharCount: Int = 0,
    val isAnimeStyle: Boolean = false,
    val hasHeavyText: Boolean = false,
    val hasScenery: Boolean = false,
    val hasSensitiveHint: Boolean = false,
    val analyzedAt: Long = 0L,
    val visualAnalyzed: Boolean = false,
    val mlKitAnalyzed: Boolean = false,
    val visualAnimeScore: Float = 0f,
    val visualScreenshotScore: Float = 0f,
    val visualPhotoScore: Float = 0f,
    val visualTags: List<String> = emptyList()
) {
    val summaryChips: List<String>
        get() = buildList {
            if (faceCount > 0) add("人脸×$faceCount")
            if (hasHeavyText) {
                add(if (textCharCount > 0) "多文字($textCharCount)" else "疑似多文字/截图")
            }
            if (isAnimeStyle) add("绘画/二次元")
            if (hasScenery) add("风景/壁纸感")
            if (hasSensitiveHint) add("疑似敏感")
            visualTags.forEach { tag ->
                if (size < 6 && !contains(tag)) add(tag)
            }
            labels.take(3).forEach { label ->
                if (size < 6 && !contains(label)) add(label)
            }
        }
}

data class MediaItem(
    val path: String,
    val name: String,
    val extension: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val hasCameraExif: Boolean = false,
    val cameraModel: String? = null,
    val exifDate: String? = null,
    val hasGps: Boolean = false,
    val aiSignals: AiSignals? = null,
    val smartBucket: SmartBucket = SmartBucket.DOWNLOADED_IMAGE,
    val bucketReason: String = ""
) {
    val isVideo: Boolean get() = mediaType == MediaType.VIDEO
    val isAnimated: Boolean get() = mediaType == MediaType.ANIMATED_IMAGE

    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else 0f

    val orientation: MediaOrientation
        get() {
            if (width <= 0 || height <= 0) return MediaOrientation.UNKNOWN
            val ratio = aspectRatio
            return when {
                ratio in 0.90f..1.11f -> MediaOrientation.SQUARE
                ratio > 1.11f -> MediaOrientation.LANDSCAPE
                else -> MediaOrientation.PORTRAIT
            }
        }

    val minSide: Int get() = if (width > 0 && height > 0) min(width, height) else 0
    val maxSide: Int get() = if (width > 0 && height > 0) max(width, height) else 0
    val megapixels: Double
        get() = if (width > 0 && height > 0) (width.toLong() * height.toLong()) / 1_000_000.0 else 0.0

    val formattedSize: String
        get() = formatFileSize(sizeBytes)

    val formattedDuration: String
        get() = if (durationMs <= 0L) "" else formatDuration(durationMs)

    val formattedResolution: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else "未知分辨率"

    companion object {
        fun formatFileSize(bytes: Long): String {
            if (bytes < 1024L) return "${bytes}B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }

        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }
}
