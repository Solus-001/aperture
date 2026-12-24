package dev.solus.aperture.ui.video

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.PlaylistWithCount
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.VideoFolder
import dev.solus.aperture.domain.model.VideoViewMode
import dev.solus.aperture.domain.preferences.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VideoLibraryUiState(
    val searchQuery: String = "",
    val viewMode: VideoViewMode = VideoViewMode.GRID,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val isScanning: Boolean = false,
    val continueWatching: List<MediaItem> = emptyList(),
    val videos: List<MediaItem> = emptyList(),
    val folders: List<VideoFolder> = emptyList(),
    val playlists: List<PlaylistWithCount> = emptyList(),
)

class VideoLibraryViewModel(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")

    private val libraryInputs = combine(
        searchQueryFlow,
        preferencesRepository.preferencesFlow,
        mediaRepository.isScanningVideos,
        mediaRepository.continueWatchingFlow,
    ) { query, prefs, isScanning, continueWatching ->
        Quad(query, prefs, isScanning, continueWatching)
    }

    val uiState: StateFlow<VideoLibraryUiState> = combine(
        libraryInputs,
        mediaRepository.videosFlow,
        mediaRepository.videoFoldersFlow,
        mediaRepository.playlistsFlow,
    ) { (query, prefs, isScanning, continueWatching), allVideos, allFolders, playlists ->
        val trimmedQuery = query.trim()
        val filteredVideos = if (trimmedQuery.isEmpty()) {
            allVideos
        } else {
            allVideos.filter { item ->
                item.title.contains(trimmedQuery, ignoreCase = true) ||
                    item.folderName.contains(trimmedQuery, ignoreCase = true) ||
                    item.codecHint.contains(trimmedQuery, ignoreCase = true)
            }
        }
        val sortedVideos = mediaRepository.sortItems(filteredVideos, prefs.videoSortOrder)

        val filteredFolders = if (trimmedQuery.isEmpty()) {
            allFolders
        } else {
            allFolders.filter { folder ->
                folder.name.contains(trimmedQuery, ignoreCase = true) ||
                    folder.items.any { it.title.contains(trimmedQuery, ignoreCase = true) }
            }
        }.map { folder ->
            folder.copy(items = mediaRepository.sortItems(folder.items, prefs.videoSortOrder))
        }

        VideoLibraryUiState(
            searchQuery = query,
            viewMode = prefs.videoViewMode,
            sortOrder = prefs.videoSortOrder,
            isScanning = isScanning,
            continueWatching = if (trimmedQuery.isEmpty()) continueWatching else emptyList(),
            videos = sortedVideos,
            folders = filteredFolders,
            playlists = playlists,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VideoLibraryUiState(),
    )

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun setViewMode(mode: VideoViewMode) {
        viewModelScope.launch {
            preferencesRepository.setVideoViewMode(mode)
        }
    }

    fun cycleViewMode() {
        val next = uiState.value.viewMode.next()
        setViewMode(next)
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch {
            preferencesRepository.setVideoSortOrder(order)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            mediaRepository.refreshVideos()
        }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.toggleFavorite(item)
        }
    }

    fun addItemToPlaylist(playlistId: Long, item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.addItemToPlaylist(playlistId, item)
        }
    }

    fun createPlaylistAndAdd(name: String, item: MediaItem) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val playlistId = mediaRepository.createPlaylist(cleaned)
            mediaRepository.addItemToPlaylist(playlistId, item)
        }
    }

    fun resolveAndPlay(uri: Uri, onResolved: (MediaItem) -> Unit) {
        viewModelScope.launch {
            val item = mediaRepository.resolveUri(uri)
            onResolved(item)
        }
    }

    fun removeContinueWatching(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.removeHistoryItem(item.uri)
        }
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    companion object {
        fun factory(
            mediaRepository: MediaRepository,
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VideoLibraryViewModel(
                    mediaRepository = mediaRepository,
                    preferencesRepository = preferencesRepository,
                ) as T
            }
        }
    }
}
