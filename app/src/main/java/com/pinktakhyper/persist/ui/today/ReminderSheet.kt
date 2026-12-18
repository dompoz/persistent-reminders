package com.pinktakhyper.persist.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.data.EventEntity
import com.pinktakhyper.persist.data.EventType
import com.pinktakhyper.persist.data.starts
import com.pinktakhyper.persist.domain.DisplayStatus
import com.pinktakhyper.persist.domain.Planner
import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.engine.Labels
import com.pinktakhyper.persist.ui.common.Pictogram
import com.pinktakhyper.persist.ui.common.styleIcon
import java.time.Instant
import java.time.ZoneId

data class SheetActions(
    val onDone: (Long) -> Unit,
    val onSkip: (Long) -> Unit,
    val onSnooze: (Long, Int) -> Unit,
    val onEndSnooze: (Long) -> Unit,
    val onUndo: (Long) -> Unit,
    val onEditTask: (Long) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderSheet(app: PersistApp, reminderId: Long, actions: SheetActions, onDismiss: () -> Unit) {
    val reminder by remember(reminderId) { app.repository.reminder(reminderId) }.collectAsState(initial = null)
    val events by remember(reminderId) { app.repository.events(reminderId) }.collectAsState(initial = emptyList())
    val r = reminder
    val task by remember(r?.taskId) { app.repository.task(r?.taskId ?: -1) }.collectAsState(initial = null)
    val zone = ZoneId.systemDefault()
    var chooseSnooze by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        if (r == null || task == null) {
            Spacer(Modifier.heightIn(min = 120.dp))
            return@ModalBottomSheet
        }
        val t = task!!
        val now = Instant.now()
        val status = TodayModel.displayStatus(r, now)
        val starts = r.starts
        val current = Planner.currentStageIndex(starts, now)
        val stage = t.stages.getOrNull(current)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(t.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(
                TodayModel.statusText(r, status, zone, stage),
                style = MaterialTheme.typography.titleMedium,
                color = if (status == DisplayStatus.MISSED) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (t.notes.isNotBlank()) {
                Text(t.notes, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
            }

            FlowRow(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (status) {
                    DisplayStatus.UPCOMING -> OutlinedButton(onClick = { actions.onSkip(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip") }
                    DisplayStatus.ACTIVE, DisplayStatus.DISMISSED -> {
                        Button(onClick = { actions.onDone(r.id); onDismiss() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
                        if (stage != null && stage.style != StageStyle.QUIET) {
                            OutlinedButton(onClick = { chooseSnooze = !chooseSnooze }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Snooze…") }
                        }
                        OutlinedButton(onClick = { actions.onSkip(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip") }
                    }
                    DisplayStatus.SNOOZED -> {
                        Button(onClick = { actions.onDone(r.id); onDismiss() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done") }
                        OutlinedButton(onClick = { actions.onEndSnooze(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("End snooze") }
                        OutlinedButton(onClick = { actions.onSkip(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip") }
                    }
                    DisplayStatus.DONE, DisplayStatus.SKIPPED -> OutlinedButton(onClick = { actions.onUndo(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Undo") }
                    DisplayStatus.MISSED -> Button(onClick = { actions.onDone(r.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Mark done") }
                }
            }
            if (chooseSnooze) {
                Text("Snooze for", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 120).forEach { m ->
                        OutlinedButton(onClick = { actions.onSnooze(r.id, m); chooseSnooze = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(Labels.duration(m))
                        }
                    }
                }
            }

            SheetHeading("Plan")
            t.stages.forEachIndexed { i, st ->
                val isCurrent = i == current && status != DisplayStatus.DONE && status != DisplayStatus.SKIPPED && status != DisplayStatus.MISSED
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Pictogram(styleIcon(st.style), size = 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        starts.getOrNull(i)?.let { Labels.time(it, zone) } ?: "",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.widthIn(min = 64.dp).padding(end = 12.dp),
                    )
                    Text(
                        Labels.styleName(st.style) + if (st.style == StageStyle.UNLOCK_INTERVAL) ", every ${Labels.duration(st.intervalMinutes)}" else "",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal),
                        modifier = Modifier.weight(1f),
                    )
                    if (isCurrent) Text("Now", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 12.dp))
                }
            }
            Text(
                "Missed if not done by ${Labels.time(Instant.ofEpochMilli(r.cutoff), zone)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            SheetHeading("History")
            if (events.isEmpty()) {
                Text("Nothing yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            events.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(
                        Labels.time(Instant.ofEpochMilli(e.at), zone),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.widthIn(min = 64.dp).padding(end = 12.dp),
                    )
                    Text(describe(e, t.stages.map { it.style }, zone), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            TextButton(onClick = { actions.onEditTask(t.id) }, modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp)) {
                Text(if (t.schedule.kind == ScheduleKind.ONE_OFF) "Edit task" else "Edit task and its plan")
            }
        }
    }
}

@Composable
private fun SheetHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 24.dp, bottom = 6.dp).semantics { heading() },
    )
}

private fun describe(e: EventEntity, styles: List<StageStyle>, zone: ZoneId): String {
    val type = runCatching { EventType.valueOf(e.type) }.getOrNull()
    return when (type) {
        EventType.STAGE_STARTED -> {
            val style = styles.getOrNull(e.detail?.toInt() ?: -1)
            "Stage ${(e.detail ?: 0) + 1} started" + (style?.let { ": ${Labels.styleName(it)}" } ?: "")
        }
        EventType.POPPED -> if (e.count > 1) "Popped up ${e.count} times" else "Popped up"
        EventType.SWIPED -> "Dismissed (swiped away), not done"
        EventType.LATER -> "Later"
        EventType.SNOOZED -> "Snoozed until ${e.detail?.let { Labels.time(Instant.ofEpochMilli(it), zone) } ?: ""}"
        EventType.SNOOZE_ENDED -> "Snooze ended"
        EventType.DONE -> "Done"
        EventType.DONE_LATE -> "Done late"
        EventType.UNDONE -> "Undone"
        EventType.REOPENED -> "Reopened (start time moved later)"
        EventType.SKIPPED -> "Skipped"
        EventType.MISSED -> "Missed"
        null -> e.type
    }
}

