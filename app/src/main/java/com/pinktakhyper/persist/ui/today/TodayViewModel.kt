package com.pinktakhyper.persist.ui.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.data.ReminderEntity
import com.pinktakhyper.persist.data.Settings
import com.pinktakhyper.persist.domain.DisplayStatus
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.TaskDay
import com.pinktakhyper.persist.engine.Labels
import com.pinktakhyper.persist.engine.Trigger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TodayState(
    val day: LocalDate,
    val today: LocalDate,
    val content: TodayContent,
    val loaded: Boolean,
) {
    val isToday: Boolean get() = day == today
    val isPast: Boolean get() = day.isBefore(today)
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PersistApp
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** null = follow the current task day. */
    private val selected = MutableStateFlow<LocalDate?>(null)

    private val clock = flow {
        while (true) {
            emit(Instant.now())
            delay(15_000)
        }
    }

    private val dayFlow = combine(selected, app.settings.settings, clock) { sel, s, now ->
        val today = TaskDay.of(now, s.dayStart, zone)
        Triple(sel ?: today, today, s)
    }

    val state: StateFlow<TodayState> = dayFlow.flatMapLatest { (day, today, settings) ->
        combine(app.repository.day(day.toEpochDay()), app.repository.tasks, clock) { reminders, tasks, now ->
            val byId = tasks.associateBy { it.id }
            val rows = if (day.isAfter(today)) preview(day, settings, byId.values.toList()) else reminders
            val content = TodayModel.build(rows, byId, now, zone, settings.defaultShowLater)
            TodayState(day, today, if (day.isAfter(today)) content.copy(active = emptyList(), upcoming = content.upcoming + content.active) else content, true)
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        TodayState(LocalDate.now(), LocalDate.now(), TodayContent(emptyList(), emptyList(), emptyList()), false),
    )

    private fun preview(day: LocalDate, s: Settings, tasks: List<com.pinktakhyper.persist.domain.Task>): List<ReminderEntity> =
        tasks.flatMap { task ->
            Planner.plan(task, day, s.dayStart, zone).map { p ->
                ReminderEntity(
                    id = -(task.id * 100 + p.occurrenceIndex) - 1,
                    taskId = task.id,
                    day = day.toEpochDay(),
                    occurrenceIndex = p.occurrenceIndex,
                    stageStarts = p.stageStarts.joinToString(",") { it.toEpochMilli().toString() },
                    cutoff = p.cutoff.toEpochMilli(),
                    state = "OPEN",
                )
            }
        }

    fun selectDay(day: LocalDate?) {
        selected.value = day
    }

    fun refresh() {
        viewModelScope.launch { app.engine.reconcile(Trigger.APP) }
    }

    fun done(id: Long) = viewModelScope.launch { app.engine.done(id) }
    fun later(id: Long) = viewModelScope.launch { app.engine.later(id) }
    fun snooze(id: Long, minutes: Int? = null) = viewModelScope.launch {
        app.engine.snooze(id, minutes ?: app.settings.current().snoozeMinutes)
    }
    fun endSnooze(id: Long) = viewModelScope.launch { app.engine.endSnooze(id) }
    fun skip(id: Long) = viewModelScope.launch { app.engine.skip(id) }
    fun undo(id: Long) = viewModelScope.launch { app.engine.undo(id) }

    val snoozeMinutes: StateFlow<Int> = combine(app.settings.settings, MutableStateFlow(Unit)) { s, _ -> s.snoozeMinutes }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 60)

    fun snoozeLabel(minutes: Int) = Labels.snoozeAction(minutes)

    companion object {
        fun isFinal(status: DisplayStatus) =
            status == DisplayStatus.DONE || status == DisplayStatus.SKIPPED || status == DisplayStatus.MISSED
    }
}
