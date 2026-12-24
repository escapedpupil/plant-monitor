package com.example.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppCategory
import com.example.util.DateUtil

object NotificationHelper {
    const val CHANNEL_ID = "zhiyu_gentle_reminders"
    private const val DAILY_NOTIF_ID = 1001
    private const val CATEGORY_NOTIF_BASE_ID = 2000
    private const val ALARM_REQUEST_CODE = 9001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun sendDailyGoalReminder(context: Context, totalDurationMs: Long) {
        if (!UsagePermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val formatted = DateUtil.formatDurationMs(totalDurationMs)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_daily_goal_title))
            .setContentText(context.getString(R.string.notif_daily_goal_text, formatted))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createLaunchIntent(context))
            .build()
        manager.notify(DAILY_NOTIF_ID, notification)
    }

    fun sendCategoryThresholdReminder(
        context: Context,
        category: AppCategory,
        durationMs: Long
    ) {
        if (!UsagePermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val formatted = DateUtil.formatDurationMs(durationMs)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notif_category_title, category.displayName))
            .setContentText(
                context.getString(
                    R.string.notif_category_text,
                    category.displayName,
                    formatted,
                    category.pathwayName
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createLaunchIntent(context))
            .build()
        manager.notify(CATEGORY_NOTIF_BASE_ID + category.ordinal, notification)
    }

    fun schedulePeriodicCheck(context: Context, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        if (enabled) {
            val intervalMs = 30L * 60L * 1000L
            val triggerAt = System.currentTimeMillis() + intervalMs
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                intervalMs,
                pendingIntent
            )
        }
    }

    private fun createLaunchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
