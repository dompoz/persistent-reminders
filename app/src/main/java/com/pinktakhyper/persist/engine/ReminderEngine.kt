package com.pinktakhyper.persist.engine

import com.pinktakhyper.persist.data.EventEntity
import com.pinktakhyper.persist.data.EventType
import com.pinktakhyper.persist.data.PersistDatabase
import com.pinktakhyper.persist.data.ReminderEntity
import com.pinktakhyper.persist.data.Settings
import com.pinktakhyper.persist.data.encodeStarts
import com.pinktakhyper.persist.data.reminderState
import com.pinktakhyper.persist.data.starts
import com.pinktakhyper.persist.data.toDomain
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.ReminderState
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskDay
import com.pinktakhyper.persist.domain.TaskState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

/** [TASK_EDIT] is an edit of one task's own settings; [EDIT] is any other settings change. */
enum class Trigger {
    APP, ALARM, UNLOCK, INTERVAL, SCREEN_OFF, BOOT, ACTION, EDIT, TASK_EDIT, WATCHDOG;

    val isEdit: Boolean get() = this == EDIT || this == TASK_EDIT
}

/**
 * Single source of truth for reminder state. Every entry point calls [reconcile] (or an
 * action that ends in it). Serialised by a mutex so receivers, the service and the UI
 * cannot interleave.
 */
