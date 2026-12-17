package com.example.system.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R8Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "BootAndTimeReceiver"

class BootAndTimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Received system event: $action; rescheduling all alarms & briefings")
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as R8Application
                val repo = app.repository
                val scheduler = AlarmScheduler(context)

                // 1. Reschedule all enabled alarms
                repo.getEnabledAlarmsOnce().forEach { alarm ->
                    scheduler.scheduleAlarm(alarm)
                }

                // 2. Reschedule all active reminders
                repo.getActiveRemindersOnce().forEach { reminder ->
                    scheduler.scheduleReminder(reminder)
                }

                // 3. Reschedule enabled routines
                repo.routinesFlow.first().filter { it.isEnabled }.forEach { routine ->
                    scheduler.scheduleRoutineReminder(routine)
                }

                // 4. Reschedule Morning Briefing & Night Summary
                val prefs = repo.getPreferencesOnce()
                scheduler.scheduleDailyBriefing(
                    isMorning = true,
                    enabled = prefs.morningBriefingEnabled,
                    hour = prefs.morningBriefingHour,
                    minute = prefs.morningBriefingMinute
                )
                scheduler.scheduleDailyBriefing(
                    isMorning = false,
                    enabled = prefs.nightSummaryEnabled,
                    hour = prefs.nightSummaryHour,
                    minute = prefs.nightSummaryMinute
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reschedule on $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
