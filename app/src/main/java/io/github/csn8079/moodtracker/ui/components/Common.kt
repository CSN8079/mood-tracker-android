package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.ui.util.fullDate
import io.github.csn8079.moodtracker.ui.util.monthDay
import io.github.csn8079.moodtracker.ui.util.weekdayName
import java.time.LocalDate
import java.util.Locale

/** 带标题栏的页面骨架，页面内容自己处理键盘与滚动。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = navigationIcon,
                actions = actions,
            )
        },
        content = content,
    )
}

/** 一块带描边的分区卡片。 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

/** 没有内容时的占位提示，可选一个引导按钮。 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** 可选的统计区间：近 7 / 30 / 90 天、近半年、近一年。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RangeSelector(
    selectedDays: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        7 to R.string.range_7,
        30 to R.string.range_30,
        90 to R.string.range_90,
        180 to R.string.range_180,
        365 to R.string.range_365,
    )
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (days, labelRes) ->
            FilterChip(
                selected = days == selectedDays,
                onClick = { onSelect(days) },
                label = { Text(stringResource(labelRes)) },
            )
        }
    }
}

/** 今天 / 昨天 / “12月7日 周日”；不是今年的日期会带上年份。 */
@Composable
fun dayLabel(date: LocalDate, today: LocalDate): String = when {
    date == today -> stringResource(R.string.today)
    date == today.minusDays(1) -> stringResource(R.string.yesterday)
    date.year != today.year -> "${date.fullDate()} ${date.weekdayName()}"
    else -> "${date.monthDay()} ${date.weekdayName()}"
}

/** 日期标题下面的小字：今天和昨天补上具体日期，其余日子显示当天记了几条。 */
@Composable
fun dayCaption(date: LocalDate, today: LocalDate, entryCount: Int): String = when (date) {
    today, today.minusDays(1) -> "${date.monthDay()} ${date.weekdayName()}"
    else -> stringResource(R.string.timeline_entry_count, entryCount)
}

/** 心情分值（如平均分）统一保留一位小数。 */
fun formatScore(value: Double): String = String.format(Locale.CHINA, "%.1f", value)
