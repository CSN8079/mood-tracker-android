package io.github.csn8079.moodtracker.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.csn8079.moodtracker.AppContainer
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.ui.insights.InsightsScreen
import io.github.csn8079.moodtracker.ui.record.RecordEvent
import io.github.csn8079.moodtracker.ui.record.RecordScreen
import io.github.csn8079.moodtracker.ui.record.RecordViewModel
import io.github.csn8079.moodtracker.ui.settings.SettingsScreen
import io.github.csn8079.moodtracker.ui.stats.StatsViewModel
import io.github.csn8079.moodtracker.ui.timeline.EntryEditScreen
import io.github.csn8079.moodtracker.ui.timeline.EntryEditViewModel
import io.github.csn8079.moodtracker.ui.timeline.TimelineScreen
import io.github.csn8079.moodtracker.ui.timeline.TimelineViewModel
import io.github.csn8079.moodtracker.ui.trends.TrendsScreen
import io.github.csn8079.moodtracker.widget.MoodWidgetProvider
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** 路由表。编辑页的路径由 [edit] 拼出来。 */
object Routes {
    const val RECORD = "record"
    const val TIMELINE = "timeline"
    const val TRENDS = "trends"
    const val INSIGHTS = "insights"
    const val SETTINGS = "settings"
    const val EDIT = "edit/{id}"

    fun edit(id: Long): String = "edit/$id"
}

private class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val TOP_LEVEL_DESTINATIONS = listOf(
    TopLevelDestination(Routes.RECORD, R.string.tab_record, Icons.Rounded.EditNote),
    TopLevelDestination(Routes.TIMELINE, R.string.tab_timeline, Icons.Rounded.Timeline),
    TopLevelDestination(Routes.TRENDS, R.string.tab_trends, Icons.AutoMirrored.Rounded.TrendingUp),
    TopLevelDestination(Routes.INSIGHTS, R.string.tab_insights, Icons.Rounded.Lightbulb),
    TopLevelDestination(Routes.SETTINGS, R.string.tab_settings, Icons.Rounded.Settings),
)

private val TOP_LEVEL_ROUTES = TOP_LEVEL_DESTINATIONS.map { it.route }.toSet()

/** 应用的根布局：底部导航、全局提示条，以及各个页面之间的跳转。[clock] 提供当前的日期。 */
@Composable
fun MoodTrackerApp(container: AppContainer, clock: () -> LocalDate = { LocalDate.now() }) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // 趋势页和总结页共用同一份统计状态，切换区间时两个页面保持一致
    val statsViewModel: StatsViewModel = viewModel(viewModelStoreOwner = context.findActivity()) {
        StatsViewModel(container.repository, clock)
    }
    val showMessage: (String) -> Unit = remember(snackbarHostState, scope) {
        { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }
    val goToRecord: () -> Unit = { navController.navigateTopLevel(Routes.RECORD) }

    // 有桌面小部件时，数据一变就刷新它；没有小部件时 updateAll 直接返回
    LaunchedEffect(container) {
        container.repository.entries.collect { MoodWidgetProvider.updateAll(context) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute in TOP_LEVEL_ROUTES) {
                AppBottomBar(currentRoute = currentRoute, onSelect = navController::navigateTopLevel)
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.RECORD,
            // 告知子页面底部导航栏已经占了多少空间，键盘弹出时保存按钮才能贴着键盘上沿
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(Routes.RECORD) {
                RecordScreen(
                    viewModel = viewModel { RecordViewModel(container.repository, clock = clock) },
                    onEvent = { event ->
                        when (event) {
                            is RecordEvent.Saved -> showMessage(
                                context.getString(R.string.record_saved, event.level.label, event.level.emoji),
                            )

                            RecordEvent.SaveFailed -> showMessage(context.getString(R.string.record_save_failed))
                        }
                    },
                )
            }
            composable(Routes.TIMELINE) {
                TimelineScreen(
                    viewModel = viewModel { TimelineViewModel(container.repository, clock = clock) },
                    onOpenEntry = { id -> navController.navigate(Routes.edit(id)) },
                    onRecordClick = goToRecord,
                )
            }
            composable(Routes.TRENDS) {
                TrendsScreen(viewModel = statsViewModel, zone = ZoneId.systemDefault(), onRecordClick = goToRecord)
            }
            composable(Routes.INSIGHTS) {
                InsightsScreen(viewModel = statsViewModel, onRecordClick = goToRecord)
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(container = container)
            }
            composable(
                route = Routes.EDIT,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { backStackEntry ->
                val entryId = backStackEntry.arguments?.getLong("id") ?: 0L
                EntryEditScreen(
                    viewModel = viewModel { EntryEditViewModel(container.repository, entryId, clock = clock) },
                    onBack = { navController.popBackStack() },
                    onMessage = showMessage,
                )
            }
        }
    }
}

@Composable
private fun AppBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar {
        TOP_LEVEL_DESTINATIONS.forEach { destination ->
            val selected = currentRoute == destination.route
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onSelect(destination.route) },
                icon = { Icon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.labelRes), fontWeight = FontWeight.Medium) },
            )
        }
    }
}

/** 在顶层标签之间切换：复用已经打开的页面，并保留各自的状态。 */
private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 找到托管当前界面的 Activity，用来把 ViewModel 的作用域提升到整个应用。 */
private fun Context.findActivity(): ComponentActivity {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    error("MoodTrackerApp 必须托管在 ComponentActivity 中")
}
