package com.pinktakhyper.persist.spike

import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

const val TAG = "PersistSpike"
const val CH_URGENT = "urgent"
const val CH_WATCH = "watch"
const val ID_WATCH = 1
const val ID_TASK = 2
const val ACTION_DONE = "done"
const val ACTION_START = "start"
const val EXTRA_INTERVAL_SEC = "interval"
const val EXTRA_MODE = "mode"
var postMode = "repost"

fun ensureChannels(ctx: Context) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CH_URGENT, "Urgent", NotificationManager.IMPORTANCE_HIGH))
    nm.createNotificationChannel(NotificationChannel(CH_WATCH, "Watcher", NotificationManager.IMPORTANCE_LOW))
}

class SpikeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureChannels(this)
        requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 48) }
        col.addView(TextView(this).apply { text = "Persist feasibility spike" })
        col.addView(Button(this).apply {
            text = "Start watcher now"
            setOnClickListener { startWatch(this@SpikeActivity, 300) }
        })
        col.addView(Button(this).apply {
            text = "Exact alarm in 60 s starts watcher"
            setOnClickListener {
                val am = getSystemService(AlarmManager::class.java)
                val pi = PendingIntent.getBroadcast(this@SpikeActivity, 5,
                    Intent(this@SpikeActivity, ActionReceiver::class.java).setAction(ACTION_START),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val at = System.currentTimeMillis() + 60_000
                if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                Log.i(TAG, "alarm set exact=${am.canScheduleExactAlarms()}")
            }
        })
        setContentView(col)
        val iv = intent.getIntExtra(EXTRA_INTERVAL_SEC, 0)
        intent.getStringExtra(EXTRA_MODE)?.let { postMode = it }
        if (iv > 0) startWatch(this, iv)
    }
}

fun startWatch(ctx: Context, intervalSec: Int) {
    ctx.startForegroundService(Intent(ctx, WatchService::class.java).putExtra(EXTRA_INTERVAL_SEC, intervalSec))
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i(TAG, "action ${intent.action}")
        when (intent.action) {
            ACTION_DONE -> {
                context.getSystemService(NotificationManager::class.java).cancel(ID_TASK)
                context.stopService(Intent(context, WatchService::class.java))
            }
            ACTION_START -> startWatch(context, 300)
            "deleted" -> {
                val n = NotificationCompat.Builder(context, CH_URGENT)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Take Lexapro").setContentText("re-posted after swipe")
                    .setOngoing(true).setSilent(true)
                    .setDeleteIntent(PendingIntent.getBroadcast(context, 3, Intent(context, ActionReceiver::class.java).setAction("deleted"), PendingIntent.FLAG_IMMUTABLE))
                    .build()
                context.getSystemService(NotificationManager::class.java).notify(ID_TASK, n)
                Log.i(TAG, "reposted silently after swipe")
            }
        }
    }
}

class WatchService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var intervalMs = 300_000L
    private var posts = 0
    private var lastId = ID_TASK
    private val tick = object : Runnable {
        override fun run() {
            Log.i(TAG, "interval tick")
            postTask("interval")
            handler.postDelayed(this, intervalMs)
        }
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            Log.i(TAG, "broadcast ${i.action}")
            when (i.action) {
                Intent.ACTION_USER_PRESENT -> {
                    postTask("unlock")
                    handler.removeCallbacks(tick)
                    handler.postDelayed(tick, intervalMs)
                }
                Intent.ACTION_SCREEN_OFF -> handler.removeCallbacks(tick)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        val watch = NotificationCompat.Builder(this, CH_WATCH)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Watching for unlock")
            .setOngoing(true).build()
        ServiceCompat.startForeground(this, ID_WATCH, watch, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_SCREEN_OFF)
        })
        Log.i(TAG, "service created pid=${android.os.Process.myPid()} uptime=${SystemClock.elapsedRealtime()}")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intervalMs = (intent?.getIntExtra(EXTRA_INTERVAL_SEC, 300) ?: 300) * 1000L
        Log.i(TAG, "start interval=$intervalMs")
        val pm = getSystemService(PowerManager::class.java)
        postTask(if (pm.isInteractive) "start-interactive" else "start-locked")
        return START_STICKY
    }

    private fun postTask(reason: String) {
        posts++
        val done = PendingIntent.getBroadcast(this, 1, Intent(this, ActionReceiver::class.java).setAction(ACTION_DONE),
            PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CH_URGENT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Take Lexapro")
            .setContentText("post #$posts ($reason)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOnlyAlertOnce(false)
            .setOngoing(true)
            .addAction(0, "Done", done)
            .setDeleteIntent(PendingIntent.getBroadcast(this, 3, Intent(this, ActionReceiver::class.java).setAction("deleted"), PendingIntent.FLAG_IMMUTABLE))
            .build()
        val nm = getSystemService(NotificationManager::class.java)
        when (postMode) {
            "update" -> nm.notify(ID_TASK, n)
            "newid" -> { nm.cancel(lastId); lastId = 100 + posts; nm.notify(lastId, n) }
            else -> { nm.cancel(ID_TASK); nm.notify(ID_TASK, n) }
        }
        Log.i(TAG, "posted #$posts reason=$reason mode=$postMode")
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        handler.removeCallbacksAndMessages(null)
        Log.i(TAG, "service destroyed")
        super.onDestroy()
    }
}
