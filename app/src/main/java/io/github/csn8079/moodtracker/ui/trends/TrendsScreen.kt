package io.github.csn8079.moodtracker.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.analytics.PeriodStats
import io.github.csn8079.moodtracker.domain.analytics.TagStat
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.ui.components.EmptyState
import io.github.csn8079.moodtracker.ui.components.GranularitySelector
import io.github.csn8079.moodtracker.ui.components.RangeSelector
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.components.SectionCard
import io.github.csn8079.moodtracker.ui.components.formatScore
import io.github.csn8079.moodtracker.ui.components.moodTagIcon
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.stats.StatsViewModel
import io.github.csn8079.moodtracker.ui.components.TrendGranularity
import io.github.csn8079.moodtracker.ui.theme.tint
import io.github.csn8079.moodtracker.ui.util.monthDay
import java.time.ZoneId

/** 趋势页：走势图（按天或按次）、关键指标、心情构成和标签分析。 */
@Composable
fun TrendsScreen(viewModel: StatsViewModel, zone: ZoneId, onRecordClick: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val stats = state.current
    // 应用可能留在后台跨过一天，回到前台时把统计区间挪到新的“今天”
    RefreshTodayOnResume(viewModel)

    ScreenScaffold(title = stringResource(R.string.tab_trends)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RangeSelector(selectedDays = state.rangeDays, onSelect = viewModel::setRange)
            GranularitySelector(selected = state.granularity, onSelect = viewModel::setGranularity)

            if (stats == null || stats.entries.isEmpty()) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                    title = stringResource(R.string.trends_empty_title),
                    body = stringResource(R.string.trends_empty_body),
                    actionLabel = stringResource(R.string.action_record_now),
                    onAction = onRecordClick,
                )
            } else {
                SectionCard(title = stringResource(R.string.trends_chart_title)) {
                    if (state.granularity == TrendGranularity.BY_ENTRY) {
                        MoodEntryChart(points = stats.entryPoints, zone = zone)
                    } else {
                        MoodTrendChart(points = stats.points)
                    }
                    Text(
                        text = stringResource(
                            if (state.granularity == TrendGranularity.BY_ENTRY) {
                                R.string.trends_chart_entry_hint
                            } else {
                                R.string.trends_chart_hint
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                StatisticsGrid(stats = stats, streak = state.streak)
                SectionCard(title = stringResource(R.string.distribution_title)) {
                    MoodDistribution(distribution = stats.distribution)
                }
                if (stats.tagStats.isNotEmpty()) {
                    SectionCard(title = stringResource(R.string.tag_mood_title)) {
                        // 每个标签对应的平均心情，按记录数从多到少排列
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            stats.tagStats.forEach { stat -> TagMoodRow(stat = stat) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatisticsGrid(stats: PeriodStats, streak: Int) {
    val average = stats.average ?: return
    val averageLevel = MoodLevel.nearestTo(average)
    val bestDay = stats.bestDay
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = stringResource(R.string.stat_average),
                value = formatScore(average),
                emoji = averageLevel.emoji,
                hint = averageLevel.label,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.stat_recorded),
                value = stringResource(R.string.stat_recorded_value, stats.recordedDays, stats.totalDays),
                hint = stringResource(R.string.stat_entry_count, stats.entries.size),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = stringResource(R.string.stat_best_day),
                value = bestDay?.date?.monthDay() ?: "—",
                emoji = bestDay?.let { MoodLevel.nearestTo(it.average).emoji },
                hint = bestDay?.let { formatScore(it.average) },
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.stat_streak),
                value = stringResource(R.string.stat_streak_value, streak),
                hint = stringResource(R.string.stat_longest_streak, stats.longestStreak),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    hint: String? = null,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (emoji != null) {
                    Text(text = emoji, fontSize = 20.sp)
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 每个心情等级的记录数横条图。 */
@Composable
private fun MoodDistribution(distribution: Map<MoodLevel, Int>) {
    val maxCount = distribution.values.maxOrNull() ?: 0
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MoodLevel.entries.forEach { level ->
            val count = distribution[level] ?: 0
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = level.emoji, fontSize = 18.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = level.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.width(44.dp),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(trackColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (maxCount == 0) 0f else count.toFloat() / maxCount)
                            .background(level.tint()),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.distribution_count, count),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(48.dp),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TagMoodRow(stat: TagStat) {
    val tint = MoodLevel.nearestTo(stat.average).tint()
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TagIcon(id = stat.id)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stat.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.tag_mood_count, stat.count),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // 横条的范围是 1 到 5 分，而不是从 0 开始，这样不同标签之间更容易拉开差距
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(trackColor),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(((stat.average - 1) / 4).toFloat().coerceIn(0f, 1f))
                        .background(tint),
                )
            }
        }
        Text(
            text = formatScore(stat.average),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** 标签图标放在浅色圆底上，和表单里的标签选择保持一致的感觉。 */
@Composable
private fun TagIcon(id: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = moodTagIcon(id),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
