package com.example.domain.usecase

import com.example.data.local.RepeatOption
import com.example.data.local.TaskEntity
import com.example.domain.model.HistoryTimeFilter
import com.example.domain.model.TaskHistoryAnalytics
import com.example.domain.model.TaskHistoryItem
import com.example.domain.model.TaskRecordStatus
import com.example.domain.model.WeeklyProductivityPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object TaskAnalyticsCalculator {

    fun dateRangeForFilter(
        filter: HistoryTimeFilter,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): LongRange {
        val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis, timeZone)
        return when (filter) {
            HistoryTimeFilter.TODAY -> todayEpoch..todayEpoch
            HistoryTimeFilter.THIS_WEEK -> {
                val week = DateTimeHelper.weekDaysFor(todayEpoch, todayEpoch)
                week.first().epochDay..week.last().epochDay
            }
            HistoryTimeFilter.THIS_MONTH -> {
                val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH)
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val startEpoch = DateTimeHelper.calendarFieldsToEpochDay(year, month, 1)
                val endEpoch = DateTimeHelper.calendarFieldsToEpochDay(year, month, lastDay)
                startEpoch..endEpoch
            }
        }
    }

    fun weekMillisBounds(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long> {
        val weekRange = dateRangeForFilter(HistoryTimeFilter.THIS_WEEK, nowMillis, timeZone)
        val startMillis = DateTimeHelper.epochDayToMillis(weekRange.first, timeZone)
        val endMillis = DateTimeHelper.epochDayToMillis(weekRange.last + 1L, timeZone) - 1L
        return startMillis to endMillis
    }

    fun resolveTaskEvaluationAndStatus(
        task: TaskEntity,
        range: LongRange,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, TaskRecordStatus>? {
        val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis, timeZone)

        val evaluationEpochDay = if (task.repeatOption == RepeatOption.NEVER) {
            if (task.scheduledDateEpochDay !in range) return null
            task.scheduledDateEpochDay
        } else {
            val activeDays = (range.first..range.last).filter { day ->
                DateTimeHelper.isTaskActiveOnDate(task, day)
            }
            if (activeDays.isEmpty()) return null
            when {
                todayEpoch in activeDays -> todayEpoch
                activeDays.any { it > todayEpoch } -> activeDays.first { it > todayEpoch }
                else -> activeDays.last()
            }
        }

        val status = when {
            task.isCompleted -> TaskRecordStatus.COMPLETED
            isPastScheduledTime(evaluationEpochDay, task.hour, task.minute, nowMillis, timeZone) ->
                TaskRecordStatus.MISSED
            else -> TaskRecordStatus.PENDING
        }

        return evaluationEpochDay to status
    }

    fun buildAnalytics(
        filter: HistoryTimeFilter,
        rangeTasks: List<TaskEntity>,
        weekCompletedTasks: List<TaskEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        use24HourFormat: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): TaskHistoryAnalytics {
        val range = dateRangeForFilter(filter, nowMillis, timeZone)
        val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis, timeZone)

        val items = rangeTasks
            .mapNotNull { task ->
                val (evalDay, status) = resolveTaskEvaluationAndStatus(
                    task = task,
                    range = range,
                    nowMillis = nowMillis,
                    timeZone = timeZone
                ) ?: return@mapNotNull null

                val scheduledTimeFormatted = DateTimeHelper.formatTime(
                    hour = task.hour,
                    minute = task.minute,
                    use24Hour = use24HourFormat
                )

                val secondaryStatusText = when (status) {
                    TaskRecordStatus.COMPLETED -> formatCompletionTimestamp(
                        completedAtMillis = task.completedAtMillis,
                        todayEpoch = todayEpoch,
                        use24Hour = use24HourFormat,
                        timeZone = timeZone
                    )
                    TaskRecordStatus.MISSED -> TaskRecordStatus.MISSED.label
                    TaskRecordStatus.PENDING -> TaskRecordStatus.PENDING.label
                }

                val dateLabel = if (evalDay == todayEpoch) {
                    "Today"
                } else {
                    formatShortMonthDay(evalDay, timeZone)
                }

                TaskHistoryItem(
                    task = task,
                    evaluationEpochDay = evalDay,
                    status = status,
                    scheduledTimeFormatted = scheduledTimeFormatted,
                    secondaryStatusText = secondaryStatusText,
                    dateLabel = dateLabel
                )
            }
            .sortedWith(
                if (filter == HistoryTimeFilter.TODAY) {
                    compareBy<TaskHistoryItem> { it.task.hour }
                        .thenBy { it.task.minute }
                        .thenBy { it.task.id }
                } else {
                    compareByDescending<TaskHistoryItem> { it.evaluationEpochDay }
                        .thenBy { it.task.hour }
                        .thenBy { it.task.minute }
                        .thenBy { it.task.id }
                }
            )

        val completedCount = items.count { it.status == TaskRecordStatus.COMPLETED }
        val pendingCount = items.count { it.status == TaskRecordStatus.PENDING }
        val missedCount = items.count { it.status == TaskRecordStatus.MISSED }
        val totalTasks = items.size
        val completionPercentage = if (totalTasks == 0) {
            0
        } else {
            ((completedCount * 100f) / totalTasks).roundToInt().coerceIn(0, 100)
        }

        val weeklyBars = buildWeeklyBars(
            weekCompletedTasks = weekCompletedTasks,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        return TaskHistoryAnalytics(
            filter = filter,
            totalTasks = totalTasks,
            completedCount = completedCount,
            pendingCount = pendingCount,
            missedCount = missedCount,
            completionPercentage = completionPercentage,
            weeklyBars = weeklyBars,
            historyItems = items
        )
    }

    fun buildWeeklyBars(
        weekCompletedTasks: List<TaskEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<WeeklyProductivityPoint> {
        val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis, timeZone)
        val weekDays = DateTimeHelper.weekDaysFor(todayEpoch, todayEpoch)
        val weekEpochSet = weekDays.map { it.epochDay }.toSet()

        val countsByEpochDay = mutableMapOf<Long, Int>()
        weekCompletedTasks
            .asSequence()
            .filter { it.isCompleted }
            .distinctBy { it.id }
            .forEach { task ->
                val completionDay = task.completedAtMillis?.let {
                    DateTimeHelper.todayEpochDay(it, timeZone)
                } ?: task.scheduledDateEpochDay
                if (completionDay in weekEpochSet) {
                    countsByEpochDay[completionDay] = (countsByEpochDay[completionDay] ?: 0) + 1
                }
            }

        return weekDays.map { day ->
            WeeklyProductivityPoint(
                epochDay = day.epochDay,
                dayShortLabel = day.dayOfWeekShort,
                completedCount = countsByEpochDay[day.epochDay] ?: 0,
                isToday = day.isToday
            )
        }
    }

    private fun isPastScheduledTime(
        evalEpochDay: Long,
        hour: Int,
        minute: Int,
        nowMillis: Long,
        timeZone: TimeZone
    ): Boolean {
        val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis, timeZone)
        if (evalEpochDay < todayEpoch) return true
        if (evalEpochDay > todayEpoch) return false
        val scheduledMillis = DateTimeHelper.epochDayToMillis(evalEpochDay, timeZone) +
            (hour.coerceIn(0, 23) * 60L + minute.coerceIn(0, 59)) * 60_000L
        return scheduledMillis < nowMillis
    }

    private fun formatCompletionTimestamp(
        completedAtMillis: Long?,
        todayEpoch: Long,
        use24Hour: Boolean,
        timeZone: TimeZone
    ): String {
        if (completedAtMillis == null) return TaskRecordStatus.COMPLETED.label
        val completedCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = completedAtMillis
        }
        val formattedTime = DateTimeHelper.formatTime(
            hour = completedCal.get(Calendar.HOUR_OF_DAY),
            minute = completedCal.get(Calendar.MINUTE),
            use24Hour = use24Hour
        )
        val completedDay = DateTimeHelper.todayEpochDay(completedAtMillis, timeZone)
        return if (completedDay == todayEpoch) {
            formattedTime
        } else {
            "${formatShortMonthDay(completedDay, timeZone)}, $formattedTime"
        }
    }

    private fun formatShortMonthDay(epochDay: Long, timeZone: TimeZone): String {
        val formatter = SimpleDateFormat("MMM d", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(DateTimeHelper.epochDayToMillis(epochDay, timeZone)))
    }
}
