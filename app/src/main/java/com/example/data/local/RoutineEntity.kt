package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RoutinePeriod(
    val title: String,
    val timeWindowLabel: String,
    val defaultHour: Int,
    val defaultMinute: Int
) {
    MORNING("Morning Routine", "6:00 AM - 11:59 AM", 7, 0),
    AFTERNOON("Afternoon Routine", "12:00 PM - 4:59 PM", 14, 0),
    EVENING("Evening Routine", "5:00 PM - 8:59 PM", 18, 0),
    NIGHT("Night Routine", "9:00 PM - 5:59 AM", 22, 0);

    companion object {
        fun forHour(hour24: Int): RoutinePeriod = when (hour24.coerceIn(0, 23)) {
            in 6..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

@Entity(tableName = "routine_sections")
data class RoutineSectionEntity(
    @PrimaryKey val period: RoutinePeriod,
    val isEnabled: Boolean = true,
    val repeatOption: RepeatOption = RepeatOption.DAILY,
    val repeatWeekdays: Set<Int> = WeekdayHelper.defaultWeeklyDays
)

@Entity(tableName = "daily_routines")
data class DailyRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val period: RoutinePeriod = RoutinePeriod.MORNING,
    val hour: Int,
    val minute: Int,
    val sortOrder: Int = 0,
    val isEnabled: Boolean = true,
    val hasAlarm: Boolean = true,
    val voiceAnnouncementEnabled: Boolean = true,
    val language: TaskLanguage = TaskLanguage.ENGLISH,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: TaskCategory = TaskCategory.ROUTINE,
    val repeatOption: RepeatOption = RepeatOption.DAILY,
    val repeatWeekdays: Set<Int> = WeekdayHelper.defaultWeeklyDays,
    val lastCompletedEpochDay: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
