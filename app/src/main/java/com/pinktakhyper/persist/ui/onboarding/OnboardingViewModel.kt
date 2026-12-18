package com.pinktakhyper.persist.ui.onboarding

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.TaskDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class OnboardingViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as PersistApp
    val replay: Boolean = handle.get<Boolean>("replay") ?: false

    private val _step = MutableStateFlow(OnboardingStep.WELCOME)
    val step: StateFlow<OnboardingStep> = _step.asStateFlow()

    private val _draft = MutableStateFlow(OnboardingDraft(date = LocalDate.now()))
    val draft: StateFlow<OnboardingDraft> = _draft.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _showErrors = MutableStateFlow(false)
    val showErrors: StateFlow<Boolean> = _showErrors.asStateFlow()

    var dayStart: LocalTime = LocalTime.of(4, 0)
        private set

    init {
        viewModelScope.launch {
            val current = app.settings.current()
            dayStart = current.dayStart
            val zone = ZoneId.systemDefault()
            val now = Instant.now()
            val today = TaskDay.of(now, dayStart, zone)
            val nextHour = now.atZone(zone).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
            val time = if (TaskDay.of(nextHour, dayStart, zone) == today) {
                nextHour.atZone(zone).toLocalTime()
            } else {
                LocalTime.of(9, 0)
            }
            _draft.value = OnboardingDraft(date = today, time = time)
            _loaded.value = true
        }
    }

    fun update(transform: (OnboardingDraft) -> OnboardingDraft) = _draft.update(transform)

    fun addEscalation() = _draft.update { it.withEscalationAdded(dayStart) }

    fun removeEscalation(index: Int) = _draft.update { it.withEscalationRemoved(index) }

    fun updateEscalation(index: Int, escalation: Escalation) = _draft.update { it.withEscalation(index, escalation) }

    fun errorFor(step: OnboardingStep): String? {
        val d = _draft.value
        return when (step) {
            OnboardingStep.NAME -> OnboardingValidation.nameError(d)
            OnboardingStep.WHEN -> OnboardingValidation.whenError(d, Instant.now(), dayStart, ZoneId.systemDefault())
            OnboardingStep.STAGES -> OnboardingValidation.stagesError(d, dayStart)
            else -> null
        }
    }

    fun next() {
        val current = _step.value
        if (errorFor(current) != null) {
            _showErrors.value = true
            return
        }
        val next = OnboardingStep.entries.getOrNull(current.ordinal + 1) ?: return
        goTo(next)
    }

    fun back(): Boolean {
        val previous = OnboardingStep.entries.getOrNull(_step.value.ordinal - 1) ?: return false
        goTo(previous)
        return true
    }

    fun start() = goTo(OnboardingStep.NAME)

    private fun goTo(step: OnboardingStep) {
        _step.value = step
        _showErrors.value = false
    }

    fun firstReminderLine(): String? {
        val d = _draft.value
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        if (OnboardingValidation.whenError(d, now, dayStart, zone) != null) return null
        if (d.escalations.isNotEmpty() && OnboardingValidation.stagesError(d, dayStart) != null) return null
        val planned = if (d.escalations.isEmpty()) d.withEscalationAdded(dayStart) else d
        val first = Planner.firstReminderOfNewTask(planned.toEditorState().copy(name = "x").toTask(), now, dayStart, zone) ?: return null
        val local = first.atZone(zone)
        val time = local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        val today = now.atZone(zone).toLocalDate()
        val day = when (local.toLocalDate()) {
            today -> "today"
            today.plusDays(1) -> "tomorrow"
            else -> local.format(DateTimeFormatter.ofPattern("EEE d MMM"))
        }
        return "First reminder: $day at $time."
    }

    private var saving = false

    fun save(onSaved: () -> Unit) {
        if (saving) return
        val d = _draft.value
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val error = OnboardingValidation.nameError(d)
            ?: OnboardingValidation.whenError(d, now, dayStart, zone)
            ?: OnboardingValidation.stagesError(d, dayStart)
        if (error != null) {
            _showErrors.value = true
            return
        }
        saving = true
        viewModelScope.launch {
            app.repository.save(d.toEditorState().toTask())
            app.settings.setOnboardingSeen()
            onSaved()
        }
    }

    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            app.settings.setOnboardingSeen()
            onDone()
        }
    }
}
