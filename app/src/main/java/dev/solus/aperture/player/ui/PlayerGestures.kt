package dev.solus.aperture.player.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TimecodeDisplayStyle
import dev.solus.aperture.theme.apertureColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureMode {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SEEK,
    PINCH,
    LONG_PRESS_2X,
}

private enum class TapZone {
    LEFT,
    CENTER,
    RIGHT,
}

/**
 * Unified cinema touch-gesture surface supporting:
 * - Left vertical drag: screen brightness with vertical glass gauge HUD
 * - Right vertical drag: system volume + LibVLC software boost (101%–200%) with gauge HUD
 * - Horizontal drag: precision timeline seek with live timestamp & delta preview
 * - Double-tap left/right: cumulative jump seek with chevron ripple HUD
 * - Double-tap center: play/pause toggle with confirmation pulse
 * - Long-press anywhere: temporary 2.0x speed hold with floating indicator pill
 * - Pinch-to-zoom: smooth Fit / Fill aspect ratio toggle
 */
@Composable
fun PlayerGestureOverlay(
    isLocked: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    volumePercent: Int,
    preferences: UserPreferences,
    onSingleTap: () -> Unit,
    onLockedTap: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekCommit: (Long) -> Unit,
    onQuickSeekBy: (Long) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onLongPress2xChanged: (Boolean) -> Unit,
    onPinchZoom: (zoomIn: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val haptic = LocalHapticFeedback.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val scope = rememberCoroutineScope()

    // Always-fresh references for pointerInput loop
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestPositionMs by rememberUpdatedState(positionMs)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestVolumePercent by rememberUpdatedState(volumePercent)
    val latestPrefs by rememberUpdatedState(preferences)
    val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)

    // Active HUD visual states
    var brightnessHudVisible by remember { mutableStateOf(false) }
    var brightnessLevel by remember { mutableFloatStateOf(readInitialBrightness(activity, context)) }

    var volumeHudVisible by remember { mutableStateOf(false) }
    var displayedVolumePct by remember { mutableIntStateOf(100) }

    var seekHudVisible by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }

    var doubleTapSide by remember { mutableStateOf<TapZone?>(null) }
    var doubleTapAccumSec by remember { mutableIntStateOf(0) }
    var doubleTapNonce by remember { mutableIntStateOf(0) }

    var centerPulseIcon by remember { mutableStateOf<ImageVector?>(null) }
    var centerPulseNonce by remember { mutableIntStateOf(0) }

    var isLongPress2xActive by remember { mutableStateOf(false) }

    var pinchLabel by remember { mutableStateOf<String?>(null) }
    var pinchZoomedIn by remember { mutableStateOf(false) }
    var pinchNonce by remember { mutableIntStateOf(0) }

    // Tap disambiguation refs
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapZone by remember { mutableStateOf<TapZone?>(null) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }

    // Auto-dismiss transient HUDs
    LaunchedEffect(doubleTapNonce) {
        if (doubleTapNonce > 0) {
            delay(750L)
            doubleTapSide = null
            doubleTapAccumSec = 0
        }
    }

    LaunchedEffect(centerPulseNonce) {
        if (centerPulseNonce > 0) {
            delay(560L)
            centerPulseIcon = null
        }
    }

    LaunchedEffect(pinchNonce) {
        if (pinchNonce > 0) {
            delay(900L)
            pinchLabel = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startPos = down.position
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val height = size.height.toFloat().coerceAtLeast(1f)

                    if (latestIsLocked) {
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            if ((change.position - startPos).getDistance() > touchSlop) {
                                moved = true
                            }
                        }
                        if (!moved) {
                            onLockedTap()
                        }
                        return@awaitEachGesture
                    }

                    var mode = GestureMode.NONE
                    var cumulativeDx = 0f
                    var cumulativeDy = 0f
                    var pinchScale = 1f
                    var pinchTriggered = false
                    var pointerLiftedBeforeTimeout = false

                    // Baseline values when drag starts
                    var startBrightness = readInitialBrightness(activity, context)
                    var startCombinedVolume = readCombinedVolumePercent(
                        audioManager = audioManager,
                        vlcVolumePercent = latestVolumePercent,
                    ).toFloat()
                    var startSeekBaseMs = latestPositionMs
                    var targetSeekMs = latestPositionMs

                    // Phase 1: Observe up to 420ms to disambiguate tap / drag / pinch / long-press 2x
                    withTimeoutOrNull(420L) {
                        while (mode == GestureMode.NONE) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val activePointers = event.changes.filter { it.pressed }

                            if (activePointers.size >= 2) {
                                mode = GestureMode.PINCH
                                break
                            }

                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                pointerLiftedBeforeTimeout = true
                                break
                            }

                            val delta = change.positionChange()
                            cumulativeDx += delta.x
                            cumulativeDy += delta.y

                            if (abs(cumulativeDx) > touchSlop || abs(cumulativeDy) > touchSlop) {
                                val prefs = latestPrefs
                                if (abs(cumulativeDx) > abs(cumulativeDy) * 1.15f) {
                                    if (prefs.gestureSeekEnabled && latestDurationMs > 0L) {
                                        mode = GestureMode.SEEK
                                        startSeekBaseMs = latestPositionMs
                                        targetSeekMs = latestPositionMs
                                        seekPreviewMs = latestPositionMs
                                        seekDeltaMs = 0L
                                        seekHudVisible = true
                                    } else {
                                        break
                                    }
                                } else {
                                    val isLeftHalf = startPos.x < width * 0.5f
                                    if (isLeftHalf && prefs.gestureBrightnessEnabled) {
                                        mode = GestureMode.BRIGHTNESS
                                        startBrightness = readInitialBrightness(activity, context)
                                        brightnessLevel = startBrightness
                                        brightnessHudVisible = true
                                    } else if (!isLeftHalf && prefs.gestureVolumeEnabled) {
                                        mode = GestureMode.VOLUME
                                        startCombinedVolume = readCombinedVolumePercent(
                                            audioManager = audioManager,
                                            vlcVolumePercent = latestVolumePercent,
                                        ).toFloat()
                                        displayedVolumePct = startCombinedVolume.roundToInt()
                                        volumeHudVisible = true
                                    } else {
                                        break
                                    }
                                }
                                change.consume()
                            }
                        }
                    }

                    // Case A: Quick lift -> single tap or double tap
                    if (pointerLiftedBeforeTimeout && mode == GestureMode.NONE) {
                        val zone = when {
                            startPos.x < width * 0.34f -> TapZone.LEFT
                            startPos.x > width * 0.66f -> TapZone.RIGHT
                            else -> TapZone.CENTER
                        }
                        val now = System.currentTimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) <= 300L && lastTapZone == zone
                        lastTapTimeMs = now
                        lastTapZone = zone

                        if (isDoubleTap) {
                            singleTapJob?.cancel()
                            singleTapJob = null
                            if (latestHapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            when (zone) {
                                TapZone.LEFT -> {
                                    val jumpSec = latestPrefs.doubleTapSeekSeconds
                                    onQuickSeekBy(-jumpSec * 1000L)
                                    doubleTapAccumSec = if (doubleTapSide == TapZone.LEFT) {
                                        doubleTapAccumSec + jumpSec
                                    } else {
                                        jumpSec
                                    }
                                    doubleTapSide = TapZone.LEFT
                                    doubleTapNonce++
                                }
                                TapZone.RIGHT -> {
                                    val jumpSec = latestPrefs.doubleTapSeekSeconds
                                    onQuickSeekBy(jumpSec * 1000L)
                                    doubleTapAccumSec = if (doubleTapSide == TapZone.RIGHT) {
                                        doubleTapAccumSec + jumpSec
                                    } else {
                                        jumpSec
                                    }
                                    doubleTapSide = TapZone.RIGHT
                                    doubleTapNonce++
                                }
                                TapZone.CENTER -> {
                                    val willPlay = !latestIsPlaying
                                    onTogglePlayPause()
                                    centerPulseIcon = if (willPlay) {
                                        Icons.Rounded.PlayArrow
                                    } else {
                                        Icons.Rounded.Pause
                                    }
                                    centerPulseNonce++
                                }
                            }
                        } else {
                            singleTapJob?.cancel()
                            singleTapJob = scope.launch {
                                delay(275L)
                                onSingleTap()
                            }
                        }
                        return@awaitEachGesture
                    }

                    // Case B: Still held past 420ms without dragging -> activate 2.0x speed hold!
                    if (mode == GestureMode.NONE && latestPrefs.longPress2xEnabled) {
                        mode = GestureMode.LONG_PRESS_2X
                        isLongPress2xActive = true
                        if (latestHapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onLongPress2xChanged(true)
                    }

                    // Phase 2: Drive active gesture until all pointers release
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2 && mode != GestureMode.PINCH && mode != GestureMode.LONG_PRESS_2X) {
                                // Promote smoothly to pinch if user puts a second finger down
                                brightnessHudVisible = false
                                volumeHudVisible = false
                                seekHudVisible = false
                                mode = GestureMode.PINCH
                            }

                            when (mode) {
                                GestureMode.BRIGHTNESS -> {
                                    val primary = pressed.first()
                                    val dy = primary.positionChange().y
                                    primary.consume()
                                    val deltaFraction = -dy / (height * 0.65f)
                                    startBrightness = (startBrightness + deltaFraction).coerceIn(0.01f, 1.0f)
                                    brightnessLevel = startBrightness
                                    applyWindowBrightness(activity, startBrightness)
                                }

                                GestureMode.VOLUME -> {
                                    val primary = pressed.first()
                                    val dy = primary.positionChange().y
                                    primary.consume()
                                    val maxAllowed = if (latestPrefs.audioBoostEnabled) 200f else 100f
                                    val sensitivitySpan = if (latestPrefs.audioBoostEnabled) 160f else 100f
                                    val deltaPct = (-dy / (height * 0.65f)) * sensitivitySpan
                                    startCombinedVolume = (startCombinedVolume + deltaPct).coerceIn(0f, maxAllowed)
                                    val rounded = startCombinedVolume.roundToInt()
                                    displayedVolumePct = rounded
                                    applyCombinedVolume(
                                        audioManager = audioManager,
                                        targetPercent = rounded,
                                        onSoftwareGainChange = onVolumeBoostChange,
                                    )
                                }

                                GestureMode.SEEK -> {
                                    val primary = pressed.first()
                                    val dx = primary.positionChange().x
                                    primary.consume()
                                    val spanMs = minOf(latestDurationMs.coerceAtLeast(10_000L), 180_000L)
                                    val stepMs = ((dx / width) * spanMs).toLong()
                                    seekDeltaMs += stepMs
                                    targetSeekMs = (startSeekBaseMs + seekDeltaMs)
                                        .coerceIn(0L, latestDurationMs.coerceAtLeast(0L))
                                    seekPreviewMs = targetSeekMs
                                }

                                GestureMode.PINCH -> {
                                    val zoom = event.calculateZoom()
                                    pinchScale *= zoom
                                    event.changes.forEach { it.consume() }
                                    if (!pinchTriggered) {
                                        if (pinchScale > 1.16f) {
                                            pinchTriggered = true
                                            pinchZoomedIn = true
                                            pinchLabel = "Fill"
                                            pinchNonce++
                                            if (latestHapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onPinchZoom(true)
                                        } else if (pinchScale < 0.85f) {
                                            pinchTriggered = true
                                            pinchZoomedIn = false
                                            pinchLabel = "Best Fit"
                                            pinchNonce++
                                            if (latestHapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onPinchZoom(false)
                                        }
                                    }
                                }

                                GestureMode.LONG_PRESS_2X -> {
                                    event.changes.forEach { it.consume() }
                                }

                                GestureMode.NONE -> Unit
                            }
                        }
                    } finally {
                        if (mode == GestureMode.SEEK && seekHudVisible) {
                            onSeekCommit(targetSeekMs)
                        }
                        if (mode == GestureMode.LONG_PRESS_2X) {
                            isLongPress2xActive = false
                            onLongPress2xChanged(false)
                        }
                        brightnessHudVisible = false
                        volumeHudVisible = false
                        seekHudVisible = false
                    }
                }
            },
    ) {
        // --- 2.0x Long-Press Speed Indicator Top Pill ---
        AnimatedVisibility(
            visible = isLongPress2xActive,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(ApertureCornerShapes.Pill)
                    .background(Color(0xD90B0D13))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        shape = ApertureCornerShapes.Pill,
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "2.0x Speed",
                    style = TabularMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Icon(
                    imageVector = Icons.Rounded.DoubleArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // --- Brightness Vertical Gauge HUD (Right edge when dragging Left side) ---
        AnimatedVisibility(
            visible = brightnessHudVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp),
        ) {
            val pct = (brightnessLevel * 100f).roundToInt().coerceIn(1, 100)
            val icon = when {
                pct >= 66 -> Icons.Rounded.BrightnessHigh
                pct >= 33 -> Icons.Rounded.BrightnessMedium
                else -> Icons.Rounded.BrightnessLow
            }
            VerticalGestureGaugePill(
                icon = icon,
                fraction = brightnessLevel.coerceIn(0f, 1f),
                label = "$pct%",
                accentColor = MaterialTheme.colorScheme.primary,
                isBoosted = false,
            )
        }

        // --- Volume & 200% Software Boost Gauge HUD ---
        AnimatedVisibility(
            visible = volumeHudVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp),
        ) {
            val isBoosted = displayedVolumePct > 100
            val maxScale = if (preferences.audioBoostEnabled) 200f else 100f
            val icon = when {
                displayedVolumePct <= 0 -> Icons.AutoMirrored.Rounded.VolumeOff
                displayedVolumePct < 50 -> Icons.AutoMirrored.Rounded.VolumeDown
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            }
            VerticalGestureGaugePill(
                icon = icon,
                fraction = (displayedVolumePct / maxScale).coerceIn(0f, 1f),
                label = "$displayedVolumePct%",
                accentColor = if (isBoosted) {
                    MaterialTheme.apertureColors.warning
                } else {
                    MaterialTheme.colorScheme.primary
                },
                isBoosted = isBoosted,
            )
        }

        // --- Precision Horizontal Seek Scrubbing HUD ---
        AnimatedVisibility(
            visible = seekHudVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val progress = if (durationMs > 0L) {
                (seekPreviewMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xD90A0C12))
                    .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(20.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = MediaFormatUtils.formatDuration(seekPreviewMs),
                        style = TimecodeDisplayStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = "/ ${MediaFormatUtils.formatDuration(durationMs)}",
                        style = TabularMonoStyle.copy(fontSize = 14.sp),
                        color = Color(0xB3FFFFFF),
                    )
                }
                Text(
                    text = MediaFormatUtils.formatSignedDelta(seekDeltaMs),
                    style = TabularMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val activeColor = MaterialTheme.apertureColors.seekbarActive
                Canvas(
                    modifier = Modifier
                        .width(160.dp)
                        .height(4.dp),
                ) {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(
                        color = Color(0x3DFFFFFF),
                        size = size,
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = activeColor,
                        size = Size(size.width * progress, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }

        // --- Double-Tap Left / Right Seek Ripple Feedback ---
        AnimatedVisibility(
            visible = doubleTapSide == TapZone.LEFT,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 36.dp),
        ) {
            DoubleTapSeekPill(
                icon = Icons.Rounded.FastRewind,
                label = "-${doubleTapAccumSec}s",
            )
        }

        AnimatedVisibility(
            visible = doubleTapSide == TapZone.RIGHT,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 36.dp),
        ) {
            DoubleTapSeekPill(
                icon = Icons.Rounded.FastForward,
                label = "+${doubleTapAccumSec}s",
            )
        }

        // --- Center Play/Pause Double-Tap Pulse ---
        AnimatedVisibility(
            visible = centerPulseIcon != null,
            enter = fadeIn() + scaleIn(initialScale = 0.78f),
            exit = fadeOut() + scaleOut(targetScale = 1.12f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            centerPulseIcon?.let { icon ->
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xC70A0C12))
                        .border(1.dp, Color(0x3DFFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }

        // --- Pinch-to-Zoom Aspect Ratio Toast Pill ---
        AnimatedVisibility(
            visible = pinchLabel != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            pinchLabel?.let { label ->
                Row(
                    modifier = Modifier
                        .clip(ApertureCornerShapes.Pill)
                        .background(Color(0xD90A0C12))
                        .border(1.dp, Color(0x3DFFFFFF), ApertureCornerShapes.Pill)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (pinchZoomedIn) Icons.Rounded.ZoomOutMap else Icons.Rounded.FitScreen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalGestureGaugePill(
    icon: ImageVector,
    fraction: Float,
    label: String,
    accentColor: Color,
    isBoosted: Boolean,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xD40A0C12))
            .border(
                width = 1.dp,
                color = if (isBoosted) accentColor.copy(alpha = 0.6f) else Color(0x36FFFFFF),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isBoosted) accentColor else Color.White,
            modifier = Modifier.size(20.dp),
        )

        Box(
            modifier = Modifier
                .width(7.dp)
                .height(116.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .fillMaxHeight(fraction.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = TabularMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = if (isBoosted) accentColor else Color.White,
            )
            if (isBoosted) {
                Text(
                    text = "BOOST",
                    style = TabularMonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                    color = accentColor,
                )
            }
        }
    }
}

@Composable
private fun DoubleTapSeekPill(
    icon: ImageVector,
    label: String,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xBF0A0C12))
            .border(1.dp, Color(0x36FFFFFF), RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = label,
            style = TabularMonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = Color.White,
        )
    }
}

private fun readInitialBrightness(activity: Activity?, context: Context): Float {
    val windowBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
    if (windowBrightness in 0.01f..1.0f) return windowBrightness
    return runCatching {
        val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        (sys / 255f).coerceIn(0.05f, 1.0f)
    }.getOrDefault(0.5f)
}

private fun applyWindowBrightness(activity: Activity?, level: Float) {
    val window = activity?.window ?: return
    val lp = window.attributes
    lp.screenBrightness = level.coerceIn(0.01f, 1.0f)
    window.attributes = lp
}

private fun readCombinedVolumePercent(
    audioManager: AudioManager,
    vlcVolumePercent: Int,
): Int {
    val maxStream = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val curStream = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxStream)
    val hardwarePct = ((curStream.toFloat() / maxStream.toFloat()) * 100f).roundToInt()
    return if (hardwarePct >= 100 && vlcVolumePercent > 100) {
        vlcVolumePercent.coerceIn(100, 200)
    } else {
        hardwarePct
    }
}

private fun applyCombinedVolume(
    audioManager: AudioManager,
    targetPercent: Int,
    onSoftwareGainChange: (Int) -> Unit,
) {
    val maxStream = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    if (targetPercent <= 100) {
        val targetStream = ((targetPercent / 100f) * maxStream).roundToInt().coerceIn(0, maxStream)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStream, 0)
        }
        onSoftwareGainChange(100)
    } else {
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxStream, 0)
        }
        onSoftwareGainChange(targetPercent.coerceIn(100, 200))
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
