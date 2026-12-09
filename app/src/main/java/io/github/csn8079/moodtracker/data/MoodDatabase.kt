package io.github.csn8079.moodtracker.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MoodEntry::class, CustomTagEntity::class], version = 2, exportSchema = true)
abstract class MoodDatabase : RoomDatabase() {

    abstract fun moodEntryDao(): MoodEntryDao

    abstract fun customTagDao(): CustomTagDao

    companion object {
        const val NAME = "mood_tracker.db"

        /** v2：新增自定义标签表。旧记录不受影响。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `custom_tags` (" +
                        "`id` TEXT NOT NULL, `label` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `sort` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }
    }
}
