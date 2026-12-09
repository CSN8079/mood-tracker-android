package io.github.csn8079.moodtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.csn8079.moodtracker.ui.MoodTrackerApp
import io.github.csn8079.moodtracker.ui.theme.MoodTrackerTheme
import io.github.csn8079.moodtracker.widget.WidgetRefreshWorker

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 每天凌晨刷新一次小组件；数据变化时的刷新由界面在数据变化后触发
        WidgetRefreshWorker.schedule(this)
        setContent {
            MoodTrackerTheme {
                val application = LocalContext.current.applicationContext as MoodTrackerApplication
                val container = remember { application.container }
                MoodTrackerApp(container = container, clock = application.clock)
            }
        }
    }
}
