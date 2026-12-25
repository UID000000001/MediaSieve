package com.mediasieve.app.data.ai

import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.SmartBucket
import kotlin.math.abs

data class DeviceDisplayProfile(
    val widthPx: Int = 1080,
    val heightPx: Int = 2400
) {
    val portraitRatio: Float
        get() {
            val shortSide = minOf(widthPx, heightPx).coerceAtLeast(1)
            val longSide = maxOf(widthPx, heightPx).coerceAtLeast(1)
            return shortSide.toFloat() / longSide.toFloat()
        }
}

data class ClassificationResult(
    val bucket: SmartBucket,
    val reason: String
)

/**
 * Deterministic metadata + on-device AI hybrid classifier for mixed media folders.
 * Designed specifically for chaotic folders containing camera photos, wallpapers,
 * screenshots, memes/stickers, anime illustrations, recorded videos, downloaded clips,
 * and anime episodes.
 */
object SmartClassifier {

    private val screenshotNameRegex = Regex(
        pattern = "(screenshot|screen_?shot|screen_?cap|screencap|截屏|截图|s_?capture|snap_\\d)",
        option = RegexOption.IGNORE_CASE
    )

    private val cameraPhotoNameRegex = Regex(
        pattern = "^(IMG|PXL|DSC|DSCN|MVIMG|DCIM|BURST|DJI|GOPR|CIMG|SAM|PHOTO|CAM|LMC|GCam)[_-]?\\d{4,}",
        option = RegexOption.IGNORE_CASE
    )

    private val cameraVideoNameRegex = Regex(
        pattern = "^(VID|PXL|MOV|MVI|VIDEO|REC|C360|DJI|GOPR|SVID)[_-]?\\d{4,}|^\\d{8}_\\d{6}",
        option = RegexOption.IGNORE_CASE
    )

    private val animeArtNameRegex = Regex(
        pattern = "(pixiv|\\d{7,10}_p\\d+|yande\\.?re|danbooru|gelbooru|konachan|sankaku|zerochan|fanbox|fantia|lofter|miyoushe|bcy|anime|waifu|illust|novelai|stable.?diff|comfyui|nai_|cosplay|二次元|插画|立绘)",
        option = RegexOption.IGNORE_CASE
    )

    private val memeNameRegex = Regex(
        pattern = "(meme|sticker|emoji|biaoqing|表情|斗图|贴纸|doutu)",
        option = RegexOption.IGNORE_CASE
    )

    private val animeVideoNameRegex = Regex(
        pattern = "(^\\[.+?\\]|\\bS\\d{1,2}E\\d{1,3}\\b|\\bEP?\\s*\\d{1,3}\\b|第\\s*\\d{1,3}\\s*[集话話]|BDrip|BDRemux|WEB-?DL|WebRip|HEVC|x265|10bit|\\bOVA\\b|\\bOAD\\b|字幕|动漫|番剧|生肉|熟肉|简日|繁日|内封|内嵌)",
        option = RegexOption.IGNORE_CASE
    )

    private val downloadVideoSourceRegex = Regex(
        pattern = "(douyin|tiktok|bilibili|bili_|twitter|x_video|weibo|kuaishou|telegram|tg_|youtube|yt_|reddit|insta|reels|qq_|wx_|mmexport)",
        option = RegexOption.IGNORE_CASE
    )

    fun classify(
        item: MediaItem,
        displayProfile: DeviceDisplayProfile = DeviceDisplayProfile()
    ): ClassificationResult {
        return when (item.mediaType) {
            MediaType.VIDEO -> classifyVideo(item)
            MediaType.ANIMATED_IMAGE -> classifyAnimated(item)
            MediaType.IMAGE -> classifyStaticImage(item, displayProfile)
        }
    }

    fun applyClassification(
        item: MediaItem,
        displayProfile: DeviceDisplayProfile = DeviceDisplayProfile()
    ): MediaItem {
        val result = classify(item, displayProfile)
        return item.copy(
            smartBucket = result.bucket,
            bucketReason = result.reason
        )
    }

