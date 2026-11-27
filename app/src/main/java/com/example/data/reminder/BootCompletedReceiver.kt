package com.example.data.reminder

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.TaskVoiceDatabase
import com.example.domain.usecase.RoutineManagerLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val validActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
        if (intent.action !in validActions) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = TaskVoiceDatabase.getInstance(appContext)
                val scheduler = AlarmManagerReminderScheduler(appContext)
                RoutineManagerLogic.syncAllRoutines(
                    routineDao = database.routineDao(),
                    taskDao = database.taskDao(),
                    reminderScheduler = scheduler
                )
                val tasks = database.taskDao().getAllTasksSnapshot()
                scheduler.rescheduleAllActiveAlarms(tasks)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
