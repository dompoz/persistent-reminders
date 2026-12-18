package com.pinktakhyper.persist.engine

import com.pinktakhyper.persist.domain.StageStyle
import java.time.Instant

/** What a reminder's notification should say and offer. */
data class ReminderNotice(
    val reminderId: Long,
    val taskName: String,
    val text: String,
    val style: StageStyle,
    val showLater: Boolean,
    /** Duration label for the Snooze action, or null when Snooze is not offered. */
    val snoozeLabel: String?,
    val nonSwipeable: Boolean,
)

/** Everything the engine needs from Android; faked in tests. */
interface Platform {
    fun now(): Instant
    fun isUnlocked(): Boolean
    fun canScheduleExact(): Boolean
    /** Replace the single wake-up alarm; null cancels it. */
    fun scheduleWake(at: Instant?)
    fun setWatchdog(enabled: Boolean)
    /** Start or stop the unlock watcher; [activeCount] is shown on its notification. */
    fun setWatcher(needed: Boolean, activeCount: Int, nextTickAt: Instant?)
    fun visibleReminderIds(): Set<Long>
    /** Post or update a reminder notification. [pop] = heads-up with sound; otherwise silent. */
    fun show(notice: ReminderNotice, pop: Boolean)
    fun cancel(reminderId: Long)
}
