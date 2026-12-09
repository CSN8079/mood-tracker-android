package io.github.csn8079.moodtracker.widget

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.analytics.DayPoint
import io.github.csn8079.moodtracker.domain.analytics.MoodAnalytics
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import java.time.LocalDate

/** 小组件要显示的内容，由 [WidgetModel] 从记录里算出来，方便在 JVM 上测试。 */
data class WidgetContent(
    /** 今天有没有记录；没有时显示引导文案。 */
    val hasEntryToday: Boolean,
    val todayEmoji: String,
    val todayLabel: String,
    /** 当天记录条数。 */
    val todayCount: Int,
    /** 当天的日均分；没有记录时为 null。 */
    val todayAverage: Double?,
    /** 最近 7 天（含今天）的日均点。 */
    val week: List<DayPoint>,
)

object WidgetModel {

    fun build(entries: List<MoodEntry>, today: LocalDate): WidgetContent {
        val stats = MoodAnalytics.summarize(entries, today.minusDays(6), today)
        val todayPoint = stats.points.last()
        val average = todayPoint.average
        val level = average?.let { MoodLevel.nearestTo(it) }
        return WidgetContent(
            hasEntryToday = todayPoint.count > 0,
            todayEmoji = level?.emoji ?: "＋",
            todayLabel = level?.label ?: "",
            todayCount = todayPoint.count,
            todayAverage = average,
            week = stats.points,
        )
    }
}
