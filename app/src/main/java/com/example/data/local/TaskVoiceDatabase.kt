package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.reminder.AlarmManagerReminderScheduler
import com.example.domain.usecase.DateTimeHelper
import com.example.domain.usecase.RoutineManagerLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TaskEntity::class,
        DailyRoutineEntity::class,
        RoutineSectionEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(TaskConverters::class)
abstract class TaskVoiceDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineDao

    companion object {
        @Volatile
        private var INSTANCE: TaskVoiceDatabase? = null

        fun getInstance(context: Context): TaskVoiceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): TaskVoiceDatabase {
            return Room.databaseBuilder(
                appContext,
                TaskVoiceDatabase::class.java,
                "taskvoice_db"
            )
                .fallbackToDestructiveMigration(true)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val database = getInstance(appContext)
                            val taskDao = database.taskDao()
                            val routineDao = database.routineDao()
                            if (taskDao.countTasks() == 0) {
                                taskDao.insertAll(defaultSeedTasks())
                            }
                            routineDao.insertSectionsIfMissing(defaultRoutineSections())
                            if (routineDao.countRoutines() == 0) {
                                routineDao.insertRoutines(defaultSeedRoutines())
                                RoutineManagerLogic.syncAllRoutines(
                                    routineDao = routineDao,
                                    taskDao = taskDao,
                                    reminderScheduler = AlarmManagerReminderScheduler(appContext)
                                )
                            }
                        }
                    }
                })
                .build()
        }

        fun defaultRoutineSections(): List<RoutineSectionEntity> =
            RoutinePeriod.entries.map { period ->
                RoutineSectionEntity(
                    period = period,
                    isEnabled = true,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays
                )
            }

        fun defaultSeedRoutines(nowMillis: Long = System.currentTimeMillis()): List<DailyRoutineEntity> {
            val today = DateTimeHelper.todayEpochDay(nowMillis)
            return listOf(
                DailyRoutineEntity(
                    title = "Wake Up",
                    notes = "Hydrate and prepare for the day",
                    period = RoutinePeriod.MORNING,
                    hour = 6,
                    minute = 30,
                    sortOrder = 0,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.HIGH,
                    category = TaskCategory.ROUTINE,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays,
                    lastCompletedEpochDay = today
                ),
                DailyRoutineEntity(
                    title = "Exercise",
                    notes = "20-minute mobility & cardio session",
                    period = RoutinePeriod.MORNING,
                    hour = 7,
                    minute = 0,
                    sortOrder = 1,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.HIGH,
                    category = TaskCategory.HEALTH,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays,
                    lastCompletedEpochDay = today
                ),
                DailyRoutineEntity(
                    title = "Study",
                    notes = "Focused deep-work study block",
                    period = RoutinePeriod.MORNING,
                    hour = 9,
                    minute = 0,
                    sortOrder = 2,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.HIGH,
                    category = TaskCategory.STUDY,
                    repeatOption = RepeatOption.WEEKLY,
                    repeatWeekdays = WeekdayHelper.defaultWeeklyDays,
                    lastCompletedEpochDay = today
                ),
                DailyRoutineEntity(
                    title = "Development Practice",
                    notes = "Implement Kotlin & Compose architecture tasks",
                    period = RoutinePeriod.AFTERNOON,
                    hour = 14,
                    minute = 0,
                    sortOrder = 0,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.MEDIUM,
                    category = TaskCategory.WORK,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays
                ),
                DailyRoutineEntity(
                    title = "Prepare Dinner",
                    notes = "Balanced evening meal and kitchen reset",
                    period = RoutinePeriod.EVENING,
                    hour = 18,
                    minute = 0,
                    sortOrder = 0,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.MEDIUM,
                    category = TaskCategory.PERSONAL,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays
                ),
                DailyRoutineEntity(
                    title = "Sleep",
                    notes = "Wind down screens and rest",
                    period = RoutinePeriod.NIGHT,
                    hour = 22,
                    minute = 0,
                    sortOrder = 0,
                    isEnabled = true,
                    hasAlarm = true,
                    voiceAnnouncementEnabled = true,
                    priority = TaskPriority.MEDIUM,
                    category = TaskCategory.ROUTINE,
                    repeatOption = RepeatOption.DAILY,
                    repeatWeekdays = WeekdayHelper.allDays
                )
            )
        }

        fun defaultSeedTasks(nowMillis: Long = System.currentTimeMillis()): List<TaskEntity> {
            val today = DateTimeHelper.todayEpochDay(nowMillis)
            val (currentHour, currentMinute) = DateTimeHelper.currentHourAndMinute(nowMillis)
            val nowTotalMins = currentHour * 60 + currentMinute
            val nextAlarmMins = (nowTotalMins + 34).coerceAtMost(23 * 60 + 55)

            return listOf(
                TaskEntity(
                    title = "Daily Planning",
                    hour = 8,
                    minute = 0,
                    isCompleted = true,
                    hasAlarm = false,
                    isRecurring = false,
                    repeatOption = RepeatOption.NEVER,
                    priority = TaskPriority.MEDIUM,
                    category = TaskCategory.ROUTINE,
                    notes = "Top 3 priorities confirmed",
                    scheduledDateEpochDay = today,
                    completedAtMillis = nowMillis - 3_600_000L,
                    createdAtMillis = nowMillis - 7_200_000L
                ),
                TaskEntity(
                    title = "Study Accounting",
                    hour = nextAlarmMins / 60,
                    minute = nextAlarmMins % 60,
                    isCompleted = false,
                    hasAlarm = true,
                    isRecurring = true,
                    repeatOption = RepeatOption.WEEKLY,
                    repeatWeekdays = WeekdayHelper.defaultWeeklyDays,
                    priority = TaskPriority.HIGH,
                    voiceAnnouncementEnabled = true,
                    language = TaskLanguage.ENGLISH,
                    category = TaskCategory.STUDY,
                    notes = "Chapter 4 ledger reconciliation practice",
                    scheduledDateEpochDay = today,
                    createdAtMillis = nowMillis - 5_400_000L
                ),
                TaskEntity(
                    title = "Inbox Triage",
                    hour = 9,
                    minute = 15,
                    isCompleted = true,
                    hasAlarm = false,
                    isRecurring = false,
                    repeatOption = RepeatOption.NEVER,
                    priority = TaskPriority.LOW,
                    category = TaskCategory.WORK,
                    notes = "Replied to priority messages",
                    scheduledDateEpochDay = today,
                    completedAtMillis = nowMillis - 1_800_000L,
                    createdAtMillis = nowMillis - 5_000_000L
                )
            )
        }
    }
}
