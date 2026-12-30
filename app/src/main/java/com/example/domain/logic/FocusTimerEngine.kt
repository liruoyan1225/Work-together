package com.example.domain.logic

import com.example.domain.model.FocusMode
import java.util.Locale
import java.util.UUID

enum class TimerPhase {
    IDLE,
    FOCUSING,
    PAUSED_FOCUS,
    BREAK,
    PAUSED_BREAK,
    FINISHED
}

data class FocusTimerConfig(
    val mode: FocusMode = FocusMode.POMODORO,
    val totalRounds: Int = 4,
    val focusMinutesPerRound: Int = 25,
    val breakMinutes: Int = 5,
    val stopwatchTargetMinutes: Int? = null
) {
    val focusDurationMs: Long get() = focusMinutesPerRound.coerceIn(1, 180) * 60_000L
    val breakDurationMs: Long get() = breakMinutes.coerceIn(1, 60) * 60_000L
    val stopwatchTargetMs: Long? get() = stopwatchTargetMinutes?.coerceIn(5, 360)?.let { it * 60_000L }
}

/**
 * Timestamp-anchored focus timer state.
 * Never relies on tick counters: elapsed time is always calculated from epoch timestamps,
 * remaining accurate across screen lock, backgrounding, doze, and process restoration.
 */
data class FocusTimerState(
    val sessionId: String = "",
    val config: FocusTimerConfig = FocusTimerConfig(),
    val phase: TimerPhase = TimerPhase.IDLE,
    val currentRound: Int = 1,
    val completedRounds: Int = 0,
    val sessionStartedAtEpochMs: Long = 0L,
    val phaseStartedAtEpochMs: Long = 0L,
    val accumulatedPhaseMs: Long = 0L,
    val completedFocusMs: Long = 0L,
    val linkedTaskId: String? = null,
    val linkedTaskTitle: String? = null,
    val linkedSubject: String = "英语"
) {
    val isActive: Boolean
        get() = phase == TimerPhase.FOCUSING ||
            phase == TimerPhase.PAUSED_FOCUS ||
            phase == TimerPhase.BREAK ||
            phase == TimerPhase.PAUSED_BREAK

    val isPaused: Boolean
        get() = phase == TimerPhase.PAUSED_FOCUS || phase == TimerPhase.PAUSED_BREAK

    val isBreak: Boolean
        get() = phase == TimerPhase.BREAK || phase == TimerPhase.PAUSED_BREAK
}

data class FocusDisplaySnapshot(
    val phase: TimerPhase,
    val primaryClockText: String,
    val progressFraction: Float,
    val currentPhaseElapsedMs: Long,
    val totalFocusElapsedMs: Long,
    val targetReached: Boolean
)

data class CompletedSessionDraft(
    val sessionId: String,
    val mode: FocusMode,
    val taskId: String?,
    val taskTitle: String?,
    val subject: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationSeconds: Int,
    val durationMinutes: Int,
    val completedRounds: Int,
    val abandoned: Boolean
)

/**
 * Pure deterministic Focus Timer State Machine.
 */
object FocusTimerEngine {

    fun updateConfig(state: FocusTimerState, newConfig: FocusTimerConfig): FocusTimerState {
        if (state.isActive) return state
        return state.copy(
            config = newConfig.copy(
                totalRounds = newConfig.totalRounds.coerceIn(1, 8),
                focusMinutesPerRound = newConfig.focusMinutesPerRound.coerceIn(5, 90),
                breakMinutes = newConfig.breakMinutes.coerceIn(1, 30)
            )
        )
    }

    fun selectTask(
        state: FocusTimerState,
        taskId: String?,
        taskTitle: String?,
        subject: String
    ): FocusTimerState {
        return state.copy(
            linkedTaskId = taskId,
            linkedTaskTitle = taskTitle,
            linkedSubject = subject.ifBlank { "英语" }
        )
    }

    fun startFocus(
        state: FocusTimerState,
        nowEpochMs: Long,
        sessionId: String = UUID.randomUUID().toString()
    ): FocusTimerState {
        return state.copy(
            sessionId = sessionId,
            phase = TimerPhase.FOCUSING,
            currentRound = 1,
            completedRounds = 0,
            sessionStartedAtEpochMs = nowEpochMs,
            phaseStartedAtEpochMs = nowEpochMs,
            accumulatedPhaseMs = 0L,
            completedFocusMs = 0L
        )
    }

