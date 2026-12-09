package io.github.csn8079.moodtracker.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.csn8079.moodtracker.MainActivity
import io.github.csn8079.moodtracker.MoodTrackerApplication
import io.github.csn8079.moodtracker.R
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** 每日提醒的 Worker：当天还没有记录时发一条提醒。 */
class MoodReminderWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val application = applicationContext as? MoodTrackerApplication ?: return Result.success()
        val today = LocalDate.now()
        val entriesToday = application.container.repository.entries.first()
            .count { it.epochDay == today.toEpochDay() }
        if (DailyReminder.shouldNotify(entriesToday)) {
            notify(applicationContext)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "daily_reminder"

        fun notify(context: Context) {
            // Android 13 及以上需要用户授予通知权限；没授权时静默跳过
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val manager = NotificationManagerCompat.from(context)
            val channel = android.app.NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                android.app.NotificationManager.IMPORTANCE_DEFAULT,
            )
            manager.createNotificationChannel(channel)

            val intent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(context.getString(R.string.notification_reminder_title))
                .setContentText(context.getString(R.string.notification_reminder_body))
                .setContentIntent(intent)
                .setAutoCancel(true)
                .build()
            runCatching { manager.notify(1001, notification) }
        }
    }
}
