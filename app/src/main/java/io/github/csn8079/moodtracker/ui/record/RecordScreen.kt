package io.github.csn8079.moodtracker.ui.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.domain.model.MoodTag
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.components.DateSelector
import io.github.csn8079.moodtracker.ui.components.EntryFormFields
import io.github.csn8079.moodtracker.ui.components.EntryRow
import io.github.csn8079.moodtracker.ui.components.MoodDatePickerDialog
import io.github.csn8079.moodtracker.ui.components.SaveBar
import io.github.csn8079.moodtracker.ui.components.SectionCard
import java.time.ZoneId

/** 记录页：选心情、写几句、贴标签，然后保存。 */
@Composable
fun RecordScreen(
    viewModel: RecordViewModel,
    onEvent: (RecordEvent) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // 应用可能留在后台跨过一天，回到前台时重新确认“今天”
    RefreshTodayOnResume(viewModel)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { onEvent(it) }
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    RecordContent(
        state = state,
        zone = viewModel.zone,
        onSelectMood = viewModel::selectMood,
        onNoteChange = viewModel::updateNote,
        onToggleTag = viewModel::toggleTag,
        onCreateTag = viewModel::createTag,
        onDeleteTag = viewModel::deleteTag,
        onClickDate = { showDatePicker = true },
        onSave = viewModel::save,
    )

    if (showDatePicker) {
        MoodDatePickerDialog(
            current = state.date,
            today = state.today,
            onPick = {
                viewModel.changeDate(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun RecordContent(
    state: RecordUiState,
    zone: ZoneId,
    onSelectMood: (MoodLevel) -> Unit,
    onNoteChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onCreateTag: suspend (String) -> String?,
    onDeleteTag: (MoodTag) -> Unit,
    onClickDate: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.record_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                DateSelector(date = state.date, today = state.today, onClick = onClickDate)
            }

            EntryFormFields(
                selectedMood = state.mood,
                note = state.note,
                catalog = state.catalog,
                selectedTags = state.tags,
                onSelectMood = onSelectMood,
                onNoteChange = onNoteChange,
                onToggleTag = onToggleTag,
                onCreateTag = onCreateTag,
                onDeleteTag = onDeleteTag,
                enabled = !state.isSaving,
            )

            val dayEntries = state.entriesOnDate
            if (dayEntries.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.record_day_entries_title)) {
                    dayEntries.forEach { entry ->
                        EntryRow(entry = entry, zone = zone, maxNoteLines = 2, tagLabels = state.tagLabels)
                    }
                }
            }
        }

        SaveBar(enabled = state.canSave, saving = state.isSaving, onSave = onSave)
    }
}
