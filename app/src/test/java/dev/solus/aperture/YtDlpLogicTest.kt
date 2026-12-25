package dev.solus.aperture

import dev.solus.aperture.domain.model.YtDlpDownloadStatus
import dev.solus.aperture.domain.model.YtDlpFormatOption
import dev.solus.aperture.domain.model.YtDlpMediaInfo
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel
import dev.solus.aperture.domain.model.YtDlpUrlMatcher
import dev.solus.aperture.player.ytdlp.YtDlpManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpLogicTest {

    @Test
    fun qualityPresetAndUpdateChannelRoundTripWithSafeFallbacks() {
        assertEquals(8, YtDlpQualityPreset.entries.size)
        YtDlpQualityPreset.entries.forEach { preset ->
            assertEquals(preset, YtDlpQualityPreset.fromName(preset.name))
            assertTrue(preset.label.isNotBlank())
        }
        assertEquals(YtDlpQualityPreset.FHD_1080, YtDlpQualityPreset.fromName(null))
        assertEquals(YtDlpQualityPreset.FHD_1080, YtDlpQualityPreset.fromName("UNKNOWN"))
        assertTrue(YtDlpQualityPreset.AUDIO_ONLY.isAudioOnly)
        assertNull(YtDlpQualityPreset.BEST.maxHeight)
        assertEquals(2160, YtDlpQualityPreset.UHD_2160.maxHeight)
        assertEquals(1080, YtDlpQualityPreset.FHD_1080.maxHeight)

        YtDlpUpdateChannel.entries.forEach { ch ->
            assertEquals(ch, YtDlpUpdateChannel.fromName(ch.name))
        }
        assertEquals(YtDlpUpdateChannel.STABLE, YtDlpUpdateChannel.fromName(null))
        assertEquals(YtDlpUpdateChannel.STABLE, YtDlpUpdateChannel.fromName("INVALID"))
    }

    @Test
    fun downloadStatusFlagsAndMediaInfoDurationAreAccurate() {
        assertTrue(YtDlpDownloadStatus.QUEUED.isInProgress)
        assertTrue(YtDlpDownloadStatus.INITIALIZING.isInProgress)
        assertTrue(YtDlpDownloadStatus.DOWNLOADING.isInProgress)
        assertTrue(YtDlpDownloadStatus.MERGING.isInProgress)
        assertFalse(YtDlpDownloadStatus.DOWNLOADING.isTerminal)

        assertTrue(YtDlpDownloadStatus.COMPLETED.isTerminal)
        assertTrue(YtDlpDownloadStatus.FAILED.isTerminal)
        assertTrue(YtDlpDownloadStatus.CANCELED.isTerminal)
        assertFalse(YtDlpDownloadStatus.COMPLETED.isInProgress)

        val info = YtDlpMediaInfo(sourceUrl = "https://youtu.be/abc", title = "Test", durationSec = 125)
        assertEquals(125_000L, info.durationMs)
        val negativeDuration = YtDlpMediaInfo(sourceUrl = "https://youtu.be/abc", title = "Live", durationSec = -5)
        assertEquals(0L, negativeDuration.durationMs)
    }

    @Test
    fun urlMatcherDistinguishesWebMediaPagesFromDirectStreams() {
        // Known web media hosts -> true
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://music.youtube.com/watch?v=12345"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://vimeo.com/123456789"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://www.twitch.tv/videos/987654"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://soundcloud.com/artist/track"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://x.com/user/status/123456"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://www.reddit.com/r/videos/comments/abc/title/"))
        assertTrue(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://www.bilibili.com/video/BV1xx411c7mD"))

        // Direct media files & non-HTTP protocols -> false (LibVLC handles directly)
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://example.com/movie.mp4"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("https://youtube.com/direct_file.mkv"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("rtsp://192.168.1.5:554/stream"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("smb://192.168.1.10/Media/film.mkv"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("ftp://files.local/clip.mp4"))
        assertFalse(YtDlpUrlMatcher.isSupportedWebMediaUrl("not a url"))

        // Generic resolvable HTTP URLs for manual yt-dlp invocation
        assertTrue(YtDlpUrlMatcher.isResolvableHttpUrl("https://peertube.example.org/w/abc123"))
        assertFalse(YtDlpUrlMatcher.isResolvableHttpUrl("https://cdn.example.org/video.mp4"))
        assertFalse(YtDlpUrlMatcher.isResolvableHttpUrl("https://localhost/video"))
        assertFalse(YtDlpUrlMatcher.isResolvableHttpUrl("rtsp://camera.local/live"))
    }

    @Test
    fun urlMatcherExtractsFirstUrlAndNormalizesHosts() {
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            YtDlpUrlMatcher.extractFirstUrl("Check out this video: https://youtu.be/dQw4w9WgXcQ!"),
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123&t=42s",
            YtDlpUrlMatcher.extractFirstUrl("Watch (https://www.youtube.com/watch?v=abc123&t=42s)."),
        )
        assertNull(YtDlpUrlMatcher.extractFirstUrl("No link here at all"))
        assertNull(YtDlpUrlMatcher.extractFirstUrl(null))

        assertEquals("youtube.com", YtDlpUrlMatcher.extractHost("https://www.youtube.com/watch?v=123"))
        assertEquals("vimeo.com", YtDlpUrlMatcher.extractHost("https://vimeo.com:443/123"))
        assertEquals("192.168.1.2", YtDlpUrlMatcher.extractHost("http://user:pass@192.168.1.2:8080/live"))
        assertNull(YtDlpUrlMatcher.extractHost("not_a_url"))
    }

    @Test
    fun selectBestFormatHonorsResolutionCapsAudioOnlyAndMuxedPreference() {
        val formats = listOf(
            YtDlpFormatOption(
                formatId = "313",
                label = "4K (2160p) • WEBM",
                ext = "webm",
                height = 2160,
                fps = 60,
                streamUrl = "https://cdn/2160.webm",
                companionAudioUrl = "https://cdn/audio.m4a",
                isAdaptiveDash = true,
            ),
            YtDlpFormatOption(
                formatId = "137",
                label = "1080p • MP4",
                ext = "mp4",
                height = 1080,
                fps = 30,
                streamUrl = "https://cdn/1080_dash.mp4",
                companionAudioUrl = "https://cdn/audio.m4a",
                isAdaptiveDash = true,
            ),
            YtDlpFormatOption(
                formatId = "22",
                label = "720p • MP4",
                ext = "mp4",
                height = 720,
                fps = 30,
                streamUrl = "https://cdn/720_muxed.mp4",
                isAdaptiveDash = false,
            ),
            YtDlpFormatOption(
                formatId = "136",
                label = "720p • MP4",
                ext = "mp4",
                height = 720,
                fps = 60,
                streamUrl = "https://cdn/720_dash.mp4",
                companionAudioUrl = "https://cdn/audio.m4a",
                isAdaptiveDash = true,
            ),
            YtDlpFormatOption(
                formatId = "140",
                label = "Audio 128kbps • M4A",
                ext = "m4a",
                fileSizeBytes = 4_000_000L,
                streamUrl = "https://cdn/audio.m4a",
                isAudioOnly = true,
            ),
            YtDlpFormatOption(
                formatId = "251",
                label = "Audio 160kbps • WEBM",
                ext = "webm",
                fileSizeBytes = 5_000_000L,
                streamUrl = "https://cdn/audio.webm",
                isAudioOnly = true,
            ),
        )

        assertNull(YtDlpManager.selectBestFormat(emptyList(), YtDlpQualityPreset.BEST))

        val best = YtDlpManager.selectBestFormat(formats, YtDlpQualityPreset.BEST)
        assertNotNull(best)
        assertEquals("313", best?.formatId)

        val fhd = YtDlpManager.selectBestFormat(formats, YtDlpQualityPreset.FHD_1080)
        assertEquals("137", fhd?.formatId)

        // At 720p cap, prefers muxed ("22") over adaptive DASH ("136") at identical height
        val hd = YtDlpManager.selectBestFormat(formats, YtDlpQualityPreset.HD_720)
        assertEquals("22", hd?.formatId)

        // When all video formats exceed cap (360p), falls back to lowest available video format (720p)
        val sdFallback = YtDlpManager.selectBestFormat(formats, YtDlpQualityPreset.SD_360)
        assertEquals(720, sdFallback?.height)

        // Audio only selects largest bitrate/size audio stream
        val audio = YtDlpManager.selectBestFormat(formats, YtDlpQualityPreset.AUDIO_ONLY)
        assertEquals("251", audio?.formatId)
        assertTrue(audio?.isAudioOnly == true)
    }

    @Test
    fun formatSelectorAndFileNameSanitizationAreSafe() {
        assertEquals(
            "bestaudio[ext=m4a]/bestaudio/best",
            YtDlpManager.buildFormatSelector(YtDlpQualityPreset.FHD_1080, audioOnly = true),
        )
        assertEquals(
            "bestaudio[ext=m4a]/bestaudio/best",
            YtDlpManager.buildFormatSelector(YtDlpQualityPreset.AUDIO_ONLY, audioOnly = false),
        )
        assertTrue(
            YtDlpManager.buildFormatSelector(YtDlpQualityPreset.FHD_1080, audioOnly = false)
                .contains("height<=1080"),
        )
        assertFalse(
            YtDlpManager.buildFormatSelector(YtDlpQualityPreset.BEST, audioOnly = false)
                .contains("height<="),
        )

        val sanitized = YtDlpManager.sanitizeFileName("My/Video:Title*?")
        assertEquals("My_Video_Title_", sanitized)
        assertFalse(sanitized.any { it in """\/:*?"<>|""" })
        assertEquals("aperture_download", YtDlpManager.sanitizeFileName("...   "))
        assertTrue(YtDlpManager.sanitizeFileName("a".repeat(200)).length <= 90)
    }
}
