package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.data.MoodEntry
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.ui.theme.tint
import io.github.csn8079.moodtracker.ui.util.formatTime
import java.time.ZoneId

/** 带浅色底的心情表情圆标。 */
@Composable
fun MoodBadge(
    level: MoodLevel,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    emojiSize: TextUnit = 24.sp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(level.tint().copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = level.emoji, fontSize = emojiSize)
    }
}

/** 列表里的一条记录：表情、时间与心情、笔记、标签。 */
@Composable
fun EntryRow(
    entry: MoodEntry,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    maxNoteLines: Int = 3,
    /** 标签 id → 显示名；没传时标签行整体隐藏。 */
    tagLabels: Map<String, String> = emptyMap(),
    trailing: (@Composable () -> Unit)? = null,
) {
    val level = entry.level
    val labels = entry.tagIds.mapNotNull { tagLabels[it] }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        MoodBadge(level = level, modifier = Modifier.padding(top = 2.dp, end = 12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = stringResource(R.string.entry_time_mood, formatTime(entry.createdAt, zone), level.label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = maxNoteLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (labels.isNotEmpty()) {
                Text(
                    text = labels.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}
