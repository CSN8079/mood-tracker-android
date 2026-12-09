package io.github.csn8079.moodtracker

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.Tag
import io.github.csn8079.moodtracker.ui.util.monthDayWeekday
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 端到端的界面冒烟测试：在 Robolectric 上启动真实的 Activity 和内存数据库，
 * 像用户一样点击、输入、切换页面，验证从记录到查看趋势、总结的完整流程。
 *
 * 运行在 API 35 而不是与 compileSdk 一致的 API 34：Robolectric 自带的 ShadowVirtualDeviceManager
 * 引用了 API 34 镜像包里不存在的 VirtualDeviceListener，在 API 34 上只要创建窗口就会崩溃。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = TestMoodTrackerApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// 应用不联网，关掉 Robolectric 内置的 Conscrypt，避免它在本机初始化失败
@ConscryptMode(ConscryptMode.Mode.OFF)
class MoodTrackerAppTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val activity get() = composeRule.activity
    private val repository: MoodRepository
        get() = ApplicationProvider.getApplicationContext<TestMoodTrackerApplication>().container.repository

    private fun string(resId: Int, vararg args: Any): String = activity.getString(resId, *args)

    private fun addEntry(mood: Int, daysAgo: Long, note: String = "", vararg tags: Tag) {
        runBlocking {
            repository.add(
                level = MoodLevel.fromScore(mood)!!,
                note = note,
                tags = tags.map { it.id }.toSet(),
                date = LocalDate.now().minusDays(daysAgo),
                time = LocalTime.of(20, 15),
                zone = ZoneId.systemDefault(),
            )
        }
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForContentDescription(description: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * 设置了 -PscreenshotDir=<目录> 时，把当前页面截图保存到该目录。
     * Robolectric 不会自动产生 View 绘制帧，所以直接把窗口视图画到 Bitmap 上（需要 NATIVE 图形模式）。
     */
    private fun snapshot(name: String) {
        val directory = System.getProperty("moodtracker.screenshotDir")?.let(::File) ?: return
        composeRule.waitForIdle()
        val decorView = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
        decorView.draw(Canvas(bitmap))
        directory.mkdirs()
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 造出近 24 天的历史：有高有低，带标签和部分笔记，让每个页面都有真实的内容可看。 */
    private fun seedRichHistory() {
        val pattern = intArrayOf(3, 4, 2, 3, 5, 4, 4, 2, 3, 3, 4, 5, 4, 3, 2, 3, 4, 4, 5, 4, 3, 2, 3, 4)
        val notes = mapOf(
            0 to "下班去跑了步，出了一身汗。",
            1 to "项目终于收尾了，晚上睡得特别踏实。",
            4 to "早上跑了五公里，一整天都很有精神。",
            5 to "顺利开完周会，中午还小睡了一会儿。",
            6 to "和朋友约着打了球。",
            7 to "有点低落，晚饭也没胃口。",
            9 to "没什么特别的一天。",
            10 to "和朋友吃了火锅，聊到很晚。",
            11 to "周末爬山，山顶的风很舒服。",
            14 to "和朋友聊了些烦心事。",
            17 to "按时下班，晚上睡得很香。",
            20 to "天气很好，中午出去走了走。",
            21 to "失眠到两点，第二天整个人都是懵的。",
        )
        pattern.forEachIndexed { index, mood ->
            val tags = when (index % 4) {
                0 -> arrayOf(Tag.EXERCISE)
                1 -> arrayOf(Tag.WORK, Tag.SLEEP)
                2 -> arrayOf(Tag.FRIENDS)
                else -> emptyArray()
            }
            addEntry(mood, index.toLong(), notes[index].orEmpty(), *tags)
        }
    }

    /** 依次走遍四个页面，每一步都等数据渲染出来，并在开了截图时留下一张图。 */
    private fun capturePages(prefix: String) {
        snapshot("${prefix}01_record_empty")

        composeRule.onNodeWithContentDescription("不错").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("下班路上看到很美的晚霞")
        // 同一个词也可能出现在下方“这一天的记录”里，所以限定为可点击的标签选择器
        composeRule.onNode(hasText("运动") and hasClickAction()).performClick()
        composeRule.onNode(hasText("休息") and hasClickAction()).performClick()
        snapshot("${prefix}02_record_filled")

        composeRule.onNodeWithText(string(R.string.tab_timeline)).performClick()
        // 先拍下时间线的初始状态：筛选行、曲线卡和今天的记录
        waitForText(string(R.string.timeline_chart_title))
        composeRule.onNodeWithText(string(R.string.today)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.day_average, "3.0")).assertIsDisplayed()
        snapshot("${prefix}03_timeline")
        // “昨天”的分组头在首屏之外；滚过曲线卡后它就会出现。
        // stickyHeader 吸顶/离开时节点会短暂离开语义树，所以只断言“存在 + 有一份可见”，不做精确定位
        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasText(string(R.string.timeline_chart_title))))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_200f) }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(string(R.string.yesterday)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText(string(R.string.yesterday)).onLast().assertIsDisplayed()
        composeRule.onAllNodesWithText(string(R.string.day_average, "4.0")).onLast().assertIsDisplayed()

        composeRule.onNodeWithText(string(R.string.tab_trends)).performClick()
        waitForText(string(R.string.trends_chart_title))
        composeRule.onNodeWithText(string(R.string.stat_recorded_value, 24, 30)).assertIsDisplayed()
        // 点一下走势图中间，选中的那一天会出现气泡和竖线
        composeRule.onNode(hasContentDescription("走势", substring = true)).performTouchInput { click(center) }
        snapshot("${prefix}05_trends_selected_day")

        // 切到“按次”粒度：每条记录按真实时间排列
        composeRule.onNodeWithText(string(R.string.granularity_by_entry)).performClick()
        waitForText(string(R.string.trends_chart_entry_hint))
        composeRule.onNode(hasContentDescription("记录走势", substring = true)).performTouchInput { click(center) }
        snapshot("${prefix}06_trends_entry_chart")
        // 切回按天，后面的统计卡不变
        composeRule.onNodeWithText(string(R.string.granularity_by_day)).performClick()
        waitForText(string(R.string.trends_chart_hint))

        // 往下滚动，分别拍下“心情构成”和最底下的“标签与心情”
        composeRule.onNodeWithText(string(R.string.distribution_count, 3)).performScrollTo().assertIsDisplayed()
        snapshot("${prefix}07_trends_distribution")
        // performScrollTo 只做最小滚动，这里直接把整页滚到底
        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasText(string(R.string.tag_mood_title))))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 10_000f) }
        composeRule.onAllNodesWithText(string(R.string.tag_mood_count, 6)).onLast().assertIsDisplayed()
        snapshot("${prefix}08_trends_tags")

        composeRule.onNodeWithText(string(R.string.tab_insights)).performClick()
        waitForText(string(R.string.insights_suggestions_title))
        composeRule.onNodeWithText(string(R.string.insights_summary_title)).assertIsDisplayed()
        snapshot("${prefix}09_insights")

        composeRule.onNodeWithText(string(R.string.tab_settings)).performClick()
        waitForText(string(R.string.settings_data_title))
        snapshot("${prefix}10_settings")
    }

    @Test
    fun recordingAMoodShowsItInTheTimeline() {
        composeRule.onNodeWithText(string(R.string.action_save)).assertIsNotEnabled()

        composeRule.onNode(hasSetTextAction()).performTextInput("下午去公园散步")
        composeRule.onNodeWithContentDescription("不错").performClick()
        snapshot("flow_record_filled")
        composeRule.onNodeWithText(string(R.string.action_save)).performClick()

        composeRule.onNodeWithText(string(R.string.record_saved, "不错", "🙂")).assertIsDisplayed()
        // 表单已清空，保存按钮回到不可点状态；这一天的记录出现在表单下方
        composeRule.onNodeWithText(string(R.string.action_save)).assertIsNotEnabled()
        composeRule.onNodeWithText(string(R.string.record_day_entries_title)).assertExists()

        composeRule.onNodeWithText(string(R.string.tab_timeline)).performClick()
        waitForText("下午去公园散步")
        composeRule.onNodeWithText("下午去公园散步").assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.today)).assertIsDisplayed()
    }

    @Test
    fun anEntryCanBeEditedFromTheTimeline() {
        addEntry(3, 0, note = "原本的笔记")
        composeRule.onNodeWithText(string(R.string.tab_timeline)).performClick()
        waitForText("原本的笔记")
        composeRule.onNodeWithText("原本的笔记").performClick()
        waitForContentDescription("很好")

        composeRule.onNodeWithText(string(R.string.edit_title)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("很好").performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("改过的笔记")
        snapshot("04_edit")
        composeRule.onNodeWithText(string(R.string.action_save)).performClick()

        composeRule.onNodeWithText(string(R.string.edit_saved)).assertIsDisplayed()
        composeRule.onNodeWithText("改过的笔记").assertIsDisplayed()
        assertEquals(MoodLevel.GREAT.score, runBlocking { repository.entries.first().single() }.mood)
    }

    @Test
    fun anEntryCanBeDeletedAfterConfirming() {
        addEntry(2, 0, note = "想删掉的记录")
        composeRule.onNodeWithText(string(R.string.tab_timeline)).performClick()
        waitForText("想删掉的记录")
        composeRule.onNodeWithText("想删掉的记录").performClick()
        waitForContentDescription("很好")

        // 先取消，记录还在
        composeRule.onNodeWithContentDescription(string(R.string.action_delete)).performClick()
        composeRule.onNodeWithText(string(R.string.delete_confirm_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.action_cancel)).performClick()
        composeRule.onNodeWithText(string(R.string.delete_confirm_title)).assertDoesNotExist()
        assertEquals(1, runBlocking { repository.entries.first().size })

        // 再确认删除
        composeRule.onNodeWithContentDescription(string(R.string.action_delete)).performClick()
        composeRule.onNodeWithText(string(R.string.action_delete)).performClick()
        composeRule.onNodeWithText(string(R.string.edit_deleted)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.timeline_empty_title)).assertIsDisplayed()
        assertEquals(0, runBlocking { repository.entries.first().size })
    }

    @Test
    fun trendsAndInsightsReflectTheRecordedHistory() {
        addEntry(2, 0, "有点累", Tag.WORK)
        addEntry(4, 1, tags = arrayOf(Tag.EXERCISE))
        addEntry(5, 2, "和朋友吃饭", Tag.FRIENDS)
        addEntry(3, 3)
        addEntry(4, 4, tags = arrayOf(Tag.EXERCISE))
        addEntry(5, 5)

        composeRule.onNodeWithText(string(R.string.tab_trends)).performClick()
        waitForText(string(R.string.trends_chart_title))
        composeRule.onNodeWithText(string(R.string.stat_average)).assertIsDisplayed()
        composeRule.onNodeWithText("3.8").assertIsDisplayed()

        composeRule.onNodeWithText(string(R.string.range_7)).performClick()
        composeRule.onNodeWithText(string(R.string.stat_recorded_value, 6, 7)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.distribution_title)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.tag_mood_title)).performScrollTo().assertIsDisplayed()

        // 趋势页选的区间会被总结页沿用
        composeRule.onNodeWithText(string(R.string.tab_insights)).performClick()
        waitForText(string(R.string.insights_suggestions_title))
        composeRule.onNodeWithText(string(R.string.range_7)).assertIsSelected()
        composeRule.onNodeWithText(string(R.string.insights_summary_title)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.insights_disclaimer)).assertExists()
    }

    @Test
    fun emptyPagesGuideTheUserToRecord() {
        composeRule.onNodeWithText(string(R.string.tab_timeline)).performClick()
        waitForText(string(R.string.timeline_empty_title))
        composeRule.onNodeWithText(string(R.string.action_record_now)).performClick()
        composeRule.onNodeWithText(string(R.string.record_title)).assertIsDisplayed()

        composeRule.onNodeWithText(string(R.string.tab_trends)).performClick()
        waitForText(string(R.string.trends_empty_title))
        composeRule.onNodeWithText(string(R.string.tab_insights)).performClick()
        waitForText(string(R.string.insights_empty_title))
    }

    @Test
    fun comingBackTheNextDayMovesTheRecordDateForward() {
        val application = ApplicationProvider.getApplicationContext<TestMoodTrackerApplication>()
        val firstDay = LocalDate.now()
        val nextDay = firstDay.plusDays(1)
        composeRule.onNodeWithText(string(R.string.record_date_today, firstDay.monthDayWeekday())).assertIsDisplayed()

        // 应用留在后台跨过午夜，然后回到前台
        application.fakeToday = nextDay
        composeRule.runOnUiThread {
            val lifecycle = activity.lifecycle as LifecycleRegistry
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        // 仍然标着“今天”，但已经是新的一天
        composeRule.onNodeWithText(string(R.string.record_date_today, nextDay.monthDayWeekday())).assertIsDisplayed()
    }

    @Test
    fun everyPageRendersWithARichHistory() {
        seedRichHistory()
        capturePages(prefix = "")
    }

    @Test
    // night 必须排在屏幕尺寸之后、密度之前，和 Android 资源限定符的顺序一致
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun everyPageRendersInDarkMode() {
        seedRichHistory()
        capturePages(prefix = "dark_")
    }
}
