package com.gradus.app.agent

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class WeeklyReportReminderTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun choosesNextSelectedDayAndTime() {
        val now = ZonedDateTime.of(2026, 12, 16, 18, 30, 0, 0, zone)

        val next = WeeklyReportReminder.nextTrigger(now, DayOfWeek.SUNDAY.value, 20, 0)

        assertEquals(ZonedDateTime.of(2026, 12, 20, 20, 0, 0, 0, zone), next)
    }

    @Test
    fun sameDayReminderMovesToNextWeekOnceTimeHasPassed() {
        val now = ZonedDateTime.of(2026, 12, 20, 20, 1, 0, 0, zone)

        val next = WeeklyReportReminder.nextTrigger(now, DayOfWeek.SUNDAY.value, 20, 0)

        assertEquals(ZonedDateTime.of(2026, 12, 27, 20, 0, 0, 0, zone), next)
    }

    @Test
    fun sameDayReminderUsesTodayWhenTimeIsStillAhead() {
        val now = ZonedDateTime.of(2026, 12, 20, 8, 0, 0, 0, zone)

        val next = WeeklyReportReminder.nextTrigger(now, DayOfWeek.SUNDAY.value, 20, 0)

        assertEquals(LocalDate.of(2026, 12, 20), next.toLocalDate())
        assertEquals(LocalTime.of(20, 0), next.toLocalTime())
    }
}
