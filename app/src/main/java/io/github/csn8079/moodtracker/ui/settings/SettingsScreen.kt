package io.github.csn8079.moodtracker.ui.settings

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.csn8079.moodtracker.AppContainer
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.data.Backup
import io.github.csn8079.moodtracker.reminder.DailyReminder
import io.github.csn8079.moodtracker.ui.components.ScreenScaffold
import io.github.csn8079.moodtracker.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 设置页：导出与备份、每日提醒、关于。文件的选择与写入用系统的文件选择器完成。 */
@Composable
fun SettingsScreen(container: AppContainer) {
    val viewModel: SettingsViewModel = viewModel { SettingsViewModel(container.repository) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 每日提醒的开关和时间直接落在偏好设置里；切换后立即生效
    var reminderEnabled by rememberSaveable { mutableStateOf(DailyReminder.isEnabled(context)) }
    var reminderTime by rememberSaveable { mutableStateOf(DailyReminder.time(context)) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    fun setReminder(enabled: Boolean) {
        DailyReminder.setEnabled(context, enabled, reminderTime)
        reminderEnabled = enabled
    }

    // 通知权限（Android 13+）：拒绝时保持关闭并提示；低版本没有运行时权限，直接开启
    val permissionDeniedMessage = stringResource(R.string.settings_permission_denied)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            setReminder(true)
        } else {
            Toast.makeText(context, permissionDeniedMessage, Toast.LENGTH_LONG).show()
        }
    }

    // 恢复：先读出文本让用户确认，确认后才真正覆盖数据
    var restoreText by rememberSaveable { mutableStateOf<String?>(null) }
    var restorePlan by remember { mutableStateOf<Backup.RestorePlan?>(null) }
    var restoreInvalid by remember { mutableStateOf(false) }
    LaunchedEffect(restoreText) {
        restorePlan = null
        restoreInvalid = false
        val text = restoreText ?: return@LaunchedEffect
        val plan = runCatching { Backup.decodeJson(text) }.getOrNull()
        restorePlan = plan
        restoreInvalid = plan == null
    }

    val restoreFailedMessage = stringResource(R.string.settings_restore_failed)
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, restoreFailedMessage, Toast.LENGTH_LONG).show()
            } else {
                restoreText = text
            }
        }
    }
    val exportDoneMessage = stringResource(R.string.settings_export_done)
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                writeTo(context, uri, viewModel.buildCsv())
                Toast.makeText(context, exportDoneMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val backupDoneMessage = stringResource(R.string.settings_backup_done)
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                writeTo(context, uri, viewModel.buildBackupJson())
                Toast.makeText(context, backupDoneMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    ScreenScaffold(title = stringResource(R.string.tab_settings)) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = stringResource(R.string.settings_data_title)) {
                Text(
                    text = stringResource(R.string.settings_data_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SettingsAction(
                    label = stringResource(R.string.settings_export_csv),
                    hint = stringResource(R.string.settings_export_csv_hint),
                ) {
                    csvLauncher.launch(SettingsViewModel.csvFileName())
                }
                SettingsAction(
                    label = stringResource(R.string.settings_backup),
                    hint = stringResource(R.string.settings_backup_hint),
                ) {
                    backupLauncher.launch(SettingsViewModel.backupFileName())
                }
                SettingsAction(
                    label = stringResource(R.string.settings_restore),
                    hint = stringResource(R.string.settings_restore_hint),
                ) {
                    restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            }

            SectionCard(title = stringResource(R.string.settings_reminder_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (reminderEnabled) {
                                stringResource(R.string.settings_reminder_on, reminderTime)
                            } else {
                                stringResource(R.string.settings_reminder_off)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_reminder_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { wanted ->
                            if (!wanted) {
                                setReminder(false)
                            } else if (Build.VERSION.SDK_INT >= 33) {
                                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                setReminder(true)
                            }
                        },
                    )
                }
                if (reminderEnabled) {
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Text(stringResource(R.string.settings_reminder_pick_time))
                    }
                }
            }

            SectionCard(title = stringResource(R.string.settings_about_title)) {
                val version = remember {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "?"
                }
                AboutRow(stringResource(R.string.settings_version), version)
                AboutRow(stringResource(R.string.settings_license), "MIT")
                val repo = stringResource(R.string.settings_repo_url)
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, repo.toUri()))
                    }
                }) { Text(stringResource(R.string.settings_repo)) }
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialTime = reminderTime,
            onConfirm = { time ->
                reminderTime = time
                if (reminderEnabled) DailyReminder.setEnabled(context, true, time)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    restoreText?.let { text ->
        RestoreConfirmDialog(
            plan = restorePlan,
            invalid = restoreInvalid,
            onConfirm = {
                scope.launch {
                    val summary = viewModel.restore(text)
                    Toast.makeText(
                        context,
                        context.getString(R.string.settings_restored, summary.entries, summary.skipped),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                restoreText = null
            },
            onDismiss = { restoreText = null },
        )
    }
}

@Composable
private fun SettingsAction(label: String, hint: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(initialTime: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val parts = initialTime.split(":")
    val timeState = rememberTimePickerState(
        initialHour = parts.getOrNull(0)?.toIntOrNull() ?: 21,
        initialMinute = parts.getOrNull(1)?.toIntOrNull() ?: 30,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reminder_pick_time)) },
        text = { Surface { TimePicker(state = timeState) } },
        confirmButton = {
            TextButton(onClick = { onConfirm("%02d:%02d".format(timeState.hour, timeState.minute)) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun RestoreConfirmDialog(
    plan: Backup.RestorePlan?,
    invalid: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_restore_confirm_title)) },
        text = {
            Text(
                when {
                    invalid -> stringResource(R.string.settings_restore_failed)
                    plan != null -> stringResource(
                        R.string.settings_restore_confirm_body,
                        plan.entries.size,
                        plan.customTags.size,
                        plan.skipped,
                    )

                    else -> "…"
                },
            )
        },
        confirmButton = {
            TextButton(enabled = plan != null, onClick = onConfirm) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun writeTo(context: android.content.Context, uri: android.net.Uri, content: String) {
    context.contentResolver.openOutputStream(uri)?.use { stream ->
        stream.write(content.toByteArray(Charsets.UTF_8))
    }
}
