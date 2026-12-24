package com.anwaa.catchapp.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class CalendarGlanceEvent(
    val title: String,
    val start: Long,
    val end: Long,
    val allDay: Boolean,
)

/** Read-only peek at today's calendar events. Catch never writes to the calendar. */
object CalendarGlance {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun todayEvents(context: Context, limit: Int = 4): List<CalendarGlanceEvent> = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext emptyList()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dayStart = TimeUtils.startOfDay(today, zone)
        val dayEnd = TimeUtils.startOfDay(today.plusDays(1), zone)
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(dayStart.toString())
            .appendPath(dayEnd.toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        val events = mutableListOf<CalendarGlanceEvent>()
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val titleIndex = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIndex = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIndex = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIndex = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                while (cursor.moveToNext() && events.size < limit) {
                    if (beginIndex < 0 || endIndex < 0) continue
                    val title = if (titleIndex >= 0) cursor.getString(titleIndex)?.trim().orEmpty() else ""
                    val allDay = allDayIndex >= 0 && cursor.getInt(allDayIndex) == 1
                    var start = cursor.getLong(beginIndex)
                    var end = cursor.getLong(endIndex)
                    if (allDay) {
                        // CalendarProvider stores all-day events in UTC; convert to local day bounds.
                        start = TimeUtils.at(today, 0, 0, zone)
                        end = TimeUtils.at(today, 23, 59, zone)
                    }
                    events += CalendarGlanceEvent(
                        title = title.ifBlank { "Busy" },
                        start = start,
                        end = end,
                        allDay = allDay,
                    )
                }
            }
        }
        events
    }
}
