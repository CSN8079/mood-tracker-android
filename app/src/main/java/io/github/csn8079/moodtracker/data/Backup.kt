package io.github.csn8079.moodtracker.data

import io.github.csn8079.moodtracker.domain.model.Tag
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 导出与备份的编解码。
 * CSV 供 Excel 等工具查看；JSON 是完整备份，包含记录和自定义标签，可以恢复。
 */
object Backup {
    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    /** Excel 依靠这个字符识别 UTF-8 的 CSV。 */
    const val CSV_BOM = "\uFEFF"

    private const val CSV_HEADER = "日期,时间,心情分,心情,标签,笔记"
    const val JSON_FORMAT = "mood-tracker-backup"
    const val JSON_VERSION = 1

    /** 备份文件的内容：记录和自定义标签的完整快照。 */
    data class Snapshot(val entries: List<MoodEntry>, val customTags: List<CustomTagEntity>)

    /** 恢复一份备份的结果。 */
    data class RestorePlan(
        val entries: List<MoodEntry>,
        val customTags: List<CustomTagEntity>,
        /** 未能识别、被丢弃的条数。 */
        val skipped: Int,
    )

    /**
     * 把记录导成 CSV。不含表头以外的说明；内容里的逗号、引号、换行按 CSV 规则转义。
     * [tagLabels] 把标签 id 翻译成显示名，未登记的 id 原样写出。
     */
    fun encodeCsv(entries: List<MoodEntry>, tagLabels: Map<String, String>, zone: ZoneId): String {
        return buildString {
            // Excel 依靠 BOM 识别 UTF-8
            append(CSV_BOM)
            appendLine(CSV_HEADER)
            entries.forEach { entry ->
                val labels = entry.tagIds.map { tagLabels[it] ?: it }
                appendLine(
                    listOf(
                        entry.date.format(DATE_FORMAT),
                        entry.time(zone).format(TIME_FORMAT),
                        entry.mood.toString(),
                        entry.level.label,
                        labels.joinToString(";"),
                        entry.note,
                    ).joinToString(",") { csvField(it) },
                )
            }
        }
    }

    fun encodeJson(snapshot: Snapshot, exportedAt: Long): String {
        val root = JSONObject()
        root.put("format", JSON_FORMAT)
        root.put("version", JSON_VERSION)
        root.put("exportedAt", exportedAt)
        root.put(
            "customTags",
            JSONArray().apply {
                snapshot.customTags.forEach { tag ->
                    put(JSONObject().apply {
                        put("id", tag.id)
                        put("label", tag.label)
                        put("createdAt", tag.createdAt)
                        put("sort", tag.sort)
                    })
                }
            },
        )
        root.put(
            "entries",
            JSONArray().apply {
                snapshot.entries.forEach { entry ->
                    put(JSONObject().apply {
                        put("mood", entry.mood)
                        put("tags", JSONArray(entry.tagIds))
                        put("note", entry.note)
                        put("date", entry.date.format(DATE_FORMAT))
                        put("createdAt", entry.createdAt)
                    })
                }
            },
        )
        return root.toString(2)
    }

    /** 解析备份内容；结构不对时抛 [IllegalArgumentException]。单条记录有问题会跳过并计数。 */
    fun decodeJson(text: String, zone: ZoneId = ZoneId.systemDefault()): RestorePlan {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("备份内容不是有效的 JSON", e)
        }
        if (root.optString("format") != JSON_FORMAT) {
            throw IllegalArgumentException("这不是心情记录器的备份文件")
        }
        if (root.optInt("version", -1) != JSON_VERSION) {
            throw IllegalArgumentException("备份文件的版本不受支持")
        }

        val customTags = mutableListOf<CustomTagEntity>()
        root.optJSONArray("customTags")?.objectItems()?.forEach { tag ->
            val id = tag.optString("id")
            val label = tag.optString("label").trim()
            if (id.isNotEmpty() && label.isNotEmpty()) {
                customTags += CustomTagEntity(
                    id = id,
                    label = label.take(20),
                    createdAt = tag.optLong("createdAt", 0L),
                    sort = tag.optInt("sort", customTags.size + 1),
                )
            }
        }
        val knownIds = Tag.entries.mapTo(mutableSetOf()) { it.id } + customTags.map { it.id }

        val entries = mutableListOf<MoodEntry>()
        var skipped = 0
        root.optJSONArray("entries")?.objectItems()?.forEach { item ->
            val mood = item.optInt("mood", -1)
            val date = runCatching { LocalDate.parse(item.optString("date"), DATE_FORMAT) }.getOrNull()
            if (mood !in 1..5 || date == null) {
                skipped++
                return@forEach
            }
            val tags = item.optJSONArray("tags")?.stringItems().orEmpty()
            // 只保留目录里存在的标签 id，避免恢复后出现无名标签
            val knownTagIds = tags.filter { it.isNotEmpty() && it in knownIds }.toSet()
            val createdAt = item.optLong("createdAt", 0L).takeIf { it > 0 }
                ?: date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
            entries += MoodEntry(
                mood = mood,
                note = item.optString("note").take(300),
                tags = Tag.encode(knownTagIds),
                epochDay = date.toEpochDay(),
                createdAt = createdAt,
            )
        }
        // 同一条记录可能出现两次（用户手工合并过备份），按时间和内容去重
        val distinct = entries.distinctBy { Triple(it.epochDay, it.createdAt, it.tags to it.note) }
        skipped += entries.size - distinct.size
        return RestorePlan(distinct, customTags, skipped)
    }

    private fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun JSONArray.objectItems(): List<JSONObject> =
        List(length()) { i -> getJSONObject(i) }

    private fun JSONArray.stringItems(): List<String> =
        List(length()) { i -> optString(i) }
}
