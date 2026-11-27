package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppThemeMode
import com.example.data.local.DailyRoutineEntity
import com.example.data.local.LocalBackupRepository
import com.example.data.local.RepeatOption
import com.example.data.local.RoutinePeriod
import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VoiceGenderPreference
import com.example.data.repository.RoutineRepository
import com.example.data.repository.TaskRepository
import com.example.domain.model.DailyProgressInfo
import com.example.domain.model.HistoryTimeFilter
import com.example.domain.model.NextAlarmInfo
import com.example.domain.model.RecentVoiceCommand
import com.example.domain.model.RoutineManagerState
import com.example.domain.model.TaskHistoryAnalytics
import com.example.domain.model.VoiceConfirmationState
import com.example.domain.model.VoiceNavigationTarget
import com.example.domain.model.VoiceRecognitionCapability
import com.example.domain.model.VoiceScheduleFilter
import com.example.domain.model.VoiceStatusMode
import com.example.domain.usecase.DashboardMetricsCalculator
import com.example.domain.usecase.DateTimeHelper
import com.example.domain.usecase.ParsedVoiceCommand
import com.example.domain.usecase.RoutineManagerLogic
import com.example.domain.usecase.TaskAnalyticsCalculator
import com.example.domain.usecase.VoiceCommandParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskVoiceUiState(
    val userName: String = "Kamran",
    val greeting: String = "Good Morning",
    val formattedDate: String = DateTimeHelper.formatFullDate(),
    val use24HourFormat: Boolean = false,
    val alarmSoundEnabled: Boolean = true,
    val voiceFeedbackEnabled: Boolean = true,
    val userPreferences: UserPreferences = UserPreferences(),
    val todayTasks: List<TaskEntity> = emptyList(),
    val allTasks: List<TaskEntity> = emptyList(),
    val completedTasks: List<TaskEntity> = emptyList(),
    val selectedScheduleEpochDay: Long = DateTimeHelper.todayEpochDay(),
    val scheduleTasksForSelectedDate: List<TaskEntity> = emptyList(),
    val nextAlarm: NextAlarmInfo? = null,
    val dailyProgress: DailyProgressInfo = DailyProgressInfo(0, 0, 0, 0),
    val isLoading: Boolean = true
)

data class VoiceAssistantUiState(
    val isSheetOpen: Boolean = false,
    val isListening: Boolean = false,
    val transcript: String = "",
    val statusMessage: String? = null,
    val statusMode: VoiceStatusMode = VoiceStatusMode.READY,
    val selectedLanguage: TaskLanguage = TaskLanguage.ENGLISH,
    val micRmsNormalized: Float = 0.18f,
    val capability: VoiceRecognitionCapability = VoiceRecognitionCapability(),
    val allowSystemSpeechFallback: Boolean = false,
    val confirmation: VoiceConfirmationState? = null,
    val focusTimerTotalSeconds: Int = 0,
    val focusTimerRemainingSeconds: Int = 0,
    val focusTimerRunning: Boolean = false,
    val focusTimerPaused: Boolean = false,
    val focusTimerLabel: String = "Deep Focus Session"
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class Navigate(val target: VoiceNavigationTarget) : UiEvent
}

