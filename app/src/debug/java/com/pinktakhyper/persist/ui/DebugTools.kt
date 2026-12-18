package com.pinktakhyper.persist.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.debug.SampleTasks
import kotlinx.coroutines.launch

object DebugTools {
    fun panel(app: PersistApp): (@Composable () -> Unit) = {
        val scope = rememberCoroutineScope()
        var message by remember { mutableStateOf<String?>(null) }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable {
                    scope.launch {
                        val n = SampleTasks.load(app)
                        message = "Added $n sample tasks"
                    }
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text("Load sample tasks", style = MaterialTheme.typography.bodyLarge)
            Text(
                message ?: "Debug build only. Adds the nine example tasks from the handover.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
