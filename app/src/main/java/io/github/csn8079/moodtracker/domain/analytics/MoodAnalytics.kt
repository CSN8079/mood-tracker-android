package io.github.csn8079.moodtracker.domain.analytics

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow

/** 走势图上的一个点：每天一个，没有记录时 [average] 为 null。 */
data class DayPoint(val date: LocalDate, val average: Double?, val count: Int)

/** 按次的走势点：一条记录一个，[time] 是记录时刻（Unix 毫秒）。 */
data class EntryPoint(val time: Long, val score: Int)

enum class Trend { RISING, FALLING, STABLE }

/** 某个标签下的记录数与平均分。[label] 由目录解析，未登记的标签不会进入统计。 */
data class TagStat(val id: String, val label: String, val count: Int, val average: Double)

/** 某个星期几的记录天数与平均分。 */
data class WeekdayStat(val dayOfWeek: DayOfWeek, val days: Int, val average: Double)

/** 有记录的一天：当天全部记录及其平均分。 */
class DaySummary(entries: List<MoodEntry>) {
    init {
        require(entries.isNotEmpty()) { "DaySummary 至少需要一条记录" }
    }

    val entries: List<MoodEntry> = entries.sortedBy { it.createdAt }
    val date: LocalDate = entries.first().date
    val average: Double = entries.sumOf { it.mood } / entries.size.toDouble()

    /** 平均分不超过 [MoodAnalytics.LOW_DAY_AVERAGE] 的日子视为低落日。 */
    val isLow: Boolean get() = average <= MoodAnalytics.LOW_DAY_AVERAGE
}

/**
 * 一个统计区间（含首尾两天）内的全部指标，由 [MoodAnalytics.summarize] 生成。
 * 除 [days] 外，所有“平均”都是按单条记录计算的。
 */
class PeriodStats internal constructor(
    val from: LocalDate,
    val to: LocalDate,
    val entries: List<MoodEntry>,
    /** 标签 id → 显示名；只统计目录里登记过的标签。 */
    val tagLabels: Map<String, String> = emptyMap(),
) {
    val totalDays: Int = ChronoUnit.DAYS.between(from, to).toInt() + 1

    /** 有记录的日子，按日期升序。 */
    val days: List<DaySummary> = entries.groupBy { it.date }.toSortedMap().values.map { DaySummary(it) }

    val recordedDays: Int = days.size

    val average: Double? = if (entries.isEmpty()) null else entries.sumOf { it.mood } / entries.size.toDouble()

    /** 平均分最高 / 最低的一天；并列时取离现在更近的那天。 */
    val bestDay: DaySummary? = days.asReversed().maxByOrNull { it.average }
    val worstDay: DaySummary? = days.asReversed().minByOrNull { it.average }

    /** 五个等级各自的记录数，没有记录的等级为 0。 */
    val distribution: Map<MoodLevel, Int> =
        MoodLevel.entries.associateWith { level -> entries.count { it.level == level } }

    /** 区间内每一天的走势点，按日期升序。 */
    val points: List<DayPoint> = days.associateBy { it.date }.let { byDate ->
        (0 until totalDays).map { offset ->
            val date = from.plusDays(offset.toLong())
            val day = byDate[date]
            DayPoint(date = date, average = day?.average, count = day?.entries?.size ?: 0)
        }
    }

    /** 区间内每一条记录的走势点，按时间升序；一天内的多次起伏都能看出来。 */
    val entryPoints: List<EntryPoint> = entries.sortedBy { it.createdAt }.map { EntryPoint(it.createdAt, it.mood) }

    /** 对每日平均分做线性回归，换算成整个区间的首尾变化量；记录天数不足时为 null。 */
    val trendChange: Double? = run {
        if (days.size < MoodAnalytics.MIN_DAYS_FOR_TREND) {
            null
        } else {
            val xs = days.map { ChronoUnit.DAYS.between(from, it.date).toDouble() }
            val ys = days.map { it.average }
            val meanX = xs.average()
            val meanY = ys.average()
            val sxx = xs.sumOf { (it - meanX).pow(2) }
            val sxy = xs.indices.sumOf { (xs[it] - meanX) * (ys[it] - meanY) }
            if (sxx > 0.0) (sxy / sxx) * (totalDays - 1) else null
        }
    }

    val trend: Trend? = trendChange?.let { change ->
        when {
            change >= MoodAnalytics.TREND_CHANGE_THRESHOLD -> Trend.RISING
            change <= -MoodAnalytics.TREND_CHANGE_THRESHOLD -> Trend.FALLING
            else -> Trend.STABLE
        }
    }

    /** 区间内最长的一段连续有记录的天数。 */
    val longestStreak: Int = MoodAnalytics.longestConsecutiveRun(days.map { it.date })

    /** 区间内最长的一段连续低落日的天数。 */
    val longestLowRun: Int = MoodAnalytics.longestConsecutiveRun(days.filter { it.isLow }.map { it.date })

    /** 各星期几的记录天数与平均分，按周一到周日排列。 */
    val weekdayStats: List<WeekdayStat> = days
        .groupBy { it.date.dayOfWeek }
        .toSortedMap()
        .map { (dayOfWeek, list) ->
            val dayEntries = list.flatMap { it.entries }
            WeekdayStat(dayOfWeek, list.size, dayEntries.sumOf { it.mood } / dayEntries.size.toDouble())
        }

    /** 各标签的记录数与平均分，按记录数从多到少排列。[tagLabels] 提供目录里的显示名。 */
    val tagStats: List<TagStat> = tagLabels.keys.mapNotNull { id ->
        val matched = entries.filter { id in it.tagIds }
        if (matched.isEmpty()) {
            null
        } else {
            TagStat(id, tagLabels.getValue(id), matched.size, matched.sumOf { it.mood } / matched.size.toDouble())
        }
    }.sortedByDescending { it.count }
}

