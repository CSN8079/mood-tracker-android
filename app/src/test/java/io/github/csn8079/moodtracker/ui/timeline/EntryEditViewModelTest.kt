package io.github.csn8079.moodtracker.ui.timeline

import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GREAT
import io.github.csn8079.moodtracker.domain.model.MoodLevel.LOW
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.util.FakeMoodEntryDao
import io.github.csn8079.moodtracker.util.Fixtures
import io.github.csn8079.moodtracker.util.Fixtures.TODAY
import io.github.csn8079.moodtracker.util.Fixtures.entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class EntryEditViewModelTest {
    private val dao = FakeMoodEntryDao()
    private val recordedAt = LocalDateTime.of(2026, 12, 1, 21, 30)
    private var entryId = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun insertOriginalEntry(): Long = dao.insert(
        entry(LOW.score, recordedAt.toLocalDate(), time = recordedAt, note = "原本的笔记", tags = arrayOf(Tag.WORK)),
    )

    private fun viewModelFor(id: Long = entryId, clock: () -> LocalDate = { TODAY }) =
        EntryEditViewModel(MoodRepository(dao), id, Fixtures.ZONE, clock)

    @Test
    fun theEntryIsLoadedIntoTheForm() = runTest {
        entryId = insertOriginalEntry()
        val viewModel = viewModelFor()
        assertTrue(viewModel.uiState.value.loading)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(LOW, state.mood)
        assertEquals("原本的笔记", state.note)
        assertEquals(setOf(Tag.WORK), state.tags)
        assertEquals(recordedAt.toLocalDate(), state.date)
        assertTrue(state.canSave)
    }

    @Test
    fun aMissingEntryReportsNotFound() = runTest {
        val viewModel = viewModelFor(id = 42)
        advanceUntilIdle()
        assertEquals(EntryEditEvent.NotFound, viewModel.events.first())
    }

    @Test
    fun savingChangesTheEntryAndKeepsItsTimeOfDay() = runTest {
        entryId = insertOriginalEntry()
        val viewModel = viewModelFor()
        advanceUntilIdle()

        viewModel.selectMood(GREAT)
        viewModel.updateNote("改过的笔记")
        viewModel.toggleTag(Tag.WORK)
        viewModel.toggleTag(Tag.FRIENDS)
        viewModel.changeDate(TODAY.minusDays(1))
        viewModel.save()
        advanceUntilIdle()

        assertEquals(EntryEditEvent.Saved, viewModel.events.first())
        val updated = dao.getById(entryId)!!
        assertEquals(GREAT.score, updated.mood)
        assertEquals("改过的笔记", updated.note)
        assertEquals("friends", updated.tags)
        assertEquals(TODAY.minusDays(1), updated.date)
        assertEquals(21 * 60 + 30, updated.time(Fixtures.ZONE).toSecondOfDay() / 60)
    }

    @Test
    fun deleteRemovesTheEntryOnce() = runTest {
        entryId = insertOriginalEntry()
        val viewModel = viewModelFor()
        advanceUntilIdle()

        viewModel.requestDelete()
        assertTrue(viewModel.uiState.value.confirmDelete)
        viewModel.cancelDelete()
        assertFalse(viewModel.uiState.value.confirmDelete)

        viewModel.delete()
        viewModel.delete()
        advanceUntilIdle()

        assertEquals(EntryEditEvent.Deleted, viewModel.events.first())
        assertNull(dao.getById(entryId))
    }

    @Test
    fun aFutureDateIsRejected() = runTest {
        entryId = insertOriginalEntry()
        val viewModel = viewModelFor()
        advanceUntilIdle()
        viewModel.changeDate(TODAY.plusDays(1))
        assertEquals(recordedAt.toLocalDate(), viewModel.uiState.value.date)
    }

    @Test
    fun aNewDayIsPickedUpWhenThePageComesBack() = runTest {
        entryId = insertOriginalEntry()
        var now = TODAY
        val viewModel = viewModelFor(clock = { now })
        advanceUntilIdle()
        assertEquals(TODAY, viewModel.uiState.value.today)

        now = TODAY.plusDays(1)
        viewModel.refreshToday()
        // 新的“今天”可以改了，明天仍然不行
        viewModel.changeDate(now)
        assertEquals(now, viewModel.uiState.value.date)
        viewModel.changeDate(now.plusDays(1))
        assertEquals(now, viewModel.uiState.value.date)
    }

    @Test
    fun theTimelineMarksTodayFromTheCurrentDate() = runTest {
        var now = TODAY
        val viewModel = TimelineViewModel(MoodRepository(FakeMoodEntryDao()), Fixtures.ZONE) { now }
        backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()
        assertEquals(TODAY, viewModel.uiState.value.today)

        now = TODAY.plusDays(1)
        viewModel.refreshToday()
        advanceUntilIdle()
        assertEquals(now, viewModel.uiState.value.today)
        assertTrue(viewModel.uiState.value.loaded)
    }

    @Test
    fun timelineGroupsEntriesByDayNewestFirst() {
        val older = entry(LOW.score, TODAY.minusDays(3))
        val yesterdayMorning = entry(GREAT.score, TODAY.minusDays(1), time = TODAY.minusDays(1).atTime(8, 0))
        val yesterdayEvening = entry(LOW.score, TODAY.minusDays(1), time = TODAY.minusDays(1).atTime(20, 0))
        val groups = TimelineViewModel.groupByDay(listOf(yesterdayEvening, older, yesterdayMorning))

        assertEquals(listOf(TODAY.minusDays(1), TODAY.minusDays(3)), groups.map { it.date })
        assertEquals(listOf(yesterdayEvening, yesterdayMorning), groups[0].entries)
        assertEquals(3.5, groups[0].average, 1e-9)
    }
}
