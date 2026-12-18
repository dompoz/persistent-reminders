package com.pinktakhyper.persist.ui.setup

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    firstRun: Boolean,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(SetupChecks.status(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) status = SetupChecks.status(context) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = SetupChecks.status(context)
        if (!it) context.launch(SetupChecks.notificationSettings(context))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (firstRun) "Set up Bindii" else "Setup checklist") },
                navigationIcon = {
                    if (!firstRun) IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Text(
                "Bindii needs a few phone settings to pop up reliably, even after the phone has been locked for hours.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Item(
                done = status.notifications,
                title = "Allow notifications",
                need = "Required",
                body = "Without this, no reminder can appear.",
                action = "Allow",
            ) {
                if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.launch(SetupChecks.notificationSettings(context))
            }
            Item(
                done = status.exactAlarms,
                title = "Allow precise alarms",
                need = "Strongly recommended",
                body = "Lets each stage start on time. Without it, Android may start stages up to an hour late (pop-ups on unlock still follow the clock).",
                action = "Open setting",
            ) { context.launch(SetupChecks.exactAlarmSettings(context)) }
            Item(
                done = status.batteryUnrestricted,
                title = "Don't optimise battery for Bindii",
                need = "Strongly recommended",
                body = "Opens Bindii's battery page. Tap the arrow beside Allow background usage and choose Unrestricted. Leaving it on the default, Optimised, can still stop Bindii in the background.",
                action = "Open setting",
            ) { context.launch(SetupChecks.appBatterySettings(context), SetupChecks.batterySettings(), SetupChecks.appDetails(context)) }
            Item(
                done = status.dndBypass,
                title = "Pop up during Do Not Disturb",
                need = "Optional",
                body = "Turn on Override Do Not Disturb for Pop-up reminders. Quiet reminders stay quiet.",
                action = "Open setting",
            ) { context.launch(SetupChecks.urgentChannelSettings(context)) }

            if (firstRun) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp).heightIn(min = 52.dp)) {
                    Text("Continue")
                }
                Text(
                    "You can come back to this from Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
    }
}

private fun Context.launch(vararg intents: Intent) {
    for (intent in intents) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}

@Composable
private fun StateMark(done: Boolean) {
    Box(
        Modifier
            .size(28.dp)
            .background(if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Item(done: Boolean, title: String, need: String, body: String, action: String, onAction: () -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).semantics(mergeDescendants = true) {
                stateDescription = if (done) "Done" else "Not done"
            },
            verticalAlignment = Alignment.Top,
        ) {
            StateMark(done)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(if (done) "Done" else need, style = MaterialTheme.typography.labelLarge, color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                if (!done) {
                    OutlinedButton(onClick = onAction, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text(action) }
                }
            }
        }
    }
}
