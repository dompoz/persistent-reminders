package com.pinktakhyper.persist.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observe(id: Long): Flow<TaskEntity?>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE day = :day")
    fun observeDay(day: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE day >= :fromDay")
    suspend fun fromDay(fromDay: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE state = 'OPEN'")
    suspend fun open(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE id = :id")
    fun observe(id: Long): Flow<ReminderEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Delete
    suspend fun delete(reminder: ReminderEntity)
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE reminderId = :reminderId ORDER BY at, id")
    fun observeFor(reminderId: Long): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE reminderId = :reminderId ORDER BY at DESC, id DESC LIMIT 1")
    suspend fun last(reminderId: Long): EventEntity?

    @Insert
    suspend fun insert(event: EventEntity): Long

    @Update
    suspend fun update(event: EventEntity)
}
