package io.github.csn8079.moodtracker.domain.model

/**
 * 标签目录里的一项：内置标签来自 [Tag]，自定义标签来自数据库。
 * [id] 是写进记录里的稳定标识；自定义标签删除后，旧记录里的 id 不再显示与统计。
 */
data class MoodTag(val id: String, val label: String, val builtin: Boolean)
