package com.anwaa.catchapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.anwaa.catchapp.CatchApp
import com.anwaa.catchapp.MainActivity
import com.anwaa.catchapp.R
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZoneId

class TodayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                TodayWidgetUpdater.updateAll(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_COMPLETE_TASK) {
            val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    if (taskId > 0) {
                        CatchApp.instance.repository.completeTask(taskId)
                    }
                    TodayWidgetUpdater.updateAll(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_COMPLETE_TASK = "com.anwaa.catchapp.action.WIDGET_COMPLETE_TASK"
        const val EXTRA_TASK_ID = "task_id"
    }
}

object TodayWidgetUpdater {
    private val rowIds = intArrayOf(R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2)
    private val checkIds = intArrayOf(R.id.widget_check_0, R.id.widget_check_1, R.id.widget_check_2)
    private val titleIds = intArrayOf(R.id.widget_title_0, R.id.widget_title_1, R.id.widget_title_2)
    private val metaIds = intArrayOf(R.id.widget_meta_0, R.id.widget_meta_1, R.id.widget_meta_2)

    suspend fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val component = ComponentName(context, TodayWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return
        val tasks = runCatching { CatchApp.instance.repository.getTodayFocusTasks(3) }.getOrDefault(emptyList())
        val views = buildViews(context, tasks)
        widgetIds.forEach { widgetId -> manager.updateAppWidget(widgetId, views) }
    }

    fun buildViews(context: Context, tasks: List<TaskEntity>): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        val is24Hour = DateFormat.is24HourFormat(context)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            9001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_header, openAppPending)
        views.setOnClickPendingIntent(R.id.widget_empty, openAppPending)

        val shown = tasks.take(3)
        if (shown.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            rowIds.forEach { views.setViewVisibility(it, View.GONE) }
            return views
        }
        views.setViewVisibility(R.id.widget_empty, View.GONE)

        for (index in 0..2) {
            val task = shown.getOrNull(index)
            if (task == null) {
                views.setViewVisibility(rowIds[index], View.GONE)
                continue
            }
            views.setViewVisibility(rowIds[index], View.VISIBLE)
            views.setTextViewText(titleIds[index], task.title)
            views.setTextViewText(metaIds[index], metaLabel(task, is24Hour))

            val openTaskIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_TASK_ID, task.id)
            }
            views.setOnClickPendingIntent(
                rowIds[index],
                PendingIntent.getActivity(
                    context,
                    9100 + index,
                    openTaskIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )

            val completeIntent = Intent(context, TodayWidgetProvider::class.java).apply {
                action = TodayWidgetProvider.ACTION_COMPLETE_TASK
                putExtra(TodayWidgetProvider.EXTRA_TASK_ID, task.id)
            }
            views.setOnClickPendingIntent(
                checkIds[index],
                PendingIntent.getBroadcast(
                    context,
                    9200 + index,
                    completeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
        return views
    }

    private fun metaLabel(task: TaskEntity, is24Hour: Boolean): String {
        val zone = ZoneId.systemDefault()
        val remindAt = task.remindAt
        val dueAt = task.dueAt
        return when {
            remindAt != null -> TimeUtils.scheduleLabel(remindAt, is24Hour, zone)
            dueAt != null -> TimeUtils.formatDayLabel(dueAt, zone)
            else -> "Anytime"
        }
    }
}
