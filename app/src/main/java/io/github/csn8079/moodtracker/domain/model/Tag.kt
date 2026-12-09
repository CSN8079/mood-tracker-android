package io.github.csn8079.moodtracker.domain.model

/**
 * 内置标签目录。
 * [id] 是写进数据库的稳定标识，[label] 只用于显示，可以随时调整文案。
 * 新增内置标签只能追加在末尾，否则已有记录解码后的顺序会变化。
 */
enum class Tag(val id: String, val label: String) {
    WORK("work", "工作"),
    STUDY("study", "学习"),
    EXERCISE("exercise", "运动"),
    SLEEP("sleep", "睡眠"),
    FOOD("food", "饮食"),
    FRIENDS("friends", "朋友"),
    FAMILY("family", "家人"),
    LOVE("love", "恋爱"),
    FUN("fun", "娱乐"),
    REST("rest", "休息"),
    TRAVEL("travel", "出行"),
    HEALTH("health", "健康");

    fun toMoodTag(): MoodTag = MoodTag(id, label, builtin = true)

    companion object {
        fun fromId(id: String): Tag? = entries.firstOrNull { it.id == id }

        /** 内置标签作为目录的基础部分。 */
        fun builtinTags(): List<MoodTag> = entries.map { it.toMoodTag() }

        /** 内置标签的 id → 显示名，供统计与导出解析。 */
        fun labelMap(): Map<String, String> = entries.associate { it.id to it.label }

        /**
         * 把选中的标签 id 编码成存库的逗号分隔串。
         * 内置标签按目录顺序排在前，自定义按字母序排在后，保证同一条记录的存储结果稳定。
         */
        fun encode(ids: Collection<String>): String = ids
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy<String> { fromId(it)?.ordinal ?: Tag.entries.size }.thenBy { it })
            .joinToString(",")
    }
}
