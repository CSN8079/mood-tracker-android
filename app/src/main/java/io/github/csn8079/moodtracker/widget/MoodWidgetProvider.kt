package io.github.csn8079.moodtracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.content.res.Configuration
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import io.github.csn8079.moodtracker.MainActivity
import io.github.csn8079.moodtracker.MoodTrackerApplication
import io.github.csn8079.moodtracker.R
import io.github.csn8079.moodtracker.domain.model.MoodLevel
import io.github.csn8079.moodtracker.ui.theme.tint
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 桌面小组件：今天的平均心情、记录条数和最近 7 天的迷你曲线。
 * 用标准 AppWidget API 实现，HyperOS / MIUI 等系统都能直接从桌面的小部件列表里添加。
 */
class MoodWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context, manager, appWidgetIds)
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** 数据变化后调用：有桌面小部件时立刻刷新（没有就直接返回，不碰数据库）。 */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, MoodWidgetProvider::class.java))
            if (ids.isEmpty()) return
            refresh(context, manager, ids)
        }

        private fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
            scope.launch {
                val content = loadContent(context) ?: return@launch
                val views = render(context, content)
                ids.forEach { id -> manager.updateAppWidget(id, views) }
            }
        }

        /** 小组件可能在应用进程之外被拉起，读不到容器时返回 null。 */
        private suspend fun loadContent(context: Context): WidgetContent? {
            val repository = (context.applicationContext as? MoodTrackerApplication)?.container?.repository
                ?: return null
            return WidgetModel.build(repository.entries.first(), LocalDate.now())
        }

        private fun render(context: Context, content: WidgetContent): RemoteViews {
            val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val views = RemoteViews(context.packageName, R.layout.widget_mood)
            views.setTextViewText(R.id.widget_emoji, content.todayEmoji)
            views.setTextViewText(
                R.id.widget_stats,
                if (content.hasEntryToday) {
                    context.getString(R.string.widget_stats, content.todayAverage ?: 0.0, content.todayCount)
                } else {
                    context.getString(R.string.widget_no_entry_today)
                },
            )
            views.setImageViewBitmap(R.id.widget_chart, sparkline(content, dark))
            val intent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, intent)
            return views
        }

        /** 把最近 7 天的日均分画成一条迷你曲线，供 RemoteViews 的 ImageView 显示。 */
        internal fun sparkline(content: WidgetContent, dark: Boolean): Bitmap {
            val width = 560
            val height = 180
            val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val lineColor = if (dark) COLOR_LINE_DARK else COLOR_LINE
            val gridColor = if (dark) COLOR_GRID_DARK else COLOR_GRID
            val dotColors = MoodLevel.entries.associateWith { it.tint(dark) }

            val pad = 24f
            val plotWidth = width - pad * 2
            val plotHeight = height - pad * 2
            val xFor = { index: Int ->
                if (content.week.size <= 1) pad + plotWidth / 2 else pad + plotWidth * index / (content.week.size - 1)
            }
            val yFor = { score: Double -> (pad + plotHeight * (score - 1) / 4).toFloat() }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // 参考线：一般（3 分）
            paint.color = gridColor
            paint.strokeWidth = 3f
            val neutralY = yFor(MoodLevel.NEUTRAL.score.toDouble())
            canvas.drawLine(pad, neutralY, width - pad, neutralY, paint)

            val recorded = content.week.withIndex().mapNotNull { (index, day) ->
                day.average?.let { score -> index to yFor(score) }
            }
            if (recorded.size >= 2) {
                paint.color = lineColor
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 8f
                paint.strokeCap = Paint.Cap.ROUND
                val path = android.graphics.Path()
                recorded.forEachIndexed { i, (index, y) ->
                    val x = xFor(index)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                canvas.drawPath(path, paint)
            }
            recorded.forEach { (index, y) ->
                val day = content.week[index]
                val score = day.average ?: return@forEach
                paint.style = Paint.Style.FILL
                paint.color = dotColors.getValue(MoodLevel.nearestTo(score)).toArgb()
                canvas.drawCircle(xFor(index), y, 12f, paint)
            }
            return bitmap
        }

        private const val COLOR_LINE = 0xFF4E4EC9.toInt()
        private const val COLOR_LINE_DARK = 0xFFB9B9F5.toInt()
        private const val COLOR_GRID = 0xFFDDDAE5.toInt()
        private const val COLOR_GRID_DARK = 0xFF3A3843.toInt()
    }
}
