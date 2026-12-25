package com.mediasieve.app.data.storage

import com.mediasieve.app.data.model.CategoryTarget
import java.io.File

data class CategoryFolderStatus(
    val exists: Boolean,
    val mediaCount: Int,
    val hasNoMedia: Boolean
)

/**
 * Shared smart metadata inference & normalization utilities for binding existing folders
 * as Rayline category targets.
 */
object CategoryFolderHelper {

    private val autoColors = listOf(
        0xFF0EA5E9L,
        0xFF6366F1L,
        0xFF10B981L,
        0xFFF43F5EL,
        0xFFF59E0BL,
        0xFFEC4899L,
        0xFF14B8A6L,
        0xFF8B5CF6L
    )

    fun normalizePath(path: String): String {
        val trimmed = path.trim().trimEnd('/', '\\')
        return runCatching { File(trimmed).canonicalPath }.getOrElse { trimmed }
    }

    fun buildCategoryFromExistingFolder(
        folderPath: String,
        sortOrder: Int,
        customName: String? = null
    ): CategoryTarget {
        val file = File(folderPath)
        val folderName = customName?.trim()?.takeIf { it.isNotEmpty() }
            ?: file.name.takeIf { it.isNotBlank() }
            ?: "未命名目录"
        val lower = folderName.lowercase()
        val existingNoMedia = File(file, ".nomedia").exists()

        val isPrivate = containsAny(lower, "私密", "秘密", "隐私", "private", "vault", "secret", "nsfw", "r18", "色图")
        val iconAndColor: Pair<String, Long> = when {
            isPrivate -> "lock" to 0xFFFB7185L
            containsAny(lower, "壁纸", "wallpaper", "背景") -> "wallpaper" to 0xFFA78BFA
            containsAny(lower, "表情", "斗图", "sticker", "meme", "emoji") -> "emoji" to 0xFFFBBF24
            containsAny(lower, "截屏", "截图", "screenshot", "screen") -> "screenshot" to 0xFF60A5FA
            containsAny(lower, "二次元", "插画", "立绘", "pixiv", "anime", "illust", "画") -> "palette" to 0xFFF472B6
            containsAny(lower, "动漫", "番剧", "剧集", "番") -> "live_tv" to 0xFF818CF8
            containsAny(lower, "视频", "录像", "电影", "video", "movie", "record") -> "videocam" to 0xFF2DD4BF
            containsAny(lower, "照片", "相机", "实拍", "camera", "dcim", "photo") -> "photo_camera" to 0xFF34D399
            containsAny(lower, "微信", "weixin", "wechat", "qq", "telegram") -> "folder" to 0xFF38BDF8
            else -> "folder" to autoColors[sortOrder % autoColors.size]
        }

        val suggestNoMedia = existingNoMedia || isPrivate ||
            containsAny(lower, "表情", "斗图", "sticker", "meme", "emoji")

        return CategoryTarget(
            id = 0L,
            name = folderName,
            disguisedName = if (isPrivate) "系统归档" else folderName,
            targetPath = file.absolutePath,
            iconKey = iconAndColor.first,
            colorHex = iconAndColor.second,
            createNoMedia = suggestNoMedia,
            isPrivate = isPrivate,
            sortOrder = sortOrder,
            gestureDirection = null
        )
    }

    fun inspectStatus(targetPath: String, countMedia: (File) -> Int): CategoryFolderStatus {
        val dir = File(targetPath)
        if (!dir.exists() || !dir.isDirectory) {
            return CategoryFolderStatus(exists = false, mediaCount = 0, hasNoMedia = false)
        }
        return CategoryFolderStatus(
            exists = true,
            mediaCount = countMedia(dir),
            hasNoMedia = File(dir, ".nomedia").exists()
        )
    }

    fun isLegacyOrDefaultPresetPath(targetPath: String): Boolean {
        val norm = targetPath.replace('\\', '/')
        return norm.contains("/Pictures/MediaSieve/") ||
            norm.contains("/Movies/MediaSieve/") ||
            norm.contains("/Pictures/Rayline/") ||
            norm.contains("/Movies/Rayline/")
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean {
        return needles.any { haystack.contains(it) }
    }
}
