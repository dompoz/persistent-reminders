package com.pinktakhyper.persist.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

data class Settings(
    val dayStartMinutes: Int = 240,
    val snoozeMinutes: Int = 60,
    val setupSeen: Boolean = false,
    val onboardingSeen: Boolean = false,
    /** Used by tasks that don't set their own "Show a Later button". */
    val defaultShowLater: Boolean = false,
    /** Used by tasks that don't set their own "Can't be swiped away". */
    val defaultNonSwipeable: Boolean = false,
    /** Archive active tasks once their final task day has passed. */
    val autoArchiveFinished: Boolean = true,
) {
    val dayStart: LocalTime get() = LocalTime.of(dayStartMinutes / 60, dayStartMinutes % 60)
}

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val dayStart = intPreferencesKey("day_start_minutes")
        val snooze = intPreferencesKey("snooze_minutes")
        val setupSeen = booleanPreferencesKey("setup_seen")
        val onboardingSeen = booleanPreferencesKey("onboarding_seen")
        val defaultLater = booleanPreferencesKey("default_show_later")
        val defaultNonSwipeable = booleanPreferencesKey("default_non_swipeable")
        val autoArchiveFinished = booleanPreferencesKey("auto_archive_finished")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    suspend fun setDayStart(minutes: Int) = context.dataStore.edit { it[Keys.dayStart] = minutes }
    suspend fun setSnooze(minutes: Int) = context.dataStore.edit { it[Keys.snooze] = minutes }
    suspend fun setSetupSeen() = context.dataStore.edit { it[Keys.setupSeen] = true }
    suspend fun setOnboardingSeen() = context.dataStore.edit { it[Keys.onboardingSeen] = true }
    suspend fun setDefaultShowLater(value: Boolean) = context.dataStore.edit { it[Keys.defaultLater] = value }
    suspend fun setDefaultNonSwipeable(value: Boolean) = context.dataStore.edit { it[Keys.defaultNonSwipeable] = value }
    suspend fun setAutoArchiveFinished(value: Boolean) = context.dataStore.edit { it[Keys.autoArchiveFinished] = value }

    private fun Preferences.toSettings() = Settings(
        dayStartMinutes = this[Keys.dayStart] ?: 240,
        snoozeMinutes = this[Keys.snooze] ?: 60,
        setupSeen = this[Keys.setupSeen] ?: false,
        onboardingSeen = this[Keys.onboardingSeen] ?: false,
        defaultShowLater = this[Keys.defaultLater] ?: false,
        defaultNonSwipeable = this[Keys.defaultNonSwipeable] ?: false,
        autoArchiveFinished = this[Keys.autoArchiveFinished] ?: true,
    )
}
