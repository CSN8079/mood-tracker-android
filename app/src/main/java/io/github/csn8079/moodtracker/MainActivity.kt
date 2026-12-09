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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoodTrackerTheme {
                val application = LocalContext.current.applicationContext as MoodTrackerApplication
                val container = remember { application.container }
                MoodTrackerApp(container = container, clock = application.clock)
            }
        }
    }
}
