package com.pinktakhyper.persist.engine

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pinktakhyper.persist.data.EventType
import com.pinktakhyper.persist.data.PersistDatabase
import com.pinktakhyper.persist.data.ReminderEntity
import com.pinktakhyper.persist.data.Settings
import com.pinktakhyper.persist.data.reminderState
import com.pinktakhyper.persist.data.starts
import com.pinktakhyper.persist.data.toEntity
import com.pinktakhyper.persist.domain.ReminderState
import com.pinktakhyper.persist.domain.Schedule
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ReminderEngineTest {

    private val zone: ZoneId = ZoneId.of("Australia/Sydney")

    private lateinit var db: PersistDatabase
    private lateinit var fake: FakePlatform
    private var settings: Settings = Settings(dayStartMinutes = 240, snoozeMinutes = 60)
    private lateinit var engine: ReminderEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PersistDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fake = FakePlatform()
        settings = Settings(dayStartMinutes = 240, snoozeMinutes = 60)
        engine = ReminderEngine(db, { settings }, fake, { zone })
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()

    private fun lexapro(
        scheduleKind: ScheduleKind = ScheduleKind.DAILY,
        startDate: LocalDate = LocalDate.of(2026, 12, 1),
        doseTimes: List<LocalTime> = emptyList(),
        stages: List<Stage> = listOf(
            Stage(StageStyle.QUIET, null),
            Stage(StageStyle.UNLOCK, 720),
            Stage(StageStyle.UNLOCK_INTERVAL, 840, 5),
        ),
        showLater: Boolean? = false,
        nonSwipeable: Boolean? = false,
    ): Task = Task(
        id = 0,
        name = "Lexapro",
        notes = "",
        schedule = Schedule(
            kind = scheduleKind,
            startDate = startDate,
            doseTimes = doseTimes,
        ),
        stages = stages,
        showLater = showLater,
        nonSwipeable = nonSwipeable,
        state = TaskState.ACTIVE,
    )

    private suspend fun insertTask(task: Task, activeSince: Long = 0L): Long =
        db.tasks().insert(task.toEntity(createdAt = 0L, activeSince = activeSince))

    private suspend fun remindersOnDay(day: LocalDate): List<ReminderEntity> {
        val epochDay = day.toEpochDay()
        return db.reminders().fromDay(epochDay).filter { it.day == epochDay }
    }

    private suspend fun reminderOnDay(day: LocalDate): ReminderEntity =
        remindersOnDay(day).single()

    private fun popsFor(id: Long): Int =
        fake.shown.count { it.first.reminderId == id && it.second }

    /** 12:01 on Dec 15, locked, already reconciled: Lexapro's Dec 15 reminder is in the UNLOCK stage. */
    private suspend fun seedLockedAt1201(): ReminderEntity {
        insertTask(lexapro())
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 12, 1)
        engine.reconcile(Trigger.ALARM)
        return reminderOnDay(LocalDate.of(2026, 12, 15))
    }

    // 1
    @Test
    fun `reconcile across day boundary materialises quiet morning reminder silently`() = runTest {
        insertTask(lexapro())
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 3, 0)
        engine.reconcile(Trigger.APP)

        fake.shown.clear()
        fake.now = at(2026, 12, 15, 5, 0)
        engine.reconcile(Trigger.APP)

        val day15 = remindersOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(1, day15.size)
        val r = day15.single()
        assertEquals(ReminderState.OPEN, r.reminderState)

        val notice = fake.shown.single { it.first.reminderId == r.id }
        assertFalse(notice.second)
        assertEquals(StageStyle.QUIET, notice.first.style)
        assertFalse(fake.watcherNeeded)
    }

    // 2
    @Test
    fun `unlock stage while locked shows unlock notice without pop and needs watcher`() = runTest {
        val r = seedLockedAt1201()

        assertEquals(0, popsFor(r.id))
        assertTrue(fake.watcherNeeded)
        val notice = fake.shown.last { it.first.reminderId == r.id }
        assertEquals(StageStyle.UNLOCK, notice.first.style)
    }

    // 3
    @Test
    fun `unlock trigger while unlocked pops exactly once`() = runTest {
        val r = seedLockedAt1201()
        val popsBefore = popsFor(r.id)

        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)

        assertEquals(popsBefore + 1, popsFor(r.id))
    }

    // 4
    @Test
    fun `unlock again pops again and app trigger does not pop`() = runTest {
        val r = seedLockedAt1201()
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 12, 30)
        engine.reconcile(Trigger.UNLOCK)
        assertEquals(2, popsFor(r.id))

        fake.now = at(2026, 12, 15, 12, 31)
        engine.reconcile(Trigger.APP)
        assertEquals(2, popsFor(r.id))
    }

    // 5
    @Test
    fun `interval stage pops at stage start and every interval and sets nextTick`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 14, 0)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 14, 3)
        engine.reconcile(Trigger.INTERVAL)
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 14, 5)
        engine.reconcile(Trigger.INTERVAL)
        assertEquals(2, popsFor(r.id))
        assertEquals(at(2026, 12, 15, 14, 10), fake.nextTick)
    }

    // 6
    @Test
    fun `done marks done cancels and silences later pops`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 14, 0)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        fake.cancelled.clear()
        fake.shown.clear()

        fake.now = at(2026, 12, 15, 14, 6)
        engine.done(r.id)

        val after = db.reminders().get(r.id)!!
        assertEquals(ReminderState.DONE, after.reminderState)
        assertEquals(at(2026, 12, 15, 14, 6).toEpochMilli(), after.doneAt)
        assertTrue(r.id in fake.cancelled)
        assertFalse(fake.watcherNeeded)

        fake.unlocked = true
        fake.now = at(2026, 12, 15, 14, 20)
        engine.reconcile(Trigger.UNLOCK)
        assertEquals(0, popsFor(r.id))
    }

    // 7
    @Test
    fun `reminder past cutoff becomes missed and is cancelled`() = runTest {
        insertTask(lexapro())
        fake.unlocked = false
        fake.now = at(2026, 12, 16, 4, 1)
        engine.reconcile(Trigger.ALARM)

        val r15 = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(ReminderState.MISSED, r15.reminderState)
        assertTrue(r15.id in fake.cancelled)
    }

    // 8
    @Test
    fun `snooze postpones pop until snooze ends`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 12, 10)
        engine.snooze(r.id, 60)
        val snoozed = db.reminders().get(r.id)!!
        assertEquals(at(2026, 12, 15, 13, 10).toEpochMilli(), snoozed.snoozedUntil)
        val snoozeNotice = fake.shown.last { it.first.reminderId == r.id }
        assertTrue(snoozeNotice.first.text.startsWith("Snoozed until"))

        fake.now = at(2026, 12, 15, 12, 30)
        engine.reconcile(Trigger.UNLOCK)
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 13, 10)
        engine.reconcile(Trigger.ALARM)
        assertEquals(2, popsFor(r.id))
        assertNull(db.reminders().get(r.id)!!.snoozedUntil)
    }

    // 9
    @Test
    fun `snooze is capped at the reminder cutoff`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))

        fake.now = at(2026, 12, 16, 3, 30)
        engine.snooze(r.id, 60)

        val after = db.reminders().get(r.id)!!
        assertEquals(at(2026, 12, 16, 4, 0).toEpochMilli(), after.snoozedUntil)
    }

    // 10
    @Test
    fun `swipe marks dismissed and next unlock pop clears it`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(1, popsFor(r.id))

        fake.now = at(2026, 12, 15, 12, 10)
        engine.swiped(r.id)
        assertTrue(db.reminders().get(r.id)!!.dismissed)

        fake.now = at(2026, 12, 15, 12, 15)
        engine.reconcile(Trigger.UNLOCK)
        assertEquals(2, popsFor(r.id))
        assertFalse(db.reminders().get(r.id)!!.dismissed)
    }

    // 11
    @Test
    fun `swipe on non swipeable task silently re-shows the notice`() = runTest {
        insertTask(lexapro(nonSwipeable = true))
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        fake.shown.clear()
        fake.cancelled.clear()

        fake.now = at(2026, 12, 15, 12, 10)
        engine.swiped(r.id)

        assertFalse(db.reminders().get(r.id)!!.dismissed)
        assertFalse(r.id in fake.cancelled)
        assertTrue(fake.shown.any { it.first.reminderId == r.id && !it.second })
        assertTrue(fake.pops().isEmpty())
    }

    // 12
    @Test
    fun `later hides until next unlock pop`() = runTest {
        insertTask(lexapro(showLater = true))
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        fake.cancelled.clear()

        fake.now = at(2026, 12, 15, 12, 10)
        engine.later(r.id)
        assertTrue(r.id in fake.cancelled)
        val afterLater = db.reminders().get(r.id)!!
        assertTrue(afterLater.laterHidden)
        assertEquals(ReminderState.OPEN, afterLater.reminderState)

        fake.shown.clear()
        fake.now = at(2026, 12, 15, 12, 15)
        engine.reconcile(Trigger.APP)
        assertTrue(fake.shown.none { it.first.reminderId == r.id })

        fake.now = at(2026, 12, 15, 12, 20)
        engine.reconcile(Trigger.UNLOCK)
        assertTrue(fake.shown.any { it.first.reminderId == r.id && it.second })
    }

    // 13
    @Test
    fun `skip then undo before cutoff reopens the reminder`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        fake.cancelled.clear()

        fake.now = at(2026, 12, 15, 12, 10)
        engine.skip(r.id)
        assertEquals(ReminderState.SKIPPED, db.reminders().get(r.id)!!.reminderState)
        assertTrue(r.id in fake.cancelled)

        engine.undo(r.id)
        assertEquals(ReminderState.OPEN, db.reminders().get(r.id)!!.reminderState)
    }

    // 14
    @Test
    fun `pausing the task skips its open reminder`() = runTest {
        insertTask(lexapro())
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.APP)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        val entity = db.tasks().get(r.taskId)!!
        db.tasks().update(entity.copy(state = TaskState.PAUSED.name))

        fake.cancelled.clear()
        fake.now = at(2026, 12, 15, 12, 6)
        engine.reconcile(Trigger.APP)

        assertEquals(ReminderState.SKIPPED, db.reminders().get(r.id)!!.reminderState)
        assertTrue(r.id in fake.cancelled)
    }

    // 15
    @Test
    fun `times per day doses miss earlier occurrence and keep current one open`() = runTest {
        insertTask(
            lexapro(
                scheduleKind = ScheduleKind.TIMES_PER_DAY,
                doseTimes = listOf(LocalTime.of(10, 0), LocalTime.of(16, 0), LocalTime.of(22, 0)),
                stages = listOf(Stage(StageStyle.UNLOCK_INTERVAL, 0, 5)),
            ),
        )
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 16, 1)
        engine.reconcile(Trigger.ALARM)

        // Doses are keyed by their minute of the day.
        val byOccurrence = remindersOnDay(LocalDate.of(2026, 12, 15)).associateBy { it.occurrenceIndex }
        assertEquals(3, byOccurrence.size)
        assertEquals(at(2026, 12, 15, 10, 0), byOccurrence.getValue(600).starts.first())
        assertEquals(at(2026, 12, 15, 16, 0), byOccurrence.getValue(960).starts.first())
        assertEquals(at(2026, 12, 15, 22, 0), byOccurrence.getValue(1320).starts.first())
        assertEquals(ReminderState.MISSED, byOccurrence.getValue(600).reminderState)
        assertEquals(ReminderState.OPEN, byOccurrence.getValue(960).reminderState)
    }

    // 16 (first part)
    @Test
    fun `task created during the day gets today's reminder`() = runTest {
        insertTask(lexapro(), activeSince = at(2026, 12, 15, 13, 0).toEpochMilli())
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 13, 0)
        engine.reconcile(Trigger.APP)

        val day15 = remindersOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(1, day15.size)
        assertEquals(ReminderState.OPEN, day15.single().reminderState)
        assertTrue(remindersOnDay(LocalDate.of(2026, 12, 14)).isEmpty())
    }

    // 16 (second part)
    @Test
    fun `task created after the day cutoff gets no reminder for the previous day`() = runTest {
        insertTask(lexapro(), activeSince = at(2026, 12, 16, 5, 0).toEpochMilli())
        fake.unlocked = false
        fake.now = at(2026, 12, 16, 5, 0)
        engine.reconcile(Trigger.APP)

        assertTrue(remindersOnDay(LocalDate.of(2026, 12, 15)).isEmpty())
    }

    // 17
    @Test
    fun `scheduleWake targets the next stage start`() = runTest {
        insertTask(lexapro())
        fake.unlocked = false
        fake.now = at(2026, 12, 15, 5, 0)
        engine.reconcile(Trigger.APP)

        assertEquals(at(2026, 12, 15, 12, 0), fake.wake)
    }

    // 18
    @Test
    fun `two pops in the same stage are recorded as one event with count 2`() = runTest {
        val r = seedLockedAt1201()

        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        fake.now = at(2026, 12, 15, 12, 30)
        engine.reconcile(Trigger.UNLOCK)
        fake.now = at(2026, 12, 15, 12, 31)
        engine.reconcile(Trigger.APP)

        val events = db.events().observeFor(r.id).first()
        val popped = events.filter { it.type == EventType.POPPED.name }
        assertEquals(1, popped.size)
        assertEquals(2, popped.single().count)
        assertEquals(1L, popped.single().detail)
    }

    // Regression tests for the final code review (.app-build/reviews/final-code-review.md).

    @Test
    fun `editing a plan never pops (review 5a)`() = runTest {
        val id = insertTask(lexapro(stages = listOf(Stage(StageStyle.QUIET, null))))
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 13, 0)
        engine.reconcile(Trigger.APP)
        val entity = db.tasks().get(id)!!
        db.tasks().update(entity.copy(stages = com.pinktakhyper.persist.data.StageCodec.encode(listOf(Stage(StageStyle.UNLOCK_INTERVAL, null, 5)))))
        engine.reconcile(Trigger.EDIT)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(0, popsFor(r.id))
        // The next interval counts from the edit.
        fake.now = at(2026, 12, 15, 13, 5)
        engine.reconcile(Trigger.INTERVAL)
        assertEquals(1, popsFor(r.id))
    }

    @Test
    fun `moving a started reminder's first stage later makes it upcoming and takes its notification down (review 5b)`() = runTest {
        val id = insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 720))))
        fake.now = at(2026, 12, 15, 12, 30)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertTrue(r.id in fake.visibleReminderIds())
        val entity = db.tasks().get(id)!!
        db.tasks().update(entity.copy(stages = com.pinktakhyper.persist.data.StageCodec.encode(listOf(Stage(StageStyle.UNLOCK, 900)))))
        engine.reconcile(Trigger.EDIT)
        val after = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(at(2026, 12, 15, 15, 0), after.starts.first())
        assertTrue(after.id !in fake.visibleReminderIds())
        assertEquals(0, popsFor(after.id) - 0)
    }

    @Test
    fun `day start moved back re-plans a started reminder's day-start stage (final eval)`() = runTest {
        insertTask(lexapro(stages = listOf(Stage(StageStyle.QUIET, null))))
        settings = settings.copy(dayStartMinutes = 17 * 60 + 50)
        fake.now = at(2026, 12, 15, 18, 0)
        engine.reconcile(Trigger.EDIT)
        assertEquals(at(2026, 12, 15, 17, 50), reminderOnDay(LocalDate.of(2026, 12, 15)).starts.first())
        settings = settings.copy(dayStartMinutes = 240)
        engine.reconcile(Trigger.EDIT)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(at(2026, 12, 15, 4, 0), r.starts.first())
        assertEquals(at(2026, 12, 16, 4, 0).toEpochMilli(), r.cutoff)
    }

    @Test
    fun `changing dose times after a dose was taken keeps the taken dose and adds the new one (review 5c)`() = runTest {
        val id = insertTask(
            lexapro(
                scheduleKind = ScheduleKind.TIMES_PER_DAY,
                doseTimes = listOf(LocalTime.of(10, 0), LocalTime.of(16, 0)),
                stages = listOf(Stage(StageStyle.UNLOCK, 0)),
            ),
        )
        fake.now = at(2026, 12, 15, 10, 5)
        engine.reconcile(Trigger.ALARM)
        val first = remindersOnDay(LocalDate.of(2026, 12, 15)).first { it.occurrenceIndex == 600 }
        engine.done(first.id)
        val entity = db.tasks().get(id)!!
        db.tasks().update(entity.copy(doseTimes = "840,1200"))
        engine.reconcile(Trigger.EDIT)
        val day = remindersOnDay(LocalDate.of(2026, 12, 15)).associateBy { it.occurrenceIndex }
        assertEquals(ReminderState.DONE, day.getValue(600).reminderState)
        assertEquals(ReminderState.OPEN, day.getValue(840).reminderState)
        assertEquals(ReminderState.OPEN, day.getValue(1200).reminderState)
        assertTrue(960 !in day)
    }

    @Test
    fun `a future day's open reminder is re-planned on a time zone change (review 6)`() = runTest {
        insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 720))))
        fake.now = at(2026, 12, 15, 13, 0)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        engine.done(r.id)
        // Pretend a reminder for tomorrow already exists with stale times.
        val stale = r.copy(id = 0, day = LocalDate.of(2026, 12, 16).toEpochDay(), state = "OPEN", doneAt = null,
            stageStarts = at(2026, 12, 15, 14, 0).toEpochMilli().toString(), cutoff = at(2026, 12, 17, 4, 0).toEpochMilli())
        db.reminders().insert(stale)
        fake.now = at(2026, 12, 15, 14, 30)
        fake.unlocked = true
        engine.reconcile(Trigger.UNLOCK)
        val tomorrow = reminderOnDay(LocalDate.of(2026, 12, 16))
        assertEquals(at(2026, 12, 16, 12, 0), tomorrow.starts.first())
        assertEquals(0, popsFor(tomorrow.id))
    }

    @Test
    fun `next wake uses the earliest future stage even if stage order is unusual (review 7)`() = runTest {
        insertTask(lexapro(stages = listOf(Stage(StageStyle.QUIET, 300), Stage(StageStyle.UNLOCK, 420))))
        settings = settings.copy(dayStartMinutes = 360)
        fake.now = at(2026, 12, 15, 6, 30)
        engine.reconcile(Trigger.EDIT)
        assertEquals(at(2026, 12, 15, 7, 0), fake.wake)
    }

    @Test
    fun `wake is never scheduled in the past (review 8)`() = runTest {
        insertTask(lexapro())
        fake.now = at(2026, 12, 15, 13, 0)
        engine.reconcile(Trigger.ALARM)
        assertTrue(fake.wake!!.isAfter(fake.now))
    }

    @Test
    fun `ending a snooze pops once, and never after cutoff (review 13)`() = runTest {
        insertTask(lexapro())
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.UNLOCK)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        engine.snooze(r.id, 120)
        val before = popsFor(r.id)
        fake.now = at(2026, 12, 15, 14, 1)
        engine.endSnooze(r.id)
        assertEquals(before + 1, popsFor(r.id))

        engine.snooze(r.id, 60)
        val beforeLate = popsFor(r.id)
        fake.now = at(2026, 12, 16, 4, 30)
        engine.endSnooze(r.id)
        assertEquals(beforeLate, popsFor(r.id))
        assertEquals(ReminderState.MISSED, db.reminders().get(r.id)!!.reminderState)
    }

    @Test
    fun `undo on a paused task's skipped reminder does nothing (review 17)`() = runTest {
        val id = insertTask(lexapro())
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        db.tasks().update(db.tasks().get(id)!!.copy(state = "PAUSED"))
        engine.reconcile(Trigger.EDIT)
        val eventsBefore = db.events().observeFor(r.id).first().size
        engine.undo(r.id)
        assertEquals(ReminderState.SKIPPED, db.reminders().get(r.id)!!.reminderState)
        assertEquals(eventsBefore, db.events().observeFor(r.id).first().size)
    }

    @Test
    fun `moving day start later takes down notifications of reminders that become upcoming (M3 eval)`() = runTest {
        insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, null))))
        fake.now = at(2026, 12, 15, 16, 19)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertTrue(r.id in fake.visibleReminderIds())
        assertTrue(fake.watcherNeeded)
        settings = settings.copy(dayStartMinutes = 23 * 60)
        engine.reconcile(Trigger.EDIT)
        val after = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(at(2026, 12, 15, 23, 0), after.starts.first())
        assertTrue(after.id !in fake.visibleReminderIds())
        assertEquals(false, fake.watcherNeeded)
    }

    @Test
    fun `boot while unlocked pops unlock-stage reminders (M3 eval)`() = runTest {
        insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 720))))
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.ALARM)
        val r = reminderOnDay(LocalDate.of(2026, 12, 15))
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 14, 0)
        engine.reconcile(Trigger.BOOT)
        assertEquals(1, popsFor(r.id))
    }

    @Test
    fun `editing dose times never creates a dose that already started (final eval 2)`() = runTest {
        val id = insertTask(
            lexapro(
                scheduleKind = ScheduleKind.TIMES_PER_DAY,
                doseTimes = listOf(LocalTime.of(10, 0), LocalTime.of(16, 0), LocalTime.of(22, 0)),
                stages = listOf(Stage(StageStyle.UNLOCK_INTERVAL, 0, 5)),
            ),
            activeSince = at(2026, 12, 15, 18, 0).toEpochMilli(),
        )
        fake.now = at(2026, 12, 15, 18, 1)
        engine.reconcile(Trigger.EDIT)
        val day0 = remindersOnDay(LocalDate.of(2026, 12, 15)).associateBy { it.occurrenceIndex }
        assertTrue(600 !in day0)
        engine.done(day0.getValue(960).id)
        db.tasks().update(db.tasks().get(id)!!.copy(doseTimes = "600,1140,1260"))
        engine.reconcile(Trigger.EDIT)
        val day = remindersOnDay(LocalDate.of(2026, 12, 15)).associateBy { it.occurrenceIndex }
        assertTrue(600 !in day)
        assertEquals(ReminderState.DONE, day.getValue(960).reminderState)
        assertEquals(ReminderState.OPEN, day.getValue(1140).reminderState)
        assertEquals(ReminderState.OPEN, day.getValue(1260).reminderState)
    }

    @Test
    fun `moving a done task's pop-up later today reopens it and pops at the new time, not at the edit`() = runTest {
        val id = insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 600))), activeSince = 0L)
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 10, 5)
        engine.reconcile(Trigger.ALARM)
        val first = reminderOnDay(LocalDate.of(2026, 12, 15))
        engine.done(first.id)
        assertEquals(ReminderState.DONE, reminderOnDay(LocalDate.of(2026, 12, 15)).reminderState)

        fake.now = at(2026, 12, 15, 10, 8)
        fake.shown.clear()
        db.tasks().update(db.tasks().get(id)!!.copy(stages = com.pinktakhyper.persist.data.StageCodec.encode(listOf(Stage(StageStyle.UNLOCK, 630)))))
        engine.reconcile(Trigger.TASK_EDIT)
        val reopened = reminderOnDay(LocalDate.of(2026, 12, 15))
        assertEquals(ReminderState.OPEN, reopened.reminderState)
        assertEquals(0, popsFor(reopened.id))

        fake.now = at(2026, 12, 15, 10, 30)
        engine.reconcile(Trigger.ALARM)
        assertEquals(1, popsFor(reopened.id))
    }

    @Test
    fun `moving a done task's time to one that has also passed leaves it done`() = runTest {
        val id = insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 600))), activeSince = 0L)
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 10, 5)
        engine.reconcile(Trigger.ALARM)
        engine.done(reminderOnDay(LocalDate.of(2026, 12, 15)).id)

        fake.now = at(2026, 12, 15, 10, 8)
        db.tasks().update(db.tasks().get(id)!!.copy(stages = com.pinktakhyper.persist.data.StageCodec.encode(listOf(Stage(StageStyle.UNLOCK, 605)))))
        engine.reconcile(Trigger.TASK_EDIT)
        assertEquals(ReminderState.DONE, reminderOnDay(LocalDate.of(2026, 12, 15)).reminderState)
    }

    @Test
    fun `editing other fields of a done task leaves it done`() = runTest {
        val id = insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 600))), activeSince = 0L)
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 10, 5)
        engine.reconcile(Trigger.ALARM)
        engine.done(reminderOnDay(LocalDate.of(2026, 12, 15)).id)
        db.tasks().update(db.tasks().get(id)!!.copy(name = "Renamed"))
        engine.reconcile(Trigger.TASK_EDIT)
        assertEquals(ReminderState.DONE, reminderOnDay(LocalDate.of(2026, 12, 15)).reminderState)
    }

    @Test
    fun `task overrides beat the global defaults and null follows them`() = runTest {
        settings = settings.copy(defaultShowLater = true, defaultNonSwipeable = true)
        insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 600))).copy(name = "Follows", showLater = null, nonSwipeable = null), activeSince = 0L)
        insertTask(lexapro(stages = listOf(Stage(StageStyle.UNLOCK, 600))).copy(name = "Overrides", showLater = false, nonSwipeable = false), activeSince = 0L)
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 10, 5)
        engine.reconcile(Trigger.ALARM)
        val follows = fake.shown.last { it.first.taskName == "Follows" }.first
        val overrides = fake.shown.last { it.first.taskName == "Overrides" }.first
        assertTrue(follows.showLater && follows.nonSwipeable)
        assertFalse(overrides.showLater || overrides.nonSwipeable)
    }

    // Auto-archive finished tasks.

    @Test
    fun `one off task stays active on its day after done and is archived the next day`() = runTest {
        val id = insertTask(
            lexapro(scheduleKind = ScheduleKind.ONE_OFF, startDate = LocalDate.of(2026, 12, 15)),
            activeSince = 0L,
        )
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.ALARM)
        engine.done(reminderOnDay(LocalDate.of(2026, 12, 15)).id)

        fake.now = at(2026, 12, 15, 23, 59)
        engine.reconcile(Trigger.APP)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(id)!!.state)

        fake.now = at(2026, 12, 16, 4, 1)
        engine.reconcile(Trigger.ALARM)
        assertEquals(TaskState.ARCHIVED.name, db.tasks().get(id)!!.state)
    }

    @Test
    fun `daily task with end date is archived after its end day and not before`() = runTest {
        val base = lexapro(startDate = LocalDate.of(2026, 12, 1))
        val id = insertTask(
            base.copy(schedule = base.schedule.copy(endDate = LocalDate.of(2026, 12, 15))),
            activeSince = 0L,
        )
        fake.unlocked = true
        fake.now = at(2026, 12, 15, 12, 5)
        engine.reconcile(Trigger.ALARM)
        engine.done(reminderOnDay(LocalDate.of(2026, 12, 15)).id)

        fake.now = at(2026, 12, 15, 23, 30)
        engine.reconcile(Trigger.APP)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(id)!!.state)

        fake.now = at(2026, 12, 16, 4, 1)
        engine.reconcile(Trigger.ALARM)
        assertEquals(TaskState.ARCHIVED.name, db.tasks().get(id)!!.state)
    }

    @Test
    fun `task without an end date is never archived`() = runTest {
        val id = insertTask(lexapro(), activeSince = 0L)
        fake.unlocked = true
        fake.now = at(2026, 12, 20, 12, 5)
        engine.reconcile(Trigger.ALARM)
        engine.done(reminderOnDay(LocalDate.of(2026, 12, 20)).id)

        engine.reconcile(Trigger.APP)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(id)!!.state)
    }

    @Test
    fun `auto archive disabled leaves finished tasks active`() = runTest {
        settings = settings.copy(autoArchiveFinished = false)
        val id = insertTask(
            lexapro(scheduleKind = ScheduleKind.ONE_OFF, startDate = LocalDate.of(2026, 12, 15)),
            activeSince = 0L,
        )
        fake.now = at(2026, 12, 16, 5, 0)
        engine.reconcile(Trigger.ALARM)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(id)!!.state)
    }

    @Test
    fun `task restored after its last day is not archived again`() = runTest {
        val restoredAt = at(2026, 12, 16, 6, 0).toEpochMilli()
        val id = insertTask(
            lexapro(scheduleKind = ScheduleKind.ONE_OFF, startDate = LocalDate.of(2026, 12, 15)),
            activeSince = restoredAt,
        )
        fake.now = at(2026, 12, 16, 6, 0)
        engine.reconcile(Trigger.APP)
        assertEquals(TaskState.ACTIVE.name, db.tasks().get(id)!!.state)
    }

    @Test
    fun `paused finished task is left alone`() = runTest {
        val id = insertTask(
            lexapro(scheduleKind = ScheduleKind.ONE_OFF, startDate = LocalDate.of(2026, 12, 15))
                .copy(state = TaskState.PAUSED),
            activeSince = 0L,
        )
        fake.now = at(2026, 12, 16, 5, 0)
        engine.reconcile(Trigger.ALARM)
        assertEquals(TaskState.PAUSED.name, db.tasks().get(id)!!.state)
    }

    private class FakePlatform : Platform {
        var now: Instant = Instant.EPOCH
        var unlocked: Boolean = false
        var canScheduleExact: Boolean = true

        val shown: MutableList<Pair<ReminderNotice, Boolean>> = mutableListOf()
        val cancelled: MutableList<Long> = mutableListOf()
        var wake: Instant? = null
        @JvmField var watchdog: Boolean = false
        var watcherNeeded: Boolean = false
        var activeCount: Int = 0
        var nextTick: Instant? = null

        private val visible = mutableSetOf<Long>()

        fun pops(): List<Pair<ReminderNotice, Boolean>> = shown.filter { it.second }

        override fun now(): Instant = now
        override fun isUnlocked(): Boolean = unlocked
        override fun canScheduleExact(): Boolean = canScheduleExact
        override fun scheduleWake(at: Instant?) {
            wake = at
        }

        override fun setWatchdog(enabled: Boolean) {
            watchdog = enabled
        }

        override fun setWatcher(needed: Boolean, activeCount: Int, nextTickAt: Instant?) {
            watcherNeeded = needed
            this.activeCount = activeCount
            nextTick = nextTickAt
        }

        override fun visibleReminderIds(): Set<Long> = visible.toSet()

        override fun show(notice: ReminderNotice, pop: Boolean) {
            shown += notice to pop
            visible += notice.reminderId
        }

        override fun cancel(reminderId: Long) {
            cancelled += reminderId
            visible -= reminderId
        }
    }
}
