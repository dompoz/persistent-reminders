package com.pinktakhyper.persist.ui.editor

import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class EditorStateTest {
    private val zone = ZoneId.of("Australia/Sydney")
    private val dayStart = LocalTime.of(4, 0)
    private fun at(h: Int, m: Int) = LocalDateTime.of(2026, 12, 15, h, m).atZone(zone).toInstant()

    private fun oneOff(date: LocalDate = LocalDate.of(2026, 12, 15), vararg stages: Stage) =
        EditorState(name = "x", kind = ScheduleKind.ONE_OFF, startDate = date, stages = stages.toList())

    @Test
    fun pastOneOffStartMovesToNow() {
        val (state, moved) = oneOff(stages = arrayOf(Stage(StageStyle.UNLOCK, 9 * 60))).startedNow(at(10, 0), dayStart, zone, isNew = true)
        assertTrue(moved)
        assertEquals(10 * 60 + 1, state.stages.single().startMinutes)
    }

    @Test
    fun futureOneOffIsLeftAlone() {
        val (_, moved) = oneOff(stages = arrayOf(Stage(StageStyle.UNLOCK, 18 * 60))).startedNow(at(10, 0), dayStart, zone, isNew = true)
        assertFalse(moved)
    }

    @Test
    fun laterStagesThatAlsoPassedAreDropped() {
        val (state, moved) = oneOff(stages = arrayOf(Stage(StageStyle.QUIET, 8 * 60), Stage(StageStyle.UNLOCK, 9 * 60), Stage(StageStyle.UNLOCK_INTERVAL, 12 * 60)))
            .startedNow(at(10, 0), dayStart, zone, isNew = true)
        assertTrue(moved)
        assertEquals(listOf(10 * 60 + 1, 12 * 60), state.stages.map { it.startMinutes })
    }

    @Test
    fun editingAnExistingTaskIsNeverMoved() {
        val (_, moved) = oneOff(stages = arrayOf(Stage(StageStyle.UNLOCK, 9 * 60))).startedNow(at(10, 0), dayStart, zone, isNew = false)
        assertFalse(moved)
    }

    @Test
    fun recurringTasksAreNotMoved() {
        val state = EditorState(name = "x", kind = ScheduleKind.DAILY, startDate = LocalDate.of(2026, 12, 15), stages = listOf(Stage(StageStyle.UNLOCK, 9 * 60)))
        assertFalse(state.startedNow(at(10, 0), dayStart, zone, isNew = true).second)
    }
}
