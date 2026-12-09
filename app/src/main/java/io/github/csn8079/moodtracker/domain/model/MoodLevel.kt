package io.github.csn8079.moodtracker.domain.model

/**
 * 心情五级量表：1 最差，5 最好。
 * 分值会原样存入数据库，新增等级只能追加在末尾。
 */
enum class MoodLevel(val score: Int, val label: String, val emoji: String) {
    AWFUL(1, "很差", "😫"),
    LOW(2, "不好", "😔"),
    NEUTRAL(3, "一般", "😐"),
    GOOD(4, "不错", "🙂"),
    GREAT(5, "很好", "😄");

    companion object {
        fun fromScore(score: Int): MoodLevel? = entries.firstOrNull { it.score == score }

        /** 与某个平均分最接近的等级，用于给数值配一个表情或颜色。 */
        fun nearestTo(average: Double): MoodLevel = entries.minBy { kotlin.math.abs(it.score - average) }
    }
}
