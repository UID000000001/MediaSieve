package com.mediasieve.app

import com.mediasieve.app.ui.theme.ThemeColorEngine
import com.mediasieve.app.ui.theme.ThemeMode
import com.mediasieve.app.ui.theme.ThemePresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorEngineTest {

    @Test
    fun `resolves light, dark, system, and auto-by-background modes accurately`() {
        assertFalse(ThemeColorEngine.resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true, hasCustomBackground = true, backgroundIsDark = true))
        assertTrue(ThemeColorEngine.resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = false, hasCustomBackground = true, backgroundIsDark = false))

        assertTrue(ThemeColorEngine.resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true, hasCustomBackground = false, backgroundIsDark = false))
        assertFalse(ThemeColorEngine.resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false, hasCustomBackground = false, backgroundIsDark = true))

        // Auto-by-background follows wallpaper luminance when custom background is present
        assertFalse(ThemeColorEngine.resolveDarkTheme(ThemeMode.AUTO_BY_BACKGROUND, systemInDarkTheme = true, hasCustomBackground = true, backgroundIsDark = false))
        assertTrue(ThemeColorEngine.resolveDarkTheme(ThemeMode.AUTO_BY_BACKGROUND, systemInDarkTheme = false, hasCustomBackground = true, backgroundIsDark = true))
        // Falls back to system when no custom background is set
        assertFalse(ThemeColorEngine.resolveDarkTheme(ThemeMode.AUTO_BY_BACKGROUND, systemInDarkTheme = false, hasCustomBackground = false, backgroundIsDark = true))
    }

    @Test
    fun `luminance detection and adaptive scrim mismatch protection work correctly`() {
        assertTrue(ThemeColorEngine.isDarkColor(0xFF101828L))
        assertFalse(ThemeColorEngine.isDarkColor(0xFFF8FAACL))

        // Matching brightness keeps base scrim
        val matched = ThemeColorEngine.computeAdaptiveScrimAlpha(
            baseScrimAlpha = 0.30f,
            isDarkTheme = true,
            backgroundIsDark = true
        )
        assertEquals(0.30f, matched, 0.001f)

        // Mismatched brightness (Light mode over dark wallpaper) boosts wash alpha to protect text contrast
        val mismatched = ThemeColorEngine.computeAdaptiveScrimAlpha(
            baseScrimAlpha = 0.25f,
            isDarkTheme = false,
            backgroundIsDark = true
        )
        assertTrue("Expected boosted scrim >= 0.56, got $mismatched", mismatched >= 0.56f)
    }

    @Test
    fun `generates harmonious light and dark tokens with translucent glass cards when background set`() {
        val lightTokens = ThemeColorEngine.generateTokens(
            seedColorArgb = ThemePresets.DEFAULT_ACCENT_HEX,
            isDark = false,
            hasCustomBackground = true,
            backgroundIsDark = false,
            baseScrimAlpha = 0.35f,
            cardOpacity = 0.80f
        )
        assertFalse(lightTokens.isDark)
        assertTrue(ThemeColorEngine.perceivedLuminance(lightTokens.backgroundArgb) > 0.85f)
        assertTrue(ThemeColorEngine.perceivedLuminance(lightTokens.onBackgroundArgb) < 0.25f)
        val lightSurfaceAlpha = (lightTokens.surfaceArgb ushr 24) and 0xFF
        assertTrue("Expected translucent surface alpha around 204, got $lightSurfaceAlpha", lightSurfaceAlpha in 195..215)

        val darkTokens = ThemeColorEngine.generateTokens(
            seedColorArgb = 0xFFEC4899L,
            isDark = true,
            hasCustomBackground = false,
            backgroundIsDark = true
        )
        assertTrue(darkTokens.isDark)
        assertTrue(ThemeColorEngine.perceivedLuminance(darkTokens.backgroundArgb) < 0.20f)
        assertTrue(ThemeColorEngine.perceivedLuminance(darkTokens.onBackgroundArgb) > 0.85f)
        assertEquals(0f, darkTokens.effectiveScrimAlpha, 0.001f)
        val solidSurfaceAlpha = (darkTokens.surfaceArgb ushr 24) and 0xFF
        assertEquals(255L, solidSurfaceAlpha)
    }
}
