package dev.solus.aperture

import dev.solus.aperture.domain.model.ABLoopState
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaItem
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.NetworkProtocol
import dev.solus.aperture.domain.model.NetworkShare
import dev.solus.aperture.domain.model.PlayerUiState
import dev.solus.aperture.domain.model.RepeatMode
import dev.solus.aperture.domain.model.VideoViewMode
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.player.engine.LibVlcEngine
import dev.solus.aperture.player.engine.SleepTimerController
import dev.solus.aperture.player.engine.VlcEqualizerController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerLogicTest {

    // =========================================================================
    // 1. A-B Loop State Transitions & Bounds
    // =========================================================================

    @Test
    fun abLoopStateTransitionsAndBounds() {
        val empty = ABLoopState()
        assertFalse(empty.isActive)
        assertFalse(empty.shouldLoop(10_000L))

        // Negative A clamps to 0
        val negA = empty.withPointA(-500L)
        assertEquals(0L, negA.pointAMs)
        assertNull(negA.pointBMs)
        assertFalse(negA.isActive)

        // Setting A then valid B activates loop
        val withA = empty.withPointA(15_000L)
        assertEquals(15_000L, withA.pointAMs)
        assertFalse(withA.isActive)

        val active = withA.withPointB(45_000L)
        assertTrue(active.isActive)
        assertEquals(15_000L, active.pointAMs)
        assertEquals(45_000L, active.pointBMs)
        assertFalse(active.shouldLoop(14_999L))
        assertFalse(active.shouldLoop(44_999L))
        assertTrue(active.shouldLoop(45_000L))
        assertTrue(active.shouldLoop(50_000L))

        // Setting B before A swaps bounds so range stays valid
        val swapped = withA.withPointB(5_000L)
        assertTrue(swapped.isActive)
        assertEquals(5_000L, swapped.pointAMs)
        assertEquals(15_000L, swapped.pointBMs)
        assertTrue(swapped.shouldLoop(15_000L))

        // Setting B equal to A leaves state unchanged (does not activate zero-length loop)
        val sameAsA = withA.withPointB(15_000L)
        assertFalse(sameAsA.isActive)
        assertEquals(15_000L, sameAsA.pointAMs)
        assertNull(sameAsA.pointBMs)

        // Setting B when A is unset defaults A to 0
        val bOnly = empty.withPointB(20_000L)
        assertTrue(bOnly.isActive)
        assertEquals(0L, bOnly.pointAMs)
        assertEquals(20_000L, bOnly.pointBMs)

        // Setting B=0 when A is unset does not create an active zero-length loop
        val zeroB = empty.withPointB(0L)
        assertFalse(zeroB.isActive)

        // Moving A past existing B invalidates B until re-set
        val movedAPastB = active.withPointA(60_000L)
        assertFalse(movedAPastB.isActive)
        assertEquals(60_000L, movedAPastB.pointAMs)
        assertNull(movedAPastB.pointBMs)

        // Moving A while still before B retains B
        val movedABeforeB = active.withPointA(20_000L)
        assertTrue(movedABeforeB.isActive)
        assertEquals(20_000L, movedABeforeB.pointAMs)
        assertEquals(45_000L, movedABeforeB.pointBMs)

        // Clearing resets both points
        val cleared = active.cleared()
        assertFalse(cleared.isActive)
        assertNull(cleared.pointAMs)
        assertNull(cleared.pointBMs)
    }

    // =========================================================================
    // 2. Playback Speed & Volume Boost Clamping
    // =========================================================================

    @Test
    fun playbackSpeedClampingAndFormatting() {
        assertEquals(0.25f, MediaFormatUtils.clampPlaybackSpeed(-2.0f), 0.0001f)
        assertEquals(0.25f, MediaFormatUtils.clampPlaybackSpeed(0.0f), 0.0001f)
        assertEquals(0.25f, MediaFormatUtils.clampPlaybackSpeed(0.25f), 0.0001f)
        assertEquals(1.0f, MediaFormatUtils.clampPlaybackSpeed(1.0f), 0.0001f)
        assertEquals(2.5f, MediaFormatUtils.clampPlaybackSpeed(2.5f), 0.0001f)
        assertEquals(4.0f, MediaFormatUtils.clampPlaybackSpeed(4.0f), 0.0001f)
        assertEquals(4.0f, MediaFormatUtils.clampPlaybackSpeed(8.5f), 0.0001f)

        assertEquals("0.25x", MediaFormatUtils.formatPlaybackSpeed(0.1f))
        assertEquals("0.5x", MediaFormatUtils.formatPlaybackSpeed(0.5f))
        assertEquals("0.75x", MediaFormatUtils.formatPlaybackSpeed(0.75f))
        assertEquals("1.0x", MediaFormatUtils.formatPlaybackSpeed(1.0f))
        assertEquals("1.15x", MediaFormatUtils.formatPlaybackSpeed(1.15f))
        assertEquals("1.25x", MediaFormatUtils.formatPlaybackSpeed(1.25f))
        assertEquals("1.5x", MediaFormatUtils.formatPlaybackSpeed(1.5f))
        assertEquals("2.0x", MediaFormatUtils.formatPlaybackSpeed(2.0f))
        assertEquals("4.0x", MediaFormatUtils.formatPlaybackSpeed(10.0f))
    }

    @Test
    fun volumeBoostClampingRespectsBoostFlag() {
        // Boost enabled: 0..200%
        assertEquals(0, MediaFormatUtils.clampVolumePercent(-25, boostEnabled = true))
        assertEquals(0, MediaFormatUtils.clampVolumePercent(0, boostEnabled = true))
        assertEquals(100, MediaFormatUtils.clampVolumePercent(100, boostEnabled = true))
        assertEquals(150, MediaFormatUtils.clampVolumePercent(150, boostEnabled = true))
        assertEquals(200, MediaFormatUtils.clampVolumePercent(200, boostEnabled = true))
        assertEquals(200, MediaFormatUtils.clampVolumePercent(350, boostEnabled = true))

        // Boost disabled: 0..100%
        assertEquals(0, MediaFormatUtils.clampVolumePercent(-10, boostEnabled = false))
        assertEquals(75, MediaFormatUtils.clampVolumePercent(75, boostEnabled = false))
        assertEquals(100, MediaFormatUtils.clampVolumePercent(100, boostEnabled = false))
        assertEquals(100, MediaFormatUtils.clampVolumePercent(180, boostEnabled = false))
    }

    // =========================================================================
    // 3. Sleep Timer Countdown & End-of-Media Logic
    // =========================================================================

    @Test
    fun sleepTimerCountdownTicksAndExpiresCleanly() = runTest {
        var expiredCount = 0
        val controller = SleepTimerController(
            onTimerExpired = { expiredCount++ },
            scope = this,
            ownsScope = false,
            tickIntervalMs = 1_000L,
        )

        assertFalse(controller.state.value.isActive)

        controller.startDurationMs(3_000L)
        assertTrue(controller.state.value.isActive)
        assertFalse(controller.state.value.endOfMedia)
        assertEquals(3_000L, controller.state.value.remainingMs)
        assertEquals(1.0f, controller.state.value.progressFraction, 0.001f)

        // Advance 1 second -> 2s left
        advanceTimeBy(1_000L)
        runCurrent()
        assertTrue(controller.state.value.isActive)
        assertEquals(2_000L, controller.state.value.remainingMs)
        assertEquals(2f / 3f, controller.state.value.progressFraction, 0.01f)
        assertEquals(0, expiredCount)

        // Media completing during timed countdown does NOT trigger end-of-media stop
        assertFalse(controller.onMediaCompleted())
        assertEquals(0, expiredCount)

        // Advance remaining 2 seconds -> expires
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(1, expiredCount)
        assertFalse(controller.state.value.isActive)
        assertEquals(0L, controller.state.value.remainingMs)
    }

    @Test
    fun sleepTimerCancelAndMinutesClampingAndZeroDuration() = runTest {
        var expiredCount = 0
        val controller = SleepTimerController(
            onTimerExpired = { expiredCount++ },
            scope = this,
            ownsScope = false,
            tickIntervalMs = 1_000L,
        )

        // Zero / negative duration cancels cleanly without firing
        controller.startDurationMs(0L)
        assertFalse(controller.state.value.isActive)
        controller.startDurationMs(-5_000L)
        assertFalse(controller.state.value.isActive)

        // startMinutes clamps below 1 -> 1 min and above 720 -> 720 min
        controller.startMinutes(0)
        assertEquals(60_000L, controller.state.value.totalMs)
        controller.startMinutes(1_000)
        assertEquals(720 * 60_000L, controller.state.value.totalMs)

        // Canceling prevents expiration callback
        controller.startDurationMs(5_000L)
        advanceTimeBy(2_000L)
        runCurrent()
        controller.cancel()
        assertFalse(controller.state.value.isActive)
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(0, expiredCount)
    }

    @Test
    fun sleepTimerEndOfMediaModeInterceptsMediaCompletionOnlyOnce() = runTest {
        var expiredCount = 0
        val controller = SleepTimerController(
            onTimerExpired = { expiredCount++ },
            scope = this,
            ownsScope = false,
            tickIntervalMs = 1_000L,
        )

        // Inactive -> does not intercept
        assertFalse(controller.onMediaCompleted())

        controller.startEndOfMedia()
        assertTrue(controller.state.value.isActive)
        assertTrue(controller.state.value.endOfMedia)
        assertEquals(0f, controller.state.value.progressFraction, 0.001f)

        // Advancing time alone does not trigger end-of-media timer
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(0, expiredCount)
        assertTrue(controller.state.value.isActive)

        // Media finishes -> intercepts, pauses, and resets timer
        assertTrue(controller.onMediaCompleted())
        assertEquals(1, expiredCount)
        assertFalse(controller.state.value.isActive)
        assertFalse(controller.state.value.endOfMedia)

        // Subsequent completion does not re-trigger
        assertFalse(controller.onMediaCompleted())
        assertEquals(1, expiredCount)
    }

    // =========================================================================
    // 4. Time, Delta, Size, Resolution & Title Formatting
    // =========================================================================

    @Test
    fun timeAndDeltaAndFileSizeAndResolutionFormatting() {
        assertEquals("0:00", MediaFormatUtils.formatDuration(-1_000L))
        assertEquals("0:00", MediaFormatUtils.formatDuration(0L))
        assertEquals("0:09", MediaFormatUtils.formatDuration(9_500L))
        assertEquals("1:05", MediaFormatUtils.formatDuration(65_000L))
        assertEquals("59:59", MediaFormatUtils.formatDuration(3_599_000L))
        assertEquals("1:00:00", MediaFormatUtils.formatDuration(3_600_000L))
        assertEquals("2:05:09", MediaFormatUtils.formatDuration((2 * 3600 + 5 * 60 + 9) * 1000L))

        assertEquals("+0:00", MediaFormatUtils.formatSignedDelta(0L))
        assertEquals("+0:24", MediaFormatUtils.formatSignedDelta(24_000L))
        assertEquals("-0:15", MediaFormatUtils.formatSignedDelta(-15_000L))
        assertEquals("-1:02:03", MediaFormatUtils.formatSignedDelta(-(3600 + 123) * 1000L))

        assertEquals("0 B", MediaFormatUtils.formatFileSize(0L))
        assertEquals("512 B", MediaFormatUtils.formatFileSize(512L))
        assertEquals("2 KB", MediaFormatUtils.formatFileSize(2048L))
        assertEquals("1.5 MB", MediaFormatUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.50 GB", MediaFormatUtils.formatFileSize((2.5 * 1024 * 1024 * 1024).toLong()))

        assertNull(MediaFormatUtils.resolutionLabel(0, 0))
        assertNull(MediaFormatUtils.resolutionLabel(1920, 0))
        assertEquals("8K", MediaFormatUtils.resolutionLabel(7680, 4320))
        assertEquals("4K", MediaFormatUtils.resolutionLabel(3840, 2160))
        assertEquals("4K", MediaFormatUtils.resolutionLabel(2160, 3840)) // portrait 4K
        assertEquals("1440p", MediaFormatUtils.resolutionLabel(2560, 1440))
        assertEquals("1080p", MediaFormatUtils.resolutionLabel(1920, 1080))
        assertEquals("720p", MediaFormatUtils.resolutionLabel(1280, 720))
        assertEquals("480p", MediaFormatUtils.resolutionLabel(854, 480))
        assertEquals("360p", MediaFormatUtils.resolutionLabel(640, 360))

        assertEquals("Interstellar", MediaFormatUtils.extractTitleFromUri("https://cdn.example.com/movies/Interstellar.mkv?token=abc"))
        assertEquals("My Summer Movie", MediaFormatUtils.extractTitleFromUri("smb://nas/videos/My%20Summer%20Movie.mp4"))
    }

    // =========================================================================
    // 5. Stream URL Validation & Network Share URL Construction
    // =========================================================================

    @Test
    fun streamUrlValidationAndNormalization() {
        val validUrls = listOf(
            "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            "http://192.168.1.50:8080/live/stream.ts",
            "rtsp://cam.local:554/stream1",
            "rtmp://live.example.com/app/key",
            "smb://192.168.1.10/Movies",
            "ftp://files.example.org/pub/video.mkv",
            "sftp://user@nas.local:2222/media/film.mkv",
            "udp://@239.0.0.1:1234",
            "rtp://239.1.1.1:5004",
            "mms://radio.example.com/live",
        )
        validUrls.forEach { url ->
            assertTrue("Expected valid stream URL: $url", MediaFormatUtils.isValidStreamUrl(url))
        }

        val invalidUrls = listOf(
            "",
            "   ",
            "not-a-url",
            "https://",
            "https:///missing-host",
            "smb://",
            "https://example.com/has space.mp4",
            "file:///sdcard/Movies/test.mkv",
            "content://media/external/video/media/42",
            "javascript://alert(1)",
        )
        invalidUrls.forEach { url ->
            assertFalse("Expected invalid stream URL: $url", MediaFormatUtils.isValidStreamUrl(url))
        }

        assertEquals("", MediaFormatUtils.normalizeStreamUrl("   "))
        assertEquals("https://example.com/live.m3u8", MediaFormatUtils.normalizeStreamUrl("example.com/live.m3u8"))
        assertEquals("rtsp://10.0.0.2/cam", MediaFormatUtils.normalizeStreamUrl("  rtsp://10.0.0.2/cam  "))
    }

    @Test
    fun networkShareConstructsValidLibVlcUrlsAcrossProtocols() {
        // SMB with default port (445 omitted), auth with spaces & special chars, path without leading slash
        val smb = NetworkShare(
            name = "Home NAS",
            protocol = NetworkProtocol.SMB,
            host = "192.168.1.10",
            port = 445,
            path = "Movies/4K",
            username = "media user",
            password = "p@ss/word",
        )
        assertEquals("smb://media%20user:p%40ss%2Fword@192.168.1.10/Movies/4K", smb.toVlcUrl())

        // FTP with custom port and anonymous access
        val ftp = NetworkShare(
            name = "Archive FTP",
            protocol = NetworkProtocol.FTP,
            host = "ftp://files.local/",
            port = 2121,
            path = "/pub/series",
        )
        assertEquals("ftp://files.local:2121/pub/series", ftp.toVlcUrl())

        // SFTP with username only (no password) and default port (22 omitted)
        val sftp = NetworkShare(
            name = "Media Box",
            protocol = NetworkProtocol.SFTP,
            host = "10.0.0.5",
            port = 22,
            path = "/mnt/media",
            username = "solus",
        )
        assertEquals("sftp://solus@10.0.0.5/mnt/media", sftp.toVlcUrl())

        // RTSP camera with custom port
        val rtsp = NetworkShare(
            name = "Front Cam",
            protocol = NetworkProtocol.RTSP,
            host = "192.168.1.99",
            port = 8554,
            path = "h264/ch1",
        )
        assertEquals("rtsp://192.168.1.99:8554/h264/ch1", rtsp.toVlcUrl())

        // HTTP / WebDAV
        val http = NetworkShare(
            name = "Web Media",
            protocol = NetworkProtocol.HTTP,
            host = "media.lan",
            port = 8080,
            path = "",
        )
        assertEquals("http://media.lan:8080", http.toVlcUrl())

        val webdav = NetworkShare(
            name = "Nextcloud DAV",
            protocol = NetworkProtocol.WEBDAV,
            host = "cloud.lan",
            port = 80,
            path = "/remote.php/dav/files/solus",
        )
        assertEquals("http://cloud.lan/remote.php/dav/files/solus", webdav.toVlcUrl())
    }

    // =========================================================================
    // 6. Codec / Extension Hint & Media Type Parsing
    // =========================================================================

    @Test
    fun codecExtensionHintAndMediaTypeInferenceCoversUniversalVlcFormats() {
        assertEquals("mkv", MediaFormatUtils.extractExtension("/storage/emulated/0/Movies/Dune.2021.MKV"))
        assertEquals("m3u8", MediaFormatUtils.extractExtension("https://cdn.test/live/master.m3u8?hdnea=123#frag"))
        assertEquals("", MediaFormatUtils.extractExtension("https://cdn.test/live/stream"))

        // Video formats
        assertEquals("MKV", MediaFormatUtils.inferCodecHint("movie.mkv"))
        assertEquals("MP4", MediaFormatUtils.inferCodecHint("clip.mp4"))
        assertEquals("WEBM", MediaFormatUtils.inferCodecHint("vp9_sample.webm"))
        assertEquals("AVI", MediaFormatUtils.inferCodecHint("retro.avi"))
        assertEquals("FLV", MediaFormatUtils.inferCodecHint("flash.flv"))
        assertEquals("WMV", MediaFormatUtils.inferCodecHint("windows.wmv"))
        assertEquals("MOV", MediaFormatUtils.inferCodecHint("prores.mov"))
        assertEquals("TS", MediaFormatUtils.inferCodecHint("broadcast.m2ts"))
        assertEquals("VOB", MediaFormatUtils.inferCodecHint("VTS_01_1.VOB"))
        assertEquals("RMVB", MediaFormatUtils.inferCodecHint("classic.rmvb"))

        // Audio formats
        assertEquals("FLAC", MediaFormatUtils.inferCodecHint("track.flac"))
        assertEquals("OPUS", MediaFormatUtils.inferCodecHint("voice.opus"))
        assertEquals("ALAC", MediaFormatUtils.inferCodecHint("lossless.alac"))
        assertEquals("MP3", MediaFormatUtils.inferCodecHint("song.mp3"))
        assertEquals("AAC", MediaFormatUtils.inferCodecHint("podcast.m4a"))
        assertEquals("OGG", MediaFormatUtils.inferCodecHint("vorbis.ogg"))
        assertEquals("WAV", MediaFormatUtils.inferCodecHint("master.wav"))
        assertEquals("AC3", MediaFormatUtils.inferCodecHint("surround.ac3"))
        assertEquals("DTS", MediaFormatUtils.inferCodecHint("cinema.dts"))
        assertEquals("DSD", MediaFormatUtils.inferCodecHint("sacd.dsf"))

        // Adaptive & network streams
        assertEquals("HLS", MediaFormatUtils.inferCodecHint("https://stream.test/playlist.m3u8"))
        assertEquals("DASH", MediaFormatUtils.inferCodecHint("https://stream.test/manifest.mpd"))
        assertEquals("RTSP", MediaFormatUtils.inferCodecHint("rtsp://192.168.1.50/live"))
        assertEquals("SMB", MediaFormatUtils.inferCodecHint("smb://nas/share"))
        assertEquals("STREAM", MediaFormatUtils.inferCodecHint("https://radio.example.com/live"))

        // MIME fallback when content URI has no file extension
        assertEquals("MKV", MediaFormatUtils.inferCodecHint("content://media/external/video/media/99", "video/x-matroska"))
        assertEquals("FLAC", MediaFormatUtils.inferCodecHint("content://media/external/audio/media/42", "audio/flac"))
        assertEquals("OPUS", MediaFormatUtils.inferCodecHint("content://media/external/audio/media/43", "audio/opus"))

        // MediaType inference
        assertEquals(MediaType.VIDEO, MediaFormatUtils.inferMediaType("sample.mkv"))
        assertEquals(MediaType.AUDIO, MediaFormatUtils.inferMediaType("album.flac"))
        assertEquals(MediaType.AUDIO, MediaFormatUtils.inferMediaType("content://doc/1", "audio/mpeg"))
        assertEquals(MediaType.STREAM, MediaFormatUtils.inferMediaType("https://example.com/live.m3u8"))
        assertEquals(MediaType.STREAM, MediaFormatUtils.inferMediaType("rtsp://10.0.0.1/stream"))
    }

    // =========================================================================
    // 7. LibVLC Option Builder, EQ Helpers, Enums & PlayerUiState
    // =========================================================================

    @Test
    fun libVlcOptionsBuilderReflectsHardwareAccelDeinterlaceAndSubtitlePreferences() {
        val prefs = UserPreferences(
            hardwareAccelMode = HardwareAccelMode.DECODING_ONLY,
            deinterlaceMode = DeinterlaceMode.YADIF_2X,
            networkCachingMs = 2_500,
            subtitleSizeSp = 24,
            subtitleColorArgb = 0xFFFFFF00L,
            subtitleBgOpacity = 0.5f,
            subtitleBold = true,
            autoLoadExternalSubs = false,
            preferredAudioLang = "jpn",
            preferredSubtitleLang = "eng",
        )
        val options = LibVlcEngine.buildLibVlcOptions(prefs, debugLogging = true)

        assertTrue("--avcodec-hw=any" in options)
        assertTrue("--no-mediacodec-dr" in options)
        assertTrue("--deinterlace=1" in options)
        assertTrue("--deinterlace-mode=yadif2x" in options)
        assertTrue("--network-caching=2500" in options)
        assertTrue("--freetype-fontsize=24" in options)
        assertTrue("--freetype-color=${0x00FFFF00}" in options)
        assertTrue("--freetype-bold" in options)
        assertTrue("--no-sub-autodetect-file" in options)
        assertTrue("--audio-language=jpn" in options)
        assertTrue("--sub-language=eng" in options)
        assertTrue("-v" in options)

        val swOptions = LibVlcEngine.buildLibVlcOptions(
            UserPreferences(
                hardwareAccelMode = HardwareAccelMode.DISABLED,
                deinterlaceMode = DeinterlaceMode.OFF,
            ),
            debugLogging = false,
        )
        assertTrue("--avcodec-hw=none" in swOptions)
        assertTrue("--deinterlace=0" in swOptions)
        assertFalse("-v" in swOptions)
    }

    @Test
    fun eqBandSerializationFormattingAndEnumCyclingWorkCorrectly() {
        val serialized = PreferencesRepository.serializeBands(listOf(-25f, 0f, 3.5f, 30f))
        val parsed = PreferencesRepository.deserializeBands(serialized)
        assertEquals(UserPreferences.EQ_BAND_COUNT, parsed.size)
        assertEquals(-20f, parsed[0], 0.001f)
        assertEquals(0f, parsed[1], 0.001f)
        assertEquals(3.5f, parsed[2], 0.001f)
        assertEquals(20f, parsed[3], 0.001f)
        assertEquals(0f, parsed[9], 0.001f)

        assertEquals("60", VlcEqualizerController.formatFrequencyLabel(60f))
        assertEquals("1k", VlcEqualizerController.formatFrequencyLabel(1000f))
        assertEquals("3.5k", VlcEqualizerController.formatFrequencyLabel(3500f))
        assertEquals("+4.5", VlcEqualizerController.formatDbLabel(4.5f))
        assertEquals("-2.0", VlcEqualizerController.formatDbLabel(-2.0f))
        assertEquals("0.0", VlcEqualizerController.formatDbLabel(0.01f))

        assertEquals(10, AspectRatioMode.entries.size)
        assertEquals(AspectRatioMode.FIT_SCREEN, AspectRatioMode.BEST_FIT.next())
        assertEquals(AspectRatioMode.BEST_FIT, AspectRatioMode.ORIGINAL.next())
        assertEquals(RepeatMode.ALL, RepeatMode.OFF.next())
        assertEquals(RepeatMode.ONE, RepeatMode.ALL.next())
        assertEquals(RepeatMode.OFF, RepeatMode.ONE.next())
        assertEquals(VideoViewMode.LIST, VideoViewMode.GRID.next())
        assertEquals(VideoViewMode.FOLDERS, VideoViewMode.LIST.next())
        assertEquals(VideoViewMode.GRID, VideoViewMode.FOLDERS.next())

        val sampleA = MediaItem(uri = "file:///a.mkv", title = "A", durationMs = 100_000L, lastPositionMs = 25_000L)
        val sampleB = MediaItem(uri = "file:///b.mkv", title = "B", durationMs = 200_000L)
        assertEquals(0.25f, sampleA.progressFraction, 0.001f)
        assertEquals(75_000L, sampleA.remainingMs)

        val uiState = PlayerUiState(
            currentItem = sampleA,
            queue = listOf(sampleA, sampleB),
            currentIndex = 0,
            positionMs = 50_000L,
            durationMs = 100_000L,
            repeatMode = RepeatMode.OFF,
        )
        assertTrue(uiState.hasMedia)
        assertTrue(uiState.hasNext)
        assertFalse(uiState.hasPrevious)
        assertEquals(0.5f, uiState.progressFraction, 0.001f)

        val lastItemRepeatAll = uiState.copy(currentIndex = 1, repeatMode = RepeatMode.ALL)
        assertTrue(lastItemRepeatAll.hasNext)
        assertTrue(lastItemRepeatAll.hasPrevious)
    }
}
