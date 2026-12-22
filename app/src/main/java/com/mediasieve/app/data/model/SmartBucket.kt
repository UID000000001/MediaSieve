package com.mediasieve.app.data.model

enum class SmartBucket(
    val displayName: String,
    val shortName: String,
    val colorHex: Long,
    val iconKey: String,
    val description: String
) {
    REAL_PHOTO(
        displayName = "实拍照片",
        shortName = "实拍",
        colorHex = 0xFF34D399,
        iconKey = "photo_camera",
        description = "包含相机 EXIF 或常见相机命名规则的真实拍摄照片"
    ),
    SCREENSHOT(
        displayName = "屏幕截图",
        shortName = "截图",
        colorHex = 0xFF60A5FA,
        iconKey = "screenshot",
        description = "匹配截屏命名、屏幕长宽比或大量文字界面的截图"
    ),
    WALLPAPER(
        displayName = "高清壁纸",
        shortName = "壁纸",
        colorHex = 0xFFA78BFA,
        iconKey = "wallpaper",
        description = "高分辨率无相机 EXIF 且符合常见壁纸比例的图片"
    ),
    MEME_STICKER(
        displayName = "表情包/动图",
        shortName = "表情包",
        colorHex = 0xFFFBBF24,
        iconKey = "emoji",
        description = "GIF/WebP 动图、小尺寸低体积图或常见表情包命名"
    ),
    ANIME_ART(
        displayName = "二次元/插画",
        shortName = "二次元",
        colorHex = 0xFFF472B6,
        iconKey = "palette",
        description = "匹配 Pixiv/图站命名或 AI 端侧识别为绘画/卡通风格的图片"
    ),
    DOWNLOADED_IMAGE(
        displayName = "其他下载图",
        shortName = "下载图",
        colorHex = 0xFF94A3B8,
        iconKey = "image",
        description = "其他来源未知或待人工细分的静态图片"
    ),
    RECORDED_VIDEO(
        displayName = "拍摄视频",
        shortName = "拍视频",
        colorHex = 0xFF2DD4BF,
        iconKey = "videocam",
        description = "匹配相机录像命名或手机实拍特征的视频"
    ),
    ANIME_EPISODE(
        displayName = "动漫/长剧集",
        shortName = "动漫",
        colorHex = 0xFFFB7185,
        iconKey = "live_tv",
        description = "18~32 分钟番剧时长、长片、MKV 或字幕组命名视频"
    ),
    DOWNLOADED_VIDEO(
        displayName = "下载短视频",
        shortName = "短视频",
        colorHex = 0xFF38BDF8,
        iconKey = "movie",
        description = "社交平台/网页下载的短视频或中短视频"
    );

    val isVideoBucket: Boolean
        get() = this == RECORDED_VIDEO || this == ANIME_EPISODE || this == DOWNLOADED_VIDEO
}
