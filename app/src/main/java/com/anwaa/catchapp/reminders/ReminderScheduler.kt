package com.anwaa.catchapp.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.data.TaskStatus

object ReminderScheduler {
    const val ACTION_REMIND = "com.anwaa.catchapp.action.REMIND"
    const val EXTRA_TASK_ID = "task_id"

    fun schedule(context: Context, task: TaskEntity) {
        val at = task.remindAt ?: run {
            cancel(context, task.id)
            return
        }
        if (task.status != TaskStatus.OPEN) {
            cancel(context, task.id)
            return
        }
        if (at <= System.currentTimeMillis()) return
        scheduleAt(context, task.id, at)
    }

    fun scheduleAt(context: Context, taskId: Long, at: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = reminderPendingIntent(context, taskId)
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        when {
            exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
            else -> alarmManager.set(AlarmManager.RTC_WAKEUP, at, pendingIntent)
        }
    }

    fun cancel(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(reminderPendingIntent(context, taskId))
    }

    private fun reminderPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            (taskId and 0x7fffffff).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
