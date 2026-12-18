package com.pinktakhyper.persist.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class ValidationTest {
    private val dayStart: LocalTime = LocalTime.of(4, 0)

    private fun unlock(minutes: Int?, interval: Int = 5) =
        Stage(StageStyle.UNLOCK, minutes, interval)

    @Test
    fun orderedStagesWithNullFirstStartAreValid() {
        val stages = listOf(
            Stage(StageStyle.QUIET, null),
            unlock(720),
            Stage(StageStyle.UNLOCK_INTERVAL, 840, 5),
        )

        assertEquals(
            emptyList<StageError>(),
            Validation.validateStages(ScheduleKind.DAILY, stages, dayStart),
        )
    }

    @Test
    fun laterStageEarlierThanPreviousIsOutOfOrder() {
        val stages = listOf(unlock(840), unlock(720))

        assertEquals(
            listOf(StageError.OutOfOrder(1)),
            Validation.validateStages(ScheduleKind.DAILY, stages, dayStart),
        )
    }

    @Test
    fun clockTimesAreOrderedByTaskDayNotByClockValue() {
        val stages = listOf(unlock(1380), unlock(60))

        assertEquals(
            emptyList<StageError>(),
            Validation.validateStages(ScheduleKind.DAILY, stages, dayStart),
        )
    }

    @Test
    fun nullStartAfterFirstStageIsMissingStart() {
        val stages = listOf(unlock(720), Stage(StageStyle.QUIET, null))

        assertEquals(
            listOf(StageError.MissingStart(1)),
            Validation.validateStages(ScheduleKind.DAILY, stages, dayStart),
        )
    }

    @Test
    fun timesPerDayOffsetsAreValidated() {
        assertEquals(
            listOf(StageError.MissingStart(0)),
            Validation.validateStages(ScheduleKind.TIMES_PER_DAY, listOf(unlock(null)), dayStart),
        )
        assertEquals(
            listOf(StageError.NegativeOffset(0)),
            Validation.validateStages(ScheduleKind.TIMES_PER_DAY, listOf(unlock(-5)), dayStart),
        )
        assertEquals(
            listOf(StageError.OutOfOrder(1)),
            Validation.validateStages(ScheduleKind.TIMES_PER_DAY, listOf(unlock(0), unlock(0)), dayStart),
        )
    }

    @Test
    fun intervalsMustBeWithinOneToHundredTwentyOnRepeatStages() {
        fun repeat(interval: Int) = Stage(StageStyle.UNLOCK_INTERVAL, 720, interval)
        assertEquals(listOf(StageError.BadInterval(0)), Validation.validateStages(ScheduleKind.DAILY, listOf(repeat(0)), dayStart))
        assertEquals(listOf(StageError.BadInterval(0)), Validation.validateStages(ScheduleKind.DAILY, listOf(repeat(121)), dayStart))
        assertEquals(emptyList<StageError>(), Validation.validateStages(ScheduleKind.DAILY, listOf(repeat(1)), dayStart))
        assertEquals(emptyList<StageError>(), Validation.validateStages(ScheduleKind.DAILY, listOf(repeat(120)), dayStart))
    }

    @Test
    fun hiddenIntervalOnNonRepeatStagesIsIgnored() {
        assertEquals(emptyList<StageError>(), Validation.validateStages(ScheduleKind.DAILY, listOf(unlock(720, interval = 0)), dayStart))
        assertEquals(
            emptyList<StageError>(),
            Validation.validateStages(ScheduleKind.DAILY, listOf(Stage(StageStyle.QUIET, null, 500)), dayStart),
        )
    }

    @Test
    fun emptyStageListIsNoStages() {
        assertEquals(
            listOf(StageError.NoStages),
            Validation.validateStages(ScheduleKind.DAILY, emptyList(), dayStart),
        )
    }
}
