package dev.solus.aperture.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.AspectRatioMode
import dev.solus.aperture.domain.model.DarkModeOption
import dev.solus.aperture.domain.model.DeinterlaceMode
import dev.solus.aperture.domain.model.HardwareAccelMode
import dev.solus.aperture.domain.model.ThemeId
import dev.solus.aperture.domain.model.YtDlpInitState
import dev.solus.aperture.domain.model.YtDlpQualityPreset
import dev.solus.aperture.domain.model.YtDlpUpdateChannel
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.player.ytdlp.YtDlpManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    private val ytDlpManager: YtDlpManager,
    private val clearThumbnailCacheAction: suspend () -> Unit,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences(),
        )

    val ytDlpInitState: StateFlow<YtDlpInitState> = ytDlpManager.initState
    val ytDlpVersion: StateFlow<String?> = ytDlpManager.ytDlpVersion
    val ytDlpUpdateStatus: StateFlow<String?> = ytDlpManager.updateStatus
    val isUpdatingYtDlp: StateFlow<Boolean> = ytDlpManager.isUpdating

    // Appearance
    fun setThemeId(themeId: ThemeId) = launch { preferencesRepository.setThemeId(themeId) }
    fun setDarkModeOption(option: DarkModeOption) = launch { preferencesRepository.setDarkModeOption(option) }
    fun setAmoledBlack(enabled: Boolean) = launch { preferencesRepository.setAmoledBlack(enabled) }
    fun setTactileClayEnabled(enabled: Boolean) = launch { preferencesRepository.setTactileClayEnabled(enabled) }
    fun setReduceMotion(enabled: Boolean) = launch { preferencesRepository.setReduceMotion(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = launch { preferencesRepository.setHapticsEnabled(enabled) }

    // yt-dlp Engine
    fun setYtDlpAutoResolveStreams(enabled: Boolean) = launch {
        preferencesRepository.setYtDlpAutoResolveStreams(enabled)
    }

    fun setYtDlpPreferredQuality(preset: YtDlpQualityPreset) = launch {
        preferencesRepository.setYtDlpPreferredQuality(preset)
    }

    fun setYtDlpAudioFormat(format: String) = launch {
        preferencesRepository.setYtDlpAudioFormat(format)
    }

    fun setYtDlpUpdateChannel(channel: YtDlpUpdateChannel) = launch {
        preferencesRepository.setYtDlpUpdateChannel(channel)
    }

    fun refreshYtDlpVersion() {
        ytDlpManager.refreshVersionAsync()
    }

    fun updateYtDlpNow(onFinished: (String) -> Unit) {
        viewModelScope.launch {
            val channel = preferences.value.ytDlpUpdateChannel
            val result = ytDlpManager.updateYtDlp(channel)
            val message = result.fold(
                onSuccess = { it },
                onFailure = { it.localizedMessage ?: "yt-dlp update failed" },
            )
            onFinished(message)
        }
    }

    fun clearYtDlpUpdateStatus() {
        ytDlpManager.clearUpdateStatus()
    }

    // Video & Engine
    fun setHardwareAccelMode(mode: HardwareAccelMode) = launch { preferencesRepository.setHardwareAccelMode(mode) }
    fun setDeinterlaceMode(mode: DeinterlaceMode) = launch { preferencesRepository.setDeinterlaceMode(mode) }
    fun setDefaultAspectRatio(mode: AspectRatioMode) = launch { preferencesRepository.setDefaultAspectRatio(mode) }
    fun setAutoPipEnabled(enabled: Boolean) = launch { preferencesRepository.setAutoPipEnabled(enabled) }
    fun setAutoRotateVideo(enabled: Boolean) = launch { preferencesRepository.setAutoRotateVideo(enabled) }
    fun setDefaultPlaybackSpeed(speed: Float) = launch { preferencesRepository.setDefaultPlaybackSpeed(speed) }
    fun setNetworkCachingMs(ms: Int) = launch { preferencesRepository.setNetworkCachingMs(ms) }

    // Gestures & Controls
    fun setGestureBrightnessEnabled(enabled: Boolean) = launch { preferencesRepository.setGestureBrightnessEnabled(enabled) }
    fun setGestureVolumeEnabled(enabled: Boolean) = launch { preferencesRepository.setGestureVolumeEnabled(enabled) }
    fun setGestureSeekEnabled(enabled: Boolean) = launch { preferencesRepository.setGestureSeekEnabled(enabled) }
    fun setDoubleTapSeekSeconds(seconds: Int) = launch { preferencesRepository.setDoubleTapSeekSeconds(seconds) }
    fun setLongPress2xEnabled(enabled: Boolean) = launch { preferencesRepository.setLongPress2xEnabled(enabled) }

    // Audio
    fun setAudioBoostEnabled(enabled: Boolean) = launch { preferencesRepository.setAudioBoostEnabled(enabled) }
    fun setPauseOnHeadsetDisconnect(enabled: Boolean) = launch { preferencesRepository.setPauseOnHeadsetDisconnect(enabled) }
    fun setResumeOnHeadsetConnect(enabled: Boolean) = launch { preferencesRepository.setResumeOnHeadsetConnect(enabled) }

    // Subtitles
    fun setSubtitleSizeSp(sizeSp: Int) = launch { preferencesRepository.setSubtitleSizeSp(sizeSp) }
    fun setSubtitleColorArgb(colorArgb: Long) = launch { preferencesRepository.setSubtitleColorArgb(colorArgb) }
    fun setSubtitleBgOpacity(opacity: Float) = launch { preferencesRepository.setSubtitleBgOpacity(opacity) }
    fun setSubtitleBold(bold: Boolean) = launch { preferencesRepository.setSubtitleBold(bold) }
    fun setAutoLoadExternalSubs(enabled: Boolean) = launch { preferencesRepository.setAutoLoadExternalSubs(enabled) }
    fun setPreferredSubtitleLang(lang: String) = launch { preferencesRepository.setPreferredSubtitleLang(lang) }
    fun setPreferredAudioLang(lang: String) = launch { preferencesRepository.setPreferredAudioLang(lang) }

    // Library & History
    fun setSaveHistoryEnabled(enabled: Boolean) = launch { preferencesRepository.setSaveHistoryEnabled(enabled) }
    fun setResumePlaybackEnabled(enabled: Boolean) = launch { preferencesRepository.setResumePlaybackEnabled(enabled) }

    fun clearPlaybackHistory(onComplete: () -> Unit) {
        viewModelScope.launch {
            mediaRepository.clearPlaybackHistory()
            onComplete()
        }
    }

    fun clearThumbnailCache(onComplete: () -> Unit) {
        viewModelScope.launch {
            clearThumbnailCacheAction()
            onComplete()
        }
    }

    fun resetToDefaults(onComplete: () -> Unit) {
        viewModelScope.launch {
            preferencesRepository.resetToDefaults()
            onComplete()
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        fun factory(
            preferencesRepository: PreferencesRepository,
            mediaRepository: MediaRepository,
            ytDlpManager: YtDlpManager,
            clearThumbnailCacheAction: suspend () -> Unit,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(
                    preferencesRepository = preferencesRepository,
                    mediaRepository = mediaRepository,
                    ytDlpManager = ytDlpManager,
                    clearThumbnailCacheAction = clearThumbnailCacheAction,
                ) as T
            }
        }
    }
}
