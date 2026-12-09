package io.github.csn8079.moodtracker.data

import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.Tag
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 心情记录的唯一入口：界面与统计都通过这里读写数据。 */
class MoodRepository(private val dao: MoodEntryDao) {

    /** 全部记录，按日期、时间倒序，数据变化时自动更新。 */
    val entries: Flow<List<MoodEntry>> = dao.observeAll()

    suspend fun get(id: Long): MoodEntry? = dao.getById(id)

    /** 新增一条记录，返回它的 id。 */
    suspend fun add(
        level: MoodLevel,
        note: String,
        tags: Collection<Tag>,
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
        tags: Collection<Tag>,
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

    companion object {
        /** 心情笔记的长度上限。 */
        const val MAX_NOTE_LENGTH = 300
    }
}
