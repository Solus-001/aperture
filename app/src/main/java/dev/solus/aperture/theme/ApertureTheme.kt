package dev.solus.aperture.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.ThemeId

/**
 * Pure helper determining whether the resolved theme is dark.
 */
fun resolveIsDarkTheme(
    themeId: ThemeId,
    darkModeOption: DarkModeOption,
    systemInDarkTheme: Boolean,
): Boolean {
    return if (themeId == ThemeId.MATERIAL_YOU) {
        when (darkModeOption) {
            DarkModeOption.SYSTEM -> systemInDarkTheme
            DarkModeOption.DARK -> true
            DarkModeOption.LIGHT -> false
        }
    } else {
        builtInThemePalette(themeId).isDark
    }
}

/**
 * Applies true OLED pure-black background and subtle elevated carbon containers
 * to any dark Material 3 [ColorScheme].
 */
fun applyAmoledBlack(scheme: ColorScheme): ColorScheme = scheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0D),
    surfaceContainer = Color(0xFF131319),
    surfaceContainerHigh = Color(0xFF1B1B23),
    surfaceContainerHighest = Color(0xFF252530),
    surfaceVariant = Color(0xFF17171E),
)

/**
 * Adapts [ApertureExtendedColors] for OLED pure-black backgrounds with crisp hairline dividers
 * and subtly legible extruded rims (`#1B1B24` / `#282834`, never muddy).
 */
fun applyAmoledBlack(extended: ApertureExtendedColors): ApertureExtendedColors = extended.copy(
    glassSurface = Color(0xE00A0A0E),
    cardBorder = Color(0x992C2C38),
    playerScrim = Color(0xCC000000),
    clayHighlight = Color(0xB82E2E3C),
    clayShadow = Color(0xB8000000),
    clayExtrusion = Color(0xFF1B1B24),
    clayWellBg = Color(0xFF09090D),
    clayWellShadow = Color(0xD9000000),
    claySpecular = Color(0x2BFFFFFF),
)

/**
 * Root theme composable for Aperture.
 *
 * Supports:
 * - True Android 12+ Material You dynamic wallpaper theming (with curated API 26–30 fallback)
 * - 15 handcrafted built-in themes (Gruvbox, Catppuccin, Tokyo Night, Rosé Pine, Nord, Dracula,
 *   Kanagawa Wave, Everforest Dark)
 * - OLED Pure Black mode for any dark theme
 * - Tactile Extrusion Claymorphism surfaces, sculpted buttons, and concave wells
 * - Liquid-smooth animated color morphing across theme switches (respecting [reduceMotion])
 * - Automatic system status & navigation bar light/dark icon synchronization
 */
@Composable
fun ApertureTheme(
    themeId: ThemeId = ThemeId.MATERIAL_YOU,
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    amoledBlack: Boolean = false,
    reduceMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    tactileClayEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveIsDarkTheme(themeId, darkModeOption, systemDark)

    val rawScheme: ColorScheme
    val rawExtended: ApertureExtendedColors

    if (themeId == ThemeId.MATERIAL_YOU) {
        val fallbackScheme = if (isDark) MaterialYouFallbackDarkScheme else MaterialYouFallbackLightScheme
        val dynamicScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrDefault(fallbackScheme)
        } else {
            fallbackScheme
        }
        rawScheme = dynamicScheme
        rawExtended = deriveExtendedColors(dynamicScheme, isDark)
    } else {
        val palette = builtInThemePalette(themeId)
        rawScheme = palette.colorScheme
        rawExtended = palette.extended
    }

    val targetScheme = if (amoledBlack && isDark) applyAmoledBlack(rawScheme) else rawScheme
    val targetExtended = if (amoledBlack && isDark) applyAmoledBlack(rawExtended) else rawExtended

    val animatedScheme = if (reduceMotion) {
        targetScheme
    } else {
        animateColorScheme(targetScheme)
    }

    val animatedExtended = if (reduceMotion) {
        targetExtended
    } else {
        animateExtendedColors(targetExtended)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                val window = view.context.findActivity()?.window ?: return@runCatching
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalApertureColors provides animatedExtended,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalIsDarkTheme provides isDark,
        LocalTactileClayEnabled provides tactileClayEnabled,
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = ApertureTypography,
            shapes = ApertureShapes,
            content = content,
        )
    }
}

