package dev.solus.aperture.domain.preferences

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.SortOrder
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.domain.model.VideoViewMode
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.apertureDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() },
    ),
)

class PreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.apertureDataStore)

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val DARK_MODE_OPTION = stringPreferencesKey("dark_mode_option")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val TACTILE_CLAY_ENABLED = booleanPreferencesKey("tactile_clay_enabled")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        val HARDWARE_ACCEL_MODE = stringPreferencesKey("hardware_accel_mode")
        val DEINTERLACE_MODE = stringPreferencesKey("deinterlace_mode")
        val DEFAULT_ASPECT_RATIO = stringPreferencesKey("default_aspect_ratio")
        val AUTO_PIP_ENABLED = booleanPreferencesKey("auto_pip_enabled")
        val AUTO_ROTATE_VIDEO = booleanPreferencesKey("auto_rotate_video")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
        val NETWORK_CACHING_MS = intPreferencesKey("network_caching_ms")

        val DOUBLE_TAP_SEEK_SECONDS = intPreferencesKey("double_tap_seek_seconds")
        val LONG_PRESS_2X_ENABLED = booleanPreferencesKey("long_press_2x_enabled")
        val GESTURE_BRIGHTNESS_ENABLED = booleanPreferencesKey("gesture_brightness_enabled")
        val GESTURE_VOLUME_ENABLED = booleanPreferencesKey("gesture_volume_enabled")
        val GESTURE_SEEK_ENABLED = booleanPreferencesKey("gesture_seek_enabled")

        val AUDIO_BOOST_ENABLED = booleanPreferencesKey("audio_boost_enabled")
        val PAUSE_ON_HEADSET_DISCONNECT = booleanPreferencesKey("pause_on_headset_disconnect")
        val RESUME_ON_HEADSET_CONNECT = booleanPreferencesKey("resume_on_headset_connect")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")

        val SUBTITLE_SIZE_SP = intPreferencesKey("subtitle_size_sp")
        val SUBTITLE_COLOR_ARGB = longPreferencesKey("subtitle_color_argb")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
        val PREFERRED_SUBTITLE_LANG = stringPreferencesKey("preferred_subtitle_lang")
        val PREFERRED_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")
        val AUTO_LOAD_EXTERNAL_SUBS = booleanPreferencesKey("auto_load_external_subs")

        val YT_DLP_PREFERRED_QUALITY = stringPreferencesKey("yt_dlp_preferred_quality")
        val YT_DLP_AUDIO_FORMAT = stringPreferencesKey("yt_dlp_audio_format")
        val YT_DLP_UPDATE_CHANNEL = stringPreferencesKey("yt_dlp_update_channel")
        val YT_DLP_AUTO_RESOLVE_STREAMS = booleanPreferencesKey("yt_dlp_auto_resolve_streams")

        val SAVE_HISTORY_ENABLED = booleanPreferencesKey("save_history_enabled")
        val RESUME_PLAYBACK_ENABLED = booleanPreferencesKey("resume_playback_enabled")
        val VIDEO_VIEW_MODE = stringPreferencesKey("video_view_mode")
        val VIDEO_SORT_ORDER = stringPreferencesKey("video_sort_order")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    suspend fun currentPreferences(): UserPreferences = preferencesFlow.first()

    // Appearance
    suspend fun setThemeId(themeId: ThemeId) = edit { it[Keys.THEME_ID] = themeId.name }
    suspend fun setDarkModeOption(option: DarkModeOption) = edit { it[Keys.DARK_MODE_OPTION] = option.name }
    suspend fun setAmoledBlack(enabled: Boolean) = edit { it[Keys.AMOLED_BLACK] = enabled }
    suspend fun setTactileClayEnabled(enabled: Boolean) = edit { it[Keys.TACTILE_CLAY_ENABLED] = enabled }
    suspend fun setReduceMotion(enabled: Boolean) = edit { it[Keys.REDUCE_MOTION] = enabled }
    suspend fun setHapticsEnabled(enabled: Boolean) = edit { it[Keys.HAPTICS_ENABLED] = enabled }

    // Video & Engine
    suspend fun setHardwareAccelMode(mode: HardwareAccelMode) = edit { it[Keys.HARDWARE_ACCEL_MODE] = mode.name }
    suspend fun setDeinterlaceMode(mode: DeinterlaceMode) = edit { it[Keys.DEINTERLACE_MODE] = mode.name }
    suspend fun setDefaultAspectRatio(mode: AspectRatioMode) = edit { it[Keys.DEFAULT_ASPECT_RATIO] = mode.name }
    suspend fun setAutoPipEnabled(enabled: Boolean) = edit { it[Keys.AUTO_PIP_ENABLED] = enabled }
    suspend fun setAutoRotateVideo(enabled: Boolean) = edit { it[Keys.AUTO_ROTATE_VIDEO] = enabled }
    suspend fun setDefaultPlaybackSpeed(speed: Float) =
        edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = MediaFormatUtils.clampPlaybackSpeed(speed) }
    suspend fun setNetworkCachingMs(cachingMs: Int) =
        edit { it[Keys.NETWORK_CACHING_MS] = cachingMs.coerceIn(100, 15_000) }

    // Gestures & Controls
    suspend fun setDoubleTapSeekSeconds(seconds: Int) =
        edit { it[Keys.DOUBLE_TAP_SEEK_SECONDS] = seconds.coerceIn(3, 60) }
    suspend fun setLongPress2xEnabled(enabled: Boolean) = edit { it[Keys.LONG_PRESS_2X_ENABLED] = enabled }
    suspend fun setGestureBrightnessEnabled(enabled: Boolean) = edit { it[Keys.GESTURE_BRIGHTNESS_ENABLED] = enabled }
    suspend fun setGestureVolumeEnabled(enabled: Boolean) = edit { it[Keys.GESTURE_VOLUME_ENABLED] = enabled }
    suspend fun setGestureSeekEnabled(enabled: Boolean) = edit { it[Keys.GESTURE_SEEK_ENABLED] = enabled }

    // Audio & Equalizer
    suspend fun setAudioBoostEnabled(enabled: Boolean) = edit { it[Keys.AUDIO_BOOST_ENABLED] = enabled }
    suspend fun setPauseOnHeadsetDisconnect(enabled: Boolean) = edit { it[Keys.PAUSE_ON_HEADSET_DISCONNECT] = enabled }
    suspend fun setResumeOnHeadsetConnect(enabled: Boolean) = edit { it[Keys.RESUME_ON_HEADSET_CONNECT] = enabled }
    suspend fun setEqEnabled(enabled: Boolean) = edit { it[Keys.EQ_ENABLED] = enabled }
    suspend fun setEqPresetIndex(index: Int) = edit { it[Keys.EQ_PRESET_INDEX] = index }
    suspend fun setEqPreampDb(preampDb: Float) = edit { it[Keys.EQ_PREAMP_DB] = preampDb.coerceIn(-20f, 20f) }
    suspend fun setEqBandLevels(bands: List<Float>) = edit {
        it[Keys.EQ_BAND_LEVELS] = serializeBands(bands)
    }

    suspend fun updateEq(
        enabled: Boolean? = null,
        presetIndex: Int? = null,
        preampDb: Float? = null,
        bandLevels: List<Float>? = null,
    ) = edit { prefs ->
        enabled?.let { prefs[Keys.EQ_ENABLED] = it }
        presetIndex?.let { prefs[Keys.EQ_PRESET_INDEX] = it }
        preampDb?.let { prefs[Keys.EQ_PREAMP_DB] = it.coerceIn(-20f, 20f) }
        bandLevels?.let { prefs[Keys.EQ_BAND_LEVELS] = serializeBands(it) }
    }

    // Subtitles
    suspend fun setSubtitleSizeSp(sizeSp: Int) = edit { it[Keys.SUBTITLE_SIZE_SP] = sizeSp.coerceIn(10, 48) }
    suspend fun setSubtitleColorArgb(colorArgb: Long) = edit { it[Keys.SUBTITLE_COLOR_ARGB] = colorArgb }
    suspend fun setSubtitleBgOpacity(opacity: Float) = edit { it[Keys.SUBTITLE_BG_OPACITY] = opacity.coerceIn(0f, 1f) }
    suspend fun setSubtitleBold(bold: Boolean) = edit { it[Keys.SUBTITLE_BOLD] = bold }
    suspend fun setPreferredSubtitleLang(lang: String) = edit { it[Keys.PREFERRED_SUBTITLE_LANG] = lang.trim() }
    suspend fun setPreferredAudioLang(lang: String) = edit { it[Keys.PREFERRED_AUDIO_LANG] = lang.trim() }
    suspend fun setAutoLoadExternalSubs(enabled: Boolean) = edit { it[Keys.AUTO_LOAD_EXTERNAL_SUBS] = enabled }

    // yt-dlp Web Media & Downloads
    suspend fun setYtDlpPreferredQuality(preset: YtDlpQualityPreset) =
        edit { it[Keys.YT_DLP_PREFERRED_QUALITY] = preset.name }
    suspend fun setYtDlpAudioFormat(format: String) {
        val clean = format.trim().lowercase()
        val safe = if (clean in UserPreferences.SUPPORTED_YT_DLP_AUDIO_FORMATS) clean else "m4a"
        edit { it[Keys.YT_DLP_AUDIO_FORMAT] = safe }
    }
    suspend fun setYtDlpUpdateChannel(channel: YtDlpUpdateChannel) =
        edit { it[Keys.YT_DLP_UPDATE_CHANNEL] = channel.name }
    suspend fun setYtDlpAutoResolveStreams(enabled: Boolean) =
        edit { it[Keys.YT_DLP_AUTO_RESOLVE_STREAMS] = enabled }

    // Library & History
    suspend fun setSaveHistoryEnabled(enabled: Boolean) = edit { it[Keys.SAVE_HISTORY_ENABLED] = enabled }
    suspend fun setResumePlaybackEnabled(enabled: Boolean) = edit { it[Keys.RESUME_PLAYBACK_ENABLED] = enabled }
    suspend fun setVideoViewMode(mode: VideoViewMode) = edit { it[Keys.VIDEO_VIEW_MODE] = mode.name }
    suspend fun setVideoSortOrder(order: SortOrder) = edit { it[Keys.VIDEO_SORT_ORDER] = order.name }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private fun mapPreferences(prefs: Preferences): UserPreferences {
        val defaults = UserPreferences()
        val rawAudioFmt = prefs[Keys.YT_DLP_AUDIO_FORMAT]?.trim()?.lowercase()
        val safeAudioFmt = if (rawAudioFmt in UserPreferences.SUPPORTED_YT_DLP_AUDIO_FORMATS) {
            rawAudioFmt!!
        } else {
            defaults.ytDlpAudioFormat
        }
        return UserPreferences(
            themeId = ThemeId.fromName(prefs[Keys.THEME_ID]),
            darkModeOption = DarkModeOption.fromName(prefs[Keys.DARK_MODE_OPTION]),
            amoledBlack = prefs[Keys.AMOLED_BLACK] ?: defaults.amoledBlack,
            tactileClayEnabled = prefs[Keys.TACTILE_CLAY_ENABLED] ?: defaults.tactileClayEnabled,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: defaults.reduceMotion,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: defaults.hapticsEnabled,

            hardwareAccelMode = HardwareAccelMode.fromName(prefs[Keys.HARDWARE_ACCEL_MODE]),
            deinterlaceMode = DeinterlaceMode.fromName(prefs[Keys.DEINTERLACE_MODE]),
            defaultAspectRatio = AspectRatioMode.fromName(prefs[Keys.DEFAULT_ASPECT_RATIO]),
            autoPipEnabled = prefs[Keys.AUTO_PIP_ENABLED] ?: defaults.autoPipEnabled,
            autoRotateVideo = prefs[Keys.AUTO_ROTATE_VIDEO] ?: defaults.autoRotateVideo,
            defaultPlaybackSpeed = MediaFormatUtils.clampPlaybackSpeed(
                prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: defaults.defaultPlaybackSpeed,
            ),
            networkCachingMs = prefs[Keys.NETWORK_CACHING_MS] ?: defaults.networkCachingMs,

            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK_SECONDS] ?: defaults.doubleTapSeekSeconds,
            longPress2xEnabled = prefs[Keys.LONG_PRESS_2X_ENABLED] ?: defaults.longPress2xEnabled,
            gestureBrightnessEnabled = prefs[Keys.GESTURE_BRIGHTNESS_ENABLED] ?: defaults.gestureBrightnessEnabled,
            gestureVolumeEnabled = prefs[Keys.GESTURE_VOLUME_ENABLED] ?: defaults.gestureVolumeEnabled,
            gestureSeekEnabled = prefs[Keys.GESTURE_SEEK_ENABLED] ?: defaults.gestureSeekEnabled,

            audioBoostEnabled = prefs[Keys.AUDIO_BOOST_ENABLED] ?: defaults.audioBoostEnabled,
            pauseOnHeadsetDisconnect = prefs[Keys.PAUSE_ON_HEADSET_DISCONNECT] ?: defaults.pauseOnHeadsetDisconnect,
            resumeOnHeadsetConnect = prefs[Keys.RESUME_ON_HEADSET_CONNECT] ?: defaults.resumeOnHeadsetConnect,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: defaults.eqEnabled,
            eqPresetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: defaults.eqPresetIndex,
            eqPreampDb = (prefs[Keys.EQ_PREAMP_DB] ?: defaults.eqPreampDb).coerceIn(-20f, 20f),
            eqBandLevels = deserializeBands(prefs[Keys.EQ_BAND_LEVELS]),

            subtitleSizeSp = prefs[Keys.SUBTITLE_SIZE_SP] ?: defaults.subtitleSizeSp,
            subtitleColorArgb = prefs[Keys.SUBTITLE_COLOR_ARGB] ?: defaults.subtitleColorArgb,
            subtitleBgOpacity = prefs[Keys.SUBTITLE_BG_OPACITY] ?: defaults.subtitleBgOpacity,
            subtitleBold = prefs[Keys.SUBTITLE_BOLD] ?: defaults.subtitleBold,
            preferredSubtitleLang = prefs[Keys.PREFERRED_SUBTITLE_LANG] ?: defaults.preferredSubtitleLang,
            preferredAudioLang = prefs[Keys.PREFERRED_AUDIO_LANG] ?: defaults.preferredAudioLang,
            autoLoadExternalSubs = prefs[Keys.AUTO_LOAD_EXTERNAL_SUBS] ?: defaults.autoLoadExternalSubs,

            ytDlpPreferredQuality = YtDlpQualityPreset.fromName(prefs[Keys.YT_DLP_PREFERRED_QUALITY]),
            ytDlpAudioFormat = safeAudioFmt,
            ytDlpUpdateChannel = YtDlpUpdateChannel.fromName(prefs[Keys.YT_DLP_UPDATE_CHANNEL]),
            ytDlpAutoResolveStreams = prefs[Keys.YT_DLP_AUTO_RESOLVE_STREAMS] ?: defaults.ytDlpAutoResolveStreams,

            saveHistoryEnabled = prefs[Keys.SAVE_HISTORY_ENABLED] ?: defaults.saveHistoryEnabled,
            resumePlaybackEnabled = prefs[Keys.RESUME_PLAYBACK_ENABLED] ?: defaults.resumePlaybackEnabled,
            videoViewMode = VideoViewMode.fromName(prefs[Keys.VIDEO_VIEW_MODE]),
            videoSortOrder = SortOrder.fromName(prefs[Keys.VIDEO_SORT_ORDER]),
        )
    }

    companion object {
        fun serializeBands(bands: List<Float>): String {
            val normalized = List(UserPreferences.EQ_BAND_COUNT) { idx ->
                (bands.getOrNull(idx) ?: 0f).coerceIn(-20f, 20f)
            }
            return normalized.joinToString(",")
        }

        fun deserializeBands(serialized: String?): List<Float> {
            if (serialized.isNullOrBlank()) return UserPreferences.DEFAULT_EQ_BANDS
            val parsed = serialized.split(",").mapNotNull { it.trim().toFloatOrNull() }
            return List(UserPreferences.EQ_BAND_COUNT) { idx ->
                (parsed.getOrNull(idx) ?: 0f).coerceIn(-20f, 20f)
            }
        }
    }
}
