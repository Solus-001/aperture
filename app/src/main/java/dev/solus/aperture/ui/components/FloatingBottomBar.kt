package dev.solus.aperture.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.LocalTactileClayEnabled
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.aperturePressScale
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.tactileClaySurface
import dev.solus.aperture.theme.tactileClayWell

/**
 * Navigation item descriptor for [FloatingBottomBar].
 */
@Immutable
data class FloatingNavItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector = selectedIcon,
)

/**
 * Default 5 top-level Aperture tabs (Video, Audio, Browse, Settings, About).
 */
val DefaultApertureNavItems: List<FloatingNavItem> = listOf(
    FloatingNavItem(
        id = "video",
        label = "Video",
        selectedIcon = Icons.Rounded.Movie,
        unselectedIcon = Icons.Outlined.Movie,
    ),
    FloatingNavItem(
        id = "audio",
        label = "Audio",
        selectedIcon = Icons.Rounded.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
    ),
    FloatingNavItem(
        id = "browse",
        label = "Browse",
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
    ),
    FloatingNavItem(
        id = "settings",
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
    FloatingNavItem(
        id = "about",
        label = "About",
        selectedIcon = Icons.Rounded.Info,
        unselectedIcon = Icons.Outlined.Info,
    ),
)

/**
 * Tactile sculpted floating navigation dock with a recessed clay dock channel and a
 * spring-animated 3D extruded active clay pill that pops out of the dock across Aperture's 5 tabs.
 * Gracefully adapts to a sleek translucent flat dock when [LocalTactileClayEnabled] is false.
 */
@Composable
fun FloatingBottomBar(
    items: List<FloatingNavItem>,
    selectedId: String,
    onSelect: (FloatingNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val clayEnabled = LocalTactileClayEnabled.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val dockModifier = if (clayEnabled) {
            Modifier
                .fillMaxWidth()
                .tactileClaySurface(
                    shape = ApertureCornerShapes.Dock,
                    containerColor = scheme.surfaceContainer,
                    extrusionColor = extended.clayExtrusion,
                    highlightColor = extended.clayHighlight,
                    shadowColor = extended.clayShadow,
                    extrusionDepth = 4.dp,
                )
                .padding(5.dp)
                .tactileClayWell(
                    shape = ApertureCornerShapes.Card,
                    wellColor = extended.clayWellBg,
                    innerShadowColor = extended.clayWellShadow,
                    highlightColor = extended.clayHighlight,
                )
        } else {
            Modifier
                .fillMaxWidth()
                .clip(ApertureCornerShapes.Dock)
                .background(extended.glassSurface)
                .border(
                    width = 1.dp,
                    color = extended.glassBorder,
                    shape = ApertureCornerShapes.Dock,
                )
        }

        Box(modifier = dockModifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val isSelected = item.id == selectedId
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()

                    val pillBgColor by animateColorAsState(
                        targetValue = when {
                            isSelected && clayEnabled -> scheme.primary
                            isSelected -> scheme.primary.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        },
                        animationSpec = ApertureMotion.colorTween(reduceMotion),
                        label = "nav_pill_${item.id}",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = when {
                            isSelected && clayEnabled -> scheme.onPrimary
                            isSelected -> scheme.primary
                            else -> scheme.onSurfaceVariant
                        },
                        animationSpec = ApertureMotion.colorTween(reduceMotion),
                        label = "nav_icon_${item.id}",
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (isSelected) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.85f),
                        animationSpec = ApertureMotion.colorTween(reduceMotion),
                        label = "nav_label_${item.id}",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reduceMotion) 1.08f else 0.96f,
                        animationSpec = ApertureMotion.expressiveSpring(),
                        label = "nav_scale_${item.id}",
                    )
                    val pillExtrusion by animateDpAsState(
                        targetValue = if (isSelected) 3.dp else 0.dp,
                        animationSpec = if (reduceMotion) snap() else ApertureMotion.snappySpring(),
                        label = "nav_extrusion_${item.id}",
                    )
                    val indicatorAlpha by animateFloatAsState(
                        targetValue = if (isSelected && !clayEnabled) 1f else 0f,
                        animationSpec = ApertureMotion.snappySpring(),
                        label = "nav_ind_${item.id}",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (!clayEnabled) {
                                    Modifier.aperturePressScale(interactionSource, pressedScale = 0.94f)
                                } else {
                                    Modifier
                                },
                            )
                            .clip(ApertureCornerShapes.Card)
                            .semantics { selected = isSelected }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                            ) {
                                if (!isSelected && hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelect(item)
                            }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val pillModifier = if (clayEnabled && isSelected) {
                            Modifier
                                .tactileClaySurface(
                                    shape = ApertureCornerShapes.Pill,
                                    containerColor = pillBgColor,
                                    extrusionColor = deriveClayExtrusionFor(pillBgColor, isDark),
                                    highlightColor = deriveClayHighlightFor(pillBgColor, isDark),
                                    shadowColor = extended.clayShadow,
                                    extrusionDepth = pillExtrusion,
                                    pressed = isPressed,
                                )
                                .width(52.dp)
                                .height(29.dp)
                        } else {
                            Modifier
                                .width(52.dp)
                                .height(32.dp)
                                .clip(ApertureCornerShapes.Pill)
                                .background(if (!clayEnabled) pillBgColor else Color.Transparent)
                                .border(
                                    width = if (!clayEnabled && isSelected) 0.75.dp else 0.dp,
                                    color = if (!clayEnabled && isSelected) {
                                        scheme.primary.copy(alpha = 0.30f)
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = ApertureCornerShapes.Pill,
                                )
                        }

                        Box(
                            modifier = pillModifier,
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = labelTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!clayEnabled) {
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(2.dp)
                                    .graphicsLayer { alpha = indicatorAlpha }
                                    .clip(ApertureCornerShapes.Pill)
                                    .background(scheme.primary),
                            )
                        }
                    }
                }
            }
        }
    }
}
