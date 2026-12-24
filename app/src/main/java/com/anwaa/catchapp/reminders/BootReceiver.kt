package com.anwaa.catchapp.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anwaa.catchapp.CatchApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                CatchApp.instance.repository.rescheduleAllReminders()
                DailyPromptScheduler.rescheduleAll(context.applicationContext, CatchApp.instance.prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
