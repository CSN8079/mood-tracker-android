package io.github.csn8079.moodtracker.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.ui.TodayAware
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId

/** 同一天内的记录，按时间倒序。 */
class DayGroup(entries: List<MoodEntry>) {
    val date: LocalDate = entries.first().date
    val entries: List<MoodEntry> = entries
    val average: Double = entries.sumOf { it.mood } / entries.size.toDouble()
}

data class TimelineUiState(
    val groups: List<DayGroup> = emptyList(),
    /** 系统当前的日期，用来标出“今天”和“昨天”。 */
    val today: LocalDate = LocalDate.now(),
    /** 是否已经从数据库读到过数据，用来区分“还在加载”和“确实没有记录”。 */
    val loaded: Boolean = false,
)

class TimelineViewModel(
    repository: MoodRepository,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** “今天”的来源，测试里换成固定值。 */
    private val clock: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel(), TodayAware {

    private val today = MutableStateFlow(clock())

    val uiState: StateFlow<TimelineUiState> = combine(repository.entries, today) { entries, today ->
        TimelineUiState(groupByDay(entries), today, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState(today = clock()))

    /** 页面回到前台时调用：系统日期变了，“今天”和“昨天”的标注跟着更新。 */
    override fun refreshToday() {
        today.value = clock()
    }

    companion object {
        /** 数据库返回的记录已经按日期、时间倒序，这里只负责按天分组。 */
        fun groupByDay(entries: List<MoodEntry>): List<DayGroup> =
            entries.groupBy { it.date }.map { (_, dayEntries) -> DayGroup(dayEntries) }
    }
}
