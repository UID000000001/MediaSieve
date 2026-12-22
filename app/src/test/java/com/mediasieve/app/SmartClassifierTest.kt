package com.mediasieve.app

import com.mediasieve.app.data.ai.DeviceDisplayProfile
import com.mediasieve.app.data.ai.SmartClassifier
import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.SmartBucket
import org.junit.Assert.assertEquals
import org.junit.Test

class SmartClassifierTest {

    private val profile = DeviceDisplayProfile(widthPx = 1080, heightPx = 2400)

    @Test
    fun `classifies camera EXIF photo as REAL_PHOTO`() {
        val item = MediaItem(
            path = "/storage/Download/random_name.jpg",
            name = "random_name.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 4_500_000,
            lastModifiedMs = 1000L,
            width = 4032,
            height = 3024,
            hasCameraExif = true,
            cameraModel = "Pixel 9 Pro"
        )
        val res = SmartClassifier.classify(item, profile)
        assertEquals(SmartBucket.REAL_PHOTO, res.bucket)
    }

    @Test
    fun `classifies screenshot by filename and exact screen png`() {
        val byName = MediaItem(
            path = "/storage/Download/Screenshot_20261222_102030.png",
            name = "Screenshot_20261222_102030.png",
            extension = "png",
            mediaType = MediaType.IMAGE,
            sizeBytes = 900_000,
            lastModifiedMs = 1000L,
            width = 1080,
            height = 2400
        )
        assertEquals(SmartBucket.SCREENSHOT, SmartClassifier.classify(byName, profile).bucket)

        val byExactPng = byName.copy(name = "unnamed_capture_01.png")
        assertEquals(SmartBucket.SCREENSHOT, SmartClassifier.classify(byExactPng, profile).bucket)
    }

    @Test
    fun `classifies heavy-text chat image via AI as SCREENSHOT`() {
        val chatImg = MediaItem(
            path = "/storage/Download/mmexport170000123.jpg",
            name = "mmexport170000123.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 600_000,
            lastModifiedMs = 1000L,
            width = 1080,
            height = 1920,
            aiSignals = AiSignals(textCharCount = 120, hasHeavyText = true)
        )
        assertEquals(SmartBucket.SCREENSHOT, SmartClassifier.classify(chatImg, profile).bucket)
    }

    @Test
    fun `classifies desktop 4K and portrait JPG as WALLPAPER`() {
        val desktop4k = MediaItem(
            path = "/storage/Download/city_night.jpg",
            name = "city_night.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 3_200_000,
            lastModifiedMs = 1000L,
            width = 3840,
            height = 2160
        )
        assertEquals(SmartBucket.WALLPAPER, SmartClassifier.classify(desktop4k, profile).bucket)

        val mobileWp = desktop4k.copy(
            name = "aesthetic_sky.jpg",
            width = 1080,
            height = 2400
        )
        assertEquals(SmartBucket.WALLPAPER, SmartClassifier.classify(mobileWp, profile).bucket)
    }

    @Test
    fun `classifies GIF and small square sticker as MEME_STICKER`() {
        val gif = MediaItem(
            path = "/storage/Download/funny.gif",
            name = "funny.gif",
            extension = "gif",
            mediaType = MediaType.ANIMATED_IMAGE,
            sizeBytes = 850_000,
            lastModifiedMs = 1000L,
            width = 480,
            height = 480
        )
        assertEquals(SmartBucket.MEME_STICKER, SmartClassifier.classify(gif, profile).bucket)

        val smallSquare = MediaItem(
            path = "/storage/Download/ab12cd.jpg",
            name = "ab12cd.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 95_000,
            lastModifiedMs = 1000L,
            width = 500,
            height = 500
        )
        assertEquals(SmartBucket.MEME_STICKER, SmartClassifier.classify(smallSquare, profile).bucket)
    }

    @Test
    fun `classifies pixiv filename and AI cartoon signal as ANIME_ART`() {
        val pixiv = MediaItem(
            path = "/storage/Download/112233445_p0_master1200.jpg",
            name = "112233445_p0_master1200.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 1_100_000,
            lastModifiedMs = 1000L,
            width = 1200,
            height = 1700
        )
        assertEquals(SmartBucket.ANIME_ART, SmartClassifier.classify(pixiv, profile).bucket)

        val aiAnime = MediaItem(
            path = "/storage/Download/F9x8aBcXAAA.jpg",
            name = "F9x8aBcXAAA.jpg",
            extension = "jpg",
            mediaType = MediaType.IMAGE,
            sizeBytes = 1_400_000,
            lastModifiedMs = 1000L,
            width = 1440,
            height = 2048,
            aiSignals = AiSignals(labels = listOf("Cartoon", "Illustration"), isAnimeStyle = true)
        )
        assertEquals(SmartBucket.ANIME_ART, SmartClassifier.classify(aiAnime, profile).bucket)
    }

    @Test
    fun `distinguishes anime episodes, recorded videos, and downloaded short clips`() {
        val animeByDuration = MediaItem(
            path = "/storage/Download/video_991.mp4",
            name = "video_991.mp4",
            extension = "mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 350_000_000,
            lastModifiedMs = 1000L,
            width = 1920,
            height = 1080,
            durationMs = 24L * 60L * 1000L
        )
        assertEquals(SmartBucket.ANIME_EPISODE, SmartClassifier.classify(animeByDuration, profile).bucket)

        val animeBySubName = animeByDuration.copy(
            name = "[LoliHouse] Frieren - 01 [WebRip 1080p HEVC].mkv",
            extension = "mkv",
            durationMs = 0L
        )
        assertEquals(SmartBucket.ANIME_EPISODE, SmartClassifier.classify(animeBySubName, profile).bucket)

        val recorded = MediaItem(
            path = "/storage/Download/VID_20261222_153011.mp4",
            name = "VID_20261222_153011.mp4",
            extension = "mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 42_000_000,
            lastModifiedMs = 1000L,
            width = 1080,
            height = 1920,
            durationMs = 35_000L
        )
        assertEquals(SmartBucket.RECORDED_VIDEO, SmartClassifier.classify(recorded, profile).bucket)

        val douyinClip = MediaItem(
            path = "/storage/Download/douyin_731231.mp4",
            name = "douyin_731231.mp4",
            extension = "mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 12_000_000,
            lastModifiedMs = 1000L,
            width = 720,
            height = 1280,
            durationMs = 22_000L
        )
        assertEquals(SmartBucket.DOWNLOADED_VIDEO, SmartClassifier.classify(douyinClip, profile).bucket)
    }
}
