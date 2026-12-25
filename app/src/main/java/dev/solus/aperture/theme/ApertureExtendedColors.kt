package dev.solus.aperture.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Semantic media-player and Tactile Extrusion Claymorphism color tokens extending
 * Material 3's [ColorScheme].
 *
 * Provides calibrated colors for cinema playback chrome, scrubbers, codec badges,
 * hairline borders, translucent glass overlays, animated audio equalizers, and
 * sculpted 3D tactile clay surfaces & recessed wells.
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
    val clayHighlight: Color = Color(0x8C525C82),
    val clayShadow: Color = Color(0x8F07080D),
    val clayExtrusion: Color = Color(0xFF0B0C12),
    val clayWellBg: Color = Color(0xFF14151E),
    val clayWellShadow: Color = Color(0x80000000),
    val claySpecular: Color = Color(0x29E0E5FA),
)

/**
 * Subset of calibrated Tactile Extrusion Claymorphism lighting tokens derived from a [ColorScheme].
 */
@Immutable
data class ClayTokenSet(
    val highlight: Color,
    val shadow: Color,
    val extrusion: Color,
    val wellBg: Color,
    val wellShadow: Color,
    val specular: Color,
)

/**
 * Harmoniously derives Tactile Extrusion Claymorphism lighting & depth tokens from any
 * Material 3 [ColorScheme] (preserving each palette's warm/cool chromatic character).
 */
fun deriveClayTokens(
    colorScheme: ColorScheme,
    isDark: Boolean,
): ClayTokenSet {
    return if (isDark) {
        ClayTokenSet(
            highlight = lerp(colorScheme.surfaceContainerHighest, colorScheme.onSurface, 0.22f)
                .copy(alpha = 0.56f),
            shadow = lerp(colorScheme.background, Color.Black, 0.78f).copy(alpha = 0.56f),
            extrusion = lerp(colorScheme.surfaceContainerLowest, Color.Black, 0.44f),
            wellBg = lerp(colorScheme.surfaceContainerLowest, colorScheme.background, 0.40f),
            wellShadow = Color.Black.copy(alpha = 0.50f),
            specular = lerp(colorScheme.onSurface, Color.White, 0.50f).copy(alpha = 0.16f),
        )
    } else {
        ClayTokenSet(
            highlight = Color.White.copy(alpha = 0.88f),
            shadow = lerp(colorScheme.outline, colorScheme.onSurface, 0.32f).copy(alpha = 0.22f),
            extrusion = lerp(colorScheme.surfaceContainerHigh, colorScheme.outlineVariant, 0.58f),
            wellBg = lerp(colorScheme.surfaceDim, colorScheme.surfaceContainerHigh, 0.42f),
            wellShadow = lerp(colorScheme.outline, colorScheme.onSurface, 0.24f).copy(alpha = 0.24f),
            specular = Color.White.copy(alpha = 0.62f),
        )
    }
}

/**
 * Attaches theme-calibrated clay tokens to an [ApertureExtendedColors] instance.
 */
fun ApertureExtendedColors.withDerivedClay(
    colorScheme: ColorScheme,
    isDark: Boolean,
): ApertureExtendedColors {
    val clay = deriveClayTokens(colorScheme, isDark)
    return copy(
        clayHighlight = clay.highlight,
        clayShadow = clay.shadow,
        clayExtrusion = clay.extrusion,
        clayWellBg = clay.wellBg,
        clayWellShadow = clay.wellShadow,
        claySpecular = clay.specular,
    )
}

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
    clayHighlight = Color(0x8C525C82),
    clayShadow = Color(0x8F07080D),
    clayExtrusion = Color(0xFF0B0C12),
    clayWellBg = Color(0xFF14151E),
    clayWellShadow = Color(0x80000000),
    claySpecular = Color(0x29E0E5FA),
)

/**
 * Derives balanced [ApertureExtendedColors] (including tactile clay tokens) from any
 * Material 3 [ColorScheme] (used for Material You dynamic themes on Android 12+ and fallbacks).
 */
fun deriveExtendedColors(
    colorScheme: ColorScheme,
    isDark: Boolean,
): ApertureExtendedColors {
    val clay = deriveClayTokens(colorScheme, isDark)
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
            clayHighlight = clay.highlight,
            clayShadow = clay.shadow,
            clayExtrusion = clay.extrusion,
            clayWellBg = clay.wellBg,
            clayWellShadow = clay.wellShadow,
            claySpecular = clay.specular,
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
            clayHighlight = clay.highlight,
            clayShadow = clay.shadow,
            clayExtrusion = clay.extrusion,
            clayWellBg = clay.wellBg,
            clayWellShadow = clay.wellShadow,
            claySpecular = clay.specular,
        )
    }
}

val LocalApertureColors = staticCompositionLocalOf { DefaultDarkExtendedColors }

val LocalIsDarkTheme = staticCompositionLocalOf { true }

/**
 * Global toggle controlling Tactile Extrusion Claymorphism surfaces, extruded buttons,
 * and concave wells across Aperture. When false, components fall back to crisp flat Material 3 chrome.
 */
val LocalTactileClayEnabled = staticCompositionLocalOf { true }

val MaterialTheme.apertureColors: ApertureExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalApertureColors.current
