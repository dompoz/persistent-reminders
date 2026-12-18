package com.pinktakhyper.persist.domain

import java.time.LocalTime

sealed interface StageError {
    data class OutOfOrder(val stageIndex: Int) : StageError      // index of the stage that is not after the previous one
    data class MissingStart(val stageIndex: Int) : StageError    // null start on a stage other than index 0, or any null in TIMES_PER_DAY
    data class BadInterval(val stageIndex: Int) : StageError
    data class NegativeOffset(val stageIndex: Int) : StageError
    data object NoStages : StageError
}

object Validation {
    /** Empty list means valid. Report every error found, in stage order. */
    fun validateStages(kind: ScheduleKind, stages: List<Stage>, dayStart: LocalTime): List<StageError> {
        if (stages.isEmpty()) return listOf(StageError.NoStages)
        val timesPerDay = kind == ScheduleKind.TIMES_PER_DAY
        val errors = mutableListOf<StageError>()
        var previousPosition: Int? = null

        stages.forEachIndexed { index, stage ->
            val start = stage.startMinutes

            if (start == null && (timesPerDay || index != 0)) {
                errors += StageError.MissingStart(index)
            }
            if (timesPerDay && start != null && start < 0) {
                errors += StageError.NegativeOffset(index)
            }

            val position: Int? = when {
                start == null -> if (!timesPerDay && index == 0) 0 else null
                timesPerDay -> if (start < 0) null else start
                else -> TaskDay.minutesFromDayStart(start, dayStart)
            }
            if (position != null) {
                val previous = previousPosition
                if (previous != null && position <= previous) {
                    errors += StageError.OutOfOrder(index)
                }
                previousPosition = position
            }

            if (stage.style == StageStyle.UNLOCK_INTERVAL && stage.intervalMinutes !in 1..120) {
                errors += StageError.BadInterval(index)
            }
        }
        return errors
    }
}
