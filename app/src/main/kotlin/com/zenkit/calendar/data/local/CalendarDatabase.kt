package com.zenkit.calendar.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [EventEntity::class, TodoEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class CalendarDatabase : RoomDatabase() {

    abstract fun eventDao(): EventDao
    abstract fun todoDao(): TodoDao

    companion object {
        private const val DB_NAME = "zenkit-calendar.db"

        /** v1 → v2：日程表新增全天/地点/分类/多提醒/重复字段，并新增待办表。 */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `events_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`startAt` INTEGER NOT NULL, " +
                        "`endAt` INTEGER NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`allDay` INTEGER NOT NULL, " +
                        "`location` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`reminders` TEXT NOT NULL, " +
                        "`recurrenceUnit` TEXT, " +
                        "`recurrenceInterval` INTEGER NOT NULL, " +
                        "`recurrenceUntil` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT INTO `events_new` (" +
                        "`id`, `title`, `startAt`, `endAt`, `note`, `allDay`, `location`, `category`, " +
                        "`reminders`, `recurrenceUnit`, `recurrenceInterval`, `recurrenceUntil`, " +
                        "`createdAt`, `updatedAt`) " +
                        "SELECT `id`, `title`, `startAt`, `endAt`, `note`, 0, '', 'DEFAULT', " +
                        "CASE WHEN `reminderMinutes` IS NULL THEN '' ELSE CAST(`reminderMinutes` AS TEXT) END, " +
                        "NULL, 1, NULL, `createdAt`, `updatedAt` FROM `events`",
                )
                db.execSQL("DROP TABLE `events`")
                db.execSQL("ALTER TABLE `events_new` RENAME TO `events`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `todos` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`dueDate` INTEGER, " +
                        "`priority` TEXT NOT NULL, " +
                        "`done` INTEGER NOT NULL, " +
                        "`doneAt` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)",
                )
            }
        }

        @Volatile
        private var instance: CalendarDatabase? = null

        fun get(context: Context): CalendarDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CalendarDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
