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
import dev.solus.aperture.player.engine.DiscoveredItem
import dev.solus.aperture.player.engine.DiscovererState
import dev.solus.aperture.player.engine.VlcDiscoverer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

data class BrowseUiState(
    val streamUrlInput: String = "",
    val streamUrlError: String? = null,
    val streamHistory: List<StreamEntry> = emptyList(),
    val networkShares: List<NetworkShare> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val watchHistory: List<MediaItem> = emptyList(),
    val discoverer: DiscovererState = DiscovererState(),
    val safFolder: SafFolderState = SafFolderState(),
)

class BrowseViewModel(
    private val mediaRepository: MediaRepository,
    private val vlcDiscoverer: VlcDiscoverer,
) : ViewModel() {

    private val streamInputFlow = MutableStateFlow("")
    private val streamErrorFlow = MutableStateFlow<String?>(null)
    private val safFolderFlow = MutableStateFlow(SafFolderState())

    private val repoFlow = combine(
        mediaRepository.streamHistoryFlow,
        mediaRepository.networkSharesFlow,
        mediaRepository.favoritesFlow,
        mediaRepository.watchHistoryFlow,
    ) { streamHistory, shares, favorites, watchHistory ->
        RepoSlice(streamHistory, shares, favorites, watchHistory)
    }

    val uiState: StateFlow<BrowseUiState> = combine(
        streamInputFlow,
        streamErrorFlow,
        repoFlow,
        vlcDiscoverer.state,
        safFolderFlow,
    ) { input, error, repo, discoverer, safFolder ->
        BrowseUiState(
            streamUrlInput = input,
            streamUrlError = error,
            streamHistory = repo.streamHistory,
            networkShares = repo.shares,
            favorites = repo.favorites,
            watchHistory = repo.watchHistory,
            discoverer = discoverer,
            safFolder = safFolder,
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
            streamErrorFlow.value = "Enter a valid stream URL (http, https, rtsp, rtmp, mms, udp, smb, ftp, sftp)"
            return null
        }
        streamErrorFlow.value = null
        streamInputFlow.value = normalized
        return normalized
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

    companion object {
        fun factory(
            mediaRepository: MediaRepository,
            vlcDiscoverer: VlcDiscoverer,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BrowseViewModel(
                    mediaRepository = mediaRepository,
                    vlcDiscoverer = vlcDiscoverer,
                ) as T
            }
        }
    }
}
