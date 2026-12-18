package com.pinktakhyper.persist.ui.today

import com.pinktakhyper.persist.data.ReminderEntity
import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TodayModelTest {
    private val zone = ZoneId.of("Australia/Sydney")
    private fun at(h: Int, m: Int = 0) = LocalDate.of(2026, 12, 15).atTime(h, m).atZone(zone).toInstant()

    private fun task(id: Long, name: String, vararg stages: Stage) = Task(
        id, name, "", Schedule(ScheduleKind.DAILY, LocalDate.of(2026, 12, 1)), stages.toList(), false, false, TaskState.ACTIVE,
    )

    private fun reminder(id: Long, taskId: Long, vararg starts: Instant, snoozedUntil: Instant? = null) = ReminderEntity(
        id = id, taskId = taskId, day = LocalDate.of(2026, 12, 15).toEpochDay(), occurrenceIndex = 0,
        stageStarts = starts.joinToString(",") { it.toEpochMilli().toString() }, cutoff = at(23, 59).toEpochMilli(),
        state = "OPEN", snoozedUntil = snoozedUntil?.toEpochMilli(),
    )

    @Test
    fun `pop-up reminders lead over quiet ones, snoozed last, then by time`() {
        val tasks = listOf(
            task(1, "Meditate", Stage(StageStyle.QUIET, null)),
            task(2, "Lunch pill", Stage(StageStyle.UNLOCK, 720)),
            task(3, "Morning pill", Stage(StageStyle.UNLOCK, null)),
            task(4, "Snoozed pill", Stage(StageStyle.UNLOCK, null)),
            task(5, "Later", Stage(StageStyle.UNLOCK, 1080)),
        ).associateBy { it.id }
        val reminders = listOf(
            reminder(11, 1, at(4)),
            reminder(12, 2, at(12)),
            reminder(13, 3, at(4)),
            reminder(14, 4, at(4), snoozedUntil = at(14)),
            reminder(15, 5, at(18)),
        )
        val content = TodayModel.build(reminders, tasks, at(13), zone)
        assertEquals(listOf("Morning pill", "Lunch pill", "Meditate", "Snoozed pill"), content.active.map { it.taskName })
        assertEquals(listOf("Later"), content.upcoming.map { it.taskName })
    }
}
