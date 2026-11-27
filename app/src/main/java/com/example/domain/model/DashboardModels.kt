package com.example.domain.model

data class NextAlarmInfo(
    val taskId: Long,
    val timeFormatted: String,
    val title: String,
    val countdownText: String,
    val isTomorrow: Boolean = false
)

data class DailyProgressInfo(
    val completedCount: Int,
    val pendingCount: Int,
    val totalCount: Int,
    val percentage: Int
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

sealed interface VoiceActionResult {
    data class TaskCreated(val title: String, val formattedTime: String) : VoiceActionResult
    data class TaskCompleted(val title: String) : VoiceActionResult
    data class NavigateTo(val destination: VoiceNavigationTarget) : VoiceActionResult
    data class NeedsClarification(val message: String) : VoiceActionResult
}

enum class VoiceNavigationTarget {
    HOME, ROUTINES, SCHEDULE, HISTORY, SETTINGS, ADD_TASK
}
