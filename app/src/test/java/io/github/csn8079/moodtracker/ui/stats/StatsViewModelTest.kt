package io.github.csn8079.moodtracker.ui.stats

import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.analytics.Trend
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.util.FakeCustomTagDao
import io.github.csn8079.moodtracker.util.FakeMoodEntryDao
import io.github.csn8079.moodtracker.util.Fixtures.TODAY
import io.github.csn8079.moodtracker.util.Fixtures.entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {
    private val dao = FakeMoodEntryDao()
    private lateinit var viewModel: StatsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel = StatsViewModel(MoodRepository(dao, FakeCustomTagDao())) { TODAY }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** 统计状态只在被订阅时才计算，测试里需要一个一直存在的订阅者。 */
    private fun TestScope.subscribeAndIdle() {
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
    }

    @Test
    fun theDefaultRangeIsThirtyDays() = runTest {
        subscribeAndIdle()
        assertEquals(30, viewModel.uiState.value.rangeDays)
        assertNull(viewModel.uiState.value.current?.average)
        assertEquals(30, viewModel.uiState.value.current?.totalDays)
    }

    @Test
    fun entriesAreSummarizedWithinTheSelectedRange() = runTest {
        dao.insert(entry(5, TODAY))
        dao.insert(entry(1, TODAY.minusDays(10)))
        dao.insert(entry(5, TODAY.minusDays(40)))
        subscribeAndIdle()

        val current = viewModel.uiState.value.current!!
        assertEquals(3.0, current.average!!, 1e-9)
        assertEquals(2, current.recordedDays)
        assertTrue(current.tagStats.isEmpty())
        // 上一个区间紧挨着当前区间之前
        assertEquals(TODAY.minusDays(59), viewModel.uiState.value.previous?.from)

        viewModel.setRange(7)
        advanceUntilIdle()

        assertEquals(7, viewModel.uiState.value.rangeDays)
        assertEquals(5.0, viewModel.uiState.value.current!!.average!!, 1e-9)
        assertEquals(TODAY.minusDays(13), viewModel.uiState.value.previous?.from)
    }

    @Test
    fun theStreakCountsBackFromToday() = runTest {
        dao.insert(entry(4, TODAY))
        dao.insert(entry(4, TODAY.minusDays(1)))
        dao.insert(entry(4, TODAY.minusDays(2)))
        subscribeAndIdle()
        assertEquals(3, viewModel.uiState.value.streak)
    }

    @Test
    fun insightsFollowTheData() = runTest {
        subscribeAndIdle()
        assertTrue(viewModel.uiState.value.insights!!.needsMoreData)

        (0 until 5).forEach { dao.insert(entry(5, TODAY.minusDays(it.toLong()), tags = arrayOf(Tag.EXERCISE))) }
        advanceUntilIdle()

        val report = viewModel.uiState.value.insights!!
        assertFalse(report.needsMoreData)
        assertEquals(Trend.STABLE, viewModel.uiState.value.current!!.trend)
        assertTrue(report.summary.first().contains("记录了 5 天"))
    }

    @Test
    fun theRangeMovesWhenThePageComesBackOnANewDay() = runTest {
        var now = TODAY
        dao.insert(entry(4, TODAY))
        // 换成一个能手动拨动的时钟
        viewModel = StatsViewModel(MoodRepository(dao, FakeCustomTagDao())) { now }
        subscribeAndIdle()
        assertEquals(TODAY.minusDays(29), viewModel.uiState.value.current?.from)
        assertEquals(1, viewModel.uiState.value.streak)

        now = TODAY.plusDays(2)
        advanceUntilIdle()
        // 还没有回到前台：仍然按原来的“今天”统计
        assertEquals(TODAY.minusDays(29), viewModel.uiState.value.current?.from)

        viewModel.refreshToday()
        advanceUntilIdle()
        assertEquals(now.minusDays(29), viewModel.uiState.value.current?.from)
        assertEquals(now, viewModel.uiState.value.current?.to)
        // 最近的一条记录已经是两天前，不算连续记录
        assertEquals(0, viewModel.uiState.value.streak)
    }
}
