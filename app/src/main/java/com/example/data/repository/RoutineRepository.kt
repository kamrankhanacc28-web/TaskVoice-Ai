package com.example.data.repository

import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RepeatOption
import com.example.data.local.RoutineDao
import com.example.data.local.RoutinePeriod
import com.example.data.local.RoutineSectionEntity
import com.example.data.local.TaskDao
import com.example.data.local.TaskVoiceDatabase
import com.example.data.reminder.TaskReminderScheduler
import com.example.domain.usecase.DateTimeHelper
import com.example.domain.usecase.RoutineManagerLogic
import kotlinx.coroutines.flow.Flow

interface RoutineRepository {
    fun observeSections(): Flow<List<RoutineSectionEntity>>
    fun observeAllRoutines(): Flow<List<DailyRoutineEntity>>
    suspend fun ensureDefaultSections()
    suspend fun saveRoutine(routine: DailyRoutineEntity): Long
    suspend fun toggleRoutineEnabled(routine: DailyRoutineEntity)
    suspend fun toggleSectionEnabled(period: RoutinePeriod, enabled: Boolean)
    suspend fun updateSectionRepeat(
        period: RoutinePeriod,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>
    )
    suspend fun toggleRoutineCompletion(routine: DailyRoutineEntity, todayEpochDay: Long = DateTimeHelper.todayEpochDay())
    suspend fun moveRoutine(routine: DailyRoutineEntity, moveUp: Boolean)
    suspend fun deleteRoutine(routineId: Long)
    suspend fun refreshAllRoutineReminders()
}

