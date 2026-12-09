package io.github.csn8079.moodtracker.util

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.model.Tag
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 测试数据的公共约定：固定的时区、固定的“今天”，以及一条记录的快捷构造方式。 */
object Fixtures {
    val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
    val TODAY: LocalDate = LocalDate.of(2026, 12, 9)

    /** 标签可以直接跟在日期后面；时刻和笔记需要用具名参数传。 */
    fun entry(
        mood: Int,
        date: LocalDate,
        vararg tags: Tag,
        time: LocalDateTime = date.atTime(12, 0),
        note: String = "",
    ): MoodEntry = MoodEntry(
        mood = mood,
        note = note,
        tags = Tag.encode(tags.map { it.id }),
        epochDay = date.toEpochDay(),
        createdAt = time.atZone(ZONE).toInstant().toEpochMilli(),
    )
}
