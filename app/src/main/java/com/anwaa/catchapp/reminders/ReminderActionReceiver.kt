package com.anwaa.catchapp.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anwaa.catchapp.CatchApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in setOf(ACTION_DONE, ACTION_SNOOZE_1H, ACTION_TOMORROW)) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = CatchApp.instance.repository
                when (action) {
                    ACTION_DONE -> repository.completeTask(taskId)
                    ACTION_SNOOZE_1H -> repository.snoozeTask(
                        taskId,
                        System.currentTimeMillis() + 60 * 60_000L,
                    )
                    ACTION_TOMORROW -> repository.moveTaskToTomorrow(taskId)
                }
                Notifications.cancel(context.applicationContext, taskId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.anwaa.catchapp.action.DONE"
        const val ACTION_SNOOZE_1H = "com.anwaa.catchapp.action.SNOOZE_1H"
        const val ACTION_TOMORROW = "com.anwaa.catchapp.action.TOMORROW"
        const val EXTRA_TASK_ID = "task_id"
    }
}
