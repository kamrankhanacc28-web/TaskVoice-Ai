package com.example.data.repository

import com.example.data.local.RepeatOption
import com.example.data.local.RoutineDao
import com.example.data.local.TaskCategory
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.TaskVoiceDatabase
import com.example.data.reminder.TaskReminderScheduler
import com.example.domain.usecase.DateTimeHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

interface TaskRepository {
    fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>>
    fun observeAllTasks(): Flow<List<TaskEntity>>
    fun observeCompletedTasks(): Flow<List<TaskEntity>>
    fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>>
    fun observeCompletedTasksForWeek(
        startMillis: Long,
        endMillis: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<TaskEntity>>
    suspend fun getTaskById(taskId: Long): TaskEntity?
    suspend fun saveTask(task: TaskEntity): Long
    suspend fun toggleTaskCompletion(task: TaskEntity)
    suspend fun toggleTaskAlarm(task: TaskEntity)
    suspend fun deleteTask(taskId: Long)
    suspend fun clearCompletedTasks()
    suspend fun restoreDefaultSampleTasks()
    suspend fun completeTaskByTitleMatch(query: String): TaskEntity?
    suspend fun createQuickVoiceTask(
        title: String,
        hour: Int,
        minute: Int,
        hasAlarm: Boolean = true,
        category: TaskCategory = TaskCategory.ROUTINE
    ): Long
}

class RoomTaskRepository(
    private val taskDao: TaskDao,
    private val reminderScheduler: TaskReminderScheduler? = null,
    private val routineDao: RoutineDao? = null
) : TaskRepository {

    override fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeTasksForDate(epochDay)

    override fun observeAllTasks(): Flow<List<TaskEntity>> =
        taskDao.observeAllTasks()

    override fun observeCompletedTasks(): Flow<List<TaskEntity>> =
        taskDao.observeCompletedTasks()

    override fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeTasksInRange(startEpochDay, endEpochDay)

    override fun observeCompletedTasksForWeek(
        startMillis: Long,
        endMillis: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<TaskEntity>> =
        taskDao.observeCompletedTasksForWeek(startMillis, endMillis, startEpochDay, endEpochDay)

    override suspend fun getTaskById(taskId: Long): TaskEntity? =
        taskDao.getTaskById(taskId)

    override suspend fun saveTask(task: TaskEntity): Long {
        val savedTask = if (task.id == 0L) {
            val insertedId = taskDao.insertTask(task)
            task.copy(id = insertedId)
        } else {
            taskDao.updateTask(task)
            task
        }
        // Schedule or update existing reminder without creating duplicates
        if (savedTask.hasAlarm && !savedTask.isCompleted) {
            reminderScheduler?.scheduleOrUpdate(savedTask)
        } else {
            reminderScheduler?.cancel(savedTask.id)
        }
        return savedTask.id
    }

    override suspend fun toggleTaskCompletion(task: TaskEntity) {
        val nowCompleted = !task.isCompleted
        val nowMillis = System.currentTimeMillis()
        val updated = task.copy(
            isCompleted = nowCompleted,
            completedAtMillis = if (nowCompleted) nowMillis else null
        )
        taskDao.updateTask(updated)
        task.routineId?.let { routineId ->
            routineDao?.updateLastCompletedEpochDay(
                routineId = routineId,
                epochDay = if (nowCompleted) DateTimeHelper.todayEpochDay(nowMillis) else null
            )
        }
        if (updated.isCompleted || !updated.hasAlarm) {
            reminderScheduler?.cancel(updated.id)
        } else {
            reminderScheduler?.scheduleOrUpdate(updated)
        }
    }

    override suspend fun toggleTaskAlarm(task: TaskEntity) {
        val updated = task.copy(hasAlarm = !task.hasAlarm)
        taskDao.updateTask(updated)
        if (updated.hasAlarm && !updated.isCompleted) {
            reminderScheduler?.scheduleOrUpdate(updated)
        } else {
            reminderScheduler?.cancel(updated.id)
        }
    }

    override suspend fun deleteTask(taskId: Long) {
        reminderScheduler?.cancel(taskId)
        taskDao.deleteTaskById(taskId)
    }

    override suspend fun clearCompletedTasks() {
        val completed = taskDao.observeCompletedTasks().first()
        completed.forEach { reminderScheduler?.cancel(it.id) }
        taskDao.deleteCompletedTasks()
    }

    override suspend fun restoreDefaultSampleTasks() {
        val existing = taskDao.observeAllTasks().first()
        existing.forEach { reminderScheduler?.cancel(it.id) }
        taskDao.deleteAllTasks()
        taskDao.insertAll(TaskVoiceDatabase.defaultSeedTasks())
        taskDao.observeAllTasks().first().forEach { task ->
            if (task.hasAlarm && !task.isCompleted) {
                reminderScheduler?.scheduleOrUpdate(task)
            }
        }
    }

    override suspend fun completeTaskByTitleMatch(query: String): TaskEntity? {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return null
        val match = taskDao.observeAllTasks().first().firstOrNull {
            !it.isCompleted && it.title.lowercase().contains(normalized)
        } ?: return null
        toggleTaskCompletion(match)
        return match
    }

    override suspend fun createQuickVoiceTask(
        title: String,
        hour: Int,
        minute: Int,
        hasAlarm: Boolean,
        category: TaskCategory
    ): Long {
        val today = DateTimeHelper.todayEpochDay()
        val task = TaskEntity(
            title = title,
            hour = hour,
            minute = minute,
            isCompleted = false,
            hasAlarm = hasAlarm,
            isRecurring = false,
            repeatOption = RepeatOption.NEVER,
            priority = TaskPriority.MEDIUM,
            voiceAnnouncementEnabled = true,
            language = TaskLanguage.ENGLISH,
            category = category,
            scheduledDateEpochDay = today
        )
        return saveTask(task)
    }
}
