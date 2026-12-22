package com.mediasieve.app.data.storage

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.exifinterface.media.ExifInterface
import com.mediasieve.app.data.ai.DeviceDisplayProfile
import com.mediasieve.app.data.ai.SmartClassifier
import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object MediaMetadataExtractor {

    val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif"
    )

    val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "mov", "webm", "avi", "3gp", "flv", "ts", "m4v", "wmv"
    )

    fun isSupportedMediaFile(file: File): Boolean {
        if (!file.isFile || file.name.startsWith(".")) return false
        val ext = file.extension.lowercase()
        return ext in IMAGE_EXTENSIONS || ext in VIDEO_EXTENSIONS
    }

    fun detectMediaType(file: File): MediaType? {
        val ext = file.extension.lowercase()
        return when {
            ext in VIDEO_EXTENSIONS -> MediaType.VIDEO
            ext == "gif" -> MediaType.ANIMATED_IMAGE
            ext == "webp" -> if (isAnimatedWebP(file)) MediaType.ANIMATED_IMAGE else MediaType.IMAGE
            ext in IMAGE_EXTENSIONS -> MediaType.IMAGE
            else -> null
        }
    }

    /**
     * Extracts dimensions, EXIF camera info, or video duration/resolution quickly
     * without decoding full pixel bitmaps.
     */
    fun extract(
        file: File,
        cachedAiSignals: AiSignals? = null,
        displayProfile: DeviceDisplayProfile = DeviceDisplayProfile()
    ): MediaItem? {
        val mediaType = detectMediaType(file) ?: return null
        val ext = file.extension.lowercase()
        val sizeBytes = runCatching { file.length() }.getOrDefault(0L)
        val lastModified = runCatching { file.lastModified() }.getOrDefault(0L)

        var width = 0
        var height = 0
        var durationMs = 0L
        var hasCameraExif = false
        var cameraModel: String? = null
        var exifDate: String? = null
        var hasGps = false

        when (mediaType) {
            MediaType.IMAGE, MediaType.ANIMATED_IMAGE -> {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
                width = bounds.outWidth.coerceAtLeast(0)
                height = bounds.outHeight.coerceAtLeast(0)

                if (ext in setOf("jpg", "jpeg", "webp", "heic", "heif", "png")) {
                    runCatching {
                        val exif = ExifInterface(file.absolutePath)
                        val orientation = exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                        if (orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                            orientation == ExifInterface.ORIENTATION_TRANSVERSE
                        ) {
                            val tmp = width
                            width = height
                            height = tmp
                        }
                        val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                        val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                        val exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                        val fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER)
                        exifDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                        hasGps = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null
                        if (make.isNotEmpty() || model.isNotEmpty() || exposure != null || fNumber != null) {
                            hasCameraExif = true
                            cameraModel = when {
                                model.isNotEmpty() && make.isNotEmpty() &&
                                    model.startsWith(make, ignoreCase = true) -> model
                                make.isNotEmpty() && model.isNotEmpty() -> "$make $model"
                                model.isNotEmpty() -> model
                                make.isNotEmpty() -> make
                                else -> null
                            }
                        }
                    }
                }
            }

            MediaType.VIDEO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    durationMs = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    var rawW = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    var rawH = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    val rotation = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val tmp = rawW
                        rawW = rawH
                        rawH = tmp
                    }
                    width = rawW.coerceAtLeast(0)
                    height = rawH.coerceAtLeast(0)

                    val location = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                    if (!location.isNullOrBlank()) {
                        hasGps = true
                    }
                    val date = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                    if (!date.isNullOrBlank()) {
                        exifDate = date
                    }
                } catch (_: Throwable) {
                    // Corrupted or uncommon video container; keep graceful defaults
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }

        val base = MediaItem(
            path = file.absolutePath,
            name = file.name,
            extension = ext,
            mediaType = mediaType,
            sizeBytes = sizeBytes,
            lastModifiedMs = lastModified,
            width = width,
            height = height,
            durationMs = durationMs,
            hasCameraExif = hasCameraExif,
            cameraModel = cameraModel,
            exifDate = exifDate,
            hasGps = hasGps,
            aiSignals = cachedAiSignals
        )
        return SmartClassifier.applyClassification(base, displayProfile)
    }

    /**
     * Checks WebP VP8X extended header animation flag (bit 1 at byte offset 20)
     * or ANIM chunk without decoding the image.
     */
    private fun isAnimatedWebP(file: File): Boolean {
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(64)
                val read = input.read(header)
                if (read < 21) return@use false
                val riff = String(header, 0, 4, Charsets.US_ASCII)
                val webp = String(header, 8, 4, Charsets.US_ASCII)
                if (riff != "RIFF" || webp != "WEBP") return@use false
                val chunkType = String(header, 12, 4, Charsets.US_ASCII)
                if (chunkType == "VP8X") {
                    val flags = header[20].toInt() and 0xFF
                    if ((flags and 0x02) != 0) return@use true
                }
                val text = String(header, 0, read, Charsets.ISO_8859_1)
                text.contains("ANIM")
            }
        }.getOrDefault(false)
    }
}
