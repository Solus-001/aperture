package dev.solus.aperture.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Surface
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
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.aperturePressScale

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
 * Floating translucent Material 3 navigation dock with spring-animated active pills,
 * hairline borders, and tactile feedback across Aperture's 5 main tabs.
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
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = extended.glassBorder,
                    shape = ApertureCornerShapes.Dock,
                ),
            shape = ApertureCornerShapes.Dock,
            color = extended.glassSurface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val isSelected = item.id == selectedId
                    val interactionSource = remember { MutableInteractionSource() }

                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            scheme.primary.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = ApertureMotion.colorTween(reduceMotion),
                        label = "nav_pill_${item.id}",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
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
                    val indicatorAlpha by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0f,
                        animationSpec = ApertureMotion.snappySpring(),
                        label = "nav_ind_${item.id}",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .aperturePressScale(interactionSource, pressedScale = 0.94f)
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
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(30.dp)
                                .clip(ApertureCornerShapes.Pill)
                                .background(pillColor)
                                .border(
                                    width = if (isSelected) 0.75.dp else 0.dp,
                                    color = if (isSelected) scheme.primary.copy(alpha = 0.30f) else Color.Transparent,
                                    shape = ApertureCornerShapes.Pill,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = labelTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
