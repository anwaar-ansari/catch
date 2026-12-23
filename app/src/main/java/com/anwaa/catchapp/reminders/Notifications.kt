package com.anwaa.catchapp.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.anwaa.catchapp.MainActivity
import com.anwaa.catchapp.R
import com.anwaa.catchapp.data.TaskEntity

object Notifications {
    const val CHANNEL_REMINDERS = "catch_reminders"
    private const val CHANNEL_ID = CHANNEL_REMINDERS

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Gentle reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "One quiet nudge when something you asked to remember comes due."
            setShowBadge(false)
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            setSound(sound, attributes)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notificationId(taskId: Long): Int = (taskId and 0x7fffffff).toInt()

    /** Returns true only when the notification was actually posted. */
    fun showTaskReminder(context: Context, task: TaskEntity): Boolean {
        if (!hasPermission(context)) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TASK_ID, task.id)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notificationId(task.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val donePi = actionPendingIntent(context, task.id, ReminderActionReceiver.ACTION_DONE, 1)
        val snoozePi = actionPendingIntent(context, task.id, ReminderActionReceiver.ACTION_SNOOZE_1H, 2)
        val tomorrowPi = actionPendingIntent(context, task.id, ReminderActionReceiver.ACTION_TOMORROW, 3)

        val title = if (task.waitingOn) "Follow up · ${task.title}" else task.title.ifBlank { "A small thing" }
        val bodyText = if (task.waitingOn) {
            val who = task.waitingFor.trim()
            if (who.isNotBlank()) {
                "A gentle nudge to check in with $who. Done, snooze an hour, or move it to tomorrow morning."
            } else {
                "A gentle nudge to check in. Done, snooze an hour, or move it to tomorrow morning."
            }
        } else {
            "A gentle nudge. Not a demand. Done, snooze an hour, or move it to tomorrow morning."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(if (task.waitingOn) "A gentle follow-up nudge." else "A gentle nudge. Not a demand.")
            .setColor(ContextCompat.getColor(context, R.color.moss))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_notification, "Done", donePi)
            .addAction(R.drawable.ic_notification, "Snooze 1h", snoozePi)
            .addAction(R.drawable.ic_notification, "Tomorrow", tomorrowPi)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(bodyText)
            )
            .build()

        return try {
            manager.notify(notificationId(task.id), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun actionPendingIntent(context: Context, taskId: Long, action: String, slot: Int): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderActionReceiver.EXTRA_TASK_ID, taskId)
        }
        val requestCode = ((taskId % 1_000_000L) * 10L + slot).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun cancel(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(taskId))
    }
}
