package com.pinktakhyper.persist.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TaskEntity::class, ReminderEntity::class, EventEntity::class], version = 2, exportSchema = true)
abstract class PersistDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
    abstract fun reminders(): ReminderDao
    abstract fun events(): EventDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN everyNWeeks INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE tasks ADD COLUMN weekdays INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun build(context: Context): PersistDatabase =
            Room.databaseBuilder(context, PersistDatabase::class.java, "persist.db")
                // Keep every committed write in persist.db itself so Android backup, which copies
                // only that file, never misses recent changes.
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
