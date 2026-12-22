package com.mediasieve.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector

data class IconChoice(val key: String, val label: String, val icon: ImageVector)

object CategoryIcons {
    val allChoices: List<IconChoice> = listOf(
        IconChoice("photo_camera", "相机照片", Icons.Rounded.PhotoCamera),
        IconChoice("wallpaper", "壁纸", Icons.Rounded.Wallpaper),
        IconChoice("screenshot", "截屏", Icons.Rounded.Screenshot),
        IconChoice("emoji", "表情包", Icons.Rounded.EmojiEmotions),
        IconChoice("palette", "二次元/插画", Icons.Rounded.Palette),
        IconChoice("lock", "私密保险箱", Icons.Rounded.Lock),
        IconChoice("videocam", "拍摄视频", Icons.Rounded.Videocam),
        IconChoice("live_tv", "动漫/番剧", Icons.Rounded.LiveTv),
        IconChoice("movie", "下载视频", Icons.Rounded.Movie),
        IconChoice("image", "图片", Icons.Rounded.Image),
        IconChoice("favorite", "收藏", Icons.Rounded.Favorite),
        IconChoice("star", "精选", Icons.Rounded.Star),
        IconChoice("sparkles", "AI/特别", Icons.Rounded.AutoAwesome),
        IconChoice("archive", "归档", Icons.Rounded.Archive),
        IconChoice("folder", "文件夹", Icons.Rounded.Folder)
    )

    val colorPalette: List<Long> = listOf(
        0xFF34D399,
        0xFFA78BFA,
        0xFF60A5FA,
        0xFFFBBF24,
        0xFFF472B6,
        0xFFFB7185,
        0xFF2DD4BF,
        0xFF818CF8,
        0xFF38BDF8,
        0xFFFB923C,
        0xFF94A3B8
    )

    fun resolve(key: String): ImageVector {
        return allChoices.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Folder
    }
}
