package dev.solus.aperture.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.solus.aperture.AppContainer
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.player.ui.AudioPlayerSheet
import dev.solus.aperture.player.ui.MiniPlayerBar
import dev.solus.aperture.player.ui.VideoPlayerScreen
import dev.solus.aperture.theme.ApertureMotion
import dev.solus.aperture.theme.LocalReduceMotion
import dev.solus.aperture.ui.about.AboutScreen
import dev.solus.aperture.ui.audio.AlbumDetailScreen
import dev.solus.aperture.ui.audio.ArtistDetailScreen
import dev.solus.aperture.ui.audio.AudioLibraryScreen
import dev.solus.aperture.ui.audio.AudioLibraryViewModel
import dev.solus.aperture.ui.audio.PlaylistDetailScreen
import dev.solus.aperture.ui.browse.BrowseScreen
import dev.solus.aperture.ui.browse.BrowseViewModel
import dev.solus.aperture.ui.components.DefaultApertureNavItems
import dev.solus.aperture.ui.components.FloatingBottomBar
import dev.solus.aperture.ui.settings.EqualizerScreen
import dev.solus.aperture.ui.settings.SettingsScreen
import dev.solus.aperture.ui.settings.SettingsViewModel
import dev.solus.aperture.ui.settings.ThemeStudioScreen
import dev.solus.aperture.ui.video.FolderDetailScreen
import dev.solus.aperture.ui.video.VideoLibraryScreen
import dev.solus.aperture.ui.video.VideoLibraryViewModel
import kotlinx.coroutines.flow.SharedFlow

sealed interface ExternalPlaybackTarget {
    data object VideoPlayer : ExternalPlaybackTarget
    data object AudioSheet : ExternalPlaybackTarget
    data class BrowseYtDlpResolve(val url: String) : ExternalPlaybackTarget
}

/**
 * Root Navigation Shell for Aperture hosting the 5 main tabs (Video, Audio, Browse, Settings,
 * About), detail sub-screens, Theme Studio, Equalizer, floating bottom navigation bar, persistent
 * MiniPlayerBar, expandable AudioPlayerSheet, and fullscreen VideoPlayerScreen.
 */