    private fun classifyVideo(item: MediaItem): ClassificationResult {
        val name = item.name
        val ext = item.extension.lowercase()
        val durationSec = item.durationMs / 1000L

        // 1. Anime / Long Episode detection
        if (animeVideoNameRegex.containsMatchIn(name)) {
            val durPart = if (durationSec > 0) " · ${item.formattedDuration}" else ""
            return ClassificationResult(
                SmartBucket.ANIME_EPISODE,
                "匹配番剧/字幕组命名$durPart"
            )
        }
        if (ext == "mkv" && (durationSec == 0L || durationSec >= 600L)) {
            return ClassificationResult(
                SmartBucket.ANIME_EPISODE,
                "MKV 剧集封装${if (durationSec > 0) " · ${item.formattedDuration}" else ""}"
            )
        }
        // Classic anime episode duration window (17m - 34m) or long landscape movie (>34m)
        if (durationSec in 1020L..2040L) {
            return ClassificationResult(
                SmartBucket.ANIME_EPISODE,
                "典型番剧时长 (${item.formattedDuration})"
            )
        }
        if (durationSec > 2040L && item.width >= item.height) {
            return ClassificationResult(
                SmartBucket.ANIME_EPISODE,
                "横屏长视频/剧场版 (${item.formattedDuration})"
            )
        }

        // 2. Recorded camera video detection
        if (item.hasCameraExif || item.hasGps) {
            val model = item.cameraModel?.takeIf { it.isNotBlank() } ?: "手机/相机"
            return ClassificationResult(
                SmartBucket.RECORDED_VIDEO,
                "含拍摄元数据 ($model)"
            )
        }
        if (cameraVideoNameRegex.containsMatchIn(name) && !downloadVideoSourceRegex.containsMatchIn(name)) {
            return ClassificationResult(
                SmartBucket.RECORDED_VIDEO,
                "匹配相机录像命名${if (durationSec > 0) " · ${item.formattedDuration}" else ""}"
            )
        }

        // 3. Downloaded short/medium video
        val sourceMatch = downloadVideoSourceRegex.find(name)?.value
        val reason = when {
            sourceMatch != null -> "来源命名 ($sourceMatch)${if (durationSec > 0) " · ${item.formattedDuration}" else ""}"
            durationSec in 1L..59L -> "短视频 · ${item.formattedDuration}"
            durationSec >= 60L -> "中短视频 · ${item.formattedDuration}"
            else -> "视频文件 (${ext.uppercase()})"
        }
        return ClassificationResult(SmartBucket.DOWNLOADED_VIDEO, reason)
    }

    private fun classifyAnimated(item: MediaItem): ClassificationResult {
        val res = if (item.width > 0 && item.height > 0) " · ${item.width}×${item.height}" else ""
        return ClassificationResult(
            SmartBucket.MEME_STICKER,
            "动图 ${item.extension.uppercase()}$res"
        )
    }

    private fun classifyStaticImage(
        item: MediaItem,
        displayProfile: DeviceDisplayProfile
    ): ClassificationResult {
        val name = item.name
        val ext = item.extension.lowercase()
        val ai = item.aiSignals

        // 1. Explicit screenshot by filename
        if (screenshotNameRegex.containsMatchIn(name)) {
            return ClassificationResult(
                SmartBucket.SCREENSHOT,
                "匹配截屏文件名 · ${item.formattedResolution}"
            )
        }

        // 2. Exact screen resolution PNG without camera EXIF -> almost always screenshot
        if (!item.hasCameraExif && ext == "png" && isExactDeviceScreen(item, displayProfile)) {
            return ClassificationResult(
                SmartBucket.SCREENSHOT,
                "PNG 匹配本机屏幕分辨率 (${item.formattedResolution})"
            )
        }

        // 3. Real camera photo (EXIF Make/Model or GPS or camera filename pattern)
        if (item.hasCameraExif || item.hasGps) {
            val cameraInfo = item.cameraModel?.takeIf { it.isNotBlank() } ?: "相机设备"
            return ClassificationResult(
                SmartBucket.REAL_PHOTO,
                "含相机 EXIF ($cameraInfo)"
            )
        }

        // 4. Heavy text / UI screenshot detected by ML Kit OCR or Visual Feature Analysis
        if (ai != null && (ai.hasHeavyText || ai.visualScreenshotScore >= 0.65f) &&
            item.maxSide >= 720 && !animeArtNameRegex.containsMatchIn(name)
        ) {
            val detail = if (ai.textCharCount > 0) {
                "AI 检测到大量文字 (${ai.textCharCount}字 · 疑似聊天/网页截图)"
            } else {
                "视觉特征识别为界面/聊天截图 (${(ai.visualScreenshotScore * 100).toInt()}%)"
            }
            return ClassificationResult(SmartBucket.SCREENSHOT, detail)
        }

        // 5. Explicit meme/sticker by filename
        if (memeNameRegex.containsMatchIn(name)) {
            return ClassificationResult(
                SmartBucket.MEME_STICKER,
                "匹配表情包命名 · ${item.formattedSize}"
            )
        }

        // 6. Explicit anime/illustration source by filename (Pixiv, Booru, AI art, etc.)
        if (animeArtNameRegex.containsMatchIn(name)) {
            val matched = animeArtNameRegex.find(name)?.value ?: "图站"
            return ClassificationResult(
                SmartBucket.ANIME_ART,
                "匹配二次元/图站来源 ($matched)"
            )
        }

        // 7. Meme/sticker heuristics by small resolution / low file size / square-ish ratio
        val isSmallMeme = item.maxSide in 1..640 && item.sizeBytes < 650_000L
        val isSquareLightMeme = item.aspectRatio in 0.78f..1.28f &&
            item.maxSide in 1..900 &&
            item.sizeBytes < 420_000L
        val isTextMemeByAi = ai != null &&
            ai.textCharCount in 2..32 &&
            item.maxSide in 1..1080 &&
            item.sizeBytes < 380_000L &&
            !isTallPhoneRatio(item)

        if (isSmallMeme || isSquareLightMeme || isTextMemeByAi) {
            val why = when {
                isTextMemeByAi -> "AI 检测到配字小图 (${ai?.textCharCount}字 · ${item.formattedSize})"
                isSmallMeme -> "小尺寸低体积图 (${item.formattedResolution} · ${item.formattedSize})"
                else -> "方形轻量图 (${item.formattedResolution} · ${item.formattedSize})"
            }
            return ClassificationResult(SmartBucket.MEME_STICKER, why)
        }

        // 8. Camera filename fallback (for photos stripped of EXIF by messaging/backup tools)
        if (cameraPhotoNameRegex.containsMatchIn(name) && item.maxSide >= 800) {
            return ClassificationResult(
                SmartBucket.REAL_PHOTO,
                "匹配相机拍摄命名 · ${item.formattedResolution}"
            )
        }

        // 9. On-device AI or Visual Feature Engine detected anime/cartoon/illustration art style
        if (ai != null && (ai.isAnimeStyle || ai.visualAnimeScore >= 0.62f)) {
            val reason = if (ai.mlKitAnalyzed && ai.visualAnalyzed && ai.visualAnimeScore >= 0.60f) {
                "AI + 视觉特征识别为绘画/二次元风格"
            } else if (ai.visualAnalyzed && !ai.mlKitAnalyzed) {
                "视觉特征识别为插画/二次元画风 (${(ai.visualAnimeScore * 100).toInt()}%)"
            } else {
                "AI 识别为绘画/二次元风格"
            }
            return ClassificationResult(SmartBucket.ANIME_ART, reason)
        }

        // 10. High-resolution Wallpaper (landscape 1080p+/2K/4K or portrait phone wallpaper without heavy text)
        if (isLikelyWallpaper(item, ai)) {
            val tag = if (item.width > item.height) "横屏高清壁纸" else "竖屏高清壁纸"
            return ClassificationResult(
                SmartBucket.WALLPAPER,
                "$tag (${item.formattedResolution})"
            )
        }

        // 11. Real photo by AI face detection on medium/high-res non-anime photo
        if (ai != null && ai.faceCount > 0 && item.maxSide >= 1000 && !ai.isAnimeStyle && !ai.hasHeavyText) {
            return ClassificationResult(
                SmartBucket.REAL_PHOTO,
                "AI 检测到人像 (${ai.faceCount}张人脸)"
            )
        }

        // 12. Tall PNG without heavy text info but matching mobile screenshot ratio
        if (ext == "png" && isTallPhoneRatio(item) && item.minSide >= 720) {
            return ClassificationResult(
                SmartBucket.SCREENSHOT,
                "长竖屏 PNG 特征 (${item.formattedResolution})"
            )
        }

        // 13. Fallback: general downloaded image (ideal for fast visual triage)
        val fallbackReason = buildString {
            append("无相机 EXIF · ${item.formattedResolution}")
            if (ai != null && ai.hasSensitiveHint) {
                append(" · AI 提示疑似私密")
            }
        }
        return ClassificationResult(SmartBucket.DOWNLOADED_IMAGE, fallbackReason)
    }

