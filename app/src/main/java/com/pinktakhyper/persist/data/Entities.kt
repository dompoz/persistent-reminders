package com.pinktakhyper.persist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String,
    val scheduleKind: String,
    val startEpochDay: Long,
    val everyNDays: Int,
    @ColumnInfo(defaultValue = "1") val everyNWeeks: Int = 1,
    /** Bit 0 = Monday ... bit 6 = Sunday (see [toWeekdayMask]). */
    @ColumnInfo(defaultValue = "0") val weekdays: Int = 0,
    /** Comma-separated minutes after midnight. */
    val doseTimes: String,
    val endEpochDay: Long?,
    /** Encoded with [StageCodec]. */
    val stages: String,
    /** 0 = follow the global default, 1 = on, 2 = off (see [toPref]). */
    val showLater: Int,
    /** 0 = follow the global default, 1 = on, 2 = off (see [toPref]). */
    val nonSwipeable: Int,
    val state: String,
    val createdAt: Long,
    /** Reminders whose first stage is earlier than this are never created (creation, resume). */
    val activeSince: Long,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(
        entity = TaskEntity::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["taskId", "day", "occurrenceIndex"], unique = true), Index("day")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    /** Task day as epoch day. */
    val day: Long,
    val occurrenceIndex: Int,
    /** Comma-separated epoch millis, one per stage. */
    val stageStarts: String,
    val cutoff: Long,
    val state: String,
    val doneAt: Long? = null,
    val doneLate: Boolean = false,
    val snoozedUntil: Long? = null,
    /** The notification was swiped away and has not been shown again since. */
    val dismissed: Boolean = false,
    /** Later was pressed and the notification has not been shown again since. */
    val laterHidden: Boolean = false,
    /** Highest stage index already announced (-1 = none). */
    val announcedStage: Int = -1,
    /** Last time a heads-up was shown (for interval timing). */
    val lastPopAt: Long? = null,
)

@Entity(
    tableName = "events",
    foreignKeys = [ForeignKey(
        entity = ReminderEntity::class,
        parentColumns = ["id"],
        childColumns = ["reminderId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("reminderId")],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: Long,
    val at: Long,
    val type: String,
    /** Stage index for STAGE_STARTED/POPPED; epoch millis for SNOOZED. */
    val detail: Long? = null,
    /** Number of pop-ups folded into a POPPED event. */
    val count: Int = 1,
)

enum class EventType {
    STAGE_STARTED, POPPED, SWIPED, LATER, SNOOZED, SNOOZE_ENDED, DONE, DONE_LATE, UNDONE, SKIPPED, MISSED, REOPENED
}
