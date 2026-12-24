package dev.solus.aperture.player.engine

import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.model.CustomEqPreset
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.domain.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.MediaPlayer
import java.util.Locale
import kotlin.math.roundToInt

data class EqBandInfo(
    val index: Int,
    val frequencyHz: Float,
    val label: String,
    val levelDb: Float,
)

data class EqPresetInfo(
    val index: Int,
    val name: String,
)

data class EqualizerUiState(
    val enabled: Boolean = false,
    val selectedPresetIndex: Int = 0, // -1 indicates Custom / manual bands
    val selectedCustomPresetId: Long? = null,
    val preampDb: Float = 0f,
    val bands: List<EqBandInfo> = emptyList(),
    val builtInPresets: List<EqPresetInfo> = emptyList(),
    val customPresets: List<CustomEqPreset> = emptyList(),
)

/**
 * Real LibVLC 10-band graphic equalizer controller backed by [MediaPlayer.Equalizer],
 * persisting live settings via [PreferencesRepository] and custom presets via [MediaRepository].
 */
class VlcEqualizerController(
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    @Volatile
    private var attachedMediaPlayer: MediaPlayer? = null

    @Volatile
    private var nativeReady: Boolean = false

    private var bandFrequencies: List<Float> = FALLBACK_FREQUENCIES
    private var builtInPresets: List<EqPresetInfo> = FALLBACK_PRESETS

    private val _state = MutableStateFlow(
        EqualizerUiState(
            bands = buildBandInfos(FALLBACK_FREQUENCIES, UserPreferences.DEFAULT_EQ_BANDS),
            builtInPresets = FALLBACK_PRESETS,
        ),
    )
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    init {
        refreshNativeMetadata()
        scope.launch {
            combine(
                preferencesRepository.preferencesFlow,
                mediaRepository.customEqPresetsFlow,
            ) { prefs, customPresets ->
                prefs to customPresets
            }.collect { (prefs, customPresets) ->
                val bandLevels = normalizeBands(prefs.eqBandLevels)
                val matchingCustomId = if (prefs.eqPresetIndex == CUSTOM_PRESET_INDEX) {
                    customPresets.firstOrNull { preset ->
                        matchesProfile(preset.preampDb, preset.bandLevels, prefs.eqPreampDb, bandLevels)
                    }?.id
                } else {
                    null
                }
                _state.update { current ->
                    current.copy(
                        enabled = prefs.eqEnabled,
                        selectedPresetIndex = prefs.eqPresetIndex,
                        selectedCustomPresetId = matchingCustomId,
                        preampDb = prefs.eqPreampDb.coerceIn(MIN_DB, MAX_DB),
                        bands = buildBandInfos(bandFrequencies, bandLevels),
                        builtInPresets = builtInPresets,
                        customPresets = customPresets,
                    )
                }
                applyToAttachedPlayer(_state.value)
            }
        }
    }

    /**
     * Loads native LibVLC band frequencies and built-in VLC preset catalog once native libraries
     * are available, updating UI state and re-applying to the active player if attached.
     */
    fun refreshNativeMetadata() {
        val loaded = runCatching {
            LibVLC.loadLibraries()
            val count = MediaPlayer.Equalizer.getBandCount()
            val freqs = if (count > 0) {
                List(count) { idx -> MediaPlayer.Equalizer.getBandFrequency(idx) }
            } else {
                FALLBACK_FREQUENCIES
            }
            val presetCount = MediaPlayer.Equalizer.getPresetCount()
            val presets = if (presetCount > 0) {
                List(presetCount) { idx ->
                    EqPresetInfo(
                        index = idx,
                        name = MediaPlayer.Equalizer.getPresetName(idx) ?: "Preset ${idx + 1}",
                    )
                }
            } else {
                FALLBACK_PRESETS
            }
            bandFrequencies = freqs
            builtInPresets = presets
            nativeReady = true
            true
        }.getOrDefault(false)

        if (loaded) {
            _state.update { current ->
                val levels = current.bands.map { it.levelDb }.ifEmpty { UserPreferences.DEFAULT_EQ_BANDS }
                current.copy(
                    bands = buildBandInfos(bandFrequencies, normalizeBands(levels)),
                    builtInPresets = builtInPresets,
                )
            }
            applyToAttachedPlayer(_state.value)
        }
    }

    fun attachMediaPlayer(mediaPlayer: MediaPlayer?) {
        attachedMediaPlayer = mediaPlayer
        if (mediaPlayer != null) {
            if (!nativeReady) refreshNativeMetadata()
            applyToAttachedPlayer(_state.value)
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.setEqEnabled(enabled)
        }
    }

    fun selectBuiltInPreset(presetIndex: Int) {
        val safeIndex = presetIndex.coerceIn(0, (builtInPresets.size - 1).coerceAtLeast(0))
        val (preamp, levels) = readNativePresetValues(safeIndex)
        _state.update { current ->
            current.copy(
                enabled = true,
                selectedPresetIndex = safeIndex,
                selectedCustomPresetId = null,
                preampDb = preamp,
                bands = buildBandInfos(bandFrequencies, levels),
            )
        }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.updateEq(
                enabled = true,
                presetIndex = safeIndex,
                preampDb = preamp,
                bandLevels = levels,
            )
        }
    }

    fun applyCustomPreset(preset: CustomEqPreset) {
        val clampedPreamp = preset.preampDb.coerceIn(MIN_DB, MAX_DB)
        val normalizedBands = normalizeBands(preset.bandLevels)
        _state.update { current ->
            current.copy(
                enabled = true,
                selectedPresetIndex = CUSTOM_PRESET_INDEX,
                selectedCustomPresetId = preset.id,
                preampDb = clampedPreamp,
                bands = buildBandInfos(bandFrequencies, normalizedBands),
            )
        }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.updateEq(
                enabled = true,
                presetIndex = CUSTOM_PRESET_INDEX,
                preampDb = clampedPreamp,
                bandLevels = normalizedBands,
            )
        }
    }

    fun setPreamp(preampDb: Float) {
        val clamped = preampDb.coerceIn(MIN_DB, MAX_DB)
        val levels = _state.value.bands.map { it.levelDb }
        _state.update {
            it.copy(
                selectedPresetIndex = CUSTOM_PRESET_INDEX,
                selectedCustomPresetId = null,
                preampDb = clamped,
            )
        }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.updateEq(
                presetIndex = CUSTOM_PRESET_INDEX,
                preampDb = clamped,
                bandLevels = levels,
            )
        }
    }

    fun setBandLevel(bandIndex: Int, levelDb: Float) {
        val current = _state.value
        if (bandIndex !in current.bands.indices) return
        val clamped = levelDb.coerceIn(MIN_DB, MAX_DB)
        val updatedLevels = current.bands.mapIndexed { idx, band ->
            if (idx == bandIndex) clamped else band.levelDb
        }
        _state.update {
            it.copy(
                enabled = true,
                selectedPresetIndex = CUSTOM_PRESET_INDEX,
                selectedCustomPresetId = null,
                bands = buildBandInfos(bandFrequencies, updatedLevels),
            )
        }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.updateEq(
                enabled = true,
                presetIndex = CUSTOM_PRESET_INDEX,
                bandLevels = updatedLevels,
            )
        }
    }

    fun resetFlat() {
        val flat = List(bandFrequencies.size) { 0f }
        _state.update { current ->
            current.copy(
                selectedPresetIndex = 0,
                selectedCustomPresetId = null,
                preampDb = 0f,
                bands = buildBandInfos(bandFrequencies, flat),
            )
        }
        applyToAttachedPlayer(_state.value)
        scope.launch {
            preferencesRepository.updateEq(
                presetIndex = 0,
                preampDb = 0f,
                bandLevels = flat,
            )
        }
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _state.value
        val levels = current.bands.map { it.levelDb }
        scope.launch {
            val id = mediaRepository.saveCustomEqPreset(
                name = trimmed,
                preampDb = current.preampDb,
                bandLevels = levels,
            )
            _state.update {
                it.copy(
                    selectedPresetIndex = CUSTOM_PRESET_INDEX,
                    selectedCustomPresetId = id,
                )
            }
            preferencesRepository.setEqPresetIndex(CUSTOM_PRESET_INDEX)
        }
    }

    fun deleteCustomPreset(presetId: Long) {
        scope.launch {
            mediaRepository.deleteCustomEqPreset(presetId)
        }
    }

    private fun readNativePresetValues(presetIndex: Int): Pair<Float, List<Float>> {
        return runCatching {
            val nativeEq = MediaPlayer.Equalizer.createFromPreset(presetIndex)
            val preamp = nativeEq.preAmp.coerceIn(MIN_DB, MAX_DB)
            val count = bandFrequencies.size
            val bands = List(count) { idx -> nativeEq.getAmp(idx).coerceIn(MIN_DB, MAX_DB) }
            preamp to bands
        }.getOrElse {
            0f to List(bandFrequencies.size) { 0f }
        }
    }

    private fun applyToAttachedPlayer(eqState: EqualizerUiState) {
        val mp = attachedMediaPlayer ?: return
        if (mp.isReleased) return
        runCatching {
            if (!eqState.enabled) {
                mp.setEqualizer(null)
            } else {
                val equalizer = MediaPlayer.Equalizer.create()
                equalizer.preAmp = eqState.preampDb.coerceIn(MIN_DB, MAX_DB)
                eqState.bands.forEachIndexed { idx, band ->
                    equalizer.setAmp(idx, band.levelDb.coerceIn(MIN_DB, MAX_DB))
                }
                mp.setEqualizer(equalizer)
            }
        }
    }

    private fun normalizeBands(levels: List<Float>): List<Float> {
        val count = bandFrequencies.size.coerceAtLeast(UserPreferences.EQ_BAND_COUNT)
        return List(count) { idx -> (levels.getOrNull(idx) ?: 0f).coerceIn(MIN_DB, MAX_DB) }
    }

    private fun buildBandInfos(frequencies: List<Float>, levels: List<Float>): List<EqBandInfo> =
        frequencies.mapIndexed { idx, freq ->
            EqBandInfo(
                index = idx,
                frequencyHz = freq,
                label = formatFrequencyLabel(freq),
                levelDb = (levels.getOrNull(idx) ?: 0f).coerceIn(MIN_DB, MAX_DB),
            )
        }

    private fun matchesProfile(
        preampA: Float,
        bandsA: List<Float>,
        preampB: Float,
        bandsB: List<Float>,
    ): Boolean {
        if (kotlin.math.abs(preampA - preampB) > 0.15f) return false
        val count = minOf(bandsA.size, bandsB.size)
        if (count == 0) return false
        for (i in 0 until count) {
            if (kotlin.math.abs(bandsA[i] - bandsB[i]) > 0.15f) return false
        }
        return true
    }

    companion object {
        const val MIN_DB = -20f
        const val MAX_DB = 20f
        const val CUSTOM_PRESET_INDEX = -1

        private val FALLBACK_FREQUENCIES: List<Float> = listOf(
            60f, 170f, 310f, 600f, 1000f, 3000f, 6000f, 12000f, 14000f, 16000f,
        )

        private val FALLBACK_PRESETS: List<EqPresetInfo> = listOf(
            EqPresetInfo(0, "Flat"),
            EqPresetInfo(1, "Classical"),
            EqPresetInfo(2, "Club"),
            EqPresetInfo(3, "Dance"),
            EqPresetInfo(4, "Full bass"),
            EqPresetInfo(5, "Full bass and treble"),
            EqPresetInfo(6, "Full treble"),
            EqPresetInfo(7, "Headphones"),
            EqPresetInfo(8, "Large Hall"),
            EqPresetInfo(9, "Live"),
            EqPresetInfo(10, "Party"),
            EqPresetInfo(11, "Pop"),
            EqPresetInfo(12, "Reggae"),
            EqPresetInfo(13, "Rock"),
            EqPresetInfo(14, "Ska"),
            EqPresetInfo(15, "Soft"),
            EqPresetInfo(16, "Soft rock"),
            EqPresetInfo(17, "Techno"),
        )

        fun formatFrequencyLabel(hz: Float): String = when {
            hz >= 1000f -> {
                val khz = hz / 1000f
                if (khz % 1f == 0f) "${khz.roundToInt()}k" else String.format(Locale.US, "%.1fk", khz)
            }
            else -> "${hz.roundToInt()}"
        }

        fun formatDbLabel(db: Float): String {
            val rounded = (db * 10f).roundToInt() / 10f
            return when {
                rounded > 0.05f -> String.format(Locale.US, "+%.1f", rounded)
                rounded < -0.05f -> String.format(Locale.US, "%.1f", rounded)
                else -> "0.0"
            }
        }
    }
}