@Composable
private fun animateColorToken(target: Color, label: String): Color {
    return animateColorAsState(
        targetValue = target,
        animationSpec = ApertureMotion.colorTween(reduceMotion = false),
        label = label,
    ).value
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = animateColorToken(target.primary, "primary"),
    onPrimary = animateColorToken(target.onPrimary, "onPrimary"),
    primaryContainer = animateColorToken(target.primaryContainer, "primaryContainer"),
    onPrimaryContainer = animateColorToken(target.onPrimaryContainer, "onPrimaryContainer"),
    secondary = animateColorToken(target.secondary, "secondary"),
    onSecondary = animateColorToken(target.onSecondary, "onSecondary"),
    secondaryContainer = animateColorToken(target.secondaryContainer, "secondaryContainer"),
    onSecondaryContainer = animateColorToken(target.onSecondaryContainer, "onSecondaryContainer"),
    tertiary = animateColorToken(target.tertiary, "tertiary"),
    onTertiary = animateColorToken(target.onTertiary, "onTertiary"),
    tertiaryContainer = animateColorToken(target.tertiaryContainer, "tertiaryContainer"),
    onTertiaryContainer = animateColorToken(target.onTertiaryContainer, "onTertiaryContainer"),
    background = animateColorToken(target.background, "background"),
    onBackground = animateColorToken(target.onBackground, "onBackground"),
    surface = animateColorToken(target.surface, "surface"),
    onSurface = animateColorToken(target.onSurface, "onSurface"),
    surfaceVariant = animateColorToken(target.surfaceVariant, "surfaceVariant"),
    onSurfaceVariant = animateColorToken(target.onSurfaceVariant, "onSurfaceVariant"),
    surfaceTint = animateColorToken(target.surfaceTint, "surfaceTint"),
    inverseSurface = animateColorToken(target.inverseSurface, "inverseSurface"),
    inverseOnSurface = animateColorToken(target.inverseOnSurface, "inverseOnSurface"),
    inversePrimary = animateColorToken(target.inversePrimary, "inversePrimary"),
    error = animateColorToken(target.error, "error"),
    onError = animateColorToken(target.onError, "onError"),
    errorContainer = animateColorToken(target.errorContainer, "errorContainer"),
    onErrorContainer = animateColorToken(target.onErrorContainer, "onErrorContainer"),
    outline = animateColorToken(target.outline, "outline"),
    outlineVariant = animateColorToken(target.outlineVariant, "outlineVariant"),
    surfaceBright = animateColorToken(target.surfaceBright, "surfaceBright"),
    surfaceDim = animateColorToken(target.surfaceDim, "surfaceDim"),
    surfaceContainerLowest = animateColorToken(target.surfaceContainerLowest, "surfaceContainerLowest"),
    surfaceContainerLow = animateColorToken(target.surfaceContainerLow, "surfaceContainerLow"),
    surfaceContainer = animateColorToken(target.surfaceContainer, "surfaceContainer"),
    surfaceContainerHigh = animateColorToken(target.surfaceContainerHigh, "surfaceContainerHigh"),
    surfaceContainerHighest = animateColorToken(target.surfaceContainerHighest, "surfaceContainerHighest"),
)

@Composable
private fun animateExtendedColors(target: ApertureExtendedColors): ApertureExtendedColors =
    ApertureExtendedColors(
        accentGlow = animateColorToken(target.accentGlow, "accentGlow"),
        seekbarActive = animateColorToken(target.seekbarActive, "seekbarActive"),
        seekbarBuffered = animateColorToken(target.seekbarBuffered, "seekbarBuffered"),
        seekbarTrack = animateColorToken(target.seekbarTrack, "seekbarTrack"),
        codecBadgeBg = animateColorToken(target.codecBadgeBg, "codecBadgeBg"),
        codecBadgeFg = animateColorToken(target.codecBadgeFg, "codecBadgeFg"),
        cardBorder = animateColorToken(target.cardBorder, "cardBorder"),
        glassSurface = animateColorToken(target.glassSurface, "glassSurface"),
        glassBorder = animateColorToken(target.glassBorder, "glassBorder"),
        success = animateColorToken(target.success, "success"),
        warning = animateColorToken(target.warning, "warning"),
        favoriteHeart = animateColorToken(target.favoriteHeart, "favoriteHeart"),
        eqBarStart = animateColorToken(target.eqBarStart, "eqBarStart"),
        eqBarEnd = animateColorToken(target.eqBarEnd, "eqBarEnd"),
        playerScrim = animateColorToken(target.playerScrim, "playerScrim"),
        clayHighlight = animateColorToken(target.clayHighlight, "clayHighlight"),
        clayShadow = animateColorToken(target.clayShadow, "clayShadow"),
        clayExtrusion = animateColorToken(target.clayExtrusion, "clayExtrusion"),
        clayWellBg = animateColorToken(target.clayWellBg, "clayWellBg"),
        clayWellShadow = animateColorToken(target.clayWellShadow, "clayWellShadow"),
        claySpecular = animateColorToken(target.claySpecular, "claySpecular"),
    )

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
