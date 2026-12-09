package io.github.csn8079.moodtracker.domain.analytics

import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.model.MoodLevel.AWFUL
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GOOD
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GREAT
import io.github.csn8079.moodtracker.domain.model.MoodLevel.LOW
import io.github.csn8079.moodtracker.domain.model.MoodLevel.NEUTRAL
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.util.Fixtures.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class MoodAnalyticsTest {
    private val start = LocalDate.of(2026, 11, 10)
    private val today = LocalDate.of(2026, 12, 9)

    private fun statsOf(rangeDays: Int, vararg entries: MoodEntry): PeriodStats =
        MoodAnalytics.summarize(entries.toList(), start, start.plusDays(rangeDays - 1L), Tag.labelMap())

    @Test
    fun entriesOutsideTheRangeAreIgnored() {
        val inside = entry(4, start.plusDays(1))
        val stats = statsOf(7, inside, entry(5, start.minusDays(1)), entry(5, start.plusDays(7)))
        assertEquals(listOf(inside), stats.entries)
        assertEquals(7, stats.totalDays)
    }

    @Test
    fun averageWeighsEveryEntryEqually() {
        val stats = statsOf(3, entry(5, start), entry(5, start), entry(1, start.plusDays(1)))
        assertEquals(11.0 / 3, stats.average!!, 1e-9)
        assertEquals(5.0, stats.days.first().average, 1e-9)
        assertEquals(2, stats.recordedDays)
    }

    @Test
    fun averageIsNullWithoutEntries() {
        val stats = statsOf(3)
        assertNull(stats.average)
        assertNull(stats.bestDay)
        assertEquals(0, stats.recordedDays)
    }

    @Test
    fun pointsCoverEveryDayOfTheRange() {
        val stats = statsOf(5, entry(3, start), entry(4, start.plusDays(3)))
        assertEquals(5, stats.points.size)
        assertEquals(start, stats.points.first().date)
        assertEquals(listOf(start, start.plusDays(3)), stats.points.filter { it.average != null }.map { it.date })
        assertNull(stats.points[1].average)
        assertEquals(0, stats.points[1].count)
        assertEquals(4.0, stats.points[3].average!!, 1e-9)
        assertEquals(1, stats.points[3].count)
    }

    @Test
    fun bestAndWorstDayBreakTiesTowardTheMostRecentDay() {
        val stats = statsOf(
            10,
            entry(5, start),
            entry(5, start.plusDays(4)),
            entry(1, start.plusDays(1)),
            entry(1, start.plusDays(6)),
        )
        assertEquals(start.plusDays(4), stats.bestDay!!.date)
        assertEquals(start.plusDays(6), stats.worstDay!!.date)
    }

    @Test
    fun distributionCountsEveryLevelIncludingEmptyOnes() {
        val stats = statsOf(3, entry(2, start), entry(2, start), entry(4, start))
        assertEquals(mapOf(AWFUL to 0, LOW to 2, NEUTRAL to 0, GOOD to 1, GREAT to 0), stats.distribution)
    }

    @Test
    fun trendFollowsTheSlopeOfDailyAverages() {
        val rising = statsOf(
            5,
            entry(1, start),
            entry(2, start.plusDays(1)),
            entry(3, start.plusDays(2)),
            entry(4, start.plusDays(3)),
            entry(5, start.plusDays(4)),
        )
        assertEquals(Trend.RISING, rising.trend)
        assertEquals(4.0, rising.trendChange!!, 1e-9)

        val falling = statsOf(
            5,
            entry(5, start),
            entry(4, start.plusDays(1)),
            entry(3, start.plusDays(2)),
            entry(2, start.plusDays(3)),
            entry(1, start.plusDays(4)),
        )
        assertEquals(Trend.FALLING, falling.trend)
        assertEquals(-4.0, falling.trendChange!!, 1e-9)

        val flat = statsOf(5, entry(3, start), entry(3, start.plusDays(2)), entry(3, start.plusDays(4)))
        assertEquals(Trend.STABLE, flat.trend)
        assertEquals(0.0, flat.trendChange!!, 1e-9)
    }

    @Test
    fun trendNeedsThreeRecordedDays() {
        assertNull(statsOf(7, entry(3, start), entry(4, start.plusDays(1))).trend)
        assertNull(statsOf(7).trend)
    }

    @Test
    fun trendChangeIsTheFittedChangeAcrossTheWholeRange() {
        // 每天涨 1 分、记了 3 天，那么换算到 30 天的区间上首尾相差 29 分；同一天多记一条不会改变斜率
        val stats = statsOf(30, entry(5, start), entry(1, start), entry(4, start.plusDays(1)), entry(5, start.plusDays(2)))
        assertEquals(29.0, stats.trendChange!!, 1e-9)
    }

    @Test
    fun entriesInsideOneDayAreSortedByTime() {
        val late = entry(2, start, time = start.atTime(20, 0))
        val early = entry(4, start, time = start.atTime(8, 0))
        val stats = statsOf(1, late, early)
        assertEquals(listOf(early, late), stats.days.single().entries)
    }

    @Test
    fun weekdayStatsGroupDaysByDayOfWeek() {
        val stats = statsOf(10, entry(2, start), entry(4, start.plusDays(7)), entry(5, start.plusDays(2)))
        assertEquals(listOf(start.dayOfWeek, start.plusDays(2).dayOfWeek), stats.weekdayStats.map { it.dayOfWeek })
        val first = stats.weekdayStats.first()
        assertEquals(2, first.days)
        assertEquals(3.0, first.average, 1e-9)
    }

    @Test
    fun weekdayStatsRunFromMondayToSunday() {
        val everyDay = (0L until 7L).map { entry(3, start.plusDays(it)) }
        val stats = statsOf(7, *everyDay.toTypedArray())
        assertEquals(DayOfWeek.entries, stats.weekdayStats.map { it.dayOfWeek })
    }

    @Test
    fun tagStatsAreOrderedByCount() {
        val stats = statsOf(
            10,
            entry(4, start, Tag.EXERCISE, Tag.FRIENDS),
            entry(5, start.plusDays(1), Tag.EXERCISE),
            entry(2, start.plusDays(2), Tag.WORK),
        )
        assertEquals(listOf(Tag.EXERCISE.id, Tag.WORK.id, Tag.FRIENDS.id), stats.tagStats.map { it.id })
        assertEquals(listOf("运动", "工作", "朋友"), stats.tagStats.map { it.label })
        assertEquals(2, stats.tagStats.first().count)
        assertEquals(4.5, stats.tagStats.first().average, 1e-9)
    }

    @Test
    fun unregisteredTagIdsAreNotCounted() {
        // 目录里没有的标签 id（比如删除过的自定义标签）不参与统计
        val stats = statsOf(3, entry(3, start, time = start.atTime(12, 0)).copy(tags = "u_gone"))
        assertEquals(emptyList<TagStat>(), stats.tagStats)
    }

    @Test
    fun entryPointsKeepTheRealTimeOrder() {
        val morning = entry(2, start, time = start.atTime(8, 0))
        val evening = entry(5, start, time = start.atTime(21, 30))
        val nextDay = entry(4, start.plusDays(1), time = start.plusDays(1).atTime(9, 0))
        val stats = statsOf(2, evening, nextDay, morning)
        assertEquals(listOf(morning.createdAt, evening.createdAt, nextDay.createdAt), stats.entryPoints.map { it.time })
        assertEquals(listOf(2, 5, 4), stats.entryPoints.map { it.score })
    }

    @Test
    fun streaksCountConsecutiveDays() {
        val stats = statsOf(
            10,
            entry(3, start),
            entry(3, start.plusDays(1)),
            entry(1, start.plusDays(2)),
            entry(1, start.plusDays(3)),
            entry(1, start.plusDays(4)),
            entry(5, start.plusDays(8)),
        )
        assertEquals(5, stats.longestStreak)
        assertEquals(3, stats.longestLowRun)
    }

    @Test
    fun lowRunIsMeasuredByDailyAverage() {
        // 同一天里一条很差、一条很好，日均 3.0，不算低落日
        val stats = statsOf(3, entry(1, start), entry(5, start), entry(1, start.plusDays(1)), entry(2, start.plusDays(1)))
        assertEquals(1, stats.longestLowRun)
    }

    @Test
    fun currentStreakSurvivesATodayThatHasNotBeenRecordedYet() {
        val entries = listOf(
            entry(3, today.minusDays(3)),
            entry(3, today.minusDays(2)),
            entry(4, today.minusDays(1)),
            entry(5, today.plusDays(1)),
        )
        assertEquals(3, MoodAnalytics.currentStreak(entries, today))
        assertEquals(4, MoodAnalytics.currentStreak(entries + entry(2, today), today))
    }

    @Test
    fun currentStreakIsZeroOnceADayIsSkipped() {
        assertEquals(0, MoodAnalytics.currentStreak(listOf(entry(3, today.minusDays(3)), entry(3, today.minusDays(2))), today))
        assertEquals(0, MoodAnalytics.currentStreak(emptyList(), today))
        assertEquals(1, MoodAnalytics.currentStreak(listOf(entry(3, today.minusDays(1))), today))
    }
}
