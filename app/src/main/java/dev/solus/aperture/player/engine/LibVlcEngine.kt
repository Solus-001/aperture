package dev.solus.aperture.player.engine

import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import dev.solus.aperture.BuildConfig
import dev.solus.aperture.domain.model.ABLoopState
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.ChapterInfo
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.MediaCodecMetadata
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.domain.model.TitleInfo
import dev.solus.aperture.domain.model.TrackInfo
import dev.solus.aperture.domain.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

sealed interface SnapshotResult {
    data class Success(val uri: Uri, val displayName: String) : SnapshotResult
    data class Error(val message: String) : SnapshotResult
}

/**
 * Low-level LibVLC media engine wrapping [LibVLC] and [MediaPlayer] with strict native
 * resource lifecycle safety, scoped-storage FD playback, full codec inspection, A-B looping,
 * software gain up to 200%, frame stepping, and hardware-accelerated surface snapshot capture.
 */
class LibVlcEngine(
    context: Context,
    private val onEndReached: () -> Unit = {},
    private val onError: (String) -> Unit = {},
    private val onPlayerInstanceChanged: (MediaPlayer?) -> Unit = {},
) {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var libVlc: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private var activeAssetFd: AssetFileDescriptor? = null
    private var attachedLayout: VLCVideoLayout? = null

    private var engineConfigSignature: EngineConfigSignature? = null
    private var currentPrefs: UserPreferences = UserPreferences()
    private var pendingSeekMs: Long = 0L
    private var savedVideoTrackId: Int = -1
    private var isDucked: Boolean = false
    private var lastAppliedBoostEnabled: Boolean = true
    private var abLoopWatcherJob: Job? = null
    private var metadataRefreshJob: Job? = null

    private val _state = MutableStateFlow(
        PlayerUiState(libVlcVersion = DEFAULT_LIBVLC_VERSION),
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    val libVlcVersion: String
        get() = _state.value.libVlcVersion.ifBlank { DEFAULT_LIBVLC_VERSION }

    /**
     * Initializes (or re-initializes if engine-level options changed) the native LibVLC engine.
     * Pre-flights native libraries via [LibVlcNativeLoader] so `LibVLC.loadLibraries()` can never
     * call `System.exit(1)` and crash the process.
     */
    fun ensureInitialized(prefs: UserPreferences, forceRebuild: Boolean = false): Boolean {
        currentPrefs = prefs
        lastAppliedBoostEnabled = prefs.audioBoostEnabled
        val targetSignature = EngineConfigSignature.from(prefs)

        val needsRebuild = forceRebuild ||
            libVlc == null ||
            libVlc?.isReleased == true ||
            mediaPlayer == null ||
            mediaPlayer?.isReleased == true ||
            (engineConfigSignature != null && engineConfigSignature != targetSignature && !_state.value.isPlaying)

        if (!needsRebuild) return true

        if (!LibVlcNativeLoader.ensureLoaded()) {
            val errMsg = LibVlcNativeLoader.errorMessage ?: "LibVLC native library could not be loaded."
            _state.update { it.copy(errorMessage = errMsg, isPlaying = false, isBuffering = false) }
            onError(errMsg)
            return false
        }

        val previousLayout = attachedLayout
        releaseNativeObjectsOnly()

        val options = buildLibVlcOptions(prefs, debugLogging = BuildConfig.DEBUG)
        val createdVlc = runCatching { LibVLC(appContext, options) }.getOrElse { err ->
            val errMsg = err.localizedMessage ?: "Failed to initialize LibVLC engine."
            _state.update { it.copy(errorMessage = errMsg, isPlaying = false, isBuffering = false) }
            onError(errMsg)
            return false
        }
        val createdPlayer = runCatching { MediaPlayer(createdVlc) }.getOrElse { err ->
            runCatching { if (!createdVlc.isReleased) createdVlc.release() }
            val errMsg = err.localizedMessage ?: "Failed to create LibVLC MediaPlayer."
            _state.update { it.copy(errorMessage = errMsg, isPlaying = false, isBuffering = false) }
            onError(errMsg)
            return false
        }

        libVlc = createdVlc
        mediaPlayer = createdPlayer
        engineConfigSignature = targetSignature

        createdPlayer.setEventListener { event ->
            handleVlcEvent(event)
        }

        if (previousLayout != null) {
            attachVideoLayout(previousLayout)
        }

        applyAspectRatioInternal(_state.value.aspectRatioMode)
        applyEffectiveVolumeInternal(_state.value.volumePercent)
        onPlayerInstanceChanged(createdPlayer)

        val version = queryLibVlcVersionAfterInit()
        _state.update {
            it.copy(
                libVlcVersion = version,
                codecMetadata = it.codecMetadata.copy(libVlcVersion = version),
            )
        }
        return true
    }

    fun updatePreferences(prefs: UserPreferences) {
        currentPrefs = prefs
        lastAppliedBoostEnabled = prefs.audioBoostEnabled
        val clampedVol = MediaFormatUtils.clampVolumePercent(_state.value.volumePercent, prefs.audioBoostEnabled)
        if (clampedVol != _state.value.volumePercent) {
            setVolumePercent(clampedVol, prefs.audioBoostEnabled)
        }
        // Only rebuild LibVLC when idle so active playback isn't disrupted mid-scene
        if (!_state.value.isPlaying && libVlc != null) {
            val sig = EngineConfigSignature.from(prefs)
            if (sig != engineConfigSignature) {
                ensureInitialized(prefs, forceRebuild = true)
            }
        }
    }

    fun attachVideoLayout(layout: VLCVideoLayout) {
        val mp = mediaPlayer ?: run {
            attachedLayout = layout
            return
        }
        if (mp.isReleased) return
        if (attachedLayout === layout && mp.vlcVout.areViewsAttached()) return

        runCatching {
            if (mp.vlcVout.areViewsAttached()) {
                mp.detachViews()
            }
            attachedLayout = layout
            mp.attachViews(layout, null, true, false)
            applyAspectRatioInternal(_state.value.aspectRatioMode)
        }
    }

    fun detachVideoLayout(layout: VLCVideoLayout? = null) {
        if (layout != null && attachedLayout !== layout) return
        val mp = mediaPlayer
        attachedLayout = null
        if (mp != null && !mp.isReleased) {
            runCatching {
                if (mp.vlcVout.areViewsAttached()) {
                    mp.detachViews()
                }
            }
        }
    }

    fun loadAndPlay(
        item: MediaItem,
        prefs: UserPreferences,
        startPositionMs: Long = 0L,
        audioOnly: Boolean = false,
        httpHeaders: Map<String, String> = emptyMap(),
        companionAudioUrl: String? = null,
        subtitleUrls: Map<String, String> = emptyMap(),
    ) {
        currentPrefs = prefs
        if (!ensureInitialized(prefs)) return
        val vlc = libVlc ?: return
        val mp = mediaPlayer ?: return
        if (vlc.isReleased || mp.isReleased) return

        stopAbLoopWatcher()
        metadataRefreshJob?.cancel()

        runCatching { mp.stop() }
        runCatching { mp.media = null }
        closeActiveFileDescriptor()

        val media = createMediaForItem(vlc, item, prefs)
        if (media == null) {
            val msg = "Unable to open media source: ${item.title}"
            _state.update { it.copy(errorMessage = msg, isPlaying = false, isBuffering = false) }
            onError(msg)
            return
        }

        configureMediaOptions(
            media = media,
            item = item,
            prefs = prefs,
            audioOnly = audioOnly,
            httpHeaders = httpHeaders,
            companionAudioUrl = companionAudioUrl,
            subtitleUrls = subtitleUrls,
        )

        pendingSeekMs = startPositionMs.coerceAtLeast(0L)
        savedVideoTrackId = -1

        val initialAspect = prefs.defaultAspectRatio
        val initialSpeed = MediaFormatUtils.clampPlaybackSpeed(prefs.defaultPlaybackSpeed)

        _state.update { current ->
            current.copy(
                currentItem = item,
                isPlaying = false,
                isBuffering = true,
                bufferingPercent = 0f,
                positionMs = pendingSeekMs,
                durationMs = item.durationMs.coerceAtLeast(0L),
                playbackSpeed = initialSpeed,
                audioTracks = emptyList(),
                selectedAudioTrackId = -1,
                subtitleTracks = emptyList(),
                selectedSubtitleTrackId = -1,
                videoTracks = emptyList(),
                selectedVideoTrackId = -1,
                chapters = emptyList(),
                currentChapterIndex = -1,
                titles = emptyList(),
                currentTitleIndex = -1,
                aspectRatioMode = initialAspect,
                audioDelayMs = 0L,
                subtitleDelayMs = 0L,
                abLoopState = ABLoopState(),
                isAudioOnlyMode = audioOnly,
                codecMetadata = MediaCodecMetadata(
                    containerFormat = item.codecHint.ifBlank { MediaFormatUtils.inferCodecHint(item.uri, item.mimeType) },
                    uri = item.uri,
                    width = item.width,
                    height = item.height,
                    isHardwareAccelerated = prefs.hardwareAccelMode != HardwareAccelMode.DISABLED,
                    libVlcVersion = libVlcVersion,
                ),
                errorMessage = null,
            )
        }

        runCatching {
            mp.media = media
            // MediaPlayer.setMedia retains its own native reference; release ours immediately to prevent leaks
            media.release()

            applyAspectRatioInternal(initialAspect)
            mp.rate = initialSpeed
            applyEffectiveVolumeInternal(_state.value.volumePercent)
            mp.play()
        }.onFailure { err ->
            runCatching { if (!media.isReleased) media.release() }
            closeActiveFileDescriptor()
            val msg = err.localizedMessage ?: "Playback failed to start"
            _state.update { it.copy(errorMessage = msg, isPlaying = false, isBuffering = false) }
            onError(msg)
        }
    }

    fun play() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.play()
            mp.rate = _state.value.playbackSpeed
            applyEffectiveVolumeInternal(_state.value.volumePercent)
        }
    }

    fun pause() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        if (mp.isPlaying) pause() else play()
    }

    fun stop() {
        stopAbLoopWatcher()
        metadataRefreshJob?.cancel()
        pendingSeekMs = 0L
        val mp = mediaPlayer
        if (mp != null && !mp.isReleased) {
            runCatching { mp.stop() }
            runCatching { mp.media = null }
        }
        closeActiveFileDescriptor()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                bufferingPercent = 0f,
                positionMs = 0L,
                abLoopState = ABLoopState(),
            )
        }
    }

    fun seekTo(positionMs: Long, fast: Boolean = false) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        val duration = _state.value.durationMs.takeIf { it > 0L } ?: mp.length.coerceAtLeast(0L)
        val clamped = if (duration > 0L) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        runCatching {
            if (mp.isSeekable || duration > 0L) {
                mp.setTime(clamped, fast)
            } else if (duration > 0L) {
                mp.setPosition((clamped.toFloat() / duration.toFloat()).coerceIn(0f, 1f), fast)
            }
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs, fast = false)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = MediaFormatUtils.clampPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = clamped) }
        val mp = mediaPlayer ?: return
        if (!mp.isReleased) {
            runCatching { mp.rate = clamped }
        }
    }

    fun setVolumePercent(volumePercent: Int, boostEnabled: Boolean = lastAppliedBoostEnabled) {
        lastAppliedBoostEnabled = boostEnabled
        val clamped = MediaFormatUtils.clampVolumePercent(volumePercent, boostEnabled)
        _state.update { it.copy(volumePercent = clamped) }
        applyEffectiveVolumeInternal(clamped)
    }

    fun setAudioDucking(ducked: Boolean) {
        if (isDucked == ducked) return
        isDucked = ducked
        applyEffectiveVolumeInternal(_state.value.volumePercent)
    }

    fun selectAudioTrack(trackId: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.audioTrack = trackId
            _state.update { state ->
                state.copy(
                    selectedAudioTrackId = trackId,
                    audioTracks = state.audioTracks.map { it.copy(isSelected = it.id == trackId) },
                )
            }
            scheduleMetadataRefresh(250L)
        }
    }

    fun selectSubtitleTrack(trackId: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.spuTrack = trackId
            _state.update { state ->
                state.copy(
                    selectedSubtitleTrackId = trackId,
                    subtitleTracks = state.subtitleTracks.map { it.copy(isSelected = it.id == trackId) },
                )
            }
        }
    }

    fun selectVideoTrack(trackId: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.videoTrack = trackId
            _state.update { state ->
                state.copy(
                    selectedVideoTrackId = trackId,
                    isAudioOnlyMode = trackId == -1,
                    videoTracks = state.videoTracks.map { it.copy(isSelected = it.id == trackId) },
                )
            }
        }
    }

    fun addExternalSubtitle(uri: Uri): Boolean {
        val mp = mediaPlayer ?: return false
        if (mp.isReleased) return false
        val targetUri = resolveSubtitleUriForVlc(uri) ?: uri
        val added = runCatching {
            mp.addSlave(IMedia.Slave.Type.Subtitle, targetUri, true)
        }.getOrDefault(false)
        if (added) {
            scheduleMetadataRefresh(350L)
        }
        return added
    }

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-10_000L, 10_000L)
        _state.update { it.copy(audioDelayMs = clamped) }
        val mp = mediaPlayer ?: return
        if (!mp.isReleased) {
            runCatching { mp.audioDelay = clamped * 1000L }
        }
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-30_000L, 30_000L)
        _state.update { it.copy(subtitleDelayMs = clamped) }
        val mp = mediaPlayer ?: return
        if (!mp.isReleased) {
            runCatching { mp.spuDelay = clamped * 1000L }
        }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _state.update { it.copy(aspectRatioMode = mode) }
        applyAspectRatioInternal(mode)
    }

    fun selectChapter(chapterIndex: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        val chapters = _state.value.chapters
        if (chapterIndex !in chapters.indices) return
        runCatching {
            mp.chapter = chapterIndex
            _state.update {
                it.copy(
                    currentChapterIndex = chapterIndex,
                    positionMs = chapters[chapterIndex].startTimeMs.coerceAtLeast(0L),
                )
            }
        }
    }

    fun nextChapter() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.nextChapter()
            refreshChaptersAndTitles(mp)
        }
    }

    fun previousChapter() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            mp.previousChapter()
            refreshChaptersAndTitles(mp)
        }
    }

    fun selectTitle(titleIndex: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        if (titleIndex !in _state.value.titles.indices) return
        runCatching {
            mp.title = titleIndex
            scheduleMetadataRefresh(300L)
        }
    }

    fun setABLoopPointA(positionMs: Long = _state.value.positionMs) {
        _state.update { it.copy(abLoopState = it.abLoopState.withPointA(positionMs)) }
        syncAbLoopWatcher()
    }

    fun setABLoopPointB(positionMs: Long = _state.value.positionMs) {
        _state.update { it.copy(abLoopState = it.abLoopState.withPointB(positionMs)) }
        syncAbLoopWatcher()
    }

    fun clearABLoop() {
        _state.update { it.copy(abLoopState = it.abLoopState.cleared()) }
        stopAbLoopWatcher()
    }

    fun setAudioOnlyMode(enabled: Boolean) {
        val mp = mediaPlayer
        _state.update { it.copy(isAudioOnlyMode = enabled) }
        if (mp == null || mp.isReleased) return
        runCatching {
            if (enabled) {
                val activeVideo = mp.videoTrack
                if (activeVideo >= 0) savedVideoTrackId = activeVideo
                mp.setVideoTrackEnabled(false)
            } else {
                mp.setVideoTrackEnabled(true)
                if (savedVideoTrackId >= 0) {
                    mp.videoTrack = savedVideoTrackId
                }
            }
        }
    }

    /**
     * Steps forward by one video frame (pauses first if currently playing).
     */
    fun nextFrame() {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
            }
            val fps = _state.value.codecMetadata.frameRate
            val frameStepMs = if (fps in 10f..120f) {
                (1000f / fps).toLong().coerceIn(16L, 100L)
            } else {
                33L
            }
            val currentPos = mp.time.takeIf { it >= 0L } ?: _state.value.positionMs
            val duration = _state.value.durationMs.takeIf { it > 0L } ?: mp.length.coerceAtLeast(0L)
            val targetMs = if (duration > 0L) {
                (currentPos + frameStepMs).coerceAtMost(duration)
            } else {
                currentPos + frameStepMs
            }
            mp.setTime(targetMs, false)
            _state.update { it.copy(positionMs = targetMs, isPlaying = false) }
        }
    }

    /**
     * Captures a lossless PNG frame from the active video surface via [PixelCopy]
     * and stores it in `Pictures/Aperture` via MediaStore.
     */
    suspend fun captureSnapshot(): SnapshotResult {
        val layout = attachedLayout
            ?: return SnapshotResult.Error("No active video surface attached")

        val surfaceView = findViewOfType<SurfaceView>(layout)
        val textureView = findViewOfType<TextureView>(layout)

        val bitmap: Bitmap? = when {
            surfaceView != null && surfaceView.width > 0 && surfaceView.height > 0 &&
                surfaceView.holder?.surface?.isValid == true -> {
                captureSurfaceBitmap(surfaceView)
            }
            textureView != null && textureView.isAvailable -> {
                withContext(Dispatchers.Main) { textureView.bitmap }
            }
            else -> null
        }

        if (bitmap == null) {
            return SnapshotResult.Error("Video frame is not ready for snapshot")
        }

        return try {
            withContext(Dispatchers.IO) {
                saveBitmapToPictures(bitmap)
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        stopAbLoopWatcher()
        metadataRefreshJob?.cancel()
        releaseNativeObjectsOnly()
        onPlayerInstanceChanged(null)
        engineScope.cancel()
    }

    private fun releaseNativeObjectsOnly() {
        val mp = mediaPlayer
        if (mp != null && !mp.isReleased) {
            runCatching { mp.setEventListener(null) }
            runCatching {
                if (mp.vlcVout.areViewsAttached()) {
                    mp.detachViews()
                }
            }
            runCatching { mp.stop() }
            runCatching { mp.media = null }
            runCatching { mp.release() }
        }
        mediaPlayer = null
        attachedLayout = null

        closeActiveFileDescriptor()

        val vlc = libVlc
        if (vlc != null && !vlc.isReleased) {
            runCatching { vlc.release() }
        }
        libVlc = null
    }

    private fun handleVlcEvent(event: MediaPlayer.Event) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return

        when (event.type) {
            MediaPlayer.Event.Opening -> {
                _state.update { it.copy(isBuffering = true, errorMessage = null) }
            }
            MediaPlayer.Event.Buffering -> {
                val pct = event.buffering.coerceIn(0f, 100f)
                _state.update {
                    it.copy(
                        isBuffering = pct < 99.5f,
                        bufferingPercent = pct,
                    )
                }
            }
            MediaPlayer.Event.Playing -> {
                if (pendingSeekMs > 0L) {
                    val target = pendingSeekMs
                    pendingSeekMs = 0L
                    runCatching { mp.setTime(target, false) }
                }
                val duration = mp.length.takeIf { it > 0L } ?: _state.value.durationMs
                _state.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        bufferingPercent = 100f,
                        durationMs = duration,
                        errorMessage = null,
                    )
                }
                syncAbLoopWatcher()
                scheduleMetadataRefresh(180L)
            }
            MediaPlayer.Event.Paused -> {
                _state.update { it.copy(isPlaying = false, isBuffering = false) }
            }
            MediaPlayer.Event.Stopped -> {
                stopAbLoopWatcher()
                _state.update { it.copy(isPlaying = false, isBuffering = false) }
            }
            MediaPlayer.Event.LengthChanged -> {
                val len = event.lengthChanged.coerceAtLeast(0L)
                _state.update { it.copy(durationMs = len) }
            }
            MediaPlayer.Event.TimeChanged -> {
                val nowMs = event.timeChanged.coerceAtLeast(0L)
                val chapterIdx = resolveChapterIndex(nowMs, _state.value.chapters)
                _state.update { current ->
                    current.copy(
                        positionMs = nowMs,
                        currentChapterIndex = if (chapterIdx >= 0) chapterIdx else current.currentChapterIndex,
                    )
                }
                checkAbLoop(nowMs)
            }
            MediaPlayer.Event.Vout,
            MediaPlayer.Event.ESAdded,
            MediaPlayer.Event.ESDeleted,
            MediaPlayer.Event.ESSelected -> {
                scheduleMetadataRefresh(120L)
            }
            MediaPlayer.Event.EndReached -> {
                stopAbLoopWatcher()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = it.durationMs.takeIf { d -> d > 0L } ?: it.positionMs,
                    )
                }
                onEndReached()
            }
            MediaPlayer.Event.EncounteredError -> {
                stopAbLoopWatcher()
                val msg = "Unable to play this media stream or codec."
                _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    private fun checkAbLoop(positionMs: Long) {
        val ab = _state.value.abLoopState
        if (ab.shouldLoop(positionMs)) {
            val pointA = ab.pointAMs ?: return
            seekTo(pointA, fast = false)
        }
    }

    private fun syncAbLoopWatcher() {
        val ab = _state.value.abLoopState
        if (!ab.isActive) {
            stopAbLoopWatcher()
            return
        }
        if (abLoopWatcherJob?.isActive == true) return
        abLoopWatcherJob = engineScope.launch {
            while (isActive && _state.value.abLoopState.isActive) {
                val mp = mediaPlayer
                if (mp != null && !mp.isReleased && mp.isPlaying) {
                    val pos = mp.time.takeIf { it >= 0L } ?: _state.value.positionMs
                    checkAbLoop(pos)
                }
                delay(200L)
            }
        }
    }

    private fun stopAbLoopWatcher() {
        abLoopWatcherJob?.cancel()
        abLoopWatcherJob = null
    }

    private fun scheduleMetadataRefresh(delayMs: Long) {
        metadataRefreshJob?.cancel()
        metadataRefreshJob = engineScope.launch {
            delay(delayMs)
            val mp = mediaPlayer ?: return@launch
            if (mp.isReleased) return@launch
            refreshTracksAndCodecMetadata(mp)
            refreshChaptersAndTitles(mp)
        }
    }

    private fun refreshTracksAndCodecMetadata(mp: MediaPlayer) {
        val media = runCatching { mp.media }.getOrNull()
        try {
            runCatching {
                val mediaTracks = buildList {
                    if (media != null && !media.isReleased) {
                        val count = media.trackCount
                        for (i in 0 until count) {
                            media.getTrack(i)?.let { add(it) }
                        }
                    }
                }

                val trackById = mediaTracks.associateBy { it.id }

                val activeAudioId = mp.audioTrack
                val audioTracks = mp.audioTracks.orEmpty().map { desc ->
                    val meta = trackById[desc.id]
                    TrackInfo(
                        id = desc.id,
                        name = desc.name ?: "Audio ${desc.id}",
                        language = meta?.language?.takeIf { it.isNotBlank() },
                        codec = meta?.codec?.uppercase(Locale.US)?.takeIf { it.isNotBlank() },
                        isSelected = desc.id == activeAudioId,
                    )
                }

                val activeSpuId = mp.spuTrack
                val subtitleTracks = mp.spuTracks.orEmpty().map { desc ->
                    val meta = trackById[desc.id]
                    TrackInfo(
                        id = desc.id,
                        name = desc.name ?: "Subtitle ${desc.id}",
                        language = meta?.language?.takeIf { it.isNotBlank() },
                        codec = meta?.codec?.uppercase(Locale.US)?.takeIf { it.isNotBlank() },
                        isSelected = desc.id == activeSpuId,
                    )
                }

                val activeVideoId = mp.videoTrack
                val videoTracks = mp.videoTracks.orEmpty().map { desc ->
                    val meta = trackById[desc.id]
                    TrackInfo(
                        id = desc.id,
                        name = desc.name ?: "Video ${desc.id}",
                        language = meta?.language?.takeIf { it.isNotBlank() },
                        codec = meta?.codec?.uppercase(Locale.US)?.takeIf { it.isNotBlank() },
                        isSelected = desc.id == activeVideoId,
                    )
                }

                val currentVideoTrack = mp.currentVideoTrack
                    ?: mediaTracks.filterIsInstance<IMedia.VideoTrack>().firstOrNull()
                val currentAudioTrack = (trackById[activeAudioId] as? IMedia.AudioTrack)
                    ?: mediaTracks.filterIsInstance<IMedia.AudioTrack>().firstOrNull()
                val subtitleTrackCount = mediaTracks.count { it is IMedia.SubtitleTrack }
                    .coerceAtLeast(subtitleTracks.count { it.id != -1 })

                val fps = if (currentVideoTrack != null && currentVideoTrack.frameRateDen > 0) {
                    currentVideoTrack.frameRateNum.toFloat() / currentVideoTrack.frameRateDen.toFloat()
                } else {
                    0f
                }

                val statsBitrateKbps = runCatching {
                    val bps = media?.stats?.demuxBitrate ?: 0f
                    if (bps > 0f) (bps * 8f).toInt() else 0
                }.getOrDefault(0)

                val videoBitrateKbps = ((currentVideoTrack?.bitrate ?: 0) / 1000).let {
                    if (it > 0) it else statsBitrateKbps
                }
                val audioBitrateKbps = (currentAudioTrack?.bitrate ?: 0) / 1000

                val item = _state.value.currentItem
                val containerFormat = item?.codecHint?.ifBlank {
                    MediaFormatUtils.inferCodecHint(item.uri, item.mimeType)
                }.orEmpty()

                val codecMeta = MediaCodecMetadata(
                    containerFormat = containerFormat,
                    uri = item?.uri.orEmpty(),
                    videoCodec = formatCodecName(currentVideoTrack?.codec ?: currentVideoTrack?.originalCodec),
                    videoProfile = formatVideoProfile(currentVideoTrack),
                    width = currentVideoTrack?.width ?: item?.width ?: 0,
                    height = currentVideoTrack?.height ?: item?.height ?: 0,
                    frameRate = fps,
                    videoBitrateKbps = videoBitrateKbps,
                    audioCodec = formatCodecName(currentAudioTrack?.codec ?: currentAudioTrack?.originalCodec),
                    audioChannels = currentAudioTrack?.channels ?: 0,
                    audioSampleRateHz = currentAudioTrack?.rate ?: 0,
                    audioBitrateKbps = audioBitrateKbps,
                    subtitleCount = subtitleTrackCount,
                    isHardwareAccelerated = currentPrefs.hardwareAccelMode != HardwareAccelMode.DISABLED &&
                        currentVideoTrack != null,
                    libVlcVersion = libVlcVersion,
                )

                _state.update { current ->
                    current.copy(
                        durationMs = mp.length.takeIf { it > 0L } ?: current.durationMs,
                        audioTracks = audioTracks,
                        selectedAudioTrackId = activeAudioId,
                        subtitleTracks = subtitleTracks,
                        selectedSubtitleTrackId = activeSpuId,
                        videoTracks = videoTracks,
                        selectedVideoTrackId = activeVideoId,
                        codecMetadata = codecMeta,
                    )
                }
            }
        } finally {
            if (media != null && !media.isReleased) {
                runCatching { media.release() }
            }
        }
    }

    private fun refreshChaptersAndTitles(mp: MediaPlayer) {
        runCatching {
            val activeTitleIdx = mp.title
            val titles = mp.titles.orEmpty().mapIndexed { idx, t ->
                TitleInfo(
                    index = idx,
                    name = t.name?.takeIf { it.isNotBlank() } ?: "Title ${idx + 1}",
                    durationMs = t.duration.coerceAtLeast(0L),
                )
            }
            val rawChapters = mp.getChapters(activeTitleIdx) ?: mp.getChapters(-1)
            val chapters = rawChapters.orEmpty().mapIndexed { idx, ch ->
                ChapterInfo(
                    index = idx,
                    name = ch.name?.takeIf { it.isNotBlank() } ?: "Chapter ${idx + 1}",
                    startTimeMs = ch.timeOffset.coerceAtLeast(0L),
                    durationMs = ch.duration.coerceAtLeast(0L),
                )
            }
            val currentChapter = mp.chapter.takeIf { it in chapters.indices }
                ?: resolveChapterIndex(_state.value.positionMs, chapters)

            _state.update {
                it.copy(
                    titles = titles,
                    currentTitleIndex = activeTitleIdx,
                    chapters = chapters,
                    currentChapterIndex = currentChapter,
                )
            }
        }
    }

    private fun createMediaForItem(
        vlc: LibVLC,
        item: MediaItem,
        prefs: UserPreferences,
    ): Media? {
        val rawUri = item.uri.trim()
        if (rawUri.isEmpty()) return null
        val parsedUri = Uri.parse(rawUri)
        val scheme = parsedUri.scheme?.lowercase(Locale.US)

        return when (scheme) {
            "content" -> {
                val afd = runCatching {
                    appContext.contentResolver.openAssetFileDescriptor(parsedUri, "r")
                }.getOrNull()
                if (afd != null) {
                    activeAssetFd = afd
                    runCatching { Media(vlc, afd) }.getOrElse {
                        closeActiveFileDescriptor()
                        runCatching { Media(vlc, parsedUri) }.getOrNull()
                    }
                } else {
                    runCatching { Media(vlc, parsedUri) }.getOrNull()
                }
            }
            "file" -> {
                val path = parsedUri.path
                if (!path.isNullOrBlank()) {
                    runCatching { Media(vlc, path) }.getOrNull()
                } else {
                    runCatching { Media(vlc, parsedUri) }.getOrNull()
                }
            }
            null -> {
                runCatching { Media(vlc, rawUri) }.getOrNull()
            }
            else -> {
                // Network stream URIs: http, https, rtsp, rtmp, mms, smb, ftp, sftp, udp, rtp, m3u8
                runCatching {
                    Media(vlc, parsedUri).apply {
                        addOption(":network-caching=${prefs.networkCachingMs}")
                    }
                }.getOrNull()
            }
        }
    }

    private fun configureMediaOptions(
        media: Media,
        item: MediaItem,
        prefs: UserPreferences,
        audioOnly: Boolean,
        httpHeaders: Map<String, String> = emptyMap(),
        companionAudioUrl: String? = null,
        subtitleUrls: Map<String, String> = emptyMap(),
    ) {
        when (prefs.hardwareAccelMode) {
            HardwareAccelMode.AUTO -> media.setHWDecoderEnabled(true, false)
            HardwareAccelMode.FULL -> media.setHWDecoderEnabled(true, true)
            HardwareAccelMode.DECODING_ONLY -> {
                media.setHWDecoderEnabled(true, false)
                media.addOption(":no-mediacodec-dr")
            }
            HardwareAccelMode.DISABLED -> media.setHWDecoderEnabled(false, false)
        }

        if (audioOnly) {
            media.addOption(":no-video")
        }

        when (prefs.deinterlaceMode) {
            DeinterlaceMode.AUTO -> media.addOption(":deinterlace=-1")
            DeinterlaceMode.OFF -> media.addOption(":deinterlace=0")
            DeinterlaceMode.BLEND,
            DeinterlaceMode.YADIF,
            DeinterlaceMode.YADIF_2X -> {
                media.addOption(":deinterlace=1")
                prefs.deinterlaceMode.vlcOptionValue?.let { mode ->
                    media.addOption(":deinterlace-mode=$mode")
                }
            }
        }

        if (MediaFormatUtils.extractScheme(item.uri) in NETWORK_SCHEMES) {
            media.addOption(":network-caching=${prefs.networkCachingMs}")
            media.addOption(":live-caching=${prefs.networkCachingMs}")
            media.addOption(":http-reconnect")
        }

        // Apply custom HTTP headers (e.g., from yt-dlp extracted streams)
        httpHeaders.forEach { (rawKey, rawValue) ->
            val value = rawValue.trim()
            if (value.isEmpty()) return@forEach
            when (rawKey.trim().lowercase(Locale.US)) {
                "user-agent" -> media.addOption(":http-user-agent=$value")
                "referer", "referrer" -> media.addOption(":http-referrer=$value")
            }
        }

        // Attach companion adaptive DASH audio stream when video+audio are separate tracks
        val audioSlave = companionAudioUrl?.trim().orEmpty()
        if (audioSlave.isNotEmpty()) {
            runCatching {
                media.addSlave(IMedia.Slave(IMedia.Slave.Type.Audio, 4, audioSlave))
            }
        }

        // Attach available remote subtitle streams (priority 2 = optional selectable track)
        subtitleUrls.values
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)
            .forEach { subUrl ->
                runCatching {
                    media.addSlave(IMedia.Slave(IMedia.Slave.Type.Subtitle, 2, subUrl))
                }
            }
    }

    private fun applyAspectRatioInternal(mode: AspectRatioMode) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            when (mode) {
                AspectRatioMode.BEST_FIT -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
                }
                AspectRatioMode.FIT_SCREEN -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
                }
                AspectRatioMode.FILL -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_FILL
                }
                AspectRatioMode.CENTER,
                AspectRatioMode.ORIGINAL -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_ORIGINAL
                }
                AspectRatioMode.RATIO_16_9 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_16_9
                }
                AspectRatioMode.RATIO_16_10 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_16_10
                }
                AspectRatioMode.RATIO_4_3 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_4_3
                }
                AspectRatioMode.RATIO_21_9 -> {
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_BEST_FIT
                    mp.aspectRatio = "21:9"
                }
                AspectRatioMode.RATIO_235_1 -> {
                    mp.aspectRatio = null
                    mp.videoScale = MediaPlayer.ScaleType.SURFACE_235_1
                }
            }
        }
    }

    private fun applyEffectiveVolumeInternal(volumePercent: Int) {
        val mp = mediaPlayer ?: return
        if (mp.isReleased) return
        val effective = if (isDucked) {
            (volumePercent * 0.25f).toInt().coerceIn(5, 100)
        } else {
            volumePercent
        }
        runCatching { mp.volume = effective }
    }

    private fun closeActiveFileDescriptor() {
        val fd = activeAssetFd
        activeAssetFd = null
        if (fd != null) {
            runCatching { fd.close() }
        }
    }

    private fun resolveSubtitleUriForVlc(uri: Uri): Uri? {
        if (!uri.scheme.equals("content", ignoreCase = true)) return uri
        return runCatching {
            val fileName = queryDisplayName(uri) ?: "external_${System.currentTimeMillis()}.srt"
            val subsDir = File(appContext.cacheDir, "external_subtitles").apply { mkdirs() }
            val outFile = File(subsDir, fileName)
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return null
            Uri.fromFile(outFile)
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private suspend fun captureSurfaceBitmap(surfaceView: SurfaceView): Bitmap? =
        suspendCancellableCoroutine { cont ->
            val bitmap = Bitmap.createBitmap(
                surfaceView.width,
                surfaceView.height,
                Bitmap.Config.ARGB_8888,
            )
            try {
                PixelCopy.request(
                    surfaceView,
                    bitmap,
                    { copyResult ->
                        if (cont.isActive) {
                            if (copyResult == PixelCopy.SUCCESS) {
                                cont.resume(bitmap)
                            } else {
                                bitmap.recycle()
                                cont.resume(null)
                            }
                        } else {
                            bitmap.recycle()
                        }
                    },
                    mainHandler,
                )
            } catch (_: Throwable) {
                bitmap.recycle()
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun saveBitmapToPictures(bitmap: Bitmap): SnapshotResult {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Aperture_$timestamp.png"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aperture")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return SnapshotResult.Error("Unable to create MediaStore entry")
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return SnapshotResult.Error("Unable to write snapshot stream")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                SnapshotResult.Success(uri = uri, displayName = fileName)
            } else {
                val dir = File(
                    appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "Aperture",
                ).apply { mkdirs() }
                val file = File(dir, fileName)
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                SnapshotResult.Success(uri = Uri.fromFile(file), displayName = fileName)
            }
        }.getOrElse { err ->
            SnapshotResult.Error(err.localizedMessage ?: "Failed to save snapshot")
        }
    }

    private fun <T : View> findViewOfType(root: View, clazz: Class<T>): T? {
        if (clazz.isInstance(root)) return clazz.cast(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findViewOfType(root.getChildAt(i), clazz)
                if (found != null) return found
            }
        }
        return null
    }

    private inline fun <reified T : View> findViewOfType(root: View): T? =
        findViewOfType(root, T::class.java)

    private fun resolveChapterIndex(positionMs: Long, chapters: List<ChapterInfo>): Int {
        if (chapters.isEmpty()) return -1
        for (i in chapters.indices.reversed()) {
            if (positionMs >= chapters[i].startTimeMs) return i
        }
        return 0
    }

    private fun formatCodecName(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        return when (clean.lowercase(Locale.US)) {
            "h264", "avc1" -> "H.264 / AVC"
            "hevc", "h265", "hvc1", "hev1" -> "H.265 / HEVC"
            "av01", "av1" -> "AV1"
            "vp90", "vp9" -> "VP9"
            "vp80", "vp8" -> "VP8"
            "mp4a", "aac" -> "AAC"
            "opus" -> "Opus"
            "flac" -> "FLAC"
            "a52", "ac3" -> "Dolby Digital (AC-3)"
            "eac3" -> "Dolby Digital Plus (E-AC-3)"
            "dts", "dtsh" -> "DTS"
            "mpga", "mp3" -> "MP3"
            "vorb" -> "Vorbis"
            "alac" -> "ALAC"
            else -> clean.uppercase(Locale.US)
        }
    }

    private fun formatVideoProfile(track: IMedia.VideoTrack?): String {
        if (track == null || track.profile <= 0) return ""
        return buildString {
            append("Profile ${track.profile}")
            if (track.level > 0) append(" / L${track.level}")
        }
    }

    private fun queryLibVlcVersionAfterInit(): String {
        if (!LibVlcNativeLoader.isLoaded) return DEFAULT_LIBVLC_VERSION
        return runCatching {
            LibVLC.version()?.takeIf { it.isNotBlank() } ?: DEFAULT_LIBVLC_VERSION
        }.getOrDefault(DEFAULT_LIBVLC_VERSION)
    }

    private data class EngineConfigSignature(
        val hardwareAccelMode: HardwareAccelMode,
        val deinterlaceMode: DeinterlaceMode,
        val networkCachingMs: Int,
        val subtitleSizeSp: Int,
        val subtitleColorArgb: Long,
        val subtitleBgOpacity: Float,
        val subtitleBold: Boolean,
        val autoLoadExternalSubs: Boolean,
        val preferredAudioLang: String,
        val preferredSubtitleLang: String,
    ) {
        companion object {
            fun from(prefs: UserPreferences) = EngineConfigSignature(
                hardwareAccelMode = prefs.hardwareAccelMode,
                deinterlaceMode = prefs.deinterlaceMode,
                networkCachingMs = prefs.networkCachingMs,
                subtitleSizeSp = prefs.subtitleSizeSp,
                subtitleColorArgb = prefs.subtitleColorArgb,
                subtitleBgOpacity = prefs.subtitleBgOpacity,
                subtitleBold = prefs.subtitleBold,
                autoLoadExternalSubs = prefs.autoLoadExternalSubs,
                preferredAudioLang = prefs.preferredAudioLang,
                preferredSubtitleLang = prefs.preferredSubtitleLang,
            )
        }
    }

    companion object {
        const val DEFAULT_LIBVLC_VERSION = "3.6.5"

        private val NETWORK_SCHEMES = setOf(
            "http", "https", "rtsp", "rtmp", "rtmps", "mms", "mmsh",
            "smb", "ftp", "ftps", "sftp", "udp", "rtp", "dav", "davs",
        )

        /**
         * Builds the native LibVLC CLI argument vector from [UserPreferences].
         */
        fun buildLibVlcOptions(
            prefs: UserPreferences,
            debugLogging: Boolean = false,
        ): ArrayList<String> {
            val options = ArrayList<String>(20)
            options.add("--audio-time-stretch")
            options.add("--no-drop-late-frames")
            options.add("--no-skip-frames")
            options.add("--avcodec-fast")
            options.add("--http-reconnect")
            options.add("--file-caching=500")
            options.add("--network-caching=${prefs.networkCachingMs.coerceIn(100, 15_000)}")
            options.add("--live-caching=${prefs.networkCachingMs.coerceIn(100, 15_000)}")

            when (prefs.hardwareAccelMode) {
                HardwareAccelMode.AUTO,
                HardwareAccelMode.FULL -> options.add("--avcodec-hw=any")
                HardwareAccelMode.DECODING_ONLY -> {
                    options.add("--avcodec-hw=any")
                    options.add("--no-mediacodec-dr")
                }
                HardwareAccelMode.DISABLED -> options.add("--avcodec-hw=none")
            }

            when (prefs.deinterlaceMode) {
                DeinterlaceMode.AUTO -> options.add("--deinterlace=-1")
                DeinterlaceMode.OFF -> options.add("--deinterlace=0")
                DeinterlaceMode.BLEND,
                DeinterlaceMode.YADIF,
                DeinterlaceMode.YADIF_2X -> {
                    options.add("--deinterlace=1")
                    prefs.deinterlaceMode.vlcOptionValue?.let { mode ->
                        options.add("--deinterlace-mode=$mode")
                    }
                }
            }

            // Subtitle rendering configuration
            options.add("--freetype-fontsize=${prefs.subtitleSizeSp.coerceIn(10, 48)}")
            options.add("--freetype-color=${prefs.subtitleColorInt and 0x00FFFFFF}")
            val bgOpacity = (prefs.subtitleBgOpacity.coerceIn(0f, 1f) * 255f).toInt()
            options.add("--freetype-background-opacity=$bgOpacity")
            options.add("--freetype-background-color=0")
            if (prefs.subtitleBold) {
                options.add("--freetype-bold")
            }
            if (prefs.autoLoadExternalSubs) {
                options.add("--sub-autodetect-file")
            } else {
                options.add("--no-sub-autodetect-file")
            }
            if (prefs.preferredAudioLang.isNotBlank()) {
                options.add("--audio-language=${prefs.preferredAudioLang.trim()}")
            }
            if (prefs.preferredSubtitleLang.isNotBlank()) {
                options.add("--sub-language=${prefs.preferredSubtitleLang.trim()}")
            }

            if (debugLogging) {
                options.add("-v")
            }

            return options
        }
    }
}