/** 心情数据的纯计算逻辑，不依赖 Android，可以直接在 JVM 上测试。 */
object MoodAnalytics {
    /** 日均分不超过这个值的日子算作低落日。 */
    const val LOW_DAY_AVERAGE = 2.0

    /** 至少有这么多天记录才判断走势。 */
    const val MIN_DAYS_FOR_TREND = 3

    /** 首尾变化量达到这个幅度才算上升或下降。 */
    const val TREND_CHANGE_THRESHOLD = 0.5

    /** 取出落在 [from, to]（含首尾）内的记录。 */
    fun inRange(entries: List<MoodEntry>, from: LocalDate, to: LocalDate): List<MoodEntry> =
        entries.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }

    fun summarize(
        entries: List<MoodEntry>,
        from: LocalDate,
        to: LocalDate,
        tagLabels: Map<String, String> = emptyMap(),
    ): PeriodStats = PeriodStats(from, to, inRange(entries, from, to), tagLabels)

    /**
     * 截止到 [today] 的连续记录天数。
     * 今天还没记录时不算断档，只要昨天有记录，连续天数仍然保留；再往前断掉则为 0。
     */
    fun currentStreak(entries: List<MoodEntry>, today: LocalDate): Int {
        val recorded = entries.asSequence()
            .map { it.date }
            .filter { !it.isAfter(today) }
            .toSortedSet()
        val last = recorded.lastOrNull() ?: return 0
        var cursor = when (last) {
            today -> today
            today.minusDays(1) -> last
            else -> return 0
        }
        var streak = 0
        while (cursor in recorded) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** 一串按日期升序的日期中，最长的一段连续日期的长度。 */
    internal fun longestConsecutiveRun(days: List<LocalDate>): Int {
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in days) {
            run = if (previous?.plusDays(1) == day) run + 1 else 1
            if (run > best) best = run
            previous = day
        }
        return best
    }
}
