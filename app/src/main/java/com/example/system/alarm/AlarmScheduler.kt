package com.example.system.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.MainActivity
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.AlarmRepeatType
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RoutineEntity
import com.example.domain.time.DateTimeHelper
import java.util.Calendar

private const val TAG = "AlarmScheduler"

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.example.r8.ACTION_ALARM_TRIGGER"
        const val ACTION_PRE_ALARM = "com.example.r8.ACTION_PRE_ALARM"
        const val ACTION_REMINDER_TRIGGER = "com.example.r8.ACTION_REMINDER_TRIGGER"
        const val ACTION_ROUTINE_REMINDER = "com.example.r8.ACTION_ROUTINE_REMINDER"
        const val ACTION_MORNING_BRIEFING = "com.example.r8.ACTION_MORNING_BRIEFING"
        const val ACTION_NIGHT_SUMMARY = "com.example.r8.ACTION_NIGHT_SUMMARY"
        const val ACTION_SNOOZE = "com.example.r8.ACTION_SNOOZE"
        const val ACTION_DISMISS = "com.example.r8.ACTION_DISMISS"

        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_TRIGGER_KEY = "extra_trigger_key"
        const val EXTRA_TITLE = "extra_title"

        private const val REQ_CODE_MORNING_BRIEFING = 990_001
        private const val REQ_CODE_NIGHT_SUMMARY = 990_002
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun computeNextTriggerMillis(alarm: AlarmEntity, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (!alarm.isEnabled) return null
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
        }

        if (alarm.repeatType == AlarmRepeatType.ONCE.name || alarm.repeatDaysMask == 0) {
            if (cal.timeInMillis <= nowMillis) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            val targetEpoch = DateTimeHelper.epochDayFromCalendar(cal)
            if (alarm.skipNextEpochDay == targetEpoch) {
                return null
            }
            return cal.timeInMillis
        }

        // Repeating alarm: scan up to 8 days to find next matching active day not skipped
        for (offset in 0..8) {
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            if (candidate.timeInMillis <= nowMillis) continue
            if (!DateTimeHelper.isDayIncludedInMask(alarm.repeatDaysMask, candidate)) continue
            val candidateEpoch = DateTimeHelper.epochDayFromCalendar(candidate)
            if (alarm.skipNextEpochDay == candidateEpoch) continue
            return candidate.timeInMillis
        }
        return null
    }

    fun scheduleAlarm(alarm: AlarmEntity) {
        cancelAlarm(alarm.id)
        if (!alarm.isEnabled) return

        val triggerAt = computeNextTriggerMillis(alarm) ?: return
        val triggerKey = "alarm_${alarm.id}_$triggerAt"

        val mainIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_TRIGGER_KEY, triggerKey)
            putExtra(EXTRA_TITLE, alarm.title)
        }
        val mainPending = PendingIntent.getBroadcast(
            context,
            mainRequestCode(alarm.id),
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showAppIntent = PendingIntent.getActivity(
            context,
            mainRequestCode(alarm.id) + 50000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactOrAlarmClock(triggerAt, mainPending, showAppIntent)
        Log.d(TAG, "Scheduled alarm id=${alarm.id} '${alarm.title}' for $triggerAt")

        // Pre-alarm notification
        if (alarm.preAlarmMinutes > 0) {
            val preTriggerAt = triggerAt - alarm.preAlarmMinutes * 60_000L
            if (preTriggerAt > System.currentTimeMillis() + 5_000L) {
                val preIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
                    action = ACTION_PRE_ALARM
                    putExtra(EXTRA_ALARM_ID, alarm.id)
                    putExtra(EXTRA_TRIGGER_KEY, "pre_${alarm.id}_$triggerAt")
                    putExtra(EXTRA_TITLE, alarm.title)
                }
                val prePending = PendingIntent.getBroadcast(
                    context,
                    preRequestCode(alarm.id),
                    preIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleExactAllowWhileIdle(preTriggerAt, prePending)
            }
        }
    }

    fun scheduleSnooze(alarmId: Long, title: String, snoozeMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_ALARM_TRIGGER
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_TRIGGER_KEY, "snooze_${alarmId}_$triggerAt")
            putExtra(EXTRA_TITLE, "$title (Snoozed)")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            snoozeRequestCode(alarmId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showAppIntent = PendingIntent.getActivity(
            context,
            mainRequestCode(alarmId) + 50000,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrAlarmClock(triggerAt, pi, showAppIntent)
    }

    fun cancelAlarm(alarmId: Long) {
        listOf(mainRequestCode(alarmId), preRequestCode(alarmId), snoozeRequestCode(alarmId)).forEach { reqCode ->
            val intent = Intent(context, AlarmTriggerReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun scheduleReminder(reminder: ReminderEntity) {
        cancelReminder(reminder.id)
        if (!reminder.isEnabled || reminder.isCompleted) return

        val effectiveTrigger = reminder.triggerTimeMillis - (reminder.advanceMinutes * 60_000L)
        if (effectiveTrigger <= System.currentTimeMillis()) return

        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_REMINDER_TRIGGER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_TRIGGER_KEY, "rem_${reminder.id}_$effectiveTrigger")
            putExtra(EXTRA_TITLE, reminder.title)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminderRequestCode(reminder.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactAllowWhileIdle(effectiveTrigger, pi)
    }

    fun cancelReminder(reminderId: Long) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reminderRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleRoutineReminder(routine: RoutineEntity) {
        cancelRoutineReminder(routine.id)
        if (!routine.isEnabled) return

        val now = System.currentTimeMillis()
        val reminderMin = (routine.startMinutesOfDay - routine.reminderOffsetMinutes).coerceAtLeast(0)
        val baseCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, reminderMin / 60)
            set(Calendar.MINUTE, reminderMin % 60)
        }

        val targetCal: Calendar? = if (routine.repeatFrequency == com.example.data.local.entity.RepeatFrequency.ONCE.name) {
            val epoch = routine.scheduledDateEpochDay
            if (epoch != null) {
                val c = Calendar.getInstance().apply {
                    timeInMillis = java.util.concurrent.TimeUnit.DAYS.toMillis(epoch) + 12 * 3600_000L
                    set(Calendar.HOUR_OF_DAY, reminderMin / 60)
                    set(Calendar.MINUTE, reminderMin % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis > now) c else null
            } else {
                if (baseCal.timeInMillis <= now) baseCal.add(Calendar.DAY_OF_YEAR, 1)
                baseCal
            }
        } else {
            var found: Calendar? = null
            for (offset in 0..8) {
                val candidate = (baseCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                if (candidate.timeInMillis <= now) continue
                if (!DateTimeHelper.isDayIncludedInMask(routine.repeatDaysMask, candidate)) continue
                found = candidate
                break
            }
            found
        }

        val triggerAt = targetCal?.timeInMillis ?: return
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = ACTION_ROUTINE_REMINDER
            putExtra(EXTRA_ROUTINE_ID, routine.id)
            putExtra(EXTRA_TRIGGER_KEY, "routine_${routine.id}_$triggerAt")
            putExtra(EXTRA_TITLE, routine.title)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            routineRequestCode(routine.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactAllowWhileIdle(triggerAt, pi)
    }

    fun cancelRoutineReminder(routineId: Long) {
        val intent = Intent(context, AlarmTriggerReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            routineRequestCode(routineId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleDailyBriefing(isMorning: Boolean, enabled: Boolean, hour: Int, minute: Int) {
        val reqCode = if (isMorning) REQ_CODE_MORNING_BRIEFING else REQ_CODE_NIGHT_SUMMARY
        val actionName = if (isMorning) ACTION_MORNING_BRIEFING else ACTION_NIGHT_SUMMARY

        val cancelPi = PendingIntent.getBroadcast(
            context,
            reqCode,
            Intent(context, AlarmTriggerReceiver::class.java).apply { action = actionName },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (cancelPi != null) {
            alarmManager.cancel(cancelPi)
            cancelPi.cancel()
        }
        if (!enabled) return

        val cal = Calendar.getInstance().apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = actionName
            putExtra(EXTRA_TRIGGER_KEY, "${actionName}_${cal.timeInMillis}")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactAllowWhileIdle(cal.timeInMillis, pi)
    }

    private fun scheduleExactOrAlarmClock(
        triggerAtMillis: Long,
        operation: PendingIntent,
        showIntent: PendingIntent
    ) {
        if (canScheduleExactAlarms()) {
            try {
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(info, operation)
                return
            } catch (se: SecurityException) {
                Log.w(TAG, "Exact alarm permission missing; falling back to inexact Doze-safe alarm", se)
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
    }

    private fun scheduleExactAllowWhileIdle(triggerAtMillis: Long, operation: PendingIntent) {
        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                return
            } catch (se: SecurityException) {
                Log.w(TAG, "Exact alarm permission missing for reminder; falling back", se)
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
    }

    private fun mainRequestCode(alarmId: Long): Int = (alarmId.toInt() * 10) + 1
    private fun preRequestCode(alarmId: Long): Int = (alarmId.toInt() * 10) + 2
    private fun snoozeRequestCode(alarmId: Long): Int = (alarmId.toInt() * 10) + 3
    private fun reminderRequestCode(reminderId: Long): Int = 200_000 + reminderId.toInt()
    private fun routineRequestCode(routineId: Long): Int = 400_000 + routineId.toInt()
}
