package dev.solus.aperture.ui.navigation

import android.net.Uri

/**
 * Navigation routes for Aperture's 5 top-level tabs and detail/player sub-screens.
 */
sealed class ApertureDestination(val route: String) {

    // Top-level tabs (IDs match DefaultApertureNavItems)
    data object Video : ApertureDestination("video")
    data object Audio : ApertureDestination("audio")
    data object Browse : ApertureDestination("browse")
    data object Settings : ApertureDestination("settings")
    data object About : ApertureDestination("about")

    // Sub-screens
    data object ThemeStudio : ApertureDestination("theme_studio")
    data object Equalizer : ApertureDestination("equalizer")
    data object VideoPlayer : ApertureDestination("video_player")

    data object FolderDetail : ApertureDestination("folder_detail/{folderPath}") {
        const val ARG_FOLDER_PATH = "folderPath"
        fun createRoute(folderPath: String): String =
            "folder_detail/${Uri.encode(folderPath)}"
    }

    data object AlbumDetail : ApertureDestination("album_detail/{albumId}") {
        const val ARG_ALBUM_ID = "albumId"
        fun createRoute(albumId: Long): String = "album_detail/$albumId"
    }

    data object ArtistDetail : ApertureDestination("artist_detail/{artistName}") {
        const val ARG_ARTIST_NAME = "artistName"
        fun createRoute(artistName: String): String =
            "artist_detail/${Uri.encode(artistName)}"
    }

    data object PlaylistDetail : ApertureDestination("playlist_detail/{playlistId}") {
        const val ARG_PLAYLIST_ID = "playlistId"
        fun createRoute(playlistId: Long): String = "playlist_detail/$playlistId"
    }

    companion object {
        // Deferred: building this set here ran while the nested data objects were still
        // being initialized, and ART handed back a null instance (ExceptionInInitializerError).
        val topLevelRoutes: Set<String> by lazy {
            setOf(
                Video.route,
                Audio.route,
                Browse.route,
                Settings.route,
                About.route,
            )
        }
    }
}
