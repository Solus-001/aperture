package dev.solus.aperture

import androidx.compose.ui.graphics.Color
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.theme.AllBuiltInThemes
import dev.solus.aperture.theme.AllThemes
import dev.solus.aperture.theme.MaterialYouDescriptor
import dev.solus.aperture.theme.MaterialYouFallbackDarkScheme
import dev.solus.aperture.theme.MaterialYouFallbackLightScheme
import dev.solus.aperture.theme.ThemeFamily
import dev.solus.aperture.theme.applyAmoledBlack
import dev.solus.aperture.theme.builtInThemePalette
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.deriveClayTokens
import dev.solus.aperture.theme.deriveExtendedColors
import dev.solus.aperture.theme.descriptor
import dev.solus.aperture.theme.resolveIsDarkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemeSystemTest {

    @Test
    fun themeIdCatalogHasMaterialYouAndExactlyFifteenBuiltInThemes() {
        assertEquals(16, ThemeId.entries.size)
        assertEquals(ThemeId.MATERIAL_YOU, ThemeId.entries.first())
        assertEquals(15, ThemeId.builtInThemes.size)
        assertFalse(ThemeId.MATERIAL_YOU in ThemeId.builtInThemes)

        val expectedBuiltIns = setOf(
            ThemeId.GRUVBOX_DARK,
            ThemeId.GRUVBOX_LIGHT,
            ThemeId.CATPPUCCIN_MOCHA,
            ThemeId.CATPPUCCIN_MACCHIATO,
            ThemeId.CATPPUCCIN_FRAPPE,
            ThemeId.CATPPUCCIN_LATTE,
            ThemeId.TOKYO_NIGHT,
            ThemeId.TOKYO_NIGHT_STORM,
            ThemeId.ROSE_PINE,
            ThemeId.ROSE_PINE_MOON,
            ThemeId.ROSE_PINE_DAWN,
            ThemeId.NORD,
            ThemeId.DRACULA,
            ThemeId.KANAGAWA_WAVE,
            ThemeId.EVERFOREST_DARK,
        )
        assertEquals(expectedBuiltIns, ThemeId.builtInThemes.toSet())
    }

    @Test
    fun themeIdAndDarkModeOptionFromNameRoundTripsWithSafeFallbacks() {
        ThemeId.entries.forEach { id ->
            assertEquals(id, ThemeId.fromName(id.name))
        }
        assertEquals(ThemeId.MATERIAL_YOU, ThemeId.fromName(null))
        assertEquals(ThemeId.MATERIAL_YOU, ThemeId.fromName("UNKNOWN_THEME"))

        assertEquals(
            listOf(DarkModeOption.SYSTEM, DarkModeOption.LIGHT, DarkModeOption.DARK),
            DarkModeOption.entries,
        )
        DarkModeOption.entries.forEach { option ->
            assertEquals(option, DarkModeOption.fromName(option.name))
        }
        assertEquals(DarkModeOption.SYSTEM, DarkModeOption.fromName(null))
        assertEquals(DarkModeOption.SYSTEM, DarkModeOption.fromName("INVALID"))
    }

    @Test
    fun everyThemeDescriptorMapsCleanlyAndMatchesPolarity() {
        assertEquals(15, AllBuiltInThemes.size)
        assertEquals(16, AllThemes.size)
        assertEquals(MaterialYouDescriptor, AllThemes.first())
        assertEquals(ThemeId.builtInThemes.toSet(), AllBuiltInThemes.map { it.id }.toSet())
        assertEquals(ThemeId.entries.toSet(), AllThemes.map { it.id }.toSet())

        ThemeId.entries.forEach { id ->
            val desc = id.descriptor()
            assertEquals("Descriptor id mismatch for $id", id, desc.id)
            assertTrue("Display name blank for $id", desc.displayName.isNotBlank())
            assertTrue("Subtitle blank for $id", desc.subtitle.isNotBlank())
        }

        assertEquals(ThemeFamily.SYSTEM, ThemeId.MATERIAL_YOU.descriptor().family)

        ThemeId.builtInThemes.forEach { id ->
            val desc = id.descriptor()
            val palette = builtInThemePalette(id)
            assertNotEquals("Built-in theme $id should not be in SYSTEM family", ThemeFamily.SYSTEM, desc.family)
            assertEquals("Descriptor isDark mismatch for $id", palette.isDark, desc.isDark)
            assertEquals("ThemeId.isDarkPalette mismatch for $id", palette.isDark, id.isDarkPalette)
            assertEquals("ThemeId.isLightPalette mismatch for $id", !palette.isDark, id.isLightPalette)
        }

        // Verify the 3 light built-in themes and 12 dark built-in themes
        val lightThemes = ThemeId.builtInThemes.filter { it.isLightPalette }.toSet()
        assertEquals(
            setOf(ThemeId.GRUVBOX_LIGHT, ThemeId.CATPPUCCIN_LATTE, ThemeId.ROSE_PINE_DAWN),
            lightThemes,
        )
        assertEquals(12, ThemeId.builtInThemes.count { it.isDarkPalette })
    }

    @Test
    fun resolveIsDarkThemeRespectsDarkModeOptionForMaterialYouAndPaletteForBuiltIns() {
        assertTrue(resolveIsDarkTheme(ThemeId.MATERIAL_YOU, DarkModeOption.SYSTEM, systemInDarkTheme = true))
        assertFalse(resolveIsDarkTheme(ThemeId.MATERIAL_YOU, DarkModeOption.SYSTEM, systemInDarkTheme = false))
        assertTrue(resolveIsDarkTheme(ThemeId.MATERIAL_YOU, DarkModeOption.DARK, systemInDarkTheme = false))
        assertFalse(resolveIsDarkTheme(ThemeId.MATERIAL_YOU, DarkModeOption.LIGHT, systemInDarkTheme = true))

        ThemeId.builtInThemes.forEach { id ->
            val expectedDark = id.isDarkPalette
            for (option in DarkModeOption.entries) {
                for (sysDark in listOf(false, true)) {
                    assertEquals(
                        "Built-in theme $id should preserve inherent polarity under $option / sysDark=$sysDark",
                        expectedDark,
                        resolveIsDarkTheme(id, option, sysDark),
                    )
                }
            }
        }
    }

    @Test
    fun amoledBlackOverrideSetsTrueBlackSurfacesAndMaintainsHighContrastOnAllDarkThemes() {
        val darkSchemes = ThemeId.builtInThemes
            .filter { it.isDarkPalette }
            .map { it.name to builtInThemePalette(it) }

        assertEquals(12, darkSchemes.size)

        darkSchemes.forEach { (name, palette) ->
            val amoledScheme = applyAmoledBlack(palette.colorScheme)
            assertEquals("$name background must be true black", Color.Black, amoledScheme.background)
            assertEquals("$name surface must be true black", Color.Black, amoledScheme.surface)
            assertEquals("$name surfaceDim must be true black", Color.Black, amoledScheme.surfaceDim)
            assertEquals("$name surfaceContainerLowest must be true black", Color.Black, amoledScheme.surfaceContainerLowest)

            // Elevated carbon containers remain distinct from pure black for visual depth
            assertNotEquals("$name surfaceContainer must stay distinct from pure black", Color.Black, amoledScheme.surfaceContainer)
            assertNotEquals("$name surfaceContainerHigh must stay distinct from pure black", Color.Black, amoledScheme.surfaceContainerHigh)

            // Accents & primary foreground colors are preserved
            assertEquals("$name primary should be preserved", palette.colorScheme.primary, amoledScheme.primary)
            assertEquals("$name onBackground should be preserved", palette.colorScheme.onBackground, amoledScheme.onBackground)
            assertEquals("$name onSurface should be preserved", palette.colorScheme.onSurface, amoledScheme.onSurface)

            val bgContrast = wcagContrastRatio(amoledScheme.onBackground, amoledScheme.background)
            val surfaceContrast = wcagContrastRatio(amoledScheme.onSurface, amoledScheme.surface)
            assertTrue(
                "$name OLED onBackground/background contrast %.2f < 4.5".format(bgContrast),
                bgContrast >= 4.5,
            )
            assertTrue(
                "$name OLED onSurface/surface contrast %.2f < 4.5".format(surfaceContrast),
                surfaceContrast >= 4.5,
            )

            val amoledExtended = applyAmoledBlack(palette.extended)
            assertEquals("$name seekbarActive preserved", palette.extended.seekbarActive, amoledExtended.seekbarActive)
            assertEquals("$name codecBadgeFg preserved", palette.extended.codecBadgeFg, amoledExtended.codecBadgeFg)
            assertTrue("$name playerScrim stays dark", relativeLuminance(amoledExtended.playerScrim) < 0.05)
        }

        // Also check Material You dark fallback under OLED mode
        val myAmoled = applyAmoledBlack(MaterialYouFallbackDarkScheme)
        assertEquals(Color.Black, myAmoled.background)
        assertEquals(Color.Black, myAmoled.surface)
        assertTrue(wcagContrastRatio(myAmoled.onBackground, myAmoled.background) >= 4.5)
    }

    @Test
    fun allFifteenBuiltInThemesMeetWcagAaContrastRatios() {
        val failures = mutableListOf<String>()

        ThemeId.builtInThemes.forEach { id ->
            val palette = builtInThemePalette(id)
            val scheme = palette.colorScheme
            val ext = palette.extended
            val desc = id.descriptor()

            val pairs = listOf(
                "onBackground/background" to (scheme.onBackground to scheme.background),
                "onSurface/surface" to (scheme.onSurface to scheme.surface),
                "onPrimary/primary" to (scheme.onPrimary to scheme.primary),
                "onSecondary/secondary" to (scheme.onSecondary to scheme.secondary),
                "onTertiary/tertiary" to (scheme.onTertiary to scheme.tertiary),
                "onSurfaceVariant/surfaceVariant" to (scheme.onSurfaceVariant to scheme.surfaceVariant),
                "onPrimaryContainer/primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
                "onSecondaryContainer/secondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
                "onTertiaryContainer/tertiaryContainer" to (scheme.onTertiaryContainer to scheme.tertiaryContainer),
                "onError/error" to (scheme.onError to scheme.error),
                "onErrorContainer/errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
                "inverseOnSurface/inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
                "codecBadgeFg/codecBadgeBg" to (ext.codecBadgeFg to ext.codecBadgeBg),
                "descriptor previewText/previewBackground" to (desc.previewText to desc.previewBackground),
            )

            pairs.forEach { (label, colors) ->
                val ratio = wcagContrastRatio(colors.first, colors.second)
                if (ratio < 4.5) {
                    failures += "$id [$label]: contrast=%.2f (< 4.5:1)".format(ratio)
                }
            }
        }

        assertTrue(
            "WCAG AA contrast failures:\n${failures.joinToString("\n")}",
            failures.isEmpty(),
        )
    }

    @Test
    fun materialYouFallbackPalettesAndDerivedExtendedColorsMeetWcagAa() {
        val schemes = listOf(
            "MaterialYouFallbackDark" to (MaterialYouFallbackDarkScheme to true),
            "MaterialYouFallbackLight" to (MaterialYouFallbackLightScheme to false),
        )
        val failures = mutableListOf<String>()

        schemes.forEach { (name, pair) ->
            val (scheme, isDark) = pair
            val extended = deriveExtendedColors(scheme, isDark)

            val checks = listOf(
                "onBackground/background" to (scheme.onBackground to scheme.background),
                "onSurface/surface" to (scheme.onSurface to scheme.surface),
                "onPrimary/primary" to (scheme.onPrimary to scheme.primary),
                "onSecondary/secondary" to (scheme.onSecondary to scheme.secondary),
                "onTertiary/tertiary" to (scheme.onTertiary to scheme.tertiary),
                "onSurfaceVariant/surfaceVariant" to (scheme.onSurfaceVariant to scheme.surfaceVariant),
                "onError/error" to (scheme.onError to scheme.error),
                "codecBadgeFg/codecBadgeBg" to (extended.codecBadgeFg to extended.codecBadgeBg),
            )

            checks.forEach { (label, colors) ->
                val ratio = wcagContrastRatio(colors.first, colors.second)
                if (ratio < 4.5) {
                    failures += "$name [$label]: contrast=%.2f (< 4.5:1)".format(ratio)
                }
            }

            assertEquals(scheme.primary, extended.seekbarActive)
            assertEquals(scheme.primary, extended.eqBarStart)
            assertEquals(scheme.tertiary, extended.eqBarEnd)
        }

        assertTrue(
            "Material You fallback WCAG AA contrast failures:\n${failures.joinToString("\n")}",
            failures.isEmpty(),
        )
    }

    @Test
    fun tactileClayTokensAreCalibratedAcrossAllThemesAndAmoledMode() {
        fun assertAllSixClayTokensValid(label: String, ext: dev.solus.aperture.theme.ApertureExtendedColors) {
            assertTrue("$label clayHighlight alpha > 0", ext.clayHighlight.alpha > 0f)
            assertTrue("$label clayShadow alpha > 0", ext.clayShadow.alpha > 0f)
            assertTrue("$label clayExtrusion alpha > 0", ext.clayExtrusion.alpha > 0f)
            assertTrue("$label clayWellBg alpha > 0", ext.clayWellBg.alpha > 0f)
            assertTrue("$label clayWellShadow alpha > 0", ext.clayWellShadow.alpha > 0f)
            assertTrue("$label claySpecular alpha > 0", ext.claySpecular.alpha > 0f)
        }

        // Material You dark & light fallbacks
        val myDarkExt = deriveExtendedColors(MaterialYouFallbackDarkScheme, isDark = true)
        val myLightExt = deriveExtendedColors(MaterialYouFallbackLightScheme, isDark = false)
        assertAllSixClayTokensValid("MaterialYouFallbackDark", myDarkExt)
        assertAllSixClayTokensValid("MaterialYouFallbackLight", myLightExt)
        assertAllSixClayTokensValid("MaterialYouFallbackDark OLED", applyAmoledBlack(myDarkExt))

        // All 15 handcrafted built-in themes + OLED Pure Black on all 12 dark themes
        ThemeId.builtInThemes.forEach { id ->
            val palette = builtInThemePalette(id)
            val ext = palette.extended
            val derived = deriveClayTokens(palette.colorScheme, palette.isDark)

            assertEquals("$id clayHighlight should match derived token", derived.highlight, ext.clayHighlight)
            assertEquals("$id clayShadow should match derived token", derived.shadow, ext.clayShadow)
            assertEquals("$id clayExtrusion should match derived token", derived.extrusion, ext.clayExtrusion)
            assertEquals("$id clayWellBg should match derived token", derived.wellBg, ext.clayWellBg)
            assertEquals("$id clayWellShadow should match derived token", derived.wellShadow, ext.clayWellShadow)
            assertEquals("$id claySpecular should match derived token", derived.specular, ext.claySpecular)
            assertAllSixClayTokensValid(id.name, ext)

            if (palette.isDark) {
                val amoledExt = applyAmoledBlack(ext)
                assertAllSixClayTokensValid("${id.name} OLED", amoledExt)
                assertNotEquals("$id OLED clayExtrusion stays distinct from transparent", Color.Transparent, amoledExt.clayExtrusion)
                assertNotEquals("$id OLED clayWellBg stays distinct from transparent", Color.Transparent, amoledExt.clayWellBg)
            }
        }

        // Dynamic button/card extrusion & highlight helpers
        val primary = Color(0xFF7AA2F7)
        val darkExt = deriveClayExtrusionFor(primary, isDark = true)
        val lightExt = deriveClayExtrusionFor(primary, isDark = false)
        assertTrue(relativeLuminance(darkExt) < relativeLuminance(primary))
        assertTrue(relativeLuminance(lightExt) < relativeLuminance(primary))
        assertTrue(deriveClayHighlightFor(primary, isDark = true).alpha > 0f)
        assertEquals(Color.Transparent, deriveClayExtrusionFor(Color.Transparent, isDark = true))
        assertEquals(Color.Transparent, deriveClayHighlightFor(Color.Transparent, isDark = false))
    }

    private fun wcagContrastRatio(foreground: Color, background: Color): Double {
        val fgLum = relativeLuminance(foreground)
        val bgLum = relativeLuminance(background)
        val lighter = maxOf(fgLum, bgLum)
        val darker = minOf(fgLum, bgLum)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red.toDouble())
        val g = linearizeChannel(color.green.toDouble())
        val b = linearizeChannel(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearizeChannel(channel: Double): Double =
        if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
