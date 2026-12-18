package com.pinktakhyper.persist.ui.editor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.TaskDay
import com.pinktakhyper.persist.domain.TaskState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

class EditorViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as PersistApp
    val taskId: Long = handle.get<Long>("taskId") ?: 0L
    val isNew: Boolean get() = taskId == 0L

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()
    private var original = EditorState()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _showErrors = MutableStateFlow(false)
    val showErrors: StateFlow<Boolean> = _showErrors.asStateFlow()

    var dayStart: LocalTime = LocalTime.of(4, 0)
        private set

    private val _defaults = MutableStateFlow(com.pinktakhyper.persist.data.Settings())
    val defaults: StateFlow<com.pinktakhyper.persist.data.Settings> = _defaults.asStateFlow()

    /** Editor state as it will be saved (a new one-off task's past start moves to now). */
    fun effective(state: EditorState): Pair<EditorState, Boolean> =
        state.startedNow(Instant.now(), dayStart, ZoneId.systemDefault(), isNew)

    init {
        viewModelScope.launch {
            val current = app.settings.current()
            dayStart = current.dayStart
            _defaults.value = current
            val today = TaskDay.of(Instant.now(), dayStart, ZoneId.systemDefault())
            val initial = if (isNew) {
                EditorState(startDate = today)
            } else {
                app.repository.loadTask(taskId)?.let { EditorState.from(it) } ?: EditorState(startDate = today)
            }
            original = initial
            _state.value = initial
            _loaded.value = true
        }
    }

    /** For a new one-off task whose first stage time has passed: a note for that stage, or null. */
    fun movedNote(state: EditorState): String? {
        if (!isNew || errorsFor(state.copy(name = "x")).any) return null
        val (effective, moved) = effective(state)
        if (!moved) return null
        val before = state.stages.firstOrNull()?.startMinutes ?: return null
        val after = effective.stages.first().startMinutes ?: return null
        val fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        return "${LocalTime.of(before / 60, before % 60).format(fmt)} has already passed, so this will start at ${LocalTime.of(after / 60, after % 60).format(fmt)} instead."
    }

    /** For a new task: a line saying when it will first remind, or null. */
    fun startHint(state: EditorState): String? {
        if (!isNew || errorsFor(state.copy(name = "x")).any) return null
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val (effective, moved) = effective(state)
        if (moved) return null
        val first = Planner.firstReminderOfNewTask(effective.toTask(), now, dayStart, zone) ?: return null
        val local = first.atZone(zone)
        val time = local.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        val today = now.atZone(zone).toLocalDate()
        val day = when (local.toLocalDate()) {
            today -> "today"
            today.plusDays(1) -> "tomorrow"
            else -> local.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))
        }
        return "First reminder: $day at $time."
    }

    val dirty: Boolean get() = _state.value != original

    fun update(transform: (EditorState) -> EditorState) = _state.update(transform)

    fun errors(): EditorErrors = errorsFor(_state.value)

    fun errorsFor(state: EditorState): EditorErrors {
        val today = TaskDay.of(Instant.now(), dayStart, ZoneId.systemDefault())
        return EditorValidation.validate(effective(state).first, dayStart, today, isNew, originalDate = original.startDate.takeIf { original.kind == com.pinktakhyper.persist.domain.ScheduleKind.ONE_OFF })
    }

    private var saving = false

    fun save(onSaved: () -> Unit) {
        if (saving) return
        if (errors().any) {
            _showErrors.value = true
            return
        }
        saving = true
        viewModelScope.launch {
            app.repository.save(effective(_state.value).first.toTask())
            original = _state.value
            onSaved()
        }
    }

    fun setState(state: TaskState, onDone: () -> Unit) {
        viewModelScope.launch {
            app.repository.setState(taskId, state)
            _state.update { it.copy(state = state) }
            original = original.copy(state = state)
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            app.repository.delete(taskId)
            onDone()
        }
    }
}
