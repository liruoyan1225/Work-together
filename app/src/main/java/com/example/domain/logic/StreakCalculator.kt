package com.example.domain.logic

import com.example.domain.model.StudySession
import com.example.domain.model.StudyTask
import java.util.TimeZone

/**
 * Pure calculator for daily focus minutes, weekly ring progress, and consecutive check-in streaks.
 * A day counts as "checked in" if the user completed at least 1 focus session (>= 1 min)
 * OR checked off at least 1 study task on that local calendar date.
 */
object StreakCalculator {

    data class DayRingSummary(
        val dateKey: String,
        val shortWeekdayZh: String,
        val dayOfMonth: Int,
        val isToday: Boolean,
        val focusMinutes: Int,
        val completedTasks: Int,
        val progressFraction: Float,
        val checkedIn: Boolean
    )

    fun minutesByDate(sessions: List<StudySession>): Map<String, Int> {
        return sessions
            .filter { it.status == "COMPLETED" && it.dateKey.length == 10 }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.durationMinutes.toInt().coerceAtLeast(0) } }
    }

    fun completedTasksByDate(tasks: List<StudyTask>): Map<String, Int> {
        return tasks
            .filter { it.completed && it.dateKey.length == 10 }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.size }
    }

    /**
     * Computes consecutive check-in days ending today (or yesterday if today hasn't been checked in yet).
     */
    fun calculateCurrentStreak(
        sessions: List<StudySession>,
        tasks: List<StudyTask>,
        todayDateKey: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val activeDates = buildSet {
            sessions.filter { it.status == "COMPLETED" && it.durationMinutes > 0 && it.dateKey.length == 10 }
                .forEach { add(it.dateKey) }
            tasks.filter { it.completed && it.dateKey.length == 10 }
                .forEach { add(it.dateKey) }
        }
        if (activeDates.isEmpty()) return 0

        val startKey = when {
            todayDateKey in activeDates -> todayDateKey
            DateKeyUtils.addDays(todayDateKey, -1, timeZone) in activeDates ->
                DateKeyUtils.addDays(todayDateKey, -1, timeZone)
            else -> return 0
        }

        var streak = 0
        var cursor = startKey
        while (cursor in activeDates && streak < 3650) {
            streak++
            cursor = DateKeyUtils.addDays(cursor, -1, timeZone)
        }
        return streak
    }

    fun buildWeekRings(
        sessions: List<StudySession>,
        tasks: List<StudyTask>,
        dailyGoalMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<DayRingSummary> {
        val minsMap = minutesByDate(sessions)
        val tasksMap = completedTasksByDate(tasks)
        val goal = dailyGoalMinutes.coerceAtLeast(10).toFloat()

        return DateKeyUtils.currentWeekSlots(nowEpochMs, timeZone).map { slot ->
            val mins = minsMap[slot.dateKey] ?: 0
            val doneTasks = tasksMap[slot.dateKey] ?: 0
            val checkedIn = mins > 0 || doneTasks > 0
            val fraction = when {
                mins > 0 -> (mins / goal).coerceIn(0f, 1f)
                doneTasks > 0 -> 0.25f
                else -> 0f
            }
            DayRingSummary(
                dateKey = slot.dateKey,
                shortWeekdayZh = slot.shortWeekdayZh,
                dayOfMonth = slot.dayOfMonth,
                isToday = slot.isToday,
                focusMinutes = mins,
                completedTasks = doneTasks,
                progressFraction = fraction,
                checkedIn = checkedIn
            )
        }
    }
}
