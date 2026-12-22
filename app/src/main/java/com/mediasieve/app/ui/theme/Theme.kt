package com.mediasieve.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mediasieve.app.data.prefs.AppSettings
import java.io.File

// Semantic accent colors that stay legible across both Light and Dark themes
val AmberAccent = Color(0xFFF59E0B)
val RoseDanger = Color(0xFFF43F5E)
val SkyInfo = Color(0xFF0EA5E9)
val VioletSecondary = Color(0xFF8B5CF6)

data class AppVisualContext(
    val isDark: Boolean = true,
    val hasCustomBackground: Boolean = false,
    val customBackgroundPath: String = "",
    val scrimTint: Color = Color(0xFF0F1117),
    val scrimAlpha: Float = 0f,
    val blurDp: Float = 0f,
    val cardOpacity: Float = 1f
) {
    /**
     * When a custom background is active, Scaffold containers become transparent so
     * the global background image + adaptive scrim shine softly behind translucent cards!
     */
    @Composable
    fun scaffoldContainerColor(): Color {
        return if (hasCustomBackground) Color.Transparent else MaterialTheme.colorScheme.background
    }

    @Composable
    fun topBarContainerColor(): Color {
        return if (hasCustomBackground) {
            MaterialTheme.colorScheme.surface.copy(alpha = (cardOpacity * 0.85f).coerceIn(0.45f, 0.90f))
        } else {
            MaterialTheme.colorScheme.background
        }
    }
}

val LocalAppVisualContext = staticCompositionLocalOf { AppVisualContext() }

private val MediaSieveTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun MediaSieveTheme(
    settings: AppSettings = AppSettings(),
    onResolvedDarkMode: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val hasValidBg = remember(settings.customBackgroundPath) {
        settings.customBackgroundPath.isNotBlank() && File(settings.customBackgroundPath).exists()
    }

    val isDark = ThemeColorEngine.resolveDarkTheme(
        mode = settings.themeMode,
        systemInDarkTheme = systemDark,
        hasCustomBackground = hasValidBg,
        backgroundIsDark = settings.backgroundIsDark
    )
    androidx.compose.runtime.LaunchedEffect(isDark) {
        onResolvedDarkMode(isDark)
    }

    val seedHex = if (settings.useBackgroundAccent && hasValidBg && settings.backgroundExtractedColors.isNotEmpty()) {
        settings.accentColorHex
    } else {
        settings.accentColorHex
    }

    val tokens = remember(
        seedHex,
        isDark,
        hasValidBg,
        settings.backgroundIsDark,
        settings.backgroundScrimAlpha,
        settings.cardOpacity
    ) {
        ThemeColorEngine.generateTokens(
            seedColorArgb = seedHex,
            isDark = isDark,
            hasCustomBackground = hasValidBg,
            backgroundIsDark = settings.backgroundIsDark,
            baseScrimAlpha = settings.backgroundScrimAlpha,
            cardOpacity = settings.cardOpacity
        )
    }

    val colorScheme = remember(tokens) {
        if (tokens.isDark) {
            darkColorScheme(
                primary = Color(tokens.primaryArgb),
                onPrimary = Color(tokens.onPrimaryArgb),
                primaryContainer = Color(tokens.primaryContainerArgb),
                onPrimaryContainer = Color(tokens.onPrimaryContainerArgb),
                secondary = Color(tokens.secondaryArgb),
                onSecondary = Color(tokens.onSecondaryArgb),
                secondaryContainer = Color(tokens.secondaryContainerArgb),
                onSecondaryContainer = Color(tokens.onSecondaryContainerArgb),
                tertiary = Color(tokens.tertiaryArgb),
                onTertiary = Color(tokens.onTertiaryArgb),
                background = Color(tokens.backgroundArgb),
                onBackground = Color(tokens.onBackgroundArgb),
                surface = Color(tokens.surfaceArgb),
                onSurface = Color(tokens.onSurfaceArgb),
                surfaceVariant = Color(tokens.surfaceVariantArgb),
                onSurfaceVariant = Color(tokens.onSurfaceVariantArgb),
                outline = Color(tokens.outlineArgb),
                outlineVariant = Color(tokens.outlineVariantArgb),
                error = Color(tokens.errorArgb),
                onError = Color(tokens.onErrorArgb),
                errorContainer = Color(tokens.errorContainerArgb),
                onErrorContainer = Color(tokens.onErrorContainerArgb)
            )
        } else {
            lightColorScheme(
                primary = Color(tokens.primaryArgb),
                onPrimary = Color(tokens.onPrimaryArgb),
                primaryContainer = Color(tokens.primaryContainerArgb),
                onPrimaryContainer = Color(tokens.onPrimaryContainerArgb),
                secondary = Color(tokens.secondaryArgb),
                onSecondary = Color(tokens.onSecondaryArgb),
                secondaryContainer = Color(tokens.secondaryContainerArgb),
                onSecondaryContainer = Color(tokens.onSecondaryContainerArgb),
                tertiary = Color(tokens.tertiaryArgb),
                onTertiary = Color(tokens.onTertiaryArgb),
                background = Color(tokens.backgroundArgb),
                onBackground = Color(tokens.onBackgroundArgb),
                surface = Color(tokens.surfaceArgb),
                onSurface = Color(tokens.onSurfaceArgb),
                surfaceVariant = Color(tokens.surfaceVariantArgb),
                onSurfaceVariant = Color(tokens.onSurfaceVariantArgb),
                outline = Color(tokens.outlineArgb),
                outlineVariant = Color(tokens.outlineVariantArgb),
                error = Color(tokens.errorArgb),
                onError = Color(tokens.onErrorArgb),
                errorContainer = Color(tokens.errorContainerArgb),
                onErrorContainer = Color(tokens.onErrorContainerArgb)
            )
        }
    }

    val visualContext = remember(
        tokens,
        hasValidBg,
        settings.customBackgroundPath,
        settings.backgroundBlurDp,
        settings.cardOpacity
    ) {
        AppVisualContext(
            isDark = tokens.isDark,
            hasCustomBackground = hasValidBg,
            customBackgroundPath = settings.customBackgroundPath,
            scrimTint = Color(tokens.scrimTintArgb),
            scrimAlpha = tokens.effectiveScrimAlpha,
            blurDp = settings.backgroundBlurDp,
            cardOpacity = settings.cardOpacity
        )
    }

    CompositionLocalProvider(LocalAppVisualContext provides visualContext) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MediaSieveTypography,
            content = content
        )
    }
}

/**
 * Renders the global custom background wallpaper + optional blur + adaptive
 * Light/Dark contrast scrim behind all screens seamlessly.
 */
@Composable
fun GlobalBackgroundCanvas(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val visual = LocalAppVisualContext.current
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (visual.hasCustomBackground) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(visual.customBackgroundPath))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (visual.blurDp > 0.5f) Modifier.blur(visual.blurDp.dp) else Modifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(visual.scrimTint.copy(alpha = visual.scrimAlpha))
            )
        }
        content()
    }
}
