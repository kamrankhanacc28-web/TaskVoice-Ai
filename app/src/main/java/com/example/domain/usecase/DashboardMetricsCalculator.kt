package com.example.domain.usecase

import com.example.data.local.TaskEntity
import com.example.domain.model.DailyProgressInfo
import com.example.domain.model.NextAlarmInfo
import java.util.concurrent.TimeUnit

object DashboardMetricsCalculator {

    fun calculateDailyProgress(tasks: List<TaskEntity>): DailyProgressInfo {
        val total = tasks.size
        val completed = tasks.count { it.isCompleted }
        val pending = (total - completed).coerceAtLeast(0)
        val percentage = if (total == 0) 0 else ((completed * 100f) / total).toInt().coerceIn(0, 100)
        return DailyProgressInfo(
            completedCount = completed,
            pendingCount = pending,
            totalCount = total,
            percentage = percentage
        )
    }

    fun calculateNextAlarm(
        tasks: List<TaskEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        use24Hour: Boolean = false
    ): NextAlarmInfo? {
        val activeAlarmTasks = tasks.filter { !it.isCompleted && it.hasAlarm }
        if (activeAlarmTasks.isEmpty()) return null

        val nextEntry = activeAlarmTasks
            .mapNotNull { task ->
                val triggerMillis = DateTimeHelper.nextTriggerMillis(task, nowMillis)
                triggerMillis?.let { task to it }
            }
            .minByOrNull { it.second }
            ?: return null

        val (task, triggerMillis) = nextEntry
        val deltaMillis = (triggerMillis - nowMillis).coerceAtLeast(0L)
        val deltaMinutes = ((deltaMillis + 59_999L) / 60_000L).toInt()
        val todayEpochDay = DateTimeHelper.todayEpochDay(nowMillis)
        val triggerEpochDay = DateTimeHelper.todayEpochDay(triggerMillis)
        val dayDiff = (triggerEpochDay - todayEpochDay).toInt()

        val countdownText = when {
            dayDiff == 0 -> DateTimeHelper.formatCountdown(deltaMinutes, isTomorrow = false)
            dayDiff == 1 -> DateTimeHelper.formatCountdown(deltaMinutes, isTomorrow = true)
            else -> "On ${DateTimeHelper.formatEpochDay(triggerEpochDay)}"
        }

        return NextAlarmInfo(
            taskId = task.id,
            timeFormatted = DateTimeHelper.formatTime(task.hour, task.minute, use24Hour),
            title = task.title,
            countdownText = countdownText,
            isTomorrow = dayDiff == 1
        )
    }
}
