package com.pinktakhyper.persist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object TaskDay {
    private const val MINUTES_PER_DAY = 24 * 60

    /** Instant at which task day [day] starts. */
    fun startOf(day: LocalDate, dayStart: LocalTime, zone: ZoneId): Instant =
        day.atTime(dayStart).atZone(zone).toInstant()

    /** Task day containing [instant]. */
    fun of(instant: Instant, dayStart: LocalTime, zone: ZoneId): LocalDate {
        // Compare instants rather than wall-clock times so a repeated hour at a DST change
        // never moves the task day backwards.
        val date = instant.atZone(zone).toLocalDate()
        return if (instant.isBefore(startOf(date, dayStart, zone))) date.minusDays(1) else date
    }

    /** Instant of clock time [minutes] (0..1439) on task day [day] (day-start rule). */
    fun clockOn(day: LocalDate, minutes: Int, dayStart: LocalTime, zone: ZoneId): Instant {
        val time = LocalTime.of(minutes / 60, minutes % 60)
        val date = if (time.isBefore(dayStart)) day.plusDays(1) else day
        return date.atTime(time).atZone(zone).toInstant()
    }

    /** Minutes of [minutes] measured from dayStart, in 0..1439 (for ordering). */
    fun minutesFromDayStart(minutes: Int, dayStart: LocalTime): Int {
        val dayStartMinutes = dayStart.toSecondOfDay() / 60
        return Math.floorMod(minutes - dayStartMinutes, MINUTES_PER_DAY)
    }
}
