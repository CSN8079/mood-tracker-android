package io.github.csn8079.moodtracker.data

import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.util.Fixtures.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.time.LocalDate
import java.time.ZoneId

/** CSV 与 JSON 备份的编解码规则。org.json 在 Robolectric 上由框架提供。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BackupTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 9)

    @Test
    fun csvHasAHeaderAndEscapesSpecialCharacters() {
        val entries = listOf(
            entry(MoodLevel.GREAT.score, today, time = today.atTime(21, 5), note = "很好", tags = arrayOf(Tag.WORK, Tag.EXERCISE)),
            entry(MoodLevel.LOW.score, today.minusDays(1), time = today.minusDays(1).atTime(8, 0), note = "开会, 讲了\"预算\""),
            entry(MoodLevel.NEUTRAL.score, today.minusDays(2), time = today.minusDays(2).atTime(12, 0), note = "普通")
                .copy(tags = "u_gone"),
        )
        val csv = Backup.encodeCsv(entries, Tag.labelMap() + mapOf("u_gone" to "已删标签"), zone)

        assertTrue(csv.startsWith(Backup.CSV_BOM))
        val lines = csv.removePrefix(Backup.CSV_BOM).trim().lines()
        assertEquals("日期,时间,心情分,心情,标签,笔记", lines.first())
        assertEquals("2026-12-09,21:05,5,很好,工作;运动,很好", lines[1])
        // 逗号和引号按 CSV 规则转义
        assertEquals("2026-12-08,08:00,2,不好,,\"开会, 讲了\"\"预算\"\"\"", lines[2])
        // 目录里登记过的自定义标签也解析成显示名
        assertEquals("2026-12-07,12:00,3,一般,已删标签,普通", lines[3])
    }

    @Test
    fun jsonRoundTripKeepsEntriesAndCustomTags() {
        val customTag = CustomTagEntity(id = "u_ab12", label = "咖啡", createdAt = 1000L, sort = 1)
        val tagged = entry(4, today, time = today.atTime(9, 30), note = "带着咖啡", tags = arrayOf(Tag.WORK))
            .copy(tags = "work,u_ab12")
        val plain = entry(1, today.minusDays(2), note = "很累", tags = arrayOf())
        val json = Backup.encodeJson(Backup.Snapshot(listOf(tagged, plain), listOf(customTag)), exportedAt = 42L)

        val plan = Backup.decodeJson(json, zone)
        assertEquals(0, plan.skipped)
        assertEquals(listOf(customTag), plan.customTags)
        val restored = plan.entries
        assertEquals(2, restored.size)
        assertEquals(4, restored[0].mood)
        assertEquals("work,u_ab12", restored[0].tags)
        assertEquals("带着咖啡", restored[0].note)
        assertEquals(today, restored[0].date)
        assertEquals(tagged.createdAt, restored[0].createdAt)
        // 自定义标签还在目录里，所以 id 被保留
        assertTrue(restored[0].tagIds.contains("u_ab12"))
    }

    @Test
    fun invalidEntriesAreSkippedAndCounted() {
        val json = """
            {
              "format": "mood-tracker-backup",
              "version": 1,
              "entries": [
                {"mood": 9, "date": "2026-12-09", "tags": [], "note": ""},
                {"mood": 3, "date": "not-a-date", "tags": [], "note": ""},
                {"mood": 3, "date": "2026-12-09", "tags": [], "note": "没有时刻，补一个中午"},
                {"mood": 3, "date": "2026-12-09", "tags": ["u_gone"], "note": "未知标签会被丢弃"}
              ]
            }
        """.trimIndent()

        val plan = Backup.decodeJson(json, zone)
        assertEquals(2, plan.skipped)
        val kept = plan.entries
        assertEquals(2, kept.size)
        // 缺时刻的记录落在当天中午；未知标签被丢弃
        assertEquals(today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), kept[0].createdAt)
        assertEquals("", kept[1].tags)
    }

    @Test
    fun foreignFilesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { Backup.decodeJson("not json") }
        assertThrows(IllegalArgumentException::class.java) { Backup.decodeJson("""{"format":"other","entries":[]}""") }
        assertThrows(IllegalArgumentException::class.java) {
            Backup.decodeJson("""{"format":"mood-tracker-backup","version":99,"entries":[]}""")
        }
    }
}
