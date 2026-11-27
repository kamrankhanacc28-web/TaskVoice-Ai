package com.example.ui.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppThemeMode
import com.example.data.local.TaskVoiceDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.reminder.ActiveAlarmSession
import com.example.data.reminder.AlarmAlertService
import com.example.domain.usecase.AlarmMessageFormatter
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TaskVoiceTheme

class VoiceAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val initialTaskId = intent.getLongExtra(AlarmAlertService.EXTRA_TASK_ID, -1L)
        val initialInstanceKey = intent.getStringExtra(AlarmAlertService.EXTRA_INSTANCE_KEY) ?: ""

        setContent {
            val prefsRepo = remember { UserPreferencesRepository(applicationContext) }
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val isDark = when (prefs.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            MyApplicationTheme(darkTheme = isDark) {
                val activeSession by AlarmAlertService.activeSession.collectAsStateWithLifecycle()
                var fallbackSession by remember { mutableStateOf<ActiveAlarmSession?>(null) }
                var sawLiveServiceSession by remember { mutableStateOf(false) }

                LaunchedEffect(activeSession) {
                    if (activeSession != null) {
                        sawLiveServiceSession = true
                    } else if (sawLiveServiceSession) {
                        finish()
                    }
                }

                LaunchedEffect(initialTaskId, prefs.defaultSnoozeMinutes, prefs.use24HourFormat) {
                    if (activeSession == null && initialTaskId > 0L) {
                        val task = TaskVoiceDatabase.getInstance(applicationContext)
                            .taskDao()
                            .getTaskById(initialTaskId)
                        if (task != null) {
                            fallbackSession = ActiveAlarmSession(
                                instanceKey = initialInstanceKey,
                                taskId = task.id,
                                title = task.title,
                                notes = task.notes,
                                scheduledTimeFormatted = DateTimeHelper.formatTime(
                                    task.hour,
                                    task.minute,
                                    prefs.use24HourFormat
                                ),
                                announcementText = AlarmMessageFormatter.buildSpokenAnnouncement(task),
                                language = task.language,
                                voiceAnnouncementEnabled = task.voiceAnnouncementEnabled,
                                isSnoozeInstance = false,
                                isSpeaking = false,
                                snoozeDurationMinutes = prefs.defaultSnoozeMinutes
                            )
                        }
                    }
                }

                BackHandler {
                    // Prevent silent accidental back exit while alarm is active; user must Snooze, Dismiss, or Complete
                }

                val sessionToDisplay = activeSession ?: fallbackSession
                if (sessionToDisplay != null) {
                    VoiceAlarmScreen(
                        session = sessionToDisplay,
                        onSnooze5Minutes = {
                            sendServiceAction(
                                AlarmAlertService.ACTION_SNOOZE_5_MIN,
                                sessionToDisplay.taskId
                            )
                            finish()
                        },
                        onDismissAlarm = {
                            sendServiceAction(
                                AlarmAlertService.ACTION_DISMISS,
                                sessionToDisplay.taskId
                            )
                            finish()
                        },
                        onMarkCompleted = {
                            sendServiceAction(
                                AlarmAlertService.ACTION_MARK_COMPLETED,
                                sessionToDisplay.taskId
                            )
                            finish()
                        }
                    )
                } else {
                    val colors = TaskVoiceTheme.colors
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bgTop),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.cyanSoft)
                    }
                }
            }
        }
    }

    private fun sendServiceAction(action: String, taskId: Long) {
        val serviceIntent = Intent(this, AlarmAlertService::class.java).apply {
            this.action = action
            putExtra(AlarmAlertService.EXTRA_TASK_ID, taskId)
        }
        try {
            ContextCompat.startForegroundService(this, serviceIntent)
        } catch (_: Exception) {
            startService(serviceIntent)
        }
    }

    @Suppress("DEPRECATION")
    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
