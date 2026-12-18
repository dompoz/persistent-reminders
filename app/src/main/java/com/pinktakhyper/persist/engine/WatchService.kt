package com.pinktakhyper.persist.engine

import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.pinktakhyper.persist.MainActivity
import com.pinktakhyper.persist.PersistApp
import com.pinktakhyper.persist.R
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Keeps the process alive while a reminder is in an unlock stage so a runtime receiver can
 * see unlocks (ACTION_USER_PRESENT cannot be received from the manifest) and so the
 * repeat timer can run while the screen is on.
 */
class WatchService : Service() {
    data class State(val needed: Boolean, val activeCount: Int, val nextTickAt: Instant?)

    private val handler = Handler(Looper.getMainLooper())
    private var lastUnlockAt = 0L
    private var shownCount = -1

    private val tick = Runnable { reconcile(Trigger.INTERVAL) }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> {
                    val now = SystemClock.elapsedRealtime()
                    // The system delivers USER_PRESENT twice within ~1 s on some builds.
                    if (now - lastUnlockAt < UNLOCK_DEBOUNCE_MS) return
                    lastUnlockAt = now
                    reconcile(Trigger.UNLOCK)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    handler.removeCallbacks(tick)
                    reconcile(Trigger.SCREEN_OFF)
                }
                // Waking the screen before the keyguard has engaged (lock delay, Smart Lock)
                // unlocks without USER_PRESENT; re-arm the repeat timer.
                Intent.ACTION_SCREEN_ON -> reconcile(Trigger.APP)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Channels.ensure(this)
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(desired.activeCount), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (e: Exception) {
            Log.e(TAG, "watcher could not enter the foreground", e)
            startBlocked = true
            stopSelf()
            return
        }
        startBlocked = false
        instance = this
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Restarted by the system after the process was killed: [desired] is lost, so let
            // the engine decide (it calls back into [apply]).
            reconcile(Trigger.WATCHDOG)
        } else {
            apply()
        }
        return START_STICKY
    }

    /** Bring the service in line with [desired]; always runs on the main thread. */
    fun apply() {
        handler.post {
            if (instance !== this) return@post
            val want = desired
            if (!want.needed) {
                instance = null
                handler.removeCallbacksAndMessages(null)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@post
            }
            if (want.activeCount != shownCount) {
                shownCount = want.activeCount
                getSystemService(android.app.NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(want.activeCount))
            }
            handler.removeCallbacks(tick)
            want.nextTickAt?.let { at ->
                handler.postDelayed(tick, maxOf(500L, at.toEpochMilli() - System.currentTimeMillis()))
            }
        }
    }

    private fun reconcile(trigger: Trigger) {
        val app = application as PersistApp
        app.scope.launch { app.engine.reconcile(trigger) }
    }

    private fun buildNotification(count: Int) = NotificationCompat.Builder(this, Channels.WATCH)
        // Android requires a small icon and promotes a foreground-service notification to a
        // visible one. A fully transparent icon leaves a blank gap on some OEM status bars,
        // so the icon is a small, half-transparent Bindii mark instead.
        .setSmallIcon(R.drawable.ic_stat_watcher)
        .setContentTitle("Watching for unlock")
        .setContentText(
            if (count == 1) "1 reminder will pop up when you unlock"
            else "$count reminders will pop up when you unlock",
        )
        .setOngoing(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        .build()

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: IllegalArgumentException) {
        }
        val wasCurrent = instance === this
        if (wasCurrent) instance = null
        super.onDestroy()
        // Stopped by the system while still needed: ask the engine to start a fresh one.
        if (wasCurrent && desired.needed) reconcile(Trigger.WATCHDOG)
    }

    companion object {
        const val NOTIFICATION_ID = Int.MAX_VALUE
        const val UNLOCK_DEBOUNCE_MS = 2000L

        @Volatile
        var instance: WatchService? = null

        /** Latest decision from the engine; the service converges on it. */
        @Volatile
        var desired: State = State(false, 0, null)

        /** True when Android refused the last attempt to start the watcher. */
        @Volatile
        var startBlocked: Boolean = false
    }
}
