package io.github.csn8079.moodtracker.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalDragOrCancellation
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.analytics.EntryPoint
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.ui.components.formatScore
import io.github.csn8079.moodtracker.ui.theme.tint
import io.github.csn8079.moodtracker.ui.util.formatTime
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId

private const val ENTRY_MIN_SCORE = 1
private const val ENTRY_MAX_SCORE = 5

private val ENTRY_LABELED_SCORES = listOf(MoodLevel.AWFUL.score, MoodLevel.NEUTRAL.score, MoodLevel.GREAT.score)

private class EntryChartColors(
    val line: Color,
    val surface: Color,
    val axis: Color,
    val grid: Color,
    val neutral: Color,
    val marker: Color,
    val bubble: Color,
    val onBubble: Color,
    val dots: Map<MoodLevel, Color>,
)

/**
 * 按次的走势图：横轴是真实时间（时间间隔不成比例时看得出来），纵轴 1 到 5 分。
 * 一天之内记录多次时，短时间内的大起大落不会像按天平均那样被抹平。
 * 按住或左右滑动可以查看某一条记录的数值。
 */
@Composable
fun MoodEntryChart(points: List<EntryPoint>, zone: ZoneId, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return

    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val colors = remember(scheme, dark) {
        EntryChartColors(
            line = scheme.primary,
            surface = scheme.surface,
            axis = scheme.onSurfaceVariant,
            grid = scheme.outlineVariant,
            neutral = scheme.onSurfaceVariant,
            marker = scheme.primary.copy(alpha = 0.35f),
            bubble = scheme.inverseSurface,
            onBubble = scheme.inverseOnSurface,
            dots = MoodLevel.entries.associateWith { it.tint(dark) },
        )
    }
    val description = stringResource(
        R.string.trends_chart_entry_description,
        Instant.ofEpochMilli(points.first().time).atZone(zone).toLocalDate().monthDayText(),
        Instant.ofEpochMilli(points.last().time).atZone(zone).toLocalDate().monthDayText(),
        points.size,
    )

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    // 数据变化后，原来选中的那条不再有意义
    LaunchedEffect(points) { selectedIndex = null }

    val textMeasurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall
    val axisLabels = remember(textMeasurer, axisStyle) {
        ENTRY_LABELED_SCORES.associateWith { score ->
            textMeasurer.measure(MoodLevel.fromScore(score)?.label.orEmpty(), axisStyle)
        }
    }

    // 横轴最多标 5 个刻度；一天以内的跨度带上时刻
    val span = maxOf(points.last().time - points.first().time, 1L)
    val tickCount = minOf(5, points.size)
    val tickTimes = remember(points) {
        (0 until tickCount).map { points.first().time + span * it / (tickCount - 1).coerceAtLeast(1) }
    }
    val showClock = span < 48L * 60 * 60 * 1000
    val tickLabels = remember(tickTimes, textMeasurer, axisStyle, zone, showClock) {
        tickTimes.associateWith { time ->
            val date = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
            val text = if (showClock) "${date.monthValue}/${date.dayOfMonth} ${formatTime(time, zone)}" else "${date.monthValue}/${date.dayOfMonth}"
            textMeasurer.measure(text, axisStyle)
        }
    }
    val bubbleLayout = selectedIndex?.let { index ->
        val point = points[index]
        val date = Instant.ofEpochMilli(point.time).atZone(zone).toLocalDate()
        textMeasurer.measure(
            "${date.monthValue}月${date.dayOfMonth}日 ${formatTime(point.time, zone)} · ${formatScore(point.score.toDouble())}",
            MaterialTheme.typography.labelMedium,
        )
    }

    val density = LocalDensity.current
    val axisLabelWidth = axisLabels.values.maxOf { it.size.width }
    val leftPx = with(density) { axisLabelWidth + 12.dp.toPx() }
    val endInsetPx = with(density) { 8.dp.toPx() }
    var canvasWidth by remember { mutableIntStateOf(0) }

    // 把横向坐标换算成离得最近的那条记录
    fun indexAt(x: Float): Int? {
        val plotWidth = canvasWidth - endInsetPx - leftPx
        if (canvasWidth <= 0 || plotWidth <= 0f) return null
        if (points.size == 1) return 0
        val fraction = ((x - leftPx) / plotWidth).coerceIn(0f, 1f)
        val time = points.first().time + (span * fraction).toLong()
        return points.indices.minBy { kotlin.math.abs(points[it].time - time) }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .onSizeChanged { canvasWidth = it.width }
            .semantics { contentDescription = description }
            .pointerInput(points, canvasWidth) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    indexAt(down.position.x)?.let { selectedIndex = it }
                    var change = awaitHorizontalTouchSlopOrCancellation(down.id) { move, _ ->
                        indexAt(move.position.x)?.let { selectedIndex = it }
                    }
                    while (change != null) {
                        change.consume()
                        indexAt(change.position.x)?.let { selectedIndex = it }
                        // 只接受横向拖动；一旦纵向滚动抢占了这个手势，就停止跟随
                        change = awaitHorizontalDragOrCancellation(change.id)
                        change?.let { move -> indexAt(move.position.x)?.let { selectedIndex = it } }
                    }
                }
            },
    ) {
        val left = leftPx
        val right = size.width - endInsetPx
        val top = 26.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        if (right <= left || bottom <= top) return@Canvas

        val xFor = { time: Long ->
            if (points.size == 1) {
                (left + right) / 2f
            } else {
                left + (right - left) * ((time - points.first().time).toFloat() / span)
            }
        }
        val yFor = { score: Int ->
            // 注意用 Double：整数除法会把 2~4 分全部压到 1 分的底线上
            (bottom - (bottom - top) * ((score - ENTRY_MIN_SCORE) / (ENTRY_MAX_SCORE - ENTRY_MIN_SCORE).toDouble())).toFloat()
        }
        val hairline = 1.dp.toPx()

        for (score in ENTRY_MIN_SCORE..ENTRY_MAX_SCORE) {
            val y = yFor(score)
            val label = axisLabels[score]
            if (label != null) {
                drawLine(colors.axis, Offset(left, y), Offset(right, y), hairline)
                // drawText 的颜色必须显式给出：样式的颜色未指定时它会回退成黑色，在深色模式下看不见
                drawText(label, color = colors.axis, topLeft = Offset(0f, y - label.size.height / 2f))
            } else {
                drawLine(colors.grid, Offset(left, y), Offset(right, y), hairline)
            }
        }
        // “一般”的虚线参考线
        val neutralY = yFor(MoodLevel.NEUTRAL.score)
        drawLine(
            color = colors.neutral.copy(alpha = 0.8f),
            start = Offset(left, neutralY),
            end = Offset(right, neutralY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
        )

        // 横轴刻度与日期
        val tickHeight = 4.dp.toPx()
        val labelTop = bottom + 8.dp.toPx()
        tickLabels.forEach { (time, label) ->
            val x = xFor(time)
            drawLine(colors.grid, Offset(x, bottom), Offset(x, bottom + tickHeight), hairline)
            val labelLeft = (x - label.size.width / 2f)
                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            drawText(label, color = colors.axis, topLeft = Offset(labelLeft, labelTop))
        }

        // 选中那条记录的竖线
        selectedIndex?.let { index ->
            val x = xFor(points[index].time)
            drawLine(colors.marker, Offset(x, top - 10.dp.toPx()), Offset(x, bottom), hairline)
        }

        // 折线：直线相连，不平滑，保持时间上的真实感
        if (points.size >= 2) {
            val path = Path().apply {
                points.forEachIndexed { index, point ->
                    val offset = Offset(xFor(point.time), yFor(point.score))
                    if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                }
            }
            drawPath(
                path,
                color = colors.line,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        val haloRadius = 5.5.dp.toPx()
        val dotRadius = 4.dp.toPx()
        points.forEach { point ->
            val center = Offset(xFor(point.time), yFor(point.score))
            drawCircle(colors.surface, haloRadius, center)
            drawCircle(colors.dots.getValue(MoodLevel.fromScore(point.score) ?: MoodLevel.NEUTRAL), dotRadius, center)
        }
        // 选中的记录画得更大，和顶部的气泡呼应
        selectedIndex?.let { index ->
            val point = points[index]
            val center = Offset(xFor(point.time), yFor(point.score))
            drawCircle(colors.line, 6.5.dp.toPx(), center)
            drawCircle(colors.surface, 2.5.dp.toPx(), center)
        }

        // 顶部的气泡：时刻与分值
        bubbleLayout?.let { layout ->
            val index = selectedIndex ?: return@let
            val padHorizontal = 10.dp.toPx()
            val padVertical = 5.dp.toPx()
            val bubbleWidth = layout.size.width + padHorizontal * 2
            val bubbleHeight = layout.size.height + padVertical * 2
            val bubbleLeft = (xFor(points[index].time) - bubbleWidth / 2f)
                .coerceIn(0f, (size.width - bubbleWidth).coerceAtLeast(0f))
            drawRoundRect(
                color = colors.bubble,
                topLeft = Offset(bubbleLeft, 0f),
                size = Size(bubbleWidth, bubbleHeight),
                cornerRadius = CornerRadius(bubbleHeight / 2f),
            )
            drawText(
                textLayoutResult = layout,
                color = colors.onBubble,
                topLeft = Offset(bubbleLeft + padHorizontal, padVertical),
            )
        }
    }
}

/** 和 monthDay() 相同的“M月d日”写法；这里单独写一个避免引入格式化器的公共状态。 */
private fun LocalDate.monthDayText(): String = "${monthValue}月${dayOfMonth}日"
