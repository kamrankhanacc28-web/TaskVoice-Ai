package com.example.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.data.local.RepeatOption
import com.example.data.local.TaskVoiceDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(AlarmManagerReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val isSnooze = intent.getBooleanExtra(AlarmManagerReminderScheduler.EXTRA_IS_SNOOZE, false)
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TaskVoiceAI::AlarmReceiverWakeLock"
        )?.apply {
            setReferenceCounted(false)
            acquire(10_000L)
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = TaskVoiceDatabase.getInstance(appContext).taskDao()
                val task = dao.getTaskById(taskId) ?: return@launch

                if (task.isCompleted || (!task.hasAlarm && !isSnooze)) {
                    return@launch
                }

                if (isSnooze) {
                    dao.updateSnoozeUntil(taskId, null)
                } else if (task.repeatOption != RepeatOption.NEVER) {
                    // Schedule the next recurring cycle cleanly past the current minute
                    AlarmManagerReminderScheduler(appContext).scheduleNextRecurringCycle(task)
                }

                val instanceKey = "$taskId:${System.currentTimeMillis()}:$isSnooze"
                val serviceIntent = Intent(appContext, AlarmAlertService::class.java).apply {
                    action = AlarmAlertService.ACTION_START_ALARM
                    putExtra(AlarmAlertService.EXTRA_TASK_ID, task.id)
                    putExtra(AlarmAlertService.EXTRA_INSTANCE_KEY, instanceKey)
                    putExtra(AlarmAlertService.EXTRA_IS_SNOOZE, isSnooze)
                }
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } finally {
                if (wakeLock?.isHeld == true) {
                    wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }
}
