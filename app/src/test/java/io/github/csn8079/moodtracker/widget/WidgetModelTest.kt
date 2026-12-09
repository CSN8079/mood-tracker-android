package io.github.csn8079.moodtracker.widget

import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.util.Fixtures.TODAY
import io.github.csn8079.moodtracker.util.Fixtures.entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 小组件显示内容的计算规则。 */
class WidgetModelTest {

    @Test
    fun todaySummaryComesFromTheLatestDay() {
        val content = WidgetModel.build(
            listOf(
                entry(2, TODAY, time = TODAY.atTime(9, 0)),
                entry(5, TODAY, time = TODAY.atTime(20, 0)),
                entry(4, TODAY.minusDays(1)),
            ),
            TODAY,
        )
        assertTrue(content.hasEntryToday)
        assertEquals(2, content.todayCount)
        assertEquals(3.5, content.todayAverage!!, 1e-9)
        assertEquals(MoodLevel.NEUTRAL.emoji, content.todayEmoji)
        assertEquals(7, content.week.size)
        assertEquals(TODAY, content.week.last().date)
    }

    @Test
    fun anEmptyDayShowsTheCallToAction() {
        val content = WidgetModel.build(listOf(entry(4, TODAY.minusDays(3))), TODAY)
        assertFalse(content.hasEntryToday)
        assertEquals("＋", content.todayEmoji)
        assertNull(content.todayAverage)
        assertEquals(0, content.todayCount)
    }

    @Test
    fun theWeekCoversExactlySevenDaysIncludingToday() {
        val content = WidgetModel.build(emptyList(), TODAY)
        assertEquals((6L downTo 0L).map { TODAY.minusDays(it) }, content.week.map { it.date })
        assertTrue(content.week.all { it.average == null })
    }
}
