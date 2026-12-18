package com.pinktakhyper.persist.ui.onboarding

import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class OnboardingDraftTest {
    private val zone = ZoneId.of("Australia/Sydney")
    private val dayStart = LocalTime.of(4, 0)
    private val date = LocalDate.of(2026, 12, 15)

    private fun at(h: Int, m: Int) = LocalDateTime.of(2026, 12, 15, h, m).atZone(zone).toInstant()

    private fun draft(
        name: String = "x",
        repeat: Repeat = Repeat.DAILY,
        date: LocalDate = this.date,
        time: LocalTime = LocalTime.of(9, 0),
        firstStyle: StageStyle = StageStyle.QUIET,
        escalations: List<Escalation> = emptyList(),
    ) = OnboardingDraft(name, repeat, date, time, firstStyle, escalations)

    @Test
    fun stagesConvertClockTimes() {
        val d = draft(
            time = LocalTime.of(9, 0),
            escalations = listOf(Escalation(15), Escalation(60, StageStyle.UNLOCK_INTERVAL, 10)),
        )
        assertEquals(
            listOf(
                Stage(StageStyle.QUIET, 9 * 60),
                Stage(StageStyle.UNLOCK, 9 * 60 + 15),
                Stage(StageStyle.UNLOCK_INTERVAL, 10 * 60, 10),
            ),
            d.stages(),
        )
    }

    @Test
    fun stagesWrapPastMidnight() {
        val d = draft(
            time = LocalTime.of(22, 0),
            firstStyle = StageStyle.UNLOCK,
            escalations = listOf(Escalation(120), Escalation(180, StageStyle.UNLOCK_INTERVAL, 5)),
        )
        assertEquals(
            listOf(
                Stage(StageStyle.UNLOCK, 22 * 60),
                Stage(StageStyle.UNLOCK, 0),
                Stage(StageStyle.UNLOCK_INTERVAL, 60),
            ),
            d.stages(),
        )
    }

    @Test
    fun toEditorStateMapsRepeatToKind() {
        val daily = draft(repeat = Repeat.DAILY, escalations = listOf(Escalation(30))).toEditorState()
        assertEquals(ScheduleKind.DAILY, daily.kind)
        assertEquals(date, daily.startDate)
        assertEquals("x", daily.name)
        assertEquals(listOf(Stage(StageStyle.QUIET, 540), Stage(StageStyle.UNLOCK, 570)), daily.stages)
        assertNull(daily.showLater)
        assertNull(daily.nonSwipeable)

        val once = draft(repeat = Repeat.ONCE, time = LocalTime.of(14, 30)).toEditorState()
        assertEquals(ScheduleKind.ONE_OFF, once.kind)
        assertEquals(date, once.startDate)
        assertEquals(listOf(Stage(StageStyle.QUIET, 14 * 60 + 30)), once.stages)
    }

    @Test
    fun addEscalationPicksSixtyThenNextLargerChoice() {
        val start = draft(time = LocalTime.of(9, 0))
        val one = start.withEscalationAdded(dayStart)
        assertEquals(listOf(Escalation(60, StageStyle.UNLOCK, 5)), one.escalations)

        val two = one.withEscalationAdded(dayStart)
        assertEquals(
            listOf(Escalation(60, StageStyle.UNLOCK, 5), Escalation(120, StageStyle.UNLOCK_INTERVAL, 5)),
            two.escalations,
        )

        assertFalse(two.canAddEscalation(dayStart))
        assertEquals(two, two.withEscalationAdded(dayStart))
    }

    @Test
    fun addEscalationNearEndOfDayPicksLargestFittingChoice() {
        val d = draft(time = LocalTime.of(3, 0))
        assertTrue(d.canAddEscalation(dayStart))
        val one = d.withEscalationAdded(dayStart)
        assertEquals(listOf(Escalation(30, StageStyle.UNLOCK, 5)), one.escalations)
        assertFalse(one.canAddEscalation(dayStart))
        assertEquals(one, one.withEscalationAdded(dayStart))
    }

    @Test
    fun addEscalationRefusedWhenNothingFits() {
        val d = draft(time = LocalTime.of(3, 50))
        assertFalse(d.canAddEscalation(dayStart))
        assertEquals(d, d.withEscalationAdded(dayStart))
    }

    @Test
    fun secondEscalationRefusedWhenNoLargerChoiceFits() {
        val d = draft(time = LocalTime.of(2, 0))
        val one = d.withEscalationAdded(dayStart)
        assertEquals(listOf(Escalation(60, StageStyle.UNLOCK, 5)), one.escalations)
        assertFalse(one.canAddEscalation(dayStart))
    }

    @Test
    fun escalationRemoveAndReplaceIgnoreOutOfRange() {
        val d = draft(escalations = listOf(Escalation(30), Escalation(60)))
        assertEquals(listOf(Escalation(60)), d.withEscalationRemoved(0).escalations)
        assertEquals(d, d.withEscalationRemoved(2))
        assertEquals(d, d.withEscalationRemoved(-1))

        val replaced = Escalation(90, StageStyle.UNLOCK_INTERVAL, 10)
        assertEquals(listOf(Escalation(30), replaced), d.withEscalation(1, replaced).escalations)
        assertEquals(d, d.withEscalation(2, replaced))
    }

    @Test
    fun escalationErrorsReportInIndexOrder() {
        val d = draft(
            time = LocalTime.of(9, 0),
            escalations = listOf(
                Escalation(60, StageStyle.UNLOCK_INTERVAL, 0),
                Escalation(60),
            ),
        )
        assertEquals(
            mapOf(
                0 to "Repeat every 1 to 120 minutes",
                1 to "Must start after the stage before it",
            ),
            OnboardingValidation.escalationErrors(d, dayStart),
        )
        assertEquals("Repeat every 1 to 120 minutes", OnboardingValidation.stagesError(d, dayStart))
    }

    @Test
    fun escalationErrorsForZeroAndOutOfOrderTimes() {
        val d = draft(
            time = LocalTime.of(9, 0),
            escalations = listOf(Escalation(0), Escalation(15)),
        )
        assertEquals(
            mapOf(0 to "Must start after the stage before it"),
            OnboardingValidation.escalationErrors(d, dayStart),
        )
        val decreasing = draft(
            time = LocalTime.of(9, 0),
            escalations = listOf(Escalation(60), Escalation(30)),
        )
        assertEquals(
            mapOf(1 to "Must start after the stage before it"),
            OnboardingValidation.escalationErrors(decreasing, dayStart),
        )
    }

    @Test
    fun escalationErrorsPastEndOfDayMessage() {
        val late = draft(time = LocalTime.of(23, 0), escalations = listOf(Escalation(400)))
        assertEquals(
            mapOf(0 to "Runs past the end of the day (your day starts at 04:00)"),
            OnboardingValidation.escalationErrors(late, dayStart),
        )
        val boundary = draft(time = LocalTime.of(3, 0), escalations = listOf(Escalation(59)))
        assertEquals(emptyMap<Int, String>(), OnboardingValidation.escalationErrors(boundary, dayStart))
        val over = draft(time = LocalTime.of(3, 0), escalations = listOf(Escalation(60)))
        assertEquals(
            mapOf(0 to "Runs past the end of the day (your day starts at 04:00)"),
            OnboardingValidation.escalationErrors(over, dayStart),
        )
    }

    @Test
    fun stagesErrorNeedsAtLeastOneStage() {
        assertEquals("Add a stage to continue", OnboardingValidation.stagesError(draft(), dayStart))
        assertNull(OnboardingValidation.stagesError(draft(escalations = listOf(Escalation(60))), dayStart))
    }

    @Test
    fun whenErrorForOneOffPastTimeOrDate() {
        val now = at(10, 0)
        val pastTime = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 15), time = LocalTime.of(9, 30))
        assertEquals(
            "That time has passed. Pick a later time or another day.",
            OnboardingValidation.whenError(pastTime, now, dayStart, zone),
        )
        val exactNow = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 15), time = LocalTime.of(10, 0))
        assertEquals(
            "That time has passed. Pick a later time or another day.",
            OnboardingValidation.whenError(exactNow, now, dayStart, zone),
        )
        val pastDate = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 14), time = LocalTime.of(18, 0))
        assertEquals("Pick today or a later day", OnboardingValidation.whenError(pastDate, now, dayStart, zone))
        val laterToday = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 15), time = LocalTime.of(10, 1))
        assertNull(OnboardingValidation.whenError(laterToday, now, dayStart, zone))
        val tomorrow = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 16), time = LocalTime.of(9, 0))
        assertNull(OnboardingValidation.whenError(tomorrow, now, dayStart, zone))
    }

    @Test
    fun whenErrorUsesTaskDayBoundary() {
        val now = at(3, 0)
        val sameTaskDay = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 14), time = LocalTime.of(3, 30))
        assertNull(OnboardingValidation.whenError(sameTaskDay, now, dayStart, zone))
        val earlierOnTaskDay = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 14), time = LocalTime.of(2, 0))
        assertEquals(
            "That time has passed. Pick a later time or another day.",
            OnboardingValidation.whenError(earlierOnTaskDay, now, dayStart, zone),
        )
        val twoDaysBack = draft(repeat = Repeat.ONCE, date = LocalDate.of(2026, 12, 13), time = LocalTime.of(18, 0))
        assertEquals("Pick today or a later day", OnboardingValidation.whenError(twoDaysBack, now, dayStart, zone))
    }

    @Test
    fun whenErrorIsNullForDaily() {
        val pastTime = draft(repeat = Repeat.DAILY, date = LocalDate.of(2026, 12, 15), time = LocalTime.of(9, 0))
        assertNull(OnboardingValidation.whenError(pastTime, at(10, 0), dayStart, zone))
        val pastDate = draft(repeat = Repeat.DAILY, date = LocalDate.of(2020, 1, 1))
        assertNull(OnboardingValidation.whenError(pastDate, at(10, 0), dayStart, zone))
    }

    @Test
    fun nameErrorMessages() {
        assertEquals("Give it a name", OnboardingValidation.nameError(draft(name = "")))
        assertEquals("Give it a name", OnboardingValidation.nameError(draft(name = "   ")))
        assertNull(OnboardingValidation.nameError(draft(name = "x")))
        assertNull(OnboardingValidation.nameError(draft(name = "a".repeat(80))))
        assertEquals("Keep the name under 80 characters", OnboardingValidation.nameError(draft(name = "a".repeat(81))))
        assertNull(OnboardingValidation.nameError(draft(name = "  " + "a".repeat(80) + "  ")))
    }
}
