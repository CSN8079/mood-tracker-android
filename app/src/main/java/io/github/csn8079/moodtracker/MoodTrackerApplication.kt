package io.github.csn8079.moodtracker

import android.app.Application
import android.content.Context
import androidx.room.Room
import io.github.csn8079.moodtracker.data.MoodDatabase
import io.github.csn8079.moodtracker.data.MoodRepository
import java.time.LocalDate

/** 应用的依赖容器：数据库与仓库在整个进程里只创建一次。 */
class AppContainer(database: MoodDatabase) {
    val repository: MoodRepository = MoodRepository(database.moodEntryDao(), database.customTagDao())

    companion object {
        /** 正式环境使用：数据库落盘到应用自己的目录里。 */
        fun create(context: Context): AppContainer = AppContainer(
            Room.databaseBuilder(context.applicationContext, MoodDatabase::class.java, MoodDatabase.NAME)
                .addMigrations(MoodDatabase.MIGRATION_1_2)
                .build(),
        )
    }
}

open class MoodTrackerApplication : Application() {
    private val lazyContainer: AppContainer by lazy { AppContainer.create(this) }

    open val container: AppContainer get() = lazyContainer

    /** “今天”的来源。应用可能在后台跨过一天，页面回到前台时会重新读取。 */
    open val clock: () -> LocalDate get() = { LocalDate.now() }
}
