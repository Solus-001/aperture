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
    surfaceContainer = Color(0xFF121217),
    surfaceContainerHigh = Color(0xFF1A1A21),
    surfaceContainerHighest = Color(0xFF24242E),
    surfaceVariant = Color(0xFF16161C),
)

/**
 * Adapts [ApertureExtendedColors] for OLED pure-black backgrounds with crisp hairline dividers.
 */
fun applyAmoledBlack(extended: ApertureExtendedColors): ApertureExtendedColors = extended.copy(
    glassSurface = Color(0xE008080B),
    cardBorder = Color(0x8C2A2A35),
    playerScrim = Color(0xCC000000),
)

/**
 * Root theme composable for Aperture.
 *
 * Supports:
 * - True Android 12+ Material You dynamic wallpaper theming (with curated API 26–30 fallback)
 * - 15 handcrafted built-in themes (Gruvbox, Catppuccin, Tokyo Night, Rosé Pine, Nord, Dracula,
 *   Kanagawa Wave, Everforest Dark)
 * - OLED Pure Black mode for any dark theme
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
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveIsDarkTheme(themeId, darkModeOption, systemDark)

    val rawScheme: ColorScheme
    val rawExtended: ApertureExtendedColors

    if (themeId == ThemeId.MATERIAL_YOU) {
        val dynamicScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (isDark) MaterialYouFallbackDarkScheme else MaterialYouFallbackLightScheme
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
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalApertureColors provides animatedExtended,
        LocalReduceMotion provides reduceMotion,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalIsDarkTheme provides isDark,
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
    )

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