@Composable
fun ApertureNavHost(
    container: AppContainer,
    hasMediaPermission: Boolean,
    isInPictureInPictureMode: Boolean,
    externalLaunchEvents: SharedFlow<ExternalPlaybackTarget>,
    onRequestMediaPermissions: () -> Unit,
    onRequestEnterPip: () -> Unit,
    onVideoPlayerActiveChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val reduceMotion = LocalReduceMotion.current

    val videoViewModel: VideoLibraryViewModel = viewModel(
        factory = VideoLibraryViewModel.factory(
            mediaRepository = container.mediaRepository,
            preferencesRepository = container.preferencesRepository,
        ),
    )
    val audioViewModel: AudioLibraryViewModel = viewModel(
        factory = AudioLibraryViewModel.factory(
            mediaRepository = container.mediaRepository,
        ),
    )
    val browseViewModel: BrowseViewModel = viewModel(
        factory = BrowseViewModel.factory(
            mediaRepository = container.mediaRepository,
            preferencesRepository = container.preferencesRepository,
            vlcDiscoverer = container.vlcDiscoverer,
            ytDlpManager = container.ytDlpManager,
        ),
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            preferencesRepository = container.preferencesRepository,
            mediaRepository = container.mediaRepository,
            ytDlpManager = container.ytDlpManager,
            clearThumbnailCacheAction = container::clearThumbnailCache,
        ),
    )

    val playerController = container.playerController
    val playerState by playerController.uiState.collectAsStateWithLifecycle()
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val ytDlpVersion by settingsViewModel.ytDlpVersion.collectAsStateWithLifecycle()

    var audioSheetExpanded by rememberSaveable { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ApertureDestination.Video.route

    val isVideoPlayerRoute = currentRoute == ApertureDestination.VideoPlayer.route
    val isTopLevelTab = currentRoute in ApertureDestination.topLevelRoutes

    LaunchedEffect(isVideoPlayerRoute) {
        onVideoPlayerActiveChanged(isVideoPlayerRoute)
    }

    LaunchedEffect(playerState.hasMedia) {
        if (!playerState.hasMedia) {
            audioSheetExpanded = false
        }
    }

    fun openVideoPlayer() {
        audioSheetExpanded = false
        if (currentRoute != ApertureDestination.VideoPlayer.route) {
            navController.navigate(ApertureDestination.VideoPlayer.route) {
                launchSingleTop = true
            }
        }
    }

    fun navigateToTopTab(route: String) {
        if (route != currentRoute) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Handle external ACTION_VIEW / ACTION_SEND launches from MainActivity
    LaunchedEffect(externalLaunchEvents) {
        externalLaunchEvents.collect { target ->
            when (target) {
                ExternalPlaybackTarget.VideoPlayer -> openVideoPlayer()
                ExternalPlaybackTarget.AudioSheet -> audioSheetExpanded = true
                is ExternalPlaybackTarget.BrowseYtDlpResolve -> {
                    audioSheetExpanded = false
                    navigateToTopTab(ApertureDestination.Browse.route)
                    browseViewModel.startExternalYtDlpResolve(target.url)
                }
            }
        }
    }

    val showBottomBar = isTopLevelTab && !isInPictureInPictureMode && !audioSheetExpanded
    val showMiniPlayer = playerState.hasMedia &&
        !isVideoPlayerRoute &&
        !audioSheetExpanded &&
        !isInPictureInPictureMode &&
        currentRoute != ApertureDestination.ThemeStudio.route &&
        currentRoute != ApertureDestination.Equalizer.route

    val bottomContentPadding = when {
        showBottomBar && showMiniPlayer -> 190.dp
        showBottomBar -> 116.dp
        showMiniPlayer -> 108.dp
        else -> 28.dp
    }

    val transitionDuration = if (reduceMotion) 0 else ApertureMotion.StandardTransitionMs

    Box(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ApertureDestination.Video.route,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(animationSpec = tween(transitionDuration)) },
            exitTransition = { fadeOut(animationSpec = tween(transitionDuration)) },
            popEnterTransition = { fadeIn(animationSpec = tween(transitionDuration)) },
            popExitTransition = { fadeOut(animationSpec = tween(transitionDuration)) },
        ) {
            // TAB 1: VIDEO
            composable(ApertureDestination.Video.route) {
                VideoLibraryScreen(
                    viewModel = videoViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    hasMediaPermission = hasMediaPermission,
                    onRequestPermission = onRequestMediaPermissions,
                    onPlayVideo = { item, queue ->
                        val startIdx = queue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                        playerController.playQueue(
                            items = queue.ifEmpty { listOf(item) },
                            startIndex = startIdx,
                            shuffle = false,
                            startAsAudioOnly = false,
                        )
                        openVideoPlayer()
                    },
                    onPlayAsAudio = { item ->
                        playerController.playItem(item, startAsAudioOnly = true)
                        audioSheetExpanded = true
                    },
                    onAddToQueue = playerController::enqueue,
                    onOpenFolder = { folderPath ->
                        navController.navigate(ApertureDestination.FolderDetail.createRoute(folderPath))
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // TAB 2: AUDIO
            composable(ApertureDestination.Audio.route) {
                AudioLibraryScreen(
                    viewModel = audioViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    hasMediaPermission = hasMediaPermission,
                    onRequestPermission = onRequestMediaPermissions,
                    onPlayTracks = { tracks, startIndex, shuffle ->
                        playerController.playQueue(
                            items = tracks,
                            startIndex = startIndex,
                            shuffle = shuffle,
                            startAsAudioOnly = true,
                        )
                        audioSheetExpanded = true
                    },
                    onAddToQueue = playerController::enqueue,
                    onOpenAlbum = { albumId ->
                        navController.navigate(ApertureDestination.AlbumDetail.createRoute(albumId))
                    },
                    onOpenArtist = { artistName ->
                        navController.navigate(ApertureDestination.ArtistDetail.createRoute(artistName))
                    },
                    onOpenPlaylist = { playlistId ->
                        navController.navigate(ApertureDestination.PlaylistDetail.createRoute(playlistId))
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // TAB 3: BROWSE (Direct Streams + yt-dlp + LAN + SMB + SAF + History)
            composable(ApertureDestination.Browse.route) {
                BrowseScreen(
                    viewModel = browseViewModel,
                    onPlayStreamUrl = { url, title ->
                        playerController.playStreamUrl(rawUrl = url, title = title)
                        openVideoPlayer()
                    },
                    onPlayYtDlpStream = { info, option, audioOnly ->
                        playerController.playYtDlpStream(
                            info = info,
                            option = option,
                            startAsAudioOnly = audioOnly,
                        )
                        if (audioOnly) {
                            audioSheetExpanded = true
                        } else {
                            openVideoPlayer()
                        }
                    },
                    onPlayMediaItem = { item, queue ->
                        val startIdx = queue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                        val isAudio = item.mediaType == MediaType.AUDIO
                        playerController.playQueue(
                            items = queue.ifEmpty { listOf(item) },
                            startIndex = startIdx,
                            shuffle = false,
                            startAsAudioOnly = isAudio,
                        )
                        if (isAudio) {
                            audioSheetExpanded = true
                        } else {
                            openVideoPlayer()
                        }
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // TAB 4: SETTINGS
            composable(ApertureDestination.Settings.route) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onOpenThemeStudio = {
                        navController.navigate(ApertureDestination.ThemeStudio.route)
                    },
                    onOpenEqualizer = {
                        navController.navigate(ApertureDestination.Equalizer.route)
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // TAB 5: ABOUT
            composable(ApertureDestination.About.route) {
                var crashLog by remember { mutableStateOf(container.readLastCrashLog()) }
                AboutScreen(
                    activeThemeId = preferences.themeId,
                    libVlcVersion = playerState.libVlcVersion.ifBlank { playerController.libVlcVersion },
                    onOpenThemeStudio = {
                        navController.navigate(ApertureDestination.ThemeStudio.route)
                    },
                    ytDlpVersion = ytDlpVersion,
                    lastCrashLog = crashLog,
                    onClearCrashLog = {
                        container.clearLastCrashLog()
                        crashLog = null
                    },
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // SUB-SCREEN: THEME STUDIO (owned by theme-ui)
            composable(ApertureDestination.ThemeStudio.route) {
                ThemeStudioScreen(
                    preferences = preferences,
                    onSelectTheme = settingsViewModel::setThemeId,
                    onSelectDarkMode = settingsViewModel::setDarkModeOption,
                    onToggleAmoledBlack = settingsViewModel::setAmoledBlack,
                    onToggleReduceMotion = settingsViewModel::setReduceMotion,
                    onToggleHaptics = settingsViewModel::setHapticsEnabled,
                    onNavigateBack = { navController.popBackStack() },
                    onToggleTactileClay = settingsViewModel::setTactileClayEnabled,
                )
            }

            // SUB-SCREEN: EQUALIZER
            composable(ApertureDestination.Equalizer.route) {
                EqualizerScreen(
                    playerController = playerController,
                    settingsViewModel = settingsViewModel,
                    onNavigateBack = { navController.popBackStack() },
                )
            }

            // SUB-SCREEN: VIDEO FOLDER DETAIL
            composable(
                route = ApertureDestination.FolderDetail.route,
                arguments = listOf(
                    navArgument(ApertureDestination.FolderDetail.ARG_FOLDER_PATH) {
                        type = NavType.StringType
                    },
                ),
            ) { entry ->
                val rawPath = entry.arguments?.getString(ApertureDestination.FolderDetail.ARG_FOLDER_PATH).orEmpty()
                val decodedPath = Uri.decode(rawPath)
                FolderDetailScreen(
                    folderPath = decodedPath,
                    viewModel = videoViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    onNavigateBack = { navController.popBackStack() },
                    onPlayVideo = { item, queue ->
                        val idx = queue.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                        playerController.playQueue(queue, startIndex = idx, startAsAudioOnly = false)
                        openVideoPlayer()
                    },
                    onPlayAsAudio = { item ->
                        playerController.playItem(item, startAsAudioOnly = true)
                        audioSheetExpanded = true
                    },
                    onAddToQueue = playerController::enqueue,
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // SUB-SCREEN: AUDIO ALBUM DETAIL
            composable(
                route = ApertureDestination.AlbumDetail.route,
                arguments = listOf(
                    navArgument(ApertureDestination.AlbumDetail.ARG_ALBUM_ID) {
                        type = NavType.LongType
                    },
                ),
            ) { entry ->
                val albumId = entry.arguments?.getLong(ApertureDestination.AlbumDetail.ARG_ALBUM_ID) ?: 0L
                AlbumDetailScreen(
                    albumId = albumId,
                    viewModel = audioViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    onNavigateBack = { navController.popBackStack() },
                    onPlayTracks = { tracks, startIdx, shuffle ->
                        playerController.playQueue(tracks, startIdx, shuffle, startAsAudioOnly = true)
                        audioSheetExpanded = true
                    },
                    onAddToQueue = playerController::enqueue,
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // SUB-SCREEN: AUDIO ARTIST DETAIL
            composable(
                route = ApertureDestination.ArtistDetail.route,
                arguments = listOf(
                    navArgument(ApertureDestination.ArtistDetail.ARG_ARTIST_NAME) {
                        type = NavType.StringType
                    },
                ),
            ) { entry ->
                val rawName = entry.arguments?.getString(ApertureDestination.ArtistDetail.ARG_ARTIST_NAME).orEmpty()
                ArtistDetailScreen(
                    artistName = Uri.decode(rawName),
                    viewModel = audioViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    onNavigateBack = { navController.popBackStack() },
                    onPlayTracks = { tracks, startIdx, shuffle ->
                        playerController.playQueue(tracks, startIdx, shuffle, startAsAudioOnly = true)
                        audioSheetExpanded = true
                    },
                    onAddToQueue = playerController::enqueue,
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // SUB-SCREEN: PLAYLIST DETAIL
            composable(
                route = ApertureDestination.PlaylistDetail.route,
                arguments = listOf(
                    navArgument(ApertureDestination.PlaylistDetail.ARG_PLAYLIST_ID) {
                        type = NavType.LongType
                    },
                ),
            ) { entry ->
                val playlistId = entry.arguments?.getLong(ApertureDestination.PlaylistDetail.ARG_PLAYLIST_ID) ?: 0L
                PlaylistDetailScreen(
                    playlistId = playlistId,
                    viewModel = audioViewModel,
                    currentPlayingUri = playerState.currentItem?.uri,
                    isPlaying = playerState.isPlaying,
                    onNavigateBack = { navController.popBackStack() },
                    onPlayTracks = { tracks, startIdx, shuffle ->
                        val startItem = tracks.getOrNull(startIdx)
                        val isVideo = startItem != null && startItem.mediaType != MediaType.AUDIO
                        playerController.playQueue(tracks, startIdx, shuffle, startAsAudioOnly = !isVideo)
                        if (isVideo) {
                            openVideoPlayer()
                        } else {
                            audioSheetExpanded = true
                        }
                    },
                    onAddToQueue = playerController::enqueue,
                    bottomContentPadding = bottomContentPadding,
                )
            }

            // FULLSCREEN VIDEO PLAYER
            composable(ApertureDestination.VideoPlayer.route) {
                VideoPlayerScreen(
                    playerController = playerController,
                    isInPictureInPictureMode = isInPictureInPictureMode,
                    onNavigateBack = {
                        if (!navController.popBackStack()) {
                            navController.navigate(ApertureDestination.Video.route) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onSwitchToAudioPlayer = {
                        playerController.setAudioOnlyMode(true)
                        navController.popBackStack()
                        audioSheetExpanded = true
                    },
                    onRequestEnterPip = onRequestEnterPip,
                )
            }
        }

        // Docked MiniPlayerBar + FloatingBottomBar Stack
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AnimatedVisibility(
                visible = showMiniPlayer,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            ) {
                val miniBarModifier = if (showBottomBar) {
                    Modifier.padding(bottom = 2.dp)
                } else {
                    Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp)
                }
                MiniPlayerBar(
                    uiState = playerState,
                    onExpand = {
                        val isVideo = playerState.currentItem?.mediaType != MediaType.AUDIO &&
                            !playerState.isAudioOnlyMode
                        if (isVideo) {
                            openVideoPlayer()
                        } else {
                            audioSheetExpanded = true
                        }
                    },
                    onTogglePlayPause = playerController::togglePlayPause,
                    onSkipNext = playerController::skipNext,
                    onSkipPrevious = playerController::skipPrevious,
                    onClose = playerController::stop,
                    modifier = miniBarModifier,
                )
            }

            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                FloatingBottomBar(
                    items = DefaultApertureNavItems,
                    selectedId = currentRoute,
                    onSelect = { item -> navigateToTopTab(item.id) },
                )
            }
        }

        // Expandable Fullscreen Audio Player Sheet Overlay
        AnimatedVisibility(
            visible = audioSheetExpanded && playerState.hasMedia && !isInPictureInPictureMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            AudioPlayerSheet(
                playerController = playerController,
                onDismiss = { audioSheetExpanded = false },
                onSwitchToVideo = {
                    playerController.setAudioOnlyMode(false)
                    openVideoPlayer()
                },
            )
        }
    }
}
