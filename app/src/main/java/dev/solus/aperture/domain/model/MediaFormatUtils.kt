package dev.solus.aperture.domain.model

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.abs

/**
 * Pure Kotlin formatting, clamping, validation, and codec/format inference helpers.
 * Safe to invoke both on Android and in JVM unit tests without Android framework stubs.
 */
object MediaFormatUtils {

    const val MIN_PLAYBACK_SPEED = 0.25f
    const val MAX_PLAYBACK_SPEED = 4.0f
    const val MIN_VOLUME_PERCENT = 0
    const val MAX_NORMAL_VOLUME_PERCENT = 100
    const val MAX_BOOST_VOLUME_PERCENT = 200

    private val STREAM_SCHEMES = setOf(
        "http", "https", "rtsp", "rtmp", "rtmps", "mms", "mmsh",
        "smb", "ftp", "ftps", "sftp", "udp", "rtp", "dav", "davs",
    )

    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "opus", "ogg", "oga", "aac", "m4a", "wav",
        "alac", "ac3", "eac3", "dts", "wma", "ape", "wv", "dsf",
        "dff", "aiff", "aif", "amr", "mid", "midi", "mka",
    )

    private val VIDEO_EXTENSIONS = setOf(
        "mkv", "mp4", "m4v", "webm", "avi", "flv", "wmv", "mov",
        "ts", "m2ts", "mts", "vob", "mpg", "mpeg", "3gp", "3g2",
        "ogv", "rmvb", "rm", "asf", "divx", "f4v", "hevc", "h265",
    )

    private val STREAM_EXTENSIONS = setOf("m3u8", "m3u", "mpd", "pls", "xspf")

    fun clampPlaybackSpeed(speed: Float): Float =
        speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)

    fun clampVolumePercent(volume: Int, boostEnabled: Boolean = true): Int {
        val max = if (boostEnabled) MAX_BOOST_VOLUME_PERCENT else MAX_NORMAL_VOLUME_PERCENT
        return volume.coerceIn(MIN_VOLUME_PERCENT, max)
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatSignedDelta(deltaMs: Long): String {
        val prefix = if (deltaMs >= 0L) "+" else "-"
        return prefix + formatDuration(abs(deltaMs))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatPlaybackSpeed(speed: Float): String {
        val rounded = (clampPlaybackSpeed(speed) * 100).toInt() / 100f
        return if (rounded % 1f == 0f) {
            String.format(Locale.US, "%.1fx", rounded)
        } else if ((rounded * 10f) % 1f == 0f) {
            String.format(Locale.US, "%.1fx", rounded)
        } else {
            String.format(Locale.US, "%.2fx", rounded)
        }
    }

    fun resolutionLabel(width: Int, height: Int): String? {
        val maxDim = maxOf(width, height)
        val minDim = minOf(width, height)
        return when {
            maxDim <= 0 || minDim <= 0 -> null
            maxDim >= 7600 || minDim >= 4300 -> "8K"
            maxDim >= 3800 || minDim >= 2100 -> "4K"
            maxDim >= 2500 || minDim >= 1400 -> "1440p"
            maxDim >= 1900 || minDim >= 1060 -> "1080p"
            maxDim >= 1260 || minDim >= 700 -> "720p"
            maxDim >= 840 || minDim >= 460 -> "480p"
            else -> "${minDim}p"
        }
    }

    fun extractExtension(nameOrUri: String): String {
        val withoutQuery = nameOrUri.substringBefore('?').substringBefore('#')
        val lastSegment = withoutQuery.substringAfterLast('/')
        val dotIndex = lastSegment.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex == lastSegment.lastIndex) return ""
        return lastSegment.substring(dotIndex + 1).lowercase(Locale.US)
    }

    fun inferCodecHint(nameOrUri: String, mimeType: String = ""): String {
        val ext = extractExtension(nameOrUri)
        if (ext.isNotEmpty()) {
            val mapped = when (ext) {
                "mkv", "mka" -> "MKV"
                "mp4", "m4v" -> "MP4"
                "webm" -> "WEBM"
                "avi" -> "AVI"
                "flv", "f4v" -> "FLV"
                "wmv", "asf" -> "WMV"
                "mov" -> "MOV"
                "ts", "m2ts", "mts" -> "TS"
                "vob" -> "VOB"
                "rmvb", "rm" -> "RMVB"
                "ogv" -> "OGV"
                "3gp", "3g2" -> "3GP"
                "mpg", "mpeg" -> "MPEG"
                "flac" -> "FLAC"
                "opus" -> "OPUS"
                "alac" -> "ALAC"
                "mp3" -> "MP3"
                "aac", "m4a" -> "AAC"
                "ogg", "oga" -> "OGG"
                "wav" -> "WAV"
                "ac3" -> "AC3"
                "eac3" -> "EAC3"
                "dts" -> "DTS"
                "wma" -> "WMA"
                "ape" -> "APE"
                "wv" -> "WV"
                "dsf", "dff" -> "DSD"
                "m3u8", "m3u" -> "HLS"
                "mpd" -> "DASH"
                else -> ext.uppercase(Locale.US).take(5)
            }
            if (mapped.isNotEmpty()) return mapped
        }

        val lowerMime = mimeType.lowercase(Locale.US)
        when {
            "matroska" in lowerMime -> return "MKV"
            "webm" in lowerMime -> return "WEBM"
            "flac" in lowerMime -> return "FLAC"
            "opus" in lowerMime -> return "OPUS"
            "mpegurl" in lowerMime -> return "HLS"
            "dash+xml" in lowerMime -> return "DASH"
            "mp4" in lowerMime -> return "MP4"
            "mpeg" in lowerMime && lowerMime.startsWith("audio/") -> return "MP3"
            "aac" in lowerMime || "mp4a" in lowerMime -> return "AAC"
            "ogg" in lowerMime -> return "OGG"
            "wav" in lowerMime || "x-wav" in lowerMime -> return "WAV"
            "quicktime" in lowerMime -> return "MOV"
            "x-msvideo" in lowerMime || "avi" in lowerMime -> return "AVI"
            "mp2t" in lowerMime -> return "TS"
            "ac3" in lowerMime -> return "AC3"
            "dts" in lowerMime -> return "DTS"
        }

        val scheme = extractScheme(nameOrUri)
        if (scheme != null && scheme in STREAM_SCHEMES) {
            return when (scheme) {
                "rtsp" -> "RTSP"
                "rtmp", "rtmps" -> "RTMP"
                "smb" -> "SMB"
                "ftp", "ftps" -> "FTP"
                "sftp" -> "SFTP"
                "udp", "rtp" -> scheme.uppercase(Locale.US)
                else -> "STREAM"
            }
        }
        return "MEDIA"
    }

    fun inferMediaType(nameOrUri: String, mimeType: String = ""): MediaType {
        val lowerMime = mimeType.lowercase(Locale.US)
        if (lowerMime.startsWith("audio/")) return MediaType.AUDIO
        if (lowerMime.startsWith("video/")) return MediaType.VIDEO

        val ext = extractExtension(nameOrUri)
        if (ext in AUDIO_EXTENSIONS) return MediaType.AUDIO
        if (ext in VIDEO_EXTENSIONS) return MediaType.VIDEO
        if (ext in STREAM_EXTENSIONS) return MediaType.STREAM

        val scheme = extractScheme(nameOrUri)
        if (scheme != null && scheme in STREAM_SCHEMES) return MediaType.STREAM

        return MediaType.VIDEO
    }

    fun extractScheme(url: String): String? {
        val trimmed = url.trim()
        val idx = trimmed.indexOf("://")
        if (idx <= 0) return null
        return trimmed.substring(0, idx).lowercase(Locale.US)
    }

    fun isValidStreamUrl(url: String): Boolean {
        val trimmed = url.trim()
        val scheme = extractScheme(trimmed) ?: return false
        if (scheme !in STREAM_SCHEMES) return false
        val afterScheme = trimmed.substring(scheme.length + 3)
        if (afterScheme.isBlank() || afterScheme.contains(' ')) return false
        val hostPart = afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringAfterLast('@')
            .substringBefore(':')
        return hostPart.isNotBlank()
    }

    fun normalizeStreamUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if ("://" in trimmed) trimmed else "https://$trimmed"
    }

    fun extractTitleFromUri(uri: String): String {
        val withoutQuery = uri.substringBefore('?').substringBefore('#').trimEnd('/')
        val lastSegment = withoutQuery.substringAfterLast('/')
        if (lastSegment.isBlank()) return uri.trim()
        val decoded = runCatching {
            URLDecoder.decode(lastSegment, StandardCharsets.UTF_8.name())
        }.getOrDefault(lastSegment)
        val dotIndex = decoded.lastIndexOf('.')
        return if (dotIndex > 0 && dotIndex >= decoded.length - 6) {
            decoded.substring(0, dotIndex)
        } else {
            decoded
        }.ifBlank { uri.trim() }
    }
}
