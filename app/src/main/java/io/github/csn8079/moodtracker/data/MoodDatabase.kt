package io.github.csn8079.moodtracker.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [MoodEntry::class], version = 1, exportSchema = true)
abstract class MoodDatabase : RoomDatabase() {

    abstract fun moodEntryDao(): MoodEntryDao

    companion object {
        const val NAME = "mood_tracker.db"
    }
}
