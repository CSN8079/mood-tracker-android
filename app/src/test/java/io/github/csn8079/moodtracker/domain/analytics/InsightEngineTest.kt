package io.github.csn8079.moodtracker.domain.analytics

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.domain.model.Tag.EXERCISE
import io.github.csn8079.moodtracker.domain.model.Tag.WORK
import io.github.csn8079.moodtracker.util.Fixtures.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class InsightEngineTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val from = today.minusDays(29)

    /** 以“今天”往前 30 天为当前区间，默认不带上一个区间。 */
    private fun report(vararg entries: MoodEntry, previous: List<MoodEntry> = emptyList()): InsightReport {
        val current = MoodAnalytics.summarize(entries.toList(), from, today, Tag.labelMap())
        val earlier = MoodAnalytics.summarize(previous, from.minusDays(30), from.minusDays(1), Tag.labelMap())
        return InsightEngine.generate(current, earlier, streak = 0)
    }

    /** 依次给出今天、昨天、前天……的心情分值。 */
    private fun daysAgo(vararg moods: Int): List<MoodEntry> =
        moods.mapIndexed { index, mood -> entry(mood, today.minusDays(index.toLong())) }

    /** 最近的一个星期 X（可能就是今天）。 */
    private fun mostRecent(dayOfWeek: DayOfWeek): LocalDate {
        val back = (today.dayOfWeek.value - dayOfWeek.value + 7) % 7
        return today.minusDays(back.toLong())
    }

    @Test
    fun fewerThanThreeRecordedDaysAsksForMoreData() {
        val report = report(entry(5, today), entry(4, today.minusDays(1)))
        assertTrue(report.needsMoreData)
        assertTrue(report.summary.first().contains("只有 2 天的记录"))
        assertEquals(1, report.suggestions.size)
    }

    @Test
    fun noEntriesAreDescribedPlainly() {
        val report = report()
        assertTrue(report.needsMoreData)
        assertTrue(report.summary.first().contains("还没有任何记录"))
        assertFalse(report.summary.isEmpty())
    }

    @Test
    fun summaryStatesTheNumbersBehindIt() {
        val report = report(*daysAgo(4, 2, 3).toTypedArray())
        assertFalse(report.needsMoreData)
        assertTrue(report.summary.first().contains("记录了 3 天、共 3 条心情"))
        assertTrue(report.summary.first().contains("平均心情 3.0（一般）"))
    }

    @Test
    fun previousPeriodIsComparedWhenItHasEnoughData() {
        val previous = (1..3).map { entry(2, from.minusDays(it.toLong())) }
        val report = report(*daysAgo(4, 4, 4, 4).toTypedArray(), previous = previous)
        assertTrue(report.summary.any { it.contains("高出 2.0") })
    }

    @Test
    fun previousPeriodIsSkippedWhenItIsTooSparse() {
        val previous = listOf(entry(1, from.minusDays(1)))
        val report = report(*daysAgo(4, 4, 4, 4).toTypedArray(), previous = previous)
        assertFalse(report.summary.any { it.contains("上一个") })
    }

    @Test
    fun risingTrendIsDescribed() {
        val report = report(*daysAgo(5, 4, 3, 2, 1).toTypedArray())
        assertTrue(report.summary.any { it.contains("上升趋势") })
    }

    @Test
    fun fallingTrendIsDescribed() {
        val report = report(*daysAgo(1, 2, 3, 4, 5).toTypedArray())
        assertTrue(report.summary.any { it.contains("下降趋势") })
    }

    @Test
    fun tagsThatLiftOrDrainTheMoodBecomeSuggestions() {
        val entries = (0 until 4).flatMap {
            listOf(
                entry(5, today.minusDays(it.toLong()), tags = arrayOf(EXERCISE)),
                entry(2, today.minusDays(it.toLong()), tags = arrayOf(WORK)),
                entry(3, today.minusDays(it.toLong())),
            )
        }
        val report = report(*entries.toTypedArray())
        val lift = report.suggestions.first { it.kind == SuggestionKind.HIGHLIGHT }
        assertTrue(lift.title.contains("运动"))
        assertTrue(lift.body.contains("4 条记录"))
        assertTrue(lift.body.contains("高出 1.7"))
        val drain = report.suggestions.first { it.kind == SuggestionKind.CAUTION }
        assertTrue(drain.title.contains("工作"))
        assertTrue(drain.body.contains("低 1.3"))
    }

    @Test
    fun tagsWithTooFewEntriesAreNotMentioned() {
        // “运动”只有 2 条记录，虽然都是很好的心情，但样本太少，不该下结论
        val entries = listOf(
            entry(5, today, tags = arrayOf(EXERCISE)),
            entry(3, today),
            entry(5, today.minusDays(1), tags = arrayOf(EXERCISE)),
            entry(3, today.minusDays(1)),
            entry(3, today.minusDays(2)),
        )
        val report = report(*entries.toTypedArray())
        assertFalse(report.needsMoreData)
        assertTrue(report.suggestions.none { it.title.contains("运动") || it.body.contains("运动") })
    }

    @Test
    fun weekdayRhythmBecomesASuggestion() {
        val monday = mostRecent(DayOfWeek.MONDAY)
        val friday = mostRecent(DayOfWeek.FRIDAY)
        val entries = (0 until 4).flatMap { week ->
            listOf(entry(2, monday.minusWeeks(week.toLong())), entry(5, friday.minusWeeks(week.toLong())))
        }
        val report = report(*entries.toTypedArray())
        val suggestion = report.suggestions.first { it.title.startsWith("周一") }
        assertTrue(suggestion.body.contains("周五是你的高光日"))
        assertTrue(suggestion.body.contains("（平均 5.0）"))
        assertTrue(suggestion.body.contains("周一相对低落（2.0）"))
    }

    @Test
    fun persistentlyLowMoodBringsACaringSuggestionFirst() {
        val report = report(*daysAgo(1, 1, 1, 1, 1, 3, 4).toTypedArray())
        val first = report.suggestions.first()
        assertEquals(SuggestionKind.CARE, first.kind)
        assertTrue(first.body.contains("12356"))
    }

    @Test
    fun aHighAverageWithoutLowDaysDoesNotTriggerTheCaringSuggestion() {
        val report = report(*daysAgo(5, 4, 5, 4, 5, 4, 5, 4, 5, 4).toTypedArray())
        assertTrue(report.suggestions.none { it.kind == SuggestionKind.CARE })
        assertTrue(report.summary.any { it.contains("整体状态很不错") })
    }

    @Test
    fun shareOfLowEntriesIsMentionedWhenItIsLarge() {
        val report = report(*daysAgo(1, 2, 4, 5, 4).toTypedArray())
        assertTrue(report.summary.toString(), report.summary.any { it.contains("有 40% 的记录落在「不好」或「很差」") })
    }

    @Test
    fun suggestionsAreCappedAtFourWithTheCaringOneKept() {
        // 连续两周每天都是低落的“工作”，前几天还有“运动”：关照、两个标签、星期规律、记录习惯五条都满足条件
        val entries = (0 until 14).flatMap { day ->
            buildList {
                add(entry(1, today.minusDays(day.toLong()), tags = arrayOf(WORK)))
                if (day < 6) add(entry(5, today.minusDays(day.toLong()), tags = arrayOf(EXERCISE)))
            }
        }
        val report = report(*entries.toTypedArray())
        assertEquals(4, report.suggestions.size)
        assertEquals(SuggestionKind.CARE, report.suggestions.first().kind)
    }

    @Test
    fun aSparseHistoryEncouragesRegularRecording() {
        val report = report(*daysAgo(4, 3, 4).toTypedArray())
        assertTrue(report.suggestions.any { it.title == "让记录更有规律" })
    }

    @Test
    fun aLongStreakIsAcknowledged() {
        val moods = IntArray(15) { if (it % 2 == 0) 4 else 3 }
        val report = InsightEngine.generate(
            current = MoodAnalytics.summarize(daysAgo(*moods), from, today, Tag.labelMap()),
            previous = null,
            streak = 8,
        )
        assertTrue(report.suggestions.any { it.title == "已经连续记录 8 天" })
    }

    @Test
    fun aSmoothHistoryStillHasSomethingToSay() {
        // 记录够多、心情平稳、没有标签也没有规律：兜底给一条鼓励
        val report = report(*daysAgo(*IntArray(16) { 3 }).toTypedArray())
        assertEquals(listOf("继续保持记录"), report.suggestions.map { it.title })
    }
}
