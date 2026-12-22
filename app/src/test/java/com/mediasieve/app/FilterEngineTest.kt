package com.mediasieve.app

import com.mediasieve.app.data.model.AiFilter
import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.ExifFilter
import com.mediasieve.app.data.model.FileSizeBucket
import com.mediasieve.app.data.model.FilterState
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaOrientation
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.ResolutionTier
import com.mediasieve.app.data.model.SmartBucket
import com.mediasieve.app.data.model.SortOption
import com.mediasieve.app.data.model.VideoDurationBucket
import com.mediasieve.app.domain.FilterEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterEngineTest {

    private val sampleItems = listOf(
        MediaItem(
            path = "/d/IMG_001.jpg",
            name = "IMG_001.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 5_000_000,
            lastModifiedMs = 3000L,
            width = 4000,
            height = 3000,
            hasCameraExif = true,
            cameraModel = "Sony A7M4",
            aiSignals = AiSignals(faceCount = 2),
            smartBucket = SmartBucket.REAL_PHOTO
        ),
        MediaItem(
            path = "/d/pixiv_998877_p0.png",
            name = "pixiv_998877_p0.png",
            extension = "png",
            mediaType = MediaType.IMAGE,
            sizeBytes = 1_200_000,
            lastModifiedMs = 2000L,
            width = 1400,
            height = 2000,
            aiSignals = AiSignals(isAnimeStyle = true, labels = listOf("Cartoon")),
            smartBucket = SmartBucket.ANIME_ART
        ),
        MediaItem(
            path = "/d/meme.gif",
            name = "meme.gif",
            extension = "gif",
            mediaType = MediaType.ANIMATED_IMAGE,
            sizeBytes = 150_000,
            lastModifiedMs = 1000L,
            width = 400,
            height = 400,
            smartBucket = SmartBucket.MEME_STICKER
        ),
        MediaItem(
            path = "/d/ep01.mkv",
            name = "ep01.mkv",
            extension = "mkv",
            mediaType = MediaType.VIDEO,
            sizeBytes = 400_000_000,
            lastModifiedMs = 4000L,
            width = 1920,
            height = 1080,
            durationMs = 24L * 60L * 1000L,
            smartBucket = SmartBucket.ANIME_EPISODE
        )
    )

    @Test
    fun `filters by bucket, orientation, resolution, size, duration, exif and AI`() {
        val animeEpisodes = FilterEngine.apply(
            sampleItems,
            FilterState(durationBucket = VideoDurationBucket.ANIME)
        )
        assertEquals(listOf("/d/ep01.mkv"), animeEpisodes.map { it.path })

        val tinySquare = FilterEngine.apply(
            sampleItems,
            FilterState(
                orientations = setOf(MediaOrientation.SQUARE),
                sizeBucket = FileSizeBucket.TINY,
                resolutionTier = ResolutionTier.SMALL
            )
        )
        assertEquals(listOf("/d/meme.gif"), tinySquare.map { it.path })

        val facesWithExif = FilterEngine.apply(
            sampleItems,
            FilterState(exifFilter = ExifFilter.HAS_CAMERA_EXIF, aiFilter = AiFilter.HAS_FACE)
        )
        assertEquals(listOf("/d/IMG_001.jpg"), facesWithExif.map { it.path })

        val animeAi = FilterEngine.apply(
            sampleItems,
            FilterState(aiFilter = AiFilter.ANIME_ART_STYLE)
        )
        assertEquals(listOf("/d/pixiv_998877_p0.png"), animeAi.map { it.path })
    }

    @Test
    fun `supports OR keyword search, regex search, sorting, and bucket counting`() {
        val orSearch = FilterEngine.apply(
            sampleItems,
            FilterState(searchQuery = "pixiv|meme", sortOption = SortOption.NAME_ASC)
        )
        assertEquals(listOf("meme.gif", "pixiv_998877_p0.png"), orSearch.map { it.name })

        val regexSearch = FilterEngine.apply(
            sampleItems,
            FilterState(searchQuery = "/^IMG_\\d+/")
        )
        assertEquals(listOf("IMG_001.jpg"), regexSearch.map { it.name })

        val sortedBySize = FilterEngine.apply(
            sampleItems,
            FilterState(sortOption = SortOption.SIZE_DESC)
        )
        assertEquals("ep01.mkv", sortedBySize.first().name)
        assertEquals("meme.gif", sortedBySize.last().name)

        val counts = FilterEngine.countBuckets(sampleItems)
        assertEquals(1, counts[SmartBucket.REAL_PHOTO])
        assertEquals(1, counts[SmartBucket.ANIME_ART])
        assertEquals(1, counts[SmartBucket.MEME_STICKER])
        assertEquals(1, counts[SmartBucket.ANIME_EPISODE])
        assertEquals(0, counts[SmartBucket.SCREENSHOT])
    }
}
