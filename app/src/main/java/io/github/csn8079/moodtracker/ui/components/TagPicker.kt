package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.csn8079.moodtracker.domain.model.Tag

/** 每个标签在界面上使用的图标。 */
val Tag.icon: ImageVector
    get() = when (this) {
        Tag.WORK -> Icons.Rounded.Work
        Tag.STUDY -> Icons.Rounded.School
        Tag.EXERCISE -> Icons.Rounded.FitnessCenter
        Tag.SLEEP -> Icons.Rounded.Bedtime
        Tag.FOOD -> Icons.Rounded.Restaurant
        Tag.FRIENDS -> Icons.Rounded.Groups
        Tag.FAMILY -> Icons.Rounded.FamilyRestroom
        Tag.LOVE -> Icons.Rounded.Favorite
        Tag.FUN -> Icons.Rounded.SportsEsports
        Tag.REST -> Icons.Rounded.SelfImprovement
        Tag.TRAVEL -> Icons.Rounded.DirectionsCar
        Tag.HEALTH -> Icons.Rounded.MonitorHeart
    }

/** 标签多选组，自动换行。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagPicker(
    selected: Set<Tag>,
    onToggle: (Tag) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Tag.entries.forEach { tag ->
            FilterChip(
                selected = tag in selected,
                onClick = { onToggle(tag) },
                label = { Text(tag.label) },
                enabled = enabled,
                leadingIcon = {
                    Icon(tag.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                },
            )
        }
    }
}
