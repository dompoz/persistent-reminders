package com.pinktakhyper.persist.ui.setup

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.pinktakhyper.persist.engine.Channels

data class SetupStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
    val dndBypass: Boolean,
) {
    /** Problems serious enough for a banner on Today. */
    val bannerText: String?
        get() = when {
            !notifications -> "Notifications are off, so reminders can't appear."
            // Android only lets the unlock watcher start in the background after a precise
            // alarm, or for apps exempt from battery optimisation.
            !exactAlarms && !batteryUnrestricted ->
                "Precise alarms and battery settings are both off, so pop-ups on unlock may not work while the app is closed."
            !exactAlarms -> "Precise alarms are off, so reminders may start late."
            else -> null
        }
}

object SetupChecks {
    fun status(context: Context): SetupStatus {
        val nm = context.getSystemService(NotificationManager::class.java)
        val notifications = (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            nm.areNotificationsEnabled()
        val exact = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        val battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
        val dnd = nm.getNotificationChannel(Channels.URGENT)?.canBypassDnd() == true
        return SetupStatus(notifications, exact, battery, dnd)
    }

    fun notificationSettings(context: Context) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun exactAlarmSettings(context: Context) = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))

    /**
     * Persist's own battery usage page (where "Unrestricted" is chosen). The app does not ask
     * for the exemption with a dialog (Play policy).
     */
    fun appBatterySettings(context: Context) = Intent(
        "android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL",
        Uri.parse("package:${context.packageName}"),
    )

    /** Fallback: the battery optimisation list. */
    fun batterySettings() = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetails(context: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    fun urgentChannelSettings(context: Context) = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, Channels.URGENT)
}
