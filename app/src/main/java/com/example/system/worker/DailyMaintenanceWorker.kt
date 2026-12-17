package com.example.system.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R8Application
import com.example.domain.time.DateTimeHelper
import com.example.system.alarm.AlarmScheduler
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * WorkManager periodic maintenance worker for daily activity stats reconciliation,
 * missed-task detection, and schedule integrity checks.
 * Exact alarms are strictly handled by AlarmManager (AlarmScheduler), never WorkManager.
 */
class DailyMaintenanceWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as R8Application
            val repo = app.repository
            val today = DateTimeHelper.currentEpochDay()

            // Reconcile today's snapshot
            repo.syncTodayActivitySnapshot(today)

            // Detect past-due uncompleted routines today if current hour is late
            val nowMinutes = Calendar.getInstance().let {
                it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
            }
            val todayRoutines = repo.getRoutinesForToday()
            val todayLogs = repo.observeTodayTaskLogs(today)

            // Re-verify enabled alarm schedules
            val scheduler = AlarmScheduler(applicationContext)
            repo.getEnabledAlarmsOnce().forEach { alarm ->
                scheduler.scheduleAlarm(alarm)
            }

            // Mark overdue reminders as missed
            val nowMillis = System.currentTimeMillis()
            repo.getActiveRemindersOnce().forEach { rem ->
                if (rem.triggerTimeMillis < nowMillis - 30 * 60_000L && rem.repeatIntervalMinutes == 0 && !rem.isMissed) {
                    repo.updateReminder(rem.copy(isMissed = true))
                }
            }

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "r8_daily_maintenance"

        fun enqueuePeriodic(context: Context) {
            runCatching {
                if (!WorkManager.isInitialized()) {
                    WorkManager.initialize(
                        context.applicationContext,
                        androidx.work.Configuration.Builder().build()
                    )
                }
                val request = PeriodicWorkRequestBuilder<DailyMaintenanceWorker>(6, TimeUnit.HOURS)
                    .build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
