package io.github.csn8079.moodtracker.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.csn8079.moodtracker.R

/** 走势图的粒度：按天看日均线，按次看每一条记录，一天内的起伏不会被平均抹平。 */
enum class TrendGranularity(val labelRes: Int) {
    BY_DAY(R.string.granularity_by_day),
    BY_ENTRY(R.string.granularity_by_entry),
}

/** 走势图的粒度选择。 */
@Composable
fun GranularitySelector(
    selected: TrendGranularity,
    onSelect: (TrendGranularity) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        TrendGranularity.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = TrendGranularity.entries.size),
                label = { Text(stringResource(mode.labelRes)) },
            )
        }
    }
}
