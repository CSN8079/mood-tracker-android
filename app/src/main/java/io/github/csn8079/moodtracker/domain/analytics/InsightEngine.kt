package io.github.csn8079.moodtracker.domain.analytics

import io.github.csn8079.moodtracker.domain.model.MoodLevel
import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.abs

/** 建议的类别，界面据此选择图标与配色。 */
enum class SuggestionKind { CARE, HIGHLIGHT, CAUTION, RHYTHM, HABIT }

data class Suggestion(val kind: SuggestionKind, val title: String, val body: String)

/** 一个统计区间的总结：几句话的概述，以及最多若干条有数据依据的建议。 */
data class InsightReport(
    val summary: List<String>,
    val suggestions: List<Suggestion>,
    /** 记录太少，总结内容是提示用户继续记录。 */
    val needsMoreData: Boolean,
)

/**
 * 总结建议引擎。
 *
 * 完全离线，按固定规则把 [PeriodStats] 翻译成大白话：
 * 每一条建议都必须有数据支撑，样本太少的规律不会被写出来。
 */
object InsightEngine {
    private const val MIN_DAYS = 3
    private const val MIN_TAG_SAMPLES = 3
    private const val MIN_WEEKDAY_SAMPLES = 2
    private const val MIN_ENTRIES_FOR_LOW_SHARE = 10
    private const val MIN_DAYS_FOR_HIGH_NOTE = 10

    /** 标签平均分与整体平均分相差达到这个幅度，才会被认为有关联。 */
    private const val TAG_DELTA = 0.5

    /** 一周中最好与最差的星期几相差达到这个幅度，才会被当作规律。 */
    private const val WEEKDAY_GAP = 0.8

    private const val LOW_RUN_FOR_CARE = 4
    private const val LOW_AVERAGE_FOR_CARE = 2.5
    private const val LOW_SHARE_FOR_CARE = 0.4
    private const val LOW_SHARE_TO_MENTION = 0.3
    private const val HIGH_AVERAGE = 4.0
    private const val LOW_COVERAGE = 0.5
    private const val LONG_STREAK = 7
    private const val MAX_SUGGESTIONS = 4

