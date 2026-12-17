package com.example.system.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R8Application
import com.example.data.local.entity.AlarmRepeatType
import com.example.data.local.entity.RepeatFrequency
import com.example.domain.time.DateTimeHelper
import com.example.system.notification.NotificationHelper
import com.example.system.voice.BilingualVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "AlarmTriggerReceiver"

class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as R8Application
                val repo = app.repository
                val scheduler = AlarmScheduler(context)
                val prefs = repo.getPreferencesOnce()
                val triggerKey = intent.getStringExtra(AlarmScheduler.EXTRA_TRIGGER_KEY) ?: ""

                when (action) {
                    AlarmScheduler.ACTION_ALARM_TRIGGER -> {
                        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                        val alarm = if (alarmId > 0) repo.getAlarmById(alarmId) else null
                        if (alarm != null && triggerKey.isNotEmpty() && alarm.lastTriggeredKey == triggerKey) {
                            Log.d(TAG, "Prevented duplicate trigger for alarm $alarmId ($triggerKey)")
                            return@launch
                        }

                        val title = alarm?.title ?: intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
                        val snoozeMin = alarm?.snoozeMinutes ?: 10
                        val isUltraPro = alarm?.isUltraProSelfie ?: false

                        // Update DB deduplication key & reschedule/disable
                        if (alarm != null) {
                            val isOnce = alarm.repeatType == AlarmRepeatType.ONCE.name || alarm.repeatDaysMask == 0
                            val updated = alarm.copy(
                                lastTriggeredKey = triggerKey,
                                isEnabled = if (isOnce) false else alarm.isEnabled,
                                skipNextEpochDay = null
                            )
                            repo.updateAlarm(updated)
                            if (!isOnce) {
                                scheduler.scheduleAlarm(updated)
                            }
                        }

                        AlarmForegroundService.startAlarmNow(
                            context = context,
                            alarmId = alarmId,
                            title = title,
                            snoozeMinutes = snoozeMin,
                            isUltraProSelfie = isUltraPro
                        )
                    }

                    AlarmScheduler.ACTION_PRE_ALARM -> {
                        val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                        val alarm = if (alarmId > 0) repo.getAlarmById(alarmId) else null
                        if (alarm != null && alarm.isEnabled && prefs.preAlarmNotificationsEnabled) {
                            NotificationHelper.showReminderNotification(
                                context = context,
                                notificationId = 7000 + alarmId.toInt(),
                                title = "Upcoming Alarm: ${alarm.title}",
                                body = "Triggers in ${alarm.preAlarmMinutes} minutes (${DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat)})"
                            )
                        }
                    }

                    AlarmScheduler.ACTION_REMINDER_TRIGGER -> {
                        val remId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
                        val rem = if (remId > 0) repo.getReminderById(remId) else null
                        if (rem == null || !rem.isEnabled || rem.isCompleted) return@launch
                        if (triggerKey.isNotEmpty() && rem.lastAnnouncedKey == triggerKey) {
                            Log.d(TAG, "Prevented duplicate reminder announcement $remId")
                            return@launch
                        }

                        val updated = if (rem.repeatIntervalMinutes > 0) {
                            val nextTime = System.currentTimeMillis() + rem.repeatIntervalMinutes * 60_000L
                            rem.copy(triggerTimeMillis = nextTime, lastAnnouncedKey = triggerKey)
                        } else {
                            rem.copy(isEnabled = false, lastAnnouncedKey = triggerKey)
                        }
                        repo.updateReminder(updated)
                        if (rem.repeatIntervalMinutes > 0) {
                            scheduler.scheduleReminder(updated)
                        }

                        if (prefs.notificationsEnabled) {
                            NotificationHelper.showReminderNotification(
                                context = context,
                                notificationId = 9000 + remId.toInt(),
                                title = "Reminder: ${rem.title}",
                                body = rem.message.ifBlank { "Scheduled reminder from R8 Daily Assistant" }
                            )
                        }
                        val custom = rem.customAnnouncementText.trim()
                        if (custom.isNotBlank()) {
                            app.voiceEngine.speakAutoDetected(custom, prefs)
                        } else {
                            app.voiceEngine.speakBilingual(
                                bengaliText = "রিমাইন্ডার: ${rem.title}। ${rem.message}",
                                englishText = "Reminder: ${rem.title}. ${rem.message}",
                                prefs = prefs
                            )
                        }
                    }

                    AlarmScheduler.ACTION_ROUTINE_REMINDER -> {
                        val routineId = intent.getLongExtra(AlarmScheduler.EXTRA_ROUTINE_ID, -1L)
                        val routine = repo.routinesFlow.first().find { it.id == routineId }
                        if (routine != null && routine.isEnabled) {
                            if (prefs.notificationsEnabled) {
                                NotificationHelper.showReminderNotification(
                                    context = context,
                                    notificationId = 11000 + routineId.toInt(),
                                    title = "Upcoming Routine: ${routine.title}",
                                    body = "Starts at ${DateTimeHelper.formatMinutesOfDay(routine.startMinutesOfDay, prefs.use24HourFormat)}"
                                )
                            }
                            if (routine.voiceAnnouncementEnabled) {
                                val bnText = if (routine.reminderOffsetMinutes > 0) {
                                    "আগামী ${DateTimeHelper.toBengaliNumber(routine.reminderOffsetMinutes)} মিনিটের মধ্যে তোমার কাজ শুরু হবে: ${routine.title}।"
                                } else {
                                    "এখন তোমার ${routine.title} করার সময়।"
                                }
                                val enText = if (routine.reminderOffsetMinutes > 0) {
                                    "Your next activity ${routine.title} starts in ${routine.reminderOffsetMinutes} minutes."
                                } else {
                                    "Time to start ${routine.title}."
                                }
                                app.voiceEngine.speakBilingual(bnText, enText, prefs)
                            }
                            if (routine.repeatFrequency != RepeatFrequency.ONCE.name) {
                                scheduler.scheduleRoutineReminder(routine)
                            }
                        }
                    }

                    AlarmScheduler.ACTION_MORNING_BRIEFING -> {
                        if (prefs.morningBriefingEnabled) {
                            val todayRoutines = repo.getRoutinesForToday()
                            val activeReminders = repo.getActiveRemindersOnce()
                            val (bn, en) = BilingualVoiceEngine.buildMorningBriefingMessages(
                                routines = todayRoutines,
                                studyGoalMinutes = prefs.dailyStudyGoalMinutes,
                                activeReminderCount = activeReminders.size,
                                includeTasks = prefs.morningIncludeTasks,
                                includeStudyGoal = prefs.morningIncludeStudyGoal,
                                includeReminders = prefs.morningIncludeReminders
                            )
                            NotificationHelper.showReminderNotification(
                                context = context,
                                notificationId = 15001,
                                title = "R8 Morning Briefing",
                                body = en
                            )
                            app.voiceEngine.speakBilingual(bn, en, prefs)
                            scheduler.scheduleDailyBriefing(true, true, prefs.morningBriefingHour, prefs.morningBriefingMinute)
                        }
                    }

                    AlarmScheduler.ACTION_NIGHT_SUMMARY -> {
                        if (prefs.nightSummaryEnabled) {
                            val today = DateTimeHelper.currentEpochDay()
                            repo.syncTodayActivitySnapshot(today)
                            val activity = repo.dailyActivitiesFlow.first().find { it.dateEpochDay == today }
                            val todayRoutines = repo.getRoutinesForToday()
                            val total = activity?.totalTasks ?: todayRoutines.size
                            val completed = activity?.completedTasks ?: 0
                            val studyMins = activity?.studyMinutes ?: 0
                            val tomorrowRoutines = repo.getRoutinesForToday(System.currentTimeMillis() + 86_400_000L)

                            val (bn, en) = BilingualVoiceEngine.buildNightSummaryMessages(
                                totalTasks = total,
                                completedTasks = completed,
                                studyMinutes = studyMins,
                                tomorrowFirstRoutine = tomorrowRoutines.firstOrNull()
                            )
                            NotificationHelper.showReminderNotification(
                                context = context,
                                notificationId = 15002,
                                title = "R8 Night Summary",
                                body = en
                            )
                            app.voiceEngine.speakBilingual(bn, en, prefs)
                            scheduler.scheduleDailyBriefing(false, true, prefs.nightSummaryHour, prefs.nightSummaryMinute)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling alarm/reminder broadcast", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
