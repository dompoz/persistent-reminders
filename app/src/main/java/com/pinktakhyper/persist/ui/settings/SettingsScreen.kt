package com.pinktakhyper.persist.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.data.Settings
import com.pinktakhyper.persist.engine.Labels
import com.pinktakhyper.persist.ui.common.TimePickerDialog
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    version: String,
    onDayStart: (Int) -> Unit,
    onSnooze: (Int) -> Unit,
    onDefaultShowLater: (Boolean) -> Unit,
    onDefaultNonSwipeable: (Boolean) -> Unit,
    onAutoArchive: (Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    onOpenWelcome: () -> Unit,
    contentPadding: PaddingValues,
) {
    var pickDayStart by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 24.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp).semantics { heading() })

        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClickLabel = "Change day start") { pickDayStart = true }.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Day start", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Stages without a time start here, and unfinished reminders become Missed at this time. Changes apply to reminders that aren't finished yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(settings.dayStart.format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text("Snooze length", style = MaterialTheme.typography.bodyLarge)
            Text("Used by the Snooze button on pop-up notifications.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60, 120).forEach { m ->
                    FilterChip(
                        selected = settings.snoozeMinutes == m,
                        onClick = { onSnooze(m) },
                        label = { Text(Labels.duration(m)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SwitchRow(
            "Archive finished tasks",
            "Moves one-off tasks, and tasks with an end date, to Archived once their last day is over.",
            settings.autoArchiveFinished,
            onAutoArchive,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            "Notification defaults",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
        )
        Text(
            "Each task can override these in its own settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        SwitchRow("Show a Later button", "Hides the notification until the next nudge without marking it done.", settings.defaultShowLater, onDefaultShowLater)
        SwitchRow("Can't be swiped away", "Only Done or Later clear it.", settings.defaultNonSwipeable, onDefaultNonSwipeable)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onOpenSetup).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Setup checklist", style = MaterialTheme.typography.bodyLarge)
                Text("Phone settings that keep reminders reliable.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onOpenWelcome).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Show welcome again", style = MaterialTheme.typography.bodyLarge)
                Text("Walk through setting up a reminder, step by step.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            "Bindii $version",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
    if (pickDayStart) {
        TimePickerDialog(settings.dayStart, "Day start", { t -> onDayStart(t.hour * 60 + t.minute) }, { pickDayStart = false })
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
