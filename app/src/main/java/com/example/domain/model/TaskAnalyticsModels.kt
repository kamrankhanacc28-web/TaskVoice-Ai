package com.example.domain.model

import com.example.data.local.TaskEntity

enum class HistoryTimeFilter(val label: String) {
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month")
}

enum class TaskRecordStatus(val label: String) {
    COMPLETED("Completed"),
    PENDING("Pending"),
    MISSED("Missed")
}

data class TaskHistoryItem(
    val task: TaskEntity,
    val evaluationEpochDay: Long,
    val status: TaskRecordStatus,
    val scheduledTimeFormatted: String,
    val secondaryStatusText: String,
    val dateLabel: String
)

data class WeeklyProductivityPoint(
    val epochDay: Long,
    val dayShortLabel: String,
    val completedCount: Int,
    val isToday: Boolean
)

data class TaskHistoryAnalytics(
    val filter: HistoryTimeFilter = HistoryTimeFilter.TODAY,
    val totalTasks: Int = 0,
    val completedCount: Int = 0,
    val pendingCount: Int = 0,
    val missedCount: Int = 0,
    val completionPercentage: Int = 0,
    val weeklyBars: List<WeeklyProductivityPoint> = emptyList(),
    val historyItems: List<TaskHistoryItem> = emptyList()
)