    fun pause(state: FocusTimerState, nowEpochMs: Long): FocusTimerState {
        return when (state.phase) {
            TimerPhase.FOCUSING -> {
                val elapsed = currentPhaseElapsedMs(state, nowEpochMs)
                state.copy(
                    phase = TimerPhase.PAUSED_FOCUS,
                    accumulatedPhaseMs = elapsed,
                    phaseStartedAtEpochMs = nowEpochMs
                )
            }
            TimerPhase.BREAK -> {
                val elapsed = currentPhaseElapsedMs(state, nowEpochMs)
                state.copy(
                    phase = TimerPhase.PAUSED_BREAK,
                    accumulatedPhaseMs = elapsed,
                    phaseStartedAtEpochMs = nowEpochMs
                )
            }
            else -> state
        }
    }

    fun resume(state: FocusTimerState, nowEpochMs: Long): FocusTimerState {
        return when (state.phase) {
            TimerPhase.PAUSED_FOCUS -> state.copy(
                phase = TimerPhase.FOCUSING,
                phaseStartedAtEpochMs = nowEpochMs
            )
            TimerPhase.PAUSED_BREAK -> state.copy(
                phase = TimerPhase.BREAK,
                phaseStartedAtEpochMs = nowEpochMs
            )
            else -> state
        }
    }

    fun startBreakManually(state: FocusTimerState, nowEpochMs: Long): FocusTimerState {
        if (state.phase != TimerPhase.FOCUSING && state.phase != TimerPhase.PAUSED_FOCUS) return state
        val roundFocusMs = currentPhaseElapsedMs(state, nowEpochMs)
        return state.copy(
            phase = TimerPhase.BREAK,
            completedFocusMs = state.completedFocusMs + roundFocusMs,
            completedRounds = (state.completedRounds + 1).coerceAtMost(state.config.totalRounds),
            phaseStartedAtEpochMs = nowEpochMs,
            accumulatedPhaseMs = 0L
        )
    }

    fun skipBreak(state: FocusTimerState, nowEpochMs: Long): FocusTimerState {
        if (state.phase != TimerPhase.BREAK && state.phase != TimerPhase.PAUSED_BREAK) return state
        val nextRound = (state.currentRound + 1).coerceAtMost(state.config.totalRounds)
        return state.copy(
            phase = TimerPhase.FOCUSING,
            currentRound = nextRound,
            phaseStartedAtEpochMs = nowEpochMs,
            accumulatedPhaseMs = 0L
        )
    }

    /**
     * Reconciles elapsed wall-clock time (e.g. after unlocking screen or returning from background).
     * Automatically advances Pomodoro focus -> break -> next focus -> finished if boundaries elapsed.
     */
    fun reconcile(state: FocusTimerState, nowEpochMs: Long): FocusTimerState {
        if (state.config.mode == FocusMode.STOPWATCH) return state
        var current = state
        var guard = 0
        while (guard < 24) {
            guard++
            when (current.phase) {
                TimerPhase.FOCUSING -> {
                    val elapsed = currentPhaseElapsedMs(current, nowEpochMs)
                    val target = current.config.focusDurationMs
                    if (elapsed < target) return current

                    val overflowMs = elapsed - target
                    val newCompletedRounds = current.completedRounds + 1
                    val newCompletedFocusMs = current.completedFocusMs + target
                    if (newCompletedRounds >= current.config.totalRounds) {
                        return current.copy(
                            phase = TimerPhase.FINISHED,
                            completedRounds = newCompletedRounds,
                            completedFocusMs = newCompletedFocusMs,
                            accumulatedPhaseMs = 0L,
                            phaseStartedAtEpochMs = nowEpochMs
                        )
                    } else {
                        current = current.copy(
                            phase = TimerPhase.BREAK,
                            completedRounds = newCompletedRounds,
                            completedFocusMs = newCompletedFocusMs,
                            accumulatedPhaseMs = 0L,
                            phaseStartedAtEpochMs = nowEpochMs - overflowMs
                        )
                    }
                }
                TimerPhase.BREAK -> {
                    val elapsed = currentPhaseElapsedMs(current, nowEpochMs)
                    val breakDur = current.config.breakDurationMs
                    if (elapsed < breakDur) return current

                    val overflowMs = elapsed - breakDur
                    current = current.copy(
                        phase = TimerPhase.FOCUSING,
                        currentRound = (current.currentRound + 1).coerceAtMost(current.config.totalRounds),
                        accumulatedPhaseMs = 0L,
                        phaseStartedAtEpochMs = nowEpochMs - overflowMs
                    )
                }
                else -> return current
            }
        }
        return current
    }

    fun currentPhaseElapsedMs(state: FocusTimerState, nowEpochMs: Long): Long {
        return when (state.phase) {
            TimerPhase.FOCUSING, TimerPhase.BREAK -> {
                val delta = (nowEpochMs - state.phaseStartedAtEpochMs).coerceAtLeast(0L)
                state.accumulatedPhaseMs + delta
            }
            TimerPhase.PAUSED_FOCUS, TimerPhase.PAUSED_BREAK -> state.accumulatedPhaseMs
            else -> 0L
        }
    }

