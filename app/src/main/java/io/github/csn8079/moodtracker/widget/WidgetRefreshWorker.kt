package io.github.csn8079.moodtracker.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** 午夜刷新小组件：日期变了，“今天”一栏要清零重算。 */
class WidgetRefreshWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        MoodWidgetProvider.updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "widget-midnight-refresh"

        /** 应用启动时注册：每天 00:05 之后跑一次。 */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(nextDelayMillis(LocalDateTime.now()), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        /** 距离下一个 00:05 的毫秒数；刚过 00:05 时排到明天。 */
        fun nextDelayMillis(now: LocalDateTime): Long {
            val target = LocalTime.of(0, 5)
            val todayAt = now.toLocalDate().atTime(target)
            val next = if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
            return Duration.between(now, next).toMillis()
        }
    }
}
