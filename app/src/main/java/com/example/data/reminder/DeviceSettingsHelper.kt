package com.example.data.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class DeviceSystemStatus(
    val notificationsEnabledAtSystem: Boolean,
    val notificationPermissionGranted: Boolean,
    val exactAlarmsGranted: Boolean,
    val fullScreenIntentGranted: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val requiresNotificationPermissionApi: Boolean,
    val requiresExactAlarmApi: Boolean,
    val requiresFullScreenIntentApi: Boolean
) {
    val allNotificationsReady: Boolean
        get() = notificationsEnabledAtSystem && notificationPermissionGranted
}

data class AlarmSoundOption(
    val uri: String,
    val title: String,
    val subtitle: String,
    val isSystemDefault: Boolean = false,
    val isSilent: Boolean = false
)

sealed interface SettingsIntentOutcome {
    data object Opened : SettingsIntentOutcome
    data class OpenedFallback(val message: String) : SettingsIntentOutcome
    data class Unavailable(val message: String) : SettingsIntentOutcome
}

object DeviceSettingsHelper {

    const val ALARM_SOUND_SILENT = "taskvoice://silent"

    fun inspectSystemStatus(context: Context): DeviceSystemStatus {
        val notificationsEnabledAtSystem =
            NotificationManagerCompat.from(context).areNotificationsEnabled()

        val requiresNotificationApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val notificationPermissionGranted = if (requiresNotificationApi) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val requiresExactAlarmApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarmsGranted = if (requiresExactAlarmApi && alarmManager != null) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        val requiresFullScreenApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val fullScreenIntentGranted = if (requiresFullScreenApi && notificationManager != null) {
            runCatching { notificationManager.canUseFullScreenIntent() }.getOrDefault(true)
        } else {
            true
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = powerManager?.let {
            runCatching { it.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
        } ?: false

        return DeviceSystemStatus(
            notificationsEnabledAtSystem = notificationsEnabledAtSystem,
            notificationPermissionGranted = notificationPermissionGranted,
            exactAlarmsGranted = exactAlarmsGranted,
            fullScreenIntentGranted = fullScreenIntentGranted,
            isIgnoringBatteryOptimizations = ignoringBattery,
            requiresNotificationPermissionApi = requiresNotificationApi,
            requiresExactAlarmApi = requiresExactAlarmApi,
            requiresFullScreenIntentApi = requiresFullScreenApi
        )
    }

    fun loadAvailableAlarmSounds(context: Context): List<AlarmSoundOption> {
        val options = mutableListOf<AlarmSoundOption>()

        val defaultAlarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val defaultAlarmTitle = defaultAlarmUri?.let { uri ->
            runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
        }?.takeIf { it.isNotBlank() }

        options += AlarmSoundOption(
            uri = "",
            title = "System Default",
            subtitle = defaultAlarmTitle?.let { "Device default ($it)" } ?: "Default device alarm tone",
            isSystemDefault = true
        )

        val seenUris = mutableSetOf<String>()
        runCatching {
            val manager = RingtoneManager(context).apply {
                setType(RingtoneManager.TYPE_ALARM)
            }
            val cursor = manager.cursor
            if (cursor != null) {
                cursor.use { c ->
                    while (c.moveToNext() && options.size < 18) {
                        val position = c.position
                        val title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX)?.trim().orEmpty()
                        val uri = runCatching { manager.getRingtoneUri(position)?.toString() }.getOrNull()
                        if (title.isNotBlank() && !uri.isNullOrBlank() && seenUris.add(uri)) {
                            options += AlarmSoundOption(
                                uri = uri,
                                title = title,
                                subtitle = "Device alarm ringtone"
                            )
                        }
                    }
                }
            }
        }

        val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (notificationUri != null && seenUris.add(notificationUri.toString())) {
            val notifTitle = runCatching {
                RingtoneManager.getRingtone(context, notificationUri)?.getTitle(context)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Gentle Notification Tone"
            options += AlarmSoundOption(
                uri = notificationUri.toString(),
                title = notifTitle,
                subtitle = "Soft notification chime"
            )
        }

        options += AlarmSoundOption(
            uri = ALARM_SOUND_SILENT,
            title = "Voice Only (Silent Tone)",
            subtitle = "No ringing tone; spoken reminder plays when voice is enabled",
            isSilent = true
        )

        return options
    }

    fun openExactAlarmSettings(context: Context): SettingsIntentOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return SettingsIntentOutcome.Unavailable(
                "Exact alarm permission is automatically granted on this Android version."
            )
        }
        val primary = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchSafely(context, primary)) {
            return SettingsIntentOutcome.Opened
        }
        return openAppDetailsFallback(
            context = context,
            fallbackReason = "Exact alarm screen isn't directly available; opened App Info instead.",
            unavailableReason = "This device does not expose a dedicated exact alarm settings screen."
        )
    }

    fun openAppNotificationSettings(context: Context): SettingsIntentOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchSafely(context, intent)) {
                return SettingsIntentOutcome.Opened
            }
        }
        return openAppDetailsFallback(
            context = context,
            fallbackReason = "Opened App Info where you can manage Notifications.",
            unavailableReason = "Unable to open notification settings on this device."
        )
    }

    fun openFullScreenIntentSettings(context: Context): SettingsIntentOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return SettingsIntentOutcome.Unavailable(
                "Full-screen alarm alerts are enabled by default on this Android version."
            )
        }
        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchSafely(context, intent)) {
            return SettingsIntentOutcome.Opened
        }
        return openAppDetailsFallback(
            context = context,
            fallbackReason = "Opened App Info where you can enable Full-screen notifications.",
            unavailableReason = "Full-screen alarm permission settings could not be opened on this device."
        )
    }

    fun openBatteryOptimizationSettings(context: Context): SettingsIntentOutcome {
        val batteryListIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchSafely(context, batteryListIntent)) {
            return SettingsIntentOutcome.Opened
        }
        return openAppDetailsFallback(
            context = context,
            fallbackReason = "Battery optimization list isn't directly available; opened App Info > Battery.",
            unavailableReason = "Battery optimization settings are not exposed on this device."
        )
    }

    fun openAppLanguageSettings(context: Context): SettingsIntentOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchSafely(context, intent)) {
                return SettingsIntentOutcome.Opened
            }
        }
        return SettingsIntentOutcome.Unavailable(
            "Per-app system language settings require Android 13 or newer. Your selected reminder & voice language here still applies to all alarms."
        )
    }

    private fun openAppDetailsFallback(
        context: Context,
        fallbackReason: String,
        unavailableReason: String
    ): SettingsIntentOutcome {
        val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (launchSafely(context, detailsIntent)) {
            SettingsIntentOutcome.OpenedFallback(fallbackReason)
        } else {
            SettingsIntentOutcome.Unavailable(unavailableReason)
        }
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
