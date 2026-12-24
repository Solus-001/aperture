package dev.solus.aperture.player.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solus.aperture.player.engine.PlayerController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Full-screen cinema video player embedding LibVLC's [VLCVideoLayout] with safe surface
 * attachment across lifecycle & PiP transitions, immersive edge-to-edge system bar handling,
 * gesture HUD layer, cinema overlay deck, and full VLC+ modal bottom sheets.
 */
@Composable
fun VideoPlayerScreen(
    playerController: PlayerController,
    isInPictureInPictureMode: Boolean,
    onNavigateBack: () -> Unit,
    onSwitchToAudioPlayer: () -> Unit,
    onRequestEnterPip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current

    val uiState by playerController.uiState.collectAsStateWithLifecycle()
    val preferences by playerController.preferences.collectAsStateWithLifecycle()
    val eqState by playerController.equalizer.state.collectAsStateWithLifecycle()
    val bookmarks by playerController.bookmarksForCurrentMedia.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }
    var unlockHintNonce by remember { mutableIntStateOf(0) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var videoLayoutRef by remember { mutableStateOf<VLCVideoLayout?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    // External subtitle SAF document picker
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            playerController.addExternalSubtitle(uri)
        }
    }

    // Collect transient engine status messages (snapshot saved, bookmark saved, subtitle added)
    LaunchedEffect(playerController) {
        playerController.statusMessages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Ensure video track is active when entering VideoPlayerScreen
    LaunchedEffect(Unit) {
        if (playerController.uiState.value.isAudioOnlyMode) {
            playerController.setAudioOnlyMode(false)
        }
    }

    // Hide all overlays & sheets cleanly when entering PiP mode
    LaunchedEffect(isInPictureInPictureMode) {
        if (isInPictureInPictureMode) {
            controlsVisible = false
            activeSheet = ActivePlayerSheet.NONE
        }
    }

    // Auto-hide controls after 4 seconds of inactivity while playing
    LaunchedEffect(controlsVisible, uiState.isPlaying, isScrubbing, activeSheet, interactionNonce, isLocked) {
        if (controlsVisible && uiState.isPlaying && !isScrubbing && activeSheet == ActivePlayerSheet.NONE && !isLocked) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    // Auto-hide locked screen unlock pill after 3 seconds
    LaunchedEffect(unlockHintNonce) {
        if (unlockHintNonce > 0) {
            showUnlockHint = true
            delay(3_000L)
            showUnlockHint = false
        }
    }

    // Keep screen on while actively playing video
    DisposableEffect(activity, uiState.isPlaying) {
        val window = activity?.window
        if (window != null) {
            if (uiState.isPlaying) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Edge-to-edge immersive system bars synced with overlay visibility
    LaunchedEffect(activity, view, controlsVisible, isInPictureInPictureMode, isLocked) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (controlsVisible && !isLocked && !isInPictureInPictureMode) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Restore system bars, brightness override, and orientation when leaving VideoPlayerScreen
    DisposableEffect(activity, view) {
        if (preferences.autoRotateVideo) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        onDispose {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Safe VLCVideoLayout attach/detach across ON_START / ON_STOP (preserving PiP during ON_PAUSE!)
    DisposableEffect(lifecycleOwner, videoLayoutRef) {
        val observer = LifecycleEventObserver { _, event ->
            val layout = videoLayoutRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_START -> {
                    playerController.attachVideoLayout(layout)
                }
                Lifecycle.Event.ON_STOP -> {
                    playerController.detachVideoLayout(layout)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerController.detachVideoLayout(videoLayoutRef)
        }
    }

    BackHandler {
        when {
            activeSheet != ActivePlayerSheet.NONE -> activeSheet = ActivePlayerSheet.NONE
            isLocked -> unlockHintNonce++
            else -> onNavigateBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // --- LibVLC Hardware Video & Subtitle Surface ---
        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).also { layout ->
                    videoLayoutRef = layout
                    playerController.attachVideoLayout(layout)
                }
            },
            update = { layout ->
                if (videoLayoutRef !== layout) {
                    videoLayoutRef = layout
                }
                playerController.attachVideoLayout(layout)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // --- Touch Gestures Layer (disabled in PiP) ---
        if (!isInPictureInPictureMode) {
            PlayerGestureOverlay(
                isLocked = isLocked,
                isPlaying = uiState.isPlaying,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                volumePercent = uiState.volumePercent,
                preferences = preferences,
                onSingleTap = {
                    controlsVisible = !controlsVisible
                    if (controlsVisible) interactionNonce++
                },
                onLockedTap = {
                    unlockHintNonce++
                },
                onTogglePlayPause = { playerController.togglePlayPause() },
                onSeekCommit = { targetMs -> playerController.seekTo(targetMs) },
                onQuickSeekBy = { deltaMs -> playerController.seekBy(deltaMs) },
                onVolumeBoostChange = { pct -> playerController.setVolumePercent(pct) },
                onLongPress2xChanged = { active -> playerController.setTemporaryBoostSpeed(active, 2.0f) },
                onPinchZoom = { zoomIn -> playerController.toggleFitFillAspectRatio(zoomIn) },
                modifier = Modifier.fillMaxSize(),
            )

            // --- Full Cinema Overlay HUD ---
            VideoPlayerOverlay(
                uiState = uiState,
                visible = controlsVisible,
                isLocked = isLocked,
                showUnlockHint = showUnlockHint,
                doubleTapSeekSeconds = preferences.doubleTapSeekSeconds,
                onInteract = { interactionNonce++ },
                onScrubbingChanged = { scrubbing -> isScrubbing = scrubbing },
                onNavigateBack = onNavigateBack,
                onToggleLock = {
                    isLocked = !isLocked
                    if (isLocked) {
                        controlsVisible = false
                        unlockHintNonce++
                    } else {
                        controlsVisible = true
                        interactionNonce++
                    }
                },
                onSwitchToAudioOnly = {
                    playerController.setAudioOnlyMode(true)
                    onSwitchToAudioPlayer()
                },
                onRequestPip = onRequestEnterPip,
                onToggleOrientation = {
                    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    activity?.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                },
                onTogglePlayPause = { playerController.togglePlayPause() },
                onSeekTo = { posMs -> playerController.seekTo(posMs) },
                onSeekBy = { deltaMs -> playerController.seekBy(deltaMs) },
                onSkipPrevious = { playerController.skipPrevious() },
                onSkipNext = { playerController.skipNext() },
                onOpenSheet = { sheet -> activeSheet = sheet },
                onCaptureSnapshot = { playerController.captureSnapshot() },
                onFrameStep = { playerController.stepFrameForward() },
                onToggleFavorite = { playerController.toggleFavoriteCurrent() },
                modifier = Modifier.fillMaxSize(),
            )

            // --- Error Recovery Card ---
            uiState.errorMessage?.let { errorText ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB3000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 340.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(22.dp),
                            )
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "Playback Error",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    playerController.clearError()
                                    onNavigateBack()
                                },
                            ) {
                                Text("Close")
                            }
                            Button(
                                onClick = {
                                    playerController.clearError()
                                    playerController.retryCurrent()
                                },
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // --- Transient Toast / Snackbar Feedback ---
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            )
        }
    }

    // --- Modal Bottom Sheets ---
    if (!isInPictureInPictureMode) {
        when (activeSheet) {
            ActivePlayerSheet.NONE -> Unit

            ActivePlayerSheet.TRACKS -> {
                TrackSelectorSheet(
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
            }

            ActivePlayerSheet.SPEED -> {
                PlaybackSpeedSheet(
                    currentSpeed = uiState.playbackSpeed,
                    onSpeedChange = { playerController.setPlaybackSpeed(it) },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.ASPECT_RATIO -> {
                AspectRatioSheet(
                    currentMode = uiState.aspectRatioMode,
                    onSelectMode = { playerController.setAspectRatio(it) },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.AB_LOOP -> {
                ABLoopSheet(
                    abLoopState = uiState.abLoopState,
                    currentPositionMs = uiState.positionMs,
                    durationMs = uiState.durationMs,
                    onSetPointA = { playerController.setABLoopPointA() },
                    onSetPointB = { playerController.setABLoopPointB() },
                    onClear = { playerController.clearABLoop() },
                    onJumpToA = {
                        uiState.abLoopState.pointAMs?.let { playerController.seekTo(it) }
                    },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.EQUALIZER -> {
                EqualizerBottomSheet(
                    eqState = eqState,
                    onToggleEnabled = { playerController.equalizer.setEnabled(it) },
                    onSelectBuiltInPreset = { playerController.equalizer.selectBuiltInPreset(it) },
                    onSelectCustomPreset = { playerController.equalizer.applyCustomPreset(it) },
                    onDeleteCustomPreset = { playerController.equalizer.deleteCustomPreset(it) },
                    onSaveCustomPreset = { playerController.equalizer.saveCustomPreset(it) },
                    onSetPreamp = { playerController.equalizer.setPreamp(it) },
                    onSetBandLevel = { band, db -> playerController.equalizer.setBandLevel(band, db) },
                    onResetFlat = { playerController.equalizer.resetFlat() },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.SLEEP_TIMER -> {
                SleepTimerSheet(
                    sleepTimerState = uiState.sleepTimerState,
                    onStartMinutes = { playerController.startSleepTimerMinutes(it) },
                    onStartEndOfMedia = { playerController.startSleepTimerEndOfMedia() },
                    onCancel = { playerController.cancelSleepTimer() },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.BOOKMARKS_CHAPTERS -> {
                BookmarksChaptersSheet(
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
            }

            ActivePlayerSheet.MEDIA_INFO -> {
                MediaInfoSheet(
                    item = uiState.currentItem,
                    codecMetadata = uiState.codecMetadata,
                    durationMs = uiState.durationMs,
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }

            ActivePlayerSheet.QUEUE -> {
                QueueSheet(
                    uiState = uiState,
                    onJumpToIndex = { playerController.jumpToQueueIndex(it) },
                    onRemoveIndex = { playerController.removeFromQueue(it) },
                    onToggleShuffle = { playerController.toggleShuffle() },
                    onCycleRepeat = { playerController.cycleRepeatMode() },
                    onClearQueue = {
                        playerController.clearQueue()
                        onNavigateBack()
                    },
                    onDismiss = { activeSheet = ActivePlayerSheet.NONE },
                )
            }
        }
    }
}
