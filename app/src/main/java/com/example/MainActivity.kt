package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppThemeMode
import com.example.data.local.RoomLocalBackupRepository
import com.example.data.local.TaskVoiceDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.reminder.AlarmManagerReminderScheduler
import com.example.data.repository.RoomRoutineRepository
import com.example.data.repository.RoomTaskRepository
import com.example.domain.model.VoiceNavigationTarget
import com.example.ui.components.BottomNavTab
import com.example.ui.components.TaskVoiceBottomBar
import com.example.ui.components.VoiceCommandSheet
import com.example.ui.navigation.AddTaskRoute
import com.example.ui.navigation.HistoryRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.RoutinesRoute
import com.example.ui.navigation.ScheduleRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.VoiceAssistantRoute
import com.example.ui.navigation.VoiceSettingsRoute
import com.example.ui.screens.AddEditTaskScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.screens.VoiceSettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TaskVoiceTheme
import com.example.ui.viewmodel.TaskVoiceViewModel
import com.example.ui.viewmodel.UiEvent
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val prefsRepo = remember { UserPreferencesRepository(applicationContext) }
            val currentPrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val isDark = when (currentPrefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            MyApplicationTheme(darkTheme = isDark) {
                TaskVoiceApp(preferencesRepository = prefsRepo)
            }
        }
    }
}

