package com.pinktakhyper.persist.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pinktakhyper.persist.PersistApp
import kotlinx.coroutines.launch

object Receivers {
    const val ACTION_WAKE = "com.pinktakhyper.persist.WAKE"
    const val ACTION_WATCHDOG = "com.pinktakhyper.persist.WATCHDOG"
    const val ACTION_DONE = "com.pinktakhyper.persist.DONE"
    const val ACTION_LATER = "com.pinktakhyper.persist.LATER"
    const val ACTION_SNOOZE = "com.pinktakhyper.persist.SNOOZE"
    const val ACTION_DELETED = "com.pinktakhyper.persist.DELETED"
    const val EXTRA_REMINDER = "reminder"

    fun alarmIntent(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, code,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun actionIntent(context: Context, action: String, reminderId: Long): PendingIntent {
        val slot = when (action) {
            ACTION_DONE -> 0
            ACTION_LATER -> 1
            ACTION_SNOOZE -> 2
            else -> 3
        }
        val code = (reminderId * 4 + slot).toInt()
        return PendingIntent.getBroadcast(
            context, code,
            Intent(context, ActionReceiver::class.java).setAction(action).putExtra(EXTRA_REMINDER, reminderId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

private fun BroadcastReceiver.runAsync(context: Context, block: suspend (PersistApp) -> Unit) {
    val app = context.applicationContext as PersistApp
    val pending = goAsync()
    app.scope.launch {
        try {
            block(app)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) { app ->
        val trigger = if (intent.action == Receivers.ACTION_WATCHDOG) Trigger.WATCHDOG else Trigger.ALARM
        app.engine.reconcile(trigger)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = runAsync(context) { app ->
        val id = intent.getLongExtra(Receivers.EXTRA_REMINDER, -1)
        if (id < 0) return@runAsync
        when (intent.action) {
            Receivers.ACTION_DONE -> app.engine.done(id)
            Receivers.ACTION_LATER -> app.engine.later(id)
            Receivers.ACTION_SNOOZE -> app.engine.snooze(id, app.settings.current().snoozeMinutes)
            Receivers.ACTION_DELETED -> app.engine.swiped(id)
        }
    }
}

/** Boot, app update, clock and time-zone changes, exact-alarm permission granted. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        runAsync(context) { app -> app.engine.reconcile(Trigger.BOOT) }
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
