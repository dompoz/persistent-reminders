package com.pinktakhyper.persist.data

import com.pinktakhyper.persist.domain.ReminderState
import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

object StageCodec {
    fun encode(stages: List<Stage>): String =
        stages.joinToString(";") { "${it.style.name}:${it.startMinutes ?: ""}:${it.intervalMinutes}" }

    fun decode(raw: String): List<Stage> =
        if (raw.isBlank()) emptyList() else raw.split(";").map { part ->
            val (style, start, interval) = part.split(":")
            Stage(StageStyle.valueOf(style), start.toIntOrNull(), interval.toInt())
        }
}

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    name = name,
    notes = notes,
    schedule = Schedule(
        kind = ScheduleKind.valueOf(scheduleKind),
        startDate = LocalDate.ofEpochDay(startEpochDay),
        everyNDays = everyNDays,
        everyNWeeks = everyNWeeks,
        weekdays = weekdays.toWeekdays(),
        doseTimes = doseTimes.split(",").filter { it.isNotBlank() }.map { LocalTime.ofSecondOfDay(it.toLong() * 60) },
        endDate = endEpochDay?.let(LocalDate::ofEpochDay),
    ),
    stages = StageCodec.decode(stages),
    showLater = showLater.toPref(),
    nonSwipeable = nonSwipeable.toPref(),
    state = TaskState.valueOf(state),
)

fun Int.toWeekdays(): Set<DayOfWeek> =
    DayOfWeek.entries.filter { this and (1 shl (it.value - 1)) != 0 }.toSet()

fun Set<DayOfWeek>.toWeekdayMask(): Int = fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

fun Int.toPref(): Boolean? = when (this) {
    1 -> true
    2 -> false
    else -> null
}

fun Boolean?.toCode(): Int = when (this) {
    true -> 1
    false -> 2
    null -> 0
}

fun Task.toEntity(createdAt: Long, activeSince: Long): TaskEntity = TaskEntity(
    id = id,
    name = name,
    notes = notes,
    scheduleKind = schedule.kind.name,
    startEpochDay = schedule.startDate.toEpochDay(),
    everyNDays = schedule.everyNDays,
    everyNWeeks = schedule.everyNWeeks,
    weekdays = schedule.weekdays.toWeekdayMask(),
    doseTimes = schedule.doseTimes.joinToString(",") { (it.toSecondOfDay() / 60).toString() },
    endEpochDay = schedule.endDate?.toEpochDay(),
    stages = StageCodec.encode(stages),
    showLater = showLater.toCode(),
    nonSwipeable = nonSwipeable.toCode(),
    state = state.name,
    createdAt = createdAt,
    activeSince = activeSince,
)

val ReminderEntity.starts: List<Instant>
    get() = stageStarts.split(",").filter { it.isNotBlank() }.map { Instant.ofEpochMilli(it.toLong()) }

val ReminderEntity.reminderState: ReminderState get() = ReminderState.valueOf(state)

fun encodeStarts(starts: List<Instant>): String = starts.joinToString(",") { it.toEpochMilli().toString() }
