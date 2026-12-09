package io.github.csn8079.moodtracker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.csn8079.moodtracker.domain.model.MoodLevel.GREAT
import io.github.csn8079.moodtracker.domain.model.MoodLevel.LOW
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.domain.model.Tag.EXERCISE
import io.github.csn8079.moodtracker.domain.model.Tag.FRIENDS
import io.github.csn8079.moodtracker.domain.model.Tag.SLEEP
import io.github.csn8079.moodtracker.domain.model.Tag.WORK
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.SQLiteMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** 仓库把界面上的输入（等级、标签、日期、时刻）翻译成数据库里的字段，这里验证翻译规则。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
class MoodRepositoryTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val date = LocalDate.of(2026, 12, 8)
    private lateinit var database: MoodDatabase
    private lateinit var repository: MoodRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodDatabase::class.java).allowMainThreadQueries().build()
        repository = MoodRepository(database.moodEntryDao(), database.customTagDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun addStoresTheLocalDateAndTheInstant() = runBlocking {
        val id = repository.add(GREAT, "很棒的一天", setOf(SLEEP.id, EXERCISE.id), date, LocalTime.of(21, 30), zone)

        val stored = repository.get(id)!!
        assertEquals(GREAT.score, stored.mood)
        assertEquals(date.toEpochDay(), stored.epochDay)
        assertEquals(date, stored.date)
        assertEquals(
            date.atTime(21, 30).atZone(zone).toInstant().toEpochMilli(),
            stored.createdAt,
        )
        assertEquals("很棒的一天", stored.note)
        // 标签按目录顺序保存，而不是按点选顺序
        assertEquals("exercise,sleep", stored.tags)
        assertEquals(listOf(EXERCISE.id, SLEEP.id), stored.tagIds)
    }

    @Test
    fun noteIsTrimmedAndTruncated() = runBlocking {
        val longNote = "  " + "心".repeat(MoodRepository.MAX_NOTE_LENGTH + 20) + "  "
        val id = repository.add(LOW, longNote, emptySet(), date, LocalTime.NOON, zone)
        assertEquals("心".repeat(MoodRepository.MAX_NOTE_LENGTH), repository.get(id)!!.note)
    }

    @Test
    fun theSameDayCanBeRecordedMoreThanOnce() = runBlocking {
        val morning = repository.add(LOW, "早上", emptySet(), date, LocalTime.of(8, 0), zone)
        val evening = repository.add(GREAT, "晚上", emptySet(), date, LocalTime.of(21, 0), zone)
        val stored = repository.entries.first()
        assertEquals(listOf(evening, morning), stored.map { it.id })
    }

    @Test
    fun updateKeepsTheTimeOfDayWhenTheDateChanges() = runBlocking {
        val id = repository.add(LOW, "原来", setOf(WORK.id), date, LocalTime.of(19, 45), zone)
        val original = repository.get(id)!!
        val anotherDay = date.minusDays(5)

        repository.update(original, GREAT, "现在", setOf(FRIENDS.id), anotherDay, zone)

        val updated = repository.get(id)!!
        assertEquals(anotherDay, updated.date)
        assertEquals(19 * 60 + 45, updated.time(zone).toSecondOfDay() / 60)
        assertEquals(GREAT.score, updated.level.score)
        assertEquals("现在", updated.note)
        assertEquals(listOf(FRIENDS.id), updated.tagIds)
        assertEquals(1, repository.entries.first().size)
    }

    @Test
    fun deleteRemovesTheEntry() = runBlocking {
        val id = repository.add(LOW, "", emptySet(), date, LocalTime.NOON, zone)
        repository.delete(id)
        assertNull(repository.get(id))
        assertEquals(emptyList<MoodEntry>(), repository.entries.first())
    }

    @Test
    fun customTagsJoinTheCatalogAndRejectDuplicates() = runBlocking {
        assertEquals(AddTagResult.Invalid, repository.addCustomTag("   "))
        val added = repository.addCustomTag("咖啡") as AddTagResult.Added
        assertEquals("咖啡", added.tag.label)
        assertEquals(AddTagResult.Duplicate, repository.addCustomTag("咖啡"))
        // 内置标签的同名标签也不允许
        assertEquals(AddTagResult.Duplicate, repository.addCustomTag(Tag.WORK.label))

        val catalog = repository.catalog.first()
        assertEquals(Tag.entries.size + 1, catalog.size)
        assertEquals("咖啡", catalog.last().label)
        assertFalse(catalog.last().builtin)

        // 删除后目录恢复，记录不受影响
        repository.deleteCustomTag(added.tag.id)
        assertEquals(Tag.entries.size, repository.catalog.first().size)
    }

    @Test
    fun restoreReplacesEverythingInOneGo() = runBlocking {
        repository.add(LOW, "旧数据", emptySet(), date, LocalTime.NOON, zone)
        repository.addCustomTag("旧标签")

        val entry = MoodEntry(mood = 4, note = "恢复的", tags = "work,u_new", epochDay = date.toEpochDay(), createdAt = 1L)
        val tag = CustomTagEntity(id = "u_new", label = "新标签", createdAt = 1L, sort = 1)
        repository.restore(listOf(entry), listOf(tag))

        val stored = repository.entries.first()
        assertEquals(listOf(entry.copy(id = stored.single().id)), stored)
        assertEquals(listOf(tag), database.customTagDao().getAll())
        val catalog = repository.catalog.first()
        assertTrue(catalog.any { it.id == "u_new" && it.label == "新标签" })
    }
}
