package io.github.csn8079.moodtracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 一条心情记录。 */
@Entity(
    tableName = "mood_entries",
    indices = [Index("epochDay"), Index("createdAt")],
)
data class MoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 心情分值，1（很差）到 5（很好），见 [MoodLevel.score]。 */
    val mood: Int,
    val note: String = "",
    /** 逗号分隔的标签 id：内置标签见 [io.github.csn8079.moodtracker.domain.model.Tag]，自定义标签见 [CustomTagEntity]。 */
    val tags: String = "",
    /** 记录所属的本地日期（纪元日），用于按天聚合。 */
    val epochDay: Long,
    /** 记录时间，Unix 毫秒。 */
    val createdAt: Long,
) {
    val level: MoodLevel get() = MoodLevel.fromScore(mood) ?: MoodLevel.NEUTRAL

    /** 记录携带的标签 id，按存库顺序去空。 */
    val tagIds: List<String> get() = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)

    fun time(zone: ZoneId): LocalTime = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalTime()
}