    private fun isExactDeviceScreen(item: MediaItem, profile: DeviceDisplayProfile): Boolean {
        if (item.width <= 0 || item.height <= 0) return false
        val exactPortrait = item.width == profile.widthPx && item.height == profile.heightPx
        val exactLandscape = item.width == profile.heightPx && item.height == profile.widthPx
        if (exactPortrait || exactLandscape) return true

        // Also match if short/long sides are close to device ratio (within 2.5%) & standard width
        val shortSide = item.minSide
        val longSide = item.maxSide
        if (shortSide < 720) return false
        val ratio = shortSide.toFloat() / longSide.toFloat()
        return abs(ratio - profile.portraitRatio) <= 0.025f &&
            (shortSide == 720 || shortSide == 1080 || shortSide == 1200 || shortSide == 1220 ||
                shortSide == 1260 || shortSide == 1440)
    }

    private fun isTallPhoneRatio(item: MediaItem): Boolean {
        if (item.width <= 0 || item.height <= 0) return false
        val ratio = item.height.toFloat() / item.width.toFloat()
        return ratio >= 1.92f
    }

    private fun isLikelyWallpaper(item: MediaItem, ai: AiSignals?): Boolean {
        if (item.width <= 0 || item.height <= 0) return false
        if (ai != null && ai.hasHeavyText) return false
        val w = item.width
        val h = item.height
        val ratio = item.aspectRatio

        // Desktop / Tablet landscape wallpaper: >= 1920x1080 (or 2K/4K/ultrawide)
        val isDesktopWallpaper = w >= 1920 && h >= 1080 && ratio in 1.25f..2.65f
        // High-res mobile portrait wallpaper: >= 1080x1920 (JPG/WEBP preferred, or PNG with scenery)
        val isMobileWallpaper = w >= 1080 && h >= 1920 && ratio in 0.38f..0.72f &&
            (item.extension.lowercase() != "png" || ai?.hasScenery == true)
        // High-res scenic image confirmed by AI
        val isScenicHighRes = ai?.hasScenery == true && item.megapixels >= 2.0

        return isDesktopWallpaper || isMobileWallpaper || isScenicHighRes
    }
}
