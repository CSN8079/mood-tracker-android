package io.github.csn8079.moodtracker.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class DailyReminderTest {

    @Test
    fun theDelayPointsAtTheNextOccurrence() {
        val evening = LocalDateTime.of(2026, 12, 9, 18, 0)
        // 21:30 还没到，今天晚上提醒
        assertEquals(3 * 60 + 30, DailyReminder.nextDelayMillis(evening, "21:30") / 60000)
        // 22:00 已过，排到明天 21:30
        assertEquals(23 * 60 + 30, DailyReminder.nextDelayMillis(LocalDateTime.of(2026, 12, 9, 22, 0), "21:30") / 60000)
        // 整点边界：恰好 21:30 已过，排到明天
        assertEquals(24 * 60, DailyReminder.nextDelayMillis(LocalDateTime.of(2026, 12, 9, 21, 30), "21:30") / 60000)
    }

    @Test
    fun malformedTimesFallBackWithinValidBounds() {
        val now = LocalDateTime.of(2026, 12, 9, 21, 29)
        // 空串回退到默认的 21:30，还差 1 分钟
        assertEquals(60_000L, DailyReminder.nextDelayMillis(now, ""))
        // 非法的数值被夹到合法范围内：99:99 变成 23:59
        assertEquals(150 * 60_000L, DailyReminder.nextDelayMillis(now, "99:99"))
    }

    @Test
    fun onlyQuietDaysGetNotified() {
        assertTrue(DailyReminder.shouldNotify(0))
        assertFalse(DailyReminder.shouldNotify(1))
        assertFalse(DailyReminder.shouldNotify(3))
    }
}
