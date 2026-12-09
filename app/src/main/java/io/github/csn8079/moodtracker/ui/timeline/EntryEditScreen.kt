package io.github.csn8079.moodtracker.ui.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.ui.RefreshTodayOnResume
import io.github.csn8079.moodtracker.ui.components.DateSelector
import io.github.csn8079.moodtracker.ui.components.EntryFormFields
import io.github.csn8079.moodtracker.ui.components.MoodDatePickerDialog
import io.github.csn8079.moodtracker.ui.components.SaveBar
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.util.formatTime

/** 编辑页：修改一条记录的心情、笔记、标签和日期，或者删除它。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditScreen(
    viewModel: EntryEditViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 应用可能留在后台跨过一天，回到前台时重新确认“今天”
    RefreshTodayOnResume(viewModel)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                EntryEditEvent.Saved -> context.getString(R.string.edit_saved)
                EntryEditEvent.Deleted -> context.getString(R.string.edit_deleted)
                EntryEditEvent.NotFound -> context.getString(R.string.edit_not_found)
                EntryEditEvent.SaveFailed -> context.getString(R.string.edit_save_failed)
            }
            onMessage(message)
            if (event != EntryEditEvent.SaveFailed) onBack()
        }
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    // state 是随界面刷新的委托属性，先把日期取出来，后面才能判断非空
    val date = state.date

    ScreenScaffold(
        title = stringResource(R.string.edit_title),
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
        },
        actions = {
            if (!state.loading) {
                IconButton(onClick = viewModel::requestDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                    )
                }
            }
        },
    ) { padding ->
        if (state.loading || date == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateSelector(
                            date = date,
                            today = state.today,
                            onClick = { showDatePicker = true },
                        )
                        Text(
                            text = stringResource(R.string.edit_recorded_time, formatTime(state.createdAt, viewModel.zone)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    EntryFormFields(
                        selectedMood = state.mood,
                        note = state.note,
                        catalog = state.catalog,
                        selectedTags = state.tags,
                        onSelectMood = viewModel::selectMood,
                        onNoteChange = viewModel::updateNote,
                        onToggleTag = viewModel::toggleTag,
                        onCreateTag = viewModel::createTag,
                        onDeleteTag = viewModel::deleteTag,
                        enabled = !state.isSaving,
                    )
                }
                SaveBar(enabled = state.canSave, saving = state.isSaving, onSave = viewModel::save)
            }
        }
    }

    if (showDatePicker && date != null) {
        MoodDatePickerDialog(
            current = date,
            today = state.today,
            onPick = {
                viewModel.changeDate(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (state.confirmDelete) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::delete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
