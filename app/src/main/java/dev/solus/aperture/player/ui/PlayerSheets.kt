package dev.solus.aperture.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.solus.aperture.domain.model.ABLoopState
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.ChapterInfo
import dev.solus.aperture.domain.model.CustomEqPreset
import dev.solus.aperture.domain.model.MediaBookmark
import dev.solus.aperture.domain.model.MediaCodecMetadata
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.domain.model.RepeatMode
import dev.solus.aperture.domain.model.SleepTimerState
import dev.solus.aperture.domain.model.TrackInfo
import dev.solus.aperture.player.engine.EqBandInfo
import dev.solus.aperture.player.engine.EqualizerUiState
import dev.solus.aperture.player.engine.SleepTimerController
import dev.solus.aperture.player.engine.VlcEqualizerController
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.TactileClayChip
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.AnimatedEqBars
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerSheet {
    NONE,
    TRACKS,
    SPEED,
    ASPECT_RATIO,
    AB_LOOP,
    EQUALIZER,
    SLEEP_TIMER,
    BOOKMARKS_CHAPTERS,
    MEDIA_INFO,
    QUEUE,
}

@Composable
private fun AperturePlayerModalSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    trailingHeader: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = ApertureCornerShapes.Sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                trailingHeader?.invoke()
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

// =========================================================================
// 1. Track Selector & Audio/Subtitle Delay Sheet
// =========================================================================

