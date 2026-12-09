package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.ui.util.monthDayWeekday
import io.github.csn8079.moodtracker.ui.util.toUtcLocalDate
import io.github.csn8079.moodtracker.ui.util.toUtcMillis
import java.time.LocalDate

/** 显示“今天 · 12月9日 周三”的按钮；选了别的日子时显示为补记。 */
@Composable
fun DateSelector(
    date: LocalDate,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(
        if (date == today) R.string.record_date_today else R.string.record_date_backfill,
        date.monthDayWeekday(),
    )
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(label)
    }
}

/** 只允许选择今天及以前的日期选择对话框。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodDatePickerDialog(
    current: LocalDate,
    today: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val todayMillis = today.toUtcMillis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = current.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis

            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        },
    )
    val picked = state.selectedDateMillis?.let { it.toUtcLocalDate().takeIf { date -> !date.isAfter(today) } }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { picked?.let(onPick) ?: onDismiss() }, enabled = picked != null) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    ) {
        DatePicker(
            state = state,
            title = { Text(stringResource(R.string.record_pick_date_title)) },
            showModeToggle = false,
        )
    }
}
