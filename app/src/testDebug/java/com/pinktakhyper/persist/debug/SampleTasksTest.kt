package com.pinktakhyper.persist.debug

import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.StageStyle
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleTasksTest {
    private val tuesday = LocalDate.of(2026, 12, 15)
    private val tasks = SampleTasks.build(tuesday)

    private fun task(name: String) = tasks.single { it.name == name }

    @Test
    fun buildsNineTasksWithExactNames() {
        assertEquals(9, tasks.size)
        assertEquals(
            listOf(
                "Take Lexapro",
                "Take Finasteride",
                "Meditate",
                "Weigh myself",
                "Take antipyretics",
                "Take antibiotics",
                "Bring laptop to friend's house",
                "Ask about payment",
                "Buy t-shirt",
            ),
            tasks.map { it.name },
        )
        assertTrue(tasks.all { it.id == 0L && it.notes.isEmpty() })
    }

    @Test
    fun lexaproHasThreeStages() {
        val lexapro = task("Take Lexapro")
        assertEquals(
            listOf<Int?>(null, 720, 840),
            lexapro.stages.map { it.startMinutes },
        )
        assertEquals(
            listOf(StageStyle.QUIET, StageStyle.UNLOCK, StageStyle.UNLOCK_INTERVAL),
            lexapro.stages.map { it.style },
        )
        assertEquals(5, lexapro.stages[2].intervalMinutes)
    }

    @Test
    fun oneOffDatesOnTuesday() {
        assertEquals(LocalDate.of(2026, 12, 17), task("Bring laptop to friend's house").schedule.startDate)
        assertEquals(LocalDate.of(2026, 12, 18), task("Ask about payment").schedule.startDate)
        assertEquals(LocalDate.of(2026, 12, 20), task("Buy t-shirt").schedule.startDate)
        assertTrue(
            listOf("Bring laptop to friend's house", "Ask about payment", "Buy t-shirt")
                .all { task(it).schedule.kind == ScheduleKind.ONE_OFF },
        )
    }

    @Test
    fun antipyreticsHasThreeDoseTimes() {
        val antipyretics = task("Take antipyretics")
        assertEquals(
            listOf(LocalTime.of(10, 0), LocalTime.of(16, 0), LocalTime.of(22, 0)),
            antipyretics.schedule.doseTimes,
        )
        assertEquals(ScheduleKind.TIMES_PER_DAY, antipyretics.schedule.kind)
    }

    @Test
    fun thursdayTodayKeepsLaptopTaskOnSameDay() {
        val thursday = LocalDate.of(2026, 12, 17)
        val laptop = SampleTasks.build(thursday).single { it.name == "Bring laptop to friend's house" }
        assertEquals(thursday, laptop.schedule.startDate)
        assertEquals(false, laptop.showLater)
    }
}