@Composable
fun TaskVoiceApp(
    preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(
        LocalContext.current.applicationContext
    )
) {
    val context = LocalContext.current.applicationContext
    val database = remember { TaskVoiceDatabase.getInstance(context) }
    val reminderScheduler = remember { AlarmManagerReminderScheduler(context) }
    val repository = remember {
        RoomTaskRepository(database.taskDao(), reminderScheduler, database.routineDao())
    }
    val routineRepository = remember {
        RoomRoutineRepository(database.routineDao(), database.taskDao(), reminderScheduler)
    }
    val backupRepository = remember {
        RoomLocalBackupRepository(
            taskDao = database.taskDao(),
            routineDao = database.routineDao(),
            preferencesRepository = preferencesRepository,
            reminderScheduler = reminderScheduler
        )
    }
    val viewModel: TaskVoiceViewModel = viewModel(
        factory = remember {
            TaskVoiceViewModel.Factory(
                taskRepository = repository,
                preferencesRepository = preferencesRepository,
                routineRepository = routineRepository,
                backupRepository = backupRepository
            )
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val historyAnalytics by viewModel.historyAnalytics.collectAsStateWithLifecycle()
    val routineManagerState by viewModel.routineManagerState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = TaskVoiceTheme.colors

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val currentTab: BottomNavTab? = when {
        currentDestination?.hasRoute<HomeRoute>() == true -> BottomNavTab.HOME
        currentDestination?.hasRoute<RoutinesRoute>() == true -> BottomNavTab.ROUTINES
        currentDestination?.hasRoute<ScheduleRoute>() == true -> BottomNavTab.SCHEDULE
        currentDestination?.hasRoute<HistoryRoute>() == true -> BottomNavTab.HISTORY
        currentDestination?.hasRoute<SettingsRoute>() == true -> BottomNavTab.SETTINGS
        else -> null
    }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun returnToHomeDashboard() {
        navController.navigate(HomeRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.Navigate -> {
                    when (event.target) {
                        VoiceNavigationTarget.HOME -> navigateToTab(HomeRoute)
                        VoiceNavigationTarget.ROUTINES -> navigateToTab(RoutinesRoute)
                        VoiceNavigationTarget.SCHEDULE -> navigateToTab(ScheduleRoute)
                        VoiceNavigationTarget.HISTORY -> navigateToTab(HistoryRoute)
                        VoiceNavigationTarget.SETTINGS -> navigateToTab(SettingsRoute)
                        VoiceNavigationTarget.ADD_TASK -> navController.navigate(AddTaskRoute())
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.bgTop, colors.bgMiddle, colors.bgBottom)
                )
            )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.cardSurfaceElevated,
                        contentColor = colors.textPrimary,
                        actionColor = colors.cyanSoft
                    )
                }
            },
            bottomBar = {
                if (currentTab != null) {
                    TaskVoiceBottomBar(
                        currentTab = currentTab,
                        onSelectTab = { tab ->
                            when (tab) {
                                BottomNavTab.HOME -> navigateToTab(HomeRoute)
                                BottomNavTab.ROUTINES -> navigateToTab(RoutinesRoute)
                                BottomNavTab.SCHEDULE -> navigateToTab(ScheduleRoute)
                                BottomNavTab.HISTORY -> navigateToTab(HistoryRoute)
                                BottomNavTab.SETTINGS -> navigateToTab(SettingsRoute)
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable<HomeRoute> {
                    HomeDashboardScreen(
                        uiState = uiState,
                        isVoiceListening = voiceState.isListening,
                        onProfileClick = { navigateToTab(SettingsRoute) },
                        onNextAlarmClick = {
                            val alarmTaskId = uiState.nextAlarm?.taskId
                            if (alarmTaskId != null) {
                                navController.navigate(AddTaskRoute(taskId = alarmTaskId))
                            } else {
                                navController.navigate(AddTaskRoute())
                            }
                        },
                        onMicClick = { navController.navigate(VoiceAssistantRoute) },
                        onToggleTaskCompletion = viewModel::toggleTaskCompletion,
                        onTaskClick = { task ->
                            navController.navigate(AddTaskRoute(taskId = task.id))
                        },
                        onSeeAllScheduleClick = { navigateToTab(ScheduleRoute) },
                        onAddTaskClick = { navController.navigate(AddTaskRoute()) },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    )
                }

                composable<RoutinesRoute> {
                    RoutinesScreen(
                        state = routineManagerState,
                        use24HourFormat = uiState.use24HourFormat,
                        userPreferences = uiState.userPreferences,
                        onToggleSectionEnabled = viewModel::toggleRoutineSectionEnabled,
                        onUpdateSectionRepeat = viewModel::updateRoutineSectionRepeat,
                        onToggleRoutineEnabled = viewModel::toggleRoutineEnabled,
                        onToggleRoutineCompletion = viewModel::toggleRoutineCompletion,
                        onMoveRoutine = viewModel::moveRoutine,
                        onSaveRoutine = viewModel::saveRoutine,
                        onDeleteRoutine = viewModel::deleteRoutine,
                        onProfileClick = { navigateToTab(SettingsRoute) },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    )
                }

                composable<ScheduleRoute> {
                    ScheduleScreen(
                        selectedEpochDay = uiState.selectedScheduleEpochDay,
                        tasksForSelectedDate = uiState.scheduleTasksForSelectedDate,
                        allTasks = uiState.allTasks,
                        use24HourFormat = uiState.use24HourFormat,
                        onSelectDate = viewModel::selectScheduleDate,
                        onToggleCompletion = viewModel::toggleTaskCompletion,
                        onToggleVoice = viewModel::toggleVoiceAnnouncement,
                        onRescheduleTask = viewModel::rescheduleTask,
                        onEditTaskClick = { task ->
                            navController.navigate(AddTaskRoute(taskId = task.id))
                        },
                        onDeleteTask = viewModel::deleteTask,
                        onAddTaskClick = { selectedDay ->
                            navController.navigate(AddTaskRoute(initialEpochDay = selectedDay))
                        },
                        onProfileClick = { navigateToTab(SettingsRoute) },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    )
                }

                composable<HistoryRoute> {
                    HistoryScreen(
                        analytics = historyAnalytics,
                        onSelectFilter = viewModel::selectHistoryFilter,
                        onToggleTaskCompletion = viewModel::toggleTaskCompletion,
                        onTaskClick = { task ->
                            navController.navigate(AddTaskRoute(taskId = task.id))
                        },
                        onClearCompleted = viewModel::clearCompletedHistory,
                        onNavigateBack = { returnToHomeDashboard() },
                        onProfileClick = { navigateToTab(SettingsRoute) },
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    )
                }

                composable<SettingsRoute> {
                    val totalRoutines = routineManagerState.sectionGroups.sumOf { it.routines.size }
                    SettingsScreen(
                        uiState = uiState,
                        routineCount = totalRoutines,
                        onUpdateProfile = viewModel::updateProfile,
                        onToggle24Hour = viewModel::setUse24HourFormat,
                        onToggleNotifications = viewModel::setNotificationsEnabled,
                        onToggleAlarmSound = viewModel::setAlarmSoundEnabled,
                        onSelectSnoozeMinutes = viewModel::setDefaultSnoozeMinutes,
                        onSelectAlarmSound = viewModel::setDefaultAlarmSound,
                        onSelectThemeMode = viewModel::setThemeMode,
                        onSelectLanguage = viewModel::setPreferredLanguage,
                        onGenerateBackupJson = viewModel::generateBackupJson,
                        onBackupSaved = viewModel::notifyBackupExported,
                        onRestoreBackupJson = viewModel::restoreFromBackupJson,
                        onShowMessage = viewModel::notifyMessage,
                        onOpenVoiceSettings = { navController.navigate(VoiceSettingsRoute) },
                        onRestoreSampleSchedule = viewModel::restoreDefaultSampleTasks,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    )
                }

                composable<VoiceSettingsRoute> {
                    VoiceSettingsScreen(
                        userPreferences = uiState.userPreferences,
                        onSaveVoiceSettings = viewModel::saveVoiceSettings,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable<VoiceAssistantRoute> {
                    VoiceAssistantScreen(
                        voiceState = voiceState,
                        recentCommands = uiState.userPreferences.recentVoiceCommands,
                        use24HourFormat = uiState.use24HourFormat,
                        onNavigateBack = { navController.popBackStack() },
                        onOpenVoiceSettings = { navController.navigate(VoiceSettingsRoute) },
                        onLanguageChange = viewModel::setVoiceLanguage,
                        onCapabilityChecked = viewModel::updateVoiceCapability,
                        onAllowSystemFallback = viewModel::setAllowSystemSpeechFallback,
                        onListeningStarted = viewModel::onVoiceListeningStarted,
                        onRmsChanged = viewModel::onVoiceRmsChanged,
                        onPartialTranscript = viewModel::onVoicePartialTranscript,
                        onFinalTranscript = viewModel::processVoiceCommandForConfirmation,
                        onListeningError = viewModel::onVoiceListeningError,
                        onStopListeningState = { viewModel.setListening(false) },
                        onConfirmAction = viewModel::confirmVoiceAction,
                        onDismissConfirmation = viewModel::dismissVoiceConfirmation,
                        onUpdateCreateTaskDraft = viewModel::updatePendingCreateTaskDraft,
                        onSelectCompleteCandidate = viewModel::selectCompleteTaskCandidate,
                        onUpdateRescheduleCandidate = viewModel::updateRescheduleSelection,
                        onClearRecentCommands = viewModel::clearRecentVoiceCommands,
                        onToggleFocusPause = viewModel::toggleFocusTimerPause,
                        onResetFocusTimer = viewModel::resetFocusTimer,
                        onStopFocusTimer = viewModel::stopFocusTimer
                    )
                }

                composable<AddTaskRoute> { backStackEntry ->
                    val route = backStackEntry.toRoute<AddTaskRoute>()
                    AddEditTaskScreen(
                        existingTaskId = route.taskId,
                        initialEpochDay = route.initialEpochDay,
                        use24HourFormat = uiState.use24HourFormat,
                        userPreferences = uiState.userPreferences,
                        onLoadTask = viewModel::loadTask,
                        onSaveTask = viewModel::saveTask,
                        onDeleteTask = viewModel::deleteTask,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateHomeAfterSave = { returnToHomeDashboard() }
                    )
                }
            }
        }
    }

    if (voiceState.isSheetOpen) {
        VoiceCommandSheet(
            state = voiceState,
            userName = uiState.userName,
            onDismiss = viewModel::closeVoiceSheet,
            onListeningChange = viewModel::setListening,
            onTranscriptChange = viewModel::updateVoiceTranscript,
            onSubmitCommand = viewModel::submitVoiceCommand
        )
    }
}
