package dev.solus.aperture.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.RepeatMode
import dev.solus.aperture.player.engine.PlayerController
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalIsDarkTheme
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayIconButton
import dev.solus.aperture.theme.TimecodeDisplayStyle
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.deriveClayExtrusionFor
import dev.solus.aperture.theme.deriveClayHighlightFor
import dev.solus.aperture.theme.tactileClaySurface
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.AnimatedEqBars
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.GlassPillButton
import java.util.Locale

/**
 * Full-screen Tactile Extrusion Claymorphism Audio Player sheet featuring ambient theme-matched
 * radial glow, sculpted extruded artwork frame, format/bitrate badges, tactile clay transport deck,
 * recessed seekbar well, and quick access to 10-band EQ, Speed, Sleep Timer, Queue, and Video mode.
 */
@Composable
fun AudioPlayerSheet(
    playerController: PlayerController,
    onDismiss: () -> Unit,
    onSwitchToVideo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by playerController.uiState.collectAsStateWithLifecycle()
    val eqState by playerController.equalizer.state.collectAsStateWithLifecycle()
    val bookmarks by playerController.bookmarksForCurrentMedia.collectAsStateWithLifecycle()

    val item = uiState.currentItem
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val isDark = LocalIsDarkTheme.current
    val reduceMotion = LocalReduceMotion.current

    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            playerController.addExternalSubtitle(uri)
        }
    }

    BackHandler {
        if (activeSheet != ActivePlayerSheet.NONE) {
            activeSheet = ActivePlayerSheet.NONE
        } else {
            onDismiss()
        }
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying || reduceMotion) 1f else 0.94f,
        animationSpec = ApertureMotion.gentleSpring(),
        label = "audio_artwork_scale",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        extended.accentGlow.copy(alpha = 0.42f),
                        scheme.tertiary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    radius = 950f,
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // --- Top Header Row ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TactileClayIconButton(
                    onClick = onDismiss,
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize audio player",
                    size = 42.dp,
                    iconSize = 24.dp,
                    extrusionDepth = 3.dp,
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AnimatedEqBars(isPlaying = uiState.isPlaying, width = 14.dp, height = 12.dp)
                        Text(
                            text = "NOW PLAYING",
                            style = TabularMonoStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            ),
                            color = scheme.primary,
                        )
                    }
                    if (uiState.queue.size > 1 && uiState.currentIndex >= 0) {
                        Text(
                            text = "Track ${uiState.currentIndex + 1} of ${uiState.queue.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                TactileClayIconButton(
                    onClick = { activeSheet = ActivePlayerSheet.MEDIA_INFO },
                    icon = Icons.Rounded.Info,
                    contentDescription = "Codec Inspector",
                    size = 42.dp,
                    iconSize = 20.dp,
                    extrusionDepth = 3.dp,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- Sculpted Tactile Clay Album Artwork Frame ---
            val artShape = RoundedCornerShape(30.dp)
            val artFrameColor = scheme.surfaceContainerHigh
            Box(
                modifier = Modifier
                    .widthIn(max = 316.dp)
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artworkScale
                        scaleY = artworkScale
                    }
                    .tactileClaySurface(
                        shape = artShape,
                        containerColor = artFrameColor,
                        extrusionColor = deriveClayExtrusionFor(artFrameColor, isDark),
                        highlightColor = deriveClayHighlightFor(artFrameColor, isDark),
                        shadowColor = extended.clayShadow,
                        extrusionDepth = 6.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val artModel = item?.artworkUri ?: item?.uri?.takeIf { item.mediaType == MediaType.VIDEO }
                if (!artModel.isNullOrBlank()) {
                    AsyncImage(
                        model = artModel,
                        contentDescription = item?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(artShape),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .tactileClayWell(
                                shape = CircleShape,
                                wellColor = scheme.primary.copy(alpha = 0.14f),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // --- Track Title, Artist, Format Badges & Favorite Heart ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item?.title ?: "Nothing Playing",
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitleText = listOfNotNull(
                        item?.artist?.takeIf { it.isNotBlank() },
                        item?.album?.takeIf { it.isNotBlank() },
                    ).joinToString(" — ").ifBlank {
                        item?.folderName?.ifBlank { "Aperture Universal Audio" }.orEmpty()
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                TactileClayIconButton(
                    onClick = { playerController.toggleFavoriteCurrent() },
                    icon = if (uiState.isCurrentFavorite) {
                        Icons.Rounded.Favorite
                    } else {
                        Icons.Rounded.FavoriteBorder
                    },
                    contentDescription = if (uiState.isCurrentFavorite) "Remove Favorite" else "Favorite",
                    size = 44.dp,
                    iconSize = 22.dp,
                    containerColor = if (uiState.isCurrentFavorite) {
                        extended.favoriteHeart.copy(alpha = 0.18f)
                    } else {
                        scheme.surfaceContainerHigh
                    },
                    contentColor = if (uiState.isCurrentFavorite) {
                        extended.favoriteHeart
                    } else {
                        scheme.onSurfaceVariant
                    },
                    extrusionDepth = 3.dp,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // --- Audio Format / Sample Rate / Bitrate Badges ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val codecTag = uiState.codecMetadata.audioCodec
                    .ifBlank { item?.codecHint.orEmpty() }
                if (codecTag.isNotBlank()) {
                    CodecBadge(label = codecTag, style = CodecBadgeStyle.ACCENT)
                }
                if (uiState.codecMetadata.audioSampleRateHz > 0) {
                    val khz = String.format(Locale.US, "%.1fkHz", uiState.codecMetadata.audioSampleRateHz / 1000f)
                    CodecBadge(label = khz, style = CodecBadgeStyle.STANDARD)
                }
                if (uiState.codecMetadata.audioBitrateKbps > 0) {
                    CodecBadge(label = "${uiState.codecMetadata.audioBitrateKbps}kbps", style = CodecBadgeStyle.STANDARD)
                }
                if (eqState.enabled) {
                    CodecBadge(label = "EQ ON", style = CodecBadgeStyle.ACCENT)
                }
                if (uiState.volumePercent > 100) {
                    CodecBadge(label = "${uiState.volumePercent}% BOOST", style = CodecBadgeStyle.ACCENT)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // --- Sculpted Recessed Seekbar Deck ---
            val durationMs = uiState.durationMs.coerceAtLeast(0L)
            val sliderPosition = if (isScrubbing) scrubValue else uiState.progressFraction
            val displayedPosMs = if (isScrubbing) {
                (scrubValue * durationMs).toLong()
            } else {
                uiState.positionMs
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileClayWell(
                        shape = RoundedCornerShape(18.dp),
                        wellColor = extended.clayWellBg,
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Slider(
                    value = sliderPosition.coerceIn(0f, 1f),
                    onValueChange = { value ->
                        isScrubbing = true
                        scrubValue = value
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        if (durationMs > 0L) {
                            playerController.seekTo((scrubValue * durationMs).toLong())
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = extended.seekbarActive,
                        activeTrackColor = extended.seekbarActive,
                        inactiveTrackColor = extended.seekbarTrack,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = MediaFormatUtils.formatDuration(displayedPosMs),
                        style = TimecodeDisplayStyle,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = MediaFormatUtils.formatDuration(durationMs),
                        style = TimecodeDisplayStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- Tactile Clay Primary Transport Controls ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TactileClayIconButton(
                    onClick = { playerController.toggleShuffle() },
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    size = 42.dp,
                    iconSize = 20.dp,
                    selected = uiState.shuffleEnabled,
                    extrusionDepth = 3.dp,
                )

                TactileClayIconButton(
                    onClick = { playerController.skipPrevious() },
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    size = 52.dp,
                    iconSize = 28.dp,
                    extrusionDepth = 3.5.dp,
                )

                Box(contentAlignment = Alignment.Center) {
                    TactileClayIconButton(
                        onClick = { playerController.togglePlayPause() },
                        icon = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                        size = 74.dp,
                        iconSize = 38.dp,
                        selected = true,
                        extrusionDepth = 5.dp,
                    )
                    if (uiState.isBuffering) {
                        CircularProgressIndicator(
                            color = scheme.primary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(84.dp),
                        )
                    }
                }

                TactileClayIconButton(
                    onClick = { playerController.skipNext() },
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    size = 52.dp,
                    iconSize = 28.dp,
                    enabled = uiState.hasNext,
                    extrusionDepth = 3.5.dp,
                )

                TactileClayIconButton(
                    onClick = { playerController.cycleRepeatMode() },
                    icon = if (uiState.repeatMode == RepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = uiState.repeatMode.label,
                    size = 42.dp,
                    iconSize = 20.dp,
                    selected = uiState.repeatMode != RepeatMode.OFF,
                    extrusionDepth = 3.dp,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // --- Tactile Clay Quick Action Pill Rail ---
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                if (item != null && item.mediaType != MediaType.AUDIO) {
                    item("switch_video") {
                        GlassPillButton(
                            text = "Watch Video",
                            icon = Icons.Rounded.Videocam,
                            selected = true,
                            onClick = {
                                playerController.setAudioOnlyMode(false)
                                onSwitchToVideo()
                            },
                        )
                    }
                }
                item("speed") {
                    GlassPillButton(
                        text = MediaFormatUtils.formatPlaybackSpeed(uiState.playbackSpeed),
                        icon = Icons.Rounded.Speed,
                        selected = kotlin.math.abs(uiState.playbackSpeed - 1.0f) > 0.01f,
                        textStyle = TabularMonoStyle.copy(fontSize = 11.5.sp),
                        onClick = { activeSheet = ActivePlayerSheet.SPEED },
                    )
                }
                item("eq") {
                    GlassPillButton(
                        text = "10-Band EQ",
                        icon = Icons.Rounded.Equalizer,
                        selected = eqState.enabled,
                        onClick = { activeSheet = ActivePlayerSheet.EQUALIZER },
                    )
                }
                item("sleep") {
                    GlassPillButton(
                        text = if (uiState.sleepTimerState.isActive && !uiState.sleepTimerState.endOfMedia) {
                            MediaFormatUtils.formatDuration(uiState.sleepTimerState.remainingMs)
                        } else if (uiState.sleepTimerState.endOfMedia) {
                            "End of Track"
                        } else {
                            "Sleep Timer"
                        },
                        icon = Icons.Rounded.Bedtime,
                        selected = uiState.sleepTimerState.isActive,
                        onClick = { activeSheet = ActivePlayerSheet.SLEEP_TIMER },
                    )
                }
                item("ab_loop") {
                    GlassPillButton(
                        text = "A–B Loop",
                        icon = Icons.Rounded.Loop,
                        selected = uiState.abLoopState.isActive,
                        onClick = { activeSheet = ActivePlayerSheet.AB_LOOP },
                    )
                }
                item("tracks") {
                    GlassPillButton(
                        text = "Tracks",
                        icon = Icons.Rounded.Subtitles,
                        onClick = { activeSheet = ActivePlayerSheet.TRACKS },
                    )
                }
                item("bookmarks") {
                    GlassPillButton(
                        text = "Bookmarks",
                        icon = Icons.Rounded.Bookmark,
                        onClick = { activeSheet = ActivePlayerSheet.BOOKMARKS_CHAPTERS },
                    )
                }
                item("queue") {
                    GlassPillButton(
                        text = "Queue (${uiState.queue.size})",
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        onClick = { activeSheet = ActivePlayerSheet.QUEUE },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // --- Modal Bottom Sheets ---
    when (activeSheet) {
        ActivePlayerSheet.NONE -> Unit

        ActivePlayerSheet.SPEED -> PlaybackSpeedSheet(
            currentSpeed = uiState.playbackSpeed,
            onSpeedChange = { playerController.setPlaybackSpeed(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.EQUALIZER -> EqualizerBottomSheet(
            eqState = eqState,
            onToggleEnabled = { playerController.equalizer.setEnabled(it) },
            onSelectBuiltInPreset = { playerController.equalizer.selectBuiltInPreset(it) },
            onSelectCustomPreset = { playerController.equalizer.applyCustomPreset(it) },
            onDeleteCustomPreset = { playerController.equalizer.deleteCustomPreset(it) },
            onSaveCustomPreset = { playerController.equalizer.saveCustomPreset(it) },
            onSetPreamp = { playerController.equalizer.setPreamp(it) },
            onSetBandLevel = { idx, db -> playerController.equalizer.setBandLevel(idx, db) },
            onResetFlat = { playerController.equalizer.resetFlat() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.SLEEP_TIMER -> SleepTimerSheet(
            sleepTimerState = uiState.sleepTimerState,
            onStartMinutes = { playerController.startSleepTimerMinutes(it) },
            onStartEndOfMedia = { playerController.startSleepTimerEndOfMedia() },
            onCancel = { playerController.cancelSleepTimer() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.AB_LOOP -> ABLoopSheet(
            abLoopState = uiState.abLoopState,
            currentPositionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            onSetPointA = { playerController.setABLoopPointA() },
            onSetPointB = { playerController.setABLoopPointB() },
            onClear = { playerController.clearABLoop() },
            onJumpToA = { uiState.abLoopState.pointAMs?.let { playerController.seekTo(it) } },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.TRACKS -> TrackSelectorSheet(
            audioTracks = uiState.audioTracks,
            selectedAudioTrackId = uiState.selectedAudioTrackId,
            subtitleTracks = uiState.subtitleTracks,
            selectedSubtitleTrackId = uiState.selectedSubtitleTrackId,
            videoTracks = uiState.videoTracks,
            selectedVideoTrackId = uiState.selectedVideoTrackId,
            audioDelayMs = uiState.audioDelayMs,
            subtitleDelayMs = uiState.subtitleDelayMs,
            onSelectAudioTrack = { playerController.selectAudioTrack(it) },
            onSelectSubtitleTrack = { playerController.selectSubtitleTrack(it) },
            onSelectVideoTrack = { playerController.selectVideoTrack(it) },
            onLoadExternalSubtitle = { subtitlePickerLauncher.launch(arrayOf("*/*")) },
            onSetAudioDelayMs = { playerController.setAudioDelayMs(it) },
            onSetSubtitleDelayMs = { playerController.setSubtitleDelayMs(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.BOOKMARKS_CHAPTERS -> BookmarksChaptersSheet(
            chapters = uiState.chapters,
            currentChapterIndex = uiState.currentChapterIndex,
            bookmarks = bookmarks,
            currentPositionMs = uiState.positionMs,
            onSelectChapter = { playerController.selectChapter(it) },
            onSeekToPosition = { playerController.seekTo(it) },
            onAddBookmark = { label -> playerController.addBookmarkAtCurrentPosition(label) },
            onDeleteBookmark = { id -> playerController.deleteBookmark(id) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.MEDIA_INFO -> MediaInfoSheet(
            item = uiState.currentItem,
            codecMetadata = uiState.codecMetadata,
            durationMs = uiState.durationMs,
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.QUEUE -> QueueSheet(
            uiState = uiState,
            onJumpToIndex = { playerController.jumpToQueueIndex(it) },
            onRemoveIndex = { playerController.removeFromQueue(it) },
            onToggleShuffle = { playerController.toggleShuffle() },
            onCycleRepeat = { playerController.cycleRepeatMode() },
            onClearQueue = {
                playerController.clearQueue()
                onDismiss()
            },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        )

        ActivePlayerSheet.ASPECT_RATIO -> Unit
    }
}
