package dev.solus.aperture.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Computes a hue-matched physical 3D extruded base skirt color for any colored clay surface
 * (such as primary/secondary accent buttons, active nav pills, or tinted cards).
 */
fun deriveClayExtrusionFor(
    containerColor: Color,
    isDark: Boolean,
): Color {
    val alpha = containerColor.alpha
    if (alpha <= 0.01f) return Color.Transparent
    val solid = containerColor.copy(alpha = 1f)
    return lerp(solid, Color.Black, if (isDark) 0.42f else 0.28f).copy(alpha = alpha)
}

/**
 * Computes a luminous top-left inner bevel highlight tuned for any colored clay surface.
 */
fun deriveClayHighlightFor(
    containerColor: Color,
    isDark: Boolean,
): Color {
    val alpha = containerColor.alpha
    if (alpha <= 0.01f) return Color.Transparent
    val solid = containerColor.copy(alpha = 1f)
    val tinted = lerp(solid, Color.White, if (isDark) 0.34f else 0.62f)
    return tinted.copy(alpha = (if (isDark) 0.62f else 0.84f) * alpha)
}

/**
 * Renders genuine **Tactile Extrusion Claymorphism** around any composable:
 * 1. Soft diffused outer ambient drop shadow underneath the base
 * 2. Solid physical 3D extruded base skirt (`extrusionDepth` at rest; physically compresses
 *    to `1.dp` with a spring animation when [pressed] is true while the top face presses down)
 * 3. Plump molded top surface fill with subtle directional dome lighting
 * 4. Luminous top-left inner clay highlight bevel, subtle top-edge specular sheen, and soft
 *    bottom-right inner rim fold
 *
 * Gracefully falls back to a crisp flat Material 3 bordered surface when [enabled] is false
 * (bound by default to [LocalTactileClayEnabled]).
 */
