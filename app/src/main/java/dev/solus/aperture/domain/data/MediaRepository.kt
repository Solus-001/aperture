package dev.solus.aperture.domain.data

import android.net.Uri
import dev.solus.aperture.domain.data.entity.BookmarkEntity
import dev.solus.aperture.domain.data.entity.CustomEqPresetEntity
import dev.solus.aperture.domain.data.entity.FavoriteEntity
import dev.solus.aperture.domain.data.entity.NetworkShareEntity
import dev.solus.aperture.domain.data.entity.PlaybackHistoryEntity
import dev.solus.aperture.domain.data.entity.PlaylistEntity
import dev.solus.aperture.domain.data.entity.PlaylistItemEntity
import dev.solus.aperture.domain.data.entity.StreamHistoryEntity
import dev.solus.aperture.domain.model.AudioAlbum
import dev.solus.aperture.domain.model.AudioArtist
import dev.solus.aperture.domain.model.AudioGenre
import dev.solus.aperture.domain.model.CustomEqPreset
import dev.solus.aperture.domain.model.MediaBookmark
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.NetworkProtocol
import dev.solus.aperture.domain.model.NetworkShare
import dev.solus.aperture.domain.model.PlaylistWithCount
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.StreamEntry
import dev.solus.aperture.domain.model.VideoFolder
import dev.solus.aperture.domain.preferences.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MediaRepository(
    private val scanner: MediaLibraryScanner,
    private val database: ApertureDatabase,
    private val preferencesRepository: PreferencesRepository,
) {
    private val historyDao = database.playbackHistoryDao()
    private val favoriteDao = database.favoriteDao()
    private val playlistDao = database.playlistDao()
    private val bookmarkDao = database.bookmarkDao()
    private val networkShareDao = database.networkShareDao()
    private val streamHistoryDao = database.streamHistoryDao()
    private val customEqPresetDao = database.customEqPresetDao()

    private val _rawVideos = MutableStateFlow<List<MediaItem>>(emptyList())
    private val _rawAudio = MutableStateFlow<List<MediaItem>>(emptyList())

    private val _isScanningVideos = MutableStateFlow(false)
    val isScanningVideos: StateFlow<Boolean> = _isScanningVideos.asStateFlow()

    private val _isScanningAudio = MutableStateFlow(false)
    val isScanningAudio: StateFlow<Boolean> = _isScanningAudio.asStateFlow()

    val favoriteUrisFlow: Flow<Set<String>> = favoriteDao.observeFavoriteUris()
        .map { it.toSet() }

    val videosFlow: Flow<List<MediaItem>> = combine(
        _rawVideos,
        historyDao.observeAll(),
        favoriteUrisFlow,
    ) { videos, historyList, favUris ->
        val historyByUri = historyList.associateBy { it.uri }
        videos.map { item -> item.enrichWith(historyByUri[item.uri], item.uri in favUris) }
    }

    val audioTracksFlow: Flow<List<MediaItem>> = combine(
        _rawAudio,
        historyDao.observeAll(),
        favoriteUrisFlow,
    ) { tracks, historyList, favUris ->
        val historyByUri = historyList.associateBy { it.uri }
        tracks.map { item -> item.enrichWith(historyByUri[item.uri], item.uri in favUris) }
    }

    val videoFoldersFlow: Flow<List<VideoFolder>> = videosFlow.map { scanner.groupVideoFolders(it) }
    val audioAlbumsFlow: Flow<List<AudioAlbum>> = audioTracksFlow.map { scanner.groupAudioAlbums(it) }
    val audioArtistsFlow: Flow<List<AudioArtist>> = audioTracksFlow.map { scanner.groupAudioArtists(it) }
    val audioGenresFlow: Flow<List<AudioGenre>> = audioTracksFlow.map { scanner.groupAudioGenres(it) }

    val continueWatchingFlow: Flow<List<MediaItem>> = combine(
        historyDao.observeContinueWatching(),
        videosFlow,
        favoriteUrisFlow,
    ) { historyEntries, scannedVideos, favUris ->
        val videoByUri = scannedVideos.associateBy { it.uri }
        historyEntries
            .filter { MediaType.fromName(it.mediaType) != MediaType.AUDIO }
            .map { entity ->
                videoByUri[entity.uri]?.copy(
                    lastPositionMs = entity.lastPositionMs,
                    playCount = entity.playCount,
                    isFavorite = entity.uri in favUris,
                ) ?: entity.toMediaItem(isFavorite = entity.uri in favUris)
            }
    }

    val watchHistoryFlow: Flow<List<MediaItem>> = combine(
        historyDao.observeAll(),
        favoriteUrisFlow,
    ) { historyEntries, favUris ->
        historyEntries.map { it.toMediaItem(isFavorite = it.uri in favUris) }
    }

    val favoritesFlow: Flow<List<MediaItem>> = combine(
        favoriteDao.observeAll(),
        historyDao.observeAll(),
    ) { favorites, historyList ->
        val historyByUri = historyList.associateBy { it.uri }
        favorites.map { fav ->
            val hist = historyByUri[fav.uri]
            MediaItem(
                id = fav.uri.hashCode().toLong(),
                uri = fav.uri,
                title = fav.title,
                displayName = fav.title,
                artist = fav.artist,
                durationMs = fav.durationMs,
                codecHint = fav.codecHint,
                artworkUri = fav.artworkUri,
                mediaType = MediaType.fromName(fav.mediaType),
                lastPositionMs = hist?.lastPositionMs ?: 0L,
                playCount = hist?.playCount ?: 0,
                isFavorite = true,
            )
        }
    }

    val playlistsFlow: Flow<List<PlaylistWithCount>> = playlistDao.observePlaylistsWithCount()
        .map { rows ->
            rows.map { row ->
                PlaylistWithCount(
                    id = row.id,
                    name = row.name,
                    itemCount = row.itemCount,
                    createdAt = row.createdAt,
                    artworkUri = row.artworkUri,
                )
            }
        }

    val networkSharesFlow: Flow<List<NetworkShare>> = networkShareDao.observeAll()
        .map { entities ->
            entities.map { entity ->
                NetworkShare(
                    id = entity.id,
                    name = entity.name,
                    protocol = NetworkProtocol.fromName(entity.protocol),
                    host = entity.host,
                    port = entity.port,
                    path = entity.path,
                    username = entity.username,
                    password = entity.password,
                    createdAt = entity.createdAt,
                )
            }
        }

    val streamHistoryFlow: Flow<List<StreamEntry>> = streamHistoryDao.observeAll()
        .map { entities ->
            entities.map { entity ->
                StreamEntry(
                    id = entity.id,
                    url = entity.url,
                    title = entity.title,
                    lastPlayedAt = entity.lastPlayedAt,
                    isPinned = entity.isPinned,
                )
            }
        }

    val customEqPresetsFlow: Flow<List<CustomEqPreset>> = customEqPresetDao.observeAll()
        .map { entities ->
            entities.map { entity ->
                CustomEqPreset(
                    id = entity.id,
                    name = entity.name,
                    preampDb = entity.preampDb,
                    bandLevels = PreferencesRepository.deserializeBands(entity.bandLevelsSerialized),
                )
            }
        }

    // Scanning & SAF resolution
    suspend fun refreshVideos() {
        _isScanningVideos.value = true
        try {
            _rawVideos.value = scanner.scanVideos()
        } finally {
            _isScanningVideos.value = false
        }
    }

    suspend fun refreshAudio() {
        _isScanningAudio.value = true
        try {
            _rawAudio.value = scanner.scanAudio()
        } finally {
            _isScanningAudio.value = false
        }
    }

    suspend fun refreshAll() {
        refreshVideos()
        refreshAudio()
    }

    fun sortItems(items: List<MediaItem>, sortOrder: SortOrder): List<MediaItem> =
        scanner.sortItems(items, sortOrder)

    suspend fun resolveUri(uri: Uri): MediaItem {
        val base = scanner.resolveUriToMediaItem(uri)
        val hist = historyDao.getByUri(base.uri)
        val fav = favoriteDao.isFavorite(base.uri)
        return base.enrichWith(hist, fav)
    }

    suspend fun listSafDirectory(treeUri: Uri): List<MediaItem> =
        scanner.listSafDirectory(treeUri)

    // Playback history & resume position
    suspend fun recordPlaybackStart(item: MediaItem) {
        val prefs = preferencesRepository.currentPreferences()
        if (!prefs.saveHistoryEnabled) return
        val existing = historyDao.getByUri(item.uri)
        historyDao.upsert(
            PlaybackHistoryEntity(
                uri = item.uri,
                title = item.title,
                artist = item.artist,
                mediaType = item.mediaType.name,
                durationMs = maxOf(item.durationMs, existing?.durationMs ?: 0L),
                lastPositionMs = existing?.lastPositionMs ?: item.lastPositionMs,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAt = System.currentTimeMillis(),
                artworkUri = item.artworkUri ?: existing?.artworkUri,
                codecHint = item.codecHint.ifBlank { existing?.codecHint.orEmpty() },
            ),
        )
    }

    suspend fun savePlaybackPosition(item: MediaItem, positionMs: Long, durationMs: Long) {
        val prefs = preferencesRepository.currentPreferences()
        if (!prefs.saveHistoryEnabled) return
        val existing = historyDao.getByUri(item.uri)
        val safeDuration = maxOf(durationMs, item.durationMs, existing?.durationMs ?: 0L)
        val isCompleted = safeDuration > 0L && positionMs >= (safeDuration * 0.96).toLong()
        val persistedPosition = if (isCompleted) 0L else positionMs.coerceAtLeast(0L)
        historyDao.upsert(
            PlaybackHistoryEntity(
                uri = item.uri,
                title = item.title,
                artist = item.artist,
                mediaType = item.mediaType.name,
                durationMs = safeDuration,
                lastPositionMs = persistedPosition,
                playCount = maxOf(existing?.playCount ?: 1, 1),
                lastPlayedAt = System.currentTimeMillis(),
                artworkUri = item.artworkUri ?: existing?.artworkUri,
                codecHint = item.codecHint.ifBlank { existing?.codecHint.orEmpty() },
            ),
        )
    }

    suspend fun getSavedPosition(uri: String): Long {
        val prefs = preferencesRepository.currentPreferences()
        if (!prefs.resumePlaybackEnabled) return 0L
        return historyDao.getByUri(uri)?.lastPositionMs ?: 0L
    }

    suspend fun removeHistoryItem(uri: String) = historyDao.deleteByUri(uri)

    suspend fun clearPlaybackHistory() = historyDao.clearAll()

    // Favorites
    fun isFavoriteFlow(uri: String): Flow<Boolean> = favoriteDao.observeIsFavorite(uri)

    suspend fun toggleFavorite(item: MediaItem): Boolean {
        val currentlyFav = favoriteDao.isFavorite(item.uri)
        return if (currentlyFav) {
            favoriteDao.deleteByUri(item.uri)
            false
        } else {
            favoriteDao.upsert(
                FavoriteEntity(
                    uri = item.uri,
                    title = item.title,
                    artist = item.artist,
                    mediaType = item.mediaType.name,
                    durationMs = item.durationMs,
                    artworkUri = item.artworkUri,
                    codecHint = item.codecHint,
                ),
            )
            true
        }
    }

    // Playlists
    suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))

    suspend fun renamePlaylist(playlistId: Long, newName: String) =
        playlistDao.renamePlaylist(playlistId, newName.trim())

    suspend fun deletePlaylist(playlistId: Long) =
        playlistDao.deletePlaylist(playlistId)

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaItem>> = combine(
        playlistDao.observeItems(playlistId),
        favoriteUrisFlow,
    ) { entities, favUris ->
        entities.map { entity ->
            MediaItem(
                id = entity.id,
                uri = entity.mediaUri,
                title = entity.title,
                displayName = entity.title,
                artist = entity.artist,
                durationMs = entity.durationMs,
                codecHint = entity.codecHint,
                artworkUri = entity.artworkUri,
                mediaType = MediaType.fromName(entity.mediaType),
                isFavorite = entity.mediaUri in favUris,
            )
        }
    }

    suspend fun addItemToPlaylist(playlistId: Long, item: MediaItem) {
        val nextPos = playlistDao.nextPosition(playlistId)
        playlistDao.insertItem(
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaUri = item.uri,
                title = item.title,
                artist = item.artist,
                mediaType = item.mediaType.name,
                durationMs = item.durationMs,
                artworkUri = item.artworkUri,
                codecHint = item.codecHint,
                position = nextPos,
            ),
        )
    }

    suspend fun removeItemFromPlaylist(playlistId: Long, mediaUri: String) =
        playlistDao.deleteItem(playlistId, mediaUri)

    // Bookmarks
    fun observeBookmarks(mediaUri: String): Flow<List<MediaBookmark>> =
        bookmarkDao.observeForMedia(mediaUri).map { entities ->
            entities.map { entity ->
                MediaBookmark(
                    id = entity.id,
                    mediaUri = entity.mediaUri,
                    positionMs = entity.positionMs,
                    label = entity.label,
                    createdAt = entity.createdAt,
                )
            }
        }

    suspend fun addBookmark(mediaUri: String, positionMs: Long, label: String): Long =
        bookmarkDao.insert(
            BookmarkEntity(
                mediaUri = mediaUri,
                positionMs = positionMs.coerceAtLeast(0L),
                label = label.trim().ifBlank { "Bookmark ${MediaFormatUtils.formatDuration(positionMs)}" },
            ),
        )

    suspend fun deleteBookmark(bookmarkId: Long) = bookmarkDao.deleteById(bookmarkId)

    // Network Shares
    suspend fun saveNetworkShare(share: NetworkShare): Long =
        networkShareDao.upsert(
            NetworkShareEntity(
                id = share.id,
                name = share.name.trim().ifBlank { share.host.trim() },
                protocol = share.protocol.name,
                host = share.host.trim(),
                port = share.port,
                path = share.path.trim(),
                username = share.username.trim(),
                password = share.password,
                createdAt = share.createdAt,
            ),
        )

    suspend fun deleteNetworkShare(shareId: Long) = networkShareDao.deleteById(shareId)

    // Stream History
    suspend fun recordStreamHistory(url: String, title: String? = null) {
        val normalized = url.trim()
        if (normalized.isEmpty()) return
        val existing = streamHistoryDao.getByUrl(normalized)
        val resolvedTitle = title?.takeIf { it.isNotBlank() }
            ?: existing?.title?.takeIf { it.isNotBlank() }
            ?: MediaFormatUtils.extractTitleFromUri(normalized)
        streamHistoryDao.upsert(
            StreamHistoryEntity(
                id = existing?.id ?: 0L,
                url = normalized,
                title = resolvedTitle,
                lastPlayedAt = System.currentTimeMillis(),
                isPinned = existing?.isPinned ?: false,
            ),
        )
    }

    suspend fun toggleStreamPin(streamId: Long) = streamHistoryDao.togglePin(streamId)

    suspend fun deleteStreamEntry(streamId: Long) = streamHistoryDao.deleteById(streamId)

    suspend fun clearStreamHistory() = streamHistoryDao.clearAll()

    // Custom Equalizer Presets
    suspend fun saveCustomEqPreset(
        name: String,
        preampDb: Float,
        bandLevels: List<Float>,
    ): Long = customEqPresetDao.upsert(
        CustomEqPresetEntity(
            name = name.trim(),
            preampDb = preampDb.coerceIn(-20f, 20f),
            bandLevelsSerialized = PreferencesRepository.serializeBands(bandLevels),
        ),
    )

    suspend fun deleteCustomEqPreset(presetId: Long) = customEqPresetDao.deleteById(presetId)

    private fun MediaItem.enrichWith(
        history: PlaybackHistoryEntity?,
        favorite: Boolean,
    ): MediaItem = copy(
        lastPositionMs = history?.lastPositionMs ?: lastPositionMs,
        playCount = history?.playCount ?: playCount,
        isFavorite = favorite,
    )

    private fun PlaybackHistoryEntity.toMediaItem(isFavorite: Boolean): MediaItem = MediaItem(
        id = uri.hashCode().toLong(),
        uri = uri,
        title = title,
        displayName = title,
        artist = artist,
        durationMs = durationMs,
        codecHint = codecHint.ifBlank { MediaFormatUtils.inferCodecHint(uri) },
        artworkUri = artworkUri,
        mediaType = MediaType.fromName(mediaType),
        lastPositionMs = lastPositionMs,
        playCount = playCount,
        isFavorite = isFavorite,
    )
}
