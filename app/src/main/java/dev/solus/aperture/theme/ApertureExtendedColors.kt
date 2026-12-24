package dev.solus.aperture.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic media-player color tokens extending Material 3's [ColorScheme].
 *
 * Provides calibrated colors for cinema playback chrome, scrubbers, codec badges,
 * hairline borders, translucent glass overlays, and animated audio equalizers.
 */
@Immutable
data class ApertureExtendedColors(
    val accentGlow: Color,
    val seekbarActive: Color,
    val seekbarBuffered: Color,
    val seekbarTrack: Color,
    val codecBadgeBg: Color,
    val codecBadgeFg: Color,
    val cardBorder: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val success: Color,
    val warning: Color,
    val favoriteHeart: Color,
    val eqBarStart: Color,
    val eqBarEnd: Color,
    val playerScrim: Color,
)

internal val DefaultDarkExtendedColors = ApertureExtendedColors(
    accentGlow = Color(0x4D7AA2F7),
    seekbarActive = Color(0xFF7AA2F7),
    seekbarBuffered = Color(0x66C0CAF5),
    seekbarTrack = Color(0x33C0CAF5),
    codecBadgeBg = Color(0xFF24283B),
    codecBadgeFg = Color(0xFF7DCFFF),
    cardBorder = Color(0x33C0CAF5),
    glassSurface = Color(0xCC16161E),
    glassBorder = Color(0x29FFFFFF),
    success = Color(0xFF9ECE6A),
    warning = Color(0xFFE0AF68),
    favoriteHeart = Color(0xFFF7768E),
    eqBarStart = Color(0xFF7AA2F7),
    eqBarEnd = Color(0xFFBB9AF7),
    playerScrim = Color(0xB8000000),
)

/**
 * Derives balanced [ApertureExtendedColors] from any Material 3 [ColorScheme]
 * (used for Material You dynamic themes on Android 12+ and fallback palettes).
 */
fun deriveExtendedColors(
    colorScheme: ColorScheme,
    isDark: Boolean,
): ApertureExtendedColors {
    return if (isDark) {
        ApertureExtendedColors(
            accentGlow = colorScheme.primary.copy(alpha = 0.34f),
            seekbarActive = colorScheme.primary,
            seekbarBuffered = colorScheme.onSurface.copy(alpha = 0.34f),
            seekbarTrack = colorScheme.onSurface.copy(alpha = 0.16f),
            codecBadgeBg = colorScheme.secondaryContainer,
            codecBadgeFg = colorScheme.onSecondaryContainer,
            cardBorder = colorScheme.outlineVariant.copy(alpha = 0.55f),
            glassSurface = colorScheme.surfaceContainerLow.copy(alpha = 0.84f),
            glassBorder = colorScheme.onSurface.copy(alpha = 0.12f),
            success = Color(0xFF7ED99A),
            warning = Color(0xFFF4C368),
            favoriteHeart = Color(0xFFFF6B8A),
            eqBarStart = colorScheme.primary,
            eqBarEnd = colorScheme.tertiary,
            playerScrim = Color(0xBF050608),
        )
    } else {
        ApertureExtendedColors(
            accentGlow = colorScheme.primary.copy(alpha = 0.22f),
            seekbarActive = colorScheme.primary,
            seekbarBuffered = colorScheme.onSurface.copy(alpha = 0.28f),
            seekbarTrack = colorScheme.onSurface.copy(alpha = 0.13f),
            codecBadgeBg = colorScheme.secondaryContainer,
            codecBadgeFg = colorScheme.onSecondaryContainer,
            cardBorder = colorScheme.outlineVariant.copy(alpha = 0.72f),
            glassSurface = colorScheme.surfaceContainerLowest.copy(alpha = 0.86f),
            glassBorder = colorScheme.outline.copy(alpha = 0.20f),
            success = Color(0xFF1F7A45),
            warning = Color(0xFFB56E08),
            favoriteHeart = Color(0xFFD63259),
            eqBarStart = colorScheme.primary,
            eqBarEnd = colorScheme.tertiary,
            playerScrim = Color(0xB8080A0F),
        )
    }
}

val LocalApertureColors = staticCompositionLocalOf { DefaultDarkExtendedColors }

val LocalIsDarkTheme = staticCompositionLocalOf { true }

val MaterialTheme.apertureColors: ApertureExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalApertureColors.current
