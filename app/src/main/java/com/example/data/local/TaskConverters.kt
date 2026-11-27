package com.example.data.local

import androidx.room.TypeConverter

class TaskConverters {
    @TypeConverter
    fun fromCategory(category: TaskCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): TaskCategory =
        runCatching { TaskCategory.valueOf(value) }.getOrDefault(TaskCategory.ROUTINE)

    @TypeConverter
    fun fromRepeatOption(option: RepeatOption): String = option.name

    @TypeConverter
    fun toRepeatOption(value: String): RepeatOption =
        runCatching { RepeatOption.valueOf(value) }.getOrDefault(RepeatOption.NEVER)

    @TypeConverter
    fun fromPriority(priority: TaskPriority): String = priority.name

    @TypeConverter
    fun toPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.MEDIUM)

    @TypeConverter
    fun fromLanguage(language: TaskLanguage): String = language.name

    @TypeConverter
    fun toLanguage(value: String): TaskLanguage =
        runCatching { TaskLanguage.valueOf(value) }.getOrDefault(TaskLanguage.ENGLISH)

    @TypeConverter
    fun fromWeekdays(days: Set<Int>): String =
        days.sorted().joinToString(",")

    @TypeConverter
    fun toWeekdays(value: String): Set<Int> =
        if (value.isBlank()) {
            emptySet()
        } else {
            value.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }
                .toSet()
        }

    @TypeConverter
    fun fromRoutinePeriod(period: RoutinePeriod): String = period.name

    @TypeConverter
    fun toRoutinePeriod(value: String): RoutinePeriod =
        runCatching { RoutinePeriod.valueOf(value) }.getOrDefault(RoutinePeriod.MORNING)
}
