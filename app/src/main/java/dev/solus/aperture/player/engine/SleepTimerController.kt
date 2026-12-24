package dev.solus.aperture.player.engine

import dev.solus.aperture.domain.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages playback sleep timer countdowns and "End of Current Media" stops.
 */
class SleepTimerController(
    private val onTimerExpired: () -> Unit,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val ownsScope: Boolean = false,
    private val tickIntervalMs: Long = 1000L,
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var countdownJob: Job? = null

    fun startMinutes(minutes: Int) {
        val clampedMinutes = minutes.coerceIn(1, 720)
        startDurationMs(clampedMinutes * 60_000L)
    }

    fun startDurationMs(durationMs: Long) {
        if (durationMs <= 0L) {
            cancel()
            return
        }
        countdownJob?.cancel()
        val safeTick = tickIntervalMs.coerceAtLeast(100L)
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = durationMs,
            totalMs = durationMs,
            endOfMedia = false,
        )
        countdownJob = scope.launch {
            var remaining = durationMs
            while (remaining > 0L) {
                val step = minOf(safeTick, remaining)
                delay(step)
                remaining = (remaining - step).coerceAtLeast(0L)
                _state.value = _state.value.copy(remainingMs = remaining)
            }
            _state.value = SleepTimerState()
            onTimerExpired()
        }
    }

    fun startEndOfMedia() {
        countdownJob?.cancel()
        countdownJob = null
        _state.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            totalMs = 0L,
            endOfMedia = true,
        )
    }

    /**
     * Called when the active media item finishes playing.
     * Returns `true` if the sleep timer intercepted completion and paused playback.
     */
    fun onMediaCompleted(): Boolean {
        val current = _state.value
        if (current.isActive && current.endOfMedia) {
            cancel()
            onTimerExpired()
            return true
        }
        return false
    }

    fun cancel() {
        countdownJob?.cancel()
        countdownJob = null
        _state.value = SleepTimerState()
    }

    fun release() {
        cancel()
        if (ownsScope) {
            scope.cancel()
        }
    }

    companion object {
        val PRESET_MINUTES: List<Int> = listOf(5, 10, 15, 30, 45, 60, 90)
    }
}
