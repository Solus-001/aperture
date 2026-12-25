package dev.solus.aperture.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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

/**
 * Precision tactile pill control designed for player chrome, filter bars, and quick-action rails.
 *
 * - In standard UI ([onMediaOverlay] == false), renders as a sculpted **Tactile Extrusion Clay**
 *   pill that physically compresses into its base on press (falling back to crisp Material 3 glass
 *   when [LocalTactileClayEnabled] is false).
 * - Over cinema video ([onMediaOverlay] == true), renders as crisp dark translucent cinema glass
 *   with tactile bevel polish so video frames remain unobstructed.
 */
@Composable
fun GlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: ImageVector? = null,
    contentDescription: String? = text,
    selected: Boolean = false,
    enabled: Boolean = true,
    onMediaOverlay: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val clayEnabled = LocalTactileClayEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val useClayPill = clayEnabled && !onMediaOverlay

    val targetBg = when {
        selected && onMediaOverlay -> scheme.primary
        selected && useClayPill -> scheme.primary
        selected -> scheme.primaryContainer
        onMediaOverlay -> Color(0xAD0D0E14)
        useClayPill -> scheme.surfaceContainerHigh
        else -> extended.glassSurface
    }
    val targetFg = when {
        selected && (onMediaOverlay || useClayPill) -> scheme.onPrimary
        selected -> scheme.onPrimaryContainer
        onMediaOverlay -> Color(0xFFF3F5FA)
        else -> scheme.onSurface
    }
    val targetBorder = when {
        selected -> scheme.primary.copy(alpha = 0.55f)
        onMediaOverlay -> Color(0x36FFFFFF)
        else -> extended.glassBorder
    }

    val bgColor by animateColorAsState(
        targetValue = if (enabled) targetBg else targetBg.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "glass_pill_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (enabled) targetFg else targetFg.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "glass_pill_fg",
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "glass_pill_border",
    )

    val surfaceModifier = if (useClayPill) {
        modifier.tactileClaySurface(
            shape = ApertureCornerShapes.Pill,
            containerColor = bgColor,
            extrusionColor = if (selected) deriveClayExtrusionFor(bgColor, isDark) else extended.clayExtrusion,
            highlightColor = if (selected) deriveClayHighlightFor(bgColor, isDark) else extended.clayHighlight,
            extrusionDepth = if (selected) 3.dp else 2.5.dp,
            pressed = isPressed && enabled,
        )
    } else {
        modifier
            .aperturePressScale(interactionSource, pressedScale = 0.94f)
            .clip(ApertureCornerShapes.Pill)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = ApertureCornerShapes.Pill)
    }

    Row(
        modifier = surfaceModifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = if (text == null) contentDescription else null,
                tint = fgColor,
                modifier = Modifier.size(16.dp),
            )
        }
        if (text != null) {
            Text(
                text = text,
                style = textStyle,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Circular tactile clay / translucent glass icon button for app toolbars and player HUD overlays.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    selected: Boolean = false,
    enabled: Boolean = true,
    onMediaOverlay: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val clayEnabled = LocalTactileClayEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val useClay = clayEnabled && !onMediaOverlay

    val targetBg = when {
        selected && (onMediaOverlay || useClay) -> scheme.primary
        selected -> scheme.primaryContainer
        onMediaOverlay -> Color(0xAD0D0E14)
        useClay -> scheme.surfaceContainerHigh
        else -> extended.glassSurface
    }
    val targetFg = when {
        selected && (onMediaOverlay || useClay) -> scheme.onPrimary
        selected -> scheme.onPrimaryContainer
        onMediaOverlay -> Color(0xFFF3F5FA)
        else -> scheme.onSurface
    }
    val targetBorder = when {
        selected -> scheme.primary.copy(alpha = 0.55f)
        onMediaOverlay -> Color(0x36FFFFFF)
        else -> extended.glassBorder
    }

    val bgColor by animateColorAsState(
        targetValue = if (enabled) targetBg else targetBg.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "glass_icon_bg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (enabled) targetFg else targetFg.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "glass_icon_fg",
    )

    val boxModifier = if (useClay) {
        modifier
            .tactileClaySurface(
                shape = ApertureCornerShapes.Pill,
                containerColor = bgColor,
                extrusionColor = if (selected) deriveClayExtrusionFor(bgColor, isDark) else extended.clayExtrusion,
                highlightColor = if (selected) deriveClayHighlightFor(bgColor, isDark) else extended.clayHighlight,
                extrusionDepth = 3.dp,
                pressed = isPressed && enabled,
            )
            .size(size)
    } else {
        modifier
            .size(size)
            .aperturePressScale(interactionSource, pressedScale = 0.92f)
            .clip(ApertureCornerShapes.Pill)
            .background(bgColor)
            .border(width = 1.dp, color = targetBorder, shape = ApertureCornerShapes.Pill)
    }

    Box(
        modifier = boxModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = Role.Button,
        ) {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fgColor,
            modifier = Modifier.size(iconSize),
        )
    }
}
