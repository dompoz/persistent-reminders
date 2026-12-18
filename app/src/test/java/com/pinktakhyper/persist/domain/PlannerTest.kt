package com.pinktakhyper.persist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class PlannerTest {
    private val zone: ZoneId = ZoneId.of("Australia/Sydney")
    private val dayStart: LocalTime = LocalTime.of(4, 0)

    private fun d(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()

    private fun task(
        id: Long = 1L,
        schedule: Schedule,
        stages: List<Stage>,
        state: TaskState = TaskState.ACTIVE,
    ) = Task(
        id = id,
        name = "Task $id",
        notes = "",
        schedule = schedule,
        stages = stages,
        showLater = false,
        nonSwipeable = false,
        state = state,
    )

    private fun unlockAt(minutes: Int?, interval: Int = 5) =
        Stage(StageStyle.UNLOCK, minutes, interval)

    @Test
    fun dailyPlanProducesStagesAndNextDayCutoff() {
        val lexapro = task(
            id = 7L,
            schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 1)),
            stages = listOf(
                Stage(StageStyle.QUIET, null),
                unlockAt(720),
                Stage(StageStyle.UNLOCK_INTERVAL, 840, 5),
            ),
        )

        val plans = Planner.plan(lexapro, d(2026, 12, 15), dayStart, zone)

        assertEquals(1, plans.size)
        val plan = plans[0]
        assertEquals(7L, plan.taskId)
        assertEquals(d(2026, 12, 15), plan.day)
        assertEquals(0, plan.occurrenceIndex)
        assertEquals(
            listOf(
                at(2026, 12, 15, 4, 0),
                at(2026, 12, 15, 12, 0),
                at(2026, 12, 15, 14, 0),
            ),
            plan.stageStarts,
        )
        assertEquals(at(2026, 12, 16, 4, 0), plan.cutoff)
    }

    @Test
    fun everyNDaysOccursOnExpectedTaskDays() {
        val meditate = task(
            schedule = Schedule(
                ScheduleKind.EVERY_N_DAYS,
                startDate = d(2026, 12, 15),
                everyNDays = 2,
            ),
            stages = listOf(unlockAt(null)),
        )

        assertTrue(Planner.occursOn(meditate, d(2026, 12, 15)))
        assertFalse(Planner.occursOn(meditate, d(2026, 12, 16)))
        assertTrue(Planner.occursOn(meditate, d(2026, 12, 17)))
        assertFalse(Planner.occursOn(meditate, d(2026, 12, 14)))
    }

    @Test
    fun everyNWeeksOccursOnStartWeekdayEveryNWeeks() {
        val task = task(
            schedule = Schedule(ScheduleKind.EVERY_N_WEEKS, startDate = d(2026, 12, 15), everyNWeeks = 2),
            stages = listOf(unlockAt(null)),
        )

        assertTrue(Planner.occursOn(task, d(2026, 12, 15)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 22)))
        assertTrue(Planner.occursOn(task, d(2026, 12, 29)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 30)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 1)))
    }

    @Test
    fun daysOfWeekOccursOnlyOnChosenWeekdays() {
        val task = task(
            schedule = Schedule(
                ScheduleKind.DAYS_OF_WEEK,
                startDate = d(2026, 12, 15),
                weekdays = setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.THURSDAY),
            ),
            stages = listOf(unlockAt(null)),
        )

        assertFalse(Planner.occursOn(task, d(2026, 12, 15)))
        assertTrue(Planner.occursOn(task, d(2026, 12, 17)))
        assertTrue(Planner.occursOn(task, d(2026, 12, 21)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 18)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 14)))
    }

    @Test
    fun timesPerDayProducesOneReminderPerDoseWithCutoffs() {
        val antipyretics = task(
            schedule = Schedule(
                ScheduleKind.TIMES_PER_DAY,
                startDate = d(2026, 12, 1),
                doseTimes = listOf(
                    LocalTime.of(10, 0),
                    LocalTime.of(16, 0),
                    LocalTime.of(22, 0),
                ),
            ),
            stages = listOf(
                Stage(StageStyle.UNLOCK_INTERVAL, 0, 5),
                Stage(StageStyle.UNLOCK, 60, 5),
            ),
        )

        val plans = Planner.plan(antipyretics, d(2026, 12, 15), dayStart, zone)

        assertEquals(3, plans.size)

        assertEquals(0, plans[0].occurrenceIndex)
        assertEquals(
            listOf(at(2026, 12, 15, 10, 0), at(2026, 12, 15, 11, 0)),
            plans[0].stageStarts,
        )
        assertEquals(at(2026, 12, 15, 16, 0), plans[0].cutoff)

        assertEquals(1, plans[1].occurrenceIndex)
        assertEquals(
            listOf(at(2026, 12, 15, 16, 0), at(2026, 12, 15, 17, 0)),
            plans[1].stageStarts,
        )
        assertEquals(at(2026, 12, 15, 22, 0), plans[1].cutoff)

        assertEquals(2, plans[2].occurrenceIndex)
        assertEquals(
            listOf(at(2026, 12, 15, 22, 0), at(2026, 12, 15, 23, 0)),
            plans[2].stageStarts,
        )
        assertEquals(at(2026, 12, 16, 4, 0), plans[2].cutoff)
    }

    @Test
    fun timesPerDayOrdersDosesByTaskDayPosition() {
        val task = task(
            schedule = Schedule(
                ScheduleKind.TIMES_PER_DAY,
                startDate = d(2026, 12, 1),
                doseTimes = listOf(LocalTime.of(1, 0), LocalTime.of(23, 0)),
            ),
            stages = listOf(Stage(StageStyle.UNLOCK, 0, 5)),
        )

        val plans = Planner.plan(task, d(2026, 12, 15), dayStart, zone)

        assertEquals(2, plans.size)
        assertEquals(0, plans[0].occurrenceIndex)
        assertEquals(listOf(at(2026, 12, 15, 23, 0)), plans[0].stageStarts)
        assertEquals(1, plans[1].occurrenceIndex)
        assertEquals(listOf(at(2026, 12, 16, 1, 0)), plans[1].stageStarts)
        assertEquals(at(2026, 12, 16, 1, 0), plans[0].cutoff)
    }

    @Test
    fun oneOffOccursOnlyOnStartDate() {
        val task = task(
            schedule = Schedule(ScheduleKind.ONE_OFF, startDate = d(2026, 12, 17)),
            stages = listOf(unlockAt(17 * 60)),
        )

        assertFalse(Planner.occursOn(task, d(2026, 12, 16)))
        assertTrue(Planner.occursOn(task, d(2026, 12, 17)))
        assertFalse(Planner.occursOn(task, d(2026, 12, 18)))
        assertTrue(Planner.plan(task, d(2026, 12, 16), dayStart, zone).isEmpty())
        assertTrue(Planner.plan(task, d(2026, 12, 18), dayStart, zone).isEmpty())

        val plans = Planner.plan(task, d(2026, 12, 17), dayStart, zone)
        assertEquals(1, plans.size)
        assertEquals(listOf(at(2026, 12, 17, 17, 0)), plans[0].stageStarts)
        assertEquals(at(2026, 12, 18, 4, 0), plans[0].cutoff)
    }

    @Test
    fun endDateIsInclusive() {
        val beforeEnd = task(
            schedule = Schedule(
                ScheduleKind.DAILY,
                startDate = d(2026, 12, 1),
                endDate = d(2026, 12, 14),
            ),
            stages = listOf(unlockAt(null)),
        )
        val onEnd = task(
            schedule = Schedule(
                ScheduleKind.DAILY,
                startDate = d(2026, 12, 1),
                endDate = d(2026, 12, 15),
            ),
            stages = listOf(unlockAt(null)),
        )

        assertTrue(Planner.plan(beforeEnd, d(2026, 12, 15), dayStart, zone).isEmpty())
        assertEquals(1, Planner.plan(onEnd, d(2026, 12, 15), dayStart, zone).size)
    }

    @Test
    fun pausedAndArchivedTasksHaveNoPlan() {
        val schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 1))
        val paused = task(schedule = schedule, stages = listOf(unlockAt(null)), state = TaskState.PAUSED)
        val archived = task(schedule = schedule, stages = listOf(unlockAt(null)), state = TaskState.ARCHIVED)

        assertTrue(Planner.plan(paused, d(2026, 12, 15), dayStart, zone).isEmpty())
        assertTrue(Planner.plan(archived, d(2026, 12, 15), dayStart, zone).isEmpty())
        assertFalse(Planner.occursOn(paused, d(2026, 12, 15)))
        assertFalse(Planner.occursOn(archived, d(2026, 12, 15)))
    }

    @Test
    fun dayBeforeStartDateHasNoPlan() {
        val task = task(
            schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 16)),
            stages = listOf(unlockAt(null)),
        )

        assertTrue(Planner.plan(task, d(2026, 12, 15), dayStart, zone).isEmpty())
        assertEquals(1, Planner.plan(task, d(2026, 12, 16), dayStart, zone).size)
    }

    @Test
    fun currentStageIndexFindsLastStageStarted() {
        val starts = listOf(
            at(2026, 12, 15, 4, 0),
            at(2026, 12, 15, 12, 0),
            at(2026, 12, 15, 14, 0),
        )

        assertEquals(-1, Planner.currentStageIndex(starts, at(2026, 12, 15, 3, 59)))
        assertEquals(0, Planner.currentStageIndex(starts, at(2026, 12, 15, 4, 0)))
        assertEquals(1, Planner.currentStageIndex(starts, at(2026, 12, 15, 12, 0)))
        assertEquals(1, Planner.currentStageIndex(starts, at(2026, 12, 15, 13, 59)))
        assertEquals(2, Planner.currentStageIndex(starts, at(2026, 12, 15, 14, 0)))
        assertEquals(2, Planner.currentStageIndex(starts, at(2026, 12, 15, 23, 0)))
        assertEquals(-1, Planner.currentStageIndex(emptyList(), at(2026, 12, 15, 12, 0)))
    }

    @Test
    fun dstGapStageStartMatchesJavaTimeForwardShift() {
        val midnight = LocalTime.of(0, 0)
        val task = task(
            schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 10, 1)),
            stages = listOf(unlockAt(2 * 60 + 30)),
        )

        val plans = Planner.plan(task, d(2026, 10, 4), midnight, zone)

        assertEquals(1, plans.size)
        val expected = LocalDateTime.of(2026, 10, 4, 2, 30).atZone(zone).toInstant()
        assertEquals(listOf(expected), plans[0].stageStarts)
        assertEquals(LocalDateTime.of(2026, 10, 5, 0, 0).atZone(zone).toInstant(), plans[0].cutoff)
    }

    @Test
    fun newDailyTaskWhosePopupTimeHasPassedStartsTomorrow() {
        val t = task(schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 15)), stages = listOf(unlockAt(9 * 60)))
        val now = at(2026, 12, 15, 10, 0)
        assertEquals(at(2026, 12, 16, 9, 0), Planner.firstReminderOfNewTask(t, now, dayStart, zone))
        assertTrue(Planner.newTaskActiveSince(t, now, dayStart, zone) >= at(2026, 12, 16, 4, 0).toEpochMilli())
    }

    @Test
    fun newDailyTaskLaterTodayStartsToday() {
        val t = task(schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 15)), stages = listOf(unlockAt(18 * 60)))
        val now = at(2026, 12, 15, 10, 0)
        assertEquals(at(2026, 12, 15, 18, 0), Planner.firstReminderOfNewTask(t, now, dayStart, zone))
    }

    @Test
    fun newTaskInQuietStageNowStillKeepsTodaysReminder() {
        val t = task(
            schedule = Schedule(ScheduleKind.DAILY, startDate = d(2026, 12, 15)),
            stages = listOf(Stage(StageStyle.QUIET, null), unlockAt(18 * 60)),
        )
        val now = at(2026, 12, 15, 10, 0)
        assertEquals(at(2026, 12, 15, 4, 0), Planner.firstReminderOfNewTask(t, now, dayStart, zone))
        assertEquals(now.toEpochMilli(), Planner.newTaskActiveSince(t, now, dayStart, zone))
    }
}
