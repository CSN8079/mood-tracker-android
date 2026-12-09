package io.github.csn8079.moodtracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.Tag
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
    /** 逗号分隔的标签 id，见 [Tag.encode]。 */
    val tags: String = "",
    /** 记录所属的本地日期（纪元日），用于按天聚合。 */
    val epochDay: Long,
    /** 记录时间，Unix 毫秒。 */
    val createdAt: Long,
) {
    val level: MoodLevel get() = MoodLevel.fromScore(mood) ?: MoodLevel.NEUTRAL
    val tagList: List<Tag> get() = Tag.decode(tags)
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)

    fun time(zone: ZoneId): LocalTime = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalTime()
}
