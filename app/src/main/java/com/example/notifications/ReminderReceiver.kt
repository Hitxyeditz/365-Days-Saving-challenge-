package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.ChallengeDatabase
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsDataStore(appContext).getPreferencesOnce()
                val dao = ChallengeDatabase.getInstance(appContext).savingDao()
                val entries = dao.getAllEntriesOnce()
                val totalSaved = entries.sumOf { it.amount }
                val completedCount = entries.size

                if (settings.reminderEnabled) {
                    ReminderScheduler.showDailyReminderNotification(
                        context = appContext,
                        totalSaved = totalSaved,
                        completedCount = completedCount,
                        isTest = false
                    )
                    // Reschedule for next day so it stays reliable across Doze mode
                    ReminderScheduler.scheduleDailyReminder(
                        context = appContext,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
