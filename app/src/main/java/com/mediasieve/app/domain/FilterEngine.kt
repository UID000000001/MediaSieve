package com.mediasieve.app.domain

import com.mediasieve.app.data.model.AiFilter
import com.mediasieve.app.data.model.ExifFilter
import com.mediasieve.app.data.model.FileSizeBucket
import com.mediasieve.app.data.model.FilterState
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.ResolutionTier
import com.mediasieve.app.data.model.SmartBucket
import com.mediasieve.app.data.model.SortOption
import com.mediasieve.app.data.model.VideoDurationBucket

/**
 * Pure Kotlin filtering, searching, bucket-counting, and sorting engine.
 */
object FilterEngine {

    fun countBuckets(items: List<MediaItem>): Map<SmartBucket, Int> {
        val counts = LinkedHashMap<SmartBucket, Int>()
        SmartBucket.entries.forEach { counts[it] = 0 }
        items.forEach { item ->
            counts[item.smartBucket] = (counts[item.smartBucket] ?: 0) + 1
        }
        return counts
    }

    fun apply(items: List<MediaItem>, filter: FilterState): List<MediaItem> {
        val query = filter.searchQuery.trim()
        val compiledRegex = compileSearchPattern(query)
        val orTerms = if (compiledRegex == null && query.isNotEmpty()) {
            query.split("|", " ", "，", ",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        val filtered = items.asSequence()
            .filter { item ->
                filter.selectedBucket == null || item.smartBucket == filter.selectedBucket
            }
            .filter { item ->
                filter.mediaTypes.isEmpty() || item.mediaType in filter.mediaTypes
            }
            .filter { item ->
                filter.orientations.isEmpty() || item.orientation in filter.orientations
            }
            .filter { item ->
                matchesResolutionTier(item, filter.resolutionTier)
            }
            .filter { item ->
                matchesSizeBucket(item, filter.sizeBucket)
            }
            .filter { item ->
                matchesDurationBucket(item, filter.durationBucket)
            }
            .filter { item ->
                when (filter.exifFilter) {
                    ExifFilter.ANY -> true
                    ExifFilter.HAS_CAMERA_EXIF -> item.hasCameraExif || item.hasGps
                    ExifFilter.NO_CAMERA_EXIF -> !item.hasCameraExif && !item.hasGps
                }
            }
            .filter { item ->
                matchesAiFilter(item, filter.aiFilter)
            }
            .filter { item ->
                matchesSearch(item, compiledRegex, orTerms)
            }
            .toList()

        return sortItems(filtered, filter.sortOption)
    }

    private fun matchesResolutionTier(item: MediaItem, tier: ResolutionTier?): Boolean {
        if (tier == null) return true
        val minSide = item.minSide
        val maxSide = item.maxSide
        if (minSide == 0 && maxSide == 0) return false
        return when (tier) {
            ResolutionTier.SMALL -> maxSide < 720
            ResolutionTier.STANDARD -> maxSide >= 720 && minSide < 1080
            ResolutionTier.HD -> minSide in 1080..1439 && maxSide < 2560
            ResolutionTier.ULTRA_HD -> minSide >= 1440 || maxSide >= 2560
        }
    }

    private fun matchesSizeBucket(item: MediaItem, bucket: FileSizeBucket?): Boolean {
        if (bucket == null) return true
        val kb = 1024L
        val mb = 1024L * 1024L
        return when (bucket) {
            FileSizeBucket.TINY -> item.sizeBytes < 200L * kb
            FileSizeBucket.SMALL -> item.sizeBytes in (200L * kb) until (2L * mb)
            FileSizeBucket.MEDIUM -> item.sizeBytes in (2L * mb) until (20L * mb)
            FileSizeBucket.LARGE -> item.sizeBytes in (20L * mb) until (200L * mb)
            FileSizeBucket.HUGE -> item.sizeBytes >= 200L * mb
        }
    }

    private fun matchesDurationBucket(item: MediaItem, bucket: VideoDurationBucket?): Boolean {
        if (bucket == null) return true
        if (!item.isVideo) return false
        val sec = item.durationMs / 1000L
        return when (bucket) {
            VideoDurationBucket.SHORT -> sec in 0L..59L
            VideoDurationBucket.MEDIUM -> sec in 60L..599L
            VideoDurationBucket.ANIME -> sec in 900L..2100L
            VideoDurationBucket.LONG -> sec > 2100L
        }
    }

    private fun matchesAiFilter(item: MediaItem, aiFilter: AiFilter): Boolean {
        val ai = item.aiSignals
        return when (aiFilter) {
            AiFilter.ANY -> true
            AiFilter.HAS_FACE -> ai != null && ai.faceCount > 0
            AiFilter.HEAVY_TEXT -> ai != null && ai.hasHeavyText
            AiFilter.ANIME_ART_STYLE -> ai != null && (ai.isAnimeStyle || ai.visualAnimeScore >= 0.60f)
            AiFilter.SCENERY -> ai != null && ai.hasScenery
            AiFilter.SENSITIVE_HINT -> ai != null && ai.hasSensitiveHint
            AiFilter.VISUAL_ANIME -> ai != null && ai.visualAnalyzed && ai.visualAnimeScore >= 0.60f
            AiFilter.VISUAL_SCREENSHOT -> ai != null && ai.visualAnalyzed && ai.visualScreenshotScore >= 0.62f
            AiFilter.VISUAL_PHOTO -> ai != null && ai.visualAnalyzed && ai.visualPhotoScore >= 0.62f
            AiFilter.VISUAL_VIVID -> ai != null && ai.visualTags.any { it.contains("高饱和") }
            AiFilter.ANALYZED_ONLY -> ai != null
            AiFilter.UNANALYZED_ONLY -> ai == null
        }
    }

    private fun compileSearchPattern(query: String): Regex? {
        if (query.length >= 2 && query.startsWith("/") && query.endsWith("/")) {
            val body = query.substring(1, query.length - 1)
            return runCatching { Regex(body, RegexOption.IGNORE_CASE) }.getOrNull()
        }
        return null
    }

    private fun matchesSearch(
        item: MediaItem,
        regex: Regex?,
        orTerms: List<String>
    ): Boolean {
        if (regex == null && orTerms.isEmpty()) return true
        val searchable = buildString {
            append(item.name)
            append(' ')
            append(item.extension)
            append(' ')
            append(item.cameraModel.orEmpty())
            append(' ')
            append(item.bucketReason)
            if (item.aiSignals != null) {
                append(' ')
                append(item.aiSignals.labels.joinToString(" "))
                if (item.aiSignals.visualTags.isNotEmpty()) {
                    append(' ')
                    append(item.aiSignals.visualTags.joinToString(" "))
                }
            }
        }
        if (regex != null) {
            return regex.containsMatchIn(searchable)
        }
        val lower = searchable.lowercase()
        return orTerms.any { term -> lower.contains(term) }
    }

    private fun sortItems(items: List<MediaItem>, sortOption: SortOption): List<MediaItem> {
        return when (sortOption) {
            SortOption.DATE_DESC -> items.sortedByDescending { it.lastModifiedMs }
            SortOption.DATE_ASC -> items.sortedBy { it.lastModifiedMs }
            SortOption.SIZE_DESC -> items.sortedByDescending { it.sizeBytes }
            SortOption.SIZE_ASC -> items.sortedBy { it.sizeBytes }
            SortOption.DURATION_DESC -> items.sortedWith(
                compareByDescending<MediaItem> { it.durationMs }.thenByDescending { it.lastModifiedMs }
            )
            SortOption.RESOLUTION_DESC -> items.sortedWith(
                compareByDescending<MediaItem> { it.width.toLong() * it.height.toLong() }
                    .thenByDescending { it.sizeBytes }
            )
            SortOption.NAME_ASC -> items.sortedBy { it.name.lowercase() }
            SortOption.SMART_BUCKET -> items.sortedWith(
                compareBy<MediaItem> { it.smartBucket.ordinal }.thenByDescending { it.lastModifiedMs }
            )
        }
    }
}
