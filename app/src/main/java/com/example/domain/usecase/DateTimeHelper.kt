package com.example.domain.usecase

import com.example.data.local.RepeatOption
import com.example.data.local.TaskEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class CalendarDayInfo(
    val epochDay: Long,
    val dayOfMonth: Int,
    val dayOfWeekShort: String,
    val monthShortDay: String,
    val isToday: Boolean
)

object DateTimeHelper {

    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * Converts local calendar date (YEAR, MONTH, DAY_OF_MONTH) in the specified timezone
     * into a canonical epochDay integer (days since 1970-01-01), independent of UTC offset.
     */
    fun todayEpochDay(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val localCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
        }
        return calendarFieldsToEpochDay(
            year = localCal.get(Calendar.YEAR),
            month = localCal.get(Calendar.MONTH),
            dayOfMonth = localCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun calendarFieldsToEpochDay(year: Int, month: Int, dayOfMonth: Int): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis / MILLIS_PER_DAY
    }

    /**
     * Converts a canonical epochDay into local midnight (00:00:00.000) in the given timezone.
     */
    fun epochDayToMillis(
        epochDay: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        val localCal = Calendar.getInstance(timeZone).apply {
            clear()
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun utcPickerMillisToEpochDay(utcMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return calendarFieldsToEpochDay(
            year = utcCal.get(Calendar.YEAR),
            month = utcCal.get(Calendar.MONTH),
            dayOfMonth = utcCal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun epochDayToUtcPickerMillis(epochDay: Long): Long {
        return epochDay * MILLIS_PER_DAY
    }

    fun addDays(epochDay: Long, days: Int): Long = epochDay + days

    fun addMonths(epochDay: Long, months: Int): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
            add(Calendar.MONTH, months)
        }
        return utcCal.timeInMillis / MILLIS_PER_DAY
    }

    fun formatEpochDay(epochDay: Long): String {
        val formatter = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        return formatter.format(Date(epochDayToMillis(epochDay)))
    }

    fun formatMonthYear(epochDay: Long): String {
        val formatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        return formatter.format(Date(epochDayToMillis(epochDay)))
    }

    fun formatFullDate(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        return formatter.format(Date(nowMillis))
    }

    fun weekDaysFor(
        anchorEpochDay: Long,
        todayEpoch: Long = todayEpochDay()
    ): List<CalendarDayInfo> {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = anchorEpochDay * MILLIS_PER_DAY
        }
        // Align week start to Monday (Mon .. Sun) matching weekly strip design
        val dayOfWeek = utcCal.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
        val mondayEpochDay = anchorEpochDay - offsetFromMonday

        val shortDowFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val monthDayFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        return (0..6).map { offset ->
            val dayEpoch = mondayEpochDay + offset
            val localDate = Date(epochDayToMillis(dayEpoch))
            val dayCal = Calendar.getInstance().apply { time = localDate }
            CalendarDayInfo(
                epochDay = dayEpoch,
                dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                dayOfWeekShort = shortDowFmt.format(localDate),
                monthShortDay = monthDayFmt.format(localDate),
                isToday = dayEpoch == todayEpoch
            )
        }
    }

    fun monthGridFor(
        anchorEpochDay: Long,
        todayEpoch: Long = todayEpochDay()
    ): List<CalendarDayInfo?> {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = anchorEpochDay * MILLIS_PER_DAY
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayEpoch = utcCal.timeInMillis / MILLIS_PER_DAY
        val firstDow = utcCal.get(Calendar.DAY_OF_WEEK)
        val leadingEmpty = if (firstDow == Calendar.SUNDAY) 6 else firstDow - Calendar.MONDAY
        val daysInMonth = utcCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val shortDowFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val monthDayFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        val result = MutableList<CalendarDayInfo?>(leadingEmpty) { null }
        for (i in 0 until daysInMonth) {
            val dayEpoch = firstDayEpoch + i
            val localDate = Date(epochDayToMillis(dayEpoch))
            val dayCal = Calendar.getInstance().apply { time = localDate }
            result.add(
                CalendarDayInfo(
                    epochDay = dayEpoch,
                    dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                    dayOfWeekShort = shortDowFmt.format(localDate),
                    monthShortDay = monthDayFmt.format(localDate),
                    isToday = dayEpoch == todayEpoch
                )
            )
        }
        return result
    }

    fun toDisplayHour(hour24: Int, use24Hour: Boolean = false): Int {
        val safeHour = hour24.coerceIn(0, 23)
        return if (use24Hour) {
            safeHour
        } else {
            when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
        }
    }

    fun toHour24(displayHour: Int, isPm: Boolean, use24Hour: Boolean = false): Int {
        return if (use24Hour) {
            displayHour.coerceIn(0, 23)
        } else {
            val safe12 = displayHour.coerceIn(1, 12)
            when {
                isPm && safe12 < 12 -> safe12 + 12
                !isPm && safe12 == 12 -> 0
                else -> safe12
            }
        }
    }

    fun formatTime(hour: Int, minute: Int, use24Hour: Boolean = false): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        return if (use24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", safeHour, safeMinute)
        } else {
            val amPm = if (safeHour < 12) "AM" else "PM"
            val hour12 = when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
            String.format(Locale.getDefault(), "%02d:%02d %s", hour12, safeMinute, amPm)
        }
    }