    fun totalFocusElapsedMs(state: FocusTimerState, nowEpochMs: Long): Long {
        val inFlightFocus = when (state.phase) {
            TimerPhase.FOCUSING, TimerPhase.PAUSED_FOCUS -> currentPhaseElapsedMs(state, nowEpochMs)
            else -> 0L
        }
        return (state.completedFocusMs + inFlightFocus).coerceAtLeast(0L)
    }

    fun completeSession(
        state: FocusTimerState,
        nowEpochMs: Long,
        abandoned: Boolean = false
    ): Pair<FocusTimerState, CompletedSessionDraft?> {
        val reconciled = reconcile(state, nowEpochMs)
        val focusMs = totalFocusElapsedMs(reconciled, nowEpochMs)
        val seconds = (focusMs / 1000L).toInt().coerceAtLeast(0)
        val draft = if (!abandoned && seconds >= 10) {
            val minutes = ((seconds + 59) / 60).coerceIn(1, 1440)
            val rounds = if (reconciled.config.mode == FocusMode.POMODORO) {
                reconciled.completedRounds.coerceAtLeast(if (minutes >= 1) 1 else 0)
            } else {
                0
            }
            CompletedSessionDraft(
                sessionId = reconciled.sessionId.ifBlank { UUID.randomUUID().toString() },
                mode = reconciled.config.mode,
                taskId = reconciled.linkedTaskId,
                taskTitle = reconciled.linkedTaskTitle,
                subject = reconciled.linkedSubject.ifBlank { "英语" },
                startedAtEpochMs = reconciled.sessionStartedAtEpochMs.takeIf { it > 0 } ?: (nowEpochMs - focusMs),
                endedAtEpochMs = nowEpochMs.coerceAtLeast(reconciled.sessionStartedAtEpochMs),
                durationSeconds = seconds.coerceIn(1, 86400),
                durationMinutes = minutes,
                completedRounds = rounds,
                abandoned = false
            )
        } else {
            null
        }
        val reset = reconciled.copy(
            sessionId = "",
            phase = TimerPhase.IDLE,
            currentRound = 1,
            completedRounds = 0,
            sessionStartedAtEpochMs = 0L,
            phaseStartedAtEpochMs = 0L,
            accumulatedPhaseMs = 0L,
            completedFocusMs = 0L
        )
        return reset to draft
    }

    fun snapshot(state: FocusTimerState, nowEpochMs: Long): FocusDisplaySnapshot {
        val reconciled = reconcile(state, nowEpochMs)
        val phaseElapsed = currentPhaseElapsedMs(reconciled, nowEpochMs)
        val totalFocus = totalFocusElapsedMs(reconciled, nowEpochMs)

        return when (reconciled.config.mode) {
            FocusMode.POMODORO -> {
                val targetMs = when (reconciled.phase) {
                    TimerPhase.BREAK, TimerPhase.PAUSED_BREAK -> reconciled.config.breakDurationMs
                    else -> reconciled.config.focusDurationMs
                }
                val remainingMs = when (reconciled.phase) {
                    TimerPhase.IDLE -> targetMs
                    TimerPhase.FINISHED -> 0L
                    else -> (targetMs - phaseElapsed).coerceAtLeast(0L)
                }
                val progress = when (reconciled.phase) {
                    TimerPhase.IDLE -> 0f
                    TimerPhase.FINISHED -> 1f
                    else -> (phaseElapsed.toFloat() / targetMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                }
                FocusDisplaySnapshot(
                    phase = reconciled.phase,
                    primaryClockText = formatClock(remainingMs),
                    progressFraction = progress,
                    currentPhaseElapsedMs = phaseElapsed,
                    totalFocusElapsedMs = totalFocus,
                    targetReached = reconciled.phase == TimerPhase.FINISHED
                )
            }
            FocusMode.STOPWATCH -> {
                val targetMs = reconciled.config.stopwatchTargetMs
                val displayMs = if (reconciled.phase == TimerPhase.IDLE) 0L else totalFocus
                val progress = if (targetMs != null && targetMs > 0L) {
                    (displayMs.toFloat() / targetMs).coerceIn(0f, 1f)
                } else {
                    ((displayMs % 3_600_000L).toFloat() / 3_600_000f).coerceIn(0f, 1f)
                }
                FocusDisplaySnapshot(
                    phase = reconciled.phase,
                    primaryClockText = formatClock(displayMs),
                    progressFraction = progress,
                    currentPhaseElapsedMs = phaseElapsed,
                    totalFocusElapsedMs = totalFocus,
                    targetReached = targetMs != null && displayMs >= targetMs
                )
            }
        }
    }

    fun formatClock(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
