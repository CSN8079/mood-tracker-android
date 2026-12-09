package io.github.csn8079.moodtracker.reminder

import android.content.Context
import androidx.core.content.edit
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * 每日提醒的开关与调度。
 * 用 WorkManager 的每日周期任务实现：不申请精确闹钟权限，推迟几分钟可接受。
 */
object DailyReminder {
    private const val PREFS = "settings"
    private const val KEY_ENABLED = "reminder_enabled"
    private const val KEY_TIME = "reminder_time"
    const val WORK_NAME = "daily-reminder"
    const val DEFAULT_TIME = "21:30"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    /** 提醒时间，形如 "21:30"。 */
    fun time(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TIME, DEFAULT_TIME) ?: DEFAULT_TIME

    /** 更新开关或时间；开启时按新的时间重新调度。 */
    fun setEnabled(context: Context, enabled: Boolean, time: String = time(context)) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_ENABLED, enabled)
            putString(KEY_TIME, time)
        }
        if (enabled) {
            schedule(context, time)
        } else {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    /** 按给定时间（重）排每日提醒。 */
    fun schedule(context: Context, time: String) {
        val now = LocalDateTime.now()
        val request = PeriodicWorkRequestBuilder<MoodReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(nextDelayMillis(now, time), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.REPLACE, request)
    }

    /** 距离下一次 [time]（形如 "21:30"）的毫秒数；时间已过则排到明天。 */
    fun nextDelayMillis(now: LocalDateTime, time: String): Long {
        val (hour, minute) = parseTime(time)
        val todayAt = now.toLocalDate().atTime(hour, minute)
        val target = if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
        return Duration.between(now, target).toMillis()
    }

    /** 当天还没有任何记录时才提醒。 */
    fun shouldNotify(entriesToday: Int): Boolean = entriesToday == 0

    internal fun parseTime(time: String): Pair<Int, Int> {
        val parts = time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 21
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 30
        return hour to minute
    }
}
