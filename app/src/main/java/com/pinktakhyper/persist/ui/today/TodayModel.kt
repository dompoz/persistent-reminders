package com.pinktakhyper.persist.ui.today

import com.pinktakhyper.persist.data.ReminderEntity
import com.pinktakhyper.persist.data.reminderState
import com.pinktakhyper.persist.data.starts
import com.pinktakhyper.persist.domain.DisplayStatus
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.ReminderState
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.engine.Labels
import java.time.Instant
import java.time.ZoneId

data class ReminderItem(
    val id: Long,
    val taskId: Long,
    val taskName: String,
    val scheduledAt: Instant,
    val status: DisplayStatus,
    val statusText: String,
    /** Current stage (null before the first stage). */
    val stage: Stage?,
    val stageLine: String?,
    val canSnooze: Boolean,
    val showLater: Boolean,
)

data class TodayContent(
    val active: List<ReminderItem>,
    val upcoming: List<ReminderItem>,
    val finished: List<ReminderItem>,
) {
    val isEmpty: Boolean get() = active.isEmpty() && upcoming.isEmpty() && finished.isEmpty()
}

object TodayModel {
    fun displayStatus(r: ReminderEntity, now: Instant): DisplayStatus = when (r.reminderState) {
        ReminderState.DONE -> DisplayStatus.DONE
        ReminderState.SKIPPED -> DisplayStatus.SKIPPED
        ReminderState.MISSED -> DisplayStatus.MISSED
        ReminderState.OPEN -> when {
            Planner.currentStageIndex(r.starts, now) < 0 -> DisplayStatus.UPCOMING
            r.snoozedUntil != null && r.snoozedUntil > now.toEpochMilli() -> DisplayStatus.SNOOZED
            r.dismissed -> DisplayStatus.DISMISSED
            else -> DisplayStatus.ACTIVE
        }
    }

    fun statusText(r: ReminderEntity, status: DisplayStatus, zone: ZoneId, stage: Stage?): String = when (status) {
        DisplayStatus.UPCOMING -> "Upcoming"
        DisplayStatus.ACTIVE -> stage?.let { Labels.styleName(it.style) } ?: "Active"
        DisplayStatus.SNOOZED -> "Snoozed until ${Labels.time(Instant.ofEpochMilli(r.snoozedUntil!!), zone)}"
        DisplayStatus.DISMISSED -> "Dismissed, not done"
        DisplayStatus.DONE -> {
            val doneAt = Instant.ofEpochMilli(r.doneAt ?: 0)
            val at = Labels.time(doneAt, zone)
            if (r.doneLate) "Done late at $at, ${Labels.date(doneAt, zone)}" else "Done at $at"
        }
        DisplayStatus.SKIPPED -> "Skipped"
        DisplayStatus.MISSED -> "Missed"
    }

    fun build(
        reminders: List<ReminderEntity>,
        tasks: Map<Long, Task>,
        now: Instant,
        zone: ZoneId,
        defaultShowLater: Boolean = false,
    ): TodayContent {
        val items = reminders.mapNotNull { r ->
            val task = tasks[r.taskId] ?: return@mapNotNull null
            val starts = r.starts
            val idx = Planner.currentStageIndex(starts, now)
            val stage = task.stages.getOrNull(idx)
            val status = displayStatus(r, now)
            val open = r.reminderState == ReminderState.OPEN
            ReminderItem(
                id = r.id,
                taskId = task.id,
                taskName = task.name,
                scheduledAt = starts.firstOrNull() ?: Instant.EPOCH,
                status = status,
                statusText = statusText(r, status, zone, stage),
                stage = if (open) stage else null,
                stageLine = if (open && stage != null && idx >= 0) Labels.stageLine(stage, starts[idx], zone) else null,
                canSnooze = open && stage != null && stage.style != StageStyle.QUIET,
                showLater = task.showLater ?: defaultShowLater,
            )
        }.sortedWith(compareBy<ReminderItem> { it.scheduledAt }.thenBy { it.taskName.lowercase() })

        val active = items.filter {
            it.status == DisplayStatus.ACTIVE || it.status == DisplayStatus.SNOOZED || it.status == DisplayStatus.DISMISSED
        }.sortedWith(
            compareBy<ReminderItem> {
                when {
                    it.status == DisplayStatus.SNOOZED -> 2
                    it.stage?.style == StageStyle.QUIET -> 1
                    else -> 0
                }
            }
                .thenBy { it.scheduledAt }
                .thenBy { it.taskName.lowercase() },
        )
        val upcoming = items.filter { it.status == DisplayStatus.UPCOMING }
        val finished = items.filter {
            it.status == DisplayStatus.DONE || it.status == DisplayStatus.SKIPPED || it.status == DisplayStatus.MISSED
        }
        return TodayContent(active, upcoming, finished)
    }
}
