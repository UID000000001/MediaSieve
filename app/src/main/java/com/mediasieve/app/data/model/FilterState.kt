package com.mediasieve.app.data.model

enum class ResolutionTier(val displayName: String) {
    SMALL("小图 (<720p)"),
    STANDARD("标清 (720p-1080p)"),
    HD("高清 (1080p-2K)"),
    ULTRA_HD("超清 (≥2K/4K)")
}

enum class FileSizeBucket(val displayName: String) {
    TINY("极小 (<200KB)"),
    SMALL("较小 (200KB-2MB)"),
    MEDIUM("中等 (2-20MB)"),
    LARGE("较大 (20-200MB)"),
    HUGE("超大 (>200MB)")
}

enum class VideoDurationBucket(val displayName: String) {
    SHORT("短视频 (<1分钟)"),
    MEDIUM("中视频 (1-10分钟)"),
    ANIME("番剧长度 (15-35分钟)"),
    LONG("长片 (>35分钟)")
}

enum class ExifFilter(val displayName: String) {
    ANY("不限 EXIF"),
    HAS_CAMERA_EXIF("仅实拍(有相机EXIF)"),
    NO_CAMERA_EXIF("仅非实拍(无相机EXIF)")
}

enum class AiFilter(val displayName: String) {
    ANY("不限 AI/视觉特征"),
    HAS_FACE("含人脸"),
    HEAVY_TEXT("含大量文字/聊天图"),
    ANIME_ART_STYLE("绘画/卡通/二次元风"),
    SCENERY("风景/壁纸感"),
    SENSITIVE_HINT("AI 疑似敏感提示"),
    VISUAL_ANIME("视觉·疑似二次元/插画"),
    VISUAL_SCREENSHOT("视觉·疑似界面截图"),
    VISUAL_PHOTO("视觉·实拍画风"),
    VISUAL_VIVID("视觉·高饱和色彩"),
    ANALYZED_ONLY("仅已扫描(AI/视觉)"),
    UNANALYZED_ONLY("仅未扫描")
}

enum class SortOption(val displayName: String) {
    DATE_DESC("时间：新 → 旧"),
    DATE_ASC("时间：旧 → 新"),
    SIZE_DESC("体积：大 → 小"),
    SIZE_ASC("体积：小 → 大"),
    DURATION_DESC("时长：长 → 短"),
    RESOLUTION_DESC("分辨率：高 → 低"),
    NAME_ASC("文件名：A → Z"),
    SMART_BUCKET("按智能分类聚集")
}

data class FilterState(
    val selectedBucket: SmartBucket? = null,
    val mediaTypes: Set<MediaType> = emptySet(),
    val orientations: Set<MediaOrientation> = emptySet(),
    val resolutionTier: ResolutionTier? = null,
    val sizeBucket: FileSizeBucket? = null,
    val durationBucket: VideoDurationBucket? = null,
    val exifFilter: ExifFilter = ExifFilter.ANY,
    val aiFilter: AiFilter = AiFilter.ANY,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.DATE_DESC
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (mediaTypes.isNotEmpty()) count++
            if (orientations.isNotEmpty()) count++
            if (resolutionTier != null) count++
            if (sizeBucket != null) count++
            if (durationBucket != null) count++
            if (exifFilter != ExifFilter.ANY) count++
            if (aiFilter != AiFilter.ANY) count++
            if (searchQuery.isNotBlank()) count++
            return count
        }

    val hasAnyFilter: Boolean
        get() = selectedBucket != null || activeFilterCount > 0
}
