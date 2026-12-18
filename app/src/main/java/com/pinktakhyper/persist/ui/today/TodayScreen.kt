package com.pinktakhyper.persist.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.domain.DisplayStatus
import com.pinktakhyper.persist.engine.Labels
import com.pinktakhyper.persist.ui.common.DoneIcon
import com.pinktakhyper.persist.ui.common.Pictogram
import com.pinktakhyper.persist.ui.common.SnoozeIcon
import com.pinktakhyper.persist.ui.common.styleIcon
import com.pinktakhyper.persist.ui.theme.Band
import com.pinktakhyper.persist.ui.theme.TimeStyle
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class TodayActions(
    val onDone: (Long) -> Unit,
    val onLater: (Long) -> Unit,
    val onSnooze: (Long) -> Unit,
    val onOpen: (Long) -> Unit,
    val onPrevDay: () -> Unit,
    val onNextDay: () -> Unit,
    val onPickDay: () -> Unit,
    val onToday: () -> Unit,
    val onAddTask: () -> Unit,
    val onOpenSetup: () -> Unit,
)

@Composable
fun TodayScreen(
    state: TodayState,
    snoozeLabel: String,
    banner: String?,
    actions: TodayActions,
    contentPadding: PaddingValues,
) {
    val zone = ZoneId.systemDefault()
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    val content = state.content
    val lead = content.active.firstOrNull()
    val rest = content.active.drop(1)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding()),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 24.dp),
    ) {
        item(key = "header") {
            DayHeader(state, actions, Modifier)
        }
        if (banner != null) {
            item(key = "banner") { Banner(banner, actions.onOpenSetup) }
        }
        if (state.loaded && content.isEmpty) {
            item(key = "empty") { EmptyDay(state, actions.onAddTask) }
        }
        if (lead != null) {
            item(key = "lead-${lead.id}") {
                LeadBand(lead, snoozeLabel, actions, Modifier.animateItem(fadeInSpec = tween(250), fadeOutSpec = tween(200)))
            }
        }
        items(rest, key = { "band-${it.id}" }) { item ->
            CompactBand(
                item = item,
                expanded = expanded == item.id,
                onToggle = { expanded = if (expanded == item.id) null else item.id },
                snoozeLabel = snoozeLabel,
                actions = actions,
                modifier = Modifier.animateItem(fadeInSpec = tween(250), fadeOutSpec = tween(200)),
            )
        }
        if (content.upcoming.isNotEmpty()) {
            item(key = "h-up") { SectionLabel(if (state.isToday) "Later today" else "Scheduled") }
            items(content.upcoming, key = { "up-${it.id}" }) { ReminderRow(it, zone, actions.onOpen, Modifier.animateItem()) }
        }
        if (content.finished.isNotEmpty()) {
            item(key = "h-fin") { SectionLabel(if (state.isToday) "Done" else "Finished") }
            items(content.finished, key = { "fin-${it.id}" }) { ReminderRow(it, zone, actions.onOpen, Modifier.animateItem()) }
        }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM")

@Composable
private fun DayHeader(state: TodayState, actions: TodayActions, modifier: Modifier) {
    val title = when (state.day) {
        state.today -> "Today"
        state.today.minusDays(1) -> "Yesterday"
        state.today.plusDays(1) -> "Tomorrow"
        else -> state.day.format(DateTimeFormatter.ofPattern("EEE d MMM"))
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onPrevDay) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
        }
        Column(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = "Choose a day", role = Role.Button, onClick = actions.onPickDay)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(state.day.format(dayFormat), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = actions.onNextDay) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
        }
    }
    if (!state.isToday) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = actions.onToday) { Text("Back to today") }
        }
    }
}

