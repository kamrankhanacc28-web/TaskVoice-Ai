package com.example.data.local

import com.example.data.reminder.TaskReminderScheduler
import com.example.domain.usecase.RoutineManagerLogic
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TaskVoiceBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val preferences: BackupPreferencesDto,
    val tasks: List<BackupTaskDto>,
    val routineSections: List<BackupRoutineSectionDto> = emptyList(),
    val routines: List<BackupRoutineDto> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BackupPreferencesDto(
    val userName: String = "Kamran",
    val userEmail: String = "",
    val use24HourFormat: Boolean = false,
    val alarmSoundEnabled: Boolean = true,
    val voiceFeedbackEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 5,
    val defaultAlarmSoundUri: String = "",
    val defaultAlarmSoundName: String = "System Default",
    val themeMode: String = AppThemeMode.DARK.name,
    val ttsEnginePackage: String = "",
    val preferredLanguage: String = TaskLanguage.ENGLISH.name,
    val preferredVoiceGender: String = VoiceGenderPreference.AUTO.name,
    val preferredVoiceName: String = "",
    val preferredVoicesByLanguage: Map<String, String> = emptyMap(),
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val autoVoiceAnnouncement: Boolean = true,
    val repeatAnnouncement: Boolean = true,
    val alarmDurationSeconds: Int = 60,
    val alarmRepeatIntervalSeconds: Int = 5
)

@Serializable
data class BackupTaskDto(
    val id: Long,
    val title: String,
    val hour: Int,
    val minute: Int,
    val isCompleted: Boolean = false,
    val hasAlarm: Boolean = true,
    val isRecurring: Boolean = false,
    val category: String = TaskCategory.ROUTINE.name,
    val notes: String = "",
    val scheduledDateEpochDay: Long,
    val repeatOption: String = RepeatOption.NEVER.name,
    val repeatWeekdays: List<Int> = emptyList(),
    val priority: String = TaskPriority.MEDIUM.name,
    val voiceAnnouncementEnabled: Boolean = true,
    val language: String = TaskLanguage.ENGLISH.name,
    val snoozeUntilMillis: Long? = null,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val routineId: Long? = null
)

@Serializable
data class BackupRoutineSectionDto(
    val period: String,
    val isEnabled: Boolean = true,
    val repeatOption: String = RepeatOption.DAILY.name,
    val repeatWeekdays: List<Int> = emptyList()
)

@Serializable
data class BackupRoutineDto(
    val id: Long,
    val title: String,
    val notes: String = "",
    val period: String = RoutinePeriod.MORNING.name,
    val hour: Int,
    val minute: Int,
    val sortOrder: Int = 0,
    val isEnabled: Boolean = true,
    val hasAlarm: Boolean = true,
    val voiceAnnouncementEnabled: Boolean = true,
    val language: String = TaskLanguage.ENGLISH.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val category: String = TaskCategory.ROUTINE.name,
    val repeatOption: String = RepeatOption.DAILY.name,
    val repeatWeekdays: List<Int> = emptyList(),
    val lastCompletedEpochDay: Long? = null,
    val createdAtMillis: Long = 0L
)

data class RestoreSummary(
    val restoredTaskCount: Int,
    val restoredRoutineCount: Int,
    val restoredPreferences: UserPreferences
)

object LocalBackupManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun buildBackupPayload(
        preferences: UserPreferences,
        tasks: List<TaskEntity>,
        sections: List<RoutineSectionEntity>,
        routines: List<DailyRoutineEntity>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): TaskVoiceBackupPayload {
        return TaskVoiceBackupPayload(
            schemaVersion = TaskVoiceBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = exportedAtMillis,
            preferences = BackupPreferencesDto(
                userName = preferences.userName,
                userEmail = preferences.userEmail,
                use24HourFormat = preferences.use24HourFormat,
                alarmSoundEnabled = preferences.alarmSoundEnabled,
                voiceFeedbackEnabled = preferences.voiceFeedbackEnabled,
                notificationsEnabled = preferences.notificationsEnabled,
                defaultSnoozeMinutes = preferences.defaultSnoozeMinutes,
                defaultAlarmSoundUri = preferences.defaultAlarmSoundUri,
                defaultAlarmSoundName = preferences.defaultAlarmSoundName,
                themeMode = preferences.themeMode.name,
                ttsEnginePackage = preferences.ttsEnginePackage,
                preferredLanguage = preferences.preferredLanguage.name,
                preferredVoiceGender = preferences.preferredVoiceGender.name,
                preferredVoiceName = preferences.preferredVoiceName,
                preferredVoicesByLanguage = preferences.preferredVoicesByLanguage,
                speechSpeed = preferences.speechSpeed,
                speechPitch = preferences.speechPitch,
                speechVolume = preferences.speechVolume,
                autoVoiceAnnouncement = preferences.autoVoiceAnnouncement,
                repeatAnnouncement = preferences.repeatAnnouncement,
                alarmDurationSeconds = preferences.alarmDurationSeconds,
                alarmRepeatIntervalSeconds = preferences.alarmRepeatIntervalSeconds
            ),
            tasks = tasks.map { task ->
                BackupTaskDto(
                    id = task.id,
                    title = task.title,
                    hour = task.hour,
                    minute = task.minute,
                    isCompleted = task.isCompleted,
                    hasAlarm = task.hasAlarm,
                    isRecurring = task.isRecurring,
                    category = task.category.name,
                    notes = task.notes,
                    scheduledDateEpochDay = task.scheduledDateEpochDay,
                    repeatOption = task.repeatOption.name,
                    repeatWeekdays = task.repeatWeekdays.sorted(),
                    priority = task.priority.name,
                    voiceAnnouncementEnabled = task.voiceAnnouncementEnabled,
                    language = task.language.name,
                    snoozeUntilMillis = task.snoozeUntilMillis,
                    completedAtMillis = task.completedAtMillis,
                    createdAtMillis = task.createdAtMillis,
                    routineId = task.routineId
                )
            },
            routineSections = sections.map { sec ->
                BackupRoutineSectionDto(
                    period = sec.period.name,
                    isEnabled = sec.isEnabled,
                    repeatOption = sec.repeatOption.name,
                    repeatWeekdays = sec.repeatWeekdays.sorted()
                )
            },
            routines = routines.map { routine ->
                BackupRoutineDto(
                    id = routine.id,
                    title = routine.title,
                    notes = routine.notes,
                    period = routine.period.name,
                    hour = routine.hour,
                    minute = routine.minute,
                    sortOrder = routine.sortOrder,
                    isEnabled = routine.isEnabled,
                    hasAlarm = routine.hasAlarm,
                    voiceAnnouncementEnabled = routine.voiceAnnouncementEnabled,
                    language = routine.language.name,
                    priority = routine.priority.name,
                    category = routine.category.name,
                    repeatOption = routine.repeatOption.name,
                    repeatWeekdays = routine.repeatWeekdays.sorted(),
                    lastCompletedEpochDay = routine.lastCompletedEpochDay,
                    createdAtMillis = routine.createdAtMillis
                )
            }
        )
    }

    fun encodeBackupJson(payload: TaskVoiceBackupPayload): String =
        json.encodeToString(payload)

    fun decodeBackupJson(rawJson: String): Result<TaskVoiceBackupPayload> = runCatching {
        require(rawJson.isNotBlank()) { "The selected backup file is empty." }
        val payload = json.decodeFromString<TaskVoiceBackupPayload>(rawJson)
        require(payload.schemaVersion in 1..TaskVoiceBackupPayload.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup version (${payload.schemaVersion})."
        }
        payload
    }

    suspend fun restoreFromPayload(
        payload: TaskVoiceBackupPayload,
        taskDao: TaskDao,
        routineDao: RoutineDao,
        reminderScheduler: TaskReminderScheduler?
    ): RestoreSummary {
        // Cancel existing scheduled alarms before replacing data
        taskDao.getAllTasksSnapshot().forEach { existing ->
            reminderScheduler?.cancel(existing.id)
        }

        val restoredRoutines = payload.routines.mapNotNull { dto ->
            val cleanTitle = dto.title.trim()
            if (cleanTitle.isEmpty()) return@mapNotNull null
            DailyRoutineEntity(
                id = dto.id.coerceAtLeast(0L),
                title = cleanTitle,
                notes = dto.notes,
                period = enumOrDefault(dto.period, RoutinePeriod.MORNING),
                hour = dto.hour.coerceIn(0, 23),
                minute = dto.minute.coerceIn(0, 59),
                sortOrder = dto.sortOrder.coerceAtLeast(0),
                isEnabled = dto.isEnabled,
                hasAlarm = dto.hasAlarm,
                voiceAnnouncementEnabled = dto.voiceAnnouncementEnabled,
                language = enumOrDefault(dto.language, TaskLanguage.ENGLISH),
                priority = enumOrDefault(dto.priority, TaskPriority.MEDIUM),
                category = enumOrDefault(dto.category, TaskCategory.ROUTINE),
                repeatOption = enumOrDefault(dto.repeatOption, RepeatOption.DAILY),
                repeatWeekdays = dto.repeatWeekdays.toSet(),
                lastCompletedEpochDay = dto.lastCompletedEpochDay,
                createdAtMillis = if (dto.createdAtMillis > 0L) dto.createdAtMillis else System.currentTimeMillis()
            )
        }

        val restoredSectionsByPeriod = payload.routineSections.associate { dto ->
            val period = enumOrDefault(dto.period, RoutinePeriod.MORNING)
            period to RoutineSectionEntity(
                period = period,
                isEnabled = dto.isEnabled,
                repeatOption = enumOrDefault(dto.repeatOption, RepeatOption.DAILY),
                repeatWeekdays = dto.repeatWeekdays.toSet().ifEmpty { WeekdayHelper.allDays }
            )
        }
        val completeSections = RoutinePeriod.entries.map { period ->
            restoredSectionsByPeriod[period] ?: RoutineSectionEntity(
                period = period,
                isEnabled = true,
                repeatOption = RepeatOption.DAILY,
                repeatWeekdays = WeekdayHelper.allDays
            )
        }

        val validRoutineIds = restoredRoutines.map { it.id }.filter { it > 0L }.toSet()
        val restoredTasks = payload.tasks.mapNotNull { dto ->
            val cleanTitle = dto.title.trim()
            if (cleanTitle.isEmpty()) return@mapNotNull null
            val validRoutineId = dto.routineId?.takeIf { it in validRoutineIds }
            TaskEntity(
                id = dto.id.coerceAtLeast(0L),
                title = cleanTitle,
                hour = dto.hour.coerceIn(0, 23),
                minute = dto.minute.coerceIn(0, 59),
                isCompleted = dto.isCompleted,
                hasAlarm = dto.hasAlarm,
                isRecurring = dto.isRecurring,
                category = enumOrDefault(dto.category, TaskCategory.ROUTINE),
                notes = dto.notes,
                scheduledDateEpochDay = dto.scheduledDateEpochDay,
                repeatOption = enumOrDefault(dto.repeatOption, RepeatOption.NEVER),
                repeatWeekdays = dto.repeatWeekdays.toSet(),
                priority = enumOrDefault(dto.priority, TaskPriority.MEDIUM),
                voiceAnnouncementEnabled = dto.voiceAnnouncementEnabled,
                language = enumOrDefault(dto.language, TaskLanguage.ENGLISH),
                snoozeUntilMillis = dto.snoozeUntilMillis,
                completedAtMillis = dto.completedAtMillis,
                createdAtMillis = if (dto.createdAtMillis > 0L) dto.createdAtMillis else System.currentTimeMillis(),
                routineId = validRoutineId
            )
        }

        taskDao.deleteAllTasks()
        routineDao.deleteAllRoutines()
        routineDao.deleteAllSections()

        routineDao.insertSectionsIfMissing(completeSections)
        if (restoredRoutines.isNotEmpty()) {
            routineDao.insertRoutines(restoredRoutines)
        }
        if (restoredTasks.isNotEmpty()) {
            taskDao.insertAll(restoredTasks)
        }

        // Sync routine reminders and reschedule all active alarms
        RoutineManagerLogic.syncAllRoutines(
            routineDao = routineDao,
            taskDao = taskDao,
            reminderScheduler = reminderScheduler
        )
        val finalTasks = taskDao.getAllTasksSnapshot()
        reminderScheduler?.rescheduleAllActiveAlarms(finalTasks)

        val prefDto = payload.preferences
        val restoredPrefs = UserPreferences(
            userName = prefDto.userName.ifBlank { "Kamran" },
            userEmail = prefDto.userEmail,
            use24HourFormat = prefDto.use24HourFormat,
            alarmSoundEnabled = prefDto.alarmSoundEnabled,
            voiceFeedbackEnabled = prefDto.voiceFeedbackEnabled,
            notificationsEnabled = prefDto.notificationsEnabled,
            defaultSnoozeMinutes = prefDto.defaultSnoozeMinutes.coerceIn(1, 60),
            defaultAlarmSoundUri = prefDto.defaultAlarmSoundUri,
            defaultAlarmSoundName = prefDto.defaultAlarmSoundName.ifBlank { "System Default" },
            themeMode = enumOrDefault(prefDto.themeMode, AppThemeMode.DARK),
            ttsEnginePackage = prefDto.ttsEnginePackage,
            preferredLanguage = enumOrDefault(prefDto.preferredLanguage, TaskLanguage.ENGLISH),
            preferredVoiceGender = enumOrDefault(prefDto.preferredVoiceGender, VoiceGenderPreference.AUTO),
            preferredVoiceName = prefDto.preferredVoiceName,
            preferredVoicesByLanguage = prefDto.preferredVoicesByLanguage,
            speechSpeed = prefDto.speechSpeed.coerceIn(0.5f, 2.0f),
            speechPitch = prefDto.speechPitch.coerceIn(0.5f, 2.0f),
            speechVolume = prefDto.speechVolume.coerceIn(0.0f, 1.0f),
            autoVoiceAnnouncement = prefDto.autoVoiceAnnouncement,
            repeatAnnouncement = prefDto.repeatAnnouncement,
            alarmDurationSeconds = UserPreferencesRepository.normalizeAlarmDuration(prefDto.alarmDurationSeconds),
            alarmRepeatIntervalSeconds = UserPreferencesRepository.normalizeRepeatInterval(prefDto.alarmRepeatIntervalSeconds)
        )

        return RestoreSummary(
            restoredTaskCount = finalTasks.size,
            restoredRoutineCount = restoredRoutines.size,
            restoredPreferences = restoredPrefs
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}

interface LocalBackupRepository {
    suspend fun exportBackupJson(preferences: UserPreferences): String
    suspend fun restoreFromBackupJson(rawJson: String): Result<RestoreSummary>
}

class RoomLocalBackupRepository(
    private val taskDao: TaskDao,
    private val routineDao: RoutineDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: TaskReminderScheduler? = null
) : LocalBackupRepository {

    override suspend fun exportBackupJson(preferences: UserPreferences): String {
        val tasks = taskDao.getAllTasksSnapshot()
        val sections = routineDao.getSectionsSnapshot()
        val routines = routineDao.getAllRoutinesSnapshot()
        val nowMillis = System.currentTimeMillis()
        val payload = LocalBackupManager.buildBackupPayload(
            preferences = preferences,
            tasks = tasks,
            sections = sections,
            routines = routines,
            exportedAtMillis = nowMillis
        )
        preferencesRepository.setLastBackupEpochMillis(nowMillis)
        return LocalBackupManager.encodeBackupJson(payload)
    }

    override suspend fun restoreFromBackupJson(rawJson: String): Result<RestoreSummary> {
        val decoded = LocalBackupManager.decodeBackupJson(rawJson)
        val payload = decoded.getOrElse { return Result.failure(it) }
        return runCatching {
            val summary = LocalBackupManager.restoreFromPayload(
                payload = payload,
                taskDao = taskDao,
                routineDao = routineDao,
                reminderScheduler = reminderScheduler
            )
            preferencesRepository.restoreFromBackup(summary.restoredPreferences)
            summary
        }
    }
}

