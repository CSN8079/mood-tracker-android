package io.github.csn8079.moodtracker.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.analytics.InsightEngine
import io.github.csn8079.moodtracker.domain.analytics.InsightReport
import io.github.csn8079.moodtracker.domain.analytics.MoodAnalytics
import io.github.csn8079.moodtracker.domain.analytics.PeriodStats
import io.github.csn8079.moodtracker.ui.TodayAware
import io.github.csn8079.moodtracker.ui.components.TrendGranularity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class StatsUiState(
    val rangeDays: Int = 30,
    val granularity: TrendGranularity = TrendGranularity.BY_DAY,
    /** 统计区间的截止日期，也就是系统当前的日期。 */
    val today: LocalDate = LocalDate.now(),
    /** 当前区间；数据库还没返回时为 null。 */
    val current: PeriodStats? = null,
    /** 紧挨着当前区间之前、长度相同的区间，用来做前后对比。 */
    val previous: PeriodStats? = null,
    /** 截止到今天的连续记录天数。 */
    val streak: Int = 0,
    val insights: InsightReport? = null,
)

/** 趋势页与总结页共用的统计状态，切换区间或粒度时两个页面保持一致。 */
class StatsViewModel(
    private val repository: MoodRepository,
    /** “今天”的来源，测试里换成固定值。 */
    private val clock: () -> LocalDate = { LocalDate.now() },
) : ViewModel(), TodayAware {

    private val rangeDays = MutableStateFlow(30)
    private val granularity = MutableStateFlow(TrendGranularity.BY_DAY)
    private val today = MutableStateFlow(clock())

    val uiState: StateFlow<StatsUiState> = combine(
        repository.entries,
        repository.catalog,
        rangeDays,
        granularity,
        today,
    ) { entries, catalog, days, mode, today ->
        val tagLabels = catalog.associate { it.id to it.label }
        val current = MoodAnalytics.summarize(entries, today.minusDays((days - 1).toLong()), today, tagLabels)
        val previous = MoodAnalytics.summarize(
            entries,
            today.minusDays(days * 2L - 1),
            today.minusDays(days.toLong()),
            tagLabels,
        )
        val streak = MoodAnalytics.currentStreak(entries, today)
        StatsUiState(
            rangeDays = days,
            granularity = mode,
            today = today,
            current = current,
            previous = previous,
            streak = streak,
            insights = InsightEngine.generate(current, previous, streak),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState(today = clock()))

    fun setRange(days: Int) {
        require(days > 0) { "统计区间必须是正数天数" }
        rangeDays.value = days
    }

    fun setGranularity(mode: TrendGranularity) {
        granularity.value = mode
    }

    /** 页面回到前台时调用：系统日期变了，统计区间就跟着挪到新的“今天”。 */
    override fun refreshToday() {
        today.value = clock()
    }
}
