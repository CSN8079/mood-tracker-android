package io.github.csn8079.moodtracker.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.analytics.Suggestion
import io.github.csn8079.moodtracker.domain.analytics.SuggestionKind
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.components.EmptyState
import io.github.csn8079.moodtracker.ui.components.RangeSelector
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.components.SectionCard
import io.github.csn8079.moodtracker.ui.stats.StatsViewModel

/** 总结页：用几句话概述这段时间的心情，并给出有数据依据的建议。 */
@Composable
fun InsightsScreen(viewModel: StatsViewModel, onRecordClick: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val report = state.insights
    // 应用可能留在后台跨过一天，回到前台时把统计区间挪到新的“今天”
    RefreshTodayOnResume(viewModel)

    ScreenScaffold(title = stringResource(R.string.tab_insights)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RangeSelector(selectedDays = state.rangeDays, onSelect = viewModel::setRange)

            when {
                report == null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                report.needsMoreData -> EmptyState(
                    icon = Icons.Rounded.Lightbulb,
                    title = stringResource(R.string.insights_empty_title),
                    body = report.summary.joinToString(" "),
                    actionLabel = stringResource(R.string.action_record_now),
                    onAction = onRecordClick,
                )

                else -> {
                    SectionCard(title = stringResource(R.string.insights_summary_title)) {
                        report.summary.forEach { paragraph ->
                            Text(paragraph, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text(
                        text = stringResource(R.string.insights_suggestions_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    report.suggestions.forEach { suggestion ->
                        SuggestionCard(suggestion = suggestion)
                    }
                    Text(
                        text = stringResource(R.string.insights_disclaimer),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

private class SuggestionStyle(
    val icon: ImageVector,
    val container: Color,
    val content: Color,
)

@Composable
private fun styleFor(kind: SuggestionKind): SuggestionStyle {
    val scheme = MaterialTheme.colorScheme
    return when (kind) {
        SuggestionKind.CARE -> SuggestionStyle(Icons.Rounded.Favorite, scheme.tertiaryContainer, scheme.onTertiaryContainer)
        SuggestionKind.HIGHLIGHT -> SuggestionStyle(Icons.Rounded.WbSunny, scheme.primaryContainer, scheme.onPrimaryContainer)
        SuggestionKind.CAUTION -> SuggestionStyle(Icons.Rounded.SentimentDissatisfied, scheme.secondaryContainer, scheme.onSecondaryContainer)
        SuggestionKind.RHYTHM -> SuggestionStyle(Icons.Rounded.EventRepeat, scheme.surfaceContainerHighest, scheme.onSurface)
        SuggestionKind.HABIT -> SuggestionStyle(Icons.Rounded.SelfImprovement, scheme.surfaceContainerHigh, scheme.onSurface)
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion) {
    val style = styleFor(suggestion.kind)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = style.container),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(style.content.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = style.content,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = suggestion.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = style.content,
                )
                Text(
                    text = suggestion.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = style.content,
                )
            }
        }
    }
}
