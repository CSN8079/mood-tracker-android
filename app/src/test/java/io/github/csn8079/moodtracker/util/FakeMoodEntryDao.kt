package io.github.csn8079.moodtracker.util

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.data.MoodEntryDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 不依赖数据库的 DAO 假实现，内存里按真实 DAO 的排序规则返回记录。 */
class FakeMoodEntryDao : MoodEntryDao {
    private val records = mutableListOf<MoodEntry>()
    private val changes = MutableStateFlow(0L)

    override fun observeAll(): Flow<List<MoodEntry>> = changes.map { sorted() }

    override suspend fun getById(id: Long): MoodEntry? = records.firstOrNull { it.id == id }

    override suspend fun insert(entry: MoodEntry): Long {
        val id = (records.maxOfOrNull { it.id } ?: 0L) + 1
        records += entry.copy(id = id)
        changes.value += 1
        return id
    }

    override suspend fun insertAll(entries: List<MoodEntry>) {
        entries.forEach { insert(it) }
    }

    override suspend fun update(entry: MoodEntry) {
        val index = records.indexOfFirst { it.id == entry.id }
        require(index >= 0) { "记录不存在：${entry.id}" }
        records[index] = entry
        changes.value += 1
    }

    override suspend fun deleteById(id: Long) {
        if (records.removeAll { it.id == id }) changes.value += 1
    }

    override suspend fun deleteAll() {
        if (records.isNotEmpty()) changes.value += 1
        records.clear()
    }

    override suspend fun count(): Int = records.size

    override suspend fun countOnDay(epochDay: Long): Int = records.count { it.epochDay == epochDay }

    override suspend fun replaceAll(entries: List<MoodEntry>) {
        deleteAll()
        insertAll(entries)
    }

    private fun sorted(): List<MoodEntry> =
        records.sortedWith(compareByDescending<MoodEntry> { it.epochDay }.thenByDescending { it.createdAt })
}
