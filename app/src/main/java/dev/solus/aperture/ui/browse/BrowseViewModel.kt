package dev.solus.aperture.ui.browse

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.NetworkShare
import dev.solus.aperture.domain.model.StreamEntry
import dev.solus.aperture.domain.model.YtDlpDownloadTask
import dev.solus.aperture.domain.model.YtDlpFormatOption
import dev.solus.aperture.domain.model.YtDlpInitState
import dev.solus.aperture.domain.model.YtDlpMediaInfo
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUrlMatcher
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.player.engine.DiscoveredItem
import dev.solus.aperture.player.engine.DiscovererState
import dev.solus.aperture.player.engine.VlcDiscoverer
import dev.solus.aperture.player.ytdlp.ResolvedYtDlpStream
import dev.solus.aperture.player.ytdlp.YtDlpManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class SampleStream(
    val title: String,
    val badge: String,
    val url: String,
)

val SamplePublicStreams: List<SampleStream> = listOf(
    SampleStream(
        title = "Big Buck Bunny",
        badge = "HLS",
        url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
    ),
    SampleStream(
        title = "Tears of Steel",
        badge = "HLS",
        url = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
    ),
    SampleStream(
        title = "Sintel",
        badge = "MP4",
        url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
    ),
    SampleStream(
        title = "Groove Salad Radio",
        badge = "MP3",
        url = "https://ice2.somafm.com/groovesalad-128-mp3",
    ),
)

data class SafFolderState(
    val folderLabel: String = "",
    val treeUri: Uri? = null,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
)

data class YtDlpUiSlice(
    val initState: YtDlpInitState = YtDlpInitState.IDLE,
    val version: String? = null,
    val isResolving: Boolean = false,
    val resolvedInfo: YtDlpMediaInfo? = null,
    val errorMessage: String? = null,
    val downloads: List<YtDlpDownloadTask> = emptyList(),
    val preferredQuality: YtDlpQualityPreset = YtDlpQualityPreset.FHD_1080,
    val autoResolveStreams: Boolean = true,
)

data class BrowseUiState(
    val streamUrlInput: String = "",
    val streamUrlError: String? = null,
    val isYtDlpDetected: Boolean = false,
    val isYtDlpEligible: Boolean = false,
    val streamHistory: List<StreamEntry> = emptyList(),
    val networkShares: List<NetworkShare> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val watchHistory: List<MediaItem> = emptyList(),
    val discoverer: DiscovererState = DiscovererState(),
    val safFolder: SafFolderState = SafFolderState(),
    val ytDlp: YtDlpUiSlice = YtDlpUiSlice(),
)

