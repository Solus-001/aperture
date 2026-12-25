package dev.solus.aperture.player.engine

import android.content.Context
import android.net.Uri
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.MediaBookmark
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.domain.model.RepeatMode
import dev.solus.aperture.domain.model.YtDlpFormatOption
import dev.solus.aperture.domain.model.YtDlpMediaInfo
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.domain.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.videolan.libvlc.util.VLCVideoLayout
import kotlin.random.Random

/**
 * High-level singleton playback coordinator owned by [dev.solus.aperture.AppContainer].
 * Unifies [LibVlcEngine], [VlcEqualizerController], [SleepTimerController], playback queue,
 * history & resume-position persistence, bookmarks, favorites, and [MediaPlaybackService].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerController(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
) {
    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(scope, SharingStarted.Eagerly, UserPreferences())

    val equalizer: VlcEqualizerController = VlcEqualizerController(
        preferencesRepository = preferencesRepository,
        mediaRepository = mediaRepository,
        scope = scope,
    )

    val sleepTimer: SleepTimerController = SleepTimerController(
        onTimerExpired = { pause() },
        scope = scope,
        ownsScope = false,
    )

    val engine: LibVlcEngine = LibVlcEngine(
        context = appContext,
        onEndReached = { handleMediaEndReached() },
        onError = { /* Error already surfaced in engine.state */ },
        onPlayerInstanceChanged = { mp -> equalizer.attachMediaPlayer(mp) },
    )

    private data class QueueState(
        val items: List<MediaItem> = emptyList(),
        val currentIndex: Int = -1,
        val shuffleEnabled: Boolean = false,
        val repeatMode: RepeatMode = RepeatMode.OFF,
    )

    private val queueState = MutableStateFlow(QueueState())

    private val currentUriFlow = engine.state
        .map { it.currentItem?.uri.orEmpty() }
        .distinctUntilChanged()

    private val isCurrentFavoriteFlow: StateFlow<Boolean> = currentUriFlow
        .flatMapLatest { uri ->
            if (uri.isBlank()) flowOf(false) else mediaRepository.isFavoriteFlow(uri)
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val bookmarksForCurrentMedia: StateFlow<List<MediaBookmark>> = currentUriFlow
        .flatMapLatest { uri ->
            if (uri.isBlank()) flowOf(emptyList()) else mediaRepository.observeBookmarks(uri)
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val uiState: StateFlow<PlayerUiState> = combine(
        engine.state,
        queueState,
        sleepTimer.state,
        isCurrentFavoriteFlow,
    ) { engineUi, queue, timer, isFav ->
        val activeItem = engineUi.currentItem ?: queue.items.getOrNull(queue.currentIndex)
        engineUi.copy(
            currentItem = activeItem?.copy(isFavorite = isFav),
            queue = queue.items,
            currentIndex = queue.currentIndex,
            repeatMode = queue.repeatMode,
            shuffleEnabled = queue.shuffleEnabled,
            sleepTimerState = timer,
            isCurrentFavorite = isFav,
        )
    }.stateIn(scope, SharingStarted.Eagerly, engine.state.value)

    private val _snapshotEvents = MutableSharedFlow<SnapshotResult>(extraBufferCapacity = 4)
    val snapshotEvents: SharedFlow<SnapshotResult> = _snapshotEvents.asSharedFlow()

    private val _statusMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val statusMessages: SharedFlow<String> = _statusMessages.asSharedFlow()

    private data class StreamPlaybackExtras(
        val httpHeaders: Map<String, String> = emptyMap(),
        val companionAudioUrl: String? = null,
        val subtitleUrls: Map<String, String> = emptyMap(),
    )

    private val streamExtrasByUri = LinkedHashMap<String, StreamPlaybackExtras>()

    private var savedSpeedBeforeBoost: Float? = null
    private var persistenceJob: Job? = null

    val libVlcVersion: String
        get() = engine.libVlcVersion

    init {
        scope.launch {
            preferences.collect { prefs ->
                engine.updatePreferences(prefs)
            }
        }
        startPeriodicProgressPersistence()
    }

    // --- Queue & Media Loading ---

    fun playItem(item: MediaItem, startAsAudioOnly: Boolean = false) {
        playQueue(
            items = listOf(item),
            startIndex = 0,
            shuffle = false,
            startAsAudioOnly = startAsAudioOnly,
        )
    }

    fun playQueue(
        items: List<MediaItem>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        startAsAudioOnly: Boolean = false,
    ) {
        if (items.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, items.lastIndex)
        val ordered = if (shuffle && items.size > 1) {
            val selected = items[safeStart]
            val rest = items.toMutableList().apply { removeAt(safeStart) }.shuffled()
            listOf(selected) + rest
        } else {
            items
        }
        val targetIndex = if (shuffle) 0 else safeStart

        queueState.update {
            it.copy(
                items = ordered,
                currentIndex = targetIndex,
                shuffleEnabled = shuffle,
            )
        }
        loadIndex(targetIndex, audioOnly = startAsAudioOnly)
    }

    fun playUri(
        uri: Uri,
        title: String? = null,
        startAsAudioOnly: Boolean = false,
    ) {
        scope.launch {
            val resolved = mediaRepository.resolveUri(uri)
            val finalItem = if (!title.isNullOrBlank()) {
                resolved.copy(title = title, displayName = title)
            } else {
                resolved
            }
            playItem(finalItem, startAsAudioOnly = startAsAudioOnly)
        }
    }

    fun playStreamUrl(
        rawUrl: String,
        title: String? = null,
        startAsAudioOnly: Boolean = false,
    ) {
        val normalized = MediaFormatUtils.normalizeStreamUrl(rawUrl)
        if (normalized.isBlank()) return
        val displayTitle = title?.takeIf { it.isNotBlank() }
            ?: MediaFormatUtils.extractTitleFromUri(normalized)
        val inferredType = MediaFormatUtils.inferMediaType(normalized)
        val item = MediaItem(
            id = normalized.hashCode().toLong(),
            uri = normalized,
            title = displayTitle,
            displayName = displayTitle,
            codecHint = MediaFormatUtils.inferCodecHint(normalized),
            mediaType = if (inferredType == MediaType.AUDIO) MediaType.AUDIO else MediaType.STREAM,
        )
        scope.launch {
            mediaRepository.recordStreamHistory(normalized, displayTitle)
        }
        playItem(item, startAsAudioOnly = startAsAudioOnly)
    }

    /**
     * Plays a direct stream extracted by `yt-dlp`, forwarding custom HTTP headers
     * (`User-Agent`, `Referer`), attaching any adaptive DASH companion audio URL via
     * `IMedia.Slave.Type.Audio`, and wiring available remote subtitle tracks.
     */
    fun playYtDlpStream(
        info: YtDlpMediaInfo,
        option: YtDlpFormatOption,
        startAsAudioOnly: Boolean = false,
    ) {
        val primaryUrl = option.streamUrl.trim()
        if (primaryUrl.isEmpty()) return

        val effectiveAudioOnly = startAsAudioOnly || option.isAudioOnly
        val effectiveUrl = if (effectiveAudioOnly && !option.companionAudioUrl.isNullOrBlank()) {
            option.companionAudioUrl.trim()
        } else {
            primaryUrl
        }
        val companionAudio = if (effectiveAudioOnly) {
            null
        } else {
            option.companionAudioUrl?.trim()?.takeIf { it.isNotEmpty() && it != effectiveUrl }
        }

        val codecTag = when {
            option.height >= 2160 -> "4K"
            option.height > 0 -> "${option.height}p"
            option.ext.isNotBlank() -> option.ext.uppercase()
            else -> info.extractor.ifBlank { "YT-DLP" }.uppercase().take(8)
        }

        val item = MediaItem(
            id = effectiveUrl.hashCode().toLong(),
            uri = effectiveUrl,
            title = info.title.ifBlank { MediaFormatUtils.extractTitleFromUri(info.sourceUrl) },
            displayName = info.title.ifBlank { MediaFormatUtils.extractTitleFromUri(info.sourceUrl) },
            artist = info.uploader.takeIf { it.isNotBlank() },
            durationMs = info.durationMs,
            sizeBytes = option.fileSizeBytes.coerceAtLeast(0L),
            width = if (effectiveAudioOnly) 0 else option.width,
            height = if (effectiveAudioOnly) 0 else option.height,
            codecHint = codecTag,
            artworkUri = info.thumbnailUrl,
            mediaType = if (effectiveAudioOnly) MediaType.AUDIO else MediaType.STREAM,
        )

        streamExtrasByUri[effectiveUrl] = StreamPlaybackExtras(
            httpHeaders = option.httpHeaders,
            companionAudioUrl = companionAudio,
            subtitleUrls = info.subtitleUrls,
        )
        // Bound cache size cleanly
        if (streamExtrasByUri.size > 32) {
            val oldestKey = streamExtrasByUri.keys.firstOrNull()
            if (oldestKey != null) streamExtrasByUri.remove(oldestKey)
        }

        scope.launch {
            mediaRepository.recordStreamHistory(info.sourceUrl, info.title)
        }
        playItem(item, startAsAudioOnly = effectiveAudioOnly)
    }

    fun enqueue(item: MediaItem) {
        val current = queueState.value
        if (current.items.isEmpty()) {
            playItem(item)
            return
        }
        queueState.update { it.copy(items = it.items + item) }
        _statusMessages.tryEmit("Added \"${item.title}\" to queue")
    }

    fun playNext(item: MediaItem) {
        val current = queueState.value
        if (current.items.isEmpty()) {
            playItem(item)
            return
        }
        val insertIndex = (current.currentIndex + 1).coerceIn(0, current.items.size)
        val updated = current.items.toMutableList().apply { add(insertIndex, item) }
        queueState.update { it.copy(items = updated) }
        _statusMessages.tryEmit("\"${item.title}\" queued next")
    }

    fun jumpToQueueIndex(index: Int) {
        val current = queueState.value
        if (index !in current.items.indices) return
        persistCurrentPositionNow()
        queueState.update { it.copy(currentIndex = index) }
        loadIndex(index, audioOnly = uiState.value.isAudioOnlyMode)
    }

    fun removeFromQueue(index: Int) {
        val current = queueState.value
        if (index !in current.items.indices) return
        val updated = current.items.toMutableList().apply { removeAt(index) }
        if (updated.isEmpty()) {
            stop()
            return
        }
        when {
            index == current.currentIndex -> {
                val nextIndex = index.coerceAtMost(updated.lastIndex)
                queueState.update { it.copy(items = updated, currentIndex = nextIndex) }
                loadIndex(nextIndex, audioOnly = uiState.value.isAudioOnlyMode)
            }
            index < current.currentIndex -> {
                queueState.update { it.copy(items = updated, currentIndex = current.currentIndex - 1) }
            }
            else -> {
                queueState.update { it.copy(items = updated) }
            }
        }
    }

    fun clearQueue() {
        stop()
    }

    fun skipNext() {
        val q = queueState.value
        if (q.items.isEmpty()) return
        persistCurrentPositionNow()
        val nextIdx = computeNextIndex(q, fromAutoAdvance = false) ?: return
        queueState.update { it.copy(currentIndex = nextIdx) }
        loadIndex(nextIdx, audioOnly = uiState.value.isAudioOnlyMode)
    }

    fun skipPrevious() {
        val q = queueState.value
        if (q.items.isEmpty()) return
        if (uiState.value.positionMs > 3_500L) {
            seekTo(0L)
            return
        }
        persistCurrentPositionNow()
        val prevIdx = when {
            q.currentIndex > 0 -> q.currentIndex - 1
            q.repeatMode == RepeatMode.ALL -> q.items.lastIndex
            else -> {
                seekTo(0L)
                return
            }
        }
        queueState.update { it.copy(currentIndex = prevIdx) }
        loadIndex(prevIdx, audioOnly = uiState.value.isAudioOnlyMode)
    }

    fun toggleShuffle() {
        queueState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        queueState.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    fun setRepeatMode(mode: RepeatMode) {
        queueState.update { it.copy(repeatMode = mode) }
    }

    // --- Core Playback Controls ---

    fun play() {
        if (!uiState.value.hasMedia) return
        engine.play()
        MediaPlaybackService.start(appContext)
    }

    fun pause() {
        persistCurrentPositionNow()
        engine.pause()
    }

    fun togglePlayPause() {
        if (uiState.value.isPlaying) pause() else play()
    }

    fun stop() {
        persistCurrentPositionNow()
        sleepTimer.cancel()
        engine.stop()
        queueState.value = QueueState(
            repeatMode = queueState.value.repeatMode,
            shuffleEnabled = queueState.value.shuffleEnabled,
        )
        MediaPlaybackService.stop(appContext)
    }

    fun seekTo(positionMs: Long, fast: Boolean = false) {
        engine.seekTo(positionMs, fast = fast)
    }

    fun seekBy(deltaMs: Long) {
        engine.seekBy(deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        savedSpeedBeforeBoost = null
        engine.setPlaybackSpeed(speed)
    }

    /**
     * Temporarily boosts playback speed while holding a long-press gesture, restoring
     * the previous playback speed immediately on release.
     */
    fun setTemporaryBoostSpeed(active: Boolean, boostSpeed: Float = 2.0f) {
        if (active) {
            if (savedSpeedBeforeBoost == null) {
                savedSpeedBeforeBoost = uiState.value.playbackSpeed
            }
            engine.setPlaybackSpeed(boostSpeed)
        } else {
            val restore = savedSpeedBeforeBoost
            savedSpeedBeforeBoost = null
            if (restore != null) {
                engine.setPlaybackSpeed(restore)
            }
        }
    }

    fun setVolumePercent(volumePercent: Int) {
        engine.setVolumePercent(volumePercent, preferences.value.audioBoostEnabled)
    }

    fun setAudioDucking(ducked: Boolean) {
        engine.setAudioDucking(ducked)
    }

    // --- Tracks, Subtitles, Delay, Aspect, Chapters, A-B Loop ---

    fun selectAudioTrack(trackId: Int) = engine.selectAudioTrack(trackId)

    fun selectSubtitleTrack(trackId: Int) = engine.selectSubtitleTrack(trackId)

    fun selectVideoTrack(trackId: Int) = engine.selectVideoTrack(trackId)

    fun addExternalSubtitle(uri: Uri) {
        val ok = engine.addExternalSubtitle(uri)
        _statusMessages.tryEmit(
            if (ok) "External subtitle loaded" else "Could not load subtitle file",
        )
    }

    fun setAudioDelayMs(delayMs: Long) = engine.setAudioDelayMs(delayMs)

    fun adjustAudioDelayMs(deltaMs: Long) = engine.setAudioDelayMs(uiState.value.audioDelayMs + deltaMs)

    fun setSubtitleDelayMs(delayMs: Long) = engine.setSubtitleDelayMs(delayMs)

    fun adjustSubtitleDelayMs(deltaMs: Long) = engine.setSubtitleDelayMs(uiState.value.subtitleDelayMs + deltaMs)

    fun setAspectRatio(mode: AspectRatioMode) = engine.setAspectRatio(mode)

    fun cycleAspectRatio() {
        val next = uiState.value.aspectRatioMode.next()
        engine.setAspectRatio(next)
    }

    fun toggleFitFillAspectRatio(zoomIn: Boolean) {
        val target = if (zoomIn) AspectRatioMode.FILL else AspectRatioMode.BEST_FIT
        if (uiState.value.aspectRatioMode != target) {
            engine.setAspectRatio(target)
        }
    }

    fun selectChapter(index: Int) = engine.selectChapter(index)

    fun nextChapter() = engine.nextChapter()

    fun previousChapter() = engine.previousChapter()

    fun selectTitle(index: Int) = engine.selectTitle(index)

    fun setABLoopPointA() = engine.setABLoopPointA(uiState.value.positionMs)

    fun setABLoopPointB() = engine.setABLoopPointB(uiState.value.positionMs)

    fun clearABLoop() = engine.clearABLoop()

    fun setAudioOnlyMode(enabled: Boolean) = engine.setAudioOnlyMode(enabled)

    fun toggleAudioOnlyMode() = engine.setAudioOnlyMode(!uiState.value.isAudioOnlyMode)

    fun stepFrameForward() = engine.nextFrame()

    fun captureSnapshot() {
        scope.launch {
            val result = engine.captureSnapshot()
            _snapshotEvents.tryEmit(result)
            val msg = when (result) {
                is SnapshotResult.Success -> "Snapshot saved: ${result.displayName}"
                is SnapshotResult.Error -> result.message
            }
            _statusMessages.tryEmit(msg)
        }
    }

    // --- Favorites, Bookmarks, Sleep Timer ---

    fun toggleFavoriteCurrent() {
        val item = uiState.value.currentItem ?: return
        scope.launch {
            mediaRepository.toggleFavorite(item)
        }
    }

    fun addBookmarkAtCurrentPosition(label: String = "") {
        val state = uiState.value
        val item = state.currentItem ?: return
        scope.launch {
            mediaRepository.addBookmark(
                mediaUri = item.uri,
                positionMs = state.positionMs,
                label = label,
            )
            _statusMessages.tryEmit("Bookmark saved at ${MediaFormatUtils.formatDuration(state.positionMs)}")
        }
    }

    fun deleteBookmark(bookmarkId: Long) {
        scope.launch {
            mediaRepository.deleteBookmark(bookmarkId)
        }
    }

    fun startSleepTimerMinutes(minutes: Int) = sleepTimer.startMinutes(minutes)

    fun startSleepTimerEndOfMedia() = sleepTimer.startEndOfMedia()

    fun cancelSleepTimer() = sleepTimer.cancel()

    // --- Video Surface Attachment ---

    fun attachVideoLayout(layout: VLCVideoLayout) = engine.attachVideoLayout(layout)

    fun detachVideoLayout(layout: VLCVideoLayout? = null) = engine.detachVideoLayout(layout)

    fun clearError() = engine.clearError()

    fun retryCurrent() {
        val idx = queueState.value.currentIndex
        if (idx in queueState.value.items.indices) {
            loadIndex(idx, audioOnly = uiState.value.isAudioOnlyMode)
        }
    }

    fun release() {
        persistCurrentPositionNow()
        persistenceJob?.cancel()
        sleepTimer.release()
        engine.release()
        MediaPlaybackService.stop(appContext)
        scope.cancel()
    }

    // --- Internals ---

    private fun loadIndex(index: Int, audioOnly: Boolean) {
        val item = queueState.value.items.getOrNull(index) ?: return
        val prefs = preferences.value
        val effectiveAudioOnly = audioOnly || item.mediaType == MediaType.AUDIO

        scope.launch {
            val resumePos = if (prefs.resumePlaybackEnabled && item.mediaType != MediaType.STREAM) {
                val saved = mediaRepository.getSavedPosition(item.uri)
                val duration = item.durationMs
                if (saved > 2_000L && (duration <= 0L || saved < (duration * 0.95).toLong())) {
                    saved
                } else {
                    0L
                }
            } else {
                0L
            }

            val extras = streamExtrasByUri[item.uri]
            engine.loadAndPlay(
                item = item,
                prefs = prefs,
                startPositionMs = resumePos,
                audioOnly = effectiveAudioOnly,
                httpHeaders = extras?.httpHeaders.orEmpty(),
                companionAudioUrl = extras?.companionAudioUrl,
                subtitleUrls = extras?.subtitleUrls.orEmpty(),
            )
            MediaPlaybackService.start(appContext)
            mediaRepository.recordPlaybackStart(item)
        }
    }

    private fun handleMediaEndReached() {
        val finishedItem = uiState.value.currentItem
        val finishedDuration = uiState.value.durationMs
        if (finishedItem != null) {
            scope.launch {
                mediaRepository.savePlaybackPosition(finishedItem, finishedDuration, finishedDuration)
            }
        }

        if (sleepTimer.onMediaCompleted()) {
            _statusMessages.tryEmit("Sleep timer paused playback")
            return
        }

        val q = queueState.value
        if (q.items.isEmpty()) return

        if (q.repeatMode == RepeatMode.ONE) {
            loadIndex(q.currentIndex, audioOnly = uiState.value.isAudioOnlyMode)
            return
        }

        val nextIdx = computeNextIndex(q, fromAutoAdvance = true)
        if (nextIdx != null) {
            queueState.update { it.copy(currentIndex = nextIdx) }
            loadIndex(nextIdx, audioOnly = uiState.value.isAudioOnlyMode)
        }
    }

    private fun computeNextIndex(q: QueueState, fromAutoAdvance: Boolean): Int? {
        if (q.items.isEmpty()) return null
        if (q.shuffleEnabled && q.items.size > 1) {
            val candidates = q.items.indices.filter { it != q.currentIndex }
            return candidates[Random.nextInt(candidates.size)]
        }
        return when {
            q.currentIndex < q.items.lastIndex -> q.currentIndex + 1
            q.repeatMode == RepeatMode.ALL -> 0
            !fromAutoAdvance && q.items.size == 1 -> 0
            else -> null
        }
    }

    private fun startPeriodicProgressPersistence() {
        persistenceJob?.cancel()
        persistenceJob = scope.launch {
            while (isActive) {
                delay(5_000L)
                val state = uiState.value
                val item = state.currentItem
                if (state.isPlaying && item != null && state.positionMs > 1_000L) {
                    mediaRepository.savePlaybackPosition(item, state.positionMs, state.durationMs)
                }
            }
        }
    }

    private fun persistCurrentPositionNow() {
        val state = uiState.value
        val item = state.currentItem ?: return
        if (state.positionMs <= 0L) return
        scope.launch {
            mediaRepository.savePlaybackPosition(item, state.positionMs, state.durationMs)
        }
    }
}
