package com.anwaa.catchapp.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.anwaa.catchapp.CatchApp
import com.anwaa.catchapp.data.CatchPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Optional morning brief and evening brain-dump prompt. Both are off by default. */
object DailyPromptScheduler {
    const val ACTION_DAILY_BRIEF = "com.anwaa.catchapp.action.DAILY_BRIEF"
    const val ACTION_EVENING_PROMPT = "com.anwaa.catchapp.action.EVENING_PROMPT"
    private const val BRIEF_REQUEST = 7001
    private const val EVENING_REQUEST = 7002

    fun rescheduleAll(context: Context, prefs: CatchPrefs) {
        val appContext = context.applicationContext
        cancel(appContext, ACTION_DAILY_BRIEF, BRIEF_REQUEST)
        cancel(appContext, ACTION_EVENING_PROMPT, EVENING_REQUEST)
        if (prefs.dailyBriefEnabled) {
            schedule(appContext, ACTION_DAILY_BRIEF, BRIEF_REQUEST, nextOccurrence(prefs.dailyBriefMinute))
        }
        if (prefs.eveningPromptEnabled) {
            schedule(appContext, ACTION_EVENING_PROMPT, EVENING_REQUEST, nextOccurrence(prefs.eveningPromptMinute))
        }
    }

    private fun nextOccurrence(minuteOfDay: Int): Long {
        val now = ZonedDateTime.now()
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        var candidate = now.toLocalDate().atTime(normalized / 60, normalized % 60).atZone(now.zone)
        if (!candidate.isAfter(now.plusSeconds(5))) candidate = candidate.plusDays(1)
        return candidate.toInstant().toEpochMilli()
    }

    private fun schedule(context: Context, action: String, requestCode: Int, at: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, DailyPromptReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent)
        }
    }

    private fun cancel(context: Context, action: String, requestCode: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, DailyPromptReceiver::class.java).setAction(action),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) alarmManager.cancel(pendingIntent)
    }
}

class DailyPromptReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != DailyPromptScheduler.ACTION_DAILY_BRIEF && action != DailyPromptScheduler.ACTION_EVENING_PROMPT) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == DailyPromptScheduler.ACTION_DAILY_BRIEF) {
                    val tasks = runCatching { CatchApp.instance.repository.getTodayFocusTasks(3) }.getOrDefault(emptyList())
                    Notifications.showDailyBrief(context.applicationContext, tasks)
                } else {
                    Notifications.showEveningPrompt(context.applicationContext)
                }
            } finally {
                runCatching { DailyPromptScheduler.rescheduleAll(context.applicationContext, CatchApp.instance.prefs) }
                pendingResult.finish()
            }
        }
    }
}
