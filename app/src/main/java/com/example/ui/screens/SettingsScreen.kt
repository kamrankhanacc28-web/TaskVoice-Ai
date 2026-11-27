package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.data.local.TaskLanguage
import com.example.data.reminder.DeviceSettingsHelper
import com.example.data.reminder.SettingsIntentOutcome
import com.example.ui.components.SettingsActionTile
import com.example.ui.components.SettingsAppearanceCard
import com.example.ui.components.SettingsProfileBanner
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.SettingsToggleTile
import com.example.ui.components.SettingsVersionPill
import com.example.ui.theme.TaskVoiceTheme
import com.example.ui.viewmodel.TaskVoiceUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActiveSettingsDialog {
    EDIT_PROFILE,
    PERMISSIONS,
    BATTERY,
    SNOOZE,
    ALARM_SOUND,
    LANGUAGE,
    BACKUP_RESTORE,
    PRIVACY,
    ABOUT
}

@Composable
fun SettingsScreen(
    uiState: TaskVoiceUiState,
    routineCount: Int,
    onUpdateProfile: (String, String) -> Unit,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleAlarmSound: (Boolean) -> Unit,
    onSelectSnoozeMinutes: (Int) -> Unit,
    onSelectAlarmSound: (uri: String, title: String) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectLanguage: (TaskLanguage) -> Unit,
    onGenerateBackupJson: suspend () -> Result<String>,
    onBackupSaved: () -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onRestoreSampleSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.userPreferences

    var systemStatus by remember {
        mutableStateOf(DeviceSettingsHelper.inspectSystemStatus(context))
    }
    var activeDialog by remember { mutableStateOf<ActiveSettingsDialog?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemStatus = DeviceSettingsHelper.inspectSystemStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        systemStatus = DeviceSettingsHelper.inspectSystemStatus(context)
        if (granted) {
            onToggleNotifications(true)
            onShowMessage("Notification permission granted")
        } else {
            onShowMessage(
                "Notification permission denied. Enable it in System Settings to receive reminder alerts."
            )
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val jsonResult = withContext(Dispatchers.IO) { onGenerateBackupJson() }
            jsonResult.onSuccess { jsonText ->
                val writeOutcome = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonText.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file for writing.")
                    }
                }
                writeOutcome.onSuccess {
                    onBackupSaved()
                }.onFailure { err ->
                    onShowMessage(err.message ?: "Failed to save backup file")
                }
            }.onFailure { err ->
                onShowMessage(err.message ?: "Failed to prepare backup data")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Unable to read the selected backup file.")
                }
            }
            readResult.onSuccess { rawJson ->
                onRestoreBackupJson(rawJson)
            }.onFailure { err ->
                onShowMessage(err.message ?: "Unable to read backup file")
            }
        }
    }

    fun handleSettingsIntentOutcome(outcome: SettingsIntentOutcome) {
        when (outcome) {
            SettingsIntentOutcome.Opened -> Unit
            is SettingsIntentOutcome.OpenedFallback -> onShowMessage(outcome.message)
            is SettingsIntentOutcome.Unavailable -> onShowMessage(outcome.message)
        }
    }

    fun handleNotificationSwitch(enable: Boolean) {
        if (!enable) {
            onToggleNotifications(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !systemStatus.notificationPermissionGranted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!systemStatus.notificationsEnabledAtSystem) {
            onToggleNotifications(true)
            onShowMessage("System notifications are blocked for this app. Opening Notification Settings.")
            handleSettingsIntentOutcome(DeviceSettingsHelper.openAppNotificationSettings(context))
        } else {
            onToggleNotifications(true)
        }
    }

    val permissionsAllReady = systemStatus.exactAlarmsGranted && systemStatus.allNotificationsReady
    val alarmPermSubtitle = when {
        !systemStatus.exactAlarmsGranted -> "Exact Alarm Needed"
        !systemStatus.allNotificationsReady -> "Notification Needed"
        else -> "Granted"
    }
    val alarmPermColor = if (permissionsAllReady) colors.emeraldAccent else colors.amberAccent
    val alarmPermIcon = if (permissionsAllReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber

    val batterySubtitle = if (systemStatus.isIgnoringBatteryOptimizations) {
        "Unrestricted"
    } else {
        "Optimized (Recommended)"
    }
    val batteryColor = if (systemStatus.isIgnoringBatteryOptimizations) {
        colors.emeraldAccent
    } else {
        colors.textSecondary
    }

    val snoozeSubtitle = if (prefs.defaultSnoozeMinutes == 1) {
        "1 Minute"
    } else {
        "${prefs.defaultSnoozeMinutes} Minutes"
    }

    val lastBackupSummary = remember(prefs.lastBackupEpochMillis) {
        formatLastBackupLabel(prefs.lastBackupEpochMillis)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            val useTwoColumns = maxWidth >= 340.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                SettingsProfileBanner(
                    userName = uiState.userName,
                    userEmail = prefs.userEmail,
                    onEditClick = { activeDialog = ActiveSettingsDialog.EDIT_PROFILE }
                )

                // Section 1: General
                SettingsSectionHeader(title = stringResource(R.string.settings_section_general))

                SettingsGridRow(
                    useTwoColumns = useTwoColumns,
                    first = {
                        SettingsToggleTile(
                            icon = Icons.Rounded.Notifications,
                            iconTint = colors.electricBlueBright,
                            title = stringResource(R.string.settings_notifications_title),
                            subtitle = when {
                                !systemStatus.allNotificationsReady -> "Permission needed"
                                prefs.notificationsEnabled -> "Enabled"
                                else -> "Muted"
                            },
                            checked = prefs.notificationsEnabled && systemStatus.allNotificationsReady,
                            onCheckedChange = ::handleNotificationSwitch,
                            testTag = "settings_notifications_tile"
                        )
                    },
                    second = {
                        SettingsActionTile(
                            icon = Icons.Rounded.Alarm,
                            iconTint = colors.electricBlueBright,
                            title = stringResource(R.string.settings_alarm_permissions_title),
                            subtitle = alarmPermSubtitle,
                            subtitleColor = alarmPermColor,
                            statusBadgeIcon = alarmPermIcon,
                            onClick = { activeDialog = ActiveSettingsDialog.PERMISSIONS },
                            testTag = "settings_alarm_permissions_tile"
                        )
                    }
                )

                SettingsGridRow(
                    useTwoColumns = useTwoColumns,
                    first = {
                        SettingsActionTile(
                            icon = Icons.Rounded.BatteryChargingFull,
                            iconTint = colors.cyanSoft,
                            title = stringResource(R.string.settings_battery_opt_title),
                            subtitle = batterySubtitle,
                            subtitleColor = batteryColor,
                            onClick = { activeDialog = ActiveSettingsDialog.BATTERY },
                            testTag = "settings_battery_opt_tile"
                        )
                    },
                    second = {
                        SettingsToggleTile(
                            icon = Icons.Rounded.Schedule,
                            iconTint = colors.cyanSoft,
                            title = stringResource(R.string.settings_24h_time),
                            subtitle = if (uiState.use24HourFormat) "14:30 format" else "2:30 PM format",
                            checked = uiState.use24HourFormat,
                            onCheckedChange = onToggle24Hour,
                            testTag = "settings_24h_tile"
                        )
                    }
                )

                // Section 2: Voice & Audio
                SettingsSectionHeader(title = stringResource(R.string.settings_section_voice_audio))

                SettingsGridRow(
                    useTwoColumns = useTwoColumns,
                    first = {
                        SettingsActionTile(
                            icon = Icons.Rounded.Mic,
                            iconTint = colors.purpleAccent,
                            title = stringResource(R.string.settings_voice_preferences_title),
                            subtitle = "${prefs.preferredLanguage.label} • ${prefs.preferredVoiceGender.label}",
                            onClick = onOpenVoiceSettings,
                            testTag = "open_voice_settings_button"
                        )
                    },
                    second = {
                        SettingsActionTile(
                            icon = Icons.Rounded.HourglassBottom,
                            iconTint = colors.electricBlueBright,
                            title = stringResource(R.string.settings_default_snooze_title),
                            subtitle = snoozeSubtitle,
                            onClick = { activeDialog = ActiveSettingsDialog.SNOOZE },
                            testTag = "settings_snooze_tile"
                        )
                    }
                )

                SettingsGridRow(
                    useTwoColumns = useTwoColumns,
                    first = {
                        SettingsToggleTile(
                            icon = Icons.Rounded.VolumeUp,
                            iconTint = colors.emeraldAccent,
                            title = stringResource(R.string.settings_alarm_reminders),
                            subtitle = if (uiState.alarmSoundEnabled) "Sound on" else "Voice only",
                            checked = uiState.alarmSoundEnabled,
                            onCheckedChange = onToggleAlarmSound,
                            testTag = "settings_alarm_sound_toggle_tile"
                        )
                    },
                    second = {
                        SettingsActionTile(
                            icon = Icons.Rounded.VolumeUp,
                            iconTint = colors.cyanSoft,
                            title = stringResource(R.string.settings_default_alarm_sound_title),
                            subtitle = prefs.defaultAlarmSoundName,
                            onClick = { activeDialog = ActiveSettingsDialog.ALARM_SOUND },
                            testTag = "settings_alarm_sound_picker_tile"
                        )
                    }
                )

                // Section 3: Personalization
                SettingsSectionHeader(title = stringResource(R.string.settings_section_personalization))

                if (useTwoColumns) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        SettingsAppearanceCard(
                            selectedTheme = prefs.themeMode,
                            onSelectTheme = onSelectThemeMode,
                            modifier = Modifier.weight(1.1f)
                        )
                        SettingsActionTile(
                            icon = Icons.Rounded.Language,
                            iconTint = colors.electricBlueBright,
                            title = stringResource(R.string.settings_language_title),
                            subtitle = "${prefs.preferredLanguage.label} (${prefs.preferredLanguage.localeTag})",
                            onClick = { activeDialog = ActiveSettingsDialog.LANGUAGE },
                            testTag = "settings_language_tile",
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                } else {
                    SettingsAppearanceCard(
                        selectedTheme = prefs.themeMode,
                        onSelectTheme = onSelectThemeMode
                    )
                    SettingsActionTile(
                        icon = Icons.Rounded.Language,
                        iconTint = colors.electricBlueBright,
                        title = stringResource(R.string.settings_language_title),
                        subtitle = "${prefs.preferredLanguage.label} (${prefs.preferredLanguage.localeTag})",
                        onClick = { activeDialog = ActiveSettingsDialog.LANGUAGE },
                        testTag = "settings_language_tile"
                    )
                }

                // Section 4: Data & Privacy
                SettingsSectionHeader(title = stringResource(R.string.settings_section_data_privacy))

                SettingsGridRow(
                    useTwoColumns = useTwoColumns,
                    first = {
                        SettingsActionTile(
                            icon = Icons.Rounded.CloudUpload,
                            iconTint = colors.cyanSoft,
                            title = stringResource(R.string.settings_backup_restore_title),
                            subtitle = "Last Backup: $lastBackupSummary",
                            onClick = { activeDialog = ActiveSettingsDialog.BACKUP_RESTORE },
                            testTag = "settings_backup_tile"
                        )
                    },
                    second = {
                        SettingsActionTile(
                            icon = Icons.Rounded.Shield,
                            iconTint = colors.electricBlueBright,
                            title = stringResource(R.string.settings_privacy_policy_title),
                            subtitle = "Local-first storage",
                            onClick = { activeDialog = ActiveSettingsDialog.PRIVACY },
                            testTag = "settings_privacy_tile"
                        )
                    }
                )

                SettingsActionTile(
                    icon = Icons.Rounded.Info,
                    iconTint = colors.electricBlueBright,
                    title = stringResource(R.string.settings_about_title),
                    subtitle = "Version info & capabilities",
                    onClick = { activeDialog = ActiveSettingsDialog.ABOUT },
                    testTag = "settings_about_tile"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SettingsVersionPill(
                        onClick = { activeDialog = ActiveSettingsDialog.ABOUT }
                    )
                }
            }
        }
    }

    when (activeDialog) {
        ActiveSettingsDialog.EDIT_PROFILE -> {
            EditProfileDialog(
                initialName = uiState.userName,
                initialEmail = prefs.userEmail,
                onSave = onUpdateProfile,
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.PERMISSIONS -> {
            PermissionsStatusDialog(
                status = systemStatus,
                onRequestPostNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        handleSettingsIntentOutcome(
                            DeviceSettingsHelper.openAppNotificationSettings(context)
                        )
                    }
                },
                onOpenNotificationSettings = {
                    handleSettingsIntentOutcome(
                        DeviceSettingsHelper.openAppNotificationSettings(context)
                    )
                },
                onOpenExactAlarmSettings = {
                    handleSettingsIntentOutcome(
                        DeviceSettingsHelper.openExactAlarmSettings(context)
                    )
                },
                onOpenFullScreenIntentSettings = {
                    handleSettingsIntentOutcome(
                        DeviceSettingsHelper.openFullScreenIntentSettings(context)
                    )
                },
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.BATTERY -> {
            BatteryOptimizationDialog(
                isIgnoringOptimizations = systemStatus.isIgnoringBatteryOptimizations,
                onOpenBatterySettings = {
                    handleSettingsIntentOutcome(
                        DeviceSettingsHelper.openBatteryOptimizationSettings(context)
                    )
                },
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.SNOOZE -> {
            SnoozeDurationDialog(
                selectedMinutes = prefs.defaultSnoozeMinutes,
                onSelectMinutes = onSelectSnoozeMinutes,
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.ALARM_SOUND -> {
            AlarmSoundPickerDialog(
                currentUri = prefs.defaultAlarmSoundUri,
                onSelectSound = onSelectAlarmSound,
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.LANGUAGE -> {
            LanguageSelectionDialog(
                selectedLanguage = prefs.preferredLanguage,
                onSelectLanguage = onSelectLanguage,
                onOpenSystemLanguageSettings = {
                    handleSettingsIntentOutcome(
                        DeviceSettingsHelper.openAppLanguageSettings(context)
                    )
                },
                onOpenVoiceSettings = onOpenVoiceSettings,
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.BACKUP_RESTORE -> {
            BackupRestoreDialog(
                lastBackupSummary = lastBackupSummary,
                taskCount = uiState.allTasks.size,
                routineCount = routineCount,
                onExportBackup = {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    exportBackupLauncher.launch("taskvoice_backup_$stamp.json")
                },
                onRestoreBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                onRestoreSampleSchedule = onRestoreSampleSchedule,
                onDismiss = { activeDialog = null }
            )
        }

        ActiveSettingsDialog.PRIVACY -> {
            PrivacyPolicyDialog(onDismiss = { activeDialog = null })
        }

        ActiveSettingsDialog.ABOUT -> {
            AboutTaskVoiceDialog(onDismiss = { activeDialog = null })
        }

        null -> Unit
    }
}

@Composable
private fun SettingsGridRow(
    useTwoColumns: Boolean,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit
) {
    if (useTwoColumns) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) { first() }
            Box(modifier = Modifier.weight(1f)) { second() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            first()
            second()
        }
    }
}

private fun formatLastBackupLabel(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "Never"
    val diffMillis = (System.currentTimeMillis() - epochMillis).coerceAtLeast(0L)
    val mins = diffMillis / 60_000L
    val hours = mins / 60L
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        hours < 24L -> "${hours}h ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))
    }
}
