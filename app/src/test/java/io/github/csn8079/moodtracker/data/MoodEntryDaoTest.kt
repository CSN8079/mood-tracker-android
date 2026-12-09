package io.github.csn8079.moodtracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GOOD
import io.github.csn8079.moodtracker.domain.model.MoodLevel.LOW
import io.github.csn8079.moodtracker.domain.model.Tag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.SQLiteMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** 在内存数据库上验证 SQL 本身：排序、查询、更新、删除是否与界面期望的一致。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
class MoodEntryDaoTest {
    private lateinit var database: MoodDatabase
    private lateinit var dao: MoodEntryDao

    private val day = LocalDate.of(2026, 12, 9)

    private fun entry(mood: Int, date: LocalDate, time: LocalDateTime, tags: String = "") = MoodEntry(
        mood = mood,
        tags = tags,
        epochDay = date.toEpochDay(),
        createdAt = time.atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(),
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodDatabase::class.java).allowMainThreadQueries().build()
        dao = database.moodEntryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun observeAllReturnsNewestDayAndTimeFirst() = runBlocking {
        val olderDay = entry(2, day.minusDays(3), day.minusDays(3).atTime(9, 0))
        val evening = entry(4, day, day.atTime(20, 0))
        val morning = entry(3, day, day.atTime(8, 0))
        listOf(olderDay, evening, morning).forEach { dao.insert(it) }

        val stored = dao.observeAll().first()

        assertEquals(listOf(evening, morning, olderDay), stored.map { it.copy(id = 0) })
    }

    @Test
    fun entriesSurviveRoundTripWithTagsAndNote() = runBlocking {
        val original = entry(4, day, day.atTime(13, 45), tags = "exercise,friends").copy(note = "爬山")
        val id = dao.insert(original)

        val stored = dao.getById(id)!!
        assertEquals(original.copy(id = 0), stored.copy(id = 0))
        assertEquals(listOf(Tag.EXERCISE.id, Tag.FRIENDS.id), stored.tagIds)
        assertEquals(4, stored.level.score)
        assertEquals(day, stored.date)
        assertEquals(LocalTime.of(13, 45), stored.time(ZoneId.of("Asia/Shanghai")))
    }

    @Test
    fun idsAreGeneratedAutomatically() = runBlocking {
        val first = dao.insert(entry(3, day, day.atTime(9, 0)))
        val second = dao.insert(entry(3, day, day.atTime(10, 0)))
        assertEquals(first + 1, second)
        assertEquals(2, dao.count())
    }

    @Test
    fun updateChangesTheStoredRow() = runBlocking {
        val id = dao.insert(entry(LOW.score, day, day.atTime(9, 0), tags = "work").copy(note = "改之前"))
        val original = dao.getById(id)!!

        dao.update(original.copy(mood = GOOD.score, note = "改之后", tags = "rest", epochDay = day.minusDays(1).toEpochDay()))

        val updated = dao.getById(id)!!
        assertEquals(GOOD.score, updated.mood)
        assertEquals("改之后", updated.note)
        assertEquals(listOf(Tag.REST.id), updated.tagIds)
        assertEquals(day.minusDays(1), updated.date)
        assertEquals(1, dao.count())
    }

    @Test
    fun deleteRemovesOnlyTheTarget() = runBlocking {
        val kept = dao.insert(entry(3, day, day.atTime(9, 0)))
        val removed = dao.insert(entry(3, day, day.atTime(10, 0)))

        dao.deleteById(removed)

        assertNull(dao.getById(removed))
        assertEquals(kept, dao.getById(kept)!!.id)
        assertEquals(1, dao.count())
    }

    @Test
    fun deletingAMissingEntryDoesNothing() = runBlocking {
        dao.deleteById(999)
        assertEquals(0, dao.count())
    }
}