    private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    /**
     * 生成 [current] 区间的总结。
     * [previous] 是紧挨在前面、长度相同的区间，用来做前后对比，没有时传 null；
     * [streak] 是截止到今天的连续记录天数。
     */
    fun generate(current: PeriodStats, previous: PeriodStats?, streak: Int): InsightReport {
        val summary = mutableListOf<String>()
        val suggestions = mutableListOf<Suggestion>()
        val totalDays = current.totalDays

        if (current.recordedDays < MIN_DAYS) {
            summary += if (current.recordedDays == 0) {
                "近 $totalDays 天还没有任何记录。"
            } else {
                "近 $totalDays 天里只有 ${current.recordedDays} 天的记录，还不足以看出规律。"
            }
            summary += "每天花几秒记下心情，这里的总结会随着记录慢慢变得准确。"
            suggestions += Suggestion(
                SuggestionKind.HABIT,
                "先养成记录的习惯",
                "心情没有对错，随手记一笔就好。攒够几天的记录，你就能看到自己的心情曲线和规律。",
            )
            return InsightReport(summary, suggestions, needsMoreData = true)
        }

        val average = current.average ?: return InsightReport(summary, suggestions, needsMoreData = true)

        // 概述
        summary += "近 $totalDays 天里，你记录了 ${current.recordedDays} 天、共 ${current.entries.size} 条心情，" +
            "平均心情 ${format(average)}（${MoodLevel.nearestTo(average).label}）。"

        if (previous != null && previous.recordedDays >= MIN_DAYS && previous.average != null) {
            val diff = average - previous.average
            summary += when {
                abs(diff) < 0.2 -> "和上一个 ${previous.totalDays} 天相比，整体基本持平。"
                diff > 0 -> "和上一个 ${previous.totalDays} 天相比，平均心情高出 ${format(diff)}。"
                else -> "和上一个 ${previous.totalDays} 天相比，平均心情低了 ${format(-diff)}。"
            }
        }

        summary += when (current.trend) {
            Trend.RISING -> "把每天的记录连起来看，心情整体呈上升趋势，最近比区间开始时更轻松。"
            Trend.FALLING -> "把每天的记录连起来看，心情整体呈下降趋势，最近不如区间开始时轻快。"
            Trend.STABLE -> "整体走势平稳，没有明显的大起大落。"
            null -> "记录的日子比较分散，暂时看不出明确的走势。"
        }

        val lowShare = current.entries.count { it.mood <= MoodLevel.LOW.score }.toDouble() / current.entries.size
        if (lowShare >= LOW_SHARE_TO_MENTION) {
            summary += "有 ${percent(lowShare)}% 的记录落在「${MoodLevel.LOW.label}」或「${MoodLevel.AWFUL.label}」。"
        }
        if (average >= HIGH_AVERAGE && current.recordedDays >= MIN_DAYS_FOR_HIGH_NOTE) {
            summary += "这段时间整体状态很不错，可以留意一下是什么在给你补充能量。"
        }

        // 1. 持续低落时的关照
        val needsCare = current.longestLowRun >= LOW_RUN_FOR_CARE ||
            (average < LOW_AVERAGE_FOR_CARE && current.recordedDays >= 7) ||
            (lowShare >= LOW_SHARE_FOR_CARE && current.entries.size >= MIN_ENTRIES_FOR_LOW_SHARE)
        if (needsCare) {
            suggestions += Suggestion(
                SuggestionKind.CARE,
                "照顾一下自己",
                "最近一段时间心情偏低。情绪低落、失眠或提不起劲的状态如果持续两周以上，" +
                    "请试着和信任的人聊聊，或寻求专业的心理支持。全国心理援助热线：12356。",
            )
        }

        // 2. 值得多做的事：带这个标签的日子明显更开心
        current.tagStats
            .filter { it.count >= MIN_TAG_SAMPLES && it.average - average >= TAG_DELTA }
            .maxByOrNull { it.average }
            ?.let { best ->
                suggestions += Suggestion(
                    SuggestionKind.HIGHLIGHT,
                    "多安排一点「${best.tag.label}」",
                    "带有「${best.tag.label}」标签的 ${best.count} 条记录，平均心情比平时高出 ${format(best.average - average)}。" +
                        "不妨把它多排进接下来的日程里。",
                )
            }

        // 3. 消耗心力的标签：带这个标签的日子明显更低落
        current.tagStats
            .filter { it.count >= MIN_TAG_SAMPLES && average - it.average >= TAG_DELTA }
            .minByOrNull { it.average }
            ?.let { worst ->
                suggestions += Suggestion(
                    SuggestionKind.CAUTION,
                    "留意「${worst.tag.label}」带来的消耗",
                    "出现「${worst.tag.label}」的日子里，平均心情比平时低 ${format(average - worst.average)}。" +
                        "下次再遇到，可以搭配一件让你放松的事，或者写下当时的想法。",
                )
            }

        // 4. 星期规律
        val weekdaySamples = current.weekdayStats.filter { it.days >= MIN_WEEKDAY_SAMPLES }
        val bestWeekday = weekdaySamples.maxByOrNull { it.average }
        val worstWeekday = weekdaySamples.minByOrNull { it.average }
        if (bestWeekday != null && worstWeekday != null &&
            bestWeekday.dayOfWeek != worstWeekday.dayOfWeek &&
            bestWeekday.average - worstWeekday.average >= WEEKDAY_GAP
        ) {
            val bestName = weekdayName(bestWeekday.dayOfWeek)
            val worstName = weekdayName(worstWeekday.dayOfWeek)
            suggestions += Suggestion(
                SuggestionKind.RHYTHM,
                "${worstName}给自己加点甜",
                "${bestName}是你的高光日（平均 ${format(bestWeekday.average)}），而${worstName}相对低落（${format(worstWeekday.average)}）。" +
                    "可以在${worstName}留一段属于自己的时间，做点小小的、值得期待的事。",
            )
        }

        // 5. 走势提示（已经给出关照建议时不再重复提醒低落）
        when (current.trend) {
            Trend.FALLING -> if (!needsCare) {
                suggestions += Suggestion(
                    SuggestionKind.CAUTION,
                    "给回落的情绪一点支撑",
                    "最近的心情有所回落。保证睡眠、适度活动、和朋友聊聊，这些小事通常都有帮助。",
                )
            }
            Trend.RISING -> suggestions += Suggestion(
                SuggestionKind.HIGHLIGHT,
                "把好的状态延续下去",
                "最近的心情在稳步变好。回想一下这段时间做对了什么，把它变成日常的一部分。",
            )
            Trend.STABLE, null -> Unit
        }

        // 6. 记录习惯
        val coverage = current.recordedDays.toDouble() / totalDays
        if (coverage < LOW_COVERAGE) {
            suggestions += Suggestion(
                SuggestionKind.HABIT,
                "让记录更有规律",
                "近 $totalDays 天只记录了 ${current.recordedDays} 天。每天固定一个时间记一笔（比如睡前），" +
                    "趋势和建议都会更可靠。",
            )
        } else if (streak >= LONG_STREAK) {
            suggestions += Suggestion(
                SuggestionKind.HABIT,
                "已经连续记录 $streak 天",
                "规律记录不仅让总结更准确，本身也是一种很好的自我觉察练习，继续保持。",
            )
        }

        if (suggestions.isEmpty()) {
            suggestions += Suggestion(
                SuggestionKind.HABIT,
                "继续保持记录",
                "暂时没有发现特别明显的规律。记录越积越多，总结会越来越贴近你的真实状态。",
            )
        }

        return InsightReport(summary, suggestions.take(MAX_SUGGESTIONS), needsMoreData = false)
    }

    private fun format(value: Double): String = String.format(Locale.CHINA, "%.1f", value)

    private fun percent(fraction: Double): Long = Math.round(fraction * 100)

    private fun weekdayName(dayOfWeek: DayOfWeek): String = WEEKDAY_NAMES[dayOfWeek.value - 1]
}
