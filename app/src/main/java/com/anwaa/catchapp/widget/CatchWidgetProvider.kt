package com.anwaa.catchapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.anwaa.catchapp.MainActivity
import com.anwaa.catchapp.R
import com.anwaa.catchapp.capture.CaptureModes

class CatchWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(appWidgetId, buildViews(context))
        }
    }

    companion object {
        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_catch)
            views.setOnClickPendingIntent(R.id.widget_type, capturePendingIntent(context, CaptureModes.TEXT, 101))
            views.setOnClickPendingIntent(R.id.widget_talk, capturePendingIntent(context, CaptureModes.VOICE, 102))
            views.setOnClickPendingIntent(R.id.widget_photo, capturePendingIntent(context, CaptureModes.PHOTO, 103))
            return views
        }

        private fun capturePendingIntent(context: Context, mode: String, requestCode: Int): PendingIntent =
            PendingIntent.getActivity(
                context,
                requestCode,
                MainActivity.captureIntent(context, mode),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
