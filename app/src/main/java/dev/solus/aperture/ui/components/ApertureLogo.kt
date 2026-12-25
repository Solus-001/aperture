package dev.solus.aperture.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.apertureColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom 6-blade cinema camera aperture iris logo drawn with precision Canvas geometry.
 *
 * Features subtle ambient breathing & drift when [animated] is true, and an interactive
 * shutter spin + iris contraction bounce when [tapToSpin] is enabled.
 */
@Composable
fun ApertureLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = true,
    tapToSpin: Boolean = false,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    tertiaryColor: Color = MaterialTheme.colorScheme.tertiary,
    ringColor: Color = MaterialTheme.colorScheme.outlineVariant,
    glowColor: Color = MaterialTheme.apertureColors.accentGlow,
    onClick: (() -> Unit)? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val spinRotation = remember { Animatable(0f) }
    val irisPulse = remember { Animatable(1f) }

    val ambientRotation: Float
    val ambientBreath: Float
    if (animated && !reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "aperture_logo_ambient")
        val rot by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "aperture_ambient_rot",
        )
        val breath by infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3_400),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "aperture_ambient_breath",
        )
        ambientRotation = rot
        ambientBreath = breath
    } else {
        ambientRotation = 0f
        ambientBreath = 1f
    }

    val interactiveModifier = if (tapToSpin || onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
        ) {
            if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            if (tapToSpin && !reduceMotion) {
                scope.launch {
                    launch {
                        spinRotation.animateTo(
                            targetValue = spinRotation.value + 120f,
                            animationSpec = ApertureMotion.expressiveSpring(),
                        )
                    }
                    launch {
                        irisPulse.animateTo(0.76f, tween(110))
                        irisPulse.animateTo(1f, ApertureMotion.expressiveSpring())
                    }
                }
            }
            onClick?.invoke()
        }
    } else {
        modifier
    }

    Canvas(
        modifier = interactiveModifier
            .size(size)
            .semantics { contentDescription = "Aperture logo" },
    ) {
        val maxRadius = this.size.minDimension / 2f
        if (maxRadius <= 0f) return@Canvas
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerRingRadius = maxRadius * 0.94f
        val bladeOuterRadius = maxRadius * 0.84f
        val bladeInnerRadius = maxRadius * 0.34f * ambientBreath * irisPulse.value

        // Subtle ambient radial optical glow behind lens barrel
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = glowColor.alpha * 0.85f), Color.Transparent),
                center = center,
                radius = maxRadius * 1.08f,
            ),
            radius = maxRadius * 1.08f,
            center = center,
        )

        // Outer lens housing ring
        drawCircle(
            color = ringColor.copy(alpha = 0.65f),
            radius = outerRingRadius,
            center = center,
            style = Stroke(width = (maxRadius * 0.065f).coerceAtLeast(1.2f)),
        )

        // 6 precision overlapping iris blades
        val bladeCount = 6
        val totalRotation = ambientRotation + spinRotation.value
        val bladeColors = listOf(
            primaryColor,
            secondaryColor,
            tertiaryColor,
            primaryColor.copy(alpha = 0.88f),
            secondaryColor.copy(alpha = 0.88f),
            tertiaryColor.copy(alpha = 0.88f),
        )

        rotate(degrees = totalRotation, pivot = center) {
            for (i in 0 until bladeCount) {
                val baseAngleDeg = i * (360f / bladeCount)
                val a0 = Math.toRadians(baseAngleDeg.toDouble())
                val a1 = Math.toRadians((baseAngleDeg + 56f).toDouble())
                val aInner0 = Math.toRadians((baseAngleDeg + 18f).toDouble())
                val aInner1 = Math.toRadians((baseAngleDeg + 78f).toDouble())

                val pOuter0 = Offset(
                    x = center.x + (bladeOuterRadius * cos(a0)).toFloat(),
                    y = center.y + (bladeOuterRadius * sin(a0)).toFloat(),
                )
                val pOuter1 = Offset(
                    x = center.x + (bladeOuterRadius * cos(a1)).toFloat(),
                    y = center.y + (bladeOuterRadius * sin(a1)).toFloat(),
                )
                val pInner1 = Offset(
                    x = center.x + (bladeInnerRadius * cos(aInner1)).toFloat(),
                    y = center.y + (bladeInnerRadius * sin(aInner1)).toFloat(),
                )
                val pInner0 = Offset(
                    x = center.x + (bladeInnerRadius * cos(aInner0)).toFloat(),
                    y = center.y + (bladeInnerRadius * sin(aInner0)).toFloat(),
                )

                val bladePath = Path().apply {
                    moveTo(pInner0.x, pInner0.y)
                    lineTo(pOuter0.x, pOuter0.y)
                    val midAngle = (a0 + a1) / 2.0
                    val ctrlOuter = Offset(
                        x = center.x + (bladeOuterRadius * 1.04f * cos(midAngle)).toFloat(),
                        y = center.y + (bladeOuterRadius * 1.04f * sin(midAngle)).toFloat(),
                    )
                    quadraticTo(ctrlOuter.x, ctrlOuter.y, pOuter1.x, pOuter1.y)
                    lineTo(pInner1.x, pInner1.y)
                    close()
                }

                val tint = bladeColors[i % bladeColors.size]
                drawPath(
                    path = bladePath,
                    brush = Brush.linearGradient(
                        colors = listOf(tint.copy(alpha = 0.92f), tint.copy(alpha = 0.56f)),
                        start = pInner0,
                        end = pOuter1,
                    ),
                )

                // Hairline metallic bevel along leading shutter edge
                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = pInner0,
                    end = pOuter0,
                    strokeWidth = (maxRadius * 0.032f).coerceAtLeast(0.8f),
                    cap = StrokeCap.Round,
                )
            }

            // Inner cinema play-lens highlight ring
            drawCircle(
                color = primaryColor.copy(alpha = 0.42f),
                radius = bladeInnerRadius * 0.88f,
                center = center,
                style = Stroke(width = (maxRadius * 0.045f).coerceAtLeast(1f)),
            )

            // Crisp specular lens glint dot
            val glintAngle = PI / 4.0
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = (maxRadius * 0.055f).coerceAtLeast(1.2f),
                center = Offset(
                    x = center.x + (bladeInnerRadius * 0.42f * cos(-glintAngle)).toFloat(),
                    y = center.y + (bladeInnerRadius * 0.42f * sin(-glintAngle)).toFloat(),
                ),
            )
        }
    }
}
