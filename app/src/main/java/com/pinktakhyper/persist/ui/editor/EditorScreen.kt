package com.pinktakhyper.persist.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.TaskState
import com.pinktakhyper.persist.ui.common.DatePickerSheet
import com.pinktakhyper.persist.ui.common.Pictogram
import com.pinktakhyper.persist.ui.common.TimePickerDialog
import com.pinktakhyper.persist.ui.common.styleIcon
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val hm = DateTimeFormatter.ofPattern("HH:mm")

private sealed interface Picker {
    data object Start : Picker
    data object End : Picker
    data class Dose(val index: Int) : Picker
    data object NewDose : Picker
    data class StageTime(val index: Int) : Picker
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(vm: EditorViewModel, onClose: () -> Unit) {
    val s by vm.state.collectAsState()
    val loaded by vm.loaded.collectAsState()
    val showErrors by vm.showErrors.collectAsState()
    val errors = if (showErrors) vm.errorsFor(s) else EditorErrors()
    val defaults by vm.defaults.collectAsState()
    val startHint = vm.startHint(s)
    val movedNote = vm.movedNote(s)
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf<Picker?>(null) }

    val tryClose = { if (vm.dirty) confirmDiscard = true else onClose() }
    BackHandler(enabled = true) { tryClose() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isNew) "New task" else "Edit task") },
                navigationIcon = {
                    IconButton(onClick = tryClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { vm.save(onClose) }, enabled = loaded) { Text("Save") }
                },
            )
        },
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            if (showErrors && errors.any) {
                Text(
                    "Fix the highlighted fields to save.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            OutlinedTextField(
                value = s.name,
                onValueChange = { v -> vm.update { it.copy(name = v) } },
                label = { Text("Name") },
                singleLine = true,
                isError = errors.name != null,
                supportingText = errors.name?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                    .semantics { errors.name?.let { error(it) } },
            )
            OutlinedTextField(
                value = s.notes,
                onValueChange = { v -> vm.update { it.copy(notes = v) } },
                label = { Text("Notes (optional)") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            )

            Section("When")
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScheduleKind.entries.forEach { kind ->
                    FilterChip(
                        selected = s.kind == kind,
                        onClick = { vm.update { it.withKind(kind) } },
                        label = { Text(kindLabel(kind), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            when (s.kind) {
                ScheduleKind.EVERY_N_DAYS -> {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Every", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.width(12.dp))
                        NumberField(
                            value = s.everyNDays,
                            onValue = { n -> vm.update { it.copy(everyNDays = n) } },
                            description = "Number of days between reminders",
                            maxDigits = 2,
                            isError = errors.everyN != null,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("days", style = MaterialTheme.typography.bodyLarge)
                    }
                    errors.everyN?.let { ErrorText(it) }
                }
                ScheduleKind.EVERY_N_WEEKS -> {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Every", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.width(12.dp))
                        NumberField(
                            value = s.everyNWeeks,
                            onValue = { n -> vm.update { it.copy(everyNWeeks = n) } },
                            description = "Number of weeks between reminders",
                            maxDigits = 2,
                            isError = errors.everyNWeeks != null,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("weeks", style = MaterialTheme.typography.bodyLarge)
                    }
                    errors.everyNWeeks?.let { ErrorText(it) }
                    Text(
                        "Repeats on the same weekday as the start date (${s.startDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    )
                }
                ScheduleKind.DAYS_OF_WEEK -> {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = day in s.weekdays,
                                onClick = {
                                    vm.update { st ->
                                        st.copy(weekdays = if (day in st.weekdays) st.weekdays - day else st.weekdays + day)
                                    }
                                },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    errors.weekdays?.let { ErrorText(it) }
                }
                ScheduleKind.TIMES_PER_DAY -> {
                    Text("Times", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
                    FlowRow(
                        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        s.doseTimes.sorted().forEach { t ->
                            val index = s.doseTimes.indexOf(t)
                            InputChip(
                                selected = false,
                                onClick = { picker = Picker.Dose(index) },
                                label = { Text(t.format(hm), style = MaterialTheme.typography.titleMedium) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove ${t.format(hm)}",
                                        modifier = Modifier.clickable(role = Role.Button) { vm.update { it.copy(doseTimes = it.doseTimes - t) } },
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                        if (s.doseTimes.size < 8) {
                            OutlinedButton(onClick = { picker = Picker.NewDose }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Text("Add time")
                            }
                        }
                    }
                    errors.doseTimes?.let { ErrorText(it) }
                }
                else -> Unit
            }
            FieldRow(
                label = if (s.kind == ScheduleKind.ONE_OFF) "Date" else "Starts on",
                value = s.startDate.format(dateFmt),
                icon = Icons.Rounded.CalendarToday,
                onClick = { picker = Picker.Start },
                error = errors.startDate,
            )
            if (s.kind != ScheduleKind.ONE_OFF) {
                FieldRow(
                    label = "Ends on",
                    value = s.endDate?.format(dateFmt) ?: "Never",
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { picker = Picker.End },
                    error = errors.endDate,
                    trailing = if (s.endDate != null) {
                        { TextButton(onClick = { vm.update { it.copy(endDate = null) } }) { Text("Clear") } }
                    } else null,
                )
            }

            startHint?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp),
                )
            }

            Section("Reminder plan")
            Text(
                if (s.kind == ScheduleKind.TIMES_PER_DAY) "Each stage starts a set time after every time above, and replaces the one before it."
                else "Each stage starts at its time and replaces the one before it. The first stage can start at day start (${vm.dayStart.format(hm)}).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            errors.plan?.let { ErrorText(it) }
            s.stages.forEachIndexed { index, stage ->
                StageEditor(
                    index = index,
                    stage = stage,
                    offsets = s.kind == ScheduleKind.TIMES_PER_DAY,
                    dayStart = vm.dayStart,
                    error = errors.stages[index],
                    note = if (index == 0) movedNote else null,
                    canRemove = s.stages.size > 1,
                    onChange = { updated -> vm.update { st -> st.copy(stages = st.stages.toMutableList().also { it[index] = updated }) } },
                    onRemove = { vm.update { st -> st.copy(stages = st.stages.toMutableList().also { it.removeAt(index) }) } },
                    onPickTime = { picker = Picker.StageTime(index) },
                )
            }
            if (s.stages.size < EditorValidation.MAX_STAGES) {
                OutlinedButton(
                    onClick = {
                        vm.update { st ->
                            val last = st.stages.lastOrNull()
                            val next = when {
                                st.kind == ScheduleKind.TIMES_PER_DAY -> (last?.startMinutes ?: 0) + 60
                                last?.startMinutes == null -> 720
                                else -> (last.startMinutes + 120).coerceAtMost(23 * 60 + 59)
                            }
                            st.copy(stages = st.stages + Stage(StageStyle.UNLOCK_INTERVAL, next))
                        }
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("Add stage")
                }
            }

            Section("Notification")
            OverrideRow("Show a Later button", "Hides the notification until the next nudge without marking it done.", s.showLater, defaults.defaultShowLater) { v ->
                vm.update { it.copy(showLater = v) }
            }
            OverrideRow("Can't be swiped away", "Only Done or Later clear it.", s.nonSwipeable, defaults.defaultNonSwipeable) { v ->
                vm.update { it.copy(nonSwipeable = v) }
            }

            if (!vm.isNew) {
                Section("Task")
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (s.state) {
                        TaskState.ACTIVE -> {
                            OutlinedButton(onClick = { vm.setState(TaskState.PAUSED, onClose) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Pause") }
                            OutlinedButton(onClick = { vm.setState(TaskState.ARCHIVED, onClose) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Archive") }
                        }
                        TaskState.PAUSED -> {
                            Button(onClick = { vm.setState(TaskState.ACTIVE, onClose) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Resume") }
                            OutlinedButton(onClick = { vm.setState(TaskState.ARCHIVED, onClose) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Archive") }
                        }
                        TaskState.ARCHIVED -> {
                            Button(onClick = { vm.setState(TaskState.ACTIVE, onClose) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Restore") }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.padding(horizontal = 20.dp).heightIn(min = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete task")
                }
                Text(
                    when (s.state) {
                        TaskState.ACTIVE -> "Pausing or archiving skips any reminder of this task that is still open today."
                        TaskState.PAUSED -> "Paused: no reminders until you resume."
                        TaskState.ARCHIVED -> "Archived: no reminders. History is kept until you delete the task."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your changes to this task haven't been saved.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete task?") },
            text = { Text("This deletes ${s.name.ifBlank { "the task" }} and all of its history. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onClose) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
    when (val p = picker) {
        Picker.Start -> DatePickerSheet(s.startDate, { d -> vm.update { it.copy(startDate = d) } }, { picker = null })
        Picker.End -> DatePickerSheet(s.endDate ?: s.startDate.plusDays(7), { d -> vm.update { it.copy(endDate = d) } }, { picker = null })
        is Picker.Dose -> TimePickerDialog(s.doseTimes.getOrElse(p.index) { LocalTime.NOON }, "Time", { t ->
            vm.update { st -> st.copy(doseTimes = st.doseTimes.toMutableList().also { if (p.index in it.indices) it[p.index] = t }) }
        }, { picker = null })
        Picker.NewDose -> TimePickerDialog(LocalTime.of(12, 0), "Add time", { t ->
            vm.update { st -> st.copy(doseTimes = st.doseTimes + t) }
        }, { picker = null })
        is Picker.StageTime -> {
            val stage = s.stages.getOrNull(p.index)
            if (stage != null) {
                val initial = stage.startMinutes?.let { LocalTime.of(it / 60, it % 60) } ?: vm.dayStart
                TimePickerDialog(initial, "Stage ${p.index + 1} starts at", { t ->
                    vm.update { st -> st.copy(stages = st.stages.toMutableList().also { it[p.index] = stage.copy(startMinutes = t.hour * 60 + t.minute) }) }
                }, { picker = null })
            }
        }
        null -> Unit
    }
}

private fun kindLabel(kind: ScheduleKind) = when (kind) {
    ScheduleKind.DAILY -> "Daily"
    ScheduleKind.EVERY_N_DAYS -> "Every few days"
    ScheduleKind.EVERY_N_WEEKS -> "Every few weeks"
    ScheduleKind.DAYS_OF_WEEK -> "Days of the week"
    ScheduleKind.TIMES_PER_DAY -> "Several times a day"
    ScheduleKind.ONE_OFF -> "Once"
}

@Composable
private fun Section(title: String) {
    Column(Modifier.padding(top = 24.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        )
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
}

@Composable
private fun FieldRow(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    error: String?,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            ValueButton(value, icon, "Change $label", onClick, isError = error != null)
            trailing?.invoke()
        }
        error?.let { ErrorText(it) }
    }
}

/** A tappable value that reads as a button: tonal fill, leading icon, 48dp tall. */
@Composable
private fun ValueButton(text: String, icon: ImageVector, description: String, onClick: () -> Unit, isError: Boolean = false) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 232.dp).semantics { contentDescription = "$description, $text" },
        colors = if (isError) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
        else ButtonDefaults.filledTonalButtonColors(),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Per-task override of a global default: Default (shows what the default is) / On / Off. */
@Composable
private fun OverrideRow(title: String, subtitle: String, value: Boolean?, default: Boolean, onChange: (Boolean?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            val options = listOf<Pair<Boolean?, String>>(null to "Default (${if (default) "on" else "off"})", true to "On", false to "Off")
            options.forEachIndexed { i, (option, label) ->
                SegmentedButton(
                    selected = value == option,
                    onClick = { onChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {},
                    label = { Text(label, maxLines = 1) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StageEditor(
    index: Int,
    stage: Stage,
    offsets: Boolean,
    dayStart: LocalTime,
    error: String?,
    note: String?,
    canRemove: Boolean,
    onChange: (Stage) -> Unit,
    onRemove: () -> Unit,
    onPickTime: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pictogram(styleIcon(stage.style), size = 28.dp)
            Spacer(Modifier.width(12.dp))
            Text("Stage ${index + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (canRemove) {
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Delete, contentDescription = "Remove stage ${index + 1}") }
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp, end = 12.dp)) {
            val styles = StageStyle.entries
            styles.forEachIndexed { i, style ->
                SegmentedButton(
                    selected = stage.style == style,
                    onClick = { onChange(stage.copy(style = style)) },
                    shape = SegmentedButtonDefaults.itemShape(i, styles.size),
                    icon = {},
                    label = {
                        Text(
                            when (style) {
                                StageStyle.QUIET -> "Quiet"
                                StageStyle.UNLOCK -> "Unlock"
                                StageStyle.UNLOCK_INTERVAL -> "Repeat"
                            },
                        )
                    },
                )
            }
        }
        Text(
            when (stage.style) {
                StageStyle.QUIET -> "Silent notification, no pop-up."
                StageStyle.UNLOCK -> "Pops up every time you unlock the phone."
                StageStyle.UNLOCK_INTERVAL -> "Pops up on unlock, and again every few minutes while the screen stays on."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (offsets) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Starts", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(12.dp))
                NumberField(
                    value = stage.startMinutes ?: 0,
                    onValue = { onChange(stage.copy(startMinutes = it)) },
                    description = "Stage ${index + 1} starts this many minutes after each time",
                    maxDigits = 4,
                    isError = error != null,
                )
                Spacer(Modifier.width(12.dp))
                Text("min after each time", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Starts", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                ValueButton(
                    stage.startMinutes?.let { LocalTime.of(it / 60, it % 60).format(hm) } ?: "Day start (${dayStart.format(hm)})",
                    Icons.Rounded.Schedule,
                    "Change stage ${index + 1} start time",
                    onPickTime,
                    isError = error != null && !error.contains("repeat every"),
                )
                if (index == 0 && stage.startMinutes != null) {
                    TextButton(onClick = { onChange(stage.copy(startMinutes = null)) }) { Text("Use day start") }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }
        }
        note?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        if (stage.style == StageStyle.UNLOCK_INTERVAL) {
            FlowRow(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                Text("Repeat every", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(12.dp))
                NumberField(
                    value = stage.intervalMinutes,
                    onValue = { onChange(stage.copy(intervalMinutes = it)) },
                    description = "Stage ${index + 1} repeats every this many minutes",
                    maxDigits = 3,
                    isError = error != null && error.contains("repeat every"),
                )
                Spacer(Modifier.width(12.dp))
                Text("min", style = MaterialTheme.typography.bodyLarge)
            }
        }
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp).semantics { error(it) })
        }
    }
}

/**
 * Holds the typed text so the field can be emptied while editing; an empty field
 * reports 0, which validation then rejects where 0 is not allowed.
 */
@Composable
private fun NumberField(value: Int, onValue: (Int) -> Unit, description: String, maxDigits: Int, isError: Boolean) {
    var text by remember { mutableStateOf(value.toString()) }
    if ((text.toIntOrNull() ?: 0) != value) text = value.toString()
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            val digits = v.filter(Char::isDigit).take(maxDigits)
            text = digits
            onValue(digits.toIntOrNull() ?: 0)
        },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(96.dp).semantics { contentDescription = description },
    )
}
