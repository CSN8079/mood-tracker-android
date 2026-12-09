package io.github.csn8079.moodtracker.domain.model

/**
 * 心情记录的标签目录。
 * [id] 是写进数据库的稳定标识，[label] 只用于显示，可以随时调整文案。
 * 新增标签只能追加在末尾，否则已有记录解码后的顺序会变化。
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

    companion object {
        fun fromId(id: String): Tag? = entries.firstOrNull { it.id == id }

        /** 解析数据库中逗号分隔的标签串，未知的 id 会被忽略。 */
        fun decode(csv: String): List<Tag> = csv.split(',').mapNotNull { fromId(it.trim()) }

        /** 按目录顺序编码，保证同一条记录的存储结果稳定。 */
        fun encode(tags: Collection<Tag>): String =
            tags.sortedBy { it.ordinal }.joinToString(",") { it.id }
    }
}
