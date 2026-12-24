package dev.solus.aperture.domain.model

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class MediaType {
    VIDEO,
    AUDIO,
    STREAM;

    companion object {
        fun fromName(name: String?): MediaType =
            entries.firstOrNull { it.name == name } ?: VIDEO
    }
}

data class MediaItem(
    val id: Long = 0L,
    val uri: String,
    val title: String,
    val displayName: String = title,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val folderName: String = "",
    val folderPath: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val codecHint: String = "",
    val artworkUri: String? = null,
    val mediaType: MediaType = MediaType.VIDEO,
    val lastPositionMs: Long = 0L,
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val remainingMs: Long
        get() = (durationMs - lastPositionMs).coerceAtLeast(0L)

    val resolutionBadge: String?
        get() = MediaFormatUtils.resolutionLabel(width, height)
}

data class VideoFolder(
    val name: String,
    val path: String,
    val itemCount: Int,
    val totalDurationMs: Long,
    val totalSizeBytes: Long,
    val thumbnailUri: String? = null,
    val items: List<MediaItem> = emptyList(),
)

data class AudioAlbum(
    val id: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val artworkUri: String? = null,
    val items: List<MediaItem> = emptyList(),
)

data class AudioArtist(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val artworkUri: String? = null,
    val items: List<MediaItem> = emptyList(),
)

data class AudioGenre(
    val name: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val items: List<MediaItem> = emptyList(),
)

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val artworkUri: String? = null,
)

data class MediaBookmark(
    val id: Long = 0L,
    val mediaUri: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class NetworkShare(
    val id: Long = 0L,
    val name: String,
    val protocol: NetworkProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val path: String = "",
    val username: String = "",
    val password: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    /**
     * Constructs a LibVLC-compatible network URL (e.g. `smb://user:pass@192.168.1.10/Movies`).
     */
    fun toVlcUrl(): String {
        val cleanHost = host.trim()
            .removePrefix("${protocol.scheme}://")
            .trimEnd('/')
        val authPart = buildString {
            if (username.isNotBlank()) {
                append(encodeComponent(username))
                if (password.isNotEmpty()) {
                    append(':')
                    append(encodeComponent(password))
                }
                append('@')
            }
        }
        val portPart = if (port > 0 && port != protocol.defaultPort) ":$port" else ""
        val cleanPath = path.trim().let { p ->
            when {
                p.isEmpty() -> ""
                p.startsWith("/") -> p
                else -> "/$p"
            }
        }
        return "${protocol.scheme}://$authPart$cleanHost$portPart$cleanPath"
    }

    private fun encodeComponent(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}

data class StreamEntry(
    val id: Long = 0L,
    val url: String,
    val title: String,
    val lastPlayedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
)

data class CustomEqPreset(
    val id: Long = 0L,
    val name: String,
    val preampDb: Float = 0f,
    val bandLevels: List<Float> = List(10) { 0f },
)

data class TrackInfo(
    val id: Int,
    val name: String,
    val language: String? = null,
    val codec: String? = null,
    val isSelected: Boolean = false,
)

data class ChapterInfo(
    val index: Int,
    val name: String,
    val startTimeMs: Long,
    val durationMs: Long,
)

data class TitleInfo(
    val index: Int,
    val name: String,
    val durationMs: Long,
)

data class MediaCodecMetadata(
    val containerFormat: String = "",
    val uri: String = "",
    val videoCodec: String = "",
    val videoProfile: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val videoBitrateKbps: Int = 0,
    val audioCodec: String = "",
    val audioChannels: Int = 0,
    val audioSampleRateHz: Int = 0,
    val audioBitrateKbps: Int = 0,
    val subtitleCount: Int = 0,
    val isHardwareAccelerated: Boolean = false,
    val libVlcVersion: String = "",
)

data class ABLoopState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null,
) {
    val isActive: Boolean
        get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs

    fun withPointA(positionMs: Long): ABLoopState {
        val clampedA = positionMs.coerceAtLeast(0L)
        val validB = pointBMs?.takeIf { it > clampedA }
        return ABLoopState(pointAMs = clampedA, pointBMs = validB)
    }

    fun withPointB(positionMs: Long): ABLoopState {
        val clampedB = positionMs.coerceAtLeast(0L)
        val currentA = pointAMs ?: return ABLoopState(pointAMs = 0L, pointBMs = clampedB.takeIf { it > 0L })
        return if (clampedB > currentA) {
            copy(pointBMs = clampedB)
        } else if (clampedB < currentA) {
            // Swap if B is set before A so the range remains valid
            ABLoopState(pointAMs = clampedB, pointBMs = currentA)
        } else {
            this
        }
    }

    fun shouldLoop(currentPositionMs: Long): Boolean =
        isActive && currentPositionMs >= (pointBMs ?: Long.MAX_VALUE)

    fun cleared(): ABLoopState = ABLoopState()
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val totalMs: Long = 0L,
    val endOfMedia: Boolean = false,
) {
    val progressFraction: Float
        get() = if (totalMs > 0L && isActive && !endOfMedia) {
            (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class PlayerUiState(
    val currentItem: MediaItem? = null,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val bufferingPercent: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val volumePercent: Int = 100,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val audioTracks: List<TrackInfo> = emptyList(),
    val selectedAudioTrackId: Int = -1,
    val subtitleTracks: List<TrackInfo> = emptyList(),
    val selectedSubtitleTrackId: Int = -1,
    val videoTracks: List<TrackInfo> = emptyList(),
    val selectedVideoTrackId: Int = -1,
    val chapters: List<ChapterInfo> = emptyList(),
    val currentChapterIndex: Int = -1,
    val titles: List<TitleInfo> = emptyList(),
    val currentTitleIndex: Int = -1,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.BEST_FIT,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val abLoopState: ABLoopState = ABLoopState(),
    val sleepTimerState: SleepTimerState = SleepTimerState(),
    val isAudioOnlyMode: Boolean = false,
    val isCurrentFavorite: Boolean = false,
    val codecMetadata: MediaCodecMetadata = MediaCodecMetadata(),
    val errorMessage: String? = null,
    val libVlcVersion: String = "",
) {
    val hasMedia: Boolean
        get() = currentItem != null

    val hasNext: Boolean
        get() = queue.isNotEmpty() && (currentIndex < queue.lastIndex || repeatMode == RepeatMode.ALL || shuffleEnabled)

    val hasPrevious: Boolean
        get() = queue.isNotEmpty() && (currentIndex > 0 || repeatMode == RepeatMode.ALL)

    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
