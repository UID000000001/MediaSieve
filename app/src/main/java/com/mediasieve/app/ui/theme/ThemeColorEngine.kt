package com.mediasieve.app.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ThemeMode(val displayName: String, val description: String) {
    SYSTEM("跟随系统", "自动随手机系统的浅色/深色模式切换"),
    LIGHT("浅色模式", "清透明亮，适合白天阅读与批量筛选"),
    DARK("深色模式", "沉稳护眼，适合暗光环境与看图看片"),
    AUTO_BY_BACKGROUND("按背景自动适配", "浅色壁纸自动配浅色模式，深色壁纸自动配深色模式")
}

data class ThemePreset(
    val name: String,
    val colorHex: Long
)

object ThemePresets {
    const val DEFAULT_ACCENT_HEX = 0xFF3B82F6L // Refined Ocean Blue

    val all: List<ThemePreset> = listOf(
        ThemePreset("晴空蔚蓝", 0xFF3B82F6L),
        ThemePreset("紫藤暮霭", 0xFF8B5CF6L),
        ThemePreset("樱花粉黛", 0xFFEC4899L),
        ThemePreset("森野青岚", 0xFF10B981L),
        ThemePreset("海盐青碧", 0xFF06B6D4L),
        ThemePreset("暖阳琥珀", 0xFFF59E0BL),
        ThemePreset("绯红珊瑚", 0xFFF43F5EL),
        ThemePreset("极简石墨", 0xFF64748BL)
    )
}

data class GeneratedThemeTokens(
    val isDark: Boolean,
    val primaryArgb: Long,
    val onPrimaryArgb: Long,
    val primaryContainerArgb: Long,
    val onPrimaryContainerArgb: Long,
    val secondaryArgb: Long,
    val onSecondaryArgb: Long,
    val secondaryContainerArgb: Long,
    val onSecondaryContainerArgb: Long,
    val tertiaryArgb: Long,
    val onTertiaryArgb: Long,
    val backgroundArgb: Long,
    val onBackgroundArgb: Long,
    val surfaceArgb: Long,
    val onSurfaceArgb: Long,
    val surfaceVariantArgb: Long,
    val onSurfaceVariantArgb: Long,
    val outlineArgb: Long,
    val outlineVariantArgb: Long,
    val errorArgb: Long,
    val onErrorArgb: Long,
    val errorContainerArgb: Long,
    val onErrorContainerArgb: Long,
    val scrimTintArgb: Long,
    val effectiveScrimAlpha: Float
)

/**
 * Pure-Kotlin Monet-inspired dynamic color harmony & adaptive contrast engine.
 * Works deterministically in unit tests without Android runtime dependencies.
 */
object ThemeColorEngine {

    fun resolveDarkTheme(
        mode: ThemeMode,
        systemInDarkTheme: Boolean,
        hasCustomBackground: Boolean,
        backgroundIsDark: Boolean
    ): Boolean {
        return when (mode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> systemInDarkTheme
            ThemeMode.AUTO_BY_BACKGROUND -> {
                if (hasCustomBackground) backgroundIsDark else systemInDarkTheme
            }
        }
    }

