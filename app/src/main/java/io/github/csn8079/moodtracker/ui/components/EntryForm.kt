package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.MoodTag

/**
 * 新建记录和编辑记录共用的表单：心情、笔记、标签。
 * 日期选择不在表单内，由各自的页面决定放在哪里。
 */
@Composable
fun EntryFormFields(
    selectedMood: MoodLevel?,
    note: String,
    catalog: List<MoodTag>,
    selectedTags: Set<String>,
    onSelectMood: (MoodLevel) -> Unit,
    onNoteChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onCreateTag: suspend (String) -> String?,
    onDeleteTag: (MoodTag) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.record_mood_question), style = MaterialTheme.typography.titleMedium)
            MoodPicker(selected = selectedMood, onSelect = onSelectMood, enabled = enabled)
        }
        SectionCard {
            OutlinedTextField(
                value = note,
                onValueChange = onNoteChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                placeholder = { Text(stringResource(R.string.record_note_placeholder)) },
                minLines = 3,
                maxLines = 8,
            )
        }
        SectionCard(title = stringResource(R.string.record_tags_title)) {
            TagPicker(
                catalog = catalog,
                selected = selectedTags,
                onToggle = onToggleTag,
                onCreate = onCreateTag,
                onDelete = onDeleteTag,
                enabled = enabled,
            )
        }
    }
}
