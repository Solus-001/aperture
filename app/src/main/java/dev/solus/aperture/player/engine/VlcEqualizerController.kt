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
     * Loads native LibVLC band frequencies and built-in VLC preset catalog lazily on
     * [Dispatchers.IO] once native libraries are safely pre-loaded via [LibVlcNativeLoader].
     */
    fun refreshNativeMetadata() {
        if (nativeReady) return
        scope.launch(Dispatchers.IO) {
            if (nativeReady) return@launch
            if (!LibVlcNativeLoader.ensureLoaded()) return@launch
            val loaded = runCatching {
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
        if (LibVlcNativeLoader.isLoaded) {
            runCatching {
                val nativeEq = MediaPlayer.Equalizer.createFromPreset(presetIndex)
                val preamp = nativeEq.preAmp.coerceIn(MIN_DB, MAX_DB)
                val count = bandFrequencies.size
                val bands = List(count) { idx -> nativeEq.getAmp(idx).coerceIn(MIN_DB, MAX_DB) }
                return preamp to bands
            }
        }
        return FALLBACK_PRESET_PROFILES.getOrElse(presetIndex) {
            0f to List(bandFrequencies.size) { 0f }
        }
    }

    private fun applyToAttachedPlayer(eqState: EqualizerUiState) {
        if (!LibVlcNativeLoader.isLoaded) return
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

        private val FALLBACK_PRESET_PROFILES: List<Pair<Float, List<Float>>> = listOf(
            12f to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), // Flat
            12f to listOf(0f, 0f, 0f, 0f, 0f, 0f, -7.2f, -7.2f, -7.2f, -9.6f), // Classical
            6f to listOf(0f, 0f, 8f, 5.6f, 5.6f, 5.6f, 3.2f, 0f, 0f, 0f), // Club
            5f to listOf(9.6f, 7.2f, 2.4f, 0f, 0f, -5.6f, -7.2f, -7.2f, 0f, 0f), // Dance
            5f to listOf(-8f, 9.6f, 9.6f, 5.6f, 1.6f, -4f, -8f, -10.4f, -11.2f, -11.2f), // Full bass
            4f to listOf(7.2f, 5.6f, 0f, -7.2f, -4.8f, 1.6f, 8f, 11.2f, 12f, 12f), // Full bass & treble
            3f to listOf(-9.6f, -9.6f, -9.6f, -4f, 2.4f, 11.2f, 16f, 16f, 16f, 16.8f), // Full treble
            4f to listOf(4.8f, 11.2f, 5.6f, -3.2f, -2.4f, 1.6f, 4.8f, 9.6f, 12.8f, 14.4f), // Headphones
            5f to listOf(10.4f, 10.4f, 5.6f, 5.6f, 0f, -4.8f, -4.8f, -4.8f, 0f, 0f), // Large Hall
            7f to listOf(-4.8f, 0f, 4f, 5.6f, 5.6f, 5.6f, 4f, 2.4f, 2.4f, 2.4f), // Live
            6f to listOf(7.2f, 7.2f, 0f, 0f, 0f, 0f, 0f, 0f, 7.2f, 7.2f), // Party
            6f to listOf(-1.6f, 4.8f, 7.2f, 8f, 5.6f, 0f, -2.4f, -2.4f, -1.6f, -1.6f), // Pop
            8f to listOf(0f, 0f, 0f, -5.6f, 0f, 6.4f, 6.4f, 0f, 0f, 0f), // Reggae
            5f to listOf(8f, 4.8f, -5.6f, -8f, -3.2f, 4f, 8.8f, 11.2f, 11.2f, 11.2f), // Rock
            6f to listOf(-2.4f, -4.8f, -4f, 0f, 4f, 5.6f, 8.8f, 9.6f, 11.2f, 9.6f), // Ska
            5f to listOf(4.8f, 1.6f, 0f, -2.4f, 0f, 4f, 8f, 9.6f, 11.2f, 12f), // Soft
            7f to listOf(4f, 4f, 2.4f, 0f, -4f, -5.6f, -3.2f, 0f, 2.4f, 8.8f), // Soft rock
            5f to listOf(8f, 5.6f, 0f, -5.6f, -4.8f, 0f, 8f, 9.6f, 9.6f, 8.8f), // Techno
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
