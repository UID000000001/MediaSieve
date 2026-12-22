package com.mediasieve.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ObsidianBg = Color(0xFF0F1117)
val SurfaceCard = Color(0xFF171B24)
val SurfaceElevated = Color(0xFF202634)
val SurfaceOutline = Color(0xFF2D3548)

val MintPrimary = Color(0xFF34D399)
val OnMintPrimary = Color(0xFF06281C)
val MintContainer = Color(0xFF10382B)

val VioletSecondary = Color(0xFFA78BFA)
val AmberAccent = Color(0xFFFBBF24)
val RoseDanger = Color(0xFFFB7185)
val SkyInfo = Color(0xFF38BDF8)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val MediaSieveDarkScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = OnMintPrimary,
    primaryContainer = MintContainer,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = VioletSecondary,
    onSecondary = Color(0xFF1E1038),
    secondaryContainer = Color(0xFF2B2246),
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = AmberAccent,
    onTertiary = Color(0xFF291B02),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceOutline,
    outlineVariant = Color(0xFF222836),
    error = RoseDanger,
    onError = Color(0xFF2B070E),
    errorContainer = Color(0xFF42121D),
    onErrorContainer = Color(0xFFFFD9DF)
)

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
fun MediaSieveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MediaSieveDarkScheme,
        typography = MediaSieveTypography,
        content = content
    )
}
