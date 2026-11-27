package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val hour: Int,
    val minute: Int,
    val isCompleted: Boolean = false,
    val hasAlarm: Boolean = true,
    val isRecurring: Boolean = false,
    val category: TaskCategory = TaskCategory.ROUTINE,
    val notes: String = "",
    val scheduledDateEpochDay: Long,
    val repeatOption: RepeatOption = RepeatOption.NEVER,
    val repeatWeekdays: Set<Int> = emptySet(),
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val voiceAnnouncementEnabled: Boolean = true,
    val language: TaskLanguage = TaskLanguage.ENGLISH,
    val snoozeUntilMillis: Long? = null,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val routineId: Long? = null
)