class TaskVoiceViewModel(
    private val taskRepository: TaskRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val routineRepository: RoutineRepository? = null,
    private val backupRepository: LocalBackupRepository? = null
) : ViewModel() {

    init {
        if (routineRepository != null) {
            viewModelScope.launch {
                routineRepository.refreshAllRoutineReminders()
            }
        }
    }

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(20_000L)
        }
    }

    private val selectedScheduleEpochDay = MutableStateFlow(DateTimeHelper.todayEpochDay())
    private val selectedHistoryFilter = MutableStateFlow(HistoryTimeFilter.TODAY)

    val uiState: StateFlow<TaskVoiceUiState> = combine(
        taskRepository.observeAllTasks(),
        taskRepository.observeCompletedTasks(),
        preferencesRepository.preferencesFlow,
        selectedScheduleEpochDay,
        tickerFlow
    ) { allTasks, completedTasks, prefs, selectedEpochDay, nowMillis ->
        val todayEpochDay = DateTimeHelper.todayEpochDay(nowMillis)
        val chronologicalComparator = compareBy<TaskEntity> { it.hour }
            .thenBy { it.minute }
            .thenBy { it.id }

        val activeTodayTasks = allTasks
            .filter { DateTimeHelper.isTaskActiveOnDate(it, todayEpochDay) }
            .sortedWith(chronologicalComparator)

        val selectedDateTasks = allTasks
            .filter { DateTimeHelper.isTaskActiveOnDate(it, selectedEpochDay) }
            .sortedWith(chronologicalComparator)

        val (hour, _) = DateTimeHelper.currentHourAndMinute(nowMillis)
        TaskVoiceUiState(
            userName = prefs.userName,
            greeting = DateTimeHelper.greetingForHour(hour),
            formattedDate = DateTimeHelper.formatFullDate(nowMillis),
            use24HourFormat = prefs.use24HourFormat,
            alarmSoundEnabled = prefs.alarmSoundEnabled,
            voiceFeedbackEnabled = prefs.voiceFeedbackEnabled,
            userPreferences = prefs,
            todayTasks = activeTodayTasks,
            allTasks = allTasks.sortedWith(chronologicalComparator),
            completedTasks = completedTasks,
            selectedScheduleEpochDay = selectedEpochDay,
            scheduleTasksForSelectedDate = selectedDateTasks,
            nextAlarm = DashboardMetricsCalculator.calculateNextAlarm(
                tasks = allTasks,
                nowMillis = nowMillis,
                use24Hour = prefs.use24HourFormat
            ),
            dailyProgress = DashboardMetricsCalculator.calculateDailyProgress(activeTodayTasks),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaskVoiceUiState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val historyAnalytics: StateFlow<TaskHistoryAnalytics> = combine(
        selectedHistoryFilter,
        tickerFlow.map { DateTimeHelper.todayEpochDay(it) }.distinctUntilChanged()
    ) { filter, todayEpoch ->
        filter to todayEpoch
    }.flatMapLatest { (filter, todayEpoch) ->
        val nowForDay = DateTimeHelper.epochDayToMillis(todayEpoch) + 43_200_000L
        val range = TaskAnalyticsCalculator.dateRangeForFilter(filter, nowForDay)
        val weekRange = TaskAnalyticsCalculator.dateRangeForFilter(HistoryTimeFilter.THIS_WEEK, nowForDay)
        val (weekStartMillis, weekEndMillis) = TaskAnalyticsCalculator.weekMillisBounds(nowForDay)

        combine(
            taskRepository.observeTasksInRange(range.first, range.last),
            taskRepository.observeCompletedTasksForWeek(
                startMillis = weekStartMillis,
                endMillis = weekEndMillis,
                startEpochDay = weekRange.first,
                endEpochDay = weekRange.last
            ),
            preferencesRepository.preferencesFlow,
            tickerFlow
        ) { rangeTasks, weekCompletedTasks, prefs, nowMillis ->
            TaskAnalyticsCalculator.buildAnalytics(
                filter = filter,
                rangeTasks = rangeTasks,
                weekCompletedTasks = weekCompletedTasks,
                nowMillis = nowMillis,
                use24HourFormat = prefs.use24HourFormat
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaskHistoryAnalytics()
    )

    val routineManagerState: StateFlow<RoutineManagerState> = if (routineRepository == null) {
        MutableStateFlow(RoutineManagerState(isLoading = false)).asStateFlow()
    } else {
        combine(
            routineRepository.observeSections(),
            routineRepository.observeAllRoutines(),
            tickerFlow.map { DateTimeHelper.todayEpochDay(it) }.distinctUntilChanged()
        ) { sections, routines, todayEpoch ->
            RoutineManagerState(
                sectionGroups = RoutineManagerLogic.buildSectionGroups(sections, routines, todayEpoch),
                progress = RoutineManagerLogic.calculateProgress(sections, routines, todayEpoch),
                isLoading = false
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = RoutineManagerState()
        )
    }

    private val _voiceState = MutableStateFlow(VoiceAssistantUiState())
    val voiceState: StateFlow<VoiceAssistantUiState> = _voiceState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    fun selectScheduleDate(epochDay: Long) {
        selectedScheduleEpochDay.value = epochDay
    }

    fun selectHistoryFilter(filter: HistoryTimeFilter) {
        selectedHistoryFilter.value = filter
    }

    fun saveRoutine(
        existingId: Long? = null,
        title: String,
        notes: String,
        period: RoutinePeriod,
        hour: Int,
        minute: Int,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>,
        priority: TaskPriority,
        category: TaskCategory,
        hasAlarm: Boolean,
        voiceAnnouncementEnabled: Boolean,
        language: TaskLanguage,
        isEnabled: Boolean,
        sortOrder: Int = 0
    ) {
        val repo = routineRepository ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            val routine = DailyRoutineEntity(
                id = existingId ?: 0L,
                title = cleanTitle,
                notes = notes.trim(),
                period = period,
                hour = hour,
                minute = minute,
                sortOrder = sortOrder,
                isEnabled = isEnabled,
                hasAlarm = hasAlarm,
                voiceAnnouncementEnabled = voiceAnnouncementEnabled,
                language = language,
                priority = priority,
                category = category,
                repeatOption = repeatOption,
                repeatWeekdays = if (repeatOption == RepeatOption.WEEKLY) repeatWeekdays else emptySet()
            )
            repo.saveRoutine(routine)
            _events.emit(
                UiEvent.ShowMessage(
                    if (existingId != null) {
                        "Updated routine \"$cleanTitle\""
                    } else {
                        "Added routine \"$cleanTitle\""
                    }
                )
            )
        }
    }

    fun toggleRoutineEnabled(routine: DailyRoutineEntity) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.toggleRoutineEnabled(routine)
        }
    }

    fun toggleRoutineSectionEnabled(period: RoutinePeriod, enabled: Boolean) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.toggleSectionEnabled(period, enabled)
        }
    }

    fun updateRoutineSectionRepeat(
        period: RoutinePeriod,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>
    ) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.updateSectionRepeat(period, repeatOption, repeatWeekdays)
        }
    }

    fun toggleRoutineCompletion(routine: DailyRoutineEntity) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.toggleRoutineCompletion(routine)
        }
    }

    fun moveRoutine(routine: DailyRoutineEntity, moveUp: Boolean) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.moveRoutine(routine, moveUp)
        }
    }

    fun deleteRoutine(routineId: Long) {
        val repo = routineRepository ?: return
        viewModelScope.launch {
            repo.deleteRoutine(routineId)
            _events.emit(UiEvent.ShowMessage("Routine removed"))
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.toggleTaskCompletion(task)
        }
    }

    fun toggleTaskAlarm(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.toggleTaskAlarm(task)
        }
    }

    fun toggleVoiceAnnouncement(task: TaskEntity) {
        viewModelScope.launch {
            taskRepository.saveTask(
                task.copy(voiceAnnouncementEnabled = !task.voiceAnnouncementEnabled)
            )
        }
    }

    fun rescheduleTask(
        taskId: Long,
        newEpochDay: Long,
        newHour: Int,
        newMinute: Int
    ) {
        viewModelScope.launch {
            val existing = taskRepository.getTaskById(taskId) ?: return@launch
            val updated = existing.copy(
                scheduledDateEpochDay = newEpochDay,
                hour = newHour,
                minute = newMinute,
                hasAlarm = true
            )
            taskRepository.saveTask(updated)
            selectedScheduleEpochDay.value = newEpochDay
            val timeFormatted = DateTimeHelper.formatTime(newHour, newMinute, uiState.value.use24HourFormat)
            val dateFormatted = DateTimeHelper.formatEpochDay(newEpochDay)
            _events.emit(UiEvent.ShowMessage("Rescheduled \"${existing.title}\" to $dateFormatted at $timeFormatted"))
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            taskRepository.deleteTask(taskId)
            _events.emit(UiEvent.ShowMessage("Task deleted"))
        }
    }

    suspend fun loadTask(taskId: Long): TaskEntity? = taskRepository.getTaskById(taskId)

    fun saveTask(
        existingId: Long? = null,
        title: String,
        notes: String,
        scheduledDateEpochDay: Long,
        hour: Int,
        minute: Int,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>,
        priority: TaskPriority,
        voiceAnnouncementEnabled: Boolean,
        language: TaskLanguage,
        hasAlarm: Boolean = true,
        category: TaskCategory = TaskCategory.ROUTINE
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        val effectiveWeekdays = if (repeatOption == RepeatOption.WEEKLY) {
            repeatWeekdays
        } else {
            emptySet()
        }
        val isRecurring = repeatOption != RepeatOption.NEVER

        viewModelScope.launch {
            val existing = existingId?.let { taskRepository.getTaskById(it) }
            val entity = if (existing != null) {
                existing.copy(
                    title = cleanTitle,
                    notes = notes.trim(),
                    scheduledDateEpochDay = scheduledDateEpochDay,
                    hour = hour,
                    minute = minute,
                    hasAlarm = hasAlarm,
                    isRecurring = isRecurring,
                    repeatOption = repeatOption,
                    repeatWeekdays = effectiveWeekdays,
                    priority = priority,
                    voiceAnnouncementEnabled = voiceAnnouncementEnabled,
                    language = language,
                    category = existing.category
                )
            } else {
                TaskEntity(
                    title = cleanTitle,
                    notes = notes.trim(),
                    scheduledDateEpochDay = scheduledDateEpochDay,
                    hour = hour,
                    minute = minute,
                    isCompleted = false,
                    hasAlarm = hasAlarm,
                    isRecurring = isRecurring,
                    repeatOption = repeatOption,
                    repeatWeekdays = effectiveWeekdays,
                    priority = priority,
                    voiceAnnouncementEnabled = voiceAnnouncementEnabled,
                    language = language,
                    category = category
                )
            }
            taskRepository.saveTask(entity)
            selectedScheduleEpochDay.value = scheduledDateEpochDay
            val timeFormatted = DateTimeHelper.formatTime(hour, minute, uiState.value.use24HourFormat)
            _events.emit(
                UiEvent.ShowMessage(
                    if (existing != null) {
                        "Updated reminder for \"$cleanTitle\" ($timeFormatted)"
                    } else {
                        "Reminder scheduled for \"$cleanTitle\" ($timeFormatted)"
                    }
                )
            )
        }
    }

    fun updateUserName(name: String) {
        viewModelScope.launch {
            preferencesRepository.updateUserName(name)
            _events.emit(UiEvent.ShowMessage("Profile name updated"))
        }
    }

    fun updateProfile(name: String, email: String) {
        viewModelScope.launch {
            preferencesRepository.updateProfile(name, email)
            _events.emit(UiEvent.ShowMessage("Profile updated"))
        }
    }

    fun setUse24HourFormat(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUse24HourFormat(enabled) }
    }

    fun setAlarmSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAlarmSoundEnabled(enabled) }
    }

    fun setVoiceFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVoiceFeedbackEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDefaultSnoozeMinutes(minutes)
            _events.emit(
                UiEvent.ShowMessage(
                    if (minutes == 1) "Default snooze set to 1 minute"
                    else "Default snooze set to $minutes minutes"
                )
            )
        }
    }

    fun setDefaultAlarmSound(uri: String, displayName: String) {
        viewModelScope.launch {
            preferencesRepository.setDefaultAlarmSound(uri, displayName)
            _events.emit(UiEvent.ShowMessage("Default alarm sound: $displayName"))
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setPreferredLanguage(language: TaskLanguage) {
        viewModelScope.launch {
            preferencesRepository.setPreferredLanguage(language)
            _events.emit(UiEvent.ShowMessage("Language preference set to ${language.label}"))
        }
    }

    suspend fun generateBackupJson(): Result<String> {
        val repo = backupRepository
            ?: return Result.failure(IllegalStateException("Backup service unavailable"))
        return runCatching {
            repo.exportBackupJson(uiState.value.userPreferences)
        }
    }

    fun notifyBackupExported() {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Local backup saved successfully"))
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message))
        }
    }

    fun restoreFromBackupJson(rawJson: String) {
        val repo = backupRepository ?: return
        viewModelScope.launch {
            val result = repo.restoreFromBackupJson(rawJson)
            result.onSuccess { summary ->
                _events.emit(
                    UiEvent.ShowMessage(
                        "Restored ${summary.restoredTaskCount} tasks & ${summary.restoredRoutineCount} routines"
                    )
                )
            }.onFailure { error ->
                _events.emit(
                    UiEvent.ShowMessage(
                        error.message ?: "Unable to restore backup file"
                    )
                )
            }
        }
    }

    fun saveVoiceSettings(
        enginePackage: String,
        language: TaskLanguage,
        voiceGender: VoiceGenderPreference,
        voiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float,
        autoAnnouncement: Boolean,
        repeatAnnouncement: Boolean
    ) {
        viewModelScope.launch {
            preferencesRepository.saveVoiceSettings(
                enginePackage = enginePackage,
                language = language,
                voiceGender = voiceGender,
                voiceName = voiceName,
                speed = speed,
                pitch = pitch,
                volume = volume,
                autoAnnouncement = autoAnnouncement,
                repeatAnnouncement = repeatAnnouncement
            )
            _events.emit(UiEvent.ShowMessage("Voice settings saved"))
        }
    }

    fun clearCompletedHistory() {
        viewModelScope.launch {
            taskRepository.clearCompletedTasks()
            _events.emit(UiEvent.ShowMessage("Cleared completed tasks"))
        }
    }

    fun restoreDefaultSampleTasks() {
        viewModelScope.launch {
            taskRepository.restoreDefaultSampleTasks()
            routineRepository?.refreshAllRoutineReminders()
            _events.emit(UiEvent.ShowMessage("Sample schedule restored"))
        }
    }

    private var focusTimerJob: Job? = null

    fun openVoiceSheet(startListening: Boolean = true) {
        _voiceState.value = _voiceState.value.copy(
            isSheetOpen = true,
            isListening = startListening,
            transcript = "",
            statusMessage = null
        )
    }

    fun closeVoiceSheet() {
        _voiceState.value = _voiceState.value.copy(isSheetOpen = false, isListening = false)
    }

    fun setListening(listening: Boolean, statusMessage: String? = null) {
        _voiceState.value = _voiceState.value.copy(
            isListening = listening,
            statusMode = if (listening) VoiceStatusMode.LISTENING else VoiceStatusMode.READY,
            statusMessage = statusMessage
        )
    }

    fun updateVoiceTranscript(transcript: String) {
        _voiceState.value = _voiceState.value.copy(transcript = transcript)
    }

    fun setVoiceLanguage(language: TaskLanguage) {
        val supported = when (language) {
            TaskLanguage.ENGLISH -> TaskLanguage.ENGLISH
            TaskLanguage.URDU -> TaskLanguage.URDU
            TaskLanguage.PASHTO -> TaskLanguage.ENGLISH
        }
        _voiceState.value = _voiceState.value.copy(selectedLanguage = supported)
    }

    fun updateVoiceCapability(capability: VoiceRecognitionCapability) {
        _voiceState.value = _voiceState.value.copy(capability = capability)
    }

    fun setAllowSystemSpeechFallback(allowed: Boolean) {
        _voiceState.value = _voiceState.value.copy(allowSystemSpeechFallback = allowed)
    }

    fun onVoiceListeningStarted() {
        _voiceState.value = _voiceState.value.copy(
            isListening = true,
            statusMode = VoiceStatusMode.LISTENING,
            statusMessage = null,
            micRmsNormalized = 0.25f
        )
    }

    fun onVoiceRmsChanged(rmsNormalized: Float) {
        if (_voiceState.value.isListening) {
            _voiceState.value = _voiceState.value.copy(micRmsNormalized = rmsNormalized)
        }
    }

    fun onVoicePartialTranscript(partial: String) {
        _voiceState.value = _voiceState.value.copy(
            transcript = partial,
            statusMode = VoiceStatusMode.LISTENING
        )
    }

    fun onVoiceListeningError(
        title: String,
        message: String,
        canRetryPermission: Boolean = false,
        canOpenAppSettings: Boolean = false,
        canAllowSystemFallback: Boolean = false
    ) {
        _voiceState.value = _voiceState.value.copy(
            isListening = false,
            micRmsNormalized = 0.16f,
            statusMode = VoiceStatusMode.ERROR,
            statusMessage = message,
            confirmation = VoiceConfirmationState.ErrorFeedback(
                title = title,
                message = message,
                canRetryPermission = canRetryPermission,
                canOpenAppSettings = canOpenAppSettings,
                canAllowSystemFallback = canAllowSystemFallback
            )
        )
    }

    fun dismissVoiceConfirmation() {
        _voiceState.value = _voiceState.value.copy(
            statusMode = VoiceStatusMode.READY,
            statusMessage = null,
            confirmation = null
        )
    }

    fun processVoiceCommandForConfirmation(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            _voiceState.value = _voiceState.value.copy(
                isListening = false,
                statusMode = VoiceStatusMode.ERROR,
                confirmation = VoiceConfirmationState.AmbiguousCommand(
                    rawText = "",
                    reason = "No command text was received. Speak or type a command to continue.",
                    suggestions = listOf(
                        "Remind me tomorrow at 8 AM to study Accounting",
                        "Show today's schedule",
                        "Start focus timer"
                    )
                )
            )
            return
        }

        _voiceState.value = _voiceState.value.copy(
            isListening = false,
            micRmsNormalized = 0.16f,
            transcript = trimmed,
            statusMode = VoiceStatusMode.PROCESSING
        )

        viewModelScope.launch {
            val currentAllTasks = uiState.value.allTasks
            val nowMillis = System.currentTimeMillis()
            val todayEpoch = DateTimeHelper.todayEpochDay(nowMillis)
            val parsed = VoiceCommandParser.parse(
                input = trimmed,
                nowMillis = nowMillis,
                preferredLanguage = _voiceState.value.selectedLanguage
            )

            when (parsed) {
                is ParsedVoiceCommand.AddTask -> {
                    val duplicate = currentAllTasks.firstOrNull { existing ->
                        !existing.isCompleted &&
                            existing.title.equals(parsed.title, ignoreCase = true) &&
                            existing.scheduledDateEpochDay == parsed.scheduledDateEpochDay &&
                            existing.hour == parsed.hour &&
                            existing.minute == parsed.minute
                    }
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        statusMessage = if (duplicate != null) {
                            "A matching task already exists; confirming will update it without creating duplicates."
                        } else {
                            null
                        },
                        confirmation = VoiceConfirmationState.CreateTask(
                            title = parsed.title,
                            scheduledDateEpochDay = parsed.scheduledDateEpochDay,
                            hour = parsed.hour,
                            minute = parsed.minute,
                            category = parsed.category,
                            priority = TaskPriority.MEDIUM,
                            hasAlarm = parsed.hasAlarm,
                            language = parsed.language,
                            existingDuplicateTaskId = duplicate?.id
                        )
                    )
                }

                is ParsedVoiceCommand.CompleteTask -> {
                    val pendingTasks = currentAllTasks.filter { !it.isCompleted }
                    val matches = if (parsed.titleQuery.isBlank()) {
                        pendingTasks
                    } else {
                        pendingTasks.filter {
                            it.title.contains(parsed.titleQuery, ignoreCase = true)
                        }
                    }
                    if (matches.isEmpty()) {
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "No Matching Pending Task",
                                message = if (parsed.titleQuery.isBlank()) {
                                    "You don't have any pending tasks right now."
                                } else {
                                    "Couldn't find a pending task matching \"${parsed.titleQuery}\"."
                                }
                            )
                        )
                    } else {
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.READY,
                            confirmation = VoiceConfirmationState.CompleteTask(
                                query = parsed.titleQuery,
                                matchingTasks = matches,
                                selectedTaskId = if (matches.size == 1) matches.first().id else null
                            )
                        )
                    }
                }

                is ParsedVoiceCommand.RescheduleTask -> {
                    val pendingTasks = currentAllTasks.filter { !it.isCompleted }
                    val matches = if (parsed.titleQuery.isBlank()) {
                        pendingTasks
                    } else {
                        pendingTasks.filter {
                            it.title.contains(parsed.titleQuery, ignoreCase = true)
                        }
                    }
                    if (matches.isEmpty()) {
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "No Task Found to Reschedule",
                                message = if (parsed.titleQuery.isBlank()) {
                                    "There are no pending tasks available to reschedule."
                                } else {
                                    "Couldn't find an incomplete task matching \"${parsed.titleQuery}\"."
                                }
                            )
                        )
                    } else {
                        val selected = if (matches.size == 1) matches.first() else null
                        val seedTask = selected ?: matches.first()
                        val (slotDay, slotHour, slotMin) = if (parsed.requestedHour != null) {
                            Triple(
                                parsed.requestedEpochDay ?: seedTask.scheduledDateEpochDay,
                                parsed.requestedHour,
                                parsed.requestedMinute ?: 0
                            )
                        } else {
                            val suggested = VoiceCommandParser.suggestNextAvailableSlot(
                                targetTask = seedTask,
                                allTasks = currentAllTasks,
                                nowMillis = nowMillis
                            )
                            Triple(
                                parsed.requestedEpochDay ?: suggested.first,
                                suggested.second,
                                suggested.third
                            )
                        }
                        val reason = if (parsed.requestedHour != null) {
                            "Requested time extracted from command"
                        } else {
                            "Suggested open slot avoiding schedule conflicts"
                        }
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.READY,
                            confirmation = VoiceConfirmationState.RescheduleTask(
                                query = parsed.titleQuery,
                                matchingTasks = matches,
                                selectedTaskId = selected?.id,
                                suggestedEpochDay = slotDay,
                                suggestedHour = slotHour,
                                suggestedMinute = slotMin,
                                suggestionReason = reason
                            )
                        )
                    }
                }

                is ParsedVoiceCommand.ShowSchedule -> {
                    val chronological = compareBy<TaskEntity> { it.scheduledDateEpochDay }
                        .thenBy { it.hour }
                        .thenBy { it.minute }
                    val (title, targetEpoch, filtered) = when (parsed.filter) {
                        VoiceScheduleFilter.TODAY -> Triple(
                            "Today's Schedule",
                            todayEpoch,
                            currentAllTasks
                                .filter { DateTimeHelper.isTaskActiveOnDate(it, todayEpoch) }
                                .sortedWith(chronological)
                        )
                        VoiceScheduleFilter.TOMORROW -> {
                            val tomorrow = todayEpoch + 1L
                            Triple(
                                "Tomorrow's Schedule",
                                tomorrow,
                                currentAllTasks
                                    .filter { DateTimeHelper.isTaskActiveOnDate(it, tomorrow) }
                                    .sortedWith(chronological)
                            )
                        }
                        VoiceScheduleFilter.UPCOMING -> Triple(
                            "Upcoming Tasks",
                            null,
                            currentAllTasks
                                .filter { !it.isCompleted && it.scheduledDateEpochDay >= todayEpoch }
                                .sortedWith(chronological)
                                .take(8)
                        )
                    }
                    if (targetEpoch != null) {
                        selectedScheduleEpochDay.value = targetEpoch
                    }
                    recordRecentCommand(trimmed, "Viewed $title (${filtered.size})", true)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = VoiceConfirmationState.ScheduleOverview(
                            title = title,
                            filter = parsed.filter,
                            targetEpochDay = targetEpoch,
                            tasks = filtered
                        )
                    )
                }

                is ParsedVoiceCommand.ShowTaskStatus -> {
                    val filtered = if (parsed.showCompleted) {
                        currentAllTasks.filter { it.isCompleted }
                    } else {
                        currentAllTasks.filter { !it.isCompleted }
                    }
                    val label = if (parsed.showCompleted) "Completed Tasks" else "Pending Tasks"
                    recordRecentCommand(trimmed, "Viewed $label (${filtered.size})", true)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = VoiceConfirmationState.TaskStatusOverview(
                            title = label,
                            showCompleted = parsed.showCompleted,
                            tasks = filtered.take(10)
                        )
                    )
                }

                is ParsedVoiceCommand.StartFocusTimer -> {
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = VoiceConfirmationState.StartFocusTimer(
                            durationMinutes = parsed.durationMinutes,
                            label = parsed.label
                        )
                    )
                }

                is ParsedVoiceCommand.ShowGoals -> {
                    val goalProgress = routineManagerState.value.progress
                    recordRecentCommand(trimmed, "Checked daily goals (${goalProgress.percentage}%)", true)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = VoiceConfirmationState.ProductivityOverview(
                            title = "Your Daily Routine Goals",
                            subtitle = "${goalProgress.completedCount} of ${goalProgress.totalCount} active routines completed today",
                            completedCount = goalProgress.completedCount,
                            pendingCount = (goalProgress.totalCount - goalProgress.completedCount).coerceAtLeast(0),
                            totalCount = goalProgress.totalCount,
                            percentage = goalProgress.percentage,
                            navigationTarget = VoiceNavigationTarget.ROUTINES
                        )
                    )
                }

                is ParsedVoiceCommand.ShowTodayProgress -> {
                    val dp = uiState.value.dailyProgress
                    recordRecentCommand(trimmed, "Checked today's progress (${dp.percentage}%)", true)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = VoiceConfirmationState.ProductivityOverview(
                            title = "Today's Productivity Progress",
                            subtitle = "${dp.completedCount} completed • ${dp.pendingCount} pending",
                            completedCount = dp.completedCount,
                            pendingCount = dp.pendingCount,
                            totalCount = dp.totalCount,
                            percentage = dp.percentage,
                            navigationTarget = VoiceNavigationTarget.HISTORY
                        )
                    )
                }

                is ParsedVoiceCommand.Navigate -> {
                    recordRecentCommand(trimmed, "Opened ${parsed.target.name.lowercase()}", true)
                    _events.emit(UiEvent.Navigate(parsed.target))
                }

                is ParsedVoiceCommand.OpenAddScreen -> {
                    recordRecentCommand(trimmed, "Opened task creator", true)
                    _events.emit(UiEvent.Navigate(VoiceNavigationTarget.ADD_TASK))
                }

                is ParsedVoiceCommand.InvalidDateTime -> {
                    recordRecentCommand(trimmed, parsed.reason, false)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.ERROR,
                        confirmation = VoiceConfirmationState.ErrorFeedback(
                            title = "Invalid Date or Time",
                            message = parsed.reason
                        )
                    )
                }

                is ParsedVoiceCommand.Ambiguous -> {
                    recordRecentCommand(trimmed, "Needs clarification", false)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.ERROR,
                        confirmation = VoiceConfirmationState.AmbiguousCommand(
                            rawText = parsed.rawText,
                            reason = parsed.reason,
                            suggestions = parsed.suggestions
                        )
                    )
                }

                is ParsedVoiceCommand.Unrecognized -> {
                    recordRecentCommand(trimmed, "Unrecognized command", false)
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.ERROR,
                        confirmation = VoiceConfirmationState.AmbiguousCommand(
                            rawText = parsed.rawText,
                            reason = "I didn't recognize that command. Try one of the examples below or edit your text.",
                            suggestions = listOf(
                                "Remind me tomorrow at 8 AM to study Accounting",
                                "Show today's schedule",
                                "Start focus timer"
                            )
                        )
                    )
                }
            }
        }
    }

    fun updatePendingCreateTaskDraft(
        title: String,
        scheduledDateEpochDay: Long,
        hour: Int,
        minute: Int,
        category: TaskCategory,
        priority: TaskPriority,
        hasAlarm: Boolean,
        language: TaskLanguage
    ) {
        val current = _voiceState.value.confirmation as? VoiceConfirmationState.CreateTask ?: return
        val duplicate = uiState.value.allTasks.firstOrNull { existing ->
            !existing.isCompleted &&
                existing.title.equals(title.trim(), ignoreCase = true) &&
                existing.scheduledDateEpochDay == scheduledDateEpochDay &&
                existing.hour == hour &&
                existing.minute == minute
        }
        _voiceState.value = _voiceState.value.copy(
            statusMode = VoiceStatusMode.READY,
            confirmation = current.copy(
                title = title.trim(),
                scheduledDateEpochDay = scheduledDateEpochDay,
                hour = hour,
                minute = minute,
                category = category,
                priority = priority,
                hasAlarm = hasAlarm,
                language = language,
                existingDuplicateTaskId = duplicate?.id
            )
        )
    }

    fun selectCompleteTaskCandidate(taskId: Long) {
        val current = _voiceState.value.confirmation as? VoiceConfirmationState.CompleteTask ?: return
        _voiceState.value = _voiceState.value.copy(
            confirmation = current.copy(selectedTaskId = taskId)
        )
    }

    fun updateRescheduleSelection(
        taskId: Long,
        newEpochDay: Long? = null,
        newHour: Int? = null,
        newMinute: Int? = null
    ) {
        val current = _voiceState.value.confirmation as? VoiceConfirmationState.RescheduleTask ?: return
        val targetTask = current.matchingTasks.firstOrNull { it.id == taskId }
        val (slotDay, slotHour, slotMin) = if (newEpochDay != null && newHour != null && newMinute != null) {
            Triple(newEpochDay, newHour, newMinute)
        } else if (targetTask != null && current.selectedTaskId != taskId) {
            VoiceCommandParser.suggestNextAvailableSlot(targetTask, uiState.value.allTasks)
        } else {
            Triple(current.suggestedEpochDay, current.suggestedHour, current.suggestedMinute)
        }
        _voiceState.value = _voiceState.value.copy(
            confirmation = current.copy(
                selectedTaskId = taskId,
                suggestedEpochDay = slotDay,
                suggestedHour = slotHour,
                suggestedMinute = slotMin
            )
        )
    }

    fun confirmVoiceAction() {
        val confirmation = _voiceState.value.confirmation ?: return
        val transcriptText = _voiceState.value.transcript

        viewModelScope.launch {
            when (confirmation) {
                is VoiceConfirmationState.CreateTask -> {
                    val cleanTitle = confirmation.title.trim()
                    if (cleanTitle.isEmpty()) {
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "Task Title Required",
                                message = "Please edit the task and enter a title before confirming."
                            )
                        )
                        return@launch
                    }
                    runCatching {
                        val existing = confirmation.existingDuplicateTaskId?.let {
                            taskRepository.getTaskById(it)
                        }
                        val entity = if (existing != null) {
                            existing.copy(
                                title = cleanTitle,
                                scheduledDateEpochDay = confirmation.scheduledDateEpochDay,
                                hour = confirmation.hour,
                                minute = confirmation.minute,
                                category = confirmation.category,
                                priority = confirmation.priority,
                                hasAlarm = confirmation.hasAlarm,
                                voiceAnnouncementEnabled = true,
                                language = confirmation.language
                            )
                        } else {
                            TaskEntity(
                                title = cleanTitle,
                                scheduledDateEpochDay = confirmation.scheduledDateEpochDay,
                                hour = confirmation.hour,
                                minute = confirmation.minute,
                                isCompleted = false,
                                hasAlarm = confirmation.hasAlarm,
                                isRecurring = false,
                                repeatOption = RepeatOption.NEVER,
                                priority = confirmation.priority,
                                voiceAnnouncementEnabled = true,
                                language = confirmation.language,
                                category = confirmation.category
                            )
                        }
                        taskRepository.saveTask(entity)
                    }.onSuccess {
                        selectedScheduleEpochDay.value = confirmation.scheduledDateEpochDay
                        val timeText = DateTimeHelper.formatTime(
                            confirmation.hour,
                            confirmation.minute,
                            uiState.value.use24HourFormat
                        )
                        val dateText = DateTimeHelper.formatEpochDay(confirmation.scheduledDateEpochDay)
                        recordRecentCommand(
                            transcriptText.ifBlank { cleanTitle },
                            "Scheduled \"$cleanTitle\" ($dateText, $timeText)",
                            true
                        )
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.READY,
                            confirmation = null,
                            statusMessage = "Saved \"$cleanTitle\" for $dateText at $timeText."
                        )
                        _events.emit(UiEvent.ShowMessage("Reminder scheduled: $cleanTitle ($timeText)"))
                    }.onFailure { err ->
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "Database Error",
                                message = err.message ?: "Unable to save task to the local database."
                            )
                        )
                    }
                }

                is VoiceConfirmationState.CompleteTask -> {
                    val targetId = confirmation.selectedTaskId
                    val target = confirmation.matchingTasks.firstOrNull { it.id == targetId }
                    if (target == null) {
                        _voiceState.value = _voiceState.value.copy(
                            statusMessage = "Select one of the matching tasks above before confirming."
                        )
                        return@launch
                    }
                    runCatching {
                        if (!target.isCompleted) {
                            taskRepository.toggleTaskCompletion(target)
                        }
                    }.onSuccess {
                        recordRecentCommand(
                            transcriptText.ifBlank { "Complete ${target.title}" },
                            "Completed \"${target.title}\"",
                            true
                        )
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.READY,
                            confirmation = null,
                            statusMessage = "Marked \"${target.title}\" as completed."
                        )
                        _events.emit(UiEvent.ShowMessage("Completed \"${target.title}\""))
                    }.onFailure { err ->
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "Database Error",
                                message = err.message ?: "Failed to update task status."
                            )
                        )
                    }
                }

                is VoiceConfirmationState.RescheduleTask -> {
                    val targetId = confirmation.selectedTaskId
                    val target = confirmation.matchingTasks.firstOrNull { it.id == targetId }
                    if (target == null) {
                        _voiceState.value = _voiceState.value.copy(
                            statusMessage = "Select the task you want to reschedule first."
                        )
                        return@launch
                    }
                    runCatching {
                        val updated = target.copy(
                            scheduledDateEpochDay = confirmation.suggestedEpochDay,
                            hour = confirmation.suggestedHour,
                            minute = confirmation.suggestedMinute,
                            hasAlarm = true
                        )
                        taskRepository.saveTask(updated)
                    }.onSuccess {
                        selectedScheduleEpochDay.value = confirmation.suggestedEpochDay
                        val newTime = DateTimeHelper.formatTime(
                            confirmation.suggestedHour,
                            confirmation.suggestedMinute,
                            uiState.value.use24HourFormat
                        )
                        recordRecentCommand(
                            transcriptText.ifBlank { "Reschedule ${target.title}" },
                            "Rescheduled \"${target.title}\" to $newTime",
                            true
                        )
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.READY,
                            confirmation = null,
                            statusMessage = "Rescheduled \"${target.title}\" to $newTime."
                        )
                        _events.emit(UiEvent.ShowMessage("Rescheduled \"${target.title}\" to $newTime"))
                    }.onFailure { err ->
                        _voiceState.value = _voiceState.value.copy(
                            statusMode = VoiceStatusMode.ERROR,
                            confirmation = VoiceConfirmationState.ErrorFeedback(
                                title = "Database Error",
                                message = err.message ?: "Failed to reschedule task."
                            )
                        )
                    }
                }

                is VoiceConfirmationState.StartFocusTimer -> {
                    startFocusTimer(confirmation.durationMinutes, confirmation.label)
                    recordRecentCommand(
                        transcriptText.ifBlank { "Start ${confirmation.durationMinutes} min focus timer" },
                        "Started ${confirmation.durationMinutes} min focus timer",
                        true
                    )
                    _voiceState.value = _voiceState.value.copy(
                        statusMode = VoiceStatusMode.READY,
                        confirmation = null,
                        statusMessage = "Focus timer running (${confirmation.durationMinutes} mins)."
                    )
                }

                is VoiceConfirmationState.ScheduleOverview -> {
                    confirmation.targetEpochDay?.let { selectedScheduleEpochDay.value = it }
                    _events.emit(UiEvent.Navigate(VoiceNavigationTarget.SCHEDULE))
                }

                is VoiceConfirmationState.TaskStatusOverview -> {
                    _events.emit(
                        UiEvent.Navigate(
                            if (confirmation.showCompleted) VoiceNavigationTarget.HISTORY
                            else VoiceNavigationTarget.SCHEDULE
                        )
                    )
                }

                is VoiceConfirmationState.ProductivityOverview -> {
                    _events.emit(UiEvent.Navigate(confirmation.navigationTarget))
                }

                is VoiceConfirmationState.AmbiguousCommand,
                is VoiceConfirmationState.ErrorFeedback -> {
                    dismissVoiceConfirmation()
                }
            }
        }
    }

    fun startFocusTimer(durationMinutes: Int, label: String = "Deep Focus Session") {
        val totalSeconds = (durationMinutes.coerceIn(1, 180)) * 60
        focusTimerJob?.cancel()
        _voiceState.value = _voiceState.value.copy(
            focusTimerTotalSeconds = totalSeconds,
            focusTimerRemainingSeconds = totalSeconds,
            focusTimerRunning = true,
            focusTimerPaused = false,
            focusTimerLabel = label
        )
        launchFocusTicker()
    }

    fun toggleFocusTimerPause() {
        val current = _voiceState.value
        if (!current.focusTimerRunning) return
        if (current.focusTimerPaused) {
            _voiceState.value = current.copy(focusTimerPaused = false)
            launchFocusTicker()
        } else {
            focusTimerJob?.cancel()
            _voiceState.value = current.copy(focusTimerPaused = true)
        }
    }

    fun resetFocusTimer() {
        val current = _voiceState.value
        if (!current.focusTimerRunning) return
        focusTimerJob?.cancel()
        _voiceState.value = current.copy(
            focusTimerRemainingSeconds = current.focusTimerTotalSeconds,
            focusTimerPaused = false
        )
        launchFocusTicker()
    }

    fun stopFocusTimer() {
        focusTimerJob?.cancel()
        _voiceState.value = _voiceState.value.copy(
            focusTimerRunning = false,
            focusTimerPaused = false,
            focusTimerRemainingSeconds = 0
        )
    }

    private fun launchFocusTicker() {
        focusTimerJob?.cancel()
        focusTimerJob = viewModelScope.launch {
            while (_voiceState.value.focusTimerRunning &&
                !_voiceState.value.focusTimerPaused &&
                _voiceState.value.focusTimerRemainingSeconds > 0
            ) {
                delay(1_000L)
                val cur = _voiceState.value
                if (!cur.focusTimerRunning || cur.focusTimerPaused) break
                val next = (cur.focusTimerRemainingSeconds - 1).coerceAtLeast(0)
                if (next == 0) {
                    _voiceState.value = cur.copy(
                        focusTimerRemainingSeconds = 0,
                        focusTimerRunning = false,
                        focusTimerPaused = false,
                        statusMessage = "Focus session completed! Great work."
                    )
                    _events.emit(UiEvent.ShowMessage("Focus timer finished!"))
                    break
                } else {
                    _voiceState.value = cur.copy(focusTimerRemainingSeconds = next)
                }
            }
        }
    }

    private fun recordRecentCommand(
        commandText: String,
        outcomeSummary: String,
        succeeded: Boolean
    ) {
        val clean = commandText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferencesRepository.addRecentVoiceCommand(
                RecentVoiceCommand(
                    id = System.currentTimeMillis(),
                    commandText = clean,
                    language = _voiceState.value.selectedLanguage,
                    outcomeSummary = outcomeSummary,
                    timestampMillis = System.currentTimeMillis(),
                    succeeded = succeeded
                )
            )
        }
    }

    fun clearRecentVoiceCommands() {
        viewModelScope.launch {
            preferencesRepository.clearRecentVoiceCommands()
            _events.emit(UiEvent.ShowMessage("Recent voice commands cleared"))
        }
    }

    fun submitVoiceCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            when (val parsed = VoiceCommandParser.parse(trimmed)) {
                is ParsedVoiceCommand.AddTask -> {
                    taskRepository.createQuickVoiceTask(
                        title = parsed.title,
                        hour = parsed.hour,
                        minute = parsed.minute,
                        hasAlarm = parsed.hasAlarm,
                        category = parsed.category
                    )
                    val formattedTime = DateTimeHelper.formatTime(
                        parsed.hour,
                        parsed.minute,
                        uiState.value.use24HourFormat
                    )
                    _voiceState.value = _voiceState.value.copy(isSheetOpen = false, isListening = false)
                    _events.emit(UiEvent.ShowMessage("Scheduled \"${parsed.title}\" at $formattedTime"))
                }

                is ParsedVoiceCommand.CompleteTask -> {
                    val match = uiState.value.todayTasks.firstOrNull {
                        !it.isCompleted && it.title.contains(parsed.titleQuery, ignoreCase = true)
                    }
                    if (match != null) {
                        taskRepository.toggleTaskCompletion(match)
                        _voiceState.value = _voiceState.value.copy(isSheetOpen = false, isListening = false)
                        _events.emit(UiEvent.ShowMessage("Completed \"${match.title}\""))
                    } else {
                        _voiceState.value = _voiceState.value.copy(
                            isListening = false,
                            statusMessage = "Couldn't find pending task matching \"${parsed.titleQuery}\""
                        )
                    }
                }

                is ParsedVoiceCommand.Navigate -> {
                    _voiceState.value = _voiceState.value.copy(isSheetOpen = false, isListening = false)
                    _events.emit(UiEvent.Navigate(parsed.target))
                }

                is ParsedVoiceCommand.OpenAddScreen -> {
                    _voiceState.value = _voiceState.value.copy(isSheetOpen = false, isListening = false)
                    _events.emit(UiEvent.Navigate(VoiceNavigationTarget.ADD_TASK))
                }

                else -> {
                    _voiceState.value = _voiceState.value.copy(
                        isListening = false,
                        statusMessage = "Try saying \"Add task Review Notes at 4 PM\" or \"Complete Morning Routine\"."
                    )
                }
            }
        }
    }

    class Factory(
        private val taskRepository: TaskRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val routineRepository: RoutineRepository? = null,
        private val backupRepository: LocalBackupRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TaskVoiceViewModel::class.java)) {
                return TaskVoiceViewModel(
                    taskRepository = taskRepository,
                    preferencesRepository = preferencesRepository,
                    routineRepository = routineRepository,
                    backupRepository = backupRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