@Composable
fun Modifier.tactileClaySurface(
    shape: Shape = ApertureCornerShapes.Card,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    extrusionColor: Color = MaterialTheme.apertureColors.clayExtrusion,
    highlightColor: Color = MaterialTheme.apertureColors.clayHighlight,
    shadowColor: Color = MaterialTheme.apertureColors.clayShadow,
    extrusionDepth: Dp = 4.dp,
    pressed: Boolean = false,
    enabled: Boolean = LocalTactileClayEnabled.current,
    borderColor: Color? = null,
): Modifier {
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current

    if (!enabled) {
        val fallbackBorder = borderColor ?: extended.cardBorder
        val fallbackWidth = if (borderColor != null) 1.5.dp else 1.dp
        return this
            .clip(shape)
            .background(containerColor)
            .border(width = fallbackWidth, color = fallbackBorder, shape = shape)
    }

    val safeDepth = extrusionDepth.coerceAtLeast(0.dp)
    val compressedDepth = if (safeDepth > 1.dp) 1.dp else 0.dp
    val targetDepth = if (pressed) compressedDepth else safeDepth

    val currentDepth by animateDpAsState(
        targetValue = targetDepth,
        animationSpec = if (reduceMotion) snap() else ApertureMotion.snappySpring(),
        label = "clay_extrusion_depth",
    )
    val pressDrop = (safeDepth - currentDepth).coerceAtLeast(0.dp)
    val specularColor = extended.claySpecular

    return this
        .padding(bottom = safeDepth)
        .graphicsLayer {
            translationY = pressDrop.toPx()
        }
        .drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val depthPx = currentDepth.toPx()
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }

            // 1. Soft diffused outer ambient drop shadow
            if (shadowColor.alpha > 0.01f) {
                val shadowNear = depthPx + 1.5.dp.toPx()
                val shadowFar = depthPx + 3.2.dp.toPx()
                translate(top = shadowFar) {
                    drawPath(
                        path = path,
                        color = shadowColor.copy(alpha = shadowColor.alpha * 0.28f),
                    )
                }
                translate(top = shadowNear) {
                    drawPath(
                        path = path,
                        color = shadowColor.copy(alpha = shadowColor.alpha * 0.56f),
                    )
                }
            }

            // 2. Solid physical 3D extruded base skirt (bridged smoothly along curved corners)
            if (depthPx > 0.25f) {
                if (depthPx > 2.2f) {
                    translate(top = depthPx * 0.5f) {
                        drawPath(path = path, color = extrusionColor)
                    }
                }
                translate(top = depthPx) {
                    drawPath(path = path, color = extrusionColor)
                    // Subtle lower skirt edge definition (keeps OLED Pure Black crisp, never muddy)
                    val skirtEdge = lerp(extrusionColor, highlightColor, 0.28f)
                        .copy(alpha = if (isDark) 0.42f else 0.28f)
                    drawPath(
                        path = path,
                        color = skirtEdge,
                        style = Stroke(width = 0.85.dp.toPx()),
                    )
                }
            }

            // 3. Plump molded top surface fill with gentle vertical clay dome lighting
            val topLift = lerp(containerColor, Color.White, if (isDark) 0.055f else 0.14f)
            val bottomShade = lerp(containerColor, extrusionColor, if (isDark) 0.10f else 0.06f)
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    0.0f to topLift,
                    0.46f to containerColor,
                    1.0f to bottomShade,
                ),
            )
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (size.width <= 0f || size.height <= 0f) return@drawWithContent
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }

            // 4. Sculpted inner top-left highlight bevel + bottom-right inner clay rim fold
            val bevelStrokePx = 1.6.dp.toPx()
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to highlightColor,
                        0.36f to highlightColor.copy(alpha = highlightColor.alpha * 0.22f),
                        0.66f to Color.Transparent,
                        1.0f to extrusionColor.copy(alpha = if (isDark) 0.52f else 0.34f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                style = Stroke(width = bevelStrokePx),
            )

            // Delicate top-edge specular sheen
            if (specularColor.alpha > 0.01f) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.22f to specularColor,
                        0.78f to specularColor,
                        1.0f to Color.Transparent,
                    ),
                    start = Offset(0f, 0.8.dp.toPx()),
                    end = Offset(size.width, 0.8.dp.toPx()),
                    strokeWidth = 0.9.dp.toPx(),
                )
            }

            // Optional active / selection accent ring
            if (borderColor != null) {
                drawPath(
                    path = path,
                    color = borderColor,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
}

/**
 * Renders a sculpted **concave recessed socket / well** (darkened top-left inner shadow +
 * luminous bottom-right lip highlight) ideal for search bars, slider tracks, bottom nav channels,
 * and segmented control wells.
 *
 * Falls back cleanly to a bordered flat container when [enabled] is false.
 */
@Composable
fun Modifier.tactileClayWell(
    shape: Shape = ApertureCornerShapes.Pill,
    wellColor: Color = MaterialTheme.apertureColors.clayWellBg,
    innerShadowColor: Color = MaterialTheme.apertureColors.clayWellShadow,
    highlightColor: Color = MaterialTheme.apertureColors.clayHighlight,
    enabled: Boolean = LocalTactileClayEnabled.current,
    borderColor: Color? = null,
): Modifier {
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current

    if (!enabled) {
        return this
            .clip(shape)
            .background(wellColor)
            .border(
                width = 1.dp,
                color = borderColor ?: extended.cardBorder,
                shape = shape,
            )
    }

    return this
        .clip(shape)
        .drawWithContent {
            if (size.width > 0f && size.height > 0f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                val path = Path().apply { addOutline(outline) }

                // Recessed concave channel fill (darker near top overhang, subtly brighter at bottom)
                val topRecess = lerp(wellColor, Color.Black, if (isDark) 0.24f else 0.08f)
                val bottomLift = lerp(wellColor, highlightColor.copy(alpha = 1f), if (isDark) 0.06f else 0.14f)
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        0.0f to topRecess,
                        0.34f to wellColor,
                        1.0f to bottomLift,
                    ),
                )
            }

            drawContent()

            if (size.width <= 0f || size.height <= 0f) return@drawWithContent
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }

            // Inner top-left shadow & bottom-right catch-light rim
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to innerShadowColor,
                        0.38f to innerShadowColor.copy(alpha = innerShadowColor.alpha * 0.28f),
                        0.64f to Color.Transparent,
                        1.0f to highlightColor.copy(alpha = if (isDark) 0.56f else 0.78f),
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
                style = Stroke(width = 2.dp.toPx()),
            )

            // Soft recessed top-lip cast shadow band
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to innerShadowColor.copy(alpha = innerShadowColor.alpha * 0.36f),
                    0.26f to Color.Transparent,
                    endY = (size.height * 0.36f).coerceAtLeast(1f),
                ),
            )

            if (borderColor != null) {
                drawPath(
                    path = path,
                    color = borderColor,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
        }
}

/**
 * Tactile 3D extruded claymorphism card. Physically depresses into its extruded base skirt
 * when [onClick] is provided and pressed, with optional haptic confirmation.
 */