class RoomRoutineRepository(
    private val routineDao: RoutineDao,
    private val taskDao: TaskDao,
    private val reminderScheduler: TaskReminderScheduler? = null
) : RoutineRepository {

    override fun observeSections(): Flow<List<RoutineSectionEntity>> =
        routineDao.observeSections()

    override fun observeAllRoutines(): Flow<List<DailyRoutineEntity>> =
        routineDao.observeAllRoutines()

    override suspend fun ensureDefaultSections() {
        routineDao.insertSectionsIfMissing(TaskVoiceDatabase.defaultRoutineSections())
    }

    override suspend fun saveRoutine(routine: DailyRoutineEntity): Long {
        ensureDefaultSections()
        val persisted = if (routine.id == 0L) {
            val nextOrder = routineDao.nextSortOrderForPeriod(routine.period)
            val withOrder = routine.copy(sortOrder = nextOrder)
            val id = routineDao.insertRoutine(withOrder)
            withOrder.copy(id = id)
        } else {
            val existing = routineDao.getRoutineById(routine.id)
            val merged = routine.copy(
                lastCompletedEpochDay = existing?.lastCompletedEpochDay ?: routine.lastCompletedEpochDay,
                createdAtMillis = existing?.createdAtMillis ?: routine.createdAtMillis
            )
            routineDao.updateRoutine(merged)
            merged
        }

        val section = routineDao.getSection(persisted.period)
            ?: RoutineSectionEntity(period = persisted.period)
        RoutineManagerLogic.syncRoutineReminder(
            routine = persisted,
            section = section,
            taskDao = taskDao,
            reminderScheduler = reminderScheduler
        )
        return persisted.id
    }

    override suspend fun toggleRoutineEnabled(routine: DailyRoutineEntity) {
        val updated = routine.copy(isEnabled = !routine.isEnabled)
        routineDao.updateRoutine(updated)
        val section = routineDao.getSection(updated.period)
            ?: RoutineSectionEntity(period = updated.period)
        RoutineManagerLogic.syncRoutineReminder(
            routine = updated,
            section = section,
            taskDao = taskDao,
            reminderScheduler = reminderScheduler
        )
    }

    override suspend fun toggleSectionEnabled(period: RoutinePeriod, enabled: Boolean) {
        ensureDefaultSections()
        val existing = routineDao.getSection(period) ?: RoutineSectionEntity(period = period)
        val updatedSection = existing.copy(isEnabled = enabled)
        routineDao.upsertSection(updatedSection)

        val routinesInPeriod = routineDao.getAllRoutinesSnapshot().filter { it.period == period }
        routinesInPeriod.forEach { routine ->
            RoutineManagerLogic.syncRoutineReminder(
                routine = routine,
                section = updatedSection,
                taskDao = taskDao,
                reminderScheduler = reminderScheduler
            )
        }
    }

    override suspend fun updateSectionRepeat(
        period: RoutinePeriod,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>
    ) {
        ensureDefaultSections()
        val existing = routineDao.getSection(period) ?: RoutineSectionEntity(period = period)
        val effectiveRepeat = if (repeatOption == RepeatOption.WEEKLY && repeatWeekdays.size == 7) {
            RepeatOption.DAILY
        } else {
            repeatOption
        }
        val updatedSection = existing.copy(
            repeatOption = effectiveRepeat,
            repeatWeekdays = repeatWeekdays
        )
        routineDao.upsertSection(updatedSection)

        val routinesInPeriod = routineDao.getAllRoutinesSnapshot().filter { it.period == period }
        val updatedRoutines = routinesInPeriod.map { routine ->
            routine.copy(
                repeatOption = effectiveRepeat,
                repeatWeekdays = repeatWeekdays
            )
        }
        if (updatedRoutines.isNotEmpty()) {
            routineDao.updateRoutines(updatedRoutines)
            updatedRoutines.forEach { routine ->
                RoutineManagerLogic.syncRoutineReminder(
                    routine = routine,
                    section = updatedSection,
                    taskDao = taskDao,
                    reminderScheduler = reminderScheduler
                )
            }
        }
    }

    override suspend fun toggleRoutineCompletion(
        routine: DailyRoutineEntity,
        todayEpochDay: Long
    ) {
        val wasCompletedToday = RoutineManagerLogic.isRoutineCompletedToday(routine, todayEpochDay)
        val updated = routine.copy(
            lastCompletedEpochDay = if (wasCompletedToday) null else todayEpochDay
        )
        routineDao.updateRoutine(updated)
        val section = routineDao.getSection(updated.period)
            ?: RoutineSectionEntity(period = updated.period)
        RoutineManagerLogic.syncRoutineReminder(
            routine = updated,
            section = section,
            taskDao = taskDao,
            reminderScheduler = reminderScheduler,
            todayEpochDay = todayEpochDay
        )
    }

    override suspend fun moveRoutine(routine: DailyRoutineEntity, moveUp: Boolean) {
        val periodItems = routineDao.getAllRoutinesSnapshot()
            .filter { it.period == routine.period }
            .sortedWith(
                compareBy<DailyRoutineEntity> { it.sortOrder }
                    .thenBy { it.hour }
                    .thenBy { it.minute }
                    .thenBy { it.id }
            )
            .toMutableList()

        val index = periodItems.indexOfFirst { it.id == routine.id }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in periodItems.indices) return

        val swapped = periodItems.removeAt(index)
        periodItems.add(targetIndex, swapped)
        val reindexed = periodItems.mapIndexed { idx, item ->
            item.copy(sortOrder = idx)
        }
        routineDao.updateRoutines(reindexed)
    }

    override suspend fun deleteRoutine(routineId: Long) {
        val existingTask = taskDao.getTaskByRoutineId(routineId)
        if (existingTask != null) {
            reminderScheduler?.cancel(existingTask.id)
            taskDao.deleteTaskById(existingTask.id)
        }
        routineDao.deleteRoutineById(routineId)
    }

    override suspend fun refreshAllRoutineReminders() {
        ensureDefaultSections()
        RoutineManagerLogic.syncAllRoutines(
            routineDao = routineDao,
            taskDao = taskDao,
            reminderScheduler = reminderScheduler
        )
    }
}
