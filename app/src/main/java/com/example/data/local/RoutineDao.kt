package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine_sections")
    fun observeSections(): Flow<List<RoutineSectionEntity>>

    @Query("SELECT * FROM routine_sections")
    suspend fun getSectionsSnapshot(): List<RoutineSectionEntity>

    @Query("SELECT * FROM routine_sections WHERE period = :period LIMIT 1")
    suspend fun getSection(period: RoutinePeriod): RoutineSectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSection(section: RoutineSectionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSectionsIfMissing(sections: List<RoutineSectionEntity>)

    @Query("SELECT * FROM daily_routines ORDER BY period ASC, sortOrder ASC, hour ASC, minute ASC, id ASC")
    fun observeAllRoutines(): Flow<List<DailyRoutineEntity>>

    @Query("SELECT * FROM daily_routines ORDER BY period ASC, sortOrder ASC, hour ASC, minute ASC, id ASC")
    suspend fun getAllRoutinesSnapshot(): List<DailyRoutineEntity>

    @Query("SELECT * FROM daily_routines WHERE id = :routineId LIMIT 1")
    suspend fun getRoutineById(routineId: Long): DailyRoutineEntity?

    @Query("SELECT COUNT(*) FROM daily_routines")
    suspend fun countRoutines(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM daily_routines WHERE period = :period")
    suspend fun nextSortOrderForPeriod(period: RoutinePeriod): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(routine: DailyRoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(routines: List<DailyRoutineEntity>): List<Long>

    @Update
    suspend fun updateRoutine(routine: DailyRoutineEntity)

    @Update
    suspend fun updateRoutines(routines: List<DailyRoutineEntity>)

    @Query("UPDATE daily_routines SET lastCompletedEpochDay = :epochDay WHERE id = :routineId")
    suspend fun updateLastCompletedEpochDay(routineId: Long, epochDay: Long?)

    @Query("DELETE FROM daily_routines WHERE id = :routineId")
    suspend fun deleteRoutineById(routineId: Long)

    @Query("DELETE FROM daily_routines")
    suspend fun deleteAllRoutines()

    @Query("DELETE FROM routine_sections")
    suspend fun deleteAllSections()
}
