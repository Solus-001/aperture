package dev.solus.aperture.ui.audio

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.AudioAlbum
import dev.solus.aperture.domain.model.AudioArtist
import dev.solus.aperture.domain.model.AudioGenre
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.PlaylistWithCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AudioSubTab(val label: String) {
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    GENRES("Genres"),
    PLAYLISTS("Playlists"),
}

data class AudioLibraryUiState(
    val searchQuery: String = "",
    val selectedTab: AudioSubTab = AudioSubTab.TRACKS,
    val isScanning: Boolean = false,
    val tracks: List<MediaItem> = emptyList(),
    val albums: List<AudioAlbum> = emptyList(),
    val artists: List<AudioArtist> = emptyList(),
    val genres: List<AudioGenre> = emptyList(),
    val playlists: List<PlaylistWithCount> = emptyList(),
)

class AudioLibraryViewModel(
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val selectedTabFlow = MutableStateFlow(AudioSubTab.TRACKS)

    private val coreInputs = combine(
        searchQueryFlow,
        selectedTabFlow,
        mediaRepository.isScanningAudio,
        mediaRepository.audioTracksFlow,
    ) { query, tab, scanning, tracks ->
        CoreAudio(query, tab, scanning, tracks)
    }

    private val groupedInputs = combine(
        mediaRepository.audioAlbumsFlow,
        mediaRepository.audioArtistsFlow,
        mediaRepository.audioGenresFlow,
        mediaRepository.playlistsFlow,
    ) { albums, artists, genres, playlists ->
        GroupedAudio(albums, artists, genres, playlists)
    }

    val uiState: StateFlow<AudioLibraryUiState> = combine(
        coreInputs,
        groupedInputs,
    ) { core, grouped ->
        val q = core.query.trim()
        val filteredTracks = if (q.isEmpty()) {
            core.tracks
        } else {
            core.tracks.filter { track ->
                track.title.contains(q, ignoreCase = true) ||
                    (track.artist?.contains(q, ignoreCase = true) == true) ||
                    (track.album?.contains(q, ignoreCase = true) == true) ||
                    track.codecHint.contains(q, ignoreCase = true)
            }
        }
        val filteredAlbums = if (q.isEmpty()) {
            grouped.albums
        } else {
            grouped.albums.filter { album ->
                album.name.contains(q, ignoreCase = true) ||
                    album.artist.contains(q, ignoreCase = true)
            }
        }
        val filteredArtists = if (q.isEmpty()) {
            grouped.artists
        } else {
            grouped.artists.filter { it.name.contains(q, ignoreCase = true) }
        }
        val filteredGenres = if (q.isEmpty()) {
            grouped.genres
        } else {
            grouped.genres.filter { it.name.contains(q, ignoreCase = true) }
        }
        val filteredPlaylists = if (q.isEmpty()) {
            grouped.playlists
        } else {
            grouped.playlists.filter { it.name.contains(q, ignoreCase = true) }
        }

        AudioLibraryUiState(
            searchQuery = core.query,
            selectedTab = core.tab,
            isScanning = core.isScanning,
            tracks = filteredTracks,
            albums = filteredAlbums,
            artists = filteredArtists,
            genres = filteredGenres,
            playlists = filteredPlaylists,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AudioLibraryUiState(),
    )

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectTab(tab: AudioSubTab) {
        selectedTabFlow.value = tab
    }

    fun refresh() {
        viewModelScope.launch {
            mediaRepository.refreshAudio()
        }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.toggleFavorite(item)
        }
    }

    fun createPlaylist(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.createPlaylist(cleaned)
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.renamePlaylist(playlistId, cleaned)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            mediaRepository.deletePlaylist(playlistId)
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
            val id = mediaRepository.createPlaylist(cleaned)
            mediaRepository.addItemToPlaylist(id, item)
        }
    }

    fun removeItemFromPlaylist(playlistId: Long, mediaUri: String) {
        viewModelScope.launch {
            mediaRepository.removeItemFromPlaylist(playlistId, mediaUri)
        }
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItem>> =
        mediaRepository.observePlaylistItems(playlistId)

    fun resolveAndPlay(uri: Uri, onResolved: (MediaItem) -> Unit) {
        viewModelScope.launch {
            val item = mediaRepository.resolveUri(uri)
            onResolved(item)
        }
    }

    private data class CoreAudio(
        val query: String,
        val tab: AudioSubTab,
        val isScanning: Boolean,
        val tracks: List<MediaItem>,
    )

    private data class GroupedAudio(
        val albums: List<AudioAlbum>,
        val artists: List<AudioArtist>,
        val genres: List<AudioGenre>,
        val playlists: List<PlaylistWithCount>,
    )

    companion object {
        fun factory(mediaRepository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AudioLibraryViewModel(mediaRepository) as T
                }
            }
    }
}
