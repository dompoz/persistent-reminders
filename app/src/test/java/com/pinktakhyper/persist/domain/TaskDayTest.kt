package com.pinktakhyper.persist.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class TaskDayTest {
    private val zone: ZoneId = ZoneId.of("Australia/Sydney")
    private val dayStart: LocalTime = LocalTime.of(4, 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int) =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()

    @Test
    fun startOfRespectsDayStart() {
        assertEquals(
            at(2026, 12, 15, 4, 0),
            TaskDay.startOf(LocalDate.of(2026, 12, 15), dayStart, zone),
        )
    }

    @Test
    fun ofMapsInstantsBeforeDayStartToPreviousTaskDay() {
        assertEquals(
            LocalDate.of(2026, 12, 15),
            TaskDay.of(at(2026, 12, 16, 2, 0), dayStart, zone),
        )
        assertEquals(
            LocalDate.of(2026, 12, 16),
            TaskDay.of(at(2026, 12, 16, 4, 0), dayStart, zone),
        )
    }

    @Test
    fun clockOnShiftsTimesBeforeDayStartToNextCalendarDay() {
        assertEquals(
            at(2026, 12, 16, 1, 0),
            TaskDay.clockOn(LocalDate.of(2026, 12, 15), 60, dayStart, zone),
        )
        assertEquals(
            at(2026, 12, 15, 12, 0),
            TaskDay.clockOn(LocalDate.of(2026, 12, 15), 720, dayStart, zone),
        )
    }

    @Test
    fun minutesFromDayStartOrdersClockTimes() {
        assertEquals(1260, TaskDay.minutesFromDayStart(60, dayStart))
        assertEquals(0, TaskDay.minutesFromDayStart(240, dayStart))
    }
}
