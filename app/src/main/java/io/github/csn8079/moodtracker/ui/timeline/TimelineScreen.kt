package io.github.csn8079.moodtracker.ui.timeline

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.components.EmptyState
import io.github.csn8079.moodtracker.ui.components.EntryRow
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.components.dayCaption
import io.github.csn8079.moodtracker.ui.components.dayLabel
import io.github.csn8079.moodtracker.ui.components.formatScore
import java.time.LocalDate
import java.time.ZoneId

/** 时间线：按天分组倒序展示全部记录，点开可以编辑。 */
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

    ScreenScaffold(title = stringResource(R.string.timeline_title)) { padding ->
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
                    title = stringResource(R.string.timeline_empty_title),
                    body = stringResource(R.string.timeline_empty_body),
                    actionLabel = stringResource(R.string.action_record_now),
                    onAction = onRecordClick,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 8.dp,
                ),
            ) {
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
                            onClick = { onOpenEntry(entry.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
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
