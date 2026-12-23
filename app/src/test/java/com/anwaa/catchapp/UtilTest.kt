package com.anwaa.catchapp

import com.anwaa.catchapp.data.Recurrence
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.util.QuietHours
import com.anwaa.catchapp.util.SearchQuery
import com.anwaa.catchapp.util.TimeUtils
import com.anwaa.catchapp.util.TitleUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class UtilTest {
    private val zone = ZoneId.of("Europe/London")

    private fun millis(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun quietHours_overnight_movesToMorning() {
        val date = LocalDate.of(2026, 12, 23)
        val late = millis(date, 23, 30)
        val adjusted = QuietHours.adjust(late, enabled = true, startMinute = 22 * 60, endMinute = 7 * 60, zone = zone)
        assertEquals(millis(date.plusDays(1), 7, 0), adjusted)
    }

    @Test
    fun quietHours_earlyMorning_movesToSameMorningEnd() {
        val date = LocalDate.of(2026, 12, 23)
        val early = millis(date, 6, 15)
        val adjusted = QuietHours.adjust(early, enabled = true, startMinute = 22 * 60, endMinute = 7 * 60, zone = zone)
        assertEquals(millis(date, 7, 0), adjusted)
    }

    @Test
    fun quietHours_daytimeWindow_movesToEndSameDay() {
        val date = LocalDate.of(2026, 12, 23)
        val inside = millis(date, 14, 0)
        val adjusted = QuietHours.adjust(inside, enabled = true, startMinute = 13 * 60, endMinute = 15 * 60, zone = zone)
        assertEquals(millis(date, 15, 0), adjusted)
    }

    @Test
    fun quietHours_outsideWindow_andDisabled_leaveTimeAlone() {
        val date = LocalDate.of(2026, 12, 23)
        val noon = millis(date, 12, 0)
        assertEquals(noon, QuietHours.adjust(noon, enabled = true, startMinute = 22 * 60, endMinute = 7 * 60, zone = zone))
        val late = millis(date, 23, 30)
        assertEquals(late, QuietHours.adjust(late, enabled = false, startMinute = 22 * 60, endMinute = 7 * 60, zone = zone))
    }

    @Test
    fun nextOccurrence_daily_preservesTime() {
        val date = LocalDate.of(2026, 12, 23)
        val task = TaskEntity(
            title = "Read",
            dueAt = millis(date, 18, 0),
            remindAt = millis(date, 17, 30),
            recurrence = Recurrence.DAILY,
        )
        val (nextDue, nextRemind) = TimeUtils.nextOccurrence(task, zone)
        assertEquals(millis(date.plusDays(1), 18, 0), nextDue)
        assertEquals(millis(date.plusDays(1), 17, 30), nextRemind)
    }

    @Test
    fun nextOccurrence_weekdays_skipsWeekend() {
        val friday = LocalDate.of(2026, 12, 25)
        val task = TaskEntity(
            title = "Stand-up",
            dueAt = millis(friday, 9, 0),
            recurrence = Recurrence.WEEKDAYS,
        )
        val (nextDue, _) = TimeUtils.nextOccurrence(task, zone)
        assertEquals(millis(LocalDate.of(2026, 12, 28), 9, 0), nextDue)
    }

    @Test
    fun nextOccurrence_weekly_addsSevenDays() {
        val date = LocalDate.of(2026, 12, 23)
        val task = TaskEntity(title = "Review", dueAt = millis(date, 10, 0), recurrence = Recurrence.WEEKLY)
        val (nextDue, _) = TimeUtils.nextOccurrence(task, zone)
        assertEquals(millis(date.plusWeeks(1), 10, 0), nextDue)
    }

    @Test
    fun nextOccurrence_none_returnsNulls() {
        val task = TaskEntity(title = "One-off", dueAt = 123L, recurrence = Recurrence.NONE)
        val (nextDue, nextRemind) = TimeUtils.nextOccurrence(task, zone)
        assertNull(nextDue)
        assertNull(nextRemind)
    }

    @Test
    fun searchQuery_sanitizesAndPrefixesTokens() {
        assertEquals("call* AND dentist*", SearchQuery.toFtsQuery("Call the? dentist!"))
        assertNull(SearchQuery.toFtsQuery("   ?!  "))
        assertNull(SearchQuery.toFtsQuery(""))
    }

    @Test
    fun title_picksFirstMeaningfulLineAndTruncates() {
        assertEquals("Call the dentist", TitleUtils.deriveTitle("\n# Call the dentist\nThey said after 3pm", "Fallback"))
        assertEquals("Fallback", TitleUtils.deriveTitle("   ", "Fallback"))
        val long = "a".repeat(100)
        val title = TitleUtils.deriveTitle(long, "Fallback")
        assertTrue(title.length <= 64)
        assertTrue(title.endsWith("…"))
    }

    @Test
    fun nextDefaultReminder_forFutureDate_isNineAm() {
        val now = millis(LocalDateTime.of(2026, 12, 23, 20, 0).toLocalDate(), 20, 0)
        val tomorrow = LocalDate.of(2026, 12, 24)
        assertEquals(millis(tomorrow, 9, 0), TimeUtils.nextDefaultReminder(tomorrow, now, zone))
    }

    @Test
    fun nextDefaultReminder_forToday_picksNextAnchor() {
        val date = LocalDate.of(2026, 12, 23)
        val now = millis(date, 10, 0)
        assertEquals(millis(date, 13, 0), TimeUtils.nextDefaultReminder(date, now, zone))
    }
}
