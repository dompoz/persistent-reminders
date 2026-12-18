package com.pinktakhyper.persist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.pinktakhyper.persist.engine.Trigger
import com.pinktakhyper.persist.ui.PersistRoot
import com.pinktakhyper.persist.ui.theme.PersistTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val openReminder = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            PersistTheme {
                PersistRoot(
                    app = application as PersistApp,
                    openReminder = openReminder.value,
                    onReminderOpened = { openReminder.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        val app = application as PersistApp
        // Also catches exact-alarm permission revocation, which sends no broadcast.
        app.scope.launch { app.engine.reconcile(Trigger.APP) }
    }

    private fun handle(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_REMINDER, -1L) ?: -1L
        if (id > 0) openReminder.value = id
        intent?.removeExtra(EXTRA_REMINDER)
    }

    companion object {
        const val EXTRA_REMINDER = "open_reminder"
    }
}
