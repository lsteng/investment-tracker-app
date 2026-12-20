package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DcaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context.applicationContext)
                val settings = prefs.getSettingsOnce()
                val targetAmount = intent.getDoubleExtra(
                    DcaNotificationScheduler.EXTRA_MONTHLY_TARGET,
                    settings.monthlyTargetAmount
                )
                DcaNotificationScheduler.showReminderNotification(
                    context = context.applicationContext,
                    monthlyTargetAmount = targetAmount,
                    isTest = false
                )
                if (settings.reminderEnabled) {
                    DcaNotificationScheduler.scheduleMonthlyReminder(
                        context = context.applicationContext,
                        enabled = true,
                        dayOfMonth = settings.reminderDay,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute,
                        monthlyTargetAmount = settings.monthlyTargetAmount
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context.applicationContext)
                val settings = prefs.getSettingsOnce()
                if (settings.reminderEnabled) {
                    DcaNotificationScheduler.scheduleMonthlyReminder(
                        context = context.applicationContext,
                        enabled = true,
                        dayOfMonth = settings.reminderDay,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute,
                        monthlyTargetAmount = settings.monthlyTargetAmount
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