@Composable
fun TactileClayCard(
    modifier: Modifier = Modifier,
    shape: Shape = ApertureCornerShapes.Card,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    extrusionColor: Color = MaterialTheme.apertureColors.clayExtrusion,
    highlightColor: Color = MaterialTheme.apertureColors.clayHighlight,
    extrusionDepth: Dp = 4.dp,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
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
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .tactileClaySurface(
                shape = shape,
                containerColor = if (enabled) containerColor else containerColor.copy(alpha = 0.55f),
                extrusionColor = extrusionColor,
                highlightColor = highlightColor,
                extrusionDepth = extrusionDepth,
                pressed = onClick != null && isPressed && enabled,
                borderColor = borderColor,
            )
            .then(clickableModifier)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Plump extruded pill button that physically pushes down into its 3D clay base skirt on press.
 */
@Composable
fun TactileClayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    extrusionDepth: Dp = 4.dp,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
) {
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val resolvedBg by animateColorAsState(
        targetValue = if (enabled) containerColor else containerColor.copy(alpha = 0.42f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_btn_bg",
    )
    val resolvedFg by animateColorAsState(
        targetValue = if (enabled) contentColor else contentColor.copy(alpha = 0.55f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_btn_fg",
    )

    Row(
        modifier = modifier
            .tactileClaySurface(
                shape = ApertureCornerShapes.Pill,
                containerColor = resolvedBg,
                extrusionColor = deriveClayExtrusionFor(resolvedBg, isDark),
                highlightColor = deriveClayHighlightFor(resolvedBg, isDark),
                extrusionDepth = extrusionDepth,
                pressed = isPressed && enabled,
            )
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
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedFg,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = resolvedFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Circular extruded tactile clay icon button with physical press-compression and haptics.
 */
@Composable
fun TactileClayIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    selected: Boolean = false,
    containerColor: Color = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    },
    contentColor: Color = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    },
    extrusionDepth: Dp = 3.5.dp,
    enabled: Boolean = true,
) {
    val isDark = LocalIsDarkTheme.current
    val extended = MaterialTheme.apertureColors
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val resolvedBg by animateColorAsState(
        targetValue = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_icon_btn_bg",
    )
    val resolvedFg by animateColorAsState(
        targetValue = if (enabled) contentColor else contentColor.copy(alpha = 0.50f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_icon_btn_fg",
    )

    val extrusion = if (selected) {
        deriveClayExtrusionFor(resolvedBg, isDark)
    } else {
        extended.clayExtrusion
    }
    val highlight = if (selected) {
        deriveClayHighlightFor(resolvedBg, isDark)
    } else {
        extended.clayHighlight
    }

    Box(
        modifier = modifier
            .tactileClaySurface(
                shape = CircleShape,
                containerColor = resolvedBg,
                extrusionColor = extrusion,
                highlightColor = highlight,
                extrusionDepth = extrusionDepth,
                pressed = isPressed && enabled,
            )
            .size(size)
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
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedFg,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Tactile extruded selection chip:
 * - Unselected: sculpted elevated surface clay pill (`2.5.dp` extrusion)
 * - Selected: vivid primary extruded clay pill (`3.5.dp` extrusion) with soft inner rim highlight
 */
@Composable
fun TactileClayChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetBg = if (selected) scheme.primary else scheme.surfaceContainerHigh
    val targetFg = if (selected) scheme.onPrimary else scheme.onSurface

    val resolvedBg by animateColorAsState(
        targetValue = if (enabled) targetBg else targetBg.copy(alpha = 0.45f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_chip_bg",
    )
    val resolvedFg by animateColorAsState(
        targetValue = if (enabled) targetFg else targetFg.copy(alpha = 0.50f),
        animationSpec = ApertureMotion.colorTween(reduceMotion),
        label = "clay_chip_fg",
    )

    val extrusion = if (selected) {
        deriveClayExtrusionFor(resolvedBg, isDark)
    } else {
        extended.clayExtrusion
    }
    val highlight = if (selected) {
        deriveClayHighlightFor(resolvedBg, isDark)
    } else {
        extended.clayHighlight
    }

    Row(
        modifier = modifier
            .semantics { this.selected = selected }
            .tactileClaySurface(
                shape = ApertureCornerShapes.Pill,
                containerColor = resolvedBg,
                extrusionColor = extrusion,
                highlightColor = highlight,
                extrusionDepth = if (selected) 3.5.dp else 2.5.dp,
                pressed = isPressed && enabled,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Tab,
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = resolvedFg,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = resolvedFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
