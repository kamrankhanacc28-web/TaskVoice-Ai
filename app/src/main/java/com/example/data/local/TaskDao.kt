package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE scheduledDateEpochDay = :epochDay OR repeatOption != 'NEVER' ORDER BY hour ASC, minute ASC, id ASC")
    fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY scheduledDateEpochDay ASC, hour ASC, minute ASC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY scheduledDateEpochDay ASC, hour ASC, minute ASC")
    suspend fun getAllTasksSnapshot(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 1 ORDER BY completedAtMillis DESC, hour ASC, minute ASC")
    fun observeCompletedTasks(): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE (repeatOption = 'NEVER' AND scheduledDateEpochDay BETWEEN :startEpochDay AND :endEpochDay)
           OR (repeatOption != 'NEVER' AND scheduledDateEpochDay <= :endEpochDay)
        ORDER BY scheduledDateEpochDay ASC, hour ASC, minute ASC, id ASC
        """
    )
    fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>>

    @Query(
        """
        SELECT * FROM tasks
        WHERE isCompleted = 1
          AND ((completedAtMillis IS NOT NULL AND completedAtMillis BETWEEN :startMillis AND :endMillis)
               OR (completedAtMillis IS NULL AND scheduledDateEpochDay BETWEEN :startEpochDay AND :endEpochDay))
        ORDER BY completedAtMillis DESC
        """
    )
    fun observeCompletedTasksForWeek(
        startMillis: Long,
        endMillis: Long,
        startEpochDay: Long,
        endEpochDay: Long
    ): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE routineId = :routineId LIMIT 1")
    suspend fun getTaskByRoutineId(routineId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE routineId IS NOT NULL")
    suspend fun getRoutineLinkedTasks(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun countTasks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET snoozeUntilMillis = :snoozeUntilMillis WHERE id = :taskId")
    suspend fun updateSnoozeUntil(taskId: Long, snoozeUntilMillis: Long?)

    @Query("UPDATE tasks SET isCompleted = 1, completedAtMillis = :completedAtMillis, snoozeUntilMillis = NULL WHERE id = :taskId")
    suspend fun markTaskCompleted(taskId: Long, completedAtMillis: Long)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks()

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()
}
