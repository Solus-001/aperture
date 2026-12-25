package dev.solus.aperture.ui.video

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.PlaylistWithCount
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.VideoFolder
import dev.solus.aperture.domain.model.VideoViewMode
import dev.solus.aperture.theme.ApertureCornerShapes
import dev.solus.aperture.theme.TabularMonoStyle
import dev.solus.aperture.theme.TactileClayButton
import dev.solus.aperture.theme.TactileClayCard
import dev.solus.aperture.theme.TactileClayChip
import dev.solus.aperture.theme.apertureColors
import dev.solus.aperture.theme.staggeredEntrance
import dev.solus.aperture.theme.tactileClayWell
import dev.solus.aperture.ui.components.ApertureLogo
import dev.solus.aperture.ui.components.CodecBadge
import dev.solus.aperture.ui.components.CodecBadgeStyle
import dev.solus.aperture.ui.components.ContinueWatchingCard
import dev.solus.aperture.ui.components.EmptyStateView
import dev.solus.aperture.ui.components.FolderCard
import dev.solus.aperture.ui.components.GlassIconButton
import dev.solus.aperture.ui.components.GlassPillButton
import dev.solus.aperture.ui.components.SearchHeader
import dev.solus.aperture.ui.components.SectionHeader
import dev.solus.aperture.ui.components.VideoGridCard
import dev.solus.aperture.ui.components.VideoListRow
import kotlinx.coroutines.launch

