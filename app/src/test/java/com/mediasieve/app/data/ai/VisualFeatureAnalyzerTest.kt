package com.mediasieve.app.data.ai

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualFeatureAnalyzerTest {

    @Test
    fun detectsScreenshotOnCrispWhiteUiBands() {
        val w = 64
        val h = 64
        val pixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        // Draw dark text-like horizontal stripes on white UI background
        for (y in listOf(12, 14, 24, 26, 38, 40, 50, 52)) {
            for (x in 6 until 58 step 2) {
                pixels[y * w + x] = 0xFF111111.toInt()
            }
        }
        val res = VisualFeatureAnalyzer.analyzeArgbPixels(w, h, pixels)
        assertNotNull(res)
        assertTrue("Expected high screenshotScore, got ${res!!.screenshotScore}", res.screenshotScore >= 0.62f)
        assertTrue("Expected screenshot tag in ${res.tags}", res.tags.any { it.contains("截图") })
    }

    @Test
    fun detectsAnimeStyleOnVividCelShadedBlocks() {
        val w = 64
        val h = 64
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                pixels[y * w + x] = when {
                    x == 21 || x == 42 -> 0xFF101018.toInt() // crisp ink line
                    x < 21 -> 0xFFFF3388.toInt() // vivid cel pink
                    x < 42 -> 0xFF11AAFF.toInt() // vivid cel sky blue
                    else -> 0xFFFFCC11.toInt()   // vivid cel gold
                }
            }
        }
        val res = VisualFeatureAnalyzer.analyzeArgbPixels(w, h, pixels)
        assertNotNull(res)
        assertTrue("Expected high animeScore, got ${res!!.animeScore}", res.animeScore >= 0.60f)
        assertTrue("Expected anime tag in ${res.tags}", res.tags.any { it.contains("二次元") })
    }

    @Test
    fun detectsNaturalPhotoOnSmoothMutedGradient() {
        val w = 64
        val h = 64
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val r = (95 + (x * 1.1f).toInt()).coerceIn(0, 220)
                val g = (105 + (y * 1.0f).toInt()).coerceIn(0, 220)
                val b = (90 + ((x + y) * 0.6f).toInt()).coerceIn(0, 210)
                pixels[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val res = VisualFeatureAnalyzer.analyzeArgbPixels(w, h, pixels)
        assertNotNull(res)
        assertTrue("Expected high photoScore, got ${res!!.photoScore}", res.photoScore >= 0.62f)
        assertTrue("Expected photo tag in ${res.tags}", res.tags.any { it.contains("实拍") })
    }
}
