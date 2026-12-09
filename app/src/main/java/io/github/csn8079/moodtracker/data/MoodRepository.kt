package io.github.csn8079.moodtracker.data

import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.MoodTag
import io.github.csn8079.moodtracker.domain.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 新建自定义标签的结果。 */
sealed interface AddTagResult {
    /** 建好的标签。 */
    data class Added(val tag: MoodTag) : AddTagResult
    /** 同名标签已经存在。 */
    data object Duplicate : AddTagResult
    /** 名称为空或超长。 */
    data object Invalid : AddTagResult
}

/** 心情记录的唯一入口：界面与统计都通过这里读写数据。 */
class MoodRepository(
    private val dao: MoodEntryDao,
    private val customTagDao: CustomTagDao,
) {

    /** 全部记录，按日期、时间倒序，数据变化时自动更新。 */
    val entries: Flow<List<MoodEntry>> = dao.observeAll()

    /** 标签目录：内置标签在前，自定义标签按创建顺序排在后面。 */
    val catalog: Flow<List<MoodTag>> = customTagDao.observeAll().map { custom ->
        Tag.builtinTags() + custom.map { MoodTag(it.id, it.label, builtin = false) }
    }

    suspend fun get(id: Long): MoodEntry? = dao.getById(id)

    /** 新增一条记录，返回它的 id。[tags] 是目录里的标签 id。 */
    suspend fun add(
        level: MoodLevel,
        note: String,
        tags: Set<String>,
        date: LocalDate,
        time: LocalTime,
        zone: ZoneId,
    ): Long {
        val entry = MoodEntry(
            mood = level.score,
            note = note.trim().take(MAX_NOTE_LENGTH),
            tags = Tag.encode(tags),
            epochDay = date.toEpochDay(),
            createdAt = date.atTime(time).atZone(zone).toInstant().toEpochMilli(),
        )
        return dao.insert(entry)
    }

    /** 修改一条记录；日期可以改，时刻沿用原记录的本地时间。 */
    suspend fun update(
        entry: MoodEntry,
        level: MoodLevel,
        note: String,
        tags: Set<String>,
        date: LocalDate,
        zone: ZoneId,
    ) {
        dao.update(
            entry.copy(
                mood = level.score,
                note = note.trim().take(MAX_NOTE_LENGTH),
                tags = Tag.encode(tags),
                epochDay = date.toEpochDay(),
                createdAt = date.atTime(entry.time(zone)).atZone(zone).toInstant().toEpochMilli(),
            ),
        )
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    /** 新建自定义标签；同名（去空格后）不算重复大小写，中文没有大小写问题。 */
    suspend fun addCustomTag(rawLabel: String): AddTagResult {
        val label = rawLabel.trim().take(MAX_TAG_LABEL_LENGTH)
        if (label.isEmpty()) return AddTagResult.Invalid
        val existing = customTagDao.getAll()
        if (existing.any { it.label == label } || Tag.entries.any { it.label == label }) {
            return AddTagResult.Duplicate
        }
        // id 只要唯一即可，用随机串生成；不带前缀的短 id 和内置 id（纯小写字母）不会冲突
        val usedIds = existing.mapTo(mutableSetOf()) { it.id }
        var id = newTagId()
        while (id in usedIds || Tag.fromId(id) != null) id = newTagId()
        val entity = CustomTagEntity(
            id = id,
            label = label,
            createdAt = System.currentTimeMillis(),
            sort = (existing.maxOfOrNull { it.sort } ?: 0) + 1,
        )
        customTagDao.insert(entity)
        return AddTagResult.Added(MoodTag(entity.id, entity.label, builtin = false))
    }

    /** 删除自定义标签。旧记录里保留这个 id，只是不再显示与统计。 */
    suspend fun deleteCustomTag(id: String) = customTagDao.deleteById(id)

    suspend fun customTags(): List<CustomTagEntity> = customTagDao.getAll()

    /** 恢复备份：整体替换记录与自定义标签。 */
    suspend fun restore(entries: List<MoodEntry>, customTags: List<CustomTagEntity>) {
        dao.replaceAll(entries)
        customTagDao.replaceAll(customTags)
    }

    private fun newTagId(): String = "u" + java.util.UUID.randomUUID().toString().replace("-", "").take(10)

    companion object {
        /** 心情笔记的长度上限。 */
        const val MAX_NOTE_LENGTH = 300

        /** 自定义标签名称的长度上限。 */
        const val MAX_TAG_LABEL_LENGTH = 10
    }
}
