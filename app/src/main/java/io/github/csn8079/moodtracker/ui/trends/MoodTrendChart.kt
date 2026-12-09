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
import androidx.compose.ui.graphics.Brush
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
import io.github.csn8079.moodtracker.domain.analytics.DayPoint
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.ui.components.formatScore
import io.github.csn8079.moodtracker.ui.theme.tint
import io.github.csn8079.moodtracker.ui.util.monthDay
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MIN_SCORE = 1
private const val MAX_SCORE = 5

/** 纵轴上标出文字的三个刻度：很差、一般、很好。 */
private val LABELED_SCORES = listOf(MoodLevel.AWFUL.score, MoodLevel.NEUTRAL.score, MoodLevel.GREAT.score)

private class ChartColors(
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
 * 心情走势图：横轴是统计区间内的每一天，纵轴固定为 1 到 5 分，方便在不同区间之间比较。
 * 每个圆点是当天所有记录的平均分；按住或左右滑动可以查看某一天的数值。
 */
@Composable
fun MoodTrendChart(points: List<DayPoint>, modifier: Modifier = Modifier) {
    if (points.isEmpty()) return

    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val colors = remember(scheme, dark) {
        ChartColors(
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
    val noRecordText = stringResource(R.string.trends_chart_no_record)
    val description = stringResource(
        R.string.trends_chart_description,
        points.first().date.monthDay(),
        points.last().date.monthDay(),
        points.count { it.average != null },
    )

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    // 换了统计区间之后，原来选中的那一天不再有意义
    LaunchedEffect(points) { selectedIndex = null }

    val textMeasurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall
    val axisLabels = remember(textMeasurer, axisStyle) {
        LABELED_SCORES.associateWith { score ->
            textMeasurer.measure(MoodLevel.fromScore(score)?.label.orEmpty(), axisStyle)
        }
    }
    // 横轴最多标 7 个日期，其余的只画短刻度
    val tickStep = ceil(points.size / 7.0).toInt().coerceAtLeast(1)
    val dateLabels = remember(points, textMeasurer, axisStyle, tickStep) {
        points.indices
            .filter { it % tickStep == 0 }
            .associateWith { index ->
                val date = points[index].date
                textMeasurer.measure("${date.monthValue}/${date.dayOfMonth}", axisStyle)
            }
    }
    val bubbleLayout = selectedIndex?.let { index ->
        val point = points[index]
        val value = point.average?.let(::formatScore) ?: noRecordText
        textMeasurer.measure("${point.date.monthDay()} · $value", MaterialTheme.typography.labelMedium)
    }

    val density = LocalDensity.current
    val axisLabelWidth = axisLabels.values.maxOf { it.size.width }
    val leftPx = with(density) { axisLabelWidth + 12.dp.toPx() }
    val endInsetPx = with(density) { 8.dp.toPx() }
    var canvasWidth by remember { mutableIntStateOf(0) }

    // 把横向坐标换算成离得最近的那一天
    fun indexAt(x: Float): Int? {
        val plotWidth = canvasWidth - endInsetPx - leftPx
        if (canvasWidth <= 0 || plotWidth <= 0f) return null
        if (points.size == 1) return 0
        val fraction = ((x - leftPx) / plotWidth).toDouble()
        return (fraction * (points.size - 1)).roundToInt().coerceIn(0, points.size - 1)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .onSizeChanged { canvasWidth = it.width }
            .semantics { contentDescription = description }
            .pointerInput(points, canvasWidth) {
                // 只响应横向滑动，纵向滑动留给页面的滚动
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

        val count = points.size
        val xFor = { index: Int ->
            if (count == 1) (left + right) / 2f else left + (right - left) * index / (count - 1)
        }
        val yFor = { score: Double ->
            (bottom - (bottom - top) * ((score - MIN_SCORE) / (MAX_SCORE - MIN_SCORE))).toFloat()
        }
        val hairline = 1.dp.toPx()

        // 纵向网格：整刻度画实线并标文字，其余刻度画淡线
        for (score in MIN_SCORE..MAX_SCORE) {
            val y = yFor(score.toDouble())
            val label = axisLabels[score]
            val start = Offset(left, y)
            val end = Offset(right, y)
            if (label != null) {
                drawLine(colors.axis, start, end, hairline)
                // drawText 的颜色必须显式给出：样式的颜色未指定时它会回退成黑色，在深色模式下看不见
                drawText(label, color = colors.axis, topLeft = Offset(0f, y - label.size.height / 2f))
            } else {
                drawLine(colors.grid, start, end, hairline)
            }
        }
        // “一般”的虚线参考线，一眼看出哪几天在它上面
        val neutralY = yFor(MoodLevel.NEUTRAL.score.toDouble())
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
        for ((index, label) in dateLabels) {
            val x = xFor(index)
            drawLine(colors.grid, Offset(x, bottom), Offset(x, bottom + tickHeight), hairline)
            val labelLeft = (x - label.size.width / 2f)
                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
            drawText(label, color = colors.axis, topLeft = Offset(labelLeft, labelTop))
        }

        // 选中那一天的竖线
        selectedIndex?.let { index ->
            drawLine(
                color = colors.marker,
                start = Offset(xFor(index), top - 10.dp.toPx()),
                end = Offset(xFor(index), bottom),
                strokeWidth = hairline,
            )
        }

        // 曲线、渐变面积和数据点
        val recorded = points.withIndex().mapNotNull { (index, point) ->
            point.average?.let { score -> Offset(xFor(index), yFor(score)) }
        }
        if (recorded.size >= 2) {
            val line = Path().apply { smoothThrough(recorded, minY = top, maxY = bottom) }
            val area = Path().apply {
                addPath(line)
                lineTo(recorded.last().x, bottom)
                lineTo(recorded.first().x, bottom)
                close()
            }
            drawPath(
                area,
                Brush.verticalGradient(
                    colors = listOf(colors.line.copy(alpha = 0.24f), colors.line.copy(alpha = 0f)),
                    startY = top,
                    endY = bottom,
                ),
            )
            drawPath(
                line,
                color = colors.line,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        val haloRadius = 5.5.dp.toPx()
        val dotRadius = 4.dp.toPx()
        val recordedIndices = points.indices.filter { points[it].average != null }
        recordedIndices.forEach { index ->
            val score = points[index].average ?: return@forEach
            val center = Offset(xFor(index), yFor(score))
            drawCircle(colors.surface, haloRadius, center)
            drawCircle(colors.dots.getValue(MoodLevel.nearestTo(score)), dotRadius, center)
        }
        // 选中的数据点画得更大，和顶部的气泡呼应
        selectedIndex?.takeIf { it in recordedIndices }?.let { index ->
            val score = points[index].average ?: return@let
            val center = Offset(xFor(index), yFor(score))
            drawCircle(colors.line, 6.5.dp.toPx(), center)
            drawCircle(colors.surface, 2.5.dp.toPx(), center)
        }

        // 顶部的气泡：日期与当天的平均分
        bubbleLayout?.let { layout ->
            val padHorizontal = 10.dp.toPx()
            val padVertical = 5.dp.toPx()
            val bubbleWidth = layout.size.width + padHorizontal * 2
            val bubbleHeight = layout.size.height + padVertical * 2
            val bubbleLeft = (xFor(selectedIndex ?: 0) - bubbleWidth / 2f)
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

/**
 * 用 Catmull-Rom 样条把点连成一条经过每个点的平滑曲线。
 * 控制点被限制在相邻两点之间和绘图区以内，避免日期间隔不均时曲线回头，或冲出上下边界。
 */
private fun Path.smoothThrough(points: List<Offset>, minY: Float, maxY: Float) {
    moveTo(points.first().x, points.first().y)
    if (points.size < 3) {
        points.drop(1).forEach { lineTo(it.x, it.y) }
        return
    }
    for (i in 0 until points.size - 1) {
        val p0 = points[max(i - 1, 0)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[min(i + 2, points.size - 1)]
        val control1X = (p1.x + (p2.x - p0.x) / 6f).coerceIn(p1.x, p2.x)
        val control2X = (p2.x - (p3.x - p1.x) / 6f).coerceIn(p1.x, p2.x)
        val control1Y = (p1.y + (p2.y - p0.y) / 6f).coerceIn(minY, maxY)
        val control2Y = (p2.y - (p3.y - p1.y) / 6f).coerceIn(minY, maxY)
        cubicTo(control1X, control1Y, control2X, control2Y, p2.x, p2.y)
    }
}