class ReminderEngine(
    private val db: PersistDatabase,
    private val settings: suspend () -> Settings,
    private val platform: Platform,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val mutex = Mutex()

    suspend fun reconcile(trigger: Trigger) = mutex.withLock { reconcileLocked(trigger) }

    suspend fun done(reminderId: Long) = act(reminderId) { r, now ->
        when (r.reminderState) {
            ReminderState.OPEN -> {
                save(r.copy(state = ReminderState.DONE.name, doneAt = now.toEpochMilli(), snoozedUntil = null), EventType.DONE, now)
            }
            ReminderState.MISSED -> {
                save(r.copy(state = ReminderState.DONE.name, doneAt = now.toEpochMilli(), doneLate = true), EventType.DONE_LATE, now)
            }
            else -> Unit
        }
        platform.cancel(r.id)
    }

    suspend fun later(reminderId: Long) = act(reminderId) { r, now ->
        if (r.reminderState != ReminderState.OPEN) return@act
        save(r.copy(laterHidden = true, lastPopAt = now.toEpochMilli()), EventType.LATER, now)
        platform.cancel(r.id)
    }

    suspend fun snooze(reminderId: Long, minutes: Int) = act(reminderId) { r, now ->
        if (r.reminderState != ReminderState.OPEN) return@act
        val until = minOf(now.plusSeconds(minutes * 60L).toEpochMilli(), r.cutoff)
        save(r.copy(snoozedUntil = until, laterHidden = false, dismissed = false), EventType.SNOOZED, now, detail = until)
    }

    suspend fun endSnooze(reminderId: Long) = act(reminderId) { r, now ->
        if (r.snoozedUntil == null) return@act
        // Ending the snooze now lets reconcile handle it like any expired snooze: one pop
        // (if unlocked and in a pop-up stage), after cutoff and stage changes are applied.
        db.reminders().update(r.copy(snoozedUntil = now.toEpochMilli()))
    }

    /** The notification's delete intent fired (swipe or clear-all). */
    suspend fun swiped(reminderId: Long) = act(reminderId) { r, now ->
        if (r.reminderState != ReminderState.OPEN) return@act
        val task = db.tasks().get(r.taskId)?.toDomain() ?: return@act
        if (task.nonSwipeable ?: cfg.defaultNonSwipeable) {
            // Android 14+ lets users swipe ongoing notifications; put it straight back, silently.
            notice(r, task, now)?.let { platform.show(it, pop = false) }
            return@act
        }
        save(r.copy(dismissed = true), EventType.SWIPED, now)
    }

    suspend fun skip(reminderId: Long) = act(reminderId) { r, now ->
        if (r.reminderState != ReminderState.OPEN) return@act
        save(r.copy(state = ReminderState.SKIPPED.name, snoozedUntil = null), EventType.SKIPPED, now)
        platform.cancel(r.id)
    }

    suspend fun undo(reminderId: Long) = act(reminderId) { r, now ->
        if (r.reminderState != ReminderState.DONE && r.reminderState != ReminderState.SKIPPED) return@act
        if (db.tasks().get(r.taskId)?.toDomain()?.state != TaskState.ACTIVE) return@act
        val back = if (now.toEpochMilli() >= r.cutoff) ReminderState.MISSED else ReminderState.OPEN
        save(
            r.copy(state = back.name, doneAt = null, doneLate = false, laterHidden = false, dismissed = false),
            EventType.UNDONE, now,
        )
    }

    private suspend fun act(reminderId: Long, block: suspend (ReminderEntity, Instant) -> Unit) = mutex.withLock {
        val r = db.reminders().get(reminderId) ?: return@withLock
        cfg = settings()
        block(r, platform.now())
        reconcileLocked(Trigger.ACTION)
    }

    private suspend fun reconcileLocked(trigger: Trigger) {
        val s = settings()
        cfg = s
        val zone = zone()
        val now = platform.now()
        val today = TaskDay.of(now, s.dayStart, zone)
        val taskEntities = db.tasks().all()
        val tasks = taskEntities.associate { it.id to (it.toDomain() to it.activeSince) }

        val days = sortedSetOf(today.minusDays(1), today)
        db.reminders().open().mapTo(days) { java.time.LocalDate.ofEpochDay(it.day) }
        for (day in days) materialise(trigger, tasks, day, s, zone, now)

        val unlocked = platform.isUnlocked()
        val visible = platform.visibleReminderIds()
        var watcherNeeded = false
        var activeUrgent = 0
        var nextWake: Instant? = TaskDay.startOf(today.plusDays(1), s.dayStart, zone)
        var nextTick: Instant? = null

        for (r0 in db.reminders().open()) {
            var r = r0
            val pair = tasks[r.taskId] ?: continue
            val task = pair.first
            if (task.state != TaskState.ACTIVE) {
                save(r.copy(state = ReminderState.SKIPPED.name, snoozedUntil = null), EventType.SKIPPED, now)
                platform.cancel(r.id)
                continue
            }
            if (now.toEpochMilli() >= r.cutoff) {
                save(r.copy(state = ReminderState.MISSED.name, snoozedUntil = null), EventType.MISSED, Instant.ofEpochMilli(r.cutoff))
                platform.cancel(r.id)
                continue
            }
            nextWake = earliest(nextWake, Instant.ofEpochMilli(r.cutoff))
            val starts = r.starts
            val idx = Planner.currentStageIndex(starts, now)
            starts.filter { it.isAfter(now) }.minOrNull()?.let { nextWake = earliest(nextWake, it) }
            if (idx < 0) {
                // An edit can move a started reminder back to Upcoming; take its notification down.
                if (r.id in visible) platform.cancel(r.id)
                continue
            }
            val stage = task.stages.getOrNull(idx) ?: continue

            var pop = false
            if (r.snoozedUntil != null && now.toEpochMilli() >= r.snoozedUntil!!) {
                r = r.copy(snoozedUntil = null)
                save(r, EventType.SNOOZE_ENDED, now)
                if (stage.style != StageStyle.QUIET && unlocked) pop = true
            }
            r.snoozedUntil?.let { nextWake = earliest(nextWake, Instant.ofEpochMilli(it)) }
            val snoozed = r.snoozedUntil != null

            if (idx > r.announcedStage) {
                r = r.copy(announcedStage = idx, laterHidden = false, dismissed = false)
                save(r, EventType.STAGE_STARTED, starts[idx], detail = idx.toLong())
                if (stage.style != StageStyle.QUIET && unlocked && !snoozed) pop = true
            }

            val urgent = stage.style != StageStyle.QUIET
            if (urgent && !snoozed) {
                when (trigger) {
                    // With a screen lock, BOOT_COMPLETED is delivered only once the user first
                    // unlocks (direct boot), and the watcher that would see that unlock is not
                    // running yet, so boot while unlocked counts as the unlock.
                    Trigger.UNLOCK, Trigger.BOOT -> if (unlocked) pop = true
                    else -> Unit
                }
                if (stage.style == StageStyle.UNLOCK_INTERVAL && unlocked) {
                    val due = Instant.ofEpochMilli(r.lastPopAt ?: 0L).plusSeconds(stage.intervalMinutes * 60L)
                    if (!due.isAfter(now)) pop = true
                }
            }

            if (trigger.isEdit && pop) {
                // Spec R6: editing never pops; repeats count from the edit.
                pop = false
                r = r.copy(lastPopAt = now.toEpochMilli())
                db.reminders().update(r)
            }

            if (pop) {
                r = r.copy(laterHidden = false, dismissed = false, lastPopAt = now.toEpochMilli())
                db.reminders().update(r)
                recordPop(r.id, idx, now)
                notice(r, task, now)?.let { platform.show(it, pop = true) }
            } else if (!r.laterHidden && !r.dismissed) {
                val n = notice(r, task, now)
                if (n != null && (r.id !in visible || trigger != Trigger.INTERVAL)) platform.show(n, pop = false)
            }

            if (urgent) {
                watcherNeeded = true
                activeUrgent++
                if (stage.style == StageStyle.UNLOCK_INTERVAL && !snoozed && unlocked) {
                    val due = Instant.ofEpochMilli(r.lastPopAt ?: now.toEpochMilli()).plusSeconds(stage.intervalMinutes * 60L)
                    nextTick = earliest(nextTick, due)
                }
            }
        }

        if (s.autoArchiveFinished) {
            val openTaskIds = db.reminders().open().mapTo(HashSet()) { it.taskId }
            for (entity in taskEntities) {
                val pair = tasks[entity.id] ?: continue
                val task = pair.first
                if (task.state != TaskState.ACTIVE || entity.id in openTaskIds) continue
                val schedule = task.schedule
                val finalDay = when (schedule.kind) {
                    ScheduleKind.ONE_OFF -> schedule.endDate?.takeIf { it.isBefore(schedule.startDate) } ?: schedule.startDate
                    else -> schedule.endDate ?: continue
                }
                if (!today.isAfter(finalDay)) continue
                // A restored task has activeSince = now, at or after the end, so it is not archived again.
                val endedAt = TaskDay.startOf(finalDay.plusDays(1), s.dayStart, zone).toEpochMilli()
                if (pair.second >= endedAt) continue
                db.tasks().update(entity.copy(state = TaskState.ARCHIVED.name))
            }
        }

        val wake = nextWake
        platform.scheduleWake(if (wake != null && !wake.isAfter(now)) now.plusSeconds(60) else wake)
        platform.setWatchdog(watcherNeeded)
        platform.setWatcher(watcherNeeded, activeUrgent, nextTick)
    }

    private suspend fun materialise(
        trigger: Trigger,
        tasks: Map<Long, Pair<Task, Long>>,
        day: java.time.LocalDate,
        s: Settings,
        zone: ZoneId,
        now: Instant,
    ) {
        val existing = db.reminders().fromDay(day.toEpochDay()).filter { it.day == day.toEpochDay() }
        val byKey = existing.associateBy { it.taskId to it.occurrenceIndex }
        val plannedKeys = HashSet<Pair<Long, Int>>()
        for ((task, activeSince) in tasks.values) {
            val doseKeys = occurrenceKeys(task, s)
            for (p in Planner.plan(task, day, s.dayStart, zone)) {
                if (p.stageStarts.isEmpty()) continue
                val occurrenceKey = doseKeys.getOrElse(p.occurrenceIndex) { p.occurrenceIndex }
                val key = task.id to occurrenceKey
                plannedKeys += key
                val current = byKey[key]
                if (current == null) {
                    if (p.cutoff.toEpochMilli() <= activeSince) continue
                    // Spec R6: a schedule edit only adds occurrences that are still Upcoming. (A new
                    // task has no reminders yet, so it still gets its current occurrence, T4a.)
                    val alreadyStarted = !p.stageStarts.first().isAfter(now)
                    if (trigger.isEdit && alreadyStarted && existing.any { it.taskId == task.id }) continue
                    db.reminders().insert(
                        ReminderEntity(
                            taskId = task.id,
                            day = day.toEpochDay(),
                            occurrenceIndex = occurrenceKey,
                            stageStarts = encodeStarts(p.stageStarts),
                            cutoff = p.cutoff.toEpochMilli(),
                            state = ReminderState.OPEN.name,
                        ),
                    )
                } else if (current.reminderState == ReminderState.DONE && trigger == Trigger.TASK_EDIT &&
                    encodeStarts(p.stageStarts) != current.stageStarts &&
                    p.cutoff.toEpochMilli() > now.toEpochMilli() &&
                    reopensOnEdit(task, p.stageStarts, now)
                ) {
                    // The user finished this reminder and then moved the task's pop-up to a later time
                    // today: it is due again then (a pop-up at that time, never at the edit).
                    val reopened = current.copy(
                        state = ReminderState.OPEN.name,
                        doneAt = null,
                        doneLate = false,
                        snoozedUntil = null,
                        dismissed = false,
                        laterHidden = false,
                        announcedStage = -1,
                        lastPopAt = null,
                        stageStarts = encodeStarts(p.stageStarts),
                        cutoff = p.cutoff.toEpochMilli(),
                    )
                    save(reopened, EventType.REOPENED, now)
                } else if (current.reminderState == ReminderState.OPEN) {
                    val started = !day.isAfter(TaskDay.of(now, s.dayStart, zone)) &&
                        current.starts.firstOrNull()?.let { !it.isAfter(now) } == true
                    // A dose that has started keeps its dose time when the dose list is edited.
                    // Clock-time plans follow the edit (plan or day-start change) at once (R6, R7).
                    val keepStart = started && task.schedule.kind == ScheduleKind.TIMES_PER_DAY
                    val planned = if (keepStart) listOf(current.starts.first()) + p.stageStarts.drop(1) else p.stageStarts
                    val encoded = encodeStarts(planned)
                    if (encoded != current.stageStarts || p.cutoff.toEpochMilli() != current.cutoff) {
                        val idx = Planner.currentStageIndex(planned, now)
                        db.reminders().update(
                            current.copy(
                                stageStarts = encoded,
                                cutoff = p.cutoff.toEpochMilli(),
                                announcedStage = minOf(current.announcedStage, idx),
                            ),
                        )
                    }
                }
            }
        }
        // Schedule edits: drop open reminders the plan no longer produces, if they have not started.
        for (r in existing) {
            if ((r.taskId to r.occurrenceIndex) in plannedKeys) continue
            if (r.reminderState != ReminderState.OPEN) continue
            val task = tasks[r.taskId]?.first
            if (task != null && task.state != TaskState.ACTIVE) continue
            val first = r.starts.firstOrNull() ?: continue
            if (first.isAfter(now)) {
                platform.cancel(r.id)
                db.reminders().delete(r)
            }
        }
    }

    /** True when no pop-up stage is running yet in the new plan but one starts later. */
    private fun reopensOnEdit(task: Task, starts: List<Instant>, now: Instant): Boolean {
        val idx = Planner.currentStageIndex(starts, now)
        val popping = idx >= 0 && task.stages.getOrNull(idx)?.style != StageStyle.QUIET
        val laterPop = task.stages.indices.any { task.stages[it].style != StageStyle.QUIET && starts.getOrNull(it)?.isAfter(now) == true }
        return !popping && laterPop
    }

    /**
     * Stored occurrence key per planned occurrence: the dose's minute of the day for
     * several-times-a-day tasks (so editing the dose list never re-targets a dose that was
     * already taken), 0 for single-occurrence schedules.
     */
    private fun occurrenceKeys(task: Task, s: Settings): List<Int> =
        if (task.schedule.kind == ScheduleKind.TIMES_PER_DAY) {
            task.schedule.doseTimes
                .map { it.hour * 60 + it.minute }
                .sortedBy { TaskDay.minutesFromDayStart(it, s.dayStart) }
        } else {
            listOf(0)
        }

    private fun notice(r: ReminderEntity, task: Task, now: Instant): ReminderNotice? {
        val starts = r.starts
        val idx = Planner.currentStageIndex(starts, now)
        if (idx < 0) return null
        val stage = task.stages.getOrNull(idx) ?: return null
        val zone = zone()
        val snoozeMinutes = cfg.snoozeMinutes
        val text = r.snoozedUntil?.let { "Snoozed until ${Labels.time(Instant.ofEpochMilli(it), zone)}" }
            ?: Labels.stageLine(stage, starts[idx], zone)
        return ReminderNotice(
            reminderId = r.id,
            taskName = task.name,
            text = text,
            style = stage.style,
            showLater = task.showLater ?: cfg.defaultShowLater,
            snoozeLabel = if (stage.style != StageStyle.QUIET && r.snoozedUntil == null) Labels.snoozeAction(snoozeMinutes) else null,
            nonSwipeable = task.nonSwipeable ?: cfg.defaultNonSwipeable,
        )
    }

    /** Settings used for notification labels and defaults; refreshed on every reconcile. */
    @Volatile
    private var cfg: Settings = Settings()

    private suspend fun recordPop(reminderId: Long, stageIndex: Int, now: Instant) {
        val last = db.events().last(reminderId)
        if (last != null && last.type == EventType.POPPED.name && last.detail == stageIndex.toLong()) {
            db.events().update(last.copy(count = last.count + 1, at = now.toEpochMilli()))
        } else {
            db.events().insert(EventEntity(reminderId = reminderId, at = now.toEpochMilli(), type = EventType.POPPED.name, detail = stageIndex.toLong()))
        }
    }

    private suspend fun save(r: ReminderEntity, type: EventType, at: Instant, detail: Long? = null) {
        db.reminders().update(r)
        db.events().insert(EventEntity(reminderId = r.id, at = at.toEpochMilli(), type = type.name, detail = detail))
    }

    private fun earliest(a: Instant?, b: Instant): Instant = if (a == null || b.isBefore(a)) b else a
}
