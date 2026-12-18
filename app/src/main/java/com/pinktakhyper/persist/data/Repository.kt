package com.pinktakhyper.persist.data

import androidx.room.withTransaction
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import com.pinktakhyper.persist.engine.ReminderEngine
import com.pinktakhyper.persist.engine.Trigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.pinktakhyper.persist.domain.Planner
import java.time.Instant
import java.time.ZoneId

data class TaskStateSnapshot(val id: Long, val state: TaskState, val activeSince: Long)

class Repository(
    private val db: PersistDatabase,
    private val engine: ReminderEngine,
    private val settings: suspend () -> Settings,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    val tasks: Flow<List<Task>> = db.tasks().observeAll().map { list -> list.map { it.toDomain() } }

    fun task(id: Long): Flow<Task?> = db.tasks().observe(id).map { it?.toDomain() }

    suspend fun loadTask(id: Long): Task? = db.tasks().get(id)?.toDomain()

    fun day(epochDay: Long): Flow<List<ReminderEntity>> = db.reminders().observeDay(epochDay)

    fun reminder(id: Long): Flow<ReminderEntity?> = db.reminders().observe(id)

    fun events(reminderId: Long): Flow<List<EventEntity>> = db.events().observeFor(reminderId)

    suspend fun save(task: Task): Long {
        val now = System.currentTimeMillis()
        val id = if (task.id == 0L) {
            val since = Planner.newTaskActiveSince(task, Instant.ofEpochMilli(now), settings().dayStart, zone())
            db.tasks().insert(task.toEntity(createdAt = now, activeSince = since))
        } else {
            val old = db.tasks().get(task.id) ?: return task.id
            db.tasks().update(task.toEntity(createdAt = old.createdAt, activeSince = old.activeSince))
            task.id
        }
        engine.reconcile(Trigger.TASK_EDIT)
        return id
    }

    suspend fun setState(taskId: Long, state: TaskState) {
        setStates(listOf(taskId), state)
    }

    suspend fun delete(taskId: Long) {
        deleteAll(listOf(taskId))
    }

    /** Sets every task in [ids] to [state] with one reconcile; returns their previous state for undo. */
    suspend fun setStates(ids: Collection<Long>, state: TaskState): List<TaskStateSnapshot> {
        val snapshots = db.withTransaction {
            val now = System.currentTimeMillis()
            ids.distinct().mapNotNull { id ->
                val old = db.tasks().get(id) ?: return@mapNotNull null
                val resumed = state == TaskState.ACTIVE && old.state != TaskState.ACTIVE.name
                db.tasks().update(
                    old.copy(
                        state = state.name,
                        activeSince = if (resumed) now else old.activeSince,
                    ),
                )
                TaskStateSnapshot(id, TaskState.valueOf(old.state), old.activeSince)
            }
        }
        if (snapshots.isNotEmpty()) engine.reconcile(Trigger.EDIT)
        return snapshots
    }

    /** Puts tasks back exactly as captured by [setStates] (state and activeSince), then reconciles once. */
    suspend fun restoreStates(snapshot: List<TaskStateSnapshot>) {
        db.withTransaction {
            for (s in snapshot) {
                val old = db.tasks().get(s.id) ?: continue
                db.tasks().update(old.copy(state = s.state.name, activeSince = s.activeSince))
            }
        }
        engine.reconcile(Trigger.EDIT)
    }

    /** Deletes every task in [ids] (and, by cascade, their history) with one reconcile. */
    suspend fun deleteAll(ids: Collection<Long>) {
        val olds = db.withTransaction {
            ids.distinct().mapNotNull { id ->
                val old = db.tasks().get(id) ?: return@mapNotNull null
                // Archive first so the engine removes any notifications of their reminders.
                db.tasks().update(old.copy(state = TaskState.ARCHIVED.name))
                old
            }
        }
        if (olds.isEmpty()) return
        engine.reconcile(Trigger.EDIT)
        db.withTransaction { olds.forEach { db.tasks().delete(it) } }
    }

    /** A copy of [taskId] as a new active task named "<name> (copy)". Returns the new id. */
    suspend fun duplicate(taskId: Long): Long? {
        val old = loadTask(taskId) ?: return null
        return save(old.copy(id = 0, name = "${old.name} (copy)".take(80), state = TaskState.ACTIVE))
    }

    suspend fun hasTasks(): Boolean = db.tasks().count() > 0
}
