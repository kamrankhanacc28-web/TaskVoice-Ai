package com.example.domain.model

import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import kotlinx.serialization.Serializable

@Serializable
data class RecentVoiceCommand(
    val id: Long,
    val commandText: String,
    val language: TaskLanguage = TaskLanguage.ENGLISH,
    val outcomeSummary: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val succeeded: Boolean = true
)

enum class VoiceStatusMode {
    READY,
    LISTENING,
    PROCESSING,
    ERROR
}

enum class VoiceScheduleFilter {
    TODAY,
    TOMORROW,
    UPCOMING
}

data class VoiceRecognitionCapability(
    val isOnDeviceSupported: Boolean = false,
    val isSystemRecognizerAvailable: Boolean = false,
    val englishOfflineSupported: Boolean? = null,
    val urduOfflineSupported: Boolean? = null,
    val detailMessage: String = ""
) {
    fun isLanguageOfflineSupported(language: TaskLanguage): Boolean? = when (language) {
        TaskLanguage.ENGLISH -> englishOfflineSupported
        TaskLanguage.URDU -> urduOfflineSupported
        TaskLanguage.PASHTO -> false
    }
}

sealed interface VoiceConfirmationState {
    data class CreateTask(
        val title: String,
        val scheduledDateEpochDay: Long,
        val hour: Int,
        val minute: Int,
        val category: TaskCategory,
        val priority: TaskPriority = TaskPriority.MEDIUM,
        val hasAlarm: Boolean = true,
        val language: TaskLanguage = TaskLanguage.ENGLISH,
        val existingDuplicateTaskId: Long? = null
    ) : VoiceConfirmationState

    data class CompleteTask(
        val query: String,
        val matchingTasks: List<TaskEntity>,
        val selectedTaskId: Long?
    ) : VoiceConfirmationState

    data class RescheduleTask(
        val query: String,
        val matchingTasks: List<TaskEntity>,
        val selectedTaskId: Long?,
        val suggestedEpochDay: Long,
        val suggestedHour: Int,
        val suggestedMinute: Int,
        val suggestionReason: String
    ) : VoiceConfirmationState

    data class StartFocusTimer(
        val durationMinutes: Int,
        val label: String
    ) : VoiceConfirmationState

    data class ScheduleOverview(
        val title: String,
        val filter: VoiceScheduleFilter,
        val targetEpochDay: Long?,
        val tasks: List<TaskEntity>
    ) : VoiceConfirmationState

    data class TaskStatusOverview(
        val title: String,
        val showCompleted: Boolean,
        val tasks: List<TaskEntity>
    ) : VoiceConfirmationState

    data class ProductivityOverview(
        val title: String,
        val subtitle: String,
        val completedCount: Int,
        val pendingCount: Int,
        val totalCount: Int,
        val percentage: Int,
        val navigationTarget: VoiceNavigationTarget
    ) : VoiceConfirmationState

    data class AmbiguousCommand(
        val rawText: String,
        val reason: String,
        val suggestions: List<String>
    ) : VoiceConfirmationState

    data class ErrorFeedback(
        val title: String,
        val message: String,
        val canRetryPermission: Boolean = false,
        val canOpenAppSettings: Boolean = false,
        val canAllowSystemFallback: Boolean = false
    ) : VoiceConfirmationState
}
