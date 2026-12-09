package io.github.csn8079.moodtracker.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.data.MoodRepository
import io.github.csn8079.moodtracker.domain.model.MoodTag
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
    /** 筛选之后的分组。 */
    val groups: List<DayGroup> = emptyList(),
    /** 系统当前的日期，用来标出“今天”和“昨天”。 */
    val today: LocalDate = LocalDate.now(),
    /** 是否已经从数据库读到过数据，用来区分“还在加载”和“确实没有记录”。 */
    val loaded: Boolean = false,
    /** 标签目录：内置 + 自定义，供筛选行与记录行解析。 */
    val catalog: List<MoodTag> = emptyList(),
    /** 当前选中的标签筛选；null 表示全部。 */
    val filterTagId: String? = null,
    /** 当前选中的时间范围筛选（天数）；null 表示全部时间。 */
    val filterDays: Int? = null,
) {
    /** 是否有筛选生效（用来给“清空筛选”定位）。 */
    val isFiltered: Boolean get() = filterTagId != null || filterDays != null

    /** 记录行需要的标签显示名。 */
    val tagLabels: Map<String, String> get() = catalog.associate { it.id to it.label }
}

class TimelineViewModel(
    private val repository: MoodRepository,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** “今天”的来源，测试里换成固定值。 */
    private val clock: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel(), TodayAware {

    private val today = MutableStateFlow(clock())
    private val filterTagId = MutableStateFlow<String?>(null)
    private val filterDays = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<TimelineUiState> = combine(
        repository.entries,
        repository.catalog,
        today,
        filterTagId,
        filterDays,
    ) { entries, catalog, today, tagId, days ->
        TimelineUiState(
            groups = groupByDay(filter(entries, today, tagId, days)),
            today = today,
            loaded = true,
            catalog = catalog,
            filterTagId = tagId,
            filterDays = days,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState(today = clock()))

    fun setTagFilter(id: String?) {
        filterTagId.value = id
    }

    fun setDayFilter(days: Int?) {
        filterDays.value = days
    }

    fun clearFilters() {
        filterTagId.value = null
        filterDays.value = null
    }

    /** 页面回到前台时调用：系统日期变了，“今天”和“昨天”的标注跟着更新。 */
    override fun refreshToday() {
        today.value = clock()
    }

    companion object {
        /** 数据库返回的记录已经按日期、时间倒序，这里只负责按天分组。 */
        fun groupByDay(entries: List<MoodEntry>): List<DayGroup> =
            entries.groupBy { it.date }.map { (_, dayEntries) -> DayGroup(dayEntries) }

        /** 按标签与时间范围筛选；两个条件都为 null 时返回全部。 */
        fun filter(entries: List<MoodEntry>, today: LocalDate, tagId: String?, days: Int?): List<MoodEntry> {
            val byTag = if (tagId == null) entries else entries.filter { tagId in it.tagIds }
            return if (days == null) {
                byTag
            } else {
                val earliest = today.minusDays((days - 1).toLong())
                byTag.filter { !it.date.isBefore(earliest) && !it.date.isAfter(today) }
            }
        }
    }
}
