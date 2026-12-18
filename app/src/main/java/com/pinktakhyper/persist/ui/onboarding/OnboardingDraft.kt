package com.pinktakhyper.persist.ui.onboarding

import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.TaskDay
import com.pinktakhyper.persist.ui.editor.EditorState
import com.pinktakhyper.persist.ui.editor.EditorValidation
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class OnboardingStep { WELCOME, NAME, WHEN, STAGES, REVIEW }

enum class Repeat { DAILY, ONCE }

/** An escalation stage, [afterMinutes] after the first reminder time. */
data class Escalation(
    val afterMinutes: Int,
    val style: StageStyle = StageStyle.UNLOCK,
    val intervalMinutes: Int = 5,
)

data class OnboardingDraft(
    val name: String = "",
    val repeat: Repeat = Repeat.DAILY,
    val date: LocalDate,
    val time: LocalTime = LocalTime.of(9, 0),
    val firstStyle: StageStyle = StageStyle.QUIET,
    val escalations: List<Escalation> = emptyList(),
) {
    fun stages(): List<Stage> {
        val first = time.hour * 60 + time.minute
        return listOf(Stage(firstStyle, first)) + escalations.map { e ->
            Stage(e.style, Math.floorMod(first + e.afterMinutes, MINUTES_PER_DAY), e.intervalMinutes)
        }
    }

    fun toEditorState(): EditorState = EditorState(
        name = name,
        kind = if (repeat == Repeat.DAILY) ScheduleKind.DAILY else ScheduleKind.ONE_OFF,
        startDate = date,
        stages = stages(),
        showLater = null,
        nonSwipeable = null,
    )

    fun canAddEscalation(dayStart: LocalTime): Boolean {
        if (escalations.size >= MAX_ESCALATIONS) return false
        val previous = escalations.lastOrNull()?.afterMinutes
        return AFTER_CHOICES.any { after -> (previous == null || after > previous) && fits(after, dayStart) }
    }

    fun withEscalationAdded(dayStart: LocalTime): OnboardingDraft {
        if (!canAddEscalation(dayStart)) return this
        val first = escalations.isEmpty()
        val previous = escalations.lastOrNull()?.afterMinutes
        val fitting = AFTER_CHOICES.filter { after -> (previous == null || after > previous) && fits(after, dayStart) }
        val after = when {
            first && 60 in fitting -> 60
            first -> fitting.last()
            else -> fitting.first()
        }
        val style = if (first) StageStyle.UNLOCK else StageStyle.UNLOCK_INTERVAL
        return copy(escalations = escalations + Escalation(afterMinutes = after, style = style))
    }

    fun withEscalationRemoved(index: Int): OnboardingDraft =
        if (index !in escalations.indices) this
        else copy(escalations = escalations.filterIndexed { i, _ -> i != index })

    fun withEscalation(index: Int, escalation: Escalation): OnboardingDraft =
        if (index !in escalations.indices) this
        else copy(escalations = escalations.mapIndexed { i, old -> if (i == index) escalation else old })

    private fun fits(afterMinutes: Int, dayStart: LocalTime): Boolean =
        minutesIntoDay(time, dayStart) + afterMinutes <= MINUTES_PER_DAY - 1

    companion object {
        const val MAX_ESCALATIONS = 2
        val AFTER_CHOICES = listOf(15, 30, 60, 120, 180)
        private const val MINUTES_PER_DAY = 1440
    }
}

private fun minutesIntoDay(t: LocalTime, dayStart: LocalTime): Int {
    val tMinutes = t.hour * 60 + t.minute
    val startMinutes = dayStart.hour * 60 + dayStart.minute
    return Math.floorMod(tMinutes - startMinutes, 1440)
}

object OnboardingValidation {
    private val HH_MM = DateTimeFormatter.ofPattern("HH:mm")

    fun nameError(d: OnboardingDraft): String? = when {
        d.name.isBlank() -> "Give it a name"
        d.name.trim().length > EditorValidation.MAX_NAME -> "Keep the name under ${EditorValidation.MAX_NAME} characters"
        else -> null
    }

    fun whenError(d: OnboardingDraft, now: Instant, dayStart: LocalTime, zone: ZoneId): String? {
        if (d.repeat != Repeat.ONCE) return null
        val today = TaskDay.of(now, dayStart, zone)
        if (d.date.isBefore(today)) return "Pick today or a later day"
        val first = TaskDay.clockOn(d.date, d.time.hour * 60 + d.time.minute, dayStart, zone)
        if (!first.isAfter(now)) return "That time has passed. Pick a later time or another day."
        return null
    }

    fun escalationErrors(d: OnboardingDraft, dayStart: LocalTime): Map<Int, String> {
        val errors = mutableMapOf<Int, String>()
        d.escalations.forEachIndexed { i, e ->
            val message = when {
                e.afterMinutes <= 0 || (i > 0 && e.afterMinutes <= d.escalations[i - 1].afterMinutes) ->
                    "Must start after the stage before it"
                minutesIntoDay(d.time, dayStart) + e.afterMinutes > 1439 ->
                    "Runs past the end of the day (your day starts at ${dayStart.format(HH_MM)})"
                e.style == StageStyle.UNLOCK_INTERVAL && e.intervalMinutes !in 1..120 ->
                    "Repeat every 1 to 120 minutes"
                else -> null
            }
            if (message != null) errors[i] = message
        }
        return errors
    }

    fun stagesError(d: OnboardingDraft, dayStart: LocalTime): String? {
        if (d.escalations.isEmpty()) return "Add a stage to continue"
        val escalationErrors = escalationErrors(d, dayStart)
        d.escalations.indices.forEach { i -> escalationErrors[i]?.let { return it } }
        val checked = EditorValidation.validate(d.toEditorState(), dayStart, d.date, isNew = true)
        return if (checked.stages.isNotEmpty() || checked.plan != null) "Check the stage times" else null
    }
}
