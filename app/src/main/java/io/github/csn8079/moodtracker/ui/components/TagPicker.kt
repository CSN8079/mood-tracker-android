package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.model.MoodTag
import io.github.csn8079.moodtracker.domain.model.Tag

/** 标签在界面上使用的图标：内置标签各有一个，自定义标签用统一的“标签”图标。 */
fun moodTagIcon(id: String): ImageVector = when (Tag.fromId(id)) {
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
    else -> Icons.Rounded.Label
}

/** 标签多选组，自动换行；点“添加”新建自定义标签，长按自定义标签可以删除。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TagPicker(
    catalog: List<MoodTag>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onCreate: suspend (String) -> String?,
    onDelete: (MoodTag) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MoodTag?>(null) }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        catalog.forEach { tag ->
            FilterChip(
                selected = tag.id in selected,
                onClick = { onToggle(tag.id) },
                label = { Text(tag.label) },
                enabled = enabled,
                leadingIcon = {
                    Icon(moodTagIcon(tag.id), contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.pointerInput(tag.id) {
                    detectTapGestures(
                        onLongPress = { if (!tag.builtin) pendingDelete = tag },
                    )
                },
            )
        }
        FilterChip(
            selected = false,
            onClick = { showCreate = true },
            label = { Text(stringResource(R.string.tag_add)) },
            enabled = enabled,
            leadingIcon = {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            },
        )
    }

    if (showCreate) {
        CreateTagDialog(
            existingLabels = catalog.mapTo(mutableSetOf()) { it.label },
            onConfirm = onCreate,
            onDismiss = { showCreate = false },
        )
    }

    pendingDelete?.let { tag ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.tag_delete_title, tag.label)) },
            text = { Text(stringResource(R.string.tag_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(tag)
                    pendingDelete = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

/** 新建自定义标签的对话框；onConfirm 返回 null 表示成功并关闭，返回文字表示错误提示。 */
@Composable
private fun CreateTagDialog(
    existingLabels: Set<String>,
    onConfirm: suspend (String) -> String?,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(stringResource(R.string.tag_create_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(10)
                        error = null
                    },
                    enabled = !working,
                    label = { Text(stringResource(R.string.tag_create_label)) },
                    isError = error != null,
                    supportingText = { error?.let { text -> Text(text) } },
                    singleLine = true,
                )
                if (name.isNotBlank() && name.trim() in existingLabels) {
                    Text(
                        stringResource(R.string.tag_create_duplicate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && !working,
                onClick = {
                    working = true
                    scope.launch {
                        val result = onConfirm(name)
                        working = false
                        if (result == null) onDismiss() else error = result
                    }
                },
            ) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
