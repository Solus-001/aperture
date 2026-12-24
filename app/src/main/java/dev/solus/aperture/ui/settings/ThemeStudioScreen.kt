package dev.solus.aperture.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.theme.AllBuiltInThemes
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.ThemeDescriptor
import dev.solus.aperture.theme.ThemeFamily
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.aperturePressScale
import dev.solus.aperture.theme.descriptor
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.ui.components.AnimatedEqBars
import dev.solus.aperture.ui.components.ApertureLogo
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SectionHeader

/**
 * Convenience overload wiring [ThemeStudioScreen] directly from [UserPreferences].
 */
@Composable
fun ThemeStudioScreen(
    preferences: UserPreferences,
    onSelectTheme: (ThemeId) -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemeStudioScreen(
        selectedThemeId = preferences.themeId,
        darkModeOption = preferences.darkModeOption,
        amoledBlack = preferences.amoledBlack,
        reduceMotion = preferences.reduceMotion,
        hapticsEnabled = preferences.hapticsEnabled,
        onSelectTheme = onSelectTheme,
        onSelectDarkMode = onSelectDarkMode,
        onToggleAmoledBlack = onToggleAmoledBlack,
        onToggleReduceMotion = onToggleReduceMotion,
        onToggleHaptics = onToggleHaptics,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

/**
 * Aperture Theme Studio — live theme workbench showcasing:
 * - Hero interactive mini media-deck preview reflecting the active theme in real time
 * - Featured Material You dynamic system card with System / Light / Dark pills
 * - OLED Pure Black, Reduced Motion, and Haptic Feedback craft toggles
 * - Filterable 2-column visual gallery of all 15 handcrafted built-in themes
 */
@Composable
fun ThemeStudioScreen(
    selectedThemeId: ThemeId,
    darkModeOption: DarkModeOption,
    amoledBlack: Boolean,
    reduceMotion: Boolean,
    hapticsEnabled: Boolean,
    onSelectTheme: (ThemeId) -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val activeDescriptor = selectedThemeId.descriptor()

    var selectedFamilyName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedFamily = selectedFamilyName?.let { name ->
        ThemeFamily.entries.firstOrNull { it.name == name }
    }

    val filteredThemes = remember(selectedFamily) {
        if (selectedFamily == null) {
            AllBuiltInThemes
        } else {
            AllBuiltInThemes.filter { it.family == selectedFamily }
        }
    }
    val themeRows = remember(filteredThemes) { filteredThemes.chunked(2) }
    val families = remember {
        listOf(
            ThemeFamily.GRUVBOX,
            ThemeFamily.CATPPUCCIN,
            ThemeFamily.TOKYO_NIGHT,
            ThemeFamily.ROSE_PINE,
            ThemeFamily.CLASSIC,
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Header
            item(key = "header") {
                ThemeStudioTopBar(
                    activeThemeName = activeDescriptor.displayName,
                    onNavigateBack = onNavigateBack,
                )
            }

            // Hero Live Preview Deck
            item(key = "hero_preview") {
                LiveThemePreviewDeck(
                    activeDescriptor = activeDescriptor,
                    amoledActive = amoledBlack && isDark,
                )
            }

            // Material You Featured Dynamic Card
            item(key = "material_you") {
                SectionHeader(
                    title = "System Dynamic",
                    subtitle = "Synchronize with Android wallpaper tones",
                    icon = Icons.Rounded.AutoAwesome,
                )
                Spacer(modifier = Modifier.height(10.dp))
                MaterialYouFeaturedCard(
                    isSelected = selectedThemeId == ThemeId.MATERIAL_YOU,
                    darkModeOption = darkModeOption,
                    onSelectMaterialYou = { onSelectTheme(ThemeId.MATERIAL_YOU) },
                    onSelectDarkMode = { mode ->
                        if (selectedThemeId != ThemeId.MATERIAL_YOU) {
                            onSelectTheme(ThemeId.MATERIAL_YOU)
                        }
                        onSelectDarkMode(mode)
                    },
                )
            }

            // Display & Motion Craft Toggles
            item(key = "craft_toggles") {
                SectionHeader(
                    title = "Display & Feel",
                    subtitle = "Fine-tune contrast, motion, and haptics",
                    icon = Icons.Rounded.Contrast,
                )
                Spacer(modifier = Modifier.height(10.dp))
                DisplayCraftTogglesCard(
                    amoledBlack = amoledBlack,
                    isDarkTheme = isDark,
                    reduceMotion = reduceMotion,
                    hapticsEnabled = hapticsEnabled,
                    onToggleAmoledBlack = onToggleAmoledBlack,
                    onToggleReduceMotion = onToggleReduceMotion,
                    onToggleHaptics = onToggleHaptics,
                )
            }

            // Built-in Themes Gallery Header + Family Filter Pills
            item(key = "gallery_header") {
                SectionHeader(
                    title = "Handcrafted Themes",
                    subtitle = "15 studio-calibrated cinema palettes",
                    count = AllBuiltInThemes.size,
                    icon = Icons.Rounded.Palette,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassPillButton(
                        onClick = { selectedFamilyName = null },
                        text = "All (${AllBuiltInThemes.size})",
                        selected = selectedFamily == null,
                    )
                    families.forEach { family ->
                        val familyCount = AllBuiltInThemes.count { it.family == family }
                        GlassPillButton(
                            onClick = {
                                selectedFamilyName = if (selectedFamily == family) null else family.name
                            },
                            text = "${family.label} ($familyCount)",
                            selected = selectedFamily == family,
                        )
                    }
                }
            }

            // 2-Column Visual Gallery of 15 Handcrafted Themes
            itemsIndexed(
                items = themeRows,
                key = { _, pair -> pair.joinToString("_") { it.id.name } },
            ) { rowIndex, rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = rowIndex, delayPerItemMs = 28, maxDelayMs = 180),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { descriptor ->
                        ThemeGalleryCard(
                            descriptor = descriptor,
                            isSelected = descriptor.id == selectedThemeId,
                            onClick = { onSelectTheme(descriptor.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeStudioTopBar(
    activeThemeName: String,
    onNavigateBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onNavigateBack,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Theme Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = scheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = activeThemeName,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ApertureLogo(
            size = 38.dp,
            animated = true,
            tapToSpin = true,
        )
    }
}

/**
 * Miniature cinema media-deck rendered live using the active [MaterialTheme.colorScheme]
 * and [MaterialTheme.apertureColors], morphing smoothly whenever the user selects a new theme.
 */
@Composable
private fun LiveThemePreviewDeck(
    activeDescriptor: ThemeDescriptor,
    amoledActive: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(width = 1.dp, color = extended.cardBorder, shape = ApertureCornerShapes.Card),
    ) {
        // Soft ambient accent wash behind preview deck
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            extended.accentGlow.copy(alpha = 0.55f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top telemetry bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedEqBars(isPlaying = true, width = 18.dp, height = 14.dp)
                    Text(
                        text = "LIVE PREVIEW",
                        style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = scheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CodecBadge(label = "4K", style = CodecBadgeStyle.ACCENT)
                    CodecBadge(label = "HDR10", style = CodecBadgeStyle.STANDARD)
                    if (amoledActive) {
                        CodecBadge(label = "OLED", style = CodecBadgeStyle.ACCENT)
                    }
                }
            }

            // Mini cinema playback stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                scheme.surfaceContainerLowest,
                                scheme.surfaceContainerHigh,
                                scheme.primaryContainer.copy(alpha = 0.55f),
                            ),
                        ),
                    )
                    .border(
                        width = 0.75.dp,
                        color = extended.glassBorder,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            ApertureLogo(size = 28.dp, animated = true)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blade Runner — Director's Cut",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeDescriptor.displayName} • HEVC 10-bit • FLAC 5.1",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SwatchDot(color = scheme.primary)
                            SwatchDot(color = scheme.secondary)
                            SwatchDot(color = scheme.tertiary)
                        }
                    }

                    // Mini calibrated seekbar with buffered & active tracks
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(ApertureCornerShapes.Pill)
                                .background(extended.seekbarTrack),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .height(5.dp)
                                    .clip(ApertureCornerShapes.Pill)
                                    .background(extended.seekbarBuffered),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.48f)
                                    .height(5.dp)
                                    .clip(ApertureCornerShapes.Pill)
                                    .background(extended.seekbarActive),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "00:54:18",
                                style = TabularMonoStyle,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "01:57:32",
                                style = TabularMonoStyle,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Mini cinema transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CodecBadge(label = "1.0x", style = CodecBadgeStyle.STANDARD)
                            CodecBadge(label = "EQ", style = CodecBadgeStyle.STANDARD)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        CodecBadge(
                            label = if (LocalIsDarkTheme.current) "DARK" else "LIGHT",
                            style = CodecBadgeStyle.ACCENT,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialYouFeaturedCard(
    isSelected: Boolean,
    darkModeOption: DarkModeOption,
    onSelectMaterialYou: () -> Unit,
    onSelectDarkMode: (DarkModeOption) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) scheme.primary else extended.cardBorder,
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "my_border",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = ApertureMotion.snappySpring(),
        label = "my_border_w",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .aperturePressScale(interactionSource, pressedScale = 0.985f)
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(width = borderWidth, color = borderColor, shape = ApertureCornerShapes.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onSelectMaterialYou()
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                scheme.primary,
                                scheme.secondary,
                                scheme.tertiary,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Material You",
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    CodecBadge(
                        label = if (supportsDynamicColor) "ANDROID 12+" else "FALLBACK",
                        style = if (isSelected) CodecBadgeStyle.ACCENT else CodecBadgeStyle.STANDARD,
                    )
                }
                Text(
                    text = if (supportsDynamicColor) {
                        "Extracts live tonal palettes from your device wallpaper"
                    } else {
                        "Curated Material 3 cinema palette for Android 8–11"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            ActiveCheckBadge(visible = isSelected)
        }

        // System / Light / Dark segmented mode pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ApertureCornerShapes.Pill)
                .background(scheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val modes = listOf(
                Triple(DarkModeOption.SYSTEM, "System", Icons.Rounded.SettingsBrightness),
                Triple(DarkModeOption.LIGHT, "Light", Icons.Rounded.LightMode),
                Triple(DarkModeOption.DARK, "Dark", Icons.Rounded.DarkMode),
            )
            modes.forEach { (option, label, icon) ->
                val modeActive = isSelected && darkModeOption == option
                val bg by animateColorAsState(
                    targetValue = if (modeActive) scheme.primary else Color.Transparent,
                    animationSpec = ApertureMotion.colorTween(reduceMotion),
                    label = "mode_bg_${option.name}",
                )
                val fg by animateColorAsState(
                    targetValue = if (modeActive) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = ApertureMotion.colorTween(reduceMotion),
                    label = "mode_fg_${option.name}",
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ApertureCornerShapes.Pill)
                        .background(bg)
                        .clickable(role = Role.Tab) {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectDarkMode(option)
                        }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplayCraftTogglesCard(
    amoledBlack: Boolean,
    isDarkTheme: Boolean,
    reduceMotion: Boolean,
    hapticsEnabled: Boolean,
    onToggleAmoledBlack: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(width = 1.dp, color = extended.cardBorder, shape = ApertureCornerShapes.Card),
    ) {
        CraftToggleRow(
            icon = Icons.Rounded.Contrast,
            title = "OLED Pure Black",
            subtitle = if (isDarkTheme) {
                "True #000000 canvas on dark themes for infinite contrast"
            } else {
                "Applies automatically whenever a dark theme is active"
            },
            checked = amoledBlack,
            onCheckedChange = onToggleAmoledBlack,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = extended.cardBorder,
        )
        CraftToggleRow(
            icon = Icons.Rounded.SlowMotionVideo,
            title = "Reduced Motion",
            subtitle = "Instant theme transitions and calmer micro-animations",
            checked = reduceMotion,
            onCheckedChange = onToggleReduceMotion,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = extended.cardBorder,
        )
        CraftToggleRow(
            icon = Icons.Rounded.Vibration,
            title = "Haptic Feedback",
            subtitle = "Subtle tactile confirmation on tabs and controls",
            checked = hapticsEnabled,
            onCheckedChange = onToggleHaptics,
        )
    }
}

@Composable
private fun CraftToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * Miniature visual preview card for one of Aperture's 15 handcrafted built-in themes.
 * Renders an authentic mini Aperture player surface using the theme's exact palette tokens.
 */
@Composable
private fun ThemeGalleryCard(
    descriptor: ThemeDescriptor,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) descriptor.previewPrimary else extended.cardBorder,
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "theme_card_border_${descriptor.id.name}",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = ApertureMotion.snappySpring(),
        label = "theme_card_bw_${descriptor.id.name}",
    )

    Column(
        modifier = modifier
            .aperturePressScale(interactionSource, pressedScale = 0.96f)
            .clip(ApertureCornerShapes.Card)
            .background(scheme.surfaceContainer)
            .border(width = borderWidth, color = borderColor, shape = ApertureCornerShapes.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
    ) {
        // Miniature Theme Preview Window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .background(descriptor.previewBackground)
                .padding(10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Mini top chrome: polarity tag + active check ring
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ApertureCornerShapes.Badge)
                            .background(descriptor.previewSurface)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (descriptor.isDark) "DARK" else "LIGHT",
                            style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                            color = descriptor.previewText.copy(alpha = 0.85f),
                        )
                    }
                    ActiveCheckBadge(
                        visible = isSelected,
                        containerColor = descriptor.previewPrimary,
                        iconColor = descriptor.previewBackground,
                    )
                }

                // Mini player card inside window
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(descriptor.previewSurface)
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(descriptor.previewPrimary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = descriptor.previewBackground,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(4.dp)
                                .clip(ApertureCornerShapes.Pill)
                                .background(descriptor.previewText.copy(alpha = 0.85f)),
                        )
                        // Mini seekbar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(ApertureCornerShapes.Pill)
                                .background(descriptor.previewText.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.58f)
                                    .height(3.dp)
                                    .clip(ApertureCornerShapes.Pill)
                                    .background(descriptor.previewPrimary),
                            )
                        }
                    }
                }

                // Palette accent pills / dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        SwatchDot(color = descriptor.previewPrimary, size = 10.dp)
                        SwatchDot(color = descriptor.previewSecondary, size = 10.dp)
                        SwatchDot(color = descriptor.previewTertiary, size = 10.dp)
                    }
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(6.dp)
                            .clip(ApertureCornerShapes.Pill)
                            .background(descriptor.previewSecondary.copy(alpha = 0.85f)),
                    )
                }
            }
        }

        // Metadata Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = descriptor.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) scheme.primary else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = descriptor.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2,
            )
        }
    }
}

@Composable
private fun SwatchDot(
    color: Color,
    size: androidx.compose.ui.unit.Dp = 11.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(width = 0.6.dp, color = Color.White.copy(alpha = 0.28f), shape = CircleShape),
    )
}

@Composable
private fun ActiveCheckBadge(
    visible: Boolean,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    iconColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.65f, animationSpec = ApertureMotion.expressiveSpring()),
        exit = fadeOut() + scaleOut(targetScale = 0.65f),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected theme",
                tint = iconColor,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
