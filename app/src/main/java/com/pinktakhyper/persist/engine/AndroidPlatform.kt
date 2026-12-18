package com.pinktakhyper.persist.engine

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pinktakhyper.persist.MainActivity
import com.pinktakhyper.persist.R
import com.pinktakhyper.persist.domain.StageStyle
import java.time.Instant

const val TAG = "Persist"

object Channels {
    const val QUIET = "quiet"
    const val URGENT = "urgent"
    const val WATCH = "watcher"

    fun ensure(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(QUIET, "Quiet reminders", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Reminders in a Quiet stage. No sound, no pop-up."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(URGENT, "Pop-up reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders that pop up on unlock. Turn on Override Do Not Disturb here to see them during Do Not Disturb."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(WATCH, "Watching for unlock", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Shown while Bindii is waiting for you to unlock the phone. Required by Android."
                setShowBadge(false)
            },
        )
    }
}

class AndroidPlatform(private val context: Context) : Platform {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    /**
     * SystemUI shows one heads-up at a time and drops some when several arrive together
     * ("avalanche" throttling). Pops are therefore spaced: every notice is in the shade at
     * once, and each gets its own heads-up in turn.
     */
    // All notification state below is touched only on the main thread (see [onMain]), so
    // posts, cancels and the queue can never interleave.
    private val popQueue = ArrayDeque<ReminderNotice>()
    private var lastPopAt = 0L
    private val drain = object : Runnable {
        override fun run() {
            val next = popQueue.removeFirstOrNull() ?: return
            val stillShown = isPosted(next.reminderId)
            if (stillShown && isUnlocked()) {
                post(next, alert = true)
                lastPopAt = SystemClock.elapsedRealtime()
            }
            if (popQueue.isNotEmpty()) main.postDelayed(this, if (stillShown) POP_SPACING_MS else 0L)
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private fun isPosted(reminderId: Long) =
        nm.activeNotifications.any { it.tag == NOTIFICATION_TAG && it.id == reminderId.toInt() }

    override fun now(): Instant = Instant.now()

    override fun isUnlocked(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        val km = context.getSystemService(KeyguardManager::class.java)
        return pm.isInteractive && !km.isKeyguardLocked
    }

    override fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    override fun scheduleWake(at: Instant?) {
        val pi = Receivers.alarmIntent(context, Receivers.ACTION_WAKE, 1)
        alarms.cancel(pi)
        if (at == null) return
        val ms = maxOf(at.toEpochMilli(), System.currentTimeMillis() + 1000)
        try {
            if (canScheduleExact()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            }
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    override fun setWatchdog(enabled: Boolean) {
        val pi = Receivers.alarmIntent(context, Receivers.ACTION_WATCHDOG, 2)
        alarms.cancel(pi)
        if (!enabled) return
        val at = System.currentTimeMillis() + WATCHDOG_MS
        try {
            if (canScheduleExact()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    override fun setWatcher(needed: Boolean, activeCount: Int, nextTickAt: Instant?) {
        // The service reads the desired state itself; publishing it first means a start or a
        // stop that is still in flight always ends up matching the latest decision.
        WatchService.desired = WatchService.State(needed, activeCount, nextTickAt)
        val running = WatchService.instance
        if (running != null) {
            running.apply()
            return
        }
        if (!needed) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, WatchService::class.java))
            WatchService.startBlocked = false
        } catch (e: Exception) {
            // Android 12+ refuses background starts outside exempt moments (exact alarm,
            // notification action, boot, visible app). The next exempt entry point retries;
            // Today and setup warn when the phone is set up so that none will come.
            WatchService.startBlocked = true
            Log.w(TAG, "could not start watcher", e)
        }
    }

    override fun visibleReminderIds(): Set<Long> =
        nm.activeNotifications.filter { it.tag == NOTIFICATION_TAG }.map { it.id.toLong() }.toSet()

    override fun show(notice: ReminderNotice, pop: Boolean) = onMain {
        // Any newer notice replaces a queued one for the same reminder.
        val wasQueued = popQueue.removeAll { it.reminderId == notice.reminderId }
        if (!pop) {
            post(notice, alert = false)
            // Keep a pending heads-up, with the new content, unless the update means it should no
            // longer pop (snoozed reminders carry no Snooze action; Quiet ones never pop).
            if (wasQueued && notice.snoozeLabel != null) popQueue.addLast(notice)
            return@onMain
        }
        val now = SystemClock.elapsedRealtime()
        if (popQueue.isEmpty() && now - lastPopAt >= POP_SPACING_MS) {
            post(notice, alert = true)
            lastPopAt = now
            return@onMain
        }
        // Visible in the shade straight away; its heads-up follows in turn.
        popQueue.addLast(notice)
        post(notice, alert = false)
        main.removeCallbacks(drain)
        main.postDelayed(drain, maxOf(0L, POP_SPACING_MS - (now - lastPopAt)))
    }

    /** Last notice posted per reminder, so identical silent updates are skipped. */
    private val posted = HashMap<Long, ReminderNotice>()

    private fun post(notice: ReminderNotice, alert: Boolean) {
        val pop = alert
        val id = notice.reminderId.toInt()
        if (!pop) {
            // Re-posting an unchanged notification silently would cut short a heads-up that is
            // still on screen (e.g. the app resuming right after the unlock pop).
            val same = posted[notice.reminderId] == notice
            val visible = nm.activeNotifications.any { it.tag == NOTIFICATION_TAG && it.id == id }
            if (same && visible) return
        }
        posted[notice.reminderId] = notice
        val channel = if (notice.style == StageStyle.QUIET) Channels.QUIET else Channels.URGENT
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_REMINDER, notice.reminderId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_persist)
            .setContentTitle(notice.taskName)
            .setContentText(notice.text)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (channel == Channels.URGENT) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setOngoing(notice.nonSwipeable)
            .setShowWhen(false)
            .setDeleteIntent(Receivers.actionIntent(context, Receivers.ACTION_DELETED, notice.reminderId))
            .addAction(R.drawable.ic_action_check, "Done", Receivers.actionIntent(context, Receivers.ACTION_DONE, notice.reminderId))
        if (notice.showLater) {
            b.addAction(R.drawable.ic_action_later, "Later", Receivers.actionIntent(context, Receivers.ACTION_LATER, notice.reminderId))
        }
        notice.snoozeLabel?.let {
            b.addAction(R.drawable.ic_action_snooze, it, Receivers.actionIntent(context, Receivers.ACTION_SNOOZE, notice.reminderId))
        }
        if (pop) {
            b.setOnlyAlertOnce(false).setDefaults(Notification.DEFAULT_ALL)
            // Cancel first so the system treats it as new and shows the heads-up again.
            nm.cancel(NOTIFICATION_TAG, id)
        } else {
            b.setOnlyAlertOnce(true).setSilent(true)
        }
        try {
            nm.notify(NOTIFICATION_TAG, id, b.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "notifications not permitted")
        }
    }

    override fun cancel(reminderId: Long) {
        onMain {
            popQueue.removeAll { it.reminderId == reminderId }
            posted.remove(reminderId)
            nm.cancel(NOTIFICATION_TAG, reminderId.toInt())
        }
    }

    companion object {
        const val NOTIFICATION_TAG = "reminder"
        const val WATCHDOG_MS = 15 * 60 * 1000L
        const val POP_SPACING_MS = 5_500L
    }
}