@Composable
private fun Banner(text: String, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .clickable(onClick = onOpen, role = Role.Button)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        Text("Fix", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

@Composable
private fun LeadBand(item: ReminderItem, snoozeLabel: String, actions: TodayActions, modifier: Modifier = Modifier) {
    val ink = Band.colors.ink
    Column(
        modifier
            .fillMaxWidth()
            .background(Band.colors.ground)
            .clickable(onClickLabel = "Open details", onClick = { actions.onOpen(item.id) })
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp)
            .animateContentSize(tween(250, easing = FastOutSlowInEasing)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pictogram(if (item.status == DisplayStatus.SNOOZED) SnoozeIcon else styleIcon(item.stage?.style))
            Spacer(Modifier.width(12.dp))
            Text(
                (if (item.status == DisplayStatus.ACTIVE) "Now" else item.statusText) + " · due ${Labels.time(item.scheduledAt, ZoneId.systemDefault())}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ink,
            )
        }
        Text(
            item.taskName,
            style = MaterialTheme.typography.displaySmall,
            color = ink,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
        )
        item.stageLine?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = ink) }
        BandActions(item, snoozeLabel, actions, big = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BandActions(item: ReminderItem, snoozeLabel: String, actions: TodayActions, big: Boolean) {
    val ink = if (big) Band.colors.ink else MaterialTheme.colorScheme.onPrimaryContainer
    val height = if (big) 52.dp else 48.dp
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = { actions.onDone(item.id) },
            modifier = Modifier.weight(1f).widthIn(min = 140.dp).heightIn(min = height),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary),
        ) {
            Icon(DoneIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Done", style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        if (item.canSnooze && item.status != DisplayStatus.SNOOZED) {
            OutlinedButton(
                onClick = { actions.onSnooze(item.id) },
                modifier = Modifier.heightIn(min = height),
                border = androidx.compose.foundation.BorderStroke(2.dp, ink),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
            ) { Text(snoozeLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1) }
        }
        if (item.showLater && item.status != DisplayStatus.SNOOZED) {
            TextButton(
                onClick = { actions.onLater(item.id) },
                modifier = Modifier.heightIn(min = height),
                colors = ButtonDefaults.textButtonColors(contentColor = ink),
            ) { Text("Later", maxLines = 1) }
        }
    }
}

@Composable
private fun CompactBand(
    item: ReminderItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    snoozeLabel: String,
    actions: TodayActions,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .animateContentSize(tween(220, easing = FastOutSlowInEasing)),
    ) {
        HorizontalDivider(color = ink.copy(alpha = 0.12f))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClickLabel = if (expanded) "Collapse" else "Expand", onClick = onToggle)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pictogram(if (item.status == DisplayStatus.SNOOZED) SnoozeIcon else styleIcon(item.stage?.style), size = 28.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.taskName, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "Due ${Labels.time(item.scheduledAt, ZoneId.systemDefault())} · ${item.statusText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink,
                )
            }
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = ink)
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
                item.stageLine?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = ink) }
                BandActions(item, snoozeLabel, actions, big = false)
                TextButton(
                    onClick = { actions.onOpen(item.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = ink),
                ) {
                    Text("Details")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 6.dp).semantics { heading() },
    )
}

@Composable
fun ReminderRow(item: ReminderItem, zone: ZoneId, onOpen: (Long) -> Unit, modifier: Modifier = Modifier) {
    val final = item.status == DisplayStatus.DONE || item.status == DisplayStatus.SKIPPED
    val nameColor = if (final) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val statusColor = when (item.status) {
        DisplayStatus.MISSED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClickLabel = "Open details", enabled = item.id > 0, onClick = { onOpen(item.id) })
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                Labels.time(item.scheduledAt, zone),
                style = TimeStyle,
                color = nameColor,
                modifier = Modifier.widthIn(min = 64.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.taskName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = nameColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.status == DisplayStatus.MISSED) {
                        Text(
                            "Missed",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.tertiaryContainer, androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    } else {
                        if (item.status == DisplayStatus.DONE) {
                            Icon(DoneIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(item.statusText, style = MaterialTheme.typography.bodyMedium, color = statusColor)
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(start = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptyDay(state: TodayState, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Nothing scheduled", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (state.isPast) "No reminders were due this day." else "Add a task and its reminders will show up here.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        )
        if (!state.isPast) {
            Button(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) { Text("Add task") }
        }
    }
}
