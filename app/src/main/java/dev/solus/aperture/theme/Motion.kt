package dev.solus.aperture.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * When true, decorative micro-animations and color morphs settle instantly for accessibility
 * and battery conservation.
 */
val LocalReduceMotion = compositionLocalOf { false }

/**
 * Global toggle controlling subtle tactile feedback on interactive controls.
 */
val LocalHapticsEnabled = compositionLocalOf { true }

/**
 * Calibrated spring and timing curves shared across Aperture's chrome and controls.
 */
object ApertureMotion {
    const val ColorMorphDurationMs = 340
    const val QuickFadeDurationMs = 180
    const val StandardTransitionMs = 260

    fun <T> snappySpring(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 520f,
    )

    fun <T> gentleSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.86f,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> expressiveSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.66f,
        stiffness = 380f,
    )

    fun <T> colorTween(reduceMotion: Boolean): TweenSpec<T> = tween(
        durationMillis = if (reduceMotion) 0 else ColorMorphDurationMs,
        easing = FastOutSlowInEasing,
    )
}

/**
 * Tactile spring scale-down on press that respects [LocalReduceMotion].
 */
fun Modifier.aperturePressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) pressedScale else 1f,
        animationSpec = ApertureMotion.snappySpring(),
        label = "aperture_press_scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Smooth staggered entrance (opacity + gentle upward settle) for list and grid items.
 * Immediately settles without motion when [LocalReduceMotion] is enabled.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    delayPerItemMs: Int = 32,
    maxDelayMs: Int = 260,
    translationYPx: Float = 24f,
): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) return@composed this

    val alphaAnim = remember { Animatable(0f) }
    val offsetAnim = remember { Animatable(translationYPx) }

    LaunchedEffect(Unit) {
        val delayMs = (index.coerceAtLeast(0) * delayPerItemMs).coerceAtMost(maxDelayMs)
        if (delayMs > 0) delay(delayMs.toLong())
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            )
        }
        launch {
            offsetAnim.animateTo(
                targetValue = 0f,
                animationSpec = ApertureMotion.gentleSpring(),
            )
        }
    }

    graphicsLayer {
        alpha = alphaAnim.value
        translationY = offsetAnim.value
    }
}