    /**
     * Perceived sRGB relative luminance in [0.0, 1.0].
     */
    fun perceivedLuminance(argb: Long): Float {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    fun isDarkColor(argb: Long): Boolean = perceivedLuminance(argb) < 0.48f

    /**
     * Computes adaptive background overlay alpha so that even if a user forces
     * Light Mode over a dark wallpaper (or Dark Mode over a bright wallpaper),
     * typography and controls maintain clear contrast.
     */
    fun computeAdaptiveScrimAlpha(
        baseScrimAlpha: Float,
        isDarkTheme: Boolean,
        backgroundIsDark: Boolean
    ): Float {
        val clamped = baseScrimAlpha.coerceIn(0f, 0.85f)
        val mismatch = isDarkTheme != backgroundIsDark
        return if (mismatch) {
            // Boost wash/scrim gently when wallpaper brightness clashes with chosen theme mode
            max(clamped, 0.56f).coerceAtMost(0.88f)
        } else {
            clamped
        }
    }

    fun generateTokens(
        seedColorArgb: Long,
        isDark: Boolean,
        hasCustomBackground: Boolean,
        backgroundIsDark: Boolean,
        baseScrimAlpha: Float = 0.42f,
        cardOpacity: Float = 0.86f
    ): GeneratedThemeTokens {
        val hsl = argbToHsl(seedColorArgb)
        val hue = hsl[0]
        val sat = hsl[1]
        val effectiveSat = if (sat < 0.12f) 0.14f else sat.coerceIn(0.32f, 0.85f)
        val neutralSat = if (sat < 0.12f) 0.04f else (effectiveSat * 0.22f).coerceIn(0.05f, 0.16f)

        val secondaryHue = (hue + 30f) % 360f
        val tertiaryHue = (hue + 320f) % 360f

        val surfaceAlpha = if (hasCustomBackground) {
            (cardOpacity.coerceIn(0.55f, 1.0f) * 255f).toInt()
        } else {
            255
        }
        val surfaceVarAlpha = if (hasCustomBackground) {
            ((cardOpacity + 0.06f).coerceIn(0.60f, 0.96f) * 255f).toInt()
        } else {
            255
        }

        val effectiveScrim = if (hasCustomBackground) {
            computeAdaptiveScrimAlpha(baseScrimAlpha, isDark, backgroundIsDark)
        } else {
            0f
        }

        return if (isDark) {
            val primary = hslToArgb(hue, effectiveSat.coerceIn(0.42f, 0.88f), 0.72f)
            val onPrimary = if (perceivedLuminance(primary) > 0.52f) 0xFF0A1220L else 0xFFFFFFFFL
            val primaryContainer = hslToArgb(hue, (effectiveSat * 0.65f).coerceIn(0.25f, 0.65f), 0.24f)
            val onPrimaryContainer = hslToArgb(hue, (effectiveSat * 0.85f).coerceIn(0.45f, 0.92f), 0.90f)

            val secondary = hslToArgb(secondaryHue, (effectiveSat * 0.75f).coerceIn(0.30f, 0.78f), 0.75f)
            val onSecondary = 0xFF101524L
            val secondaryContainer = hslToArgb(secondaryHue, (effectiveSat * 0.50f).coerceIn(0.20f, 0.55f), 0.23f)
            val onSecondaryContainer = hslToArgb(secondaryHue, 0.70f, 0.89f)

            val tertiary = hslToArgb(tertiaryHue, (effectiveSat * 0.78f).coerceIn(0.35f, 0.82f), 0.76f)
            val onTertiary = 0xFF1A1014L

            val bg = hslToArgb(hue, neutralSat, 0.085f)
            val surface = withAlpha(hslToArgb(hue, neutralSat, 0.135f), surfaceAlpha)
            val surfaceVariant = withAlpha(hslToArgb(hue, (neutralSat * 1.15f).coerceAtMost(0.20f), 0.195f), surfaceVarAlpha)
            val outline = hslToArgb(hue, neutralSat, 0.30f)
            val outlineVariant = hslToArgb(hue, neutralSat, 0.22f)
            val scrimTint = hslToArgb(hue, (neutralSat * 0.9f), 0.06f)

            GeneratedThemeTokens(
                isDark = true,
                primaryArgb = primary,
                onPrimaryArgb = onPrimary,
                primaryContainerArgb = primaryContainer,
                onPrimaryContainerArgb = onPrimaryContainer,
                secondaryArgb = secondary,
                onSecondaryArgb = onSecondary,
                secondaryContainerArgb = secondaryContainer,
                onSecondaryContainerArgb = onSecondaryContainer,
                tertiaryArgb = tertiary,
                onTertiaryArgb = onTertiary,
                backgroundArgb = bg,
                onBackgroundArgb = 0xFFF2F5FAL,
                surfaceArgb = surface,
                onSurfaceArgb = 0xFFF2F5FAL,
                surfaceVariantArgb = surfaceVariant,
                onSurfaceVariantArgb = 0xFF9EAAC0L,
                outlineArgb = outline,
                outlineVariantArgb = outlineVariant,
                errorArgb = 0xFFFB7185L,
                onErrorArgb = 0xFF2C060FL,
                errorContainerArgb = 0xFF4A1422L,
                onErrorContainerArgb = 0xFFFFD9E0L,
                scrimTintArgb = scrimTint,
                effectiveScrimAlpha = effectiveScrim
            )
        } else {
            val primary = hslToArgb(hue, effectiveSat.coerceIn(0.45f, 0.85f), 0.44f)
            val onPrimary = if (perceivedLuminance(primary) > 0.62f) 0xFF0F172AL else 0xFFFFFFFFL
            val primaryContainer = hslToArgb(hue, (effectiveSat * 0.75f).coerceIn(0.30f, 0.80f), 0.90f)
            val onPrimaryContainer = hslToArgb(hue, (effectiveSat * 0.85f).coerceIn(0.40f, 0.85f), 0.20f)

            val secondary = hslToArgb(secondaryHue, (effectiveSat * 0.65f).coerceIn(0.28f, 0.72f), 0.46f)
            val onSecondary = 0xFFFFFFFFL
            val secondaryContainer = hslToArgb(secondaryHue, (effectiveSat * 0.55f).coerceIn(0.22f, 0.68f), 0.91f)
            val onSecondaryContainer = hslToArgb(secondaryHue, 0.65f, 0.22f)

            val tertiary = hslToArgb(tertiaryHue, (effectiveSat * 0.72f).coerceIn(0.32f, 0.76f), 0.46f)
            val onTertiary = 0xFFFFFFFFL

            val bg = hslToArgb(hue, (neutralSat * 0.85f).coerceAtMost(0.14f), 0.965f)
            val surface = withAlpha(hslToArgb(hue, (neutralSat * 0.55f).coerceAtMost(0.10f), 0.992f), surfaceAlpha)
            val surfaceVariant = withAlpha(hslToArgb(hue, (neutralSat * 0.95f).coerceAtMost(0.16f), 0.925f), surfaceVarAlpha)
            val outline = hslToArgb(hue, neutralSat, 0.76f)
            val outlineVariant = hslToArgb(hue, neutralSat, 0.86f)
            val scrimTint = hslToArgb(hue, (neutralSat * 0.7f).coerceAtMost(0.12f), 0.97f)

            GeneratedThemeTokens(
                isDark = false,
                primaryArgb = primary,
                onPrimaryArgb = onPrimary,
                primaryContainerArgb = primaryContainer,
                onPrimaryContainerArgb = onPrimaryContainer,
                secondaryArgb = secondary,
                onSecondaryArgb = onSecondary,
                secondaryContainerArgb = secondaryContainer,
                onSecondaryContainerArgb = onSecondaryContainer,
                tertiaryArgb = tertiary,
                onTertiaryArgb = onTertiary,
                backgroundArgb = bg,
                onBackgroundArgb = 0xFF111827L,
                surfaceArgb = surface,
                onSurfaceArgb = 0xFF111827L,
                surfaceVariantArgb = surfaceVariant,
                onSurfaceVariantArgb = 0xFF526075L,
                outlineArgb = outline,
                outlineVariantArgb = outlineVariant,
                errorArgb = 0xFFE11D48L,
                onErrorArgb = 0xFFFFFFFFL,
                errorContainerArgb = 0xFFFFE4E9L,
                onErrorContainerArgb = 0xFF6B0B24L,
                scrimTintArgb = scrimTint,
                effectiveScrimAlpha = effectiveScrim
            )
        }
    }

    fun argbToHsl(argb: Long): FloatArray {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToArgb(h: Float, s: Float, l: Float, alpha: Int = 255): Long {
        val normH = ((h % 360f) + 360f) % 360f
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs(((normH / 60f) % 2f) - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when {
            normH < 60f -> Triple(c, x, 0f)
            normH < 120f -> Triple(x, c, 0f)
            normH < 180f -> Triple(0f, c, x)
            normH < 240f -> Triple(0f, x, c)
            normH < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
        val a = alpha.coerceIn(0, 255)
        return (a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    private fun withAlpha(argb: Long, alpha: Int): Long {
        val a = alpha.coerceIn(0, 255).toLong() shl 24
        return a or (argb and 0x00FFFFFFL)
    }
}
