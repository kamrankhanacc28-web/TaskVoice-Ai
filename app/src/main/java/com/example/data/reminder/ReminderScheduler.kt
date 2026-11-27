package com.example.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.TaskEntity
import com.example.domain.usecase.DateTimeHelper

interface TaskReminderScheduler {
    fun scheduleOrUpdate(task: TaskEntity)
    fun scheduleNextRecurringCycle(task: TaskEntity, firedAtMillis: Long = System.currentTimeMillis()) {
        scheduleOrUpdate(task)
    }
    fun scheduleSnooze(task: TaskEntity, snoozeAtMillis: Long)
    fun cancel(taskId: Long)
    fun cancelSnooze(taskId: Long)
    fun rescheduleAllActiveAlarms(tasks: List<TaskEntity>, nowMillis: Long = System.currentTimeMillis())
}

class AlarmManagerReminderScheduler(
    private val context: Context
) : TaskReminderScheduler {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun scheduleOrUpdate(task: TaskEntity) {
        scheduleInternal(task, referenceNowMillis = System.currentTimeMillis())
    }

    override fun scheduleNextRecurringCycle(task: TaskEntity, firedAtMillis: Long) {
        // Advance past the current scheduled minute so slight early delivery never re-fires immediately
        scheduleInternal(task, referenceNowMillis = firedAtMillis + 61_000L)
    }

    private fun scheduleInternal(task: TaskEntity, referenceNowMillis: Long) {
        cancelPending(primaryRequestCode(task.id))

        if (task.hasAlarm && !task.isCompleted) {
            val triggerAtMillis = DateTimeHelper.nextTriggerMillis(task, nowMillis = referenceNowMillis)
            if (triggerAtMillis != null) {
                val pendingIntent = buildAlarmPendingIntent(
                    taskId = task.id,
                    requestCode = primaryRequestCode(task.id),
                    isSnooze = false
                )
                scheduleAt(triggerAtMillis, pendingIntent)
            }
        }

        val snoozeAt = task.snoozeUntilMillis
        if (!task.isCompleted && snoozeAt != null && snoozeAt > System.currentTimeMillis()) {
            scheduleSnooze(task, snoozeAt)
        }
    }

    override fun scheduleSnooze(task: TaskEntity, snoozeAtMillis: Long) {
        cancelPending(snoozeRequestCode(task.id))
        val pendingIntent = buildAlarmPendingIntent(
            taskId = task.id,
            requestCode = snoozeRequestCode(task.id),
            isSnooze = true
        )
        scheduleAt(snoozeAtMillis, pendingIntent)
    }

    override fun cancel(taskId: Long) {
        cancelPending(primaryRequestCode(taskId))
        cancelPending(snoozeRequestCode(taskId))
    }

    override fun cancelSnooze(taskId: Long) {
        cancelPending(snoozeRequestCode(taskId))
    }

    override fun rescheduleAllActiveAlarms(tasks: List<TaskEntity>, nowMillis: Long) {
        tasks.forEach { task ->
            if (!task.isCompleted) {
                if (task.hasAlarm) {
                    scheduleOrUpdate(task)
                } else if (task.snoozeUntilMillis != null && task.snoozeUntilMillis > nowMillis) {
                    scheduleSnooze(task, task.snoozeUntilMillis)
                }
            }
        }
    }

    private fun scheduleAt(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val showIntent = PendingIntent.getActivity(
            context,
            SHOW_INTENT_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(info, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelPending(requestCode: Int) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun buildAlarmPendingIntent(
        taskId: Long,
        requestCode: Int,
        isSnooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_ALARM
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.action.TRIGGER_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val SNOOZE_DURATION_MILLIS = 5 * 60_000L
        private const val SHOW_INTENT_REQUEST_CODE = 90_001
        private const val SNOOZE_REQUEST_OFFSET = 1_000_000

        fun primaryRequestCode(taskId: Long): Int = taskId.toInt()
        fun snoozeRequestCode(taskId: Long): Int = SNOOZE_REQUEST_OFFSET + taskId.toInt()
    }
}
