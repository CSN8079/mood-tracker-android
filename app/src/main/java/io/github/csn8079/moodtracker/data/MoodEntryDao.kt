package io.github.csn8079.moodtracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodEntryDao {

    /** 全部记录，按日期、时间倒序，数据变化时自动重新发出。 */
    @Query("SELECT * FROM mood_entries ORDER BY epochDay DESC, createdAt DESC")
    fun observeAll(): Flow<List<MoodEntry>>

    @Query("SELECT * FROM mood_entries WHERE id = :id")
    suspend fun getById(id: Long): MoodEntry?

    @Insert
    suspend fun insert(entry: MoodEntry): Long

    @Insert
    suspend fun insertAll(entries: List<MoodEntry>)

    @Update
    suspend fun update(entry: MoodEntry)

    @Query("DELETE FROM mood_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mood_entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM mood_entries")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM mood_entries WHERE epochDay = :epochDay")
    suspend fun countOnDay(epochDay: Long): Int

    /** 恢复备份时整体替换，放在一个事务里避免中途失败留下半份数据。 */
    @Transaction
    suspend fun replaceAll(entries: List<MoodEntry>) {
        deleteAll()
        insertAll(entries)
    }
}
