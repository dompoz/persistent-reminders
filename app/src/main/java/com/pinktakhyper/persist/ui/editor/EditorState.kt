package com.pinktakhyper.persist.ui.editor

import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageError
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import com.pinktakhyper.persist.domain.Validation
import com.pinktakhyper.persist.domain.TaskDay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class EditorState(
    val id: Long = 0,
    val name: String = "",
    val notes: String = "",
    val kind: ScheduleKind = ScheduleKind.DAILY,
    val startDate: LocalDate = LocalDate.now(),
    val everyNDays: Int = 2,
    val everyNWeeks: Int = 2,
    val weekdays: Set<DayOfWeek> = setOf(LocalDate.now().dayOfWeek),
    val doseTimes: List<LocalTime> = listOf(LocalTime.of(10, 0), LocalTime.of(16, 0)),
    val endDate: LocalDate? = null,
    val stages: List<Stage> = listOf(Stage(StageStyle.UNLOCK, null)),
    /** null follows the global default in Settings. */
    val showLater: Boolean? = null,
    /** null follows the global default in Settings. */
    val nonSwipeable: Boolean? = null,
    val state: TaskState = TaskState.ACTIVE,
) {
    /**
     * A new one-off task for today whose first stage time has already passed starts a minute
     * from now instead of in the past; later stages that have also passed are dropped.
     * Returns this state with the plan moved, and whether it moved.
     */
    fun startedNow(now: Instant, dayStart: LocalTime, zone: ZoneId, isNew: Boolean): Pair<EditorState, Boolean> {
        if (!isNew || kind != ScheduleKind.ONE_OFF || stages.isEmpty()) return this to false
        if (startDate != TaskDay.of(now, dayStart, zone)) return this to false
        fun startOf(stage: Stage): Instant = stage.startMinutes?.let { TaskDay.clockOn(startDate, it, dayStart, zone) }
            ?: TaskDay.startOf(startDate, dayStart, zone)
        val first = stages.first()
        if (startOf(first).isAfter(now)) return this to false
        val target = now.plusSeconds(60)
        if (TaskDay.of(target, dayStart, zone) != startDate) return this to false
        val local = target.atZone(zone).toLocalTime()
        val moved = first.copy(startMinutes = local.hour * 60 + local.minute)
        val rest = stages.drop(1).filter { startOf(it).isAfter(target) }
        return copy(stages = listOf(moved) + rest) to true
    }

    fun toTask(): Task = Task(
        id = id,
        name = name.trim(),
        notes = notes.trim(),
        schedule = Schedule(
            kind = kind,
            startDate = startDate,
            everyNDays = if (kind == ScheduleKind.EVERY_N_DAYS) everyNDays else 1,
            everyNWeeks = if (kind == ScheduleKind.EVERY_N_WEEKS) everyNWeeks else 1,
            weekdays = if (kind == ScheduleKind.DAYS_OF_WEEK) weekdays else emptySet(),
            doseTimes = if (kind == ScheduleKind.TIMES_PER_DAY) doseTimes.sorted() else emptyList(),
            endDate = if (kind == ScheduleKind.ONE_OFF) null else endDate,
        ),
        stages = stages,
        showLater = showLater,
        nonSwipeable = nonSwipeable,
        state = state,
    )

    /** Switching between clock-time and offset schedules changes what stage starts mean. */
    fun withKind(newKind: ScheduleKind): EditorState {
        val wasOffset = kind == ScheduleKind.TIMES_PER_DAY
        val isOffset = newKind == ScheduleKind.TIMES_PER_DAY
        if (wasOffset == isOffset) return copy(kind = newKind)
        val converted = if (isOffset) {
            stages.mapIndexed { i, s -> s.copy(startMinutes = i * 60) }
        } else {
            stages.mapIndexed { i, s -> s.copy(startMinutes = if (i == 0) null else 720 + (i - 1) * 120) }
        }
        return copy(kind = newKind, stages = converted)
    }

    companion object {
        fun from(task: Task) = EditorState(
            id = task.id,
            name = task.name,
            notes = task.notes,
            kind = task.schedule.kind,
            startDate = task.schedule.startDate,
            everyNDays = if (task.schedule.kind == ScheduleKind.EVERY_N_DAYS) task.schedule.everyNDays else 2,
            everyNWeeks = if (task.schedule.kind == ScheduleKind.EVERY_N_WEEKS) task.schedule.everyNWeeks else 2,
            weekdays = task.schedule.weekdays.ifEmpty { setOf(task.schedule.startDate.dayOfWeek) },
            doseTimes = task.schedule.doseTimes.ifEmpty { listOf(LocalTime.of(10, 0), LocalTime.of(16, 0)) },
            endDate = task.schedule.endDate,
            stages = task.stages,
            showLater = task.showLater,
            nonSwipeable = task.nonSwipeable,
            state = task.state,
        )
    }
}

