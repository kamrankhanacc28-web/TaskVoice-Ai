package com.example.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.TaskLanguage
import com.example.data.reminder.AlarmSoundOption
import com.example.data.reminder.DeviceSettingsHelper
import com.example.data.reminder.DeviceSystemStatus
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun EditProfileDialog(
    initialName: String,
    initialEmail: String,
    onSave: (name: String, email: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var emailInput by remember(initialEmail) { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        title = {
            Text("Edit Profile", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.electricBlueBright,
                        unfocusedBorderColor = colors.glassBorderLight,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.cyanSoft,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_field")
                )
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email or Tagline (Optional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.electricBlueBright,
                        unfocusedBorderColor = colors.glassBorderLight,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.cyanSoft,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_email_field")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(nameInput, emailInput)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.electricBlueBright,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("profile_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun PermissionsStatusDialog(
    status: DeviceSystemStatus,
    onRequestPostNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = colors.electricBlueBright
            )
        },
        title = {
            Text("Alarm & Notification Permissions", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PermissionRowCard(
                    title = "Notifications",
                    isGranted = status.allNotificationsReady,
                    description = when {
                        status.allNotificationsReady -> "Granted. Alarm alerts and task notifications can appear."
                        !status.notificationPermissionGranted && status.requiresNotificationPermissionApi ->
                            "Permission required on Android 13+ so active voice alarms and snooze controls can be displayed."
                        else -> "Notifications are currently disabled in Android system settings."
                    },
                    actionLabel = if (!status.allNotificationsReady) {
                        if (!status.notificationPermissionGranted && status.requiresNotificationPermissionApi) {
                            "Grant Permission"
                        } else {
                            "Open Notification Settings"
                        }
                    } else null,
                    onAction = {
                        if (!status.notificationPermissionGranted && status.requiresNotificationPermissionApi) {
                            onRequestPostNotifications()
                        } else {
                            onOpenNotificationSettings()
                        }
                    }
                )

                PermissionRowCard(
                    title = "Exact Alarms",
                    isGranted = status.exactAlarmsGranted,
                    description = when {
                        status.exactAlarmsGranted && !status.requiresExactAlarmApi ->
                            "Automatically granted on this Android version."
                        status.exactAlarmsGranted ->
                            "Granted. Scheduled tasks and daily routines trigger at the exact minute."
                        else ->
                            "Exact alarm access is disabled. Without it, Android may delay reminders by several minutes."
                    },
                    actionLabel = if (status.requiresExactAlarmApi) {
                        if (status.exactAlarmsGranted) "Manage" else "Allow Exact Alarms"
                    } else null,
                    onAction = onOpenExactAlarmSettings
                )

                if (status.requiresFullScreenIntentApi) {
                    PermissionRowCard(
                        title = "Full-Screen Lock-Screen Alarm",
                        isGranted = status.fullScreenIntentGranted,
                        description = if (status.fullScreenIntentGranted) {
                            "Granted. Voice alarms can wake and show over the lock screen."
                        } else {
                            "Optional permission on Android 14+. Enable it so alarms pop up full-screen when locked."
                        },
                        actionLabel = if (!status.fullScreenIntentGranted) "Enable Full-Screen" else null,
                        onAction = onOpenFullScreenIntentSettings
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = colors.cyanSoft)
            }
        }
    )
}

@Composable
private fun PermissionRowCard(
    title: String,
    isGranted: Boolean,
    description: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val statusColor = if (isGranted) colors.emeraldAccent else colors.amberAccent

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isGranted) "Granted" else "Action Needed",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            if (actionLabel != null) {
                OutlinedButton(
                    onClick = onAction,
                    border = BorderStroke(1.dp, colors.electricBlueBright.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(actionLabel, color = colors.electricBlueBright)
                }
            }
        }
    }
}

@Composable
fun BatteryOptimizationDialog(
    isIgnoringOptimizations: Boolean,
    onOpenBatterySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = if (isIgnoringOptimizations) colors.emeraldAccent else colors.amberAccent
            )
        },
        title = {
            Text("Battery Optimization", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isIgnoringOptimizations) {
                        "Current status: Unrestricted. Android will allow TaskVoice AI alarms and voice announcements to run promptly in the background."
                    } else {
                        "Current status: Optimized. Some device manufacturers pause background services or delay alarms when battery optimization is enabled."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Guidance: In system Battery settings, locate TaskVoice AI and choose \"Unrestricted\" (or \"Don't optimize\") if alarms arrive late when your screen is off. TaskVoice AI uses exact AlarmClock scheduling and does not run unnecessary background polling.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onOpenBatterySettings()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.electricBlueBright,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("open_battery_settings_button")
            ) {
                Text("Open Battery Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun SnoozeDurationDialog(
    selectedMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val options = listOf(1, 3, 5, 10, 15, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        title = {
            Text("Default Snooze Duration", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Applies to the Snooze action on all future voice alarms.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                options.forEach { minutes ->
                    val isSelected = minutes == selectedMinutes
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMinutes(minutes)
                                onDismiss()
                            }
                            .testTag("snooze_option_$minutes"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.electricBlueBright.copy(alpha = 0.18f) else colors.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.electricBlueBright else colors.glassBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (minutes == 1) "1 Minute" else "$minutes Minutes",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = colors.electricBlueBright,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun AlarmSoundPickerDialog(
    currentUri: String,
    onSelectSound: (uri: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val context = LocalContext.current
    val sounds = remember { DeviceSettingsHelper.loadAvailableAlarmSounds(context) }
    var playingUri by remember { mutableStateOf<String?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPreview() {
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        playingUri = null
    }

    fun togglePreview(option: AlarmSoundOption) {
        previewError = null
        if (playingUri == option.uri) {
            stopPreview()
            return
        }
        stopPreview()
        if (option.isSilent) {
            previewError = "Silent mode plays voice announcements only without a ringing tone."
            return
        }
        val targetUri = if (option.uri.isBlank()) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            runCatching { Uri.parse(option.uri) }.getOrNull()
        }
        if (targetUri == null) {
            previewError = "No playable alarm ringtone was found on this device."
            return
        }
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, targetUri)
                setOnCompletionListener {
                    playingUri = null
                    runCatching { release() }
                    if (previewPlayer === this) previewPlayer = null
                }
                prepare()
                start()
            }
            previewPlayer = player
            playingUri = option.uri
        }.onFailure {
            previewError = "Unable to preview \"${option.title}\" on this device."
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    AlertDialog(
        onDismissRequest = {
            stopPreview()
            onDismiss()
        },
        containerColor = colors.cardSurfaceElevated,
        title = {
            Text("Default Alarm Sound", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (previewError != null) {
                    Text(
                        text = previewError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.amberAccent
                    )
                }
                sounds.forEach { option ->
                    val isSelected = option.uri == currentUri
                    val isPlaying = playingUri == option.uri
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                stopPreview()
                                onSelectSound(option.uri, option.title)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.electricBlueBright.copy(alpha = 0.16f) else colors.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.electricBlueBright else colors.glassBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (!option.isSilent) {
                                IconButton(
                                    onClick = { togglePreview(option) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop preview" else "Preview sound",
                                        tint = colors.cyanSoft
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                stopPreview()
                onDismiss()
            }) {
                Text("Close", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun LanguageSelectionDialog(
    selectedLanguage: TaskLanguage,
    onSelectLanguage: (TaskLanguage) -> Unit,
    onOpenSystemLanguageSettings: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        title = {
            Text("Language Settings", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose the default reminder & voice announcement language for new tasks and routines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                TaskLanguage.entries.forEach { lang ->
                    val isSelected = lang == selectedLanguage
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectLanguage(lang)
                                onDismiss()
                            }
                            .testTag("language_option_${lang.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.electricBlueBright.copy(alpha = 0.18f) else colors.cardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.electricBlueBright else colors.glassBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                                Text(
                                    text = lang.localeTag,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = colors.electricBlueBright,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSystemLanguageSettings()
                        },
                        border = BorderStroke(1.dp, colors.glassBorderLight),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("System Locale", color = colors.textPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenVoiceSettings()
                        },
                        border = BorderStroke(1.dp, colors.electricBlueBright.copy(alpha = 0.55f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("TTS Voices", color = colors.cyanSoft)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun BackupRestoreDialog(
    lastBackupSummary: String,
    taskCount: Int,
    routineCount: Int,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onRestoreSampleSchedule: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var confirmSampleReset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        title = {
            Text("Local Backup & Restore", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.glassBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Last Backup: $lastBackupSummary",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.cyanSoft,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Current local database: $taskCount tasks • $routineCount routines",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Button(
                    onClick = {
                        onDismiss()
                        onExportBackup()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.electricBlueBright,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Export Local Backup (.json)")
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onRestoreBackup()
                    },
                    border = BorderStroke(1.dp, colors.electricBlueBright.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = colors.cyanSoft)
                    Spacer(Modifier.width(8.dp))
                    Text("Restore from Backup File", color = colors.textPrimary)
                }

                if (!confirmSampleReset) {
                    OutlinedButton(
                        onClick = { confirmSampleReset = true },
                        border = BorderStroke(1.dp, colors.glassBorderLight),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_sample_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.textSecondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Restore Sample Schedule", color = colors.textSecondary)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.roseBadgeBg,
                        border = BorderStroke(1.dp, colors.roseAccent.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Replace current tasks with the default sample schedule?",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { confirmSampleReset = false }) {
                                    Text("Cancel", color = colors.textSecondary)
                                }
                                Button(
                                    onClick = {
                                        onRestoreSampleSchedule()
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.roseAccent,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Confirm")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    val colors = TaskVoiceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        icon = {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.cyanSoft)
        },
        title = {
            Text("Privacy Policy", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Local-First Storage",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "All tasks, daily routines, analytics, and settings are stored locally on your device using Android Room and DataStore. Backups are exported only to a file location you explicitly pick.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Permissions Used",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "• Microphone (optional): Used only when you tap the Voice Assistant button for spoken commands.\n• Notifications & Exact Alarms: Used solely to trigger your scheduled reminders and voice announcements on time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.cyanSoft)
            }
        }
    )
}

@Composable
fun AboutTaskVoiceDialog(onDismiss: () -> Unit) {
    val colors = TaskVoiceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurfaceElevated,
        icon = {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.electricBlueBright)
        },
        title = {
            Text("About TaskVoice AI", color = colors.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Package: ${BuildConfig.APPLICATION_ID}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "TaskVoice AI combines structured task scheduling, reusable daily routines, local Room persistence, productivity analytics, and native Android Text-to-Speech alarm reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.cyanSoft)
            }
        }
    )
}
