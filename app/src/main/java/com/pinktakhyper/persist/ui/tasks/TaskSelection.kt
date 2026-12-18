package com.pinktakhyper.persist.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.domain.Task
import com.pinktakhyper.persist.domain.TaskState

/** The tasks picked on the Tasks tab; empty means the list is not in selection mode. */
@Stable
class TaskSelection(initial: Set<Long> = emptySet()) {
    var ids by mutableStateOf(initial)
        private set

    val active: Boolean get() = ids.isNotEmpty()

    operator fun contains(id: Long) = id in ids
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
    fun select(more: Collection<Long>) { ids = ids + more }
    fun deselect(less: Collection<Long>) { ids = ids - less.toSet() }
    fun clear() { ids = emptySet() }

    /** Drops ids of tasks that no longer exist (deleted elsewhere). */
    fun retain(existing: Collection<Long>) {
        val kept = ids.intersect(existing.toSet())
        if (kept.size != ids.size) ids = kept
    }

    companion object {
        val Saver = Saver<TaskSelection, LongArray>(
            save = { it.ids.toLongArray() },
            restore = { TaskSelection(it.toSet()) },
        )
    }
}

@Composable
fun rememberTaskSelection(): TaskSelection = rememberSaveable(saver = TaskSelection.Saver) { TaskSelection() }

class TaskSelectionActions(
    val onSetState: (List<Task>, TaskState) -> Unit,
    val onAskDelete: (List<Task>) -> Unit,
    val onDuplicate: (Task) -> Unit,
    val onEdit: (Task) -> Unit,
)

/** Takes the navigation bar's place while tasks are selected, so the actions sit under the thumb. */
@Composable
fun TaskSelectionBar(selected: List<Task>, actions: TaskSelectionActions) {
    val states = selected.map { it.state }.toSet()
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(80.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (TaskState.ACTIVE in states) {
                BarAction("Pause", Icons.Rounded.Pause, Modifier.weight(1f)) { actions.onSetState(selected.filter { it.state == TaskState.ACTIVE }, TaskState.PAUSED) }
            }
            if (TaskState.PAUSED in states) {
                BarAction("Resume", Icons.Rounded.PlayArrow, Modifier.weight(1f)) { actions.onSetState(selected.filter { it.state == TaskState.PAUSED }, TaskState.ACTIVE) }
            }
            if (states.any { it != TaskState.ARCHIVED }) {
                BarAction("Archive", Icons.Rounded.Inventory2, Modifier.weight(1f)) { actions.onSetState(selected.filter { it.state != TaskState.ARCHIVED }, TaskState.ARCHIVED) }
            }
            if (TaskState.ARCHIVED in states) {
                BarAction("Restore", Icons.Rounded.Unarchive, Modifier.weight(1f)) { actions.onSetState(selected.filter { it.state == TaskState.ARCHIVED }, TaskState.ACTIVE) }
            }
            BarAction("Delete", Icons.Rounded.Delete, Modifier.weight(1f), tint = MaterialTheme.colorScheme.error) { actions.onAskDelete(selected) }
            selected.singleOrNull()?.let { task ->
                var open by remember { mutableStateOf(false) }
                Box(Modifier.weight(1f)) {
                    BarAction("More", Icons.Rounded.MoreVert, Modifier.fillMaxWidth()) { open = true }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { open = false; actions.onEdit(task) },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            onClick = { open = false; actions.onDuplicate(task) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BarAction(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun DeleteTasksDialog(tasks: List<Task>, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val single = tasks.singleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (single != null) "Delete task?" else "Delete ${tasks.size} tasks?") },
        text = {
            Text(
                when {
                    single != null -> "This deletes ${single.name} and all of its history. This can't be undone."
                    tasks.size <= 3 -> "This deletes ${joinNames(tasks.map { it.name })}, along with all of their history. This can't be undone."
                    else -> "This deletes ${tasks.size} tasks and all of their history. This can't be undone."
                },
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Snackbar text after a bulk state change, e.g. "Lexapro paused" or "3 tasks archived". */
fun stateChangeMessage(tasks: List<Task>, state: TaskState, from: TaskState?): String {
    val verb = when (state) {
        TaskState.PAUSED -> "paused"
        TaskState.ARCHIVED -> "archived"
        TaskState.ACTIVE -> if (from == TaskState.ARCHIVED) "restored" else "resumed"
    }
    val subject = tasks.singleOrNull()?.name ?: "${tasks.size} tasks"
    return "$subject $verb"
}

private fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
}