@Composable
fun VideoLibraryScreen(
    viewModel: VideoLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPlayVideo: (item: MediaItem, queue: List<MediaItem>) -> Unit,
    onPlayAsAudio: (item: MediaItem) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    onOpenFolder: (folderPath: String) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showSortMenu by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<MediaItem?>(null) }
    var infoTarget by remember { mutableStateOf<MediaItem?>(null) }
    var playlistTarget by remember { mutableStateOf<MediaItem?>(null) }

    // Open any local file via SAF (*/* supports MKV, RMVB, VOB, TS, FLV, ISO, etc.)
    val openFileLauncher = rememberLauncherForActivityResult(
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
                onPlayVideo(resolved, listOf(resolved))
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
            // Top Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ApertureLogo(size = 34.dp, animated = true, tapToSpin = true)
                    Column {
                        Text(
                            text = "Aperture",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = if (state.videos.isNotEmpty()) {
                                "${state.videos.size} ${if (state.videos.size == 1) "video" else "videos"} • ${state.folders.size} folders"
                            } else {
                                "Universal Video Library"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassPillButton(
                        onClick = { openFileLauncher.launch(arrayOf("*/*")) },
                        icon = Icons.Rounded.FolderOpen,
                        text = "Open File",
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Scan videos",
                        onClick = viewModel::refresh,
                        size = 38.dp,
                        iconSize = 19.dp,
                    )
                }
            }

            // Search + Sort + View Mode Bar
            SearchHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                placeholder = "Search videos, folders, codecs…",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                trailingActions = {
                    Box {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort videos",
                            onClick = { showSortMenu = true },
                            size = 44.dp,
                            iconSize = 20.dp,
                        )
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = order.label,
                                            fontWeight = if (order == state.sortOrder) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    trailingIcon = if (order == state.sortOrder) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        viewModel.setSortOrder(order)
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }

                    GlassIconButton(
                        icon = when (state.viewMode) {
                            VideoViewMode.GRID -> Icons.Rounded.GridView
                            VideoViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                            VideoViewMode.FOLDERS -> Icons.Rounded.Folder
                        },
                        contentDescription = "Switch view mode (${state.viewMode.label})",
                        onClick = viewModel::cycleViewMode,
                        size = 44.dp,
                        iconSize = 20.dp,
                    )
                },
            )

            // Quick View-Mode Tactile Clay Selector Well
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .tactileClayWell(shape = ApertureCornerShapes.Pill)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoViewMode.entries.forEach { mode ->
                    TactileClayChip(
                        label = mode.label,
                        selected = state.viewMode == mode,
                        onClick = { viewModel.setViewMode(mode) },
                        leadingIcon = when (mode) {
                            VideoViewMode.GRID -> Icons.Rounded.GridView
                            VideoViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
                            VideoViewMode.FOLDERS -> Icons.Rounded.Folder
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isScanning,
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f),
            ) {
                if (!hasMediaPermission && state.videos.isEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = bottomContentPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            MediaPermissionRationaleCard(
                                title = "Allow Media Library Access",
                                description = "Grant storage access so Aperture can scan local videos across your device, or open any MKV, MP4, VOB, TS, or RMVB file directly.",
                                onGrantPermission = onRequestPermission,
                                onOpenFile = { openFileLauncher.launch(arrayOf("*/*")) },
                            )
                        }
                    }
                } else if (state.videos.isEmpty() && state.continueWatching.isEmpty() && !state.isScanning) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding),
                    ) {
                        item {
                            EmptyStateView(
                                icon = Icons.Rounded.VideoLibrary,
                                title = if (state.searchQuery.isNotBlank()) "No matching videos" else "No videos found yet",
                                subtitle = if (state.searchQuery.isNotBlank()) {
                                    "Try clearing your search or checking another folder."
                                } else {
                                    "Scan device storage or open any local video file directly with full LibVLC codec support."
                                },
                                actionLabel = if (state.searchQuery.isNotBlank()) "Clear Search" else "Open File",
                                onAction = {
                                    if (state.searchQuery.isNotBlank()) {
                                        viewModel.updateSearchQuery("")
                                    } else {
                                        openFileLauncher.launch(arrayOf("*/*"))
                                    }
                                },
                                secondaryActionLabel = "Rescan",
                                onSecondaryAction = viewModel::refresh,
                                showApertureEmblem = state.searchQuery.isBlank(),
                            )
                        }
                    }
                } else {
                    AnimatedContent(
                        targetState = state.viewMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "video_view_mode",
                    ) { viewMode ->
                        when (viewMode) {
                            VideoViewMode.GRID -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 164.dp),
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
                                    if (state.continueWatching.isNotEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "cw_section") {
                                            ContinueWatchingSection(
                                                items = state.continueWatching,
                                                onPlay = { item -> onPlayVideo(item, listOf(item)) },
                                                onMore = { actionTarget = it },
                                            )
                                        }
                                    }

                                    item(span = { GridItemSpan(maxLineSpan) }, key = "all_videos_header") {
                                        SectionHeader(
                                            title = "All Videos",
                                            count = state.videos.size,
                                            subtitle = "Sorted by ${state.sortOrder.label}",
                                        )
                                    }

                                    itemsIndexed(
                                        items = state.videos,
                                        key = { _, item -> "grid_${item.uri}" },
                                    ) { index, item ->
                                        VideoGridCard(
                                            item = item,
                                            isPlaying = isPlaying && currentPlayingUri == item.uri,
                                            onClick = { onPlayVideo(item, state.videos) },
                                            onFavoriteClick = { viewModel.toggleFavorite(item) },
                                            onMoreClick = { actionTarget = item },
                                            modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                        )
                                    }
                                }
                            }

                            VideoViewMode.LIST -> {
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
                                    if (state.continueWatching.isNotEmpty()) {
                                        item(key = "cw_section_list") {
                                            ContinueWatchingSection(
                                                items = state.continueWatching,
                                                onPlay = { item -> onPlayVideo(item, listOf(item)) },
                                                onMore = { actionTarget = it },
                                            )
                                        }
                                    }

                                    item(key = "list_header") {
                                        SectionHeader(
                                            title = "All Videos",
                                            count = state.videos.size,
                                            subtitle = "Sorted by ${state.sortOrder.label}",
                                        )
                                    }

                                    itemsIndexed(
                                        items = state.videos,
                                        key = { _, item -> "list_${item.uri}" },
                                    ) { index, item ->
                                        VideoListRow(
                                            item = item,
                                            isPlaying = isPlaying && currentPlayingUri == item.uri,
                                            onClick = { onPlayVideo(item, state.videos) },
                                            onFavoriteClick = { viewModel.toggleFavorite(item) },
                                            onMoreClick = { actionTarget = item },
                                            modifier = Modifier.staggeredEntrance(index.coerceAtMost(8)),
                                        )
                                    }
                                }
                            }

                            VideoViewMode.FOLDERS -> {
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
                                    if (state.continueWatching.isNotEmpty()) {
                                        item(key = "cw_section_folders") {
                                            ContinueWatchingSection(
                                                items = state.continueWatching,
                                                onPlay = { item -> onPlayVideo(item, listOf(item)) },
                                                onMore = { actionTarget = it },
                                            )
                                        }
                                    }

                                    item(key = "folders_header") {
                                        SectionHeader(
                                            title = "Video Folders",
                                            count = state.folders.size,
                                            icon = Icons.Rounded.Folder,
                                        )
                                    }

                                    itemsIndexed(
                                        items = state.folders,
                                        key = { _, folder -> "folder_${folder.path}" },
                                    ) { index, folder ->
                                        FolderCard(
                                            folder = folder,
                                            onClick = { onOpenFolder(folder.path) },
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding),
        )
    }

    actionTarget?.let { target ->
        VideoItemActionsSheet(
            item = target,
            onDismiss = { actionTarget = null },
            onPlay = {
                actionTarget = null
                onPlayVideo(target, state.videos.ifEmpty { listOf(target) })
            },
            onPlayAsAudio = {
                actionTarget = null
                onPlayAsAudio(target)
                scope.launch { snackbarHostState.showSnackbar("Playing \"${target.title}\" as audio") }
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
            onRemoveFromContinueWatching = if (target.lastPositionMs > 0L) {
                {
                    viewModel.removeContinueWatching(target)
                    actionTarget = null
                    scope.launch { snackbarHostState.showSnackbar("Removed from Continue Watching") }
                }
            } else {
                null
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
                scope.launch { snackbarHostState.showSnackbar("Created \"$name\" and added item") }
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

/**
 * Folder drill-down screen displaying all videos within a selected [VideoFolder].
 */
@Composable
fun FolderDetailScreen(
    folderPath: String,
    viewModel: VideoLibraryViewModel,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    onNavigateBack: () -> Unit,
    onPlayVideo: (item: MediaItem, queue: List<MediaItem>) -> Unit,
    onPlayAsAudio: (item: MediaItem) -> Unit,
    onAddToQueue: (item: MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 96.dp,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val folder = remember(state.folders, folderPath) {
        state.folders.firstOrNull { it.path == folderPath }
    }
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
                        text = folder?.name ?: folderPath.substringAfterLast('/').ifBlank { "Folder" },
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (folder != null) {
                            "${folder.itemCount} videos • ${MediaFormatUtils.formatDuration(folder.totalDurationMs)} • ${MediaFormatUtils.formatFileSize(folder.totalSizeBytes)}"
                        } else {
                            folderPath
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (folder != null && folder.items.isNotEmpty()) {
                    TactileClayButton(
                        onClick = { onPlayVideo(folder.items.first(), folder.items) },
                        icon = Icons.Rounded.PlayArrow,
                        text = "Play All",
                        extrusionDepth = 3.5.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }

            if (folder == null || folder.items.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Folder,
                    title = "Folder is empty",
                    subtitle = "No playable video files were found inside this folder.",
                    actionLabel = "Go Back",
                    onAction = onNavigateBack,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = bottomContentPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = folder.items,
                        key = { _, item -> "folder_item_${item.uri}" },
                    ) { index, item ->
                        VideoListRow(
                            item = item,
                            isPlaying = isPlaying && currentPlayingUri == item.uri,
                            onClick = { onPlayVideo(item, folder.items) },
                            onFavoriteClick = { viewModel.toggleFavorite(item) },
                            onMoreClick = { actionTarget = item },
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
        VideoItemActionsSheet(
            item = target,
            onDismiss = { actionTarget = null },
            onPlay = {
                actionTarget = null
                onPlayVideo(target, folder?.items ?: listOf(target))
            },
            onPlayAsAudio = {
                actionTarget = null
                onPlayAsAudio(target)
                scope.launch { snackbarHostState.showSnackbar("Playing \"${target.title}\" as audio") }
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
                viewModel.toggleFavorite(target)
                actionTarget = null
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
                scope.launch { snackbarHostState.showSnackbar("Created \"$name\" and added item") }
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
private fun ContinueWatchingSection(
    items: List<MediaItem>,
    onPlay: (MediaItem) -> Unit,
    onMore: (MediaItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Continue Watching",
            count = items.size,
            icon = Icons.Rounded.History,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(items = items, key = { "cw_${it.uri}" }) { item ->
                ContinueWatchingCard(
                    item = item,
                    onClick = { onPlay(item) },
                    onMoreClick = { onMore(item) },
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
fun MediaPermissionRationaleCard(
    title: String,
    description: String,
    onGrantPermission: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenFile: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme

    TactileClayCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = scheme.primary.copy(alpha = 0.40f),
        extrusionDepth = 4.5.dp,
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ApertureCornerShapes.Thumbnail)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Local files never leave your device",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.primary,
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TactileClayButton(
                    onClick = onGrantPermission,
                    text = "Grant Access",
                    extrusionDepth = 3.5.dp,
                )
                if (onOpenFile != null) {
                    TactileClayButton(
                        onClick = onOpenFile,
                        text = "Open File",
                        icon = Icons.Rounded.FolderOpen,
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        extrusionDepth = 3.dp,
                    )
                }
            }
        }
    }
}

@Composable
fun VideoItemActionsSheet(
    item: MediaItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayAsAudio: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShowInfo: () -> Unit,
    onRemoveFromContinueWatching: (() -> Unit)? = null,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.resolutionBadge?.let { CodecBadge(label = it, style = CodecBadgeStyle.ACCENT) }
                    if (item.codecHint.isNotBlank()) {
                        CodecBadge(label = item.codecHint, style = CodecBadgeStyle.STANDARD)
                    }
                    if (item.durationMs > 0L) {
                        Text(
                            text = MediaFormatUtils.formatDuration(item.durationMs),
                            style = TabularMonoStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    if (item.sizeBytes > 0L) {
                        Text(
                            text = "• ${MediaFormatUtils.formatFileSize(item.sizeBytes)}",
                            style = TabularMonoStyle,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(
                color = extended.cardBorder,
                modifier = Modifier.padding(vertical = 6.dp),
            )

            ActionSheetRow(icon = Icons.Rounded.PlayArrow, label = "Play", onClick = onPlay)
            ActionSheetRow(icon = Icons.Rounded.Headphones, label = "Play as Audio", onClick = onPlayAsAudio)
            ActionSheetRow(icon = Icons.AutoMirrored.Rounded.QueueMusic, label = "Add to Queue", onClick = onAddToQueue)
            ActionSheetRow(icon = Icons.AutoMirrored.Rounded.PlaylistAdd, label = "Add to Playlist", onClick = onAddToPlaylist)
            ActionSheetRow(
                icon = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (item.isFavorite) "Remove from Favorites" else "Add to Favorites",
                onClick = onToggleFavorite,
            )
            ActionSheetRow(icon = Icons.Rounded.Info, label = "File & Codec Info", onClick = onShowInfo)
            if (onRemoveFromContinueWatching != null) {
                ActionSheetRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Remove from Continue Watching",
                    onClick = onRemoveFromContinueWatching,
                )
            }
        }
    }
}

@Composable
internal fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ApertureCornerShapes.Thumbnail)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
        )
    }
}

@Composable
fun AddToPlaylistDialog(
    itemTitle: String,
    playlists: List<PlaylistWithCount>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (PlaylistWithCount) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var newName by rememberSaveable { mutableStateOf("") }
    var creatingNew by rememberSaveable { mutableStateOf(playlists.isEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add to Playlist",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = itemTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (creatingNew) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ApertureCornerShapes.Thumbnail)
                                    .background(scheme.surfaceContainerHigh)
                                    .clickable { onSelectPlaylist(playlist) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${playlist.itemCount}",
                                    style = TabularMonoStyle,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ApertureCornerShapes.Thumbnail)
                                .clickable { creatingNew = true }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Create new playlist",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (creatingNew) {
                TextButton(
                    onClick = { onCreateAndAdd(newName) },
                    enabled = newName.isNotBlank(),
                ) {
                    Text("Create & Add")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun MediaFileInfoDialog(
    item: MediaItem,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = scheme.primary,
            )
        },
        title = {
            Text(
                text = "File & Codec Info",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Title", item.title)
                if (item.displayName != item.title) InfoRow("File Name", item.displayName)
                if (item.codecHint.isNotBlank()) InfoRow("Format / Codec", item.codecHint)
                if (item.mimeType.isNotBlank()) InfoRow("MIME Type", item.mimeType)
                if (item.width > 0 && item.height > 0) {
                    InfoRow("Resolution", "${item.width} × ${item.height} (${item.resolutionBadge.orEmpty()})")
                }
                if (item.durationMs > 0L) InfoRow("Duration", MediaFormatUtils.formatDuration(item.durationMs))
                if (item.sizeBytes > 0L) InfoRow("File Size", MediaFormatUtils.formatFileSize(item.sizeBytes))
                if (!item.artist.isNullOrBlank()) InfoRow("Artist", item.artist)
                if (!item.album.isNullOrBlank()) InfoRow("Album", item.album)
                if (item.folderPath.isNotBlank()) InfoRow("Folder", item.folderPath)
                InfoRow("Location", item.uri)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = TabularMonoStyle,
            color = scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