    fun formatHourLabel(hour24: Int, use24Hour: Boolean = false): String {
        val safeHour = hour24.coerceIn(0, 23)
        return if (use24Hour) {
            String.format(Locale.getDefault(), "%02d:00", safeHour)
        } else {
            val amPm = if (safeHour < 12) "AM" else "PM"
            val hour12 = when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
            "$hour12 $amPm"
        }
    }

    fun greetingForHour(hourOfDay: Int): String {
        return when (hourOfDay) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }

    fun currentHourAndMinute(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Int, Int> {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun isTaskActiveOnDate(task: TaskEntity, targetEpochDay: Long): Boolean {
        if (task.scheduledDateEpochDay == targetEpochDay) return true
        if (targetEpochDay < task.scheduledDateEpochDay) return false

        val targetCal = Calendar.getInstance().apply {
            timeInMillis = epochDayToMillis(targetEpochDay)
        }
        val anchorCal = Calendar.getInstance().apply {
            timeInMillis = epochDayToMillis(task.scheduledDateEpochDay)
        }

        return when (task.repeatOption) {
            RepeatOption.NEVER -> false
            RepeatOption.DAILY -> true
            RepeatOption.WEEKLY -> {
                val targetDow = targetCal.get(Calendar.DAY_OF_WEEK)
                val days = task.repeatWeekdays.ifEmpty { setOf(anchorCal.get(Calendar.DAY_OF_WEEK)) }
                targetDow in days
            }
            RepeatOption.MONTHLY -> {
                val anchorDay = anchorCal.get(Calendar.DAY_OF_MONTH)
                val targetMonthMax = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                targetCal.get(Calendar.DAY_OF_MONTH) == minOf(anchorDay, targetMonthMax)
            }
        }
    }

    fun nextTriggerMillis(
        task: TaskEntity,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        if (!task.hasAlarm || task.isCompleted) return null

        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochDayToMillis(task.scheduledDateEpochDay, timeZone)
            set(Calendar.HOUR_OF_DAY, task.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, task.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return when (task.repeatOption) {
            RepeatOption.NEVER -> {
                if (candidate.timeInMillis > nowMillis) {
                    candidate.timeInMillis
                } else {
                    val today = todayEpochDay(nowMillis, timeZone)
                    if (task.scheduledDateEpochDay >= today) {
                        candidate.add(Calendar.DAY_OF_YEAR, 1)
                        candidate.timeInMillis
                    } else {
                        null
                    }
                }
            }
            RepeatOption.DAILY -> {
                while (candidate.timeInMillis <= nowMillis) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1)
                }
                candidate.timeInMillis
            }
            RepeatOption.WEEKLY -> {
                val days = task.repeatWeekdays.ifEmpty { setOf(candidate.get(Calendar.DAY_OF_WEEK)) }
                var guard = 0
                while ((candidate.timeInMillis <= nowMillis || candidate.get(Calendar.DAY_OF_WEEK) !in days) && guard < 14) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1)
                    guard++
                }
                candidate.timeInMillis
            }
            RepeatOption.MONTHLY -> {
                val anchorDay = candidate.get(Calendar.DAY_OF_MONTH)
                val targetHour = candidate.get(Calendar.HOUR_OF_DAY)
                val targetMinute = candidate.get(Calendar.MINUTE)
                while (candidate.timeInMillis <= nowMillis) {
                    candidate.set(Calendar.DAY_OF_MONTH, 1)
                    candidate.add(Calendar.MONTH, 1)
                    val maxDay = candidate.getActualMaximum(Calendar.DAY_OF_MONTH)
                    candidate.set(Calendar.DAY_OF_MONTH, minOf(anchorDay, maxDay))
                    candidate.set(Calendar.HOUR_OF_DAY, targetHour)
                    candidate.set(Calendar.MINUTE, targetMinute)
                    candidate.set(Calendar.SECOND, 0)
                    candidate.set(Calendar.MILLISECOND, 0)
                }
                candidate.timeInMillis
            }
        }
    }

    fun formatCountdown(deltaMinutes: Int, isTomorrow: Boolean = false): String {
        if (isTomorrow) {
            val hours = deltaMinutes / 60
            val mins = deltaMinutes % 60
            return when {
                hours > 0 && mins > 0 -> "Tomorrow • in ${hours}h ${mins}m"
                hours > 0 -> "Tomorrow • in ${hours}h"
                else -> "Tomorrow • in ${mins} mins"
            }
        }
        if (deltaMinutes <= 0) return "Starting now"
        if (deltaMinutes < 60) {
            return if (deltaMinutes == 1) "In 1 min" else "In $deltaMinutes mins"
        }
        val hours = deltaMinutes / 60
        val mins = deltaMinutes % 60
        return when {
            mins == 0 -> if (hours == 1) "In 1 hr" else "In $hours hrs"
            hours == 1 -> "In 1 hr $mins mins"
            else -> "In $hours hrs $mins mins"
        }
    }
}
