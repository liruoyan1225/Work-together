package com.example.domain.logic

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Timezone-safe calendar date key helpers (minSdk 24 compatible without desugaring).
 * All user daily rings, streaks, and tasks group by the user's local calendar date YYYY-MM-DD.
 */
object DateKeyUtils {

    data class WeekDaySlot(
        val dateKey: String,
        val shortWeekdayZh: String,
        val dayOfMonth: Int,
        val isToday: Boolean
    )

    private val weekdayLabelsZh = listOf("一", "二", "三", "四", "五", "六", "日")

    fun todayKey(
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowEpochMs }
        return formatCalendar(cal)
    }

    fun formatCalendar(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun addDays(dateKey: String, deltaDays: Int, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = parseDateKey(dateKey, timeZone)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatCalendar(cal)
    }

    fun parseDateKey(dateKey: String, timeZone: TimeZone = TimeZone.getDefault()): Calendar {
        val parts = dateKey.split("-")
        val cal = Calendar.getInstance(timeZone).apply {
            clear()
            if (parts.size == 3) {
                set(Calendar.YEAR, parts[0].toIntOrNull() ?: 2026)
                set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
                set(Calendar.DAY_OF_MONTH, parts[2].toIntOrNull() ?: 1)
            }
        }
        return cal
    }

    /**
     * Returns the 7 Monday..Sunday slots for the week containing [nowEpochMs].
     */
    fun currentWeekSlots(
        nowEpochMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<WeekDaySlot> {
        val todayCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowEpochMs }
        val todayStr = formatCalendar(todayCal)

        val mondayCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            val dow = get(Calendar.DAY_OF_WEEK)
            // Calendar.MONDAY == 2 ... Calendar.SATURDAY == 7, Calendar.SUNDAY == 1
            val offsetFromMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
            add(Calendar.DAY_OF_MONTH, -offsetFromMonday)
        }

        return (0..6).map { index ->
            val slotCal = (mondayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }
            val key = formatCalendar(slotCal)
            WeekDaySlot(
                dateKey = key,
                shortWeekdayZh = weekdayLabelsZh[index],
                dayOfMonth = slotCal.get(Calendar.DAY_OF_MONTH),
                isToday = key == todayStr
            )
        }
    }

    fun formatMinutesCompact(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours == 0 -> "${mins}m"
            mins == 0 -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }
}
