package com.example

import com.example.data.local.AppThemeMode
import com.example.data.local.DailyRoutineEntity
import com.example.data.local.LocalBackupManager
import com.example.data.local.RepeatOption
import com.example.data.local.RoutineDao
import com.example.data.local.RoutinePeriod
import com.example.data.local.RoutineSectionEntity
import com.example.data.local.TaskCategory
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.UserPreferences
import com.example.data.local.VoiceGenderPreference
import com.example.data.reminder.AlarmManagerReminderScheduler
import com.example.data.reminder.TaskReminderScheduler
import com.example.data.reminder.VoiceDescriptor
import com.example.data.reminder.VoiceGenderClassifier
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.model.HistoryTimeFilter
import com.example.domain.model.RecentVoiceCommand
import com.example.domain.model.TaskRecordStatus
import com.example.domain.model.VoiceScheduleFilter
import com.example.domain.usecase.AlarmMessageFormatter
import com.example.domain.usecase.DashboardMetricsCalculator
import com.example.domain.usecase.DateTimeHelper
import com.example.domain.usecase.ParsedVoiceCommand
import com.example.domain.usecase.RoutineManagerLogic
import com.example.domain.usecase.TaskAnalyticsCalculator
import com.example.domain.usecase.VoiceCommandParser
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskVoiceLogicTest {

    @Test
    fun `daily progress computes counts and percentage accurately`() {
        val tasks = listOf(
            TaskEntity(id = 1, title = "A", hour = 8, minute = 0, isCompleted = true, scheduledDateEpochDay = 1L),
            TaskEntity(id = 2, title = "B", hour = 9, minute = 0, isCompleted = true, scheduledDateEpochDay = 1L),
            TaskEntity(id = 3, title = "C", hour = 10, minute = 0, isCompleted = false, scheduledDateEpochDay = 1L),
            TaskEntity(id = 4, title = "D", hour = 14, minute = 0, isCompleted = false, scheduledDateEpochDay = 1L)
        )
        val progress = DashboardMetricsCalculator.calculateDailyProgress(tasks)
        assertEquals(2, progress.completedCount)
        assertEquals(2, progress.pendingCount)
        assertEquals(4, progress.totalCount)
        assertEquals(50, progress.percentage)
    }

    @Test
    fun `next alarm selects earliest upcoming incomplete alarm`() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 6)
            set(Calendar.MINUTE, 56)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = DateTimeHelper.todayEpochDay(cal.timeInMillis)
        val tasks = listOf(
            TaskEntity(id = 1, title = "Done Alarm", hour = 7, minute = 0, isCompleted = true, hasAlarm = true, scheduledDateEpochDay = today),
            TaskEntity(id = 2, title = "Morning Routine", hour = 7, minute = 30, isCompleted = false, hasAlarm = true, scheduledDateEpochDay = today),
            TaskEntity(id = 3, title = "Study Accounting", hour = 10, minute = 0, isCompleted = false, hasAlarm = true, scheduledDateEpochDay = today)
        )
        val next = DashboardMetricsCalculator.calculateNextAlarm(tasks, nowMillis = cal.timeInMillis)
        assertNotNull(next)
        assertEquals("07:30 AM", next!!.timeFormatted)
        assertEquals("Morning Routine", next.title)
        assertEquals("In 34 mins", next.countdownText)
    }

    @Test
    fun `next alarm returns null when no alarms enabled`() {
        val tasks = listOf(
            TaskEntity(id = 1, title = "Task", hour = 10, minute = 0, isCompleted = false, hasAlarm = false, scheduledDateEpochDay = 1L)
        )
        assertNull(DashboardMetricsCalculator.calculateNextAlarm(tasks))
    }

    @Test
    fun `weekly repetition matches only selected weekdays`() {
        val anchorCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 8, 0, 0) // Monday
        }
        val anchorEpochDay = DateTimeHelper.todayEpochDay(anchorCal.timeInMillis)
        val task = TaskEntity(
            id = 10,
            title = "Weekly Review",
            hour = 8,
            minute = 0,
            scheduledDateEpochDay = anchorEpochDay,
            repeatOption = RepeatOption.WEEKLY,
            repeatWeekdays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)
        )
        assertTrue(DateTimeHelper.isTaskActiveOnDate(task, anchorEpochDay))
        assertFalse(DateTimeHelper.isTaskActiveOnDate(task, anchorEpochDay + 1)) // Tuesday
        assertTrue(DateTimeHelper.isTaskActiveOnDate(task, anchorEpochDay + 2)) // Wednesday
    }

    @Test
    fun `editing existing task updates same ID and reschedules without duplicates`() = runTest {
        val fakeDao = FakeTaskDao()
        val fakeScheduler = FakeReminderScheduler()
        val repo = RoomTaskRepository(fakeDao, fakeScheduler)

        val today = DateTimeHelper.todayEpochDay()
        val id = repo.saveTask(
            TaskEntity(
                title = "Initial Task",
                notes = "Note 1",
                hour = 9,
                minute = 0,
                scheduledDateEpochDay = today,
                priority = TaskPriority.MEDIUM,
                language = TaskLanguage.ENGLISH,
                voiceAnnouncementEnabled = true
            )
        )
        assertEquals(1, fakeDao.items.value.size)
        assertEquals(1, fakeScheduler.scheduledTasks.size)

        // Edit and reschedule existing task ID
        repo.saveTask(
            TaskEntity(
                id = id,
                title = "Updated Task",
                notes = "Note 2",
                hour = 11,
                minute = 30,
                scheduledDateEpochDay = today,
                priority = TaskPriority.HIGH,
                language = TaskLanguage.URDU,
                voiceAnnouncementEnabled = false
            )
        )

        assertEquals(1, fakeDao.items.value.size)
        assertEquals("Updated Task", fakeDao.items.value.first().title)
        assertEquals(11, fakeDao.items.value.first().hour)
        assertEquals(TaskLanguage.URDU, fakeDao.items.value.first().language)
        assertEquals(1, fakeScheduler.scheduledTasks.size)
        assertEquals(id, fakeScheduler.scheduledTasks[id]?.id)
    }

    @Test
    fun `snooze preserves original scheduled time while recording snooze timestamp`() = runTest {
        val fakeDao = FakeTaskDao()
        val today = DateTimeHelper.todayEpochDay()
        val taskId = fakeDao.insertTask(
            TaskEntity(
                title = "Study Accounting",
                hour = 8,
                minute = 0,
                hasAlarm = true,
                scheduledDateEpochDay = today
            )
        )
        val snoozeTarget = System.currentTimeMillis() + 300_000L
        fakeDao.updateSnoozeUntil(taskId, snoozeTarget)

        val updated = fakeDao.getTaskById(taskId)!!
        assertEquals(8, updated.hour)
        assertEquals(0, updated.minute)
        assertEquals(today, updated.scheduledDateEpochDay)
        assertEquals(snoozeTarget, updated.snoozeUntilMillis)
    }

    @Test
    fun `markTaskCompleted marks task done and clears pending snooze`() = runTest {
        val fakeDao = FakeTaskDao()
        val today = DateTimeHelper.todayEpochDay()
        val taskId = fakeDao.insertTask(
            TaskEntity(
                title = "Study Accounting",
                hour = 8,
                minute = 0,
                hasAlarm = true,
                snoozeUntilMillis = System.currentTimeMillis() + 300_000L,
                scheduledDateEpochDay = today
            )
        )
        fakeDao.markTaskCompleted(taskId, 123456L)

        val updated = fakeDao.getTaskById(taskId)!!
        assertTrue(updated.isCompleted)
        assertEquals(123456L, updated.completedAtMillis)
        assertNull(updated.snoozeUntilMillis)
    }

    @Test
    fun `alarm message formatter formats English and Urdu announcements`() {
        val englishTask = TaskEntity(
            id = 1,
            title = "Study Accounting",
            notes = "Chapter 4 ledger practice",
            hour = 8,
            minute = 0,
            language = TaskLanguage.ENGLISH,
            scheduledDateEpochDay = 1L
        )
        val englishMsg = AlarmMessageFormatter.buildSpokenAnnouncement(englishTask)
        assertTrue(englishMsg.contains("Study Accounting"))
        assertTrue(englishMsg.contains("Chapter 4 ledger practice"))

        val urduTask = englishTask.copy(language = TaskLanguage.URDU, notes = "")
        val urduMsg = AlarmMessageFormatter.buildSpokenAnnouncement(urduTask)
        assertTrue(urduMsg.contains("Study Accounting"))
        assertTrue(urduMsg.contains("یاد دہانی"))

        val pashtoTask = englishTask.copy(language = TaskLanguage.PASHTO, notes = "")
        val pashtoMsg = AlarmMessageFormatter.buildSpokenAnnouncement(pashtoTask)
        assertTrue(pashtoMsg.contains("Study Accounting"))
        assertTrue(pashtoMsg.contains("یادونه"))

        assertEquals(
            "Hello! This is your TaskVoice AI assistant.",
            AlarmMessageFormatter.samplePhrase(TaskLanguage.ENGLISH)
        )
        assertTrue(AlarmMessageFormatter.samplePhrase(TaskLanguage.URDU).isNotBlank())
        assertTrue(AlarmMessageFormatter.samplePhrase(TaskLanguage.PASHTO).isNotBlank())
    }

    @Test
    fun `voice classifier detects male and female voices when exposed by engine`() {
        val voices = listOf(
            VoiceDescriptor(
                name = "en-us-x-iom-local",
                languageCode = "en",
                countryCode = "US",
                features = setOf("gender=male"),
                isNetworkRequired = false,
                quality = 400
            ),
            VoiceDescriptor(
                name = "en-us-x-sfg-local",
                languageCode = "en",
                countryCode = "US",
                features = setOf("gender=female"),
                isNetworkRequired = false,
                quality = 400
            )
        )

        val availability = VoiceGenderClassifier.buildLanguageAvailability(
            language = TaskLanguage.ENGLISH,
            installedVoices = voices,
            ttsLanguageCheckResult = android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE,
            engineLabel = "Google TTS"
        )

        assertTrue(availability.isLanguageInstalled)
        assertTrue(availability.supportsMale)
        assertTrue(availability.supportsFemale)
        assertEquals("en-us-x-iom-local", availability.maleVoice?.name)
        assertEquals("en-us-x-sfg-local", availability.femaleVoice?.name)
        assertNull(availability.statusMessage)
    }

    @Test
    fun `voice classifier reports missing language honestly without faking voices`() {
        val englishOnlyVoices = listOf(
            VoiceDescriptor(
                name = "en-us-x-sfg-local",
                languageCode = "en",
                countryCode = "US",
                features = setOf("female"),
                isNetworkRequired = false,
                quality = 400
            )
        )

        val pashtoAvailability = VoiceGenderClassifier.buildLanguageAvailability(
            language = TaskLanguage.PASHTO,
            installedVoices = englishOnlyVoices,
            ttsLanguageCheckResult = android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED,
            engineLabel = "Google TTS"
        )

        assertFalse(pashtoAvailability.isLanguageInstalled)
        assertFalse(pashtoAvailability.supportsMale)
        assertFalse(pashtoAvailability.supportsFemale)
        assertNull(pashtoAvailability.defaultVoice)
        assertNotNull(pashtoAvailability.statusMessage)
        assertTrue(pashtoAvailability.statusMessage!!.contains("not installed"))
        assertNull(
            VoiceGenderClassifier.resolveBestVoiceForPreferences(
                availability = pashtoAvailability,
                preferredGender = VoiceGenderPreference.FEMALE,
                preferredVoiceName = ""
            )
        )
    }

    @Test
    fun `voice classifier reports honest note when engine exposes single untagged voice`() {
        val untaggedVoices = listOf(
            VoiceDescriptor(
                name = "ur-pk-default",
                languageCode = "ur",
                countryCode = "PK",
                features = emptySet(),
                isNetworkRequired = false,
                quality = 300
            )
        )

        val urduAvailability = VoiceGenderClassifier.buildLanguageAvailability(
            language = TaskLanguage.URDU,
            installedVoices = untaggedVoices,
            ttsLanguageCheckResult = android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE,
            engineLabel = "Device TTS"
        )

        assertTrue(urduAvailability.isLanguageInstalled)
        assertFalse(urduAvailability.supportsMale)
        assertFalse(urduAvailability.supportsFemale)
        assertNotNull(urduAvailability.defaultVoice)
        assertNotNull(urduAvailability.statusMessage)
        assertTrue(urduAvailability.statusMessage!!.contains("Male/Female"))
        assertEquals(
            "ur-pk-default",
            VoiceGenderClassifier.resolveBestVoiceForPreferences(
                availability = urduAvailability,
                preferredGender = VoiceGenderPreference.MALE,
                preferredVoiceName = ""
            )?.name
        )
    }

    @Test
    fun `primary and snooze alarm request codes never collide`() {
        assertNotEquals(
            AlarmManagerReminderScheduler.primaryRequestCode(42L),
            AlarmManagerReminderScheduler.snoozeRequestCode(42L)
        )
    }

    @Test
    fun `voice parser extracts add task title and time`() {
        val parsed = VoiceCommandParser.parse("Add task Review Notes at 4:30 PM")
        assertTrue(parsed is ParsedVoiceCommand.AddTask)
        val add = parsed as ParsedVoiceCommand.AddTask
        assertEquals("Review Notes", add.title)
        assertEquals(16, add.hour)
        assertEquals(30, add.minute)
        assertEquals(TaskCategory.WORK, add.category)
        assertTrue(add.hasAlarm)
    }

    @Test
    fun `epochDay round trips consistently across negative and positive timezones`() {
        val pst = TimeZone.getTimeZone("America/Los_Angeles")
        val pkt = TimeZone.getTimeZone("Asia/Karachi")
        val epochDay = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.NOVEMBER, 27)

        val pstMidnight = DateTimeHelper.epochDayToMillis(epochDay, pst)
        assertEquals(epochDay, DateTimeHelper.todayEpochDay(pstMidnight, pst))

        val pktMidnight = DateTimeHelper.epochDayToMillis(epochDay, pkt)
        assertEquals(epochDay, DateTimeHelper.todayEpochDay(pktMidnight, pkt))
    }

    @Test
    fun `weekDaysFor returns 7 consecutive days with selected day included`() {
        val epochDay = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.NOVEMBER, 27)
        val week = DateTimeHelper.weekDaysFor(epochDay, todayEpoch = epochDay)
        assertEquals(7, week.size)
        assertTrue(week.any { it.epochDay == epochDay && it.isToday })
        for (i in 0 until 6) {
            assertEquals(week[i].epochDay + 1, week[i + 1].epochDay)
        }
    }

    private class FakeReminderScheduler : TaskReminderScheduler {
        val scheduledTasks = mutableMapOf<Long, TaskEntity>()
        val snoozedTasks = mutableMapOf<Long, Long>()

        override fun scheduleOrUpdate(task: TaskEntity) {
            scheduledTasks[task.id] = task
        }

        override fun scheduleSnooze(task: TaskEntity, snoozeAtMillis: Long) {
            snoozedTasks[task.id] = snoozeAtMillis
        }

        override fun cancel(taskId: Long) {
            scheduledTasks.remove(taskId)
            snoozedTasks.remove(taskId)
        }

        override fun cancelSnooze(taskId: Long) {
            snoozedTasks.remove(taskId)
        }

        override fun rescheduleAllActiveAlarms(tasks: List<TaskEntity>, nowMillis: Long) {
            tasks.filter { !it.isCompleted && it.hasAlarm }.forEach { scheduleOrUpdate(it) }
        }
    }

    @Test
    fun `analytics distinguishes missed tasks from pending future tasks and computes totals`() {
        val tz = TimeZone.getTimeZone("UTC")
        // 2026-11-27 14:00 UTC (Friday)
        val cal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 14, 0, 0)
        }
        val nowMillis = cal.timeInMillis
        val today = DateTimeHelper.todayEpochDay(nowMillis, tz)

        val tasks = listOf(
            TaskEntity(
                id = 1,
                title = "Study Session A",
                hour = 9,
                minute = 0,
                isCompleted = true,
                completedAtMillis = nowMillis - 3_600_000L,
                scheduledDateEpochDay = today
            ),
            TaskEntity(
                id = 2,
                title = "Client Call",
                hour = 11,
                minute = 0,
                isCompleted = false,
                scheduledDateEpochDay = today
            ),
            TaskEntity(
                id = 3,
                title = "Team Sync",
                hour = 13,
                minute = 0,
                isCompleted = true,
                completedAtMillis = nowMillis - 1_800_000L,
                scheduledDateEpochDay = today
            ),
            TaskEntity(
                id = 4,
                title = "Project Planning",
                hour = 19,
                minute = 0,
                isCompleted = false,
                scheduledDateEpochDay = today
            )
        )

        val analytics = TaskAnalyticsCalculator.buildAnalytics(
            filter = HistoryTimeFilter.TODAY,
            rangeTasks = tasks,
            weekCompletedTasks = tasks.filter { it.isCompleted },
            nowMillis = nowMillis,
            use24HourFormat = false,
            timeZone = tz
        )

        assertEquals(4, analytics.totalTasks)
        assertEquals(2, analytics.completedCount)
        assertEquals(1, analytics.missedCount)
        assertEquals(1, analytics.pendingCount)
        assertEquals(50, analytics.completionPercentage)

        val statusById = analytics.historyItems.associate { it.task.id to it.status }
        assertEquals(TaskRecordStatus.COMPLETED, statusById[1L])
        assertEquals(TaskRecordStatus.MISSED, statusById[2L])
        assertEquals(TaskRecordStatus.COMPLETED, statusById[3L])
        assertEquals(TaskRecordStatus.PENDING, statusById[4L])
    }

    @Test
    fun `weekly productivity chart counts actual completed tasks per weekday`() {
        val tz = TimeZone.getTimeZone("UTC")
        // Friday 2026-11-27 12:00 UTC
        val friCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 12, 0, 0)
        }
        val friMillis = friCal.timeInMillis
        val monMillis = friMillis - 4 * 86_400_000L
        val wedMillis = friMillis - 2 * 86_400_000L

        val completedTasks = listOf(
            TaskEntity(id = 1, title = "M1", hour = 9, minute = 0, isCompleted = true, completedAtMillis = monMillis, scheduledDateEpochDay = 1L),
            TaskEntity(id = 2, title = "W1", hour = 9, minute = 0, isCompleted = true, completedAtMillis = wedMillis, scheduledDateEpochDay = 1L),
            TaskEntity(id = 3, title = "W2", hour = 10, minute = 0, isCompleted = true, completedAtMillis = wedMillis + 60_000L, scheduledDateEpochDay = 1L),
            TaskEntity(id = 4, title = "F1", hour = 11, minute = 0, isCompleted = true, completedAtMillis = friMillis, scheduledDateEpochDay = 1L)
        )

        val bars = TaskAnalyticsCalculator.buildWeeklyBars(
            weekCompletedTasks = completedTasks,
            nowMillis = friMillis,
            timeZone = tz
        )

        assertEquals(7, bars.size)
        assertEquals(1, bars[0].completedCount) // Mon
        assertEquals(0, bars[1].completedCount) // Tue
        assertEquals(2, bars[2].completedCount) // Wed
        assertEquals(0, bars[3].completedCount) // Thu
        assertEquals(1, bars[4].completedCount) // Fri (today)
        assertTrue(bars[4].isToday)
        assertEquals(0, bars[5].completedCount) // Sat
        assertEquals(0, bars[6].completedCount) // Sun
    }

    @Test
    fun `analytics date range covers week and month filters and excludes out-of-range tasks`() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 12, 0, 0)
        }
        val nowMillis = cal.timeInMillis
        val today = DateTimeHelper.todayEpochDay(nowMillis, tz)
        val weekRange = TaskAnalyticsCalculator.dateRangeForFilter(HistoryTimeFilter.THIS_WEEK, nowMillis, tz)
        val monthRange = TaskAnalyticsCalculator.dateRangeForFilter(HistoryTimeFilter.THIS_MONTH, nowMillis, tz)

        assertEquals(7L, weekRange.last - weekRange.first + 1L)
        assertEquals(30L, monthRange.last - monthRange.first + 1L)

        val tasks = listOf(
            TaskEntity(id = 1, title = "Earlier Month", hour = 9, minute = 0, isCompleted = false, scheduledDateEpochDay = monthRange.first),
            TaskEntity(id = 2, title = "Future Next Month", hour = 9, minute = 0, isCompleted = false, scheduledDateEpochDay = monthRange.last + 2L),
            TaskEntity(id = 3, title = "Today Future", hour = 20, minute = 0, isCompleted = false, scheduledDateEpochDay = today)
        )

        val weekAnalytics = TaskAnalyticsCalculator.buildAnalytics(
            filter = HistoryTimeFilter.THIS_WEEK,
            rangeTasks = tasks,
            weekCompletedTasks = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz
        )
        assertEquals(1, weekAnalytics.totalTasks)
        assertEquals(1, weekAnalytics.pendingCount)

        val monthAnalytics = TaskAnalyticsCalculator.buildAnalytics(
            filter = HistoryTimeFilter.THIS_MONTH,
            rangeTasks = tasks,
            weekCompletedTasks = emptyList(),
            nowMillis = nowMillis,
            timeZone = tz
        )
        assertEquals(2, monthAnalytics.totalTasks)
        assertEquals(1, monthAnalytics.missedCount) // Earlier Month (Nov 1)
        assertEquals(1, monthAnalytics.pendingCount) // Today Future (20:00)
    }

    private class FakeTaskDao : TaskDao {
        val items = MutableStateFlow<List<TaskEntity>>(emptyList())
        private var nextId = 1L

        override fun observeTasksForDate(epochDay: Long): Flow<List<TaskEntity>> = items
        override fun observeAllTasks(): Flow<List<TaskEntity>> = items
        override suspend fun getAllTasksSnapshot(): List<TaskEntity> = items.value
        override fun observeCompletedTasks(): Flow<List<TaskEntity>> =
            items.map { list -> list.filter { it.isCompleted } }

        override fun observeTasksInRange(startEpochDay: Long, endEpochDay: Long): Flow<List<TaskEntity>> =
            items.map { list ->
                list.filter {
                    (it.repeatOption == RepeatOption.NEVER && it.scheduledDateEpochDay in startEpochDay..endEpochDay) ||
                        (it.repeatOption != RepeatOption.NEVER && it.scheduledDateEpochDay <= endEpochDay)
                }
            }

        override fun observeCompletedTasksForWeek(
            startMillis: Long,
            endMillis: Long,
            startEpochDay: Long,
            endEpochDay: Long
        ): Flow<List<TaskEntity>> =
            items.map { list ->
                list.filter {
                    it.isCompleted && (
                        (it.completedAtMillis != null && it.completedAtMillis in startMillis..endMillis) ||
                            (it.completedAtMillis == null && it.scheduledDateEpochDay in startEpochDay..endEpochDay)
                        )
                }
            }

        override suspend fun getTaskById(taskId: Long): TaskEntity? =
            items.value.firstOrNull { it.id == taskId }

        override suspend fun getTaskByRoutineId(routineId: Long): TaskEntity? =
            items.value.firstOrNull { it.routineId == routineId }

        override suspend fun getRoutineLinkedTasks(): List<TaskEntity> =
            items.value.filter { it.routineId != null }

        override suspend fun countTasks(): Int = items.value.size

        override suspend fun insertTask(task: TaskEntity): Long {
            val assigned = if (task.id == 0L) task.copy(id = nextId++) else task
            items.value = items.value.filterNot { it.id == assigned.id } + assigned
            return assigned.id
        }

        override suspend fun insertAll(tasks: List<TaskEntity>) {
            tasks.forEach { insertTask(it) }
        }

        override suspend fun updateTask(task: TaskEntity) {
            items.value = items.value.map { if (it.id == task.id) task else it }
        }

        override suspend fun updateSnoozeUntil(taskId: Long, snoozeUntilMillis: Long?) {
            items.value = items.value.map {
                if (it.id == taskId) it.copy(snoozeUntilMillis = snoozeUntilMillis) else it
            }
        }

        override suspend fun markTaskCompleted(taskId: Long, completedAtMillis: Long) {
            items.value = items.value.map {
                if (it.id == taskId) {
                    it.copy(isCompleted = true, completedAtMillis = completedAtMillis, snoozeUntilMillis = null)
                } else {
                    it
                }
            }
        }

        override suspend fun deleteTaskById(taskId: Long) {
            items.value = items.value.filterNot { it.id == taskId }
        }

        override suspend fun deleteCompletedTasks() {
            items.value = items.value.filterNot { it.isCompleted }
        }

        override suspend fun deleteAllTasks() {
            items.value = emptyList()
        }
    }

    private class FakeRoutineDao : RoutineDao {
        val sections = MutableStateFlow<List<RoutineSectionEntity>>(emptyList())
        val routines = MutableStateFlow<List<DailyRoutineEntity>>(emptyList())
        private var nextId = 1L

        override fun observeSections(): Flow<List<RoutineSectionEntity>> = sections

        override suspend fun getSectionsSnapshot(): List<RoutineSectionEntity> = sections.value

        override suspend fun getSection(period: RoutinePeriod): RoutineSectionEntity? =
            sections.value.firstOrNull { it.period == period }

        override suspend fun upsertSection(section: RoutineSectionEntity) {
            sections.value = sections.value.filterNot { it.period == section.period } + section
        }

        override suspend fun insertSectionsIfMissing(sections: List<RoutineSectionEntity>) {
            val existingPeriods = this.sections.value.map { it.period }.toSet()
            val missing = sections.filterNot { it.period in existingPeriods }
            if (missing.isNotEmpty()) {
                this.sections.value = this.sections.value + missing
            }
        }

        override fun observeAllRoutines(): Flow<List<DailyRoutineEntity>> =
            routines.map { list ->
                list.sortedWith(
                    compareBy<DailyRoutineEntity> { it.period.ordinal }
                        .thenBy { it.sortOrder }
                        .thenBy { it.hour }
                        .thenBy { it.minute }
                        .thenBy { it.id }
                )
            }

        override suspend fun getAllRoutinesSnapshot(): List<DailyRoutineEntity> =
            routines.value.sortedWith(
                compareBy<DailyRoutineEntity> { it.period.ordinal }
                    .thenBy { it.sortOrder }
                    .thenBy { it.hour }
                    .thenBy { it.minute }
                    .thenBy { it.id }
            )

        override suspend fun getRoutineById(routineId: Long): DailyRoutineEntity? =
            routines.value.firstOrNull { it.id == routineId }

        override suspend fun countRoutines(): Int = routines.value.size

        override suspend fun nextSortOrderForPeriod(period: RoutinePeriod): Int =
            (routines.value.filter { it.period == period }.maxOfOrNull { it.sortOrder } ?: -1) + 1

        override suspend fun insertRoutine(routine: DailyRoutineEntity): Long {
            val assigned = if (routine.id == 0L) routine.copy(id = nextId++) else routine
            routines.value = routines.value.filterNot { it.id == assigned.id } + assigned
            return assigned.id
        }

        override suspend fun insertRoutines(routines: List<DailyRoutineEntity>): List<Long> =
            routines.map { insertRoutine(it) }

        override suspend fun updateRoutine(routine: DailyRoutineEntity) {
            routines.value = routines.value.map { if (it.id == routine.id) routine else it }
        }

        override suspend fun updateRoutines(routines: List<DailyRoutineEntity>) {
            val map = routines.associateBy { it.id }
            this.routines.value = this.routines.value.map { map[it.id] ?: it }
        }

        override suspend fun updateLastCompletedEpochDay(routineId: Long, epochDay: Long?) {
            routines.value = routines.value.map {
                if (it.id == routineId) it.copy(lastCompletedEpochDay = epochDay) else it
            }
        }

        override suspend fun deleteRoutineById(routineId: Long) {
            routines.value = routines.value.filterNot { it.id == routineId }
        }

        override suspend fun deleteAllRoutines() {
            routines.value = emptyList()
        }

        override suspend fun deleteAllSections() {
            sections.value = emptyList()
        }
    }

    @Test
    fun `routine sections organize by period and exclude disabled items from active progress`() {
        val today = 20_500L
        val sections = listOf(
            RoutineSectionEntity(period = RoutinePeriod.MORNING, isEnabled = true),
            RoutineSectionEntity(period = RoutinePeriod.AFTERNOON, isEnabled = false),
            RoutineSectionEntity(period = RoutinePeriod.EVENING, isEnabled = true),
            RoutineSectionEntity(period = RoutinePeriod.NIGHT, isEnabled = true)
        )
        val routines = listOf(
            DailyRoutineEntity(
                id = 1,
                title = "Wake Up",
                period = RoutinePeriod.MORNING,
                hour = 6,
                minute = 30,
                isEnabled = true,
                lastCompletedEpochDay = today
            ),
            DailyRoutineEntity(
                id = 2,
                title = "Exercise",
                period = RoutinePeriod.MORNING,
                hour = 7,
                minute = 0,
                isEnabled = true,
                lastCompletedEpochDay = null
            ),
            DailyRoutineEntity(
                id = 3,
                title = "Afternoon Nap",
                period = RoutinePeriod.AFTERNOON,
                hour = 14,
                minute = 0,
                isEnabled = true,
                lastCompletedEpochDay = today
            ),
            DailyRoutineEntity(
                id = 4,
                title = "Disabled Evening Walk",
                period = RoutinePeriod.EVENING,
                hour = 18,
                minute = 0,
                isEnabled = false,
                lastCompletedEpochDay = null
            ),
            DailyRoutineEntity(
                id = 5,
                title = "Sleep",
                period = RoutinePeriod.NIGHT,
                hour = 22,
                minute = 0,
                isEnabled = true,
                lastCompletedEpochDay = today
            )
        )

        val groups = RoutineManagerLogic.buildSectionGroups(sections, routines, today)
        assertEquals(4, groups.size)
        assertEquals(2, groups[0].routines.size) // Morning
        assertEquals(1, groups[0].completedCount)
        assertEquals(1, groups[1].routines.size) // Afternoon
        assertEquals(1, groups[2].routines.size) // Evening
        assertEquals(1, groups[3].routines.size) // Night

        // Active routines: Morning #1 (done), Morning #2 (pending), Night #5 (done) -> 2/3 = 67%
        val progress = RoutineManagerLogic.calculateProgress(sections, routines, today)
        assertEquals(2, progress.completedCount)
        assertEquals(3, progress.totalCount)
        assertEquals(67, progress.percentage)
    }

    @Test
    fun `routine repository syncs tasks without duplicates across toggles edits and refreshes`() = runTest {
        val routineDao = FakeRoutineDao()
        val taskDao = FakeTaskDao()
        val scheduler = FakeReminderScheduler()
        val repo = RoomRoutineRepository(routineDao, taskDao, scheduler)

        val routineId = repo.saveRoutine(
            DailyRoutineEntity(
                title = "Wake Up",
                period = RoutinePeriod.MORNING,
                hour = 6,
                minute = 30,
                repeatOption = RepeatOption.DAILY,
                hasAlarm = true
            )
        )
        assertEquals(1, taskDao.getRoutineLinkedTasks().size)
        assertEquals(1, scheduler.scheduledTasks.size)

        // Refreshing all routines multiple times must never duplicate tasks or alarms
        repo.refreshAllRoutineReminders()
        repo.refreshAllRoutineReminders()
        assertEquals(1, taskDao.getRoutineLinkedTasks().size)
        assertEquals(1, scheduler.scheduledTasks.size)

        // Toggle completion marks today completed, and editing preserves lastCompletedEpochDay
        val saved = routineDao.getRoutineById(routineId)!!
        val today = DateTimeHelper.todayEpochDay()
        repo.toggleRoutineCompletion(saved, todayEpochDay = today)
        assertEquals(today, routineDao.getRoutineById(routineId)!!.lastCompletedEpochDay)
        assertTrue(taskDao.getTaskByRoutineId(routineId)!!.isCompleted)
        assertEquals(0, scheduler.scheduledTasks.size)

        val editedInput = routineDao.getRoutineById(routineId)!!.copy(
            title = "Wake Up Early",
            hour = 6,
            minute = 0,
            lastCompletedEpochDay = null // simulated form edit without completion field
        )
        repo.saveRoutine(editedInput)
        val afterEdit = routineDao.getRoutineById(routineId)!!
        assertEquals("Wake Up Early", afterEdit.title)
        assertEquals(today, afterEdit.lastCompletedEpochDay)
        assertEquals(1, taskDao.getRoutineLinkedTasks().size)

        // Re-open completion then toggle routine disabled -> removes uncompleted task and cancels alarm
        repo.toggleRoutineCompletion(afterEdit, todayEpochDay = today)
        assertEquals(1, scheduler.scheduledTasks.size)
        repo.toggleRoutineEnabled(routineDao.getRoutineById(routineId)!!)
        assertNull(taskDao.getTaskByRoutineId(routineId))
        assertEquals(0, scheduler.scheduledTasks.size)

        // Re-enable -> recreates task and reschedules alarm
        repo.toggleRoutineEnabled(routineDao.getRoutineById(routineId)!!)
        assertNotNull(taskDao.getTaskByRoutineId(routineId))
        assertEquals(1, scheduler.scheduledTasks.size)

        // Delete routine -> cancels alarm and deletes linked task
        repo.deleteRoutine(routineId)
        assertNull(routineDao.getRoutineById(routineId))
        assertNull(taskDao.getTaskByRoutineId(routineId))
        assertEquals(0, scheduler.scheduledTasks.size)
    }

    @Test
    fun `routine reordering and section toggles update sortOrder and clean orphaned tasks`() = runTest {
        val routineDao = FakeRoutineDao()
        val taskDao = FakeTaskDao()
        val scheduler = FakeReminderScheduler()
        val repo = RoomRoutineRepository(routineDao, taskDao, scheduler)

        val id1 = repo.saveRoutine(
            DailyRoutineEntity(title = "First", period = RoutinePeriod.MORNING, hour = 7, minute = 0)
        )
        val id2 = repo.saveRoutine(
            DailyRoutineEntity(title = "Second", period = RoutinePeriod.MORNING, hour = 8, minute = 0)
        )
        // Orphaned task linked to non-existent routine
        val orphanId = taskDao.insertTask(
            TaskEntity(title = "Orphan", hour = 9, minute = 0, scheduledDateEpochDay = 1L, routineId = 999L, hasAlarm = true)
        )
        scheduler.scheduleOrUpdate(taskDao.getTaskById(orphanId)!!)

        val second = routineDao.getRoutineById(id2)!!
        repo.moveRoutine(second, moveUp = true)
        val ordered = routineDao.getAllRoutinesSnapshot().filter { it.period == RoutinePeriod.MORNING }
        assertEquals(listOf(id2, id1), ordered.map { it.id })

        // Refresh removes orphaned task & its alarm while keeping the 2 valid routine alarms
        repo.refreshAllRoutineReminders()
        assertNull(taskDao.getTaskById(orphanId))
        assertEquals(2, taskDao.getRoutineLinkedTasks().size)
        assertEquals(2, scheduler.scheduledTasks.size)

        // Disabling the Morning section cancels alarms for all Morning routines
        repo.toggleSectionEnabled(RoutinePeriod.MORNING, enabled = false)
        assertEquals(0, scheduler.scheduledTasks.size)
        repo.toggleSectionEnabled(RoutinePeriod.MORNING, enabled = true)
        assertEquals(2, scheduler.scheduledTasks.size)
    }

    @Test
    fun `local backup export and restore preserves tasks routines preferences and alarms`() = runTest {
        val today = DateTimeHelper.todayEpochDay()
        val prefs = UserPreferences(
            userName = "Alex R.",
            userEmail = "alex@example.com",
            use24HourFormat = true,
            notificationsEnabled = true,
            defaultSnoozeMinutes = 10,
            defaultAlarmSoundUri = "content://media/internal/audio/media/42",
            defaultAlarmSoundName = "Aurora Melody",
            themeMode = AppThemeMode.LIGHT,
            preferredLanguage = TaskLanguage.URDU
        )
        val tasks = listOf(
            TaskEntity(
                id = 11L,
                title = "Evening Review",
                hour = 19,
                minute = 30,
                isCompleted = false,
                hasAlarm = true,
                scheduledDateEpochDay = today,
                priority = TaskPriority.HIGH,
                language = TaskLanguage.URDU
            ),
            TaskEntity(
                id = 12L,
                title = "Morning Meditation",
                hour = 6,
                minute = 30,
                isCompleted = false,
                hasAlarm = true,
                scheduledDateEpochDay = today,
                repeatOption = RepeatOption.DAILY,
                routineId = 5L
            )
        )
        val sections = listOf(
            RoutineSectionEntity(period = RoutinePeriod.MORNING, isEnabled = true)
        )
        val routines = listOf(
            DailyRoutineEntity(
                id = 5L,
                title = "Morning Meditation",
                period = RoutinePeriod.MORNING,
                hour = 6,
                minute = 30,
                isEnabled = true,
                hasAlarm = true
            )
        )

        val payload = LocalBackupManager.buildBackupPayload(
            preferences = prefs,
            tasks = tasks,
            sections = sections,
            routines = routines,
            exportedAtMillis = 1_750_000_000_000L
        )
        val encoded = LocalBackupManager.encodeBackupJson(payload)
        val decoded = LocalBackupManager.decodeBackupJson(encoded).getOrThrow()

        val targetTaskDao = FakeTaskDao()
        val oldStaleId = targetTaskDao.insertTask(
            TaskEntity(title = "Stale Task", hour = 12, minute = 0, scheduledDateEpochDay = today, hasAlarm = true)
        )
        val targetRoutineDao = FakeRoutineDao()
        val scheduler = FakeReminderScheduler()
        scheduler.scheduleOrUpdate(targetTaskDao.getTaskById(oldStaleId)!!)

        val summary = LocalBackupManager.restoreFromPayload(
            payload = decoded,
            taskDao = targetTaskDao,
            routineDao = targetRoutineDao,
            reminderScheduler = scheduler
        )

        assertEquals(2, summary.restoredTaskCount)
        assertEquals(1, summary.restoredRoutineCount)
        assertEquals("Alex R.", summary.restoredPreferences.userName)
        assertEquals(10, summary.restoredPreferences.defaultSnoozeMinutes)
        assertEquals("Aurora Melody", summary.restoredPreferences.defaultAlarmSoundName)
        assertEquals(AppThemeMode.LIGHT, summary.restoredPreferences.themeMode)
        assertEquals(TaskLanguage.URDU, summary.restoredPreferences.preferredLanguage)

        assertNull(targetTaskDao.getTaskById(oldStaleId))
        assertFalse(scheduler.scheduledTasks.containsKey(oldStaleId))
        assertEquals(2, scheduler.scheduledTasks.size)
        assertNotNull(targetTaskDao.getTaskById(11L))
        assertNotNull(targetTaskDao.getTaskByRoutineId(5L))
    }

    @Test
    fun `local backup decode rejects blank or invalid json safely`() {
        assertTrue(LocalBackupManager.decodeBackupJson("   ").isFailure)
        assertTrue(LocalBackupManager.decodeBackupJson("{invalid json").isFailure)
    }

    @Test
    fun `monthly repetition preserves anchor day across short months like February`() {
        val tz = TimeZone.getTimeZone("UTC")
        val jan31Epoch = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.JANUARY, 31)
        val task = TaskEntity(
            id = 55L,
            title = "Month End Billing",
            hour = 9,
            minute = 0,
            hasAlarm = true,
            scheduledDateEpochDay = jan31Epoch,
            repeatOption = RepeatOption.MONTHLY
        )

        val feb28Epoch = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.FEBRUARY, 28)
        val mar28Epoch = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.MARCH, 28)
        val mar31Epoch = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.MARCH, 31)

        assertTrue(DateTimeHelper.isTaskActiveOnDate(task, feb28Epoch))
        assertFalse(DateTimeHelper.isTaskActiveOnDate(task, mar28Epoch))
        assertTrue(DateTimeHelper.isTaskActiveOnDate(task, mar31Epoch))

        // After Feb 28 09:05 UTC, next trigger should be March 31 09:00 UTC (not March 28)
        val afterFeb28Cal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.FEBRUARY, 28, 9, 5, 0)
        }
        val nextMillis = DateTimeHelper.nextTriggerMillis(task, afterFeb28Cal.timeInMillis, tz)!!
        val nextCal = Calendar.getInstance(tz).apply { timeInMillis = nextMillis }
        assertEquals(2026, nextCal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, nextCal.get(Calendar.MONTH))
        assertEquals(31, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, nextCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, nextCal.get(Calendar.MINUTE))
    }

    @Test
    fun `nextTriggerMillis respects local timezone hour and advances recurring cycles cleanly`() {
        val pkt = TimeZone.getTimeZone("Asia/Karachi")
        val pst = TimeZone.getTimeZone("America/Los_Angeles")
        val epochDay = DateTimeHelper.calendarFieldsToEpochDay(2026, Calendar.NOVEMBER, 27)
        val task = TaskEntity(
            id = 77L,
            title = "Daily Standup",
            hour = 9,
            minute = 30,
            hasAlarm = true,
            scheduledDateEpochDay = epochDay,
            repeatOption = RepeatOption.DAILY
        )

        // 08:00 local in both timezones should schedule 09:30 same day in that timezone
        val pktMorning = DateTimeHelper.epochDayToMillis(epochDay, pkt) + 8 * 3_600_000L
        val pktTrigger = DateTimeHelper.nextTriggerMillis(task, pktMorning, pkt)!!
        val pktCal = Calendar.getInstance(pkt).apply { timeInMillis = pktTrigger }
        assertEquals(9, pktCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, pktCal.get(Calendar.MINUTE))

        val pstMorning = DateTimeHelper.epochDayToMillis(epochDay, pst) + 8 * 3_600_000L
        val pstTrigger = DateTimeHelper.nextTriggerMillis(task, pstMorning, pst)!!
        assertNotEquals(pktTrigger, pstTrigger)

        // Advancing 61s past trigger schedules the next day's cycle
        val nextDayTrigger = DateTimeHelper.nextTriggerMillis(task, pktTrigger + 61_000L, pkt)!!
        assertEquals(epochDay + 1L, DateTimeHelper.todayEpochDay(nextDayTrigger, pkt))
    }

    @Test
    fun `12h and 24h hour conversions round-trip all 24 hours accurately`() {
        for (hour24 in 0..23) {
            val isPm = hour24 >= 12
            val display12 = DateTimeHelper.toDisplayHour(hour24, use24Hour = false)
            assertTrue(display12 in 1..12)
            assertEquals(hour24, DateTimeHelper.toHour24(display12, isPm = isPm, use24Hour = false))
            assertEquals(hour24, DateTimeHelper.toDisplayHour(hour24, use24Hour = true))
            assertEquals(hour24, DateTimeHelper.toHour24(hour24, isPm = isPm, use24Hour = true))
        }
        assertEquals(0, DateTimeHelper.toHour24(12, isPm = false, use24Hour = false))
        assertEquals(12, DateTimeHelper.toHour24(12, isPm = true, use24Hour = false))
        assertEquals(17, DateTimeHelper.toHour24(5, isPm = true, use24Hour = false))
        assertEquals(5, DateTimeHelper.toHour24(5, isPm = false, use24Hour = false))
    }

    @Test
    fun `voice parser extracts reference command Remind me tomorrow at 8 AM to study Accounting`() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 10, 0, 0)
        }
        val today = DateTimeHelper.todayEpochDay(nowCal.timeInMillis, tz)

        val parsed = VoiceCommandParser.parse(
            input = "Remind me tomorrow at 8 AM to study Accounting.",
            nowMillis = nowCal.timeInMillis,
            timeZone = tz
        )

        assertTrue(parsed is ParsedVoiceCommand.AddTask)
        val add = parsed as ParsedVoiceCommand.AddTask
        assertEquals("Study Accounting", add.title)
        assertEquals(today + 1L, add.scheduledDateEpochDay)
        assertEquals(8, add.hour)
        assertEquals(0, add.minute)
        assertEquals(TaskCategory.STUDY, add.category)
        assertTrue(add.hasAlarm)
        assertTrue(add.hasExplicitTime)
    }

    @Test
    fun `voice parser supports Urdu script and Roman Urdu reminder commands`() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 9, 0, 0)
        }
        val today = DateTimeHelper.todayEpochDay(nowCal.timeInMillis, tz)

        val urduParsed = VoiceCommandParser.parse(
            input = "کل صبح 8 بجے اکاؤنٹنگ پڑھنے کی یاد دہانی",
            nowMillis = nowCal.timeInMillis,
            preferredLanguage = TaskLanguage.URDU,
            timeZone = tz
        ) as ParsedVoiceCommand.AddTask
        assertEquals(today + 1L, urduParsed.scheduledDateEpochDay)
        assertEquals(8, urduParsed.hour)
        assertEquals(0, urduParsed.minute)
        assertEquals(TaskLanguage.URDU, urduParsed.language)
        assertEquals(TaskCategory.STUDY, urduParsed.category)

        val romanUrduParsed = VoiceCommandParser.parse(
            input = "kal shaam 7 baje Study Accounting ka alarm lagao",
            nowMillis = nowCal.timeInMillis,
            preferredLanguage = TaskLanguage.URDU,
            timeZone = tz
        ) as ParsedVoiceCommand.AddTask
        assertEquals("Study Accounting", romanUrduParsed.title)
        assertEquals(today + 1L, romanUrduParsed.scheduledDateEpochDay)
        assertEquals(19, romanUrduParsed.hour)
        assertEquals(0, romanUrduParsed.minute)
        assertTrue(romanUrduParsed.hasAlarm)
    }

    @Test
    fun `voice parser handles schedule status productivity and reschedule commands`() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 10, 0, 0)
        }
        val today = DateTimeHelper.todayEpochDay(nowCal.timeInMillis, tz)

        assertEquals(
            ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.TODAY),
            VoiceCommandParser.parse("Show today's schedule", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.TOMORROW),
            VoiceCommandParser.parse("Show tomorrow's schedule", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.UPCOMING),
            VoiceCommandParser.parse("Show upcoming tasks", nowCal.timeInMillis, timeZone = tz)
        )

        assertEquals(
            ParsedVoiceCommand.ShowTaskStatus(showCompleted = false),
            VoiceCommandParser.parse("Show pending tasks", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.ShowTaskStatus(showCompleted = true),
            VoiceCommandParser.parse("Show completed tasks", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.CompleteTask(""),
            VoiceCommandParser.parse("Mark a task completed", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.CompleteTask("Study Accounting"),
            VoiceCommandParser.parse("Complete Study Accounting", nowCal.timeInMillis, timeZone = tz)
        )

        val timer = VoiceCommandParser.parse("Start 15 minute focus timer", nowCal.timeInMillis, timeZone = tz)
            as ParsedVoiceCommand.StartFocusTimer
        assertEquals(15, timer.durationMinutes)
        assertEquals(
            ParsedVoiceCommand.ShowGoals,
            VoiceCommandParser.parse("Show my goals", nowCal.timeInMillis, timeZone = tz)
        )
        assertEquals(
            ParsedVoiceCommand.ShowTodayProgress,
            VoiceCommandParser.parse("Show today's progress", nowCal.timeInMillis, timeZone = tz)
        )

        val reschedule = VoiceCommandParser.parse(
            "Reschedule Study Accounting to tomorrow at 5 PM",
            nowCal.timeInMillis,
            timeZone = tz
        ) as ParsedVoiceCommand.RescheduleTask
        assertEquals("Study Accounting", reschedule.titleQuery)
        assertEquals(today + 1L, reschedule.requestedEpochDay)
        assertEquals(17, reschedule.requestedHour)
        assertEquals(0, reschedule.requestedMinute)
    }

    @Test
    fun `voice parser rejects invalid date time and flags ambiguous commands`() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 10, 0, 0)
        }

        val badTime = VoiceCommandParser.parse("Remind me at 25:00 to study", nowCal.timeInMillis, timeZone = tz)
        assertTrue(badTime is ParsedVoiceCommand.InvalidDateTime)

        val badDate = VoiceCommandParser.parse("Add task Meeting on February 30 at 9 AM", nowCal.timeInMillis, timeZone = tz)
        assertTrue(badDate is ParsedVoiceCommand.InvalidDateTime)

        val ambiguous = VoiceCommandParser.parse("maybe later please", nowCal.timeInMillis, timeZone = tz)
        assertTrue(ambiguous is ParsedVoiceCommand.Ambiguous)
    }

    @Test
    fun `suggestNextAvailableSlot avoids conflicting scheduled tasks`() {
        val tz = TimeZone.getTimeZone("UTC")
        val nowCal = Calendar.getInstance(tz).apply {
            clear()
            set(2026, Calendar.NOVEMBER, 27, 9, 0, 0)
        }
        val today = DateTimeHelper.todayEpochDay(nowCal.timeInMillis, tz)
        val target = TaskEntity(
            id = 1L,
            title = "Study Accounting",
            hour = 10,
            minute = 0,
            scheduledDateEpochDay = today
        )
        val blocker = TaskEntity(
            id = 2L,
            title = "Team Sync",
            hour = 11,
            minute = 0,
            scheduledDateEpochDay = today
        )

        val (slotDay, slotHour, slotMin) = VoiceCommandParser.suggestNextAvailableSlot(
            targetTask = target,
            allTasks = listOf(target, blocker),
            nowMillis = nowCal.timeInMillis,
            timeZone = tz
        )
        assertEquals(today, slotDay)
        assertEquals(11, slotHour)
        assertEquals(30, slotMin)
    }

    @Test
    fun `confirmed voice task saves to Room repository and schedules alarm without duplicates`() = runTest {
        val fakeDao = FakeTaskDao()
        val fakeScheduler = FakeReminderScheduler()
        val repo = RoomTaskRepository(fakeDao, fakeScheduler)

        val today = DateTimeHelper.todayEpochDay()
        val parsed = VoiceCommandParser.parse("Remind me tomorrow at 8 AM to study Accounting")
            as ParsedVoiceCommand.AddTask

        val savedId = repo.saveTask(
            TaskEntity(
                title = parsed.title,
                scheduledDateEpochDay = parsed.scheduledDateEpochDay,
                hour = parsed.hour,
                minute = parsed.minute,
                hasAlarm = parsed.hasAlarm,
                category = parsed.category,
                language = parsed.language
            )
        )
        assertTrue(savedId > 0L)
        assertEquals(1, fakeDao.items.value.size)
        assertEquals(1, fakeScheduler.scheduledTasks.size)
        assertEquals(today + 1L, fakeDao.getTaskById(savedId)!!.scheduledDateEpochDay)

        // Updating duplicate matching task preserves single record & single alarm
        val duplicate = fakeDao.getTaskById(savedId)!!.copy(priority = TaskPriority.HIGH)
        repo.saveTask(duplicate)
        assertEquals(1, fakeDao.items.value.size)
        assertEquals(1, fakeScheduler.scheduledTasks.size)
        assertEquals(TaskPriority.HIGH, fakeDao.getTaskById(savedId)!!.priority)
    }

    @Test
    fun `recent voice commands serialize and deserialize cleanly`() {
        val json = Json { ignoreUnknownKeys = true }
        val items = listOf(
            RecentVoiceCommand(
                id = 101L,
                commandText = "Remind me tomorrow at 8 AM to study Accounting",
                language = TaskLanguage.ENGLISH,
                outcomeSummary = "Scheduled \"Study Accounting\"",
                timestampMillis = 1_750_000_000_000L,
                succeeded = true
            )
        )
        val encoded = json.encodeToString(items)
        val decoded = json.decodeFromString<List<RecentVoiceCommand>>(encoded)
        assertEquals(items, decoded)
    }
}
