package com.pinktakhyper.persist.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class StageStyle { QUIET, UNLOCK, UNLOCK_INTERVAL }

/**
 * For DAILY / EVERY_N_DAYS / ONE_OFF schedules [startMinutes] is a clock time in
 * minutes after midnight (0..1439), or null meaning "day start" (allowed on the
 * first stage only). For TIMES_PER_DAY it is an offset in minutes after each dose
 * time (>= 0), never null.
 */
data class Stage(
    val style: StageStyle,
    val startMinutes: Int?,
    val intervalMinutes: Int = 5,
)

enum class ScheduleKind { DAILY, EVERY_N_DAYS, EVERY_N_WEEKS, DAYS_OF_WEEK, TIMES_PER_DAY, ONE_OFF }

/**
 * [startDate] is the first task day the task can occur on (for ONE_OFF, the only
 * day). [everyNDays] is used only by EVERY_N_DAYS. [everyNWeeks] only by
 * EVERY_N_WEEKS (same weekday as [startDate], every N weeks). [weekdays] only by
 * DAYS_OF_WEEK. [doseTimes] only by TIMES_PER_DAY. [endDate] is the last task day
 * it can occur on, inclusive.
 */
data class Schedule(
    val kind: ScheduleKind,
    val startDate: LocalDate,
    val everyNDays: Int = 1,
    val everyNWeeks: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val doseTimes: List<LocalTime> = emptyList(),
    val endDate: LocalDate? = null,
)

enum class TaskState { ACTIVE, PAUSED, ARCHIVED }

data class Task(
    val id: Long,
    val name: String,
    val notes: String,
    val schedule: Schedule,
    val stages: List<Stage>,
    /** null follows the global default from Settings. */
    val showLater: Boolean?,
    /** null follows the global default from Settings. */
    val nonSwipeable: Boolean?,
    val state: TaskState,
)

/** One planned occurrence of a task on a task day, before it is stored. */
data class PlannedReminder(
    val taskId: Long,
    val day: LocalDate,
    val occurrenceIndex: Int,
    /** Absolute start of each stage, same order and size as the task's stages. */
    val stageStarts: List<Instant>,
    /** When the reminder becomes Missed if not done. */
    val cutoff: Instant,
) {
    val scheduledAt: Instant get() = stageStarts.first()
}

/** Persisted lifecycle; display status is derived with [displayStatus]. */
enum class ReminderState { OPEN, DONE, SKIPPED, MISSED }

enum class DisplayStatus { UPCOMING, ACTIVE, SNOOZED, DISMISSED, DONE, SKIPPED, MISSED }
