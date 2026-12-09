package io.github.csn8079.moodtracker

import android.app.Application
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.csn8079.moodtracker.data.MoodDatabase
import java.time.LocalDate

/** 测试用的应用：把数据库换成内存数据库，用例之间互不影响。 */
class TestMoodTrackerApplication : MoodTrackerApplication() {
    lateinit var testContainer: AppContainer
        private set

    /** 测试里可以拨动的“今天”，用来模拟跨过午夜；为 null 时使用真实日期。 */
    var fakeToday: LocalDate? = null

    override val container: AppContainer
        get() = testContainer

    override val clock: () -> LocalDate
        get() = { fakeToday ?: LocalDate.now() }

    override fun onCreate() {
        super.onCreate()
        testContainer = AppContainer(
            Room.inMemoryDatabaseBuilder(this, MoodDatabase::class.java).allowMainThreadQueries().build(),
        )
        // MainActivity 会调度小组件的每日刷新；测试里用同步执行器的测试版 WorkManager
        WorkManagerTestInitHelper.initializeTestWorkManager(
            this,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }
}
