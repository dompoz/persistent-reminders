package com.pinktakhyper.persist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object Planner {
    /** True if [task] has occurrences on task day [day] (ignores stages). */
    fun occursOn(task: Task, day: LocalDate): Boolean {
        if (task.state != TaskState.ACTIVE) return false
        val schedule = task.schedule
        return when (schedule.kind) {
            ScheduleKind.DAILY -> inDateWindow(schedule, day)
            ScheduleKind.EVERY_N_DAYS ->
                inDateWindow(schedule, day) &&
                    schedule.everyNDays > 0 &&
                    Math.floorMod(
                        ChronoUnit.DAYS.between(schedule.startDate, day),
                        schedule.everyNDays.toLong(),
                    ) == 0L
            ScheduleKind.EVERY_N_WEEKS ->
                inDateWindow(schedule, day) &&
                    schedule.everyNWeeks > 0 &&
                    Math.floorMod(
                        ChronoUnit.DAYS.between(schedule.startDate, day),
                        schedule.everyNWeeks.toLong() * 7L,
                    ) == 0L
            ScheduleKind.DAYS_OF_WEEK -> inDateWindow(schedule, day) && day.dayOfWeek in schedule.weekdays
            ScheduleKind.TIMES_PER_DAY -> inDateWindow(schedule, day) && schedule.doseTimes.isNotEmpty()
            ScheduleKind.ONE_OFF -> day == schedule.startDate
        }
    }

    /** All planned reminders of [task] on task day [day], ordered by occurrenceIndex. Empty if none. */
    fun plan(task: Task, day: LocalDate, dayStart: LocalTime, zone: ZoneId): List<PlannedReminder> {
        if (!occursOn(task, day)) return emptyList()
        return when (task.schedule.kind) {
            ScheduleKind.TIMES_PER_DAY -> planTimesPerDay(task, day, dayStart, zone)
            else -> {
                val stageStarts = task.stages.map { stage ->
                    val minutes = stage.startMinutes
                    if (minutes == null) {
                        TaskDay.startOf(day, dayStart, zone)
                    } else {
                        TaskDay.clockOn(day, minutes, dayStart, zone)
                    }
                }
                val cutoff = TaskDay.startOf(day.plusDays(1), dayStart, zone)
                listOf(PlannedReminder(task.id, day, 0, stageStarts, cutoff))
            }
        }
    }

    /** True if a pop-up stage of [planned] is already running at [now] (so it would pop at once). */
    private fun popsAlready(task: Task, planned: PlannedReminder, now: Instant): Boolean {
        val idx = currentStageIndex(planned.stageStarts, now)
        return idx >= 0 && task.stages.getOrNull(idx)?.style.let { it != null && it != StageStyle.QUIET }
    }

    /**
     * True if saving [task] as a new task at [now] would pop up at once for [day]: a pop-up
     * stage of one of its occurrences has already started.
     */
    fun popsImmediately(task: Task, day: LocalDate, now: Instant, dayStart: LocalTime, zone: ZoneId): Boolean =
        plan(task, day, dayStart, zone).any { popsAlready(task, it, now) }

    /**
     * The "active since" moment for a task being created. A recurring occurrence whose pop-up
     * stage has already started is left out (the task starts with the next one), so a task made
     * for a time that has passed does not fire the moment it is saved. Occurrences that are
     * still upcoming, or only in a Quiet stage, are kept.
     */
    fun newTaskActiveSince(task: Task, now: Instant, dayStart: LocalTime, zone: ZoneId): Long {
        var since = now.toEpochMilli()
        if (task.schedule.kind == ScheduleKind.ONE_OFF) return since
        val today = TaskDay.of(now, dayStart, zone)
        for (day in listOf(today.minusDays(1), today)) {
            for (planned in plan(task, day, dayStart, zone)) {
                if (popsAlready(task, planned, now)) since = maxOf(since, planned.cutoff.toEpochMilli())
            }
        }
        return since
    }

    /** First reminder a new [task] will create, as the instant its first stage starts. */
    fun firstReminderOfNewTask(task: Task, now: Instant, dayStart: LocalTime, zone: ZoneId): Instant? {
        val since = newTaskActiveSince(task, now, dayStart, zone)
        var day = TaskDay.of(now, dayStart, zone).minusDays(1)
        repeat(800) {
            plan(task, day, dayStart, zone)
                .filter { it.cutoff.toEpochMilli() > since && it.stageStarts.isNotEmpty() }
                .minByOrNull { it.stageStarts.first() }
                ?.let { return it.stageStarts.first() }
            day = day.plusDays(1)
        }
        return null
    }

    /** Index of the current stage at [now], or -1 before the first stage. */
    fun currentStageIndex(stageStarts: List<Instant>, now: Instant): Int {
        // The stage that started most recently wins, so a list that is out of order (possible
        // after day start is moved between two stage times) never skips a stage.
        var current = -1
        for (index in stageStarts.indices) {
            val start = stageStarts[index]
            if (!start.isAfter(now) && (current < 0 || !start.isBefore(stageStarts[current]))) current = index
        }
        return current
    }

    private fun inDateWindow(schedule: Schedule, day: LocalDate): Boolean {
        if (day.isBefore(schedule.startDate)) return false
        val endDate = schedule.endDate
        return endDate == null || !day.isAfter(endDate)
    }

    private fun planTimesPerDay(
        task: Task,
        day: LocalDate,
        dayStart: LocalTime,
        zone: ZoneId,
    ): List<PlannedReminder> {
        val doses = task.schedule.doseTimes.sortedBy { dose ->
            TaskDay.minutesFromDayStart(dose.hour * 60 + dose.minute, dayStart)
        }
        val doseInstants = doses.map { dose ->
            TaskDay.clockOn(day, dose.hour * 60 + dose.minute, dayStart, zone)
        }
        val nextDayStart = TaskDay.startOf(day.plusDays(1), dayStart, zone)
        val firstStageOffset = task.stages.firstOrNull()?.startMinutes ?: 0
        return doseInstants.mapIndexed { index, doseInstant ->
            val stageStarts = task.stages.map { stage ->
                doseInstant.plusSeconds((stage.startMinutes ?: 0).toLong() * 60L)
            }
            val nextOccurrenceStart = doseInstants.getOrNull(index + 1)
                ?.takeIf { task.stages.isNotEmpty() }
                ?.plusSeconds(firstStageOffset.toLong() * 60L)
            val cutoff = if (nextOccurrenceStart != null && nextOccurrenceStart.isBefore(nextDayStart)) {
                nextOccurrenceStart
            } else {
                nextDayStart
            }
            PlannedReminder(
                taskId = task.id,
                day = day,
                occurrenceIndex = index,
                stageStarts = stageStarts,
                cutoff = cutoff,
            )
        }
    }
}
