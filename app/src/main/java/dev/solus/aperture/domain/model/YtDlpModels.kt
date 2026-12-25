package dev.solus.aperture.domain.model

import java.util.Locale

enum class YtDlpQualityPreset(
    val label: String,
    val maxHeight: Int?,
    val isAudioOnly: Boolean = false,
) {
    BEST("Best Available", null, false),
    UHD_2160("4K (2160p)", 2160, false),
    QHD_1440("1440p", 1440, false),
    FHD_1080("1080p", 1080, false),
    HD_720("720p", 720, false),
    SD_480("480p", 480, false),
    SD_360("360p", 360, false),
    AUDIO_ONLY("Audio Only", null, true);

    companion object {
        fun fromName(name: String?): YtDlpQualityPreset =
            entries.firstOrNull { it.name == name } ?: FHD_1080
    }
}

enum class YtDlpUpdateChannel(val label: String) {
    STABLE("Stable"),
    NIGHTLY("Nightly");

    companion object {
        fun fromName(name: String?): YtDlpUpdateChannel =
            entries.firstOrNull { it.name == name } ?: STABLE
    }
}

data class YtDlpFormatOption(
    val formatId: String,
    val label: String,
    val ext: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val vcodec: String = "",
    val acodec: String = "",
    val fileSizeBytes: Long = 0L,
    val streamUrl: String = "",
    val companionAudioUrl: String? = null,
    val httpHeaders: Map<String, String> = emptyMap(),
    val isAudioOnly: Boolean = false,
    val isAdaptiveDash: Boolean = false,
)

data class YtDlpMediaInfo(
    val sourceUrl: String,
    val id: String = "",
    val title: String,
    val uploader: String = "",
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val extractor: String = "",
    val description: String = "",
    val formats: List<YtDlpFormatOption> = emptyList(),
    val subtitleUrls: Map<String, String> = emptyMap(),
) {
    val durationMs: Long
        get() = durationSec.coerceAtLeast(0).toLong() * 1000L
}

enum class YtDlpDownloadStatus(val label: String) {
    QUEUED("Queued"),
    INITIALIZING("Preparing"),
    DOWNLOADING("Downloading"),
    MERGING("Merging"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELED("Canceled");

    val isTerminal: Boolean
        get() = this == COMPLETED || this == FAILED || this == CANCELED

    val isInProgress: Boolean
        get() = this == QUEUED || this == INITIALIZING || this == DOWNLOADING || this == MERGING
}

data class YtDlpDownloadTask(
    val id: String,
    val sourceUrl: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val qualityLabel: String = YtDlpQualityPreset.FHD_1080.label,
    val isAudioOnly: Boolean = false,
    val progressPercent: Float = 0f,
    val etaSeconds: Long = -1L,
    val statusLine: String = "",
    val status: YtDlpDownloadStatus = YtDlpDownloadStatus.QUEUED,
    val outputPath: String? = null,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class YtDlpInitState {
    IDLE,
    INITIALIZING,
    READY,
    ERROR,
}

/**
 * Pure Kotlin URL matching and extraction helpers for yt-dlp supported web media pages.
 * Distinguishes direct media stream URLs (which LibVLC plays immediately) from web page URLs
 * (YouTube, Vimeo, Twitch, TikTok, SoundCloud, Reddit, Bilibili, etc.) that yt-dlp resolves.
 */
object YtDlpUrlMatcher {

    private val URL_REGEX = Regex("""https?://[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "m4v", "mkv", "webm", "avi", "mov", "flv", "wmv", "ts", "m2ts",
        "m3u8", "m3u", "mpd", "pls", "xspf",
        "mp3", "flac", "opus", "ogg", "oga", "aac", "m4a", "wav", "ac3", "dts", "alac",
    )

    private val DIRECT_PROTOCOL_SCHEMES = setOf(
        "rtsp", "rtmp", "rtmps", "mms", "mmsh", "smb", "ftp", "ftps", "sftp", "udp", "rtp",
    )

    private val KNOWN_WEB_MEDIA_HOSTS = setOf(
        "youtube.com",
        "youtu.be",
        "music.youtube.com",
        "vimeo.com",
        "player.vimeo.com",
        "twitch.tv",
        "clips.twitch.tv",
        "dailymotion.com",
        "dai.ly",
        "soundcloud.com",
        "bandcamp.com",
        "tiktok.com",
        "vm.tiktok.com",
        "twitter.com",
        "x.com",
        "instagram.com",
        "facebook.com",
        "fb.watch",
        "reddit.com",
        "v.redd.it",
        "bilibili.com",
        "b23.tv",
        "rumble.com",
        "odysee.com",
        "nebula.tv",
        "ted.com",
        "archive.org",
        "peertube.tv",
        "kick.com",
        "nicovideo.jp",
        "mixcloud.com",
        "streamable.com",
        "loom.com",
        "ted.com",
        "crunchyroll.com",
        "arte.tv",
    )

    /**
     * Returns true when [url] is an HTTP(S) web page URL that should be resolved via yt-dlp
     * rather than opened directly as a raw media file/stream in LibVLC.
     */
    fun isSupportedWebMediaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val scheme = MediaFormatUtils.extractScheme(trimmed) ?: return false
        if (scheme in DIRECT_PROTOCOL_SCHEMES) return false
        if (scheme != "http" && scheme != "https") return false

        val ext = MediaFormatUtils.extractExtension(trimmed)
        if (ext in DIRECT_MEDIA_EXTENSIONS) return false

        val host = extractHost(trimmed) ?: return false
        return KNOWN_WEB_MEDIA_HOSTS.any { known ->
            host == known || host.endsWith(".$known")
        }
    }

    /**
     * Returns true when [url] is any valid HTTP(S) URL that is not an obvious direct media file,
     * allowing users to manually invoke yt-dlp on any of the 1,000+ extractors yt-dlp supports.
     */
    fun isResolvableHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        val scheme = MediaFormatUtils.extractScheme(trimmed) ?: return false
        if (scheme != "http" && scheme != "https") return false
        val host = extractHost(trimmed) ?: return false
        if ('.' !in host) return false
        val ext = MediaFormatUtils.extractExtension(trimmed)
        return ext !in DIRECT_MEDIA_EXTENSIONS
    }

    /**
     * Extracts the first HTTP(S) URL from arbitrary shared text (e.g., Android `ACTION_SEND` share payloads
     * like `"Check out this video https://youtu.be/dQw4w9WgXcQ!"`).
     */
    fun extractFirstUrl(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val match = URL_REGEX.find(sharedText) ?: return null
        return match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '>', '\'', '"')
    }

    fun extractHost(url: String): String? {
        val trimmed = url.trim()
        val schemeIdx = trimmed.indexOf("://")
        if (schemeIdx < 0) return null
        val afterScheme = trimmed.substring(schemeIdx + 3)
        val authority = afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('@')
        val host = if (authority.startsWith("[")) {
            authority.substringAfter('[').substringBefore(']')
        } else {
            authority.substringBefore(':')
        }
        return host.lowercase(Locale.US).removePrefix("www.").takeIf { it.isNotBlank() }
    }
}
