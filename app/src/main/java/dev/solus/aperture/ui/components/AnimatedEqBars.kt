package dev.solus.aperture.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.apertureColors

/**
 * Smooth 4-bar equalizer indicator for active playback rows, audio sheets, and the mini-player.
 * Automatically freezes into a poised static silhouette when paused or when [LocalReduceMotion] is true.
 */
@Composable
fun AnimatedEqBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 18.dp,
    height: Dp = 16.dp,
    startColor: Color = MaterialTheme.apertureColors.eqBarStart,
    endColor: Color = MaterialTheme.apertureColors.eqBarEnd,
) {
    val reduceMotion = LocalReduceMotion.current
    val activeAnimate = isPlaying && !reduceMotion

    val levels: List<Float> = if (activeAnimate) {
        val transition = rememberInfiniteTransition(label = "aperture_eq_bars")
        val bar0 by transition.animateFloat(
            initialValue = 0.24f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_0",
        )
        val bar1 by transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_1",
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.36f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_2",
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 0.22f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 490, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "eq_bar_3",
        )
        listOf(bar0, bar1, bar2, bar3)
    } else if (isPlaying) {
        // Reduced-motion active state
        listOf(0.55f, 0.92f, 0.68f, 0.44f)
    } else {
        // Paused resting bars
        listOf(0.28f, 0.36f, 0.24f, 0.32f)
    }

    Canvas(modifier = modifier.size(width = width, height = height)) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val count = levels.size
        val gap = size.width * 0.14f
        val barWidth = (size.width - gap * (count - 1)) / count
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
        val brush = Brush.verticalGradient(colors = listOf(endColor, startColor))

        levels.forEachIndexed { index, fraction ->
            val barHeight = (size.height * fraction).coerceAtLeast(barWidth)
            val left = index * (barWidth + gap)
            val top = size.height - barHeight
            drawRoundRect(
                brush = brush,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
            )
        }
    }
}
