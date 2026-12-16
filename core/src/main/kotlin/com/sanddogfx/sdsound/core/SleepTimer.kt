package com.sanddogfx.sdsound.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Sleep timer that sleeps (no polling) until the fade starts, then lowers the volume
 * smoothly for [fadeMs] and finally calls [onExpire].
 */
class SleepTimer(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val onVolume: (Float) -> Unit,
    private val onExpire: () -> Unit,
    private val fadeMs: Long = DEFAULT_FADE_MS,
) {
    private var job: Job? = null
    private val _endsAt = MutableStateFlow<Long?>(null)
    /** Time (from [now]) when the timer fires, or null when off. */
    val endsAt: StateFlow<Long?> = _endsAt.asStateFlow()

    fun start(durationMs: Long) {
        cancel()
        val end = now() + durationMs
        _endsAt.value = end
        job = scope.launch {
            val untilFade = end - fadeMs - now()
            if (untilFade > 0) delay(untilFade)
            while (true) {
                val remaining = end - now()
                if (remaining <= 0) break
                onVolume(fadeVolume(remaining, fadeMs))
                delay(FADE_STEP_MS.coerceAtMost(remaining))
            }
            _endsAt.value = null
            job = null
            onExpire()
            onVolume(1f)
        }
    }

    /** Adds time to a running timer (or starts a new one). */
    fun extend(extraMs: Long) {
        val end = _endsAt.value
        if (end == null) start(extraMs) else {
            start(end - now() + extraMs)
            onVolume(1f)
        }
    }

    fun cancel() {
        val wasRunning = job != null
        job?.cancel()
        job = null
        _endsAt.value = null
        if (wasRunning) onVolume(1f)
    }

    companion object {
        const val DEFAULT_FADE_MS = 15_000L
        const val FADE_STEP_MS = 250L
        val presetsMinutes = listOf(5, 10, 15, 20, 30, 45, 60, 90)

        fun fadeVolume(remainingMs: Long, fadeMs: Long = DEFAULT_FADE_MS): Float =
            (remainingMs.toFloat() / fadeMs).coerceIn(0f, 1f)
    }
}
