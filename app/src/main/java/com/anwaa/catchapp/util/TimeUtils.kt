package com.anwaa.catchapp.util

import com.anwaa.catchapp.data.Recurrence
import com.anwaa.catchapp.data.TaskEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

object TimeUtils {
    fun localDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun localTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()

    fun startOfDay(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun at(date: LocalDate, hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    fun todayKey(zone: ZoneId = ZoneId.systemDefault()): String = LocalDate.now(zone).toString()

    fun formatTime(millis: Long, is24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
            .format(Instant.ofEpochMilli(millis).atZone(zone))
    }

    fun formatMinuteOfDay(minuteOfDay: Int, is24Hour: Boolean): String {
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val time = LocalTime.of(normalized / 60, normalized % 60)
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(time)
    }

    /** "Today", "Tomorrow", "Yesterday", "Friday", or "23 Dec" / "23 Dec 2025". */
    fun formatDayLabel(
        millis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        now: LocalDate = LocalDate.now(zone),
        includeWeekdayWithinWeek: Boolean = true,
    ): String {
        val date = localDate(millis, zone)
        return when {
            date == now -> "Today"
            date == now.plusDays(1) -> "Tomorrow"
            date == now.minusDays(1) -> "Yesterday"
            date.year != now.year -> DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()).format(date)
            includeWeekdayWithinWeek && !date.isBefore(now) && !date.isAfter(now.plusDays(6)) ->
                DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()).format(date)
            else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(date)
        }
    }

    fun formatDateHeading(date: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(date)

    fun formatLongDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofPattern("d MMMM yyyy · h:mm a", Locale.getDefault())
            .format(Instant.ofEpochMilli(millis).atZone(zone))

    fun greeting(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
        val hour = Instant.ofEpochMilli(now).atZone(zone).hour
        return when {
            hour < 5 -> "Still up?"
            hour < 12 -> "Good morning."
            hour < 17 -> "Good afternoon."
            else -> "Good evening."
        }
    }

    /**
     * A reminder time that will not fire in the past. For future dates it prefers 9:00.
     * For today it chooses the next sensible anchor, then falls back to 30 minutes from now.
     */
    fun nextDefaultReminder(
        date: LocalDate,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val today = localDate(nowMillis, zone)
        if (date != today) return at(date, 9, 0, zone)
        val anchors = listOf(9, 13, 18, 21)
        val buffer = nowMillis + 5 * 60_000L
        for (hour in anchors) {
            val candidate = at(date, hour, 0, zone)
            if (candidate > buffer) return candidate
        }
        return nowMillis + 30 * 60_000L
    }

    /** Next due/reminder timestamps for a repeating task, or nulls if it does not repeat. */
    fun nextOccurrence(
        task: TaskEntity,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<Long?, Long?> {
        if (task.recurrence == Recurrence.NONE) return null to null
        val baseMillis = task.dueAt ?: task.remindAt ?: return null to null
        val baseDate = localDate(baseMillis, zone)
        val nextDate = when (task.recurrence) {
            Recurrence.DAILY -> baseDate.plusDays(1)
            Recurrence.WEEKDAYS -> {
                var cursor = baseDate.plusDays(1)
                while (cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY) {
                    cursor = cursor.plusDays(1)
                }
                cursor
            }
            Recurrence.WEEKLY -> baseDate.plusWeeks(1)
            else -> return null to null
        }
        val dueTime = task.dueAt?.let { localTime(it, zone) }
        val remindTime = task.remindAt?.let { localTime(it, zone) }
        val nextDue = dueTime?.let { nextDate.atTime(it).atZone(zone).toInstant().toEpochMilli() }
        val nextRemind = remindTime?.let { nextDate.atTime(it).atZone(zone).toInstant().toEpochMilli() }
        return nextDue to nextRemind
    }

    /** A short human description like "Today · 4:30 PM" or "Fri · 9:00 AM". */
    fun scheduleLabel(millis: Long, is24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
        val day = formatDayLabel(millis, zone)
        return "$day · ${formatTime(millis, is24Hour, zone)}"
    }

    fun overdueDays(millis: Long, nowMillis: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Int {
        val days = java.time.temporal.ChronoUnit.DAYS.between(localDate(millis, zone), localDate(nowMillis, zone))
        return max(0, days.toInt())
    }
}

object QuietHours {
    /**
     * If [remindAt] lands inside quiet hours, return the next moment quiet hours end.
     * Supports windows that cross midnight (e.g. 22:00 to 07:00).
     */
    fun adjust(
        remindAt: Long,
        enabled: Boolean,
        startMinute: Int,
        endMinute: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        if (!enabled) return remindAt
        val start = startMinute.coerceIn(0, 1439)
        val end = endMinute.coerceIn(0, 1439)
        if (start == end) return remindAt

        val zdt = Instant.ofEpochMilli(remindAt).atZone(zone)
        val minute = zdt.hour * 60 + zdt.minute
        val inQuiet = if (start < end) {
            minute in start until end
        } else {
            minute >= start || minute < end
        }
        if (!inQuiet) return remindAt

        val endDate = if (start < end) {
            zdt.toLocalDate()
        } else if (minute >= start) {
            zdt.toLocalDate().plusDays(1)
        } else {
            zdt.toLocalDate()
        }
        return endDate.atStartOfDay(zone).plusMinutes(end.toLong()).toInstant().toEpochMilli()
    }
}

object SearchQuery {
    private val stopWords = setOf(
        "a", "an", "and", "are", "as", "at", "be", "but", "by", "for", "from", "had", "has",
        "have", "he", "her", "his", "i", "in", "is", "it", "its", "me", "my", "of", "on", "or",
        "our", "she", "that", "the", "their", "them", "there", "they", "this", "to", "was", "we",
        "were", "with", "you", "your",
    )

    /** Turn free text into a safe FTS4 prefix query, e.g. "call the den" -> "call* AND den*". */
    fun toFtsQuery(raw: String): String? {
        val allTokens = Regex("[\\p{L}\\p{N}]+").findAll(raw)
            .map { it.value.lowercase() }
            .filter { it.isNotBlank() }
            .toList()
        if (allTokens.isEmpty()) return null
        val meaningful = allTokens.filter { it !in stopWords }.ifEmpty { allTokens }
        return meaningful.take(8).joinToString(" AND ") { "$it*" }
    }

    fun cleanLike(raw: String): String = raw.trim().replace("%", "").replace("_", "")
}

object TitleUtils {
    fun deriveTitle(text: String, fallback: String): String {
        val line = text.lineSequence()
            .map { it.trim().trimStart('#', '-', '*', '•', '>').trim() }
            .firstOrNull { it.isNotBlank() }
            ?: return fallback
        return if (line.length <= 64) line else line.take(61).trimEnd() + "…"
    }

    fun preview(text: String, maxChars: Int = 140): String {
        val singleLine = text.replace(Regex("\\s+"), " ").trim()
        return if (singleLine.length <= maxChars) singleLine else singleLine.take(maxChars - 1).trimEnd() + "…"
    }
}
