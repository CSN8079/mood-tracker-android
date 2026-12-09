package io.github.csn8079.moodtracker.util

import io.github.csn8079.moodtracker.data.CustomTagDao
import io.github.csn8079.moodtracker.data.CustomTagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 不依赖数据库的自定义标签假实现，和 [FakeMoodEntryDao] 配套使用。 */
class FakeCustomTagDao : CustomTagDao {
    private val tags = mutableListOf<CustomTagEntity>()
    private val changes = MutableStateFlow(0L)

    override fun observeAll(): Flow<List<CustomTagEntity>> = changes.map { tags.sortedBy { tag -> tag.sort } }

    override suspend fun getAll(): List<CustomTagEntity> = tags.sortedBy { it.sort }

    override suspend fun insert(tag: CustomTagEntity) {
        tags += tag
        changes.value += 1
    }

    override suspend fun deleteById(id: String) {
        if (tags.removeAll { it.id == id }) changes.value += 1
    }

    override suspend fun count(): Int = tags.size

    override suspend fun insertAll(newTags: List<CustomTagEntity>) {
        tags += newTags
        changes.value += 1
    }

    override suspend fun deleteAll() {
        tags.clear()
        changes.value += 1
    }

    override suspend fun replaceAll(newTags: List<CustomTagEntity>) {
        deleteAll()
        insertAll(newTags)
    }
}
