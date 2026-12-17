package com.example.data.backup

import com.example.data.local.R8Database
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.VoiceMode
import com.example.data.local.entity.AlarmSoundType
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(
    private val database: R8Database,
    private val settingsDataStore: SettingsDataStore
) {
    suspend fun exportToJson(): String {
        val root = JSONObject()
        root.put("app", "R8 Daily Assistant")
        root.put("developer", "RAFI HASAN")
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        // Routines
        val routinesArr = JSONArray()
        database.routineDao().getAllRoutinesOnce().forEach { r ->
            routinesArr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("notes", r.notes)
                put("category", r.category)
                put("startMinutesOfDay", r.startMinutesOfDay)
                put("endMinutesOfDay", r.endMinutesOfDay)
                put("repeatDaysMask", r.repeatDaysMask)
                put("repeatFrequency", r.repeatFrequency)
                if (r.scheduledDateEpochDay != null) put("scheduledDateEpochDay", r.scheduledDateEpochDay)
                put("reminderOffsetMinutes", r.reminderOffsetMinutes)
                put("priority", r.priority)
                put("isEnabled", r.isEnabled)
                put("voiceAnnouncementEnabled", r.voiceAnnouncementEnabled)
            })
        }
        root.put("routines", routinesArr)

        // Alarms
        val alarmsArr = JSONArray()
        database.alarmDao().getAllAlarmsOnce().forEach { a ->
            alarmsArr.put(JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("hour", a.hour)
                put("minute", a.minute)
                put("repeatDaysMask", a.repeatDaysMask)
                put("repeatType", a.repeatType)
                put("isEnabled", a.isEnabled)
                put("snoozeMinutes", a.snoozeMinutes)
                put("soundType", a.soundType)
                put("voiceAnnouncementEnabled", a.voiceAnnouncementEnabled)
                put("customVoiceMessage", a.customVoiceMessage)
                put("voiceVolume", a.voiceVolume.toDouble())
                put("speechSpeed", a.speechSpeed.toDouble())
                put("preAlarmMinutes", a.preAlarmMinutes)
                put("isUltraProSelfie", a.isUltraProSelfie)
            })
        }
        root.put("alarms", alarmsArr)

        // Reminders
        val remindersArr = JSONArray()
        database.reminderDao().getAllRemindersOnce().forEach { rem ->
            remindersArr.put(JSONObject().apply {
                put("id", rem.id)
                put("title", rem.title)
                put("message", rem.message)
                put("customAnnouncementText", rem.customAnnouncementText)
                put("triggerTimeMillis", rem.triggerTimeMillis)
                put("repeatIntervalMinutes", rem.repeatIntervalMinutes)
                put("priority", rem.priority)
                put("advanceMinutes", rem.advanceMinutes)
                put("isEnabled", rem.isEnabled)
                put("isCompleted", rem.isCompleted)
            })
        }
        root.put("reminders", remindersArr)

        // Study Subjects
        val subjectsArr = JSONArray()
        database.studyDao().getSubjectsOnce().forEach { s ->
            subjectsArr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("iconKey", s.iconKey)
                if (s.examDateEpochDay != null) put("examDateEpochDay", s.examDateEpochDay)
                put("targetMinutesPerDay", s.targetMinutesPerDay)
                put("totalChapters", s.totalChapters)
                put("completedChapters", s.completedChapters)
                put("colorHex", s.colorHex)
            })
        }
        root.put("studySubjects", subjectsArr)

        // Study Sessions
        val sessionsArr = JSONArray()
        database.studyDao().getSessionsOnce().forEach { ss ->
            sessionsArr.put(JSONObject().apply {
                put("subjectId", ss.subjectId)
                put("subjectName", ss.subjectName)
                put("durationMinutes", ss.durationMinutes)
                put("breakMinutes", ss.breakMinutes)
                put("mode", ss.mode)
                put("completedAtMillis", ss.completedAtMillis)
                put("notes", ss.notes)
            })
        }
        root.put("studySessions", sessionsArr)

        // Completed Tasks
        val tasksArr = JSONArray()
        database.activityLogDao().getAllCompletedTasksOnce().forEach { t ->
            tasksArr.put(JSONObject().apply {
                put("routineId", t.routineId)
                put("routineTitle", t.routineTitle)
                put("category", t.category)
                put("dateEpochDay", t.dateEpochDay)
                put("status", t.status)
                put("completedAtMillis", t.completedAtMillis)
                put("durationMinutes", t.durationMinutes)
            })
        }
        root.put("completedTasks", tasksArr)

        // Daily Activity
        val dailyArr = JSONArray()
        database.activityLogDao().getDailyActivitiesOnce().forEach { d ->
            dailyArr.put(JSONObject().apply {
                put("dateEpochDay", d.dateEpochDay)
                put("totalTasks", d.totalTasks)
                put("completedTasks", d.completedTasks)
                put("skippedTasks", d.skippedTasks)
                put("missedTasks", d.missedTasks)
                put("studyMinutes", d.studyMinutes)
            })
        }
        root.put("dailyActivities", dailyArr)

        // Settings
        val prefs = settingsDataStore.preferencesFlow.first()
        root.put("settings", JSONObject().apply {
            put("appLanguage", prefs.appLanguage.name)
            put("voiceMode", prefs.voiceMode.name)
            put("voiceSpeed", prefs.voiceSpeed.toDouble())
            put("voicePitch", prefs.voicePitch.toDouble())
            put("voiceVolume", prefs.voiceVolume.toDouble())
            put("defaultAlarmSound", prefs.defaultAlarmSound.name)
            put("notificationsEnabled", prefs.notificationsEnabled)
            put("preAlarmNotificationsEnabled", prefs.preAlarmNotificationsEnabled)
            put("morningBriefingEnabled", prefs.morningBriefingEnabled)
            put("morningBriefingHour", prefs.morningBriefingHour)
            put("morningBriefingMinute", prefs.morningBriefingMinute)
            put("nightSummaryEnabled", prefs.nightSummaryEnabled)
            put("nightSummaryHour", prefs.nightSummaryHour)
            put("nightSummaryMinute", prefs.nightSummaryMinute)
            put("use24HourFormat", prefs.use24HourFormat)
            put("useDarkTheme", prefs.useDarkTheme)
            put("hapticFeedbackEnabled", prefs.hapticFeedbackEnabled)
            put("showBengaliDate", prefs.showBengaliDate)
            put("dailyStudyGoalMinutes", prefs.dailyStudyGoalMinutes)
        })

        return root.toString(2)
    }

    suspend fun importFromJson(jsonString: String): Result<Int> = runCatching {
        val root = JSONObject(jsonString)
        var restoredCount = 0

        if (root.has("routines")) {
            val arr = root.getJSONArray("routines")
            database.routineDao().deleteAllRoutines()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.routineDao().insertRoutine(
                    RoutineEntity(
                        id = obj.optLong("id", 0L),
                        title = obj.getString("title"),
                        notes = obj.optString("notes", ""),
                        category = obj.optString("category", "STUDY"),
                        startMinutesOfDay = obj.getInt("startMinutesOfDay"),
                        endMinutesOfDay = obj.getInt("endMinutesOfDay"),
                        repeatDaysMask = obj.optInt("repeatDaysMask", 127),
                        repeatFrequency = obj.optString("repeatFrequency", "DAILY"),
                        scheduledDateEpochDay = if (obj.has("scheduledDateEpochDay")) obj.getLong("scheduledDateEpochDay") else null,
                        reminderOffsetMinutes = obj.optInt("reminderOffsetMinutes", 10),
                        priority = obj.optString("priority", "MEDIUM"),
                        isEnabled = obj.optBoolean("isEnabled", true),
                        voiceAnnouncementEnabled = obj.optBoolean("voiceAnnouncementEnabled", true)
                    )
                )
                restoredCount++
            }
        }

        if (root.has("alarms")) {
            val arr = root.getJSONArray("alarms")
            database.alarmDao().deleteAllAlarms()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.alarmDao().insertAlarm(
                    AlarmEntity(
                        id = obj.optLong("id", 0L),
                        title = obj.getString("title"),
                        hour = obj.getInt("hour"),
                        minute = obj.getInt("minute"),
                        repeatDaysMask = obj.optInt("repeatDaysMask", 0),
                        repeatType = obj.optString("repeatType", "DAILY"),
                        isEnabled = obj.optBoolean("isEnabled", true),
                        snoozeMinutes = obj.optInt("snoozeMinutes", 10),
                        soundType = obj.optString("soundType", AlarmSoundType.SYSTEM_DEFAULT.name),
                        voiceAnnouncementEnabled = obj.optBoolean("voiceAnnouncementEnabled", true),
                        customVoiceMessage = obj.optString("customVoiceMessage", ""),
                        voiceVolume = obj.optDouble("voiceVolume", 0.95).toFloat(),
                        speechSpeed = obj.optDouble("speechSpeed", 1.0).toFloat(),
                        preAlarmMinutes = obj.optInt("preAlarmMinutes", 10),
                        isUltraProSelfie = obj.optBoolean("isUltraProSelfie", false)
                    )
                )
                restoredCount++
            }
        }

        if (root.has("reminders")) {
            val arr = root.getJSONArray("reminders")
            database.reminderDao().deleteAllReminders()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.reminderDao().insertReminder(
                    ReminderEntity(
                        id = obj.optLong("id", 0L),
                        title = obj.getString("title"),
                        message = obj.optString("message", ""),
                        customAnnouncementText = obj.optString("customAnnouncementText", ""),
                        triggerTimeMillis = obj.getLong("triggerTimeMillis"),
                        repeatIntervalMinutes = obj.optInt("repeatIntervalMinutes", 0),
                        priority = obj.optString("priority", "MEDIUM"),
                        advanceMinutes = obj.optInt("advanceMinutes", 0),
                        isEnabled = obj.optBoolean("isEnabled", true),
                        isCompleted = obj.optBoolean("isCompleted", false)
                    )
                )
                restoredCount++
            }
        }

        if (root.has("studySubjects")) {
            val arr = root.getJSONArray("studySubjects")
            database.studyDao().deleteAllSubjects()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.studyDao().insertSubject(
                    StudySubjectEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.getString("name"),
                        iconKey = obj.optString("iconKey", "science"),
                        examDateEpochDay = if (obj.has("examDateEpochDay")) obj.getLong("examDateEpochDay") else null,
                        targetMinutesPerDay = obj.optInt("targetMinutesPerDay", 60),
                        totalChapters = obj.optInt("totalChapters", 10),
                        completedChapters = obj.optInt("completedChapters", 0),
                        colorHex = obj.optLong("colorHex", 0xFF00F5FF)
                    )
                )
                restoredCount++
            }
        }

        if (root.has("studySessions")) {
            val arr = root.getJSONArray("studySessions")
            database.studyDao().deleteAllSessions()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.studyDao().insertSession(
                    StudySessionEntity(
                        subjectId = obj.optLong("subjectId", 0L),
                        subjectName = obj.getString("subjectName"),
                        durationMinutes = obj.getInt("durationMinutes"),
                        breakMinutes = obj.optInt("breakMinutes", 5),
                        mode = obj.optString("mode", "POMODORO"),
                        completedAtMillis = obj.optLong("completedAtMillis", System.currentTimeMillis()),
                        notes = obj.optString("notes", "")
                    )
                )
                restoredCount++
            }
        }

        if (root.has("completedTasks")) {
            val arr = root.getJSONArray("completedTasks")
            database.activityLogDao().deleteAllCompletedTasks()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.activityLogDao().insertCompletedTask(
                    CompletedTaskEntity(
                        routineId = obj.getLong("routineId"),
                        routineTitle = obj.optString("routineTitle", ""),
                        category = obj.optString("category", "STUDY"),
                        dateEpochDay = obj.getLong("dateEpochDay"),
                        status = obj.optString("status", "COMPLETED"),
                        completedAtMillis = obj.optLong("completedAtMillis", System.currentTimeMillis()),
                        durationMinutes = obj.optInt("durationMinutes", 30)
                    )
                )
                restoredCount++
            }
        }

        if (root.has("dailyActivities")) {
            val arr = root.getJSONArray("dailyActivities")
            database.activityLogDao().deleteAllDailyActivities()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                database.activityLogDao().upsertDailyActivity(
                    DailyActivityEntity(
                        dateEpochDay = obj.getLong("dateEpochDay"),
                        totalTasks = obj.optInt("totalTasks", 0),
                        completedTasks = obj.optInt("completedTasks", 0),
                        skippedTasks = obj.optInt("skippedTasks", 0),
                        missedTasks = obj.optInt("missedTasks", 0),
                        studyMinutes = obj.optInt("studyMinutes", 0)
                    )
                )
            }
        }

        if (root.has("settings")) {
            val s = root.getJSONObject("settings")
            settingsDataStore.updatePreferences { cur: UserPreferences ->
                cur.copy(
                    appLanguage = runCatching { AppLanguage.valueOf(s.optString("appLanguage", cur.appLanguage.name)) }.getOrDefault(cur.appLanguage),
                    voiceMode = runCatching { VoiceMode.valueOf(s.optString("voiceMode", cur.voiceMode.name)) }.getOrDefault(cur.voiceMode),
                    voiceSpeed = s.optDouble("voiceSpeed", cur.voiceSpeed.toDouble()).toFloat(),
                    voicePitch = s.optDouble("voicePitch", cur.voicePitch.toDouble()).toFloat(),
                    voiceVolume = s.optDouble("voiceVolume", cur.voiceVolume.toDouble()).toFloat(),
                    defaultAlarmSound = runCatching { AlarmSoundType.valueOf(s.optString("defaultAlarmSound", cur.defaultAlarmSound.name)) }.getOrDefault(cur.defaultAlarmSound),
                    notificationsEnabled = s.optBoolean("notificationsEnabled", cur.notificationsEnabled),
                    preAlarmNotificationsEnabled = s.optBoolean("preAlarmNotificationsEnabled", cur.preAlarmNotificationsEnabled),
                    morningBriefingEnabled = s.optBoolean("morningBriefingEnabled", cur.morningBriefingEnabled),
                    morningBriefingHour = s.optInt("morningBriefingHour", cur.morningBriefingHour),
                    morningBriefingMinute = s.optInt("morningBriefingMinute", cur.morningBriefingMinute),
                    nightSummaryEnabled = s.optBoolean("nightSummaryEnabled", cur.nightSummaryEnabled),
                    nightSummaryHour = s.optInt("nightSummaryHour", cur.nightSummaryHour),
                    nightSummaryMinute = s.optInt("nightSummaryMinute", cur.nightSummaryMinute),
                    use24HourFormat = s.optBoolean("use24HourFormat", cur.use24HourFormat),
                    useDarkTheme = s.optBoolean("useDarkTheme", cur.useDarkTheme),
                    hapticFeedbackEnabled = s.optBoolean("hapticFeedbackEnabled", cur.hapticFeedbackEnabled),
                    showBengaliDate = s.optBoolean("showBengaliDate", cur.showBengaliDate),
                    dailyStudyGoalMinutes = s.optInt("dailyStudyGoalMinutes", cur.dailyStudyGoalMinutes)
                )
            }
        }
        restoredCount
    }
}
