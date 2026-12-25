package com.mediasieve.app.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 100% offline on-device AI analyzer powered by bundled Google ML Kit models:
 * - Image Labeling (style/scene/subject signals)
 * - Face Detection (portrait/real-photo signals)
 * - Chinese + Latin Text Recognition (screenshot/chat/text-meme signals)
 */
class AiMediaAnalyzer {

    private val imageLabeler by lazy {
        val options = ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.55f)
            .build()
        ImageLabeling.getClient(options)
    }

    private val faceDetector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        FaceDetection.getClient(options)
    }

    private val textRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    private val animeLabelKeywords = setOf(
        "cartoon", "comics", "animation", "drawing", "illustration", "art",
        "manga", "fictional character", "cg artwork", "painting", "sketch", "poster"
    )

    private val sceneryLabelKeywords = setOf(
        "sky", "mountain", "nature", "landscape", "cloud", "forest", "sea",
        "ocean", "sunset", "sunrise", "building", "architecture", "city",
        "space", "galaxy", "beach", "water", "lake", "river", "flower", "tree"
    )

    // Non-explicit heuristic labels from ML Kit's general image labeler that can assist
    // users in quickly surfacing swimwear/lingerie/boudoir items for manual privacy review.
    private val sensitiveHintKeywords = setOf(
        "swimwear", "swimsuit", "bikini", "lingerie", "undergarment", "brassiere",
        "underwear", "flesh", "thigh", "waist", "abdomen", "navel", "chest", "barechested"
    )

    suspend fun analyzeVisualOnly(item: MediaItem, existing: AiSignals? = null): AiSignals? =
        withContext(Dispatchers.Default) {
            val visual = VisualFeatureAnalyzer.analyzeMediaFile(item) ?: return@withContext existing
            val base = existing ?: AiSignals()
            val mergedAnime = base.isAnimeStyle || visual.animeScore >= 0.62f
            val mergedHeavyText = base.hasHeavyText || visual.screenshotScore >= 0.68f
            base.copy(
                isAnimeStyle = mergedAnime,
                hasHeavyText = mergedHeavyText,
                analyzedAt = System.currentTimeMillis(),
                visualAnalyzed = true,
                visualAnimeScore = visual.animeScore,
                visualScreenshotScore = visual.screenshotScore,
                visualPhotoScore = visual.photoScore,
                visualTags = visual.tags
            )
        }

    suspend fun analyze(item: MediaItem, existing: AiSignals? = null): AiSignals? = withContext(Dispatchers.Default) {
        val bitmap = decodePreviewBitmap(item, maxSide = 640) ?: return@withContext existing
        try {
            val visual = VisualFeatureAnalyzer.analyzeBitmap(bitmap)
            val inputImage = InputImage.fromBitmap(bitmap, 0)

            val labels = runCatching {
                imageLabeler.process(inputImage).await()
            }.getOrDefault(emptyList())

            val faces = runCatching {
                faceDetector.process(inputImage).await()
            }.getOrDefault(emptyList())

            val recognizedText = runCatching {
                textRecognizer.process(inputImage).await()
            }.getOrNull()

            val labelTexts = labels.map { it.text }.distinct().take(8)
            val lowerLabels = labelTexts.map { it.lowercase() }

            val cleanTextLength = recognizedText?.text
                ?.replace("\\s+".toRegex(), "")
                ?.length ?: 0

            val mlAnimeStyle = lowerLabels.any { lbl ->
                animeLabelKeywords.any { kw -> lbl.contains(kw) }
            }
            val hasScenery = lowerLabels.any { lbl ->
                sceneryLabelKeywords.any { kw -> lbl.contains(kw) }
            }
            val hasSensitiveHint = lowerLabels.any { lbl ->
                sensitiveHintKeywords.any { kw -> lbl.contains(kw) }
            }
            val mlHeavyText = cleanTextLength >= 35 ||
                (recognizedText != null && recognizedText.textBlocks.size >= 5 && cleanTextLength >= 20)

            val visualAnime = visual?.animeScore ?: existing?.visualAnimeScore ?: 0f
            val visualScreenshot = visual?.screenshotScore ?: existing?.visualScreenshotScore ?: 0f
            val visualPhoto = visual?.photoScore ?: existing?.visualPhotoScore ?: 0f
            val visualTags = visual?.tags ?: existing?.visualTags ?: emptyList()

            AiSignals(
                labels = labelTexts,
                faceCount = faces.size,
                textCharCount = cleanTextLength,
                isAnimeStyle = mlAnimeStyle || visualAnime >= 0.62f,
                hasHeavyText = mlHeavyText || visualScreenshot >= 0.68f,
                hasScenery = hasScenery,
                hasSensitiveHint = hasSensitiveHint,
                analyzedAt = System.currentTimeMillis(),
                visualAnalyzed = visual != null || (existing?.visualAnalyzed == true),
                mlKitAnalyzed = true,
                visualAnimeScore = visualAnime,
                visualScreenshotScore = visualScreenshot,
                visualPhotoScore = visualPhoto,
                visualTags = visualTags
            )
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun decodePreviewBitmap(item: MediaItem, maxSide: Int): Bitmap? {
        val file = File(item.path)
        if (!file.exists()) return null

        return when (item.mediaType) {
            MediaType.VIDEO -> {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    val targetUs = if (item.durationMs > 4000L) {
                        (item.durationMs * 1000L) / 4L
                    } else {
                        1_000_000L
                    }
                    val frame = retriever.getFrameAtTime(
                        targetUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    ) ?: retriever.getFrameAtTime(0L)
                    frame?.let { scaleDown(it, maxSide) }
                } catch (_: Throwable) {
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            }

            MediaType.IMAGE, MediaType.ANIMATED_IMAGE -> {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                    val rawW = opts.outWidth
                    val rawH = opts.outHeight
                    if (rawW <= 0 || rawH <= 0) return@runCatching null

                    var sampleSize = 1
                    while ((rawW / sampleSize) > maxSide * 2 || (rawH / sampleSize) > maxSide * 2) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                    decoded?.let { scaleDown(it, maxSide) }
                }.getOrNull()
            }
        }
    }

    private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val scale = maxSide.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (scaled !== source && !source.isRecycled) {
            source.recycle()
        }
        return scaled
    }

    fun close() {
        runCatching { imageLabeler.close() }
        runCatching { faceDetector.close() }
        runCatching { textRecognizer.close() }
    }
}
