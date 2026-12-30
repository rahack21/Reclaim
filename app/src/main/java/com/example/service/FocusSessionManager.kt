package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveFocusState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val sessionTitle: String = "Deep Work",
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val startedAtMs: Long = 0L
) {
    val progress: Float
        get() = if (totalSeconds > 0) {
            (1f - remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val elapsedMinutes: Int
        get() = ((totalSeconds - remainingSeconds) / 60).coerceAtLeast(0)
}

object FocusSessionManager {
    private val _state = MutableStateFlow(ActiveFocusState())
    val state: StateFlow<ActiveFocusState> = _state.asStateFlow()

    fun update(transform: (ActiveFocusState) -> ActiveFocusState) {
        _state.value = transform(_state.value)
    }

    fun start(title: String, durationMinutes: Int) {
        val total = (durationMinutes.coerceIn(1, 180)) * 60
        _state.value = ActiveFocusState(
            isRunning = true,
            isPaused = false,
            sessionTitle = title.ifBlank { "Focus Session" },
            totalSeconds = total,
            remainingSeconds = total,
            startedAtMs = System.currentTimeMillis()
        )
    }

    fun pause() {
        _state.value = _state.value.copy(isPaused = true)
    }

    fun resume() {
        _state.value = _state.value.copy(isPaused = false)
    }

    fun tick(): Boolean {
        val current = _state.value
        if (!current.isRunning || current.isPaused) return false
        val next = (current.remainingSeconds - 1).coerceAtLeast(0)
        _state.value = current.copy(remainingSeconds = next)
        return next == 0
    }

    fun stop(): ActiveFocusState {
        val previous = _state.value
        _state.value = ActiveFocusState(
            totalSeconds = previous.totalSeconds,
            remainingSeconds = previous.totalSeconds,
            sessionTitle = previous.sessionTitle
        )
        return previous
    }

    fun selectDuration(title: String, durationMinutes: Int) {
        if (_state.value.isRunning) return
        val total = durationMinutes.coerceIn(5, 180) * 60
        _state.value = ActiveFocusState(
            isRunning = false,
            isPaused = false,
            sessionTitle = title,
            totalSeconds = total,
            remainingSeconds = total
        )
    }
}
