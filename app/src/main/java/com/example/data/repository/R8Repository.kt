package com.example.data.repository

import com.example.data.local.R8Database
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RepeatFrequency
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserPreferences
import com.example.domain.time.DateTimeHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.Calendar

class R8Repository(
    private val database: R8Database,
    private val settingsDataStore: SettingsDataStore
) {
    val routinesFlow: Flow<List<RoutineEntity>> = database.routineDao().observeAllRoutines()
    val alarmsFlow: Flow<List<AlarmEntity>> = database.alarmDao().observeAllAlarms()
    val remindersFlow: Flow<List<ReminderEntity>> = database.reminderDao().observeAllReminders()
    val subjectsFlow: Flow<List<StudySubjectEntity>> = database.studyDao().observeSubjects()
    val sessionsFlow: Flow<List<StudySessionEntity>> = database.studyDao().observeSessions()
    val allCompletedTasksFlow: Flow<List<CompletedTaskEntity>> = database.activityLogDao().observeAllCompletedTasks()
    val dailyActivitiesFlow: Flow<List<DailyActivityEntity>> = database.activityLogDao().observeDailyActivities()
    val preferencesFlow: Flow<UserPreferences> = settingsDataStore.preferencesFlow

    fun observeTodayTaskLogs(epochDay: Long = DateTimeHelper.currentEpochDay()): Flow<List<CompletedTaskEntity>> =
        database.activityLogDao().observeCompletedTasksForDay(epochDay)

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        settingsDataStore.updatePreferences(transform)
        val updated = settingsDataStore.preferencesFlow.first()
        database.settingsDao().upsertSettingsSnapshot(
            UserSettingsEntity(
                appLanguage = updated.appLanguage.name,
                voiceMode = updated.voiceMode.name,
                voiceSpeed = updated.voiceSpeed,
                voicePitch = updated.voicePitch,
                voiceVolume = updated.voiceVolume,
                defaultAlarmSound = updated.defaultAlarmSound.name,
                notificationsEnabled = updated.notificationsEnabled,
                preAlarmNotificationsEnabled = updated.preAlarmNotificationsEnabled,
                morningBriefingEnabled = updated.morningBriefingEnabled,
                morningBriefingHour = updated.morningBriefingHour,
                morningBriefingMinute = updated.morningBriefingMinute,
                morningIncludeTasks = updated.morningIncludeTasks,
                morningIncludeStudyGoal = updated.morningIncludeStudyGoal,
                morningIncludeReminders = updated.morningIncludeReminders,
                nightSummaryEnabled = updated.nightSummaryEnabled,
                nightSummaryHour = updated.nightSummaryHour,
                nightSummaryMinute = updated.nightSummaryMinute,
                use24HourFormat = updated.use24HourFormat,
                useDarkTheme = updated.useDarkTheme,
                hapticFeedbackEnabled = updated.hapticFeedbackEnabled,
                showBengaliDate = updated.showBengaliDate,
                dailyStudyGoalMinutes = updated.dailyStudyGoalMinutes,
                aiCloudEnabled = updated.aiCloudEnabled
            )
        )
    }

    // Routine operations
    suspend fun getRoutinesForToday(timeMillis: Long = System.currentTimeMillis()): List<RoutineEntity> {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val todayEpoch = DateTimeHelper.currentEpochDay(timeMillis)
        return database.routineDao().getAllRoutinesOnce().filter { routine ->
            isRoutineScheduledForCalendar(routine, cal, todayEpoch)
        }
    }

    fun isRoutineScheduledForCalendar(
        routine: RoutineEntity,
        cal: Calendar = Calendar.getInstance(),
        epochDay: Long = DateTimeHelper.epochDayFromCalendar(cal)
    ): Boolean {
        if (!routine.isEnabled) return false
        return when (routine.repeatFrequency) {
            RepeatFrequency.ONCE.name -> routine.scheduledDateEpochDay == null || routine.scheduledDateEpochDay == epochDay
            RepeatFrequency.DAILY.name -> true
            else -> DateTimeHelper.isDayIncludedInMask(routine.repeatDaysMask, cal)
        }
    }

    suspend fun saveRoutine(routine: RoutineEntity): Long {
        val id = database.routineDao().insertRoutine(routine)
        syncTodayActivitySnapshot()
        return id
    }

    suspend fun duplicateRoutine(routine: RoutineEntity): Long {
        val copy = routine.copy(
            id = 0L,
            title = "${routine.title} (Copy)",
            createdAtMillis = System.currentTimeMillis()
        )
        return saveRoutine(copy)
    }

    suspend fun deleteRoutine(routine: RoutineEntity) {
        database.routineDao().deleteRoutine(routine)
        syncTodayActivitySnapshot()
    }

    suspend fun markRoutineStatus(routine: RoutineEntity, status: String, epochDay: Long = DateTimeHelper.currentEpochDay()) {
        val existing = database.activityLogDao().getTaskLog(routine.id, epochDay)
        if (existing != null && existing.status == status) {
            database.activityLogDao().deleteTaskLog(routine.id, epochDay)
        } else {
            val duration = (routine.endMinutesOfDay - routine.startMinutesOfDay).coerceAtLeast(15)
            database.activityLogDao().insertCompletedTask(
                CompletedTaskEntity(
                    id = existing?.id ?: 0L,
                    routineId = routine.id,
                    routineTitle = routine.title,
                    category = routine.category,
                    dateEpochDay = epochDay,
                    status = status,
                    completedAtMillis = System.currentTimeMillis(),
                    durationMinutes = duration
                )
            )
        }
        syncTodayActivitySnapshot(epochDay)
    }

    suspend fun rescheduleRoutine(routine: RoutineEntity, newStartMinutes: Int, newEndMinutes: Int) {
        database.routineDao().updateRoutine(
            routine.copy(
                startMinutesOfDay = newStartMinutes.coerceIn(0, 1439),
                endMinutesOfDay = newEndMinutes.coerceIn(1, 1440)
            )
        )
    }

    suspend fun syncTodayActivitySnapshot(epochDay: Long = DateTimeHelper.currentEpochDay()) {
        val cal = DateTimeHelper.calendarFromEpochDay(epochDay)
        val todayRoutines = database.routineDao().getAllRoutinesOnce().filter {
            isRoutineScheduledForCalendar(it, cal, epochDay)
        }
        val logs = database.activityLogDao().getAllCompletedTasksOnce().filter { it.dateEpochDay == epochDay }
        val completed = logs.count { it.status == "COMPLETED" }
        val skipped = logs.count { it.status == "SKIPPED" }
        val missed = logs.count { it.status == "MISSED" }
        val existing = database.activityLogDao().getDailyActivity(epochDay)
        val studyMins = existing?.studyMinutes ?: 0
        database.activityLogDao().upsertDailyActivity(
            DailyActivityEntity(
                dateEpochDay = epochDay,
                totalTasks = todayRoutines.size,
                completedTasks = completed,
                skippedTasks = skipped,
                missedTasks = missed,
                studyMinutes = studyMins,
                morningBriefingDone = existing?.morningBriefingDone ?: false,
                nightSummaryDone = existing?.nightSummaryDone ?: false
            )
        )
    }

    // Alarm operations
    suspend fun getEnabledAlarmsOnce(): List<AlarmEntity> = database.alarmDao().getEnabledAlarmsOnce()
    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = database.alarmDao().getAllAlarmsOnce()
    suspend fun getAlarmById(id: Long): AlarmEntity? = database.alarmDao().getAlarmById(id)

    suspend fun saveAlarm(alarm: AlarmEntity): Long = database.alarmDao().insertAlarm(alarm)

    suspend fun updateAlarm(alarm: AlarmEntity) = database.alarmDao().updateAlarm(alarm)

    suspend fun deleteAlarm(alarm: AlarmEntity) = database.alarmDao().deleteAlarm(alarm)

    // Reminder operations
    suspend fun getActiveRemindersOnce(): List<ReminderEntity> = database.reminderDao().getActiveRemindersOnce()
    suspend fun getReminderById(id: Long): ReminderEntity? = database.reminderDao().getReminderById(id)
    suspend fun saveReminder(reminder: ReminderEntity): Long = database.reminderDao().insertReminder(reminder)
    suspend fun updateReminder(reminder: ReminderEntity) = database.reminderDao().updateReminder(reminder)
    suspend fun deleteReminder(reminder: ReminderEntity) = database.reminderDao().deleteReminder(reminder)

    // Study operations
    suspend fun saveSubject(subject: StudySubjectEntity): Long = database.studyDao().insertSubject(subject)
    suspend fun updateSubject(subject: StudySubjectEntity) = database.studyDao().updateSubject(subject)
    suspend fun deleteSubject(subject: StudySubjectEntity) = database.studyDao().deleteSubject(subject)

    suspend fun logStudySession(session: StudySessionEntity) {
        database.studyDao().insertSession(session)
        val today = DateTimeHelper.currentEpochDay()
        val existing = database.activityLogDao().getDailyActivity(today) ?: DailyActivityEntity(dateEpochDay = today)
        database.activityLogDao().upsertDailyActivity(
            existing.copy(studyMinutes = existing.studyMinutes + session.durationMinutes)
        )
    }
}
