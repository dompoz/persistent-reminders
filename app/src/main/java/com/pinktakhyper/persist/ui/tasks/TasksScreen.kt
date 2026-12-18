package com.pinktakhyper.persist.ui.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState
import com.pinktakhyper.persist.ui.common.Pictogram
import com.pinktakhyper.persist.ui.common.styleIcon
import com.pinktakhyper.persist.ui.theme.Band

@Composable
fun TasksScreen(
    tasks: List<Task>?,
    selection: TaskSelection,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    contentPadding: PaddingValues,
) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val all = tasks.orEmpty()
    val active = all.filter { it.state == TaskState.ACTIVE }
    val paused = all.filter { it.state == TaskState.PAUSED }
    val archived = all.filter { it.state == TaskState.ARCHIVED }
    val visible = active + paused + if (showArchived) archived else emptyList()
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(tasks) { if (tasks != null) selection.retain(tasks.map { it.id }) }
    BackHandler(enabled = selection.active) { selection.clear() }

    val onTap: (Task) -> Unit = { task -> if (selection.active) selection.toggle(task.id) else onOpen(task.id) }
    val onLongPress: (Task) -> Unit = { task ->
        if (!selection.active) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        selection.toggle(task.id)
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = contentPadding.calculateTopPadding()),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 96.dp),
    ) {
        item(key = "header") {
            if (selection.active) {
                SelectionHeader(
                    count = selection.ids.size,
                    allSelected = visible.all { it.id in selection },
                    onClose = { selection.clear() },
                    onSelectAll = { selection.select(visible.map { it.id }) },
                    onDeselectAll = { selection.clear() },
                )
            } else {
                Text(
                    "Tasks",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.heightIn(min = 56.dp).padding(start = 20.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
                )
            }
        }
        if (tasks != null && active.isEmpty() && paused.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No tasks yet", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "A task is something you want to be reminded of, like taking a pill. Choose when it happens and how hard Bindii should nag until you mark it done.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                    )
                    Button(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) { Text("Add task") }
                }
            }
        }
        items(active, key = { it.id }) {
            TaskRow(it, selection.active, it.id in selection, onTap, onLongPress, Modifier.animateItem())
        }
        if (paused.isNotEmpty()) {
            item(key = "paused-label") {
                Label("Paused", if (selection.active) paused else null, selection, Modifier.animateItem())
            }
            items(paused, key = { it.id }) {
                TaskRow(it, selection.active, it.id in selection, onTap, onLongPress, Modifier.animateItem())
            }
        }
        if (archived.isNotEmpty()) {
            item(key = "archived-toggle") {
                ArchivedToggle(
                    count = archived.size,
                    expanded = showArchived,
                    onToggle = {
                        // Hidden tasks are never acted on, so collapsing drops them from the selection.
                        if (showArchived) selection.deselect(archived.map { it.id })
                        showArchived = !showArchived
                    },
                    sectionSelect = if (selection.active && showArchived) archived else null,
                    selection = selection,
                    modifier = Modifier.animateItem(),
                )
            }
            if (showArchived) {
                items(archived, key = { it.id }) {
                    TaskRow(it, selection.active, it.id in selection, onTap, onLongPress, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun SelectionHeader(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 8.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Stop selecting") }
        Text(
            "$count selected",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        if (allSelected) {
            TextButton(onClick = onDeselectAll) { Text("Deselect all") }
        } else {
            TextButton(onClick = onSelectAll) { Text("Select all") }
        }
    }
}

@Composable
private fun SectionSelectButton(section: List<Task>, selection: TaskSelection) {
    val ids = section.map { it.id }
    val all = ids.all { it in selection }
    TextButton(onClick = { if (all) selection.deselect(ids) else selection.select(ids) }) {
        Text(if (all) "Deselect" else "Select all")
    }
}

@Composable
private fun Label(text: String, sectionSelect: List<Task>?, selection: TaskSelection, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (sectionSelect != null) SectionSelectButton(sectionSelect, selection)
    }
}

@Composable
private fun ArchivedToggle(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    sectionSelect: List<Task>?,
    selection: TaskSelection,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = if (expanded) "Hide archived" else "Show archived", onClick = onToggle)
            .padding(start = 20.dp, end = if (sectionSelect != null) 12.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text("Archived ($count)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (sectionSelect != null) {
            SectionSelectButton(sectionSelect, selection)
        } else {
            Text(if (expanded) "Hide" else "Show", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TaskRow(
    task: Task,
    selecting: Boolean,
    selected: Boolean,
    onTap: (Task) -> Unit,
    onLongPress: (Task) -> Unit,
    modifier: Modifier = Modifier,
) {
    val muted = task.state != TaskState.ACTIVE
    val ground by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "row selection",
    )
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(ground)
                .heightIn(min = 72.dp)
                .combinedClickable(
                    role = if (selecting) Role.Checkbox else null,
                    onClickLabel = when {
                        !selecting -> "Edit ${task.name}"
                        selected -> "Deselect"
                        else -> "Select"
                    },
                    onClick = { onTap(task) },
                    onLongClickLabel = if (selecting) null else "Select",
                    onLongClick = { onLongPress(task) },
                )
                .semantics {
                    if (selecting) {
                        toggleableState = ToggleableState(selected)
                        stateDescription = if (selected) "Selected" else "Not selected"
                    }
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (selected) {
                Pictogram(Icons.Rounded.Check, container = Band.colors.ground, content = Band.colors.ink)
            } else {
                Pictogram(styleIcon(task.stages.lastOrNull()?.style))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    task.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (muted && !selected) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(TaskSummary.schedule(task), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(TaskSummary.plan(task), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!selecting) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}
