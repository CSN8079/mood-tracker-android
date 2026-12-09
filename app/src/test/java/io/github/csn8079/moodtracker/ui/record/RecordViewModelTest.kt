package io.github.csn8079.moodtracker.ui.record

import io.github.csn8079.moodtracker.data.AddTagResult
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GOOD
import io.github.csn8079.moodtracker.domain.model.MoodLevel.NEUTRAL
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.util.FakeCustomTagDao
import io.github.csn8079.moodtracker.util.FakeMoodEntryDao
import io.github.csn8079.moodtracker.util.Fixtures
import io.github.csn8079.moodtracker.util.Fixtures.TODAY
import io.github.csn8079.moodtracker.util.Fixtures.entry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

@OptIn(ExperimentalCoroutinesApi::class)
class RecordViewModelTest {
    private val dao = FakeMoodEntryDao()
    private val customTags = FakeCustomTagDao()
    private lateinit var repository: MoodRepository
    private lateinit var viewModel: RecordViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        repository = MoodRepository(dao, customTags)
        viewModel = RecordViewModel(repository, Fixtures.ZONE) { TODAY }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theFormStartsEmptyOnTodayAndCannotBeSaved() = runTest {
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(TODAY, state.date)
        assertNull(state.mood)
        assertFalse(state.canSave)
        // 标签目录里至少有内置标签
        assertTrue(state.catalog.any { it.id == Tag.WORK.id && it.builtin })
        viewModel.save()
        advanceUntilIdle()
        assertEquals(0, dao.count())
    }

    @Test
    fun savingWritesTheEntryThenClearsTheForm() = runTest {
        viewModel.selectMood(GOOD)
        viewModel.updateNote("  散步很舒服  ")
        viewModel.toggleTag(Tag.EXERCISE.id)
        viewModel.toggleTag(Tag.SLEEP.id)
        advanceUntilIdle()

        viewModel.save()
        advanceUntilIdle()

        assertEquals(RecordEvent.Saved(GOOD), viewModel.events.first())
        val state = viewModel.uiState.value
        assertNull(state.mood)
        assertEquals("", state.note)
        assertEquals(emptySet<String>(), state.tags)
        assertEquals(TODAY, state.date)
        assertFalse(state.isSaving)

        val stored = dao.observeAll().first().single()
        assertEquals(GOOD.score, stored.mood)
        assertEquals("散步很舒服", stored.note)
        assertEquals("exercise,sleep", stored.tags)
        assertEquals(TODAY.toEpochDay(), stored.epochDay)
        // 保存后表单下方能看到这一天的记录
        assertEquals(listOf(stored), state.entriesOnDate)
    }

    @Test
    fun theNoteIsCappedToTheMaximumLength() = runTest {
        viewModel.updateNote("心".repeat(MoodRepository.MAX_NOTE_LENGTH + 50))
        assertEquals(MoodRepository.MAX_NOTE_LENGTH, viewModel.uiState.value.note.length)
    }

    @Test
    fun togglingATagTwiceDeselectsIt() = runTest {
        viewModel.toggleTag(Tag.FAMILY.id)
        assertEquals(setOf(Tag.FAMILY.id), viewModel.uiState.value.tags)
        viewModel.toggleTag(Tag.FAMILY.id)
        assertEquals(emptySet<String>(), viewModel.uiState.value.tags)
    }

    @Test
    fun aCustomTagCanBeAddedAndDeleted() = runTest {
        advanceUntilIdle()
        assertNull(viewModel.createTag("咖啡"))
        advanceUntilIdle()
        val created = viewModel.uiState.value.catalog.last { !it.builtin }
        assertEquals("咖啡", created.label)
        assertTrue(created.id in viewModel.uiState.value.tagLabels.keys)

        assertEquals("已经有同名的标签了", viewModel.createTag(" 咖啡 "))
        assertEquals("名称不能为空", viewModel.createTag("   "))

        viewModel.toggleTag(created.id)
        viewModel.deleteTag(created)
        advanceUntilIdle()
        assertEquals(0, customTags.count())
        assertFalse(created.id in viewModel.uiState.value.tags)
    }

    @Test
    fun theSelectedDateDecidesWhichEntriesAreShown() = runTest {
        val older = entry(NEUTRAL.score, TODAY.minusDays(2), time = TODAY.minusDays(2).atTime(9, 0))
        dao.insert(entry(NEUTRAL.score, TODAY))
        dao.insert(older)
        dao.insert(entry(NEUTRAL.score, TODAY.plusDays(3)))
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.entriesOnDate.size)

        viewModel.changeDate(TODAY.minusDays(2))
        advanceUntilIdle()
        // 假 DAO 会给插入的记录分配 id，比较时忽略它
        assertEquals(listOf(older.copy(id = 0)), viewModel.uiState.value.entriesOnDate.map { it.copy(id = 0) })
    }

    @Test
    fun aFutureDateIsRejected() = runTest {
        viewModel.changeDate(TODAY.plusDays(1))
        assertEquals(TODAY, viewModel.uiState.value.date)
    }

    @Test
    fun aBackfilledEntryIsFiledUnderTheChosenDate() = runTest {
        val yesterday: LocalDate = TODAY.minusDays(1)
        viewModel.changeDate(yesterday)
        viewModel.selectMood(MoodLevel.LOW)
        viewModel.save()
        advanceUntilIdle()
        assertEquals(yesterday.toEpochDay(), dao.observeAll().first().single().epochDay)
    }

    @Test
    fun comingBackOnANewDayMovesTheFormToTheNewToday() = runTest {
        var now = TODAY
        val viewModel = RecordViewModel(MoodRepository(dao, customTags), Fixtures.ZONE) { now }
        advanceUntilIdle()

        // 应用在后台跨过午夜，回到前台
        now = TODAY.plusDays(1)
        viewModel.refreshToday()
        assertEquals(now, viewModel.uiState.value.today)
        assertEquals(now, viewModel.uiState.value.date)

        viewModel.selectMood(GOOD)
        viewModel.save()
        advanceUntilIdle()
        // 记录归到新的一天，而不是页面打开时的那一天
        assertEquals(now.toEpochDay(), dao.observeAll().first().single().epochDay)
    }

    @Test
    fun aBackfillDateIsKeptWhenTheDayChanges() = runTest {
        var now = TODAY
        val viewModel = RecordViewModel(MoodRepository(dao, customTags), Fixtures.ZONE) { now }
        val backfill = TODAY.minusDays(3)
        viewModel.changeDate(backfill)

        now = TODAY.plusDays(1)
        viewModel.refreshToday()
        assertEquals(backfill, viewModel.uiState.value.date)

        // 新的“今天”可以选了，明天仍然不行
        viewModel.changeDate(TODAY)
        assertEquals(TODAY, viewModel.uiState.value.date)
        viewModel.changeDate(now.plusDays(1))
        assertEquals(TODAY, viewModel.uiState.value.date)
    }

    @Test
    fun refreshingOnTheSameDayLeavesTheDraftAlone() = runTest {
        val viewModel = RecordViewModel(MoodRepository(dao, customTags), Fixtures.ZONE) { TODAY }
        viewModel.selectMood(GOOD)
        viewModel.updateNote("还没写完的草稿")
        val before = viewModel.uiState.value
        viewModel.refreshToday()
        assertEquals(before, viewModel.uiState.value)
    }
}
