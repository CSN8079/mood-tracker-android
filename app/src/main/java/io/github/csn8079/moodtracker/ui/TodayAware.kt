package io.github.csn8079.moodtracker.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * 依赖“今天”的页面状态。
 * “今天”不是一成不变的：应用可能留在后台跨过午夜，所以每次回到前台都要重新确认。
 */
interface TodayAware {
    fun refreshToday()
}

/** 页面每次回到前台时，让 [viewModel] 重新确认“今天”。 */
@Composable
fun RefreshTodayOnResume(viewModel: TodayAware) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshToday() }
}
