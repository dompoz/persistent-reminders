package com.pinktakhyper.persist.debug

import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.domain.TaskDay
import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.first

object SampleTasks {
    /** Adds the sample tasks that don't already exist (by exact name). Returns how many were added. */
    suspend fun load(app: PersistApp): Int {
        val existing = app.repository.tasks.first().map { it.name }.toMutableSet()
        var added = 0
        val today = TaskDay.of(java.time.Instant.now(), app.settings.current().dayStart, java.time.ZoneId.systemDefault())
        for (task in build(today)) {
            if (existing.add(task.name)) {
                app.repository.save(task)
                added++
            }
        }
        return added
    }

    fun build(today: LocalDate): List<Task> {
        val daily = Schedule(kind = ScheduleKind.DAILY, startDate = today)
        return listOf(
            Task(
                id = 0,
                name = "Take Lexapro",
                notes = "",
                schedule = daily,
                stages = listOf(
                    Stage(StageStyle.QUIET, null),
                    Stage(StageStyle.UNLOCK, 720),
                    Stage(StageStyle.UNLOCK_INTERVAL, 840, 5),
                ),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Take Finasteride",
                notes = "",
                schedule = daily,
                stages = listOf(
                    Stage(StageStyle.QUIET, null),
                    Stage(StageStyle.UNLOCK, 720),
                    Stage(StageStyle.UNLOCK_INTERVAL, 840, 5),
                ),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Meditate",
                notes = "",
                schedule = Schedule(kind = ScheduleKind.EVERY_N_DAYS, startDate = today, everyNDays = 2),
                stages = listOf(
                    Stage(StageStyle.QUIET, null),
                    Stage(StageStyle.UNLOCK, 900),
                ),
                showLater = true,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Weigh myself",
                notes = "",
                schedule = daily,
                stages = listOf(Stage(StageStyle.UNLOCK, null)),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Take antipyretics",
                notes = "",
                schedule = Schedule(
                    kind = ScheduleKind.TIMES_PER_DAY,
                    startDate = today,
                    doseTimes = listOf(
                        LocalTime.of(10, 0),
                        LocalTime.of(16, 0),
                        LocalTime.of(22, 0),
                    ),
                ),
                stages = listOf(Stage(StageStyle.UNLOCK_INTERVAL, 0, 5)),
                showLater = false,
                nonSwipeable = true,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Take antibiotics",
                notes = "",
                schedule = Schedule(
                    kind = ScheduleKind.TIMES_PER_DAY,
                    startDate = today,
                    doseTimes = listOf(
                        LocalTime.of(10, 0),
                        LocalTime.of(18, 0),
                    ),
                ),
                stages = listOf(Stage(StageStyle.UNLOCK_INTERVAL, 0, 5)),
                showLater = false,
                nonSwipeable = true,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Bring laptop to friend's house",
                notes = "",
                schedule = oneOff(today, DayOfWeek.THURSDAY),
                stages = listOf(Stage(StageStyle.UNLOCK, 1020)),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Ask about payment",
                notes = "",
                schedule = oneOff(today, DayOfWeek.FRIDAY),
                stages = listOf(Stage(StageStyle.QUIET, 1140)),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
            Task(
                id = 0,
                name = "Buy t-shirt",
                notes = "",
                schedule = oneOff(today, DayOfWeek.SUNDAY),
                stages = listOf(Stage(StageStyle.QUIET, null)),
                showLater = false,
                nonSwipeable = false,
                state = TaskState.ACTIVE,
            ),
        )
    }

    private fun oneOff(today: LocalDate, day: DayOfWeek): Schedule = Schedule(
        kind = ScheduleKind.ONE_OFF,
        startDate = today.with(TemporalAdjusters.nextOrSame(day)),
    )
}
