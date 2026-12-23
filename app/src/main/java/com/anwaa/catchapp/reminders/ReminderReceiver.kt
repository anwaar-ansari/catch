package com.anwaa.catchapp.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anwaa.catchapp.CatchApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMIND) return
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        if (taskId <= 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = CatchApp.instance.repository
                val task = repository.getTask(taskId) ?: return@launch
                val remindAt = task.remindAt ?: return@launch
                if (task.status != "OPEN") return@launch
                if (remindAt > System.currentTimeMillis() + 2 * 60_000L) {
                    ReminderScheduler.schedule(context.applicationContext, task)
                    return@launch
                }
                val posted = Notifications.showTaskReminder(context.applicationContext, task)
                if (posted) {
                    repository.markReminderFired(taskId)
                } else {
                    // No notification permission yet. Keep the reminder alive and try again later.
                    ReminderScheduler.scheduleAt(
                        context.applicationContext,
                        taskId,
                        System.currentTimeMillis() + 60 * 60_000L,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