@Composable
fun TrackSelectorSheet(
    audioTracks: List<TrackInfo>,
    selectedAudioTrackId: Int,
    subtitleTracks: List<TrackInfo>,
    selectedSubtitleTrackId: Int,
    videoTracks: List<TrackInfo>,
    selectedVideoTrackId: Int,
    audioDelayMs: Long,
    subtitleDelayMs: Long,
    onSelectAudioTrack: (Int) -> Unit,
    onSelectSubtitleTrack: (Int) -> Unit,
    onSelectVideoTrack: (Int) -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onSetAudioDelayMs: (Long) -> Unit,
    onSetSubtitleDelayMs: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "Audio & Subtitles",
        subtitle = "Select streams and fine-tune synchronization",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Audio Tracks
            SheetSectionTitle(icon = Icons.Rounded.Audiotrack, title = "Audio Tracks")
            if (audioTracks.isEmpty()) {
                Text(
                    text = "No selectable audio tracks detected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    audioTracks.forEach { track ->
                        TrackSelectableRow(
                            track = track,
                            selected = track.id == selectedAudioTrackId,
                            onClick = { onSelectAudioTrack(track.id) },
                        )
                    }
                }
            }

            DelayStepperCard(
                label = "Audio Delay",
                delayMs = audioDelayMs,
                range = -2000f..2000f,
                onChange = onSetAudioDelayMs,
            )

            HorizontalDivider(color = MaterialTheme.apertureColors.cardBorder)

            // Subtitle Tracks
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SheetSectionTitle(icon = Icons.Rounded.Subtitles, title = "Subtitles")
                FilledTonalButton(
                    onClick = onLoadExternalSubtitle,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Load External", style = MaterialTheme.typography.labelMedium)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val hasDisableInList = subtitleTracks.any { it.id == -1 }
                if (!hasDisableInList) {
                    TrackSelectableRow(
                        track = TrackInfo(id = -1, name = "Off (Disable Subtitles)"),
                        selected = selectedSubtitleTrackId == -1,
                        onClick = { onSelectSubtitleTrack(-1) },
                    )
                }
                subtitleTracks.forEach { track ->
                    TrackSelectableRow(
                        track = track,
                        selected = track.id == selectedSubtitleTrackId,
                        onClick = { onSelectSubtitleTrack(track.id) },
                    )
                }
            }

            DelayStepperCard(
                label = "Subtitle Delay",
                delayMs = subtitleDelayMs,
                range = -5000f..5000f,
                onChange = onSetSubtitleDelayMs,
            )

            // Video Tracks (when multiple video streams exist)
            if (videoTracks.size > 1) {
                HorizontalDivider(color = MaterialTheme.apertureColors.cardBorder)
                SheetSectionTitle(icon = Icons.Rounded.Videocam, title = "Video Tracks")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    videoTracks.forEach { track ->
                        TrackSelectableRow(
                            track = track,
                            selected = track.id == selectedVideoTrackId,
                            onClick = { onSelectVideoTrack(track.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackSelectableRow(
    track: TrackInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    TactileClayCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        containerColor = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        borderColor = if (selected) scheme.primary.copy(alpha = 0.55f) else null,
        extrusionDepth = if (selected) 3.5.dp else 2.5.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = listOfNotNull(track.language, track.codec).filter { it.isNotBlank() }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = TabularMonoStyle.copy(fontSize = 11.sp),
                        color = if (selected) {
                            scheme.onPrimaryContainer.copy(alpha = 0.78f)
                        } else {
                            scheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DelayStepperCard(
    label: String,
    delayMs: Long,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Long) -> Unit,
) {
    TactileClayCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        extrusionDepth = 3.dp,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TactileClayIconButton(
                        onClick = { onChange(delayMs - 50L) },
                        icon = Icons.Rounded.Remove,
                        contentDescription = "-50ms",
                        size = 32.dp,
                        iconSize = 16.dp,
                        extrusionDepth = 2.5.dp,
                    )
                    Text(
                        text = "${if (delayMs > 0) "+" else ""}${delayMs} ms",
                        style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (delayMs != 0L) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.width(74.dp),
                        textAlign = TextAlign.Center,
                    )
                    TactileClayIconButton(
                        onClick = { onChange(delayMs + 50L) },
                        icon = Icons.Rounded.Add,
                        contentDescription = "+50ms",
                        size = 32.dp,
                        iconSize = 16.dp,
                        extrusionDepth = 2.5.dp,
                    )
                    if (delayMs != 0L) {
                        TextButton(
                            onClick = { onChange(0L) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Slider(
                value = delayMs.toFloat().coerceIn(range.start, range.endInclusive),
                onValueChange = { raw ->
                    val snapped = ((raw / 50f).roundToInt() * 50L)
                    onChange(snapped)
                },
                valueRange = range,
            )
        }
    }
}

// =========================================================================
// 2. Playback Speed Sheet
// =========================================================================

@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f) }

    AperturePlayerModalSheet(
        title = "Playback Speed",
        subtitle = "Pitch-corrected variable rate (0.25x – 4.0x)",
        onDismiss = onDismiss,
        trailingHeader = {
            if (kotlin.math.abs(currentSpeed - 1.0f) > 0.01f) {
                TextButton(onClick = { onSpeedChange(1.0f) }) {
                    Text("Reset 1.0x")
                }
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                TactileClayIconButton(
                    onClick = {
                        onSpeedChange(MediaFormatUtils.clampPlaybackSpeed(currentSpeed - 0.05f))
                    },
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Slower",
                    size = 44.dp,
                    extrusionDepth = 3.dp,
                )
                Text(
                    text = MediaFormatUtils.formatPlaybackSpeed(currentSpeed),
                    style = MaterialTheme.typography.displaySmall.merge(TabularMonoStyle.copy(fontSize = 32.sp)),
                    color = MaterialTheme.colorScheme.primary,
                )
                TactileClayIconButton(
                    onClick = {
                        onSpeedChange(MediaFormatUtils.clampPlaybackSpeed(currentSpeed + 0.05f))
                    },
                    icon = Icons.Rounded.Add,
                    contentDescription = "Faster",
                    size = 44.dp,
                    extrusionDepth = 3.dp,
                )
            }

            Slider(
                value = currentSpeed.coerceIn(0.25f, 4.0f),
                onValueChange = { raw ->
                    val snapped = (raw * 20f).roundToInt() / 20f
                    onSpeedChange(snapped)
                },
                valueRange = 0.25f..4.0f,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(presets) { speed ->
                    val selected = kotlin.math.abs(currentSpeed - speed) < 0.02f
                    TactileClayChip(
                        label = MediaFormatUtils.formatPlaybackSpeed(speed),
                        selected = selected,
                        onClick = { onSpeedChange(speed) },
                    )
                }
            }
        }
    }
}

// =========================================================================
// 3. Aspect Ratio Sheet (all 10 modes with visual frame preview)
// =========================================================================

@Composable
fun AspectRatioSheet(
    currentMode: AspectRatioMode,
    onSelectMode: (AspectRatioMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "Aspect Ratio & Scale",
        subtitle = "Choose how the video frame fills the display",
        onDismiss = onDismiss,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
        ) {
            items(AspectRatioMode.entries) { mode ->
                val selected = mode == currentMode
                val scheme = MaterialTheme.colorScheme
                TactileClayCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
                    borderColor = if (selected) scheme.primary else null,
                    extrusionDepth = if (selected) 4.dp else 3.dp,
                    onClick = {
                        onSelectMode(mode)
                        onDismiss()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AspectRatioMiniPreview(
                            mode = mode,
                            accent = if (selected) scheme.primary else scheme.onSurfaceVariant,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            mode.ratioString?.let {
                                Text(
                                    text = it,
                                    style = TabularMonoStyle.copy(fontSize = 10.sp),
                                    color = if (selected) {
                                        scheme.onPrimaryContainer.copy(alpha = 0.75f)
                                    } else {
                                        scheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AspectRatioMiniPreview(
    mode: AspectRatioMode,
    accent: Color,
) {
    val frameAspect = when (mode) {
        AspectRatioMode.RATIO_16_9 -> 16f / 9f
        AspectRatioMode.RATIO_16_10 -> 16f / 10f
        AspectRatioMode.RATIO_4_3 -> 4f / 3f
        AspectRatioMode.RATIO_21_9 -> 21f / 9f
        AspectRatioMode.RATIO_235_1 -> 2.35f
        AspectRatioMode.FILL, AspectRatioMode.FIT_SCREEN -> 1.9f
        AspectRatioMode.CENTER, AspectRatioMode.ORIGINAL -> 1.15f
        AspectRatioMode.BEST_FIT -> 1.6f
    }
    Box(
        modifier = Modifier
            .size(width = 36.dp, height = 24.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        val innerModifier = when (mode) {
            AspectRatioMode.FILL -> Modifier.fillMaxSize()
            AspectRatioMode.CENTER, AspectRatioMode.ORIGINAL -> Modifier.size(14.dp, 10.dp)
            else -> Modifier
                .fillMaxWidth()
                .aspectRatio(frameAspect, matchHeightConstraintsFirst = frameAspect < 1.5f)
        }
        Box(
            modifier = innerModifier
                .clip(RoundedCornerShape(2.dp))
                .background(accent.copy(alpha = 0.85f)),
        )
    }
}

// =========================================================================
// 4. A-B Loop Sheet
// =========================================================================

@Composable
fun ABLoopSheet(
    abLoopState: ABLoopState,
    currentPositionMs: Long,
    durationMs: Long,
    onSetPointA: () -> Unit,
    onSetPointB: () -> Unit,
    onClear: () -> Unit,
    onJumpToA: () -> Unit,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "A–B Segment Loop",
        subtitle = "Repeat any section automatically with frame precision",
        onDismiss = onDismiss,
        trailingHeader = {
            if (abLoopState.pointAMs != null || abLoopState.pointBMs != null) {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Visual range timeline preview
            val safeDur = durationMs.coerceAtLeast(1L).toFloat()
            val aFrac = abLoopState.pointAMs?.let { (it / safeDur).coerceIn(0f, 1f) }
            val bFrac = abLoopState.pointBMs?.let { (it / safeDur).coerceIn(0f, 1f) }
            val nowFrac = (currentPositionMs / safeDur).coerceIn(0f, 1f)
            val activeColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
            ) {
                val trackY = size.height / 2f
                val trackH = 6.dp.toPx()
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, trackY - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f),
                )
                if (aFrac != null && bFrac != null && bFrac > aFrac) {
                    val left = size.width * aFrac
                    val width = size.width * (bFrac - aFrac)
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(left, trackY - trackH / 2f),
                        size = Size(width, trackH),
                        cornerRadius = CornerRadius(trackH / 2f),
                    )
                }
                aFrac?.let { f ->
                    drawCircle(color = activeColor, radius = 6.dp.toPx(), center = Offset(size.width * f, trackY))
                }
                bFrac?.let { f ->
                    drawCircle(color = activeColor, radius = 6.dp.toPx(), center = Offset(size.width * f, trackY))
                }
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(size.width * nowFrac, trackY),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onSetPointA,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Set Point A", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = abLoopState.pointAMs?.let { MediaFormatUtils.formatDuration(it) } ?: "Not set",
                            style = TabularMonoStyle.copy(fontSize = 11.sp),
                        )
                    }
                }
                Button(
                    onClick = onSetPointB,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Set Point B", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = abLoopState.pointBMs?.let { MediaFormatUtils.formatDuration(it) } ?: "Not set",
                            style = TabularMonoStyle.copy(fontSize = 11.sp),
                        )
                    }
                }
            }

            if (abLoopState.isActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Loop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Looping ${MediaFormatUtils.formatDuration(abLoopState.pointAMs!!)} → ${MediaFormatUtils.formatDuration(abLoopState.pointBMs!!)}",
                            style = TabularMonoStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    TextButton(onClick = onJumpToA) {
                        Text("Jump A")
                    }
                }
            }
        }
    }
}

// =========================================================================
// 5. Sleep Timer Sheet
// =========================================================================

@Composable
fun SleepTimerSheet(
    sleepTimerState: SleepTimerState,
    onStartMinutes: (Int) -> Unit,
    onStartEndOfMedia: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    var customMinutesText by remember { mutableStateOf("") }

    AperturePlayerModalSheet(
        title = "Sleep Timer",
        subtitle = "Automatically pause playback after a timer or track end",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (sleepTimerState.isActive) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = if (sleepTimerState.endOfMedia) {
                                        "Stopping at end of current media"
                                    } else {
                                        "Pausing in ${MediaFormatUtils.formatDuration(sleepTimerState.remainingMs)}"
                                    },
                                    style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            TextButton(onClick = onCancel) {
                                Text("Cancel")
                            }
                        }
                        if (!sleepTimerState.endOfMedia && sleepTimerState.totalMs > 0L) {
                            LinearProgressIndicator(
                                progress = { sleepTimerState.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                            )
                        }
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SleepTimerController.PRESET_MINUTES) { mins ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onStartMinutes(mins)
                            onDismiss()
                        },
                        label = {
                            Text(
                                text = "${mins}m",
                                style = TabularMonoStyle,
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        customMinutesText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                Button(
                    onClick = {
                        val mins = customMinutesText.toIntOrNull()
                        if (mins != null && mins > 0) {
                            onStartMinutes(mins)
                            onDismiss()
                        }
                    },
                    enabled = (customMinutesText.toIntOrNull() ?: 0) > 0,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start")
                }
            }

            OutlinedButton(
                onClick = {
                    onStartEndOfMedia()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("End of Current Media")
            }
        }
    }
}

// =========================================================================
// 6. Bookmarks & Chapters Sheet
// =========================================================================

@Composable
fun BookmarksChaptersSheet(
    chapters: List<ChapterInfo>,
    currentChapterIndex: Int,
    bookmarks: List<MediaBookmark>,
    currentPositionMs: Long,
    onSelectChapter: (Int) -> Unit,
    onSeekToPosition: (Long) -> Unit,
    onAddBookmark: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(if (chapters.isNotEmpty()) 0 else 1) }
    var newBookmarkLabel by remember { mutableStateOf("") }

    AperturePlayerModalSheet(
        title = "Chapters & Bookmarks",
        subtitle = "${chapters.size} chapters • ${bookmarks.size} saved bookmarks",
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Chapters (${chapters.size})") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Bookmarks (${bookmarks.size})") },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == 0) {
                if (chapters.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "This media file has no embedded chapters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(chapters) { chapter ->
                            val active = chapter.index == currentChapterIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (active) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .clickable {
                                        onSelectChapter(chapter.index)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = MediaFormatUtils.formatDuration(chapter.startTimeMs),
                                    style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = chapter.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (active) {
                                    AnimatedEqBars(isPlaying = true, width = 14.dp, height = 12.dp)
                                }
                            }
                        }
                    }
                }
            } else {
                // Bookmarks tab
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newBookmarkLabel,
                        onValueChange = { newBookmarkLabel = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Button(
                        onClick = {
                            onAddBookmark(newBookmarkLabel)
                            newBookmarkLabel = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(MediaFormatUtils.formatDuration(currentPositionMs), style = TabularMonoStyle)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (bookmarks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No bookmarks saved for this media yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .clickable {
                                        onSeekToPosition(bm.positionMs)
                                        onDismiss()
                                    }
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = MediaFormatUtils.formatDuration(bm.positionMs),
                                    style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = bm.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete bookmark",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 7. Real-Time Codec Inspector (Media Info Sheet)
// =========================================================================

@Composable
fun MediaInfoSheet(
    item: MediaItem?,
    codecMetadata: MediaCodecMetadata,
    durationMs: Long,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "Codec Inspector",
        subtitle = item?.title ?: "Active stream diagnostics",
        onDismiss = onDismiss,
        trailingHeader = {
            if (codecMetadata.isHardwareAccelerated) {
                CodecBadge(label = "HW ACCEL", style = CodecBadgeStyle.ACCENT)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InspectorGroupCard(
                title = "General & Container",
                rows = listOfNotNull(
                    "Container" to codecMetadata.containerFormat.ifBlank { item?.codecHint.orEmpty().ifBlank { "Auto" } },
                    "Duration" to MediaFormatUtils.formatDuration(durationMs),
                    item?.sizeBytes?.takeIf { it > 0L }?.let { "File Size" to MediaFormatUtils.formatFileSize(it) },
                    "Engine" to "LibVLC ${codecMetadata.libVlcVersion.ifBlank { "3.6.5" }}",
                    "Source URI" to codecMetadata.uri.ifBlank { item?.uri.orEmpty() },
                ),
            )

            if (codecMetadata.videoCodec.isNotBlank() || codecMetadata.width > 0) {
                val resText = if (codecMetadata.width > 0 && codecMetadata.height > 0) {
                    val label = MediaFormatUtils.resolutionLabel(codecMetadata.width, codecMetadata.height)
                    "${codecMetadata.width} × ${codecMetadata.height}" + (label?.let { " ($it)" } ?: "")
                } else {
                    "—"
                }
                val fpsText = if (codecMetadata.frameRate > 0f) {
                    String.format(Locale.US, "%.2f fps", codecMetadata.frameRate)
                } else {
                    "—"
                }
                val bitrateText = if (codecMetadata.videoBitrateKbps > 0) {
                    "${codecMetadata.videoBitrateKbps} kbps"
                } else {
                    "—"
                }
                InspectorGroupCard(
                    title = "Video Stream",
                    rows = listOfNotNull(
                        "Codec" to codecMetadata.videoCodec.ifBlank { "Unknown" },
                        codecMetadata.videoProfile.takeIf { it.isNotBlank() }?.let { "Profile" to it },
                        "Resolution" to resText,
                        "Frame Rate" to fpsText,
                        "Bitrate" to bitrateText,
                        "Decoding" to if (codecMetadata.isHardwareAccelerated) "Hardware (MediaCodec)" else "Software (FFmpeg/dav1d)",
                    ),
                )
            }

            if (codecMetadata.audioCodec.isNotBlank() || codecMetadata.audioSampleRateHz > 0) {
                val channelsLabel = when (codecMetadata.audioChannels) {
                    1 -> "Mono (1.0)"
                    2 -> "Stereo (2.0)"
                    6 -> "5.1 Surround (6 ch)"
                    8 -> "7.1 Surround (8 ch)"
                    in 1..32 -> "${codecMetadata.audioChannels} Channels"
                    else -> "—"
                }
                val sampleRateLabel = if (codecMetadata.audioSampleRateHz > 0) {
                    String.format(Locale.US, "%.1f kHz", codecMetadata.audioSampleRateHz / 1000f)
                } else {
                    "—"
                }
                val audioBitrateLabel = if (codecMetadata.audioBitrateKbps > 0) {
                    "${codecMetadata.audioBitrateKbps} kbps"
                } else {
                    "—"
                }
                InspectorGroupCard(
                    title = "Audio Stream",
                    rows = listOf(
                        "Codec" to codecMetadata.audioCodec.ifBlank { "Unknown" },
                        "Channels" to channelsLabel,
                        "Sample Rate" to sampleRateLabel,
                        "Bitrate" to audioBitrateLabel,
                    ),
                )
            }

            InspectorGroupCard(
                title = "Subtitles",
                rows = listOf(
                    "Available Tracks" to "${codecMetadata.subtitleCount}",
                ),
            )
        }
    }
}

@Composable
private fun InspectorGroupCard(
    title: String,
    rows: List<Pair<String, String>>,
) {
    TactileClayCard(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        extrusionDepth = 3.dp,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.HighQuality,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            rows.forEach { (key, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = key,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                    Text(
                        text = value,
                        style = TabularMonoStyle.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

// =========================================================================
// 8. Queue Sheet (Up Next)
// =========================================================================

@Composable
fun QueueSheet(
    uiState: PlayerUiState,
    onJumpToIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onClearQueue: () -> Unit,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "Up Next Queue",
        subtitle = "${uiState.queue.size} item${if (uiState.queue.size == 1) "" else "s"}",
        onDismiss = onDismiss,
        trailingHeader = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (uiState.shuffleEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (uiState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = uiState.repeatMode.label,
                        tint = if (uiState.repeatMode != RepeatMode.OFF) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = {
                    onClearQueue()
                    onDismiss()
                }) {
                    Icon(
                        imageVector = Icons.Rounded.ClearAll,
                        contentDescription = "Clear Queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    ) {
        if (uiState.queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Playback queue is empty.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(uiState.queue) { index, item ->
                    val isCurrent = index == uiState.currentIndex
                    val scheme = MaterialTheme.colorScheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) scheme.primaryContainer else scheme.surfaceContainer)
                            .clickable { onJumpToIndex(index) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(scheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!item.artworkUri.isNullOrBlank() || item.mediaType == MediaType.VIDEO) {
                                AsyncImage(
                                    model = item.artworkUri ?: item.uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0x99000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AnimatedEqBars(isPlaying = uiState.isPlaying, width = 16.dp, height = 14.dp)
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = listOfNotNull(
                                item.artist?.takeIf { it.isNotBlank() },
                                item.durationMs.takeIf { it > 0L }?.let { MediaFormatUtils.formatDuration(it) },
                                item.codecHint.takeIf { it.isNotBlank() },
                            ).joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = TabularMonoStyle.copy(fontSize = 11.sp),
                                    color = if (isCurrent) {
                                        scheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    } else {
                                        scheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(onClick = { onRemoveIndex(index) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove from queue",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 9. Reusable 10-Band LibVLC Equalizer Panel + Modal Sheet Wrapper
// =========================================================================

@Composable
fun EqualizerBottomSheet(
    eqState: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectBuiltInPreset: (Int) -> Unit,
    onSelectCustomPreset: (CustomEqPreset) -> Unit,
    onDeleteCustomPreset: (Long) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onSetBandLevel: (Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    onDismiss: () -> Unit,
) {
    AperturePlayerModalSheet(
        title = "10-Band Equalizer",
        subtitle = "Native LibVLC real-time parametric DSP",
        onDismiss = onDismiss,
    ) {
        EqualizerPanel(
            eqState = eqState,
            onToggleEnabled = onToggleEnabled,
            onSelectBuiltInPreset = onSelectBuiltInPreset,
            onSelectCustomPreset = onSelectCustomPreset,
            onDeleteCustomPreset = onDeleteCustomPreset,
            onSaveCustomPreset = onSaveCustomPreset,
            onSetPreamp = onSetPreamp,
            onSetBandLevel = onSetBandLevel,
            onResetFlat = onResetFlat,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        )
    }
}

/**
 * Reusable interactive 10-band Equalizer UI panel designed for BOTH the player bottom sheet
 * and the dedicated Settings `EqualizerScreen`.
 */
@Composable
fun EqualizerPanel(
    eqState: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectBuiltInPreset: (Int) -> Unit,
    onSelectCustomPreset: (CustomEqPreset) -> Unit,
    onDeleteCustomPreset: (Long) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onSetBandLevel: (Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Master toggle & utility actions
        TactileClayCard(
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            extrusionDepth = 3.5.dp,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = if (eqState.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Column {
                        Text(
                            text = if (eqState.enabled) "Equalizer Active" else "Equalizer Bypassed",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val activeName = when {
                            eqState.selectedCustomPresetId != null -> eqState.customPresets
                                .firstOrNull { it.id == eqState.selectedCustomPresetId }?.name ?: "Custom"
                            eqState.selectedPresetIndex >= 0 -> eqState.builtInPresets
                                .firstOrNull { it.index == eqState.selectedPresetIndex }?.name ?: "Flat"
                            else -> "Custom"
                        }
                        Text(
                            text = "Profile: $activeName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onResetFlat) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset Flat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { showSaveDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "Save Custom Preset",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = onToggleEnabled,
                    )
                }
            }
        }

        // Custom Presets (if saved)
        if (eqState.customPresets.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Saved Presets",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(eqState.customPresets, key = { it.id }) { preset ->
                        val selected = eqState.selectedCustomPresetId == preset.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCustomPreset(preset) },
                            label = { Text(preset.name) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete ${preset.name}",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDeleteCustomPreset(preset.id) },
                                )
                            },
                        )
                    }
                }
            }
        }

        // Built-in VLC Presets
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "VLC Presets",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(eqState.builtInPresets, key = { it.index }) { preset ->
                    val selected = eqState.selectedPresetIndex == preset.index &&
                        eqState.selectedCustomPresetId == null
                    TactileClayChip(
                        label = preset.name,
                        selected = selected,
                        onClick = { onSelectBuiltInPreset(preset.index) },
                    )
                }
            }
        }

        // Preamp Control
        TactileClayCard(
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            extrusionDepth = 3.dp,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Preamp",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${VlcEqualizerController.formatDbLabel(eqState.preampDb)} dB",
                        style = TabularMonoStyle.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = eqState.preampDb.coerceIn(-20f, 20f),
                    onValueChange = onSetPreamp,
                    valueRange = -20f..20f,
                    enabled = eqState.enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }

        // 10-Band Interactive Vertical Graphic Equalizer Deck
        TactileClayCard(
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            extrusionDepth = 4.dp,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                eqState.bands.forEach { band ->
                    VerticalEqBandFader(
                        band = band,
                        enabled = eqState.enabled,
                        onLevelChange = { db -> onSetBandLevel(band.index, db) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Equalizer Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it.take(28) },
                    label = { Text("Preset Name") },
                    placeholder = { Text("e.g. Cinema Bass") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(presetNameInput)
                        presetNameInput = ""
                        showSaveDialog = false
                    },
                    enabled = presetNameInput.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun VerticalEqBandFader(
    band: EqBandInfo,
    enabled: Boolean,
    onLevelChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = MaterialTheme.apertureColors
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val activeAlpha = if (enabled) 1f else 0.38f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = VlcEqualizerController.formatDbLabel(band.levelDb),
            style = TabularMonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
            color = (if (kotlin.math.abs(band.levelDb) > 0.2f) scheme.primary else scheme.onSurfaceVariant)
                .copy(alpha = activeAlpha),
            maxLines = 1,
        )

        Box(
            modifier = Modifier
                .width(26.dp)
                .height(152.dp)
                .tactileClayWell(
                    shape = ApertureCornerShapes.Pill,
                    wellColor = extended.clayWellBg,
                )
                .pointerInput(enabled, band.index) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val db = -20f + frac * 40f
                        onLevelChange((db * 2f).roundToInt() / 2f)
                    }
                }
                .pointerInput(enabled, band.index) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val db = -20f + frac * 40f
                        onLevelChange((db * 2f).roundToInt() / 2f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val normalized = ((band.levelDb + 20f) / 40f).coerceIn(0f, 1f)
            val eqStart = extended.eqBarStart.copy(alpha = activeAlpha)
            val eqEnd = extended.eqBarEnd.copy(alpha = activeAlpha)
            val zeroLine = scheme.outline.copy(alpha = 0.45f)
            val thumbColor = scheme.primary.copy(alpha = activeAlpha)
            val thumbExtrusion = deriveClayExtrusionFor(scheme.primary, isDark).copy(alpha = activeAlpha)

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 0f || size.height <= 0f) return@Canvas
                val trackW = 6.dp.toPx()
                val cx = size.width / 2f
                val padV = 10.dp.toPx()
                val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                val midY = padV + usableH / 2f
                val thumbY = padV + usableH * (1f - normalized)

                // Zero dB hairline reference
                drawLine(
                    color = zeroLine,
                    start = Offset(cx - 7.dp.toPx(), midY),
                    end = Offset(cx + 7.dp.toPx(), midY),
                    strokeWidth = 1.dp.toPx(),
                )

                // Active fill from 0 dB center toward thumb
                val topY = minOf(midY, thumbY)
                val fillH = kotlin.math.abs(midY - thumbY)
                if (fillH > 1f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(eqEnd, eqStart)),
                        topLeft = Offset(cx - trackW / 2f, topY),
                        size = Size(trackW, fillH),
                        cornerRadius = CornerRadius(trackW / 2f),
                    )
                }

                // Extruded 3D clay circular fader cap
                drawCircle(
                    color = thumbExtrusion,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, thumbY + 2.dp.toPx()),
                )
                drawCircle(
                    color = thumbColor,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, thumbY),
                )
                drawCircle(
                    color = Color.White.copy(alpha = activeAlpha * 0.9f),
                    radius = 2.6.dp.toPx(),
                    center = Offset(cx - 0.8.dp.toPx(), thumbY - 0.8.dp.toPx()),
                )
            }
        }

        Text(
            text = band.label,
            style = TabularMonoStyle.copy(fontSize = 9.5.sp),
            color = scheme.onSurfaceVariant.copy(alpha = activeAlpha),
            maxLines = 1,
        )
    }
}

@Composable
private fun SheetSectionTitle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
