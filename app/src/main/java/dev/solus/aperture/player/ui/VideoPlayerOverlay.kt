package dev.solus.aperture.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExposurePlus1
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.solus.aperture.domain.model.ABLoopState
import dev.solus.aperture.domain.model.ChapterInfo
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.TimecodeDisplayStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton

/**
 * Full-screen animated cinema HUD overlay for [VideoPlayerScreen], featuring top & bottom
 * translucent gradients, custom Canvas scrubber with chapter tick marks & A-B loop span,
 * tabular timecode/remaining toggle, quick action pill rail, and locked-screen unlock cue.
 */
@Composable
fun VideoPlayerOverlay(
    uiState: PlayerUiState,
    visible: Boolean,
    isLocked: Boolean,
    showUnlockHint: Boolean,
    doubleTapSeekSeconds: Int,
    onInteract: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleLock: () -> Unit,
    onSwitchToAudioOnly: () -> Unit,
    onRequestPip: () -> Unit,
    onToggleOrientation: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenSheet: (ActivePlayerSheet) -> Unit,
    onCaptureSnapshot: () -> Unit,
    onFrameStep: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showRemainingTime by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    Box(modifier = modifier.fillMaxSize()) {
        // --- Locked Screen Overlay (minimal pulsing unlock button) ---
        if (isLocked) {
            AnimatedVisibility(
                visible = showUnlockHint,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut() + scaleOut(targetScale = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, bottom = 28.dp),
            ) {
                val pulse = rememberInfiniteTransition(label = "unlock_pulse")
                val borderAlpha by pulse.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 0.9f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "unlock_border_alpha",
                )
                Row(
                    modifier = Modifier
                        .clip(ApertureCornerShapes.Pill)
                        .background(Color(0xCC0A0C12))
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha),
                            shape = ApertureCornerShapes.Pill,
                        )
                        .clickable { onToggleLock() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Unlock screen",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tap to Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
            return
        }

        // --- Subtle Center Buffering Spinner when HUD is hidden ---
        if (uiState.isBuffering && !visible) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0x990A0C12)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        // --- Top Bar Scrim & Controls ---
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xD9050609),
                                Color(0x80050609),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        onMediaOverlay = true,
                        size = 40.dp,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = uiState.currentItem?.title ?: "Aperture Player",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val resBadge = MediaFormatUtils.resolutionLabel(
                                uiState.codecMetadata.width,
                                uiState.codecMetadata.height,
                            ) ?: uiState.currentItem?.resolutionBadge
                            resBadge?.let {
                                CodecBadge(label = it, style = CodecBadgeStyle.MEDIA_OVERLAY)
                            }
                            val codecTag = uiState.codecMetadata.videoCodec
                                .substringAfter("/ ")
                                .ifBlank { uiState.currentItem?.codecHint.orEmpty() }
                            if (codecTag.isNotBlank()) {
                                CodecBadge(label = codecTag, style = CodecBadgeStyle.MEDIA_OVERLAY)
                            }
                            if (uiState.codecMetadata.isHardwareAccelerated) {
                                CodecBadge(label = "HW", style = CodecBadgeStyle.ACCENT)
                            }
                            if (uiState.sleepTimerState.isActive) {
                                val timerTag = if (uiState.sleepTimerState.endOfMedia) {
                                    "SLEEP END"
                                } else {
                                    "SLEEP ${MediaFormatUtils.formatDuration(uiState.sleepTimerState.remainingMs)}"
                                }
                                CodecBadge(label = timerTag, style = CodecBadgeStyle.MEDIA_OVERLAY)
                            }
                        }
                    }

                    GlassIconButton(
                        icon = Icons.Rounded.Headphones,
                        contentDescription = "Play as Audio",
                        onClick = {
                            onInteract()
                            onSwitchToAudioOnly()
                        },
                        onMediaOverlay = true,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Picture in Picture",
                        onClick = {
                            onInteract()
                            onRequestPip()
                        },
                        onMediaOverlay = true,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.ScreenRotation,
                        contentDescription = "Rotate screen",
                        onClick = {
                            onInteract()
                            onToggleOrientation()
                        },
                        onMediaOverlay = true,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "Codec Inspector",
                        onClick = {
                            onInteract()
                            onOpenSheet(ActivePlayerSheet.MEDIA_INFO)
                        },
                        onMediaOverlay = true,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )

                    Box {
                        GlassIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "More actions",
                            onClick = {
                                onInteract()
                                overflowExpanded = true
                            },
                            onMediaOverlay = true,
                            size = 38.dp,
                            iconSize = 19.dp,
                        )
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (uiState.isCurrentFavorite) "Remove Favorite" else "Add to Favorites") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (uiState.isCurrentFavorite) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Rounded.FavoriteBorder
                                        },
                                        contentDescription = null,
                                        tint = if (uiState.isCurrentFavorite) {
                                            MaterialTheme.apertureColors.favoriteHeart
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onToggleFavorite()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Take Snapshot") },
                                leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onCaptureSnapshot()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Step Frame (+1f)") },
                                leadingIcon = { Icon(Icons.Rounded.ExposurePlus1, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onFrameStep()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("10-Band Equalizer") },
                                leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSheet(ActivePlayerSheet.EQUALIZER)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Sleep Timer") },
                                leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSheet(ActivePlayerSheet.SLEEP_TIMER)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Codec Inspector") },
                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSheet(ActivePlayerSheet.MEDIA_INFO)
                                },
                            )
                        }
                    }
                }
            }
        }

        // --- Center Cinema Transport Deck ---
        AnimatedVisibility(
            visible = visible && !isScrubbing,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    onClick = {
                        onInteract()
                        onSkipPrevious()
                    },
                    enabled = uiState.hasPrevious || uiState.positionMs > 3_500L,
                    onMediaOverlay = true,
                    size = 46.dp,
                    iconSize = 24.dp,
                )

                GlassIconButton(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Rewind ${doubleTapSeekSeconds}s",
                    onClick = {
                        onInteract()
                        onSeekBy(-doubleTapSeekSeconds * 1000L)
                    },
                    onMediaOverlay = true,
                    size = 50.dp,
                    iconSize = 26.dp,
                )

                Box(contentAlignment = Alignment.Center) {
                    TactileClayIconButton(
                        icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        onClick = {
                            onInteract()
                            onTogglePlayPause()
                        },
                        selected = true,
                        size = 70.dp,
                        iconSize = 36.dp,
                        extrusionDepth = 4.5.dp,
                    )
                    if (uiState.isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(80.dp),
                        )
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Forward ${doubleTapSeekSeconds}s",
                    onClick = {
                        onInteract()
                        onSeekBy(doubleTapSeekSeconds * 1000L)
                    },
                    onMediaOverlay = true,
                    size = 50.dp,
                    iconSize = 26.dp,
                )

                GlassIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    onClick = {
                        onInteract()
                        onSkipNext()
                    },
                    enabled = uiState.hasNext,
                    onMediaOverlay = true,
                    size = 46.dp,
                    iconSize = 24.dp,
                )
            }
        }

        // --- Bottom Control Deck (Scrubber, Timecodes, Quick Action Rail) ---
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x99050609),
                                Color(0xE6050609),
                            ),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 20.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val displayedPosMs = if (isScrubbing) {
                    (scrubFraction * uiState.durationMs).toLong()
                } else {
                    uiState.positionMs
                }

                // Timecode & Lock row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = MediaFormatUtils.formatDuration(displayedPosMs),
                            style = TimecodeDisplayStyle,
                            color = Color.White,
                        )
                        Text(
                            text = "/",
                            style = TabularMonoStyle,
                            color = Color(0x80FFFFFF),
                        )
                        Text(
                            text = if (showRemainingTime && uiState.durationMs > 0L) {
                                "-${MediaFormatUtils.formatDuration((uiState.durationMs - displayedPosMs).coerceAtLeast(0L))}"
                            } else {
                                MediaFormatUtils.formatDuration(uiState.durationMs)
                            },
                            style = TimecodeDisplayStyle,
                            color = Color(0xCCFFFFFF),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onInteract()
                                    showRemainingTime = !showRemainingTime
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )

                        val activeChapter = uiState.chapters.getOrNull(uiState.currentChapterIndex)
                        if (activeChapter != null) {
                            Text(
                                text = "• ${activeChapter.name}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xB3FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(120.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (uiState.abLoopState.isActive) {
                            CodecBadge(label = "A–B", style = CodecBadgeStyle.ACCENT)
                        }
                        if (uiState.volumePercent > 100) {
                            CodecBadge(label = "${uiState.volumePercent}%", style = CodecBadgeStyle.ACCENT)
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.LockOpen,
                            contentDescription = "Lock controls",
                            onClick = onToggleLock,
                            onMediaOverlay = true,
                            size = 34.dp,
                            iconSize = 17.dp,
                        )
                    }
                }

                // Precision Canvas Cinema Seekbar with Chapters & A-B Loop Brackets
                CinemaSeekBar(
                    progress = if (isScrubbing) scrubFraction else uiState.progressFraction,
                    bufferedProgress = (uiState.bufferingPercent / 100f).coerceIn(0f, 1f),
                    durationMs = uiState.durationMs,
                    chapters = uiState.chapters,
                    abLoopState = uiState.abLoopState,
                    isScrubbing = isScrubbing,
                    onScrubStart = { frac ->
                        isScrubbing = true
                        scrubFraction = frac
                        onScrubbingChanged(true)
                        onInteract()
                    },
                    onScrubMove = { frac ->
                        scrubFraction = frac
                    },
                    onScrubEnd = { frac ->
                        isScrubbing = false
                        onScrubbingChanged(false)
                        if (uiState.durationMs > 0L) {
                            onSeekTo((frac * uiState.durationMs).toLong())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                // Quick Action Pill Rail
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    item("speed") {
                        GlassPillButton(
                            text = MediaFormatUtils.formatPlaybackSpeed(uiState.playbackSpeed),
                            icon = Icons.Rounded.Speed,
                            selected = kotlin.math.abs(uiState.playbackSpeed - 1.0f) > 0.01f,
                            onMediaOverlay = true,
                            textStyle = TabularMonoStyle.copy(fontSize = 11.5.sp),
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.SPEED)
                            },
                        )
                    }
                    item("tracks") {
                        GlassPillButton(
                            text = "Tracks",
                            icon = Icons.Rounded.Subtitles,
                            selected = uiState.selectedSubtitleTrackId != -1,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.TRACKS)
                            },
                        )
                    }
                    item("aspect") {
                        GlassPillButton(
                            text = uiState.aspectRatioMode.label,
                            icon = Icons.Rounded.AspectRatio,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.ASPECT_RATIO)
                            },
                        )
                    }
                    item("ab_loop") {
                        GlassPillButton(
                            text = "A–B",
                            icon = Icons.Rounded.Loop,
                            selected = uiState.abLoopState.isActive || uiState.abLoopState.pointAMs != null,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.AB_LOOP)
                            },
                        )
                    }
                    item("eq") {
                        GlassPillButton(
                            text = "EQ",
                            icon = Icons.Rounded.Equalizer,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.EQUALIZER)
                            },
                        )
                    }
                    item("sleep") {
                        GlassPillButton(
                            text = if (uiState.sleepTimerState.isActive && !uiState.sleepTimerState.endOfMedia) {
                                MediaFormatUtils.formatDuration(uiState.sleepTimerState.remainingMs)
                            } else {
                                "Sleep"
                            },
                            icon = Icons.Rounded.Bedtime,
                            selected = uiState.sleepTimerState.isActive,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.SLEEP_TIMER)
                            },
                        )
                    }
                    item("bookmarks") {
                        GlassPillButton(
                            text = if (uiState.chapters.isNotEmpty()) "Chapters" else "Bookmarks",
                            icon = Icons.Rounded.Bookmark,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.BOOKMARKS_CHAPTERS)
                            },
                        )
                    }
                    item("snapshot") {
                        GlassPillButton(
                            text = "Snapshot",
                            icon = Icons.Rounded.CameraAlt,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onCaptureSnapshot()
                            },
                        )
                    }
                    item("frame_step") {
                        GlassPillButton(
                            text = "+1 Frame",
                            icon = Icons.Rounded.ExposurePlus1,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onFrameStep()
                            },
                        )
                    }
                    item("queue") {
                        GlassPillButton(
                            text = "Queue (${uiState.queue.size})",
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            onMediaOverlay = true,
                            onClick = {
                                onInteract()
                                onOpenSheet(ActivePlayerSheet.QUEUE)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Precision cinema timeline seekbar rendering buffered progress, active progress,
 * chapter markers, A–B loop highlight & brackets, and an interactive scrubber thumb.
 */
@Composable
fun CinemaSeekBar(
    progress: Float,
    bufferedProgress: Float,
    durationMs: Long,
    chapters: List<ChapterInfo>,
    abLoopState: ABLoopState,
    isScrubbing: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = MaterialTheme.apertureColors
    val activeColor = extended.seekbarActive
    val bufferedColor = Color(0x66FFFFFF)
    val trackColor = Color(0x33FFFFFF)
    val abColor = MaterialTheme.colorScheme.tertiary
    var dragFrac by remember { mutableFloatStateOf(progress) }

    Box(
        modifier = modifier
            .height(30.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onScrubStart(f)
                    onScrubEnd(f)
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubStart(dragFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubMove(dragFrac)
                    },
                    onDragEnd = {
                        onScrubEnd(dragFrac)
                    },
                    onDragCancel = {
                        onScrubEnd(dragFrac)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val cy = size.height / 2f
            val trackH = if (isScrubbing) 7.dp.toPx() else 5.dp.toPx()
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            val safeProgress = progress.coerceIn(0f, 1f)
            val safeBuffered = bufferedProgress.coerceIn(0f, 1f)

            // Recessed groove drop shadow + base track
            drawRoundRect(
                color = Color(0x66000000),
                topLeft = Offset(0f, cy - trackH / 2f - 0.8.dp.toPx()),
                size = Size(size.width, trackH + 1.6.dp.toPx()),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = radius,
            )

            // Buffered span
            if (safeBuffered > safeProgress) {
                drawRoundRect(
                    color = bufferedColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width * safeBuffered, trackH),
                    cornerRadius = radius,
                )
            }

            // Active progress
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width * safeProgress, trackH),
                cornerRadius = radius,
            )

            // A-B loop range highlight & vertical brackets
            if (durationMs > 0L) {
                val aFrac = abLoopState.pointAMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
                val bFrac = abLoopState.pointBMs?.let { (it.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) }
                if (aFrac != null && bFrac != null && bFrac > aFrac) {
                    drawRoundRect(
                        color = abColor.copy(alpha = 0.85f),
                        topLeft = Offset(size.width * aFrac, cy - trackH / 2f),
                        size = Size(size.width * (bFrac - aFrac), trackH),
                        cornerRadius = radius,
                    )
                }
                aFrac?.let { f ->
                    val x = size.width * f
                    drawLine(
                        color = abColor,
                        start = Offset(x, cy - 8.dp.toPx()),
                        end = Offset(x, cy + 8.dp.toPx()),
                        strokeWidth = 2.5.dp.toPx(),
                    )
                }
                bFrac?.let { f ->
                    val x = size.width * f
                    drawLine(
                        color = abColor,
                        start = Offset(x, cy - 8.dp.toPx()),
                        end = Offset(x, cy + 8.dp.toPx()),
                        strokeWidth = 2.5.dp.toPx(),
                    )
                }

                // Chapter tick marks
                if (chapters.size > 1) {
                    chapters.drop(1).forEach { chapter ->
                        val f = (chapter.startTimeMs.toFloat() / durationMs.toFloat()).coerceIn(0.01f, 0.99f)
                        val x = size.width * f
                        drawLine(
                            color = Color(0xCC000000),
                            start = Offset(x, cy - trackH / 2f),
                            end = Offset(x, cy + trackH / 2f),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
            }

            // Thumb with subtle halo
            val thumbX = (size.width * safeProgress).coerceIn(6.dp.toPx(), (size.width - 6.dp.toPx()).coerceAtLeast(6.dp.toPx()))
            val thumbRadius = if (isScrubbing) 8.5.dp.toPx() else 6.dp.toPx()
            drawCircle(
                color = activeColor.copy(alpha = 0.34f),
                radius = thumbRadius + 4.dp.toPx(),
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, cy),
            )
        }
    }
}