data class EditorErrors(
    val name: String? = null,
    val startDate: String? = null,
    val everyN: String? = null,
    val everyNWeeks: String? = null,
    val weekdays: String? = null,
    val endDate: String? = null,
    val doseTimes: String? = null,
    val stages: Map<Int, String> = emptyMap(),
    val plan: String? = null,
) {
    val any: Boolean
        get() = name != null || startDate != null || everyN != null || everyNWeeks != null || weekdays != null || endDate != null || doseTimes != null ||
            stages.isNotEmpty() || plan != null
}

object EditorValidation {
    const val MAX_NAME = 80
    const val MAX_STAGES = 5

    /** [originalDate] is the one-off date the task had when the editor opened (null for new tasks). */
    fun validate(s: EditorState, dayStart: LocalTime, today: LocalDate, isNew: Boolean, originalDate: LocalDate? = null): EditorErrors {
        val name = when {
            s.name.isBlank() -> "Give the task a name"
            s.name.trim().length > MAX_NAME -> "Keep the name under $MAX_NAME characters"
            else -> null
        }
        val everyN = if (s.kind == ScheduleKind.EVERY_N_DAYS && s.everyNDays !in 2..30) "Choose between 2 and 30 days" else null
        val everyNWeeks = if (s.kind == ScheduleKind.EVERY_N_WEEKS && s.everyNWeeks !in 1..52) "Choose between 1 and 52 weeks" else null
        val weekdays = if (s.kind == ScheduleKind.DAYS_OF_WEEK && s.weekdays.isEmpty()) "Pick at least one day" else null
        val keptOldDate = !isNew && originalDate != null && s.startDate == originalDate
        val startDate = if (s.kind == ScheduleKind.ONE_OFF && !keptOldDate && s.startDate.isBefore(today)) "Pick today or a later date" else null
        val endDate = if (s.kind != ScheduleKind.ONE_OFF && s.endDate != null && s.endDate.isBefore(s.startDate)) {
            "The end date is before the start date"
        } else null
        val doseTimes = if (s.kind == ScheduleKind.TIMES_PER_DAY) {
            when {
                s.doseTimes.size < 2 -> "Add at least 2 times (or use Daily)"
                s.doseTimes.size > 8 -> "Use at most 8 times"
                s.doseTimes.toSet().size != s.doseTimes.size -> "Two of the times are the same"
                else -> null
            }
        } else null
        val stageErrors = mutableMapOf<Int, String>()
        var plan: String? = null
        for (e in Validation.validateStages(s.kind, s.stages, dayStart)) {
            when (e) {
                is StageError.OutOfOrder -> stageErrors.putIfAbsent(
                    e.stageIndex,
                    "Stage ${e.stageIndex + 1} must start later than stage ${e.stageIndex}" +
                        if (s.kind == ScheduleKind.TIMES_PER_DAY) "" else " (the day runs from day start, so times after midnight count as late)",
                )
                is StageError.MissingStart -> stageErrors.putIfAbsent(e.stageIndex, "Stage ${e.stageIndex + 1} needs a start time")
                is StageError.BadInterval -> stageErrors.putIfAbsent(e.stageIndex, "Stage ${e.stageIndex + 1}: repeat every 1 to 120 minutes")
                is StageError.NegativeOffset -> stageErrors.putIfAbsent(e.stageIndex, "Stage ${e.stageIndex + 1} can't start before its time")
                StageError.NoStages -> plan = "Add at least one stage"
            }
        }
        if (s.stages.size > MAX_STAGES) plan = "Use at most $MAX_STAGES stages"
        return EditorErrors(name, startDate, everyN, everyNWeeks, weekdays, endDate, doseTimes, stageErrors, plan)
    }
}
