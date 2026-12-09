package io.github.csn8079.moodtracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomTagDao {

    @Query("SELECT * FROM custom_tags ORDER BY sort ASC")
    fun observeAll(): Flow<List<CustomTagEntity>>

    @Query("SELECT * FROM custom_tags ORDER BY sort ASC")
    suspend fun getAll(): List<CustomTagEntity>

    @Insert
    suspend fun insert(tag: CustomTagEntity)

    @Query("DELETE FROM custom_tags WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM custom_tags")
    suspend fun count(): Int

    @Insert
    suspend fun insertAll(tags: List<CustomTagEntity>)

    @Query("DELETE FROM custom_tags")
    suspend fun deleteAll()

    /** 恢复备份时整体替换，放在一个事务里避免中途失败留下半份数据。 */
    @Transaction
    suspend fun replaceAll(tags: List<CustomTagEntity>) {
        deleteAll()
        insertAll(tags)
    }
}
