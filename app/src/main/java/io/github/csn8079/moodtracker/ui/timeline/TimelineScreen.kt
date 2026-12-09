package io.github.csn8079.moodtracker.ui.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.analytics.EntryPoint
import io.github.csn8079.moodtracker.domain.model.MoodTag
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.components.EmptyState
import io.github.csn8079.moodtracker.ui.components.EntryRow
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.components.SectionCard
import io.github.csn8079.moodtracker.ui.components.dayCaption
import io.github.csn8079.moodtracker.ui.components.dayLabel
import io.github.csn8079.moodtracker.ui.components.formatScore
import io.github.csn8079.moodtracker.ui.trends.MoodEntryChart
import java.time.LocalDate
import java.time.ZoneId

/** 时间线：顶部是最近记录的按次曲线，下面按天分组倒序展示，点开可以编辑。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    onOpenEntry: (Long) -> Unit,
    onRecordClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val zone = viewModel.zone
    // 应用可能留在后台跨过一天，回到前台时重新确认“今天”和“昨天”
    RefreshTodayOnResume(viewModel)

    ScreenScaffold(
        title = stringResource(R.string.timeline_title),
        actions = {
            // 只在有筛选时显示“清除筛选”
            if (state.isFiltered) {
                IconButton(onClick = viewModel::clearFilters) {
                    Icon(
                        imageVector = Icons.Rounded.FilterAltOff,
                        contentDescription = stringResource(R.string.filter_clear),
                    )
                }
            }
        },
    ) { padding ->
        when {
            // 等数据库返回第一份数据，避免闪一下“还没有记录”
            !state.loaded -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )

            state.groups.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.Rounded.Timeline,
                    title = stringResource(
                        if (state.isFiltered) R.string.filter_empty_title else R.string.timeline_empty_title,
                    ),
                    body = stringResource(
                        if (state.isFiltered) R.string.filter_empty_body else R.string.timeline_empty_body,
                    ),
                    actionLabel = stringResource(
                        if (state.isFiltered) R.string.filter_clear else R.string.action_record_now,
                    ),
                    onAction = if (state.isFiltered) viewModel::clearFilters else onRecordClick,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 8.dp,
                ),
            ) {
                item(key = "filters", contentType = "filters") {
                    TimelineFilters(
                        catalog = state.catalog,
                        selectedTagId = state.filterTagId,
                        selectedDays = state.filterDays,
                        onTag = viewModel::setTagFilter,
                        onDays = viewModel::setDayFilter,
                    )
                }
                // 曲线卡跟随筛选：换标签或时间范围后，曲线也跟着变
                item(key = "chart", contentType = "chart") {
                    TimelineChartCard(entries = state.groups, today = state.today, zone = zone)
                }
                state.groups.forEach { group ->
                    stickyHeader(key = "day-${group.date.toEpochDay()}") {
                        DayHeader(
                            group = group,
                            today = state.today,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background),
                        )
                    }
                    items(group.entries, key = { "entry-${it.id}" }, contentType = { "entry" }) { entry ->
                        EntryCard(
                            entry = entry,
                            zone = zone,
                            tagLabels = state.tagLabels,
                            onClick = { onOpenEntry(entry.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 标签与时间范围两行筛选。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineFilters(
    catalog: List<io.github.csn8079.moodtracker.domain.model.MoodTag>,
    selectedTagId: String?,
    selectedDays: Int?,
    onTag: (String?) -> Unit,
    onDays: (Int?) -> Unit,
) {
    val dayOptions = listOf(
        null to R.string.filter_all_time,
        7 to R.string.range_7,
        30 to R.string.range_30,
        90 to R.string.range_90,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedTagId == null,
                onClick = { onTag(null) },
                label = { Text(stringResource(R.string.filter_all_tags)) },
            )
            catalog.forEach { tag ->
                FilterChip(
                    selected = selectedTagId == tag.id,
                    onClick = { onTag(if (selectedTagId == tag.id) null else tag.id) },
                    label = { Text(tag.label) },
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            dayOptions.forEach { (days, labelRes) ->
                FilterChip(
                    selected = selectedDays == days,
                    onClick = { onDays(days) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
    }
}

/** 最近 14 天的按次曲线（跟随筛选）：一页里先看整体形状，再往下翻具体记录。 */
@Composable
private fun TimelineChartCard(
    entries: List<DayGroup>,
    today: LocalDate,
    zone: ZoneId,
) {
    val flat = entries.flatMap { it.entries }
    val earliest = today.minusDays(13)
    val points = flat
        .filter { !it.date.isBefore(earliest) }
        .sortedBy { it.createdAt }
        .map { EntryPoint(it.createdAt, it.mood) }
    if (points.isEmpty()) return

    SectionCard(
        title = stringResource(R.string.timeline_chart_title),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        MoodEntryChart(points = points, zone = zone)
        Text(
            text = stringResource(R.string.timeline_chart_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 一天的分组标题：今天 / 昨天 + 星期几，右侧是当天平均分。 */
@Composable
private fun DayHeader(group: DayGroup, today: LocalDate, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(dayLabel(group.date, today), style = MaterialTheme.typography.titleMedium)
            Text(
                text = dayCaption(group.date, today, group.entries.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.day_average, formatScore(group.average)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryCard(
    entry: MoodEntry,
    zone: ZoneId,
    tagLabels: Map<String, String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        EntryRow(
            entry = entry,
            zone = zone,
            tagLabels = tagLabels,
            modifier = Modifier.padding(14.dp),
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}
