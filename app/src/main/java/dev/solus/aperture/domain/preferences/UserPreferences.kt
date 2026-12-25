package dev.solus.aperture.domain.preferences

import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.domain.model.VideoViewMode
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel

data class UserPreferences(
    // Appearance & Theme
    val themeId: ThemeId = ThemeId.MATERIAL_YOU,
    val darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    val amoledBlack: Boolean = false,
    val tactileClayEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,

    // Video & LibVLC Engine
    val hardwareAccelMode: HardwareAccelMode = HardwareAccelMode.AUTO,
    val deinterlaceMode: DeinterlaceMode = DeinterlaceMode.AUTO,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.BEST_FIT,
    val autoPipEnabled: Boolean = true,
    val autoRotateVideo: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val networkCachingMs: Int = 1500,

    // Gestures & Controls
    val doubleTapSeekSeconds: Int = 10,
    val longPress2xEnabled: Boolean = true,
    val gestureBrightnessEnabled: Boolean = true,
    val gestureVolumeEnabled: Boolean = true,
    val gestureSeekEnabled: Boolean = true,

    // Audio & Equalizer
    val audioBoostEnabled: Boolean = true,
    val pauseOnHeadsetDisconnect: Boolean = true,
    val resumeOnHeadsetConnect: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = 0,
    val eqPreampDb: Float = 0f,
    val eqBandLevels: List<Float> = DEFAULT_EQ_BANDS,

    // Subtitles
    val subtitleSizeSp: Int = 18,
    val subtitleColorArgb: Long = 0xFFFFFFFFL,
    val subtitleBgOpacity: Float = 0.55f,
    val subtitleBold: Boolean = false,
    val preferredSubtitleLang: String = "",
    val preferredAudioLang: String = "",
    val autoLoadExternalSubs: Boolean = true,

    // yt-dlp Web Media & Downloads
    val ytDlpPreferredQuality: YtDlpQualityPreset = YtDlpQualityPreset.FHD_1080,
    val ytDlpAudioFormat: String = "m4a",
    val ytDlpUpdateChannel: YtDlpUpdateChannel = YtDlpUpdateChannel.STABLE,
    val ytDlpAutoResolveStreams: Boolean = true,

    // Library & History
    val saveHistoryEnabled: Boolean = true,
    val resumePlaybackEnabled: Boolean = true,
    val videoViewMode: VideoViewMode = VideoViewMode.GRID,
    val videoSortOrder: SortOrder = SortOrder.DATE_DESC,
) {
    val subtitleColorInt: Int
        get() = subtitleColorArgb.toInt()

    companion object {
        const val EQ_BAND_COUNT = 10
        val DEFAULT_EQ_BANDS: List<Float> = List(EQ_BAND_COUNT) { 0f }
        val SUPPORTED_YT_DLP_AUDIO_FORMATS: List<String> = listOf("m4a", "mp3", "opus")
    }
}
