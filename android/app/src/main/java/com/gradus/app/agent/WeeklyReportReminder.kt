package com.gradus.app.agent

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.gradus.app.MainActivity
import com.gradus.app.R
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

/** Opt-in on-device reminder. It never reads workout data or calls an AI provider. */
object WeeklyReportReminder {
    const val WORK_NAME = "gradus-weekly-report-reminder"
    private const val PREFS = "gradus-agent-reminders"
    private const val KEY_ENABLED = "weekly_report_enabled"
    private const val KEY_DAY = "weekly_report_day"
    private const val KEY_HOUR = "weekly_report_hour"
    private const val KEY_MINUTE = "weekly_report_minute"
    private const val CHANNEL_ID = "weekly_training_report"
    private const val NOTIFICATION_ID = 7101

    data class Settings(val enabled: Boolean, val dayOfWeek: Int, val hour: Int, val minute: Int)

    fun read(context: Context): Settings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Settings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            dayOfWeek = prefs.getInt(KEY_DAY, DayOfWeek.SUNDAY.value).coerceIn(1, 7),
            hour = prefs.getInt(KEY_HOUR, 20).coerceIn(0, 23),
            minute = prefs.getInt(KEY_MINUTE, 0).coerceIn(0, 59),
        )
    }

    fun enable(context: Context, dayOfWeek: Int, hour: Int, minute: Int) {
        save(context, enabled = true, dayOfWeek, hour, minute)
        schedule(context, dayOfWeek, hour, minute)
    }

    fun updateSchedule(context: Context, dayOfWeek: Int, hour: Int, minute: Int) {
        val wasEnabled = read(context).enabled
        save(context, wasEnabled, dayOfWeek, hour, minute)
        if (wasEnabled) schedule(context, dayOfWeek, hour, minute)
    }

    fun disable(context: Context) {
        save(context, enabled = false, read(context).dayOfWeek, read(context).hour, read(context).minute)
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private fun save(context: Context, enabled: Boolean, dayOfWeek: Int, hour: Int, minute: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_ENABLED, enabled)
            putInt(KEY_DAY, dayOfWeek.coerceIn(1, 7))
            putInt(KEY_HOUR, hour.coerceIn(0, 23))
            putInt(KEY_MINUTE, minute.coerceIn(0, 59))
        }
    }

    private fun schedule(context: Context, dayOfWeek: Int, hour: Int, minute: Int) {
        val now = ZonedDateTime.now()
        val next = nextTrigger(now, dayOfWeek, hour, minute)
        val delayMillis = Duration.between(now, next).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<WeeklyReportReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    internal fun scheduleNextFromWorker(context: Context, dayOfWeek: Int, hour: Int, minute: Int) {
        val now = ZonedDateTime.now()
        val next = nextTrigger(now, dayOfWeek, hour, minute)
        val request = OneTimeWorkRequestBuilder<WeeklyReportReminderWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    internal fun nextTrigger(now: ZonedDateTime, dayOfWeek: Int, hour: Int, minute: Int): ZonedDateTime {
        val day = DayOfWeek.of(dayOfWeek.coerceIn(1, 7))
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        var nextDate = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day))
        var next = ZonedDateTime.of(nextDate, time, now.zone)
        if (!next.isAfter(now)) {
            nextDate = nextDate.plusWeeks(1)
            next = ZonedDateTime.of(nextDate, time, now.zone)
        }
        return next
    }

    internal fun showReminder(context: Context) {
        if (!hasNotificationPermission(context)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "训练周报提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "按你选择的每周时间提醒查看 Gradus 洞察。"
            })
        }
        val openApp = PendingIntent.getActivity(
            context, NOTIFICATION_ID, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_INSIGHTS, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(context)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Gradus 周报提醒")
            .setContentText("打开洞察，回顾本周训练次数、训练量和动作表现。")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

class WeeklyReportReminderWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result {
        val settings = WeeklyReportReminder.read(applicationContext)
        if (!settings.enabled) return Result.success()
        WeeklyReportReminder.showReminder(applicationContext)
        WeeklyReportReminder.scheduleNextFromWorker(applicationContext, settings.dayOfWeek, settings.hour, settings.minute)
        return Result.success()
    }
}
