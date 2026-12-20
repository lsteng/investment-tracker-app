package com.example.notification

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

object DcaNotificationScheduler {

    const val CHANNEL_ID = "resonteng_dca_reminder_channel"
    private const val CHANNEL_NAME = "月投入定期定額提醒"
    private const val CHANNEL_DESC = "每月定期定額扣款日與目標金額提醒通知"
    private const val ALARM_REQUEST_CODE = 7001
    private const val NOTIF_ID_MONTHLY = 7101
    private const val NOTIF_ID_TEST = 7102

    const val EXTRA_MONTHLY_TARGET = "extra_monthly_target"
    const val EXTRA_REMINDER_DAY = "extra_reminder_day"
    const val EXTRA_REMINDER_HOUR = "extra_reminder_hour"
    const val EXTRA_REMINDER_MINUTE = "extra_reminder_minute"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleMonthlyReminder(
        context: Context,
        enabled: Boolean,
        dayOfMonth: Int,
        hour: Int,
        minute: Int,
        monthlyTargetAmount: Double
    ): Long? {
        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DcaReminderReceiver::class.java).apply {
            putExtra(EXTRA_MONTHLY_TARGET, monthlyTargetAmount)
            putExtra(EXTRA_REMINDER_DAY, dayOfMonth.coerceIn(1, 28))
            putExtra(EXTRA_REMINDER_HOUR, hour.coerceIn(0, 23))
            putExtra(EXTRA_REMINDER_MINUTE, minute.coerceIn(0, 59))
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return null
        }

        val triggerAtMillis = computeNextTriggerMillis(
            dayOfMonth = dayOfMonth.coerceIn(1, 28),
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59)
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
        return triggerAtMillis
    }

    fun computeNextTriggerMillis(dayOfMonth: Int, hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 10_000L) {
            target.add(Calendar.MONTH, 1)
            target.set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, 28))
        }
        return target.timeInMillis
    }

    fun showReminderNotification(
        context: Context,
        monthlyTargetAmount: Double,
        isTest: Boolean
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }
        val formattedTarget = NumberFormat.getNumberInstance(Locale.TAIWAN)
            .format(monthlyTargetAmount.toLong())

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            if (isTest) 7202 else 7201,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTest) {
            "R.T.投資追蹤 測試提醒通知"
        } else {
            "R.T.投資追蹤 每月投入提醒"
        }
        val hasTarget = monthlyTargetAmount > 0.0
        val body = if (isTest) {
            if (hasTarget) {
                "通知功能運作正常！本月定期定額目標 NT$$formattedTarget，點此開啟 App 檢視進度。"
            } else {
                "通知功能運作正常！點此開啟 App 設定月投入計畫並檢視投資進度。"
            }
        } else {
            if (hasTarget) {
                "本月定期定額目標金額為 NT$$formattedTarget，記得確認扣款帳戶餘額並記錄本月 ETF 投入！"
            } else {
                "記得確認扣款帳戶餘額並記錄本月 ETF 投入！"
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(
                if (isTest) NOTIF_ID_TEST else NOTIF_ID_MONTHLY,
                notification
            )
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
