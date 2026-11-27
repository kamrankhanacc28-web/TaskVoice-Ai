package com.example.domain.usecase

import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RepeatOption
import com.example.data.local.RoutineDao
import com.example.data.local.RoutinePeriod
import com.example.data.local.RoutineSectionEntity
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.WeekdayHelper
import com.example.data.reminder.TaskReminderScheduler
import com.example.domain.model.RoutineProgressSummary
import com.example.domain.model.RoutineSectionGroup
import kotlin.math.roundToInt

object RoutineManagerLogic {

    fun isRoutineCompletedToday(
        routine: DailyRoutineEntity,
        todayEpochDay: Long
    ): Boolean = routine.lastCompletedEpochDay == todayEpochDay

    fun calculateProgress(
        sections: List<RoutineSectionEntity>,
        routines: List<DailyRoutineEntity>,
        todayEpochDay: Long
    ): RoutineProgressSummary {
        val sectionEnabledMap = sections.associate { it.period to it.isEnabled }
        val activeRoutines = routines.filter { routine ->
            routine.isEnabled && (sectionEnabledMap[routine.period] ?: true)
        }
        val total = activeRoutines.size
        val completed = activeRoutines.count { isRoutineCompletedToday(it, todayEpochDay) }
        val percentage = if (total == 0) {
            0
        } else {
            ((completed * 100f) / total).roundToInt().coerceIn(0, 100)
        }
        return RoutineProgressSummary(
            completedCount = completed,
            totalCount = total,
            percentage = percentage
        )
    }

    fun buildSectionGroups(
        sections: List<RoutineSectionEntity>,
        routines: List<DailyRoutineEntity>,
        todayEpochDay: Long
    ): List<RoutineSectionGroup> {
        val sectionMap = sections.associateBy { it.period }
        val groupedRoutines = routines
            .sortedWith(
                compareBy<DailyRoutineEntity> { it.sortOrder }
                    .thenBy { it.hour }
                    .thenBy { it.minute }
                    .thenBy { it.id }
            )
            .groupBy { it.period }

        return RoutinePeriod.entries.map { period ->
            val section = sectionMap[period] ?: RoutineSectionEntity(
                period = period,
                isEnabled = true,
                repeatOption = RepeatOption.DAILY,
                repeatWeekdays = WeekdayHelper.allDays
            )
            val periodRoutines = groupedRoutines[period].orEmpty()
            val completedCount = periodRoutines.count {
                it.isEnabled && isRoutineCompletedToday(it, todayEpochDay)
            }
            RoutineSectionGroup(
                period = period,
                section = section,
                routines = periodRoutines,
                completedCount = completedCount
            )
        }
    }

    suspend fun syncRoutineReminder(
        routine: DailyRoutineEntity,
        section: RoutineSectionEntity,
        taskDao: TaskDao,
        reminderScheduler: TaskReminderScheduler?,
        todayEpochDay: Long = DateTimeHelper.todayEpochDay()
    ) {
        val existingTask = taskDao.getTaskByRoutineId(routine.id)
        val effectiveEnabled = section.isEnabled && routine.isEnabled

        if (!effectiveEnabled) {
            if (existingTask != null) {
                reminderScheduler?.cancel(existingTask.id)
                if (!existingTask.isCompleted) {
                    taskDao.deleteTaskById(existingTask.id)
                } else {
                    taskDao.updateTask(existingTask.copy(hasAlarm = false))
                }
            }
            return
        }

        val effectiveRepeatOption = routine.repeatOption
        val effectiveWeekdays = when (effectiveRepeatOption) {
            RepeatOption.WEEKLY -> routine.repeatWeekdays.ifEmpty {
                section.repeatWeekdays.ifEmpty { WeekdayHelper.allDays }
            }
            else -> emptySet()
        }

        val isCompletedToday = isRoutineCompletedToday(routine, todayEpochDay)
        val completedAt = if (isCompletedToday) {
            existingTask?.completedAtMillis ?: System.currentTimeMillis()
        } else {
            null
        }

        val taskToPersist = if (existingTask != null) {
            existingTask.copy(
                title = routine.title,
                notes = routine.notes,
                hour = routine.hour,
                minute = routine.minute,
                isCompleted = isCompletedToday,
                completedAtMillis = completedAt,
                hasAlarm = routine.hasAlarm,
                isRecurring = effectiveRepeatOption != RepeatOption.NEVER,
                repeatOption = effectiveRepeatOption,
                repeatWeekdays = effectiveWeekdays,
                priority = routine.priority,
                voiceAnnouncementEnabled = routine.voiceAnnouncementEnabled,
                language = routine.language,
                category = routine.category,
                scheduledDateEpochDay = if (effectiveRepeatOption == RepeatOption.NEVER) {
                    existingTask.scheduledDateEpochDay
                } else {
                    minOf(existingTask.scheduledDateEpochDay, todayEpochDay)
                },
                routineId = routine.id
            )
        } else {
            TaskEntity(
                title = routine.title,
                notes = routine.notes,
                hour = routine.hour,
                minute = routine.minute,
                isCompleted = isCompletedToday,
                completedAtMillis = completedAt,
                hasAlarm = routine.hasAlarm,
                isRecurring = effectiveRepeatOption != RepeatOption.NEVER,
                repeatOption = effectiveRepeatOption,
                repeatWeekdays = effectiveWeekdays,
                priority = routine.priority,
                voiceAnnouncementEnabled = routine.voiceAnnouncementEnabled,
                language = routine.language,
                category = routine.category,
                scheduledDateEpochDay = todayEpochDay,
                routineId = routine.id
            )
        }

        val savedTask = if (taskToPersist.id == 0L) {
            val newId = taskDao.insertTask(taskToPersist)
            taskToPersist.copy(id = newId)
        } else {
            taskDao.updateTask(taskToPersist)
            taskToPersist
        }

        if (savedTask.hasAlarm && !savedTask.isCompleted) {
            reminderScheduler?.scheduleOrUpdate(savedTask)
        } else {
            reminderScheduler?.cancel(savedTask.id)
        }
    }

    suspend fun syncAllRoutines(
        routineDao: RoutineDao,
        taskDao: TaskDao,
        reminderScheduler: TaskReminderScheduler?,
        todayEpochDay: Long = DateTimeHelper.todayEpochDay()
    ) {
        val sections = routineDao.getSectionsSnapshot().associateBy { it.period }
        val routines = routineDao.getAllRoutinesSnapshot()
        val validRoutineIds = routines.map { it.id }.toSet()

        // Clean up any orphaned generated tasks from deleted routines
        taskDao.getRoutineLinkedTasks().forEach { linkedTask ->
            val rId = linkedTask.routineId
            if (rId == null || rId !in validRoutineIds) {
                reminderScheduler?.cancel(linkedTask.id)
                taskDao.deleteTaskById(linkedTask.id)
            }
        }

        routines.forEach { routine ->
            val section = sections[routine.period] ?: RoutineSectionEntity(period = routine.period)
            syncRoutineReminder(
                routine = routine,
                section = section,
                taskDao = taskDao,
                reminderScheduler = reminderScheduler,
                todayEpochDay = todayEpochDay
            )
        }
    }
}
