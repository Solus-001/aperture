package dev.solus.aperture.ui.audio

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solus.aperture.domain.model.AudioGenre
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.PlaylistWithCount
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.TactileClayChip
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.AlbumGridCard
import dev.solus.aperture.ui.components.ArtistRow
import dev.solus.aperture.ui.components.AudioTrackRow
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.EmptyStateView
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SearchHeader
import dev.solus.aperture.ui.components.SectionHeader
import dev.solus.aperture.ui.video.ActionSheetRow
import dev.solus.aperture.ui.video.AddToPlaylistDialog
import dev.solus.aperture.ui.video.MediaFileInfoDialog
import dev.solus.aperture.ui.video.MediaPermissionRationaleCard
import kotlinx.coroutines.launch

@Composable
fun AudioLibraryScreen(
    viewModel: AudioLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlayTracks: (tracks: List<MediaItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    onOpenAlbum: (albumId: Long) -> Unit,
    onOpenArtist: (artistName: String) -> Unit,
    onOpenPlaylist: (playlistId: Long) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItem?>(null) }
    var playlistTarget by remember { mutableStateOf<MediaItem?>(null) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var renamePlaylistTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }

    val openAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.resolveAndPlay(uri) { resolved ->
                onPlayTracks(listOf(resolved), 0, false)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Header with Shuffle All & Play All
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = if (state.tracks.isNotEmpty()) {
                            "${state.tracks.size} tracks • ${state.albums.size} albums • ${state.artists.size} artists"
                        } else {
                            "Hi-Fi & Lossless Audio"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.FolderOpen,
                        contentDescription = "Open audio file",
                        onClick = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Rescan audio",
                        onClick = viewModel::refresh,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                }
            }

            // Quick Play All & Shuffle All Bar
            if (state.tracks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TactileClayButton(
                        onClick = { onPlayTracks(state.tracks, 0, false) },
                        icon = Icons.Rounded.PlayArrow,
                        text = "Play All",
                        extrusionDepth = 3.5.dp,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    )
                    TactileClayButton(
                        onClick = { onPlayTracks(state.tracks, 0, true) },
                        icon = Icons.Rounded.Shuffle,
                        text = "Shuffle All",
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        extrusionDepth = 3.5.dp,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // Instant Search
            SearchHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                placeholder = "Search tracks, albums, artists, FLAC…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            // Tactile Clay Pill Sub-Tabs inside sculpted well
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AudioSubTab.entries.forEach { tab ->
                    val count = when (tab) {
                        AudioSubTab.TRACKS -> state.tracks.size
                        AudioSubTab.ALBUMS -> state.albums.size
                        AudioSubTab.ARTISTS -> state.artists.size
                        AudioSubTab.GENRES -> state.genres.size
                        AudioSubTab.PLAYLISTS -> state.playlists.size
                    }
                    TactileClayChip(
                        label = if (count > 0) "${tab.label} ($count)" else tab.label,
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isScanning,
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f),
            ) {
                if (!hasMediaPermission && state.tracks.isEmpty() && state.selectedTab != AudioSubTab.PLAYLISTS) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = bottomContentPadding,
                        ),
                    ) {
                        item {
                            MediaPermissionRationaleCard(
                                title = "Allow Audio Library Access",
                                description = "Grant audio permission so Aperture can index FLAC, OPUS, ALAC, MP3, AAC, WAV, and DSD files on your device.",
                                onGrantPermission = onRequestPermission,
                                onOpenFile = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "audio_sub_tab",
                    ) { tab ->
                        when (tab) {
                            AudioSubTab.TRACKS -> {
                                if (state.tracks.isEmpty()) {
                                    EmptyAudioState(
                                        hasQuery = state.searchQuery.isNotBlank(),
                                        onClearQuery = { viewModel.updateSearchQuery("") },
                                        onOpenFile = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                                        onRefresh = viewModel::refresh,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 6.dp,
                                            bottom = bottomContentPadding,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.tracks,
                                            key = { _, item -> "track_${item.uri}" },
                                        ) { index, track ->
                                            val isCurrent = currentPlayingUri == track.uri
                                            AudioTrackRow(
                                                item = track,
                                                isCurrentTrack = isCurrent,
                                                isPlaying = isCurrent && isPlaying,
                                                onClick = { onPlayTracks(state.tracks, index, false) },
                                                onFavoriteClick = { viewModel.toggleFavorite(track) },
                                                onMoreClick = { actionTarget = track },
                                                modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                            )
                                        }
                                    }
                                }
                            }

                            AudioSubTab.ALBUMS -> {
                                if (state.albums.isEmpty()) {
                                    EmptyAudioState(
                                        hasQuery = state.searchQuery.isNotBlank(),
                                        onClearQuery = { viewModel.updateSearchQuery("") },
                                        onOpenFile = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                                        onRefresh = viewModel::refresh,
                                    )
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Adaptive(minSize = 156.dp),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 6.dp,
                                            bottom = bottomContentPadding,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.albums,
                                            key = { _, album -> "album_${album.id}_${album.name}" },
                                        ) { index, album ->
                                            AlbumGridCard(
                                                album = album,
                                                onClick = { onOpenAlbum(album.id) },
                                                modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                            )
                                        }
                                    }
                                }
                            }

                            AudioSubTab.ARTISTS -> {
                                if (state.artists.isEmpty()) {
                                    EmptyAudioState(
                                        hasQuery = state.searchQuery.isNotBlank(),
                                        onClearQuery = { viewModel.updateSearchQuery("") },
                                        onOpenFile = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                                        onRefresh = viewModel::refresh,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 6.dp,
                                            bottom = bottomContentPadding,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(9.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.artists,
                                            key = { _, artist -> "artist_${artist.name}" },
                                        ) { index, artist ->
                                            ArtistRow(
                                                artist = artist,
                                                onClick = { onOpenArtist(artist.name) },
                                                modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                            )
                                        }
                                    }
                                }
                            }

                            AudioSubTab.GENRES -> {
                                if (state.genres.isEmpty()) {
                                    EmptyAudioState(
                                        hasQuery = state.searchQuery.isNotBlank(),
                                        onClearQuery = { viewModel.updateSearchQuery("") },
                                        onOpenFile = { openAudioLauncher.launch(arrayOf("audio/*", "*/*")) },
                                        onRefresh = viewModel::refresh,
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 6.dp,
                                            bottom = bottomContentPadding,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.genres,
                                            key = { _, genre -> "genre_${genre.name}" },
                                        ) { index, genre ->
                                            GenreAccordionCard(
                                                genre = genre,
                                                currentPlayingUri = currentPlayingUri,
                                                isPlaying = isPlaying,
                                                onPlayAll = { onPlayTracks(genre.items, 0, false) },
                                                onPlayTrack = { trackIndex ->
                                                    onPlayTracks(genre.items, trackIndex, false)
                                                },
                                                onFavoriteTrack = viewModel::toggleFavorite,
                                                onMoreTrack = { actionTarget = it },
                                                modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                            )
                                        }
                                    }
                                }
                            }

                            AudioSubTab.PLAYLISTS -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = bottomContentPadding,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    item(key = "playlist_header") {
                                        SectionHeader(
                                            title = "Playlists",
                                            count = state.playlists.size,
                                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            trailingContent = {
                                                GlassPillButton(
                                                    onClick = { showCreatePlaylistDialog = true },
                                                    icon = Icons.Rounded.Add,
                                                    text = "New Playlist",
                                                    selected = true,
                                                )
                                            },
                                        )
                                    }

                                    if (state.playlists.isEmpty()) {
                                        item(key = "empty_playlists") {
                                            EmptyStateView(
                                                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                                title = "No playlists yet",
                                                subtitle = "Organize favorite music, podcasts, or video collections into custom playlists.",
                                                actionLabel = "Create Playlist",
                                                onAction = { showCreatePlaylistDialog = true },
                                            )
                                        }
                                    } else {
                                        itemsIndexed(
                                            items = state.playlists,
                                            key = { _, playlist -> "playlist_${playlist.id}" },
                                        ) { index, playlist ->
                                            PlaylistCard(
                                                playlist = playlist,
                                                onClick = { onOpenPlaylist(playlist.id) },
                                                onRename = { renamePlaylistTarget = playlist },
                                                onDelete = { deletePlaylistTarget = playlist },
                                                modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding),
        )
    }

    // Track overflow actions sheet
    actionTarget?.let { target ->
        AudioTrackActionsSheet(
            item = target,
            onDismiss = { actionTarget = null },
            onPlay = {
                actionTarget = null
                val idx = state.tracks.indexOfFirst { it.uri == target.uri }.coerceAtLeast(0)
                val queue = if (state.tracks.isNotEmpty()) state.tracks else listOf(target)
                onPlayTracks(queue, idx, false)
            },
            onAddToQueue = {
                actionTarget = null
                onAddToQueue(target)
                scope.launch { snackbarHostState.showSnackbar("Added \"${target.title}\" to queue") }
            },
            onAddToPlaylist = {
                actionTarget = null
                playlistTarget = target
            },
            onToggleFavorite = {
                viewModel.toggleFavorite(target)
                val msg = if (target.isFavorite) "Removed from Favorites" else "Added to Favorites"
                actionTarget = null
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onShowInfo = {
                actionTarget = null
                infoTarget = target
            },
        )
    }

    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            itemTitle = target.title,
            playlists = state.playlists,
            onDismiss = { playlistTarget = null },
            onSelectPlaylist = { playlist ->
                viewModel.addItemToPlaylist(playlist.id, target)
                playlistTarget = null
                scope.launch { snackbarHostState.showSnackbar("Added to \"${playlist.name}\"") }
            },
            onCreateAndAdd = { name ->
                viewModel.createPlaylistAndAdd(name, target)
                playlistTarget = null
                scope.launch { snackbarHostState.showSnackbar("Created \"$name\" and added track") }
            },
        )
    }

    infoTarget?.let { target ->
        MediaFileInfoDialog(
            item = target,
            onDismiss = { infoTarget = null },
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = "New Playlist",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreatePlaylistDialog = false
                scope.launch { snackbarHostState.showSnackbar("Created playlist \"$name\"") }
            },
        )
    }

    renamePlaylistTarget?.let { playlist ->
        PlaylistNameDialog(
            title = "Rename Playlist",
            initialName = playlist.name,
            confirmLabel = "Rename",
            onDismiss = { renamePlaylistTarget = null },
            onConfirm = { newName ->
                viewModel.renamePlaylist(playlist.id, newName)
                renamePlaylistTarget = null
                scope.launch { snackbarHostState.showSnackbar("Renamed playlist to \"$newName\"") }
            },
        )
    }

    deletePlaylistTarget?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deletePlaylistTarget = null },
            title = { Text("Delete Playlist?") },
            text = { Text("Delete \"${playlist.name}\"? Your media files on device will not be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlaylist(playlist.id)
                        deletePlaylistTarget = null
                        scope.launch { snackbarHostState.showSnackbar("Deleted \"${playlist.name}\"") }
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePlaylistTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun AlbumDetailScreen(
    albumId: Long,
    viewModel: AudioLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    onNavigateBack: () -> Unit,
    onPlayTracks: (tracks: List<MediaItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 96.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val album = remember(state.albums, albumId) { state.albums.firstOrNull { it.id == albumId } }

    AudioCollectionDetailScaffold(
        title = album?.name ?: "Album",
        subtitle = if (album != null) {
            "${album.artist} • ${album.trackCount} tracks • ${MediaFormatUtils.formatDuration(album.totalDurationMs)}"
        } else {
            "Album"
        },
        tracks = album?.items.orEmpty(),
        playlists = state.playlists,
        currentPlayingUri = currentPlayingUri,
        isPlaying = isPlaying,
        emptyIcon = Icons.Rounded.Album,
        onNavigateBack = onNavigateBack,
        onPlayTracks = onPlayTracks,
        onAddToQueue = onAddToQueue,
        onToggleFavorite = viewModel::toggleFavorite,
        onAddToPlaylist = viewModel::addItemToPlaylist,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAdd,
        modifier = modifier,
        bottomContentPadding = bottomContentPadding,
    )
}

@Composable
fun ArtistDetailScreen(
    artistName: String,
    viewModel: AudioLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    onNavigateBack: () -> Unit,
    onPlayTracks: (tracks: List<MediaItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 96.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val artist = remember(state.artists, artistName) {
        state.artists.firstOrNull { it.name == artistName }
    }

    AudioCollectionDetailScaffold(
        title = artist?.name ?: artistName,
        subtitle = if (artist != null) {
            "${artist.albumCount} albums • ${artist.trackCount} tracks"
        } else {
            "Artist"
        },
        tracks = artist?.items.orEmpty(),
        playlists = state.playlists,
        currentPlayingUri = currentPlayingUri,
        isPlaying = isPlaying,
        emptyIcon = Icons.Rounded.Person,
        onNavigateBack = onNavigateBack,
        onPlayTracks = onPlayTracks,
        onAddToQueue = onAddToQueue,
        onToggleFavorite = viewModel::toggleFavorite,
        onAddToPlaylist = viewModel::addItemToPlaylist,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAdd,
        modifier = modifier,
        bottomContentPadding = bottomContentPadding,
    )
}

@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    viewModel: AudioLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    onNavigateBack: () -> Unit,
    onPlayTracks: (tracks: List<MediaItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 96.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playlist = remember(state.playlists, playlistId) {
        state.playlists.firstOrNull { it.id == playlistId }
    }
    val itemsFlow = remember(playlistId) { viewModel.observePlaylistItems(playlistId) }
    val tracks by itemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    AudioCollectionDetailScaffold(
        title = playlist?.name ?: "Playlist",
        subtitle = "${tracks.size} ${if (tracks.size == 1) "item" else "items"}",
        tracks = tracks,
        playlists = state.playlists,
        currentPlayingUri = currentPlayingUri,
        isPlaying = isPlaying,
        emptyIcon = Icons.AutoMirrored.Rounded.PlaylistPlay,
        onNavigateBack = onNavigateBack,
        onPlayTracks = onPlayTracks,
        onAddToQueue = onAddToQueue,
        onToggleFavorite = viewModel::toggleFavorite,
        onAddToPlaylist = viewModel::addItemToPlaylist,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAdd,
        onRemoveFromCurrentPlaylist = { item ->
            viewModel.removeItemFromPlaylist(playlistId, item.uri)
        },
        modifier = modifier,
        bottomContentPadding = bottomContentPadding,
    )
}

@Composable
private fun AudioCollectionDetailScaffold(
    title: String,
    subtitle: String,
    tracks: List<MediaItem>,
    playlists: List<PlaylistWithCount>,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onNavigateBack: () -> Unit,
    onPlayTracks: (tracks: List<MediaItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onAddToPlaylist: (Long, MediaItem) -> Unit,
    onCreatePlaylistAndAdd: (String, MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    onRemoveFromCurrentPlaylist: ((MediaItem) -> Unit)? = null,
    bottomContentPadding: Dp = 96.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItem?>(null) }
    var playlistTarget by remember { mutableStateOf<MediaItem?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onNavigateBack,
                    size = 40.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (tracks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassPillButton(
                        onClick = { onPlayTracks(tracks, 0, false) },
                        icon = Icons.Rounded.PlayArrow,
                        text = "Play All",
                        selected = true,
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        onClick = { onPlayTracks(tracks, 0, true) },
                        icon = Icons.Rounded.Shuffle,
                        text = "Shuffle",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (tracks.isEmpty()) {
                EmptyStateView(
                    icon = emptyIcon,
                    title = "No tracks here yet",
                    subtitle = "Add tracks from your Audio or Video library to populate this collection.",
                    actionLabel = "Go Back",
                    onAction = onNavigateBack,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomContentPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = tracks,
                        key = { index, item -> "col_${index}_${item.uri}" },
                    ) { index, track ->
                        val isCurrent = currentPlayingUri == track.uri
                        AudioTrackRow(
                            item = track,
                            isCurrentTrack = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            onClick = { onPlayTracks(tracks, index, false) },
                            onFavoriteClick = { onToggleFavorite(track) },
                            onMoreClick = { actionTarget = track },
                            modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding),
        )
    }

    actionTarget?.let { target ->
        AudioTrackActionsSheet(
            item = target,
            onDismiss = { actionTarget = null },
            onPlay = {
                actionTarget = null
                val idx = tracks.indexOfFirst { it.uri == target.uri }.coerceAtLeast(0)
                onPlayTracks(tracks, idx, false)
            },
            onAddToQueue = {
                actionTarget = null
                onAddToQueue(target)
                scope.launch { snackbarHostState.showSnackbar("Added to queue") }
            },
            onAddToPlaylist = {
                actionTarget = null
                playlistTarget = target
            },
            onToggleFavorite = {
                onToggleFavorite(target)
                actionTarget = null
            },
            onShowInfo = {
                actionTarget = null
                infoTarget = target
            },
            onRemoveFromPlaylist = onRemoveFromCurrentPlaylist?.let { remover ->
                {
                    remover(target)
                    actionTarget = null
                    scope.launch { snackbarHostState.showSnackbar("Removed from playlist") }
                }
            },
        )
    }

    playlistTarget?.let { target ->
        AddToPlaylistDialog(
            itemTitle = target.title,
            playlists = playlists,
            onDismiss = { playlistTarget = null },
            onSelectPlaylist = { pl ->
                onAddToPlaylist(pl.id, target)
                playlistTarget = null
                scope.launch { snackbarHostState.showSnackbar("Added to \"${pl.name}\"") }
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd(name, target)
                playlistTarget = null
                scope.launch { snackbarHostState.showSnackbar("Created \"$name\" and added track") }
            },
        )
    }

    infoTarget?.let { target ->
        MediaFileInfoDialog(
            item = target,
            onDismiss = { infoTarget = null },
        )
    }
}

@Composable
private fun GenreAccordionCard(
    genre: AudioGenre,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    onPlayAll: () -> Unit,
    onPlayTrack: (Int) -> Unit,
    onFavoriteTrack: (MediaItem) -> Unit,
    onMoreTrack: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    var expanded by rememberSaveable(genre.name) { mutableStateOf(false) }

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.primaryContainer.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = genre.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${genre.trackCount} tracks • ${MediaFormatUtils.formatDuration(genre.totalDurationMs)}",
                        style = TabularMonoStyle,
                        color = scheme.onSurfaceVariant,
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${genre.name}",
                    onClick = onPlayAll,
                    size = 36.dp,
                    iconSize = 18.dp,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = scheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = extended.cardBorder)
                    genre.items.forEachIndexed { idx, track ->
                        val isCurrent = currentPlayingUri == track.uri
                        AudioTrackRow(
                            item = track,
                            isCurrentTrack = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            onClick = { onPlayTrack(idx) },
                            onFavoriteClick = { onFavoriteTrack(track) },
                            onMoreClick = { onMoreTrack(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistWithCount,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        extrusionDepth = 4.dp,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(ApertureCornerShapes.Thumbnail)
                    .background(scheme.secondaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.itemCount} ${if (playlist.itemCount == 1) "item" else "items"}",
                    style = TabularMonoStyle,
                    color = scheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Playlist options",
                        tint = scheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = scheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = scheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyAudioState(
    hasQuery: Boolean,
    onClearQuery: () -> Unit,
    onOpenFile: () -> Unit,
    onRefresh: () -> Unit,
) {
    EmptyStateView(
        icon = Icons.Rounded.LibraryMusic,
        title = if (hasQuery) "No matching audio" else "No audio tracks found",
        subtitle = if (hasQuery) {
            "Try a different artist, album, or format search."
        } else {
            "Scan device storage or pick any FLAC, OPUS, ALAC, MP3, or WAV file directly."
        },
        actionLabel = if (hasQuery) "Clear Search" else "Open Audio File",
        onAction = if (hasQuery) onClearQuery else onOpenFile,
        secondaryActionLabel = "Rescan",
        onSecondaryAction = onRefresh,
    )
}

@Composable
private fun AudioTrackActionsSheet(
    item: MediaItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowInfo: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.apertureColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = ApertureCornerShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.codecHint.isNotBlank()) {
                        CodecBadge(label = item.codecHint, style = CodecBadgeStyle.ACCENT)
                    }
                    Text(
                        text = item.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(
                color = extended.cardBorder,
                modifier = Modifier.padding(vertical = 6.dp),
            )

            ActionSheetRow(icon = Icons.Rounded.PlayArrow, label = "Play Now", onClick = onPlay)
            ActionSheetRow(icon = Icons.AutoMirrored.Rounded.QueueMusic, label = "Add to Queue", onClick = onAddToQueue)
            ActionSheetRow(icon = Icons.AutoMirrored.Rounded.PlaylistAdd, label = "Add to Playlist", onClick = onAddToPlaylist)
            ActionSheetRow(
                icon = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (item.isFavorite) "Remove from Favorites" else "Add to Favorites",
                onClick = onToggleFavorite,
            )
            ActionSheetRow(icon = Icons.Rounded.Info, label = "Track & Codec Info", onClick = onShowInfo)
            if (onRemoveFromPlaylist != null) {
                ActionSheetRow(
                    icon = Icons.Rounded.Delete,
                    label = "Remove from Playlist",
                    onClick = onRemoveFromPlaylist,
                )
            }
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
