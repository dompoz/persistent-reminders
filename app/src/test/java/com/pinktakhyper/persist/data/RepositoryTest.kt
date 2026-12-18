package com.pinktakhyper.persist.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pinktakhyper.persist.domain.ReminderState
import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import com.pinktakhyper.persist.engine.Platform
import com.pinktakhyper.persist.engine.ReminderEngine
import com.pinktakhyper.persist.engine.ReminderNotice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RepositoryTest {

    private val zone: ZoneId = ZoneId.of("Australia/Sydney")
    private lateinit var db: PersistDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PersistDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val noAutoArchive = { Settings(autoArchiveFinished = false) }
        val platform = object : Platform {
            override fun now(): Instant = Instant.parse("2026-12-15T01:00:00Z")
            override fun isUnlocked(): Boolean = false
            override fun canScheduleExact(): Boolean = true
            override fun scheduleWake(at: Instant?) = Unit
            override fun setWatchdog(enabled: Boolean) = Unit
            override fun setWatcher(needed: Boolean, activeCount: Int, nextTickAt: Instant?) = Unit
            override fun visibleReminderIds(): Set<Long> = emptySet()
            override fun show(notice: ReminderNotice, pop: Boolean) = Unit
            override fun cancel(reminderId: Long) = Unit
        }
        val engine = ReminderEngine(db, noAutoArchive, platform, { zone })
        repo = Repository(db, engine, noAutoArchive, { zone })
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insert(name: String, state: TaskState, activeSince: Long): Long {
        val task = Task(
            id = 0,
            name = name,
            notes = "",
            schedule = Schedule(kind = ScheduleKind.ONE_OFF, startDate = LocalDate.of(2026, 12, 15)),
            stages = listOf(Stage(StageStyle.UNLOCK, 720)),
            showLater = false,
            nonSwipeable = false,
            state = state,
        )
        return db.tasks().insert(task.toEntity(createdAt = 0L, activeSince = activeSince))
    }

    @Test
    fun `setStates captures previous state and restoreStates puts it back`() = runTest {
        val a = insert("A", TaskState.ACTIVE, 100L)
        val b = insert("B", TaskState.PAUSED, 200L)

        val snapshot = repo.setStates(listOf(a, b, 9999L), TaskState.PAUSED)
        assertEquals(
            listOf(
                TaskStateSnapshot(a, TaskState.ACTIVE, 100L),
                TaskStateSnapshot(b, TaskState.PAUSED, 200L),
            ),
            snapshot,
        )
        assertEquals(TaskState.PAUSED.name, db.tasks().get(a)!!.state)
        assertEquals(TaskState.PAUSED.name, db.tasks().get(b)!!.state)

        val before = System.currentTimeMillis()
        val resumed = repo.setStates(listOf(a), TaskState.ACTIVE)
        assertEquals(listOf(TaskStateSnapshot(a, TaskState.PAUSED, 100L)), resumed)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(a)!!.state)
        assertTrue(db.tasks().get(a)!!.activeSince >= before)

        repo.restoreStates(snapshot)
        val aAfter = db.tasks().get(a)!!
        val bAfter = db.tasks().get(b)!!
        assertEquals(TaskState.ACTIVE.name, aAfter.state)
        assertEquals(100L, aAfter.activeSince)
        assertEquals(TaskState.PAUSED.name, bAfter.state)
        assertEquals(200L, bAfter.activeSince)
    }

    @Test
    fun `deleteAll removes tasks and their reminders and events`() = runTest {
        val a = insert("A", TaskState.ACTIVE, 0L)
        val b = insert("B", TaskState.ACTIVE, 0L)
        val c = insert("C", TaskState.ACTIVE, 0L)
        val reminderId = db.reminders().insert(
            ReminderEntity(
                taskId = a,
                day = LocalDate.of(2026, 12, 15).toEpochDay(),
                occurrenceIndex = 0,
                stageStarts = Instant.parse("2026-12-15T01:00:00Z").toEpochMilli().toString(),
                cutoff = Instant.parse("2026-12-15T17:00:00Z").toEpochMilli(),
                state = ReminderState.OPEN.name,
            ),
        )
        db.events().insert(EventEntity(reminderId = reminderId, at = 1L, type = EventType.DONE.name))

        repo.deleteAll(listOf(a, b, 9999L))

        assertEquals(listOf(c), db.tasks().all().map { it.id })
        assertNull(db.reminders().get(reminderId))
        assertTrue(db.events().observeFor(reminderId).first().isEmpty())
    }
}
