package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.logic.FocusTimerConfig
import com.example.domain.logic.FocusTimerState
import com.example.domain.logic.TimerPhase
import com.example.domain.model.FocusMode
import kotlinx.coroutines.flow.first

private val Context.timerDataStore: DataStore<Preferences> by preferencesDataStore(name = "work_together_timer_prefs")

/**
 * Persists timestamp-anchored FocusTimerState in local DataStore so lock screen,
 * app backgrounding, and process death never drift elapsed focus time.
 */
class FocusTimerPreferencesStore(private val context: Context) {

    private fun keyPrefix(uid: String) = "u_${uid}_"

    suspend fun save(uid: String, state: FocusTimerState) {
        val p = keyPrefix(uid)
        context.timerDataStore.edit { prefs ->
            prefs[stringPreferencesKey("${p}session_id")] = state.sessionId
            prefs[stringPreferencesKey("${p}mode")] = state.config.mode.name
            prefs[intPreferencesKey("${p}total_rounds")] = state.config.totalRounds
            prefs[intPreferencesKey("${p}focus_min")] = state.config.focusMinutesPerRound
            prefs[intPreferencesKey("${p}break_min")] = state.config.breakMinutes
            val target = state.config.stopwatchTargetMinutes
            if (target != null) {
                prefs[intPreferencesKey("${p}stopwatch_target")] = target
            } else {
                prefs.remove(intPreferencesKey("${p}stopwatch_target"))
            }
            prefs[stringPreferencesKey("${p}phase")] = state.phase.name
            prefs[intPreferencesKey("${p}current_round")] = state.currentRound
            prefs[intPreferencesKey("${p}completed_rounds")] = state.completedRounds
            prefs[longPreferencesKey("${p}session_started_ms")] = state.sessionStartedAtEpochMs
            prefs[longPreferencesKey("${p}phase_started_ms")] = state.phaseStartedAtEpochMs
            prefs[longPreferencesKey("${p}accumulated_phase_ms")] = state.accumulatedPhaseMs
            prefs[longPreferencesKey("${p}completed_focus_ms")] = state.completedFocusMs
            if (state.linkedTaskId != null) {
                prefs[stringPreferencesKey("${p}task_id")] = state.linkedTaskId
            } else {
                prefs.remove(stringPreferencesKey("${p}task_id"))
            }
            if (state.linkedTaskTitle != null) {
                prefs[stringPreferencesKey("${p}task_title")] = state.linkedTaskTitle
            } else {
                prefs.remove(stringPreferencesKey("${p}task_title"))
            }
            prefs[stringPreferencesKey("${p}subject")] = state.linkedSubject
        }
    }

    suspend fun load(uid: String): FocusTimerState {
        val p = keyPrefix(uid)
        val prefs = context.timerDataStore.data.first()
        val mode = FocusMode.fromRaw(prefs[stringPreferencesKey("${p}mode")])
        val phaseRaw = prefs[stringPreferencesKey("${p}phase")]
        val phase = TimerPhase.entries.firstOrNull { it.name == phaseRaw } ?: TimerPhase.IDLE
        return FocusTimerState(
            sessionId = prefs[stringPreferencesKey("${p}session_id")].orEmpty(),
            config = FocusTimerConfig(
                mode = mode,
                totalRounds = (prefs[intPreferencesKey("${p}total_rounds")] ?: 4).coerceIn(1, 8),
                focusMinutesPerRound = (prefs[intPreferencesKey("${p}focus_min")] ?: 25).coerceIn(5, 90),
                breakMinutes = (prefs[intPreferencesKey("${p}break_min")] ?: 5).coerceIn(1, 30),
                stopwatchTargetMinutes = prefs[intPreferencesKey("${p}stopwatch_target")]
            ),
            phase = phase,
            currentRound = (prefs[intPreferencesKey("${p}current_round")] ?: 1).coerceIn(1, 8),
            completedRounds = (prefs[intPreferencesKey("${p}completed_rounds")] ?: 0).coerceAtLeast(0),
            sessionStartedAtEpochMs = prefs[longPreferencesKey("${p}session_started_ms")] ?: 0L,
            phaseStartedAtEpochMs = prefs[longPreferencesKey("${p}phase_started_ms")] ?: 0L,
            accumulatedPhaseMs = prefs[longPreferencesKey("${p}accumulated_phase_ms")] ?: 0L,
            completedFocusMs = prefs[longPreferencesKey("${p}completed_focus_ms")] ?: 0L,
            linkedTaskId = prefs[stringPreferencesKey("${p}task_id")],
            linkedTaskTitle = prefs[stringPreferencesKey("${p}task_title")],
            linkedSubject = prefs[stringPreferencesKey("${p}subject")] ?: "英语"
        )
    }
}
