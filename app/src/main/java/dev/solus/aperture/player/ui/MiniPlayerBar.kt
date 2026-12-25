package dev.solus.aperture.player.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalHapticsEnabled
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.tactileClaySurface
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.AnimatedEqBars
import kotlin.math.roundToInt

/**
 * Floating Tactile Extrusion Claymorphism Mini-Player bar docked above
 * [dev.solus.aperture.ui.components.FloatingBottomBar] while media is loaded.
 * Supports horizontal swipe gestures to skip tracks, tactile press depression, and tap-to-expand.
 */
@Composable
fun MiniPlayerBar(
    uiState: PlayerUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = uiState.currentItem ?: return
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else dragOffsetPx,
        animationSpec = ApertureMotion.snappySpring(),
        label = "mini_player_swipe_offset",
    )

    val barShape = RoundedCornerShape(20.dp)
    val barContainer = scheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
            .tactileClaySurface(
                shape = barShape,
                containerColor = barContainer,
                extrusionColor = deriveClayExtrusionFor(barContainer, isDark),
                highlightColor = deriveClayHighlightFor(barContainer, isDark),
                shadowColor = extended.clayShadow,
                extrusionDepth = 4.dp,
                pressed = isPressed,
            )
            .pointerInput(uiState.hasNext, uiState.hasPrevious) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-120f, 120f)
                    },
                    onDragEnd = {
                        when {
                            dragOffsetPx < -64f -> {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSkipNext()
                            }
                            dragOffsetPx > 64f -> {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSkipPrevious()
                            }
                        }
                        dragOffsetPx = 0f
                    },
                    onDragCancel = { dragOffsetPx = 0f },
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onExpand,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Sculpted Artwork / Video Thumbnail Socket
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .tactileClayWell(
                            shape = ApertureCornerShapes.Thumbnail,
                            wellColor = scheme.surfaceContainerHighest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val artModel = item.artworkUri ?: item.uri.takeIf { item.mediaType == MediaType.VIDEO }
                    if (!artModel.isNullOrBlank()) {
                        AsyncImage(
                            model = artModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(ApertureCornerShapes.Thumbnail),
                        )
                    } else {
                        Icon(
                            imageVector = if (item.mediaType == MediaType.VIDEO) {
                                Icons.Rounded.Movie
                            } else {
                                Icons.Rounded.MusicNote
                            },
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Title & Artist/Codec Metadata + Animated EQ Bars
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AnimatedEqBars(
                            isPlaying = uiState.isPlaying,
                            width = 13.dp,
                            height = 11.dp,
                        )
                        val meta = listOfNotNull(
                            item.artist?.takeIf { it.isNotBlank() },
                            item.codecHint.takeIf { it.isNotBlank() },
                            if (uiState.isAudioOnlyMode && item.mediaType == MediaType.VIDEO) "Audio Mode" else null,
                        ).joinToString(" • ").ifBlank { "Playing with LibVLC" }
                        Text(
                            text = meta,
                            style = TabularMonoStyle.copy(fontSize = 11.sp),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Tactile Extruded Clay Play/Pause Button
                TactileClayIconButton(
                    onClick = onTogglePlayPause,
                    icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                    size = 38.dp,
                    iconSize = 20.dp,
                    selected = true,
                    extrusionDepth = 3.dp,
                )

                // Next
                IconButton(
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSkipNext()
                    },
                    enabled = uiState.hasNext,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = if (uiState.hasNext) scheme.onSurface else scheme.onSurface.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Close / Stop
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Stop playback",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Sculpted recessed clay progress channel along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 6.dp)
                    .height(4.dp)
                    .tactileClayWell(
                        shape = ApertureCornerShapes.Pill,
                        wellColor = extended.clayWellBg,
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(uiState.progressFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(ApertureCornerShapes.Pill)
                        .background(extended.seekbarActive),
                )
            }
        }
    }
}