class BrowseViewModel(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val vlcDiscoverer: VlcDiscoverer,
    private val ytDlpManager: YtDlpManager,
) : ViewModel() {

    private val streamInputFlow = MutableStateFlow("")
    private val streamErrorFlow = MutableStateFlow<String?>(null)
    private val safFolderFlow = MutableStateFlow(SafFolderState())
    private val isResolvingYtDlpFlow = MutableStateFlow(false)
    private val resolvedYtDlpInfoFlow = MutableStateFlow<YtDlpMediaInfo?>(null)
    private val ytDlpErrorFlow = MutableStateFlow<String?>(null)

    private val repoFlow = combine(
        mediaRepository.streamHistoryFlow,
        mediaRepository.networkSharesFlow,
        mediaRepository.favoritesFlow,
        mediaRepository.watchHistoryFlow,
    ) { streamHistory, shares, favorites, watchHistory ->
        RepoSlice(streamHistory, shares, favorites, watchHistory)
    }

    private val ytDlpEngineFlow = combine(
        ytDlpManager.initState,
        ytDlpManager.ytDlpVersion,
        ytDlpManager.downloads,
        preferencesRepository.preferencesFlow,
    ) { initState, version, downloads, prefs ->
        YtDlpEngineSlice(
            initState = initState,
            version = version,
            downloads = downloads,
            preferredQuality = prefs.ytDlpPreferredQuality,
            autoResolveStreams = prefs.ytDlpAutoResolveStreams,
        )
    }

    private val ytDlpUiFlow = combine(
        ytDlpEngineFlow,
        isResolvingYtDlpFlow,
        resolvedYtDlpInfoFlow,
        ytDlpErrorFlow,
    ) { engine, isResolving, resolvedInfo, error ->
        YtDlpUiSlice(
            initState = engine.initState,
            version = engine.version,
            isResolving = isResolving,
            resolvedInfo = resolvedInfo,
            errorMessage = error,
            downloads = engine.downloads,
            preferredQuality = engine.preferredQuality,
            autoResolveStreams = engine.autoResolveStreams,
        )
    }

    private val inputFlow = combine(streamInputFlow, streamErrorFlow) { input, error ->
        input to error
    }

    val uiState: StateFlow<BrowseUiState> = combine(
        inputFlow,
        repoFlow,
        vlcDiscoverer.state,
        safFolderFlow,
        ytDlpUiFlow,
    ) { (input, error), repo, discoverer, safFolder, ytDlp ->
        val normalized = MediaFormatUtils.normalizeStreamUrl(input)
        val detected = YtDlpUrlMatcher.isSupportedWebMediaUrl(normalized)
        val eligible = detected || YtDlpUrlMatcher.isResolvableHttpUrl(normalized)
        BrowseUiState(
            streamUrlInput = input,
            streamUrlError = error,
            isYtDlpDetected = detected,
            isYtDlpEligible = eligible,
            streamHistory = repo.streamHistory,
            networkShares = repo.shares,
            favorites = repo.favorites,
            watchHistory = repo.watchHistory,
            discoverer = discoverer,
            safFolder = safFolder,
            ytDlp = ytDlp,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowseUiState(),
    )

    fun updateStreamInput(value: String) {
        streamInputFlow.value = value
        if (streamErrorFlow.value != null) {
            streamErrorFlow.value = null
        }
    }

    fun validateAndPrepareStreamUrl(raw: String = streamInputFlow.value): String? {
        val normalized = MediaFormatUtils.normalizeStreamUrl(raw)
        if (!MediaFormatUtils.isValidStreamUrl(normalized)) {
            streamErrorFlow.value = "Enter a valid URL (YouTube, web page, http, https, rtsp, rtmp, smb, ftp, sftp)"
            return null
        }
        streamErrorFlow.value = null
        streamInputFlow.value = normalized
        return normalized
    }

    // --- yt-dlp Extraction, Direct Stream & Downloads ---

    fun resolveWithYtDlp(rawUrl: String = streamInputFlow.value) {
        val url = validateAndPrepareStreamUrl(rawUrl) ?: return
        if (isResolvingYtDlpFlow.value) return
        viewModelScope.launch {
            isResolvingYtDlpFlow.value = true
            ytDlpErrorFlow.value = null
            ytDlpManager.extractInfo(url).fold(
                onSuccess = { info ->
                    resolvedYtDlpInfoFlow.value = info
                },
                onFailure = { err ->
                    ytDlpErrorFlow.value = err.localizedMessage ?: "Failed to resolve media with yt-dlp"
                },
            )
            isResolvingYtDlpFlow.value = false
        }
    }

    /**
     * Triggered when an external YouTube/web link is shared into Aperture via `ACTION_SEND` / `ACTION_VIEW`.
     */
    fun startExternalYtDlpResolve(url: String) {
        streamInputFlow.value = url
        streamErrorFlow.value = null
        vlcDiscoverer.closeBrowser()
        resolveWithYtDlp(url)
    }

    fun resolveDirectStreamForPlayback(
        rawUrl: String,
        onResolved: (ResolvedYtDlpStream) -> Unit,
        onFallbackDirectUrl: (String) -> Unit,
    ) {
        val url = validateAndPrepareStreamUrl(rawUrl) ?: return
        val slice = uiState.value.ytDlp
        if (!slice.autoResolveStreams || !YtDlpUrlMatcher.isSupportedWebMediaUrl(url)) {
            onFallbackDirectUrl(url)
            return
        }
        if (isResolvingYtDlpFlow.value) return
        viewModelScope.launch {
            isResolvingYtDlpFlow.value = true
            ytDlpErrorFlow.value = null
            ytDlpManager.resolveDirectPlayable(url, slice.preferredQuality).fold(
                onSuccess = { resolved -> onResolved(resolved) },
                onFailure = { err ->
                    ytDlpErrorFlow.value = err.localizedMessage ?: "Could not resolve stream with yt-dlp"
                },
            )
            isResolvingYtDlpFlow.value = false
        }
    }

    fun selectFormatForPreset(
        info: YtDlpMediaInfo,
        preset: YtDlpQualityPreset,
    ): YtDlpFormatOption? = YtDlpManager.selectBestFormat(info.formats, preset)

    fun dismissYtDlpSheet() {
        resolvedYtDlpInfoFlow.value = null
    }

    fun clearYtDlpError() {
        ytDlpErrorFlow.value = null
    }

    fun enqueueYtDlpDownload(
        info: YtDlpMediaInfo,
        quality: YtDlpQualityPreset,
        audioOnly: Boolean = quality.isAudioOnly,
    ): String {
        val taskId = ytDlpManager.enqueueDownload(
            info = info,
            quality = quality,
            audioOnly = audioOnly,
        )
        resolvedYtDlpInfoFlow.value = null
        return taskId
    }

    fun cancelYtDlpDownload(taskId: String) {
        ytDlpManager.cancelDownload(taskId)
    }

    fun removeYtDlpDownload(taskId: String) {
        ytDlpManager.removeDownload(taskId)
    }

    fun clearCompletedDownloads() {
        ytDlpManager.clearCompletedDownloads()
    }

    fun resolveCompletedDownload(task: YtDlpDownloadTask, onResolved: (MediaItem) -> Unit) {
        val path = task.outputPath ?: return
        val uri = if (path.startsWith("content://") || path.startsWith("file://")) {
            Uri.parse(path)
        } else {
            Uri.fromFile(File(path))
        }
        viewModelScope.launch {
            val item = mediaRepository.resolveUri(uri).let { resolved ->
                if (resolved.title.isBlank()) resolved.copy(title = task.title, displayName = task.title) else resolved
            }
            onResolved(item)
        }
    }

    fun toggleStreamPin(streamId: Long) {
        viewModelScope.launch { mediaRepository.toggleStreamPin(streamId) }
    }

    fun deleteStreamEntry(streamId: Long) {
        viewModelScope.launch { mediaRepository.deleteStreamEntry(streamId) }
    }

    fun clearStreamHistory() {
        viewModelScope.launch { mediaRepository.clearStreamHistory() }
    }

    // LAN Discovery & Remote Directory Browsing
    fun startLanDiscovery() {
        vlcDiscoverer.startLanDiscovery()
    }

    fun stopLanDiscovery() {
        vlcDiscoverer.stopLanDiscovery()
    }

    fun browseLanDevice(item: DiscoveredItem) {
        vlcDiscoverer.browseUrl(
            uri = item.uri,
            title = item.name,
            resetBreadcrumbs = true,
        )
    }

    fun browseDirectory(item: DiscoveredItem) {
        vlcDiscoverer.browseUrl(
            uri = item.uri,
            title = item.name,
            resetBreadcrumbs = false,
        )
    }

    fun browseNetworkShare(share: NetworkShare) {
        vlcDiscoverer.browseUrl(
            uri = share.toVlcUrl(),
            title = share.name.ifBlank { share.host },
            resetBreadcrumbs = true,
        )
    }

    fun jumpToBreadcrumb(uri: String, title: String) {
        vlcDiscoverer.browseUrl(uri = uri, title = title, resetBreadcrumbs = false)
    }

    fun navigateUpDirectory(): Boolean = vlcDiscoverer.navigateUp()

    fun closeRemoteBrowser() {
        vlcDiscoverer.closeBrowser()
    }

    fun clearDiscovererError() {
        vlcDiscoverer.clearError()
    }

    // Network Shares CRUD
    fun saveNetworkShare(share: NetworkShare) {
        viewModelScope.launch {
            mediaRepository.saveNetworkShare(share)
        }
    }

    fun deleteNetworkShare(shareId: Long) {
        viewModelScope.launch {
            mediaRepository.deleteNetworkShare(shareId)
        }
    }

    // Local Storage SAF
    fun loadSafDirectory(treeUri: Uri, label: String) {
        safFolderFlow.value = SafFolderState(
            folderLabel = label,
            treeUri = treeUri,
            isLoading = true,
        )
        viewModelScope.launch {
            val items = mediaRepository.listSafDirectory(treeUri)
            safFolderFlow.value = SafFolderState(
                folderLabel = label,
                treeUri = treeUri,
                items = items,
                isLoading = false,
            )
        }
    }

    fun clearSafDirectory() {
        safFolderFlow.value = SafFolderState()
    }

    fun resolveLocalUri(uri: Uri, onResolved: (MediaItem) -> Unit) {
        viewModelScope.launch {
            val item = mediaRepository.resolveUri(uri)
            onResolved(item)
        }
    }

    // Favorites & History
    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { mediaRepository.toggleFavorite(item) }
    }

    fun removeHistoryItem(uri: String) {
        viewModelScope.launch { mediaRepository.removeHistoryItem(uri) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { mediaRepository.clearPlaybackHistory() }
    }

    private data class RepoSlice(
        val streamHistory: List<StreamEntry>,
        val shares: List<NetworkShare>,
        val favorites: List<MediaItem>,
        val watchHistory: List<MediaItem>,
    )

    private data class YtDlpEngineSlice(
        val initState: YtDlpInitState,
        val version: String?,
        val downloads: List<YtDlpDownloadTask>,
        val preferredQuality: YtDlpQualityPreset,
        val autoResolveStreams: Boolean,
    )

    companion object {
        fun factory(
            mediaRepository: MediaRepository,
            preferencesRepository: PreferencesRepository,
            vlcDiscoverer: VlcDiscoverer,
            ytDlpManager: YtDlpManager,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BrowseViewModel(
                    mediaRepository = mediaRepository,
                    preferencesRepository = preferencesRepository,
                    vlcDiscoverer = vlcDiscoverer,
                    ytDlpManager = ytDlpManager,
                ) as T
            }
        }
    }
}
