package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.entity.AlarmSoundType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "r8_settings")

enum class AppLanguage(val code: String, val labelEn: String, val labelBn: String) {
    BENGALI("bn", "Bengali", "বাংলা"),
    ENGLISH("en", "English", "English")
}

enum class VoiceMode(val labelEn: String, val labelBn: String) {
    BENGALI_ONLY("Bengali Only", "শুধু বাংলা"),
    ENGLISH_ONLY("English Only", "শুধু ইংরেজি"),
    BILINGUAL("Bengali + English", "বাংলা + ইংরেজি"),
    AUTO("Automatic", "স্বয়ংক্রিয়")
}

data class UserPreferences(
    val appLanguage: AppLanguage = AppLanguage.BENGALI,
    val voiceMode: VoiceMode = VoiceMode.BILINGUAL,
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val voiceVolume: Float = 0.9f,
    val defaultAlarmSound: AlarmSoundType = AlarmSoundType.SYSTEM_DEFAULT,
    val notificationsEnabled: Boolean = true,
    val preAlarmNotificationsEnabled: Boolean = true,
    val morningBriefingEnabled: Boolean = true,
    val morningBriefingHour: Int = 6,
    val morningBriefingMinute: Int = 30,
    val morningIncludeTasks: Boolean = true,
    val morningIncludeStudyGoal: Boolean = true,
    val morningIncludeReminders: Boolean = true,
    val nightSummaryEnabled: Boolean = true,
    val nightSummaryHour: Int = 22,
    val nightSummaryMinute: Int = 0,
    val use24HourFormat: Boolean = false,
    val useDarkTheme: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val showBengaliDate: Boolean = true,
    val dailyStudyGoalMinutes: Int = 180,
    val aiCloudEnabled: Boolean = true,
    val privacyStoreVoiceHistory: Boolean = true
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val VOICE_MODE = stringPreferencesKey("voice_mode")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val ALARM_SOUND = stringPreferencesKey("default_alarm_sound")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val PRE_ALARM_NOTIFICATIONS = booleanPreferencesKey("pre_alarm_notifications")
        val MORNING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
        val MORNING_HOUR = intPreferencesKey("morning_briefing_hour")
        val MORNING_MINUTE = intPreferencesKey("morning_briefing_minute")
        val MORNING_TASKS = booleanPreferencesKey("morning_include_tasks")
        val MORNING_STUDY = booleanPreferencesKey("morning_include_study")
        val MORNING_REMINDERS = booleanPreferencesKey("morning_include_reminders")
        val NIGHT_ENABLED = booleanPreferencesKey("night_summary_enabled")
        val NIGHT_HOUR = intPreferencesKey("night_summary_hour")
        val NIGHT_MINUTE = intPreferencesKey("night_summary_minute")
        val USE_24H = booleanPreferencesKey("use_24h_format")
        val USE_DARK_THEME = booleanPreferencesKey("use_dark_theme")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SHOW_BENGALI_DATE = booleanPreferencesKey("show_bengali_date")
        val DAILY_STUDY_GOAL = intPreferencesKey("daily_study_goal_minutes")
        val AI_CLOUD_ENABLED = booleanPreferencesKey("ai_cloud_enabled")
        val PRIVACY_VOICE_HISTORY = booleanPreferencesKey("privacy_store_voice_history")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            appLanguage = prefs[Keys.APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.BENGALI,
            voiceMode = prefs[Keys.VOICE_MODE]?.let { runCatching { VoiceMode.valueOf(it) }.getOrNull() }
                ?: VoiceMode.BILINGUAL,
            voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
            voiceVolume = prefs[Keys.VOICE_VOLUME] ?: 0.9f,
            defaultAlarmSound = prefs[Keys.ALARM_SOUND]?.let { runCatching { AlarmSoundType.valueOf(it) }.getOrNull() }
                ?: AlarmSoundType.SYSTEM_DEFAULT,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            preAlarmNotificationsEnabled = prefs[Keys.PRE_ALARM_NOTIFICATIONS] ?: true,
            morningBriefingEnabled = prefs[Keys.MORNING_ENABLED] ?: true,
            morningBriefingHour = prefs[Keys.MORNING_HOUR] ?: 6,
            morningBriefingMinute = prefs[Keys.MORNING_MINUTE] ?: 30,
            morningIncludeTasks = prefs[Keys.MORNING_TASKS] ?: true,
            morningIncludeStudyGoal = prefs[Keys.MORNING_STUDY] ?: true,
            morningIncludeReminders = prefs[Keys.MORNING_REMINDERS] ?: true,
            nightSummaryEnabled = prefs[Keys.NIGHT_ENABLED] ?: true,
            nightSummaryHour = prefs[Keys.NIGHT_HOUR] ?: 22,
            nightSummaryMinute = prefs[Keys.NIGHT_MINUTE] ?: 0,
            use24HourFormat = prefs[Keys.USE_24H] ?: false,
            useDarkTheme = prefs[Keys.USE_DARK_THEME] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            showBengaliDate = prefs[Keys.SHOW_BENGALI_DATE] ?: true,
            dailyStudyGoalMinutes = prefs[Keys.DAILY_STUDY_GOAL] ?: 180,
            aiCloudEnabled = prefs[Keys.AI_CLOUD_ENABLED] ?: true,
            privacyStoreVoiceHistory = prefs[Keys.PRIVACY_VOICE_HISTORY] ?: true
        )
    }

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { prefs ->
            val current = UserPreferences(
                appLanguage = prefs[Keys.APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.BENGALI,
                voiceMode = prefs[Keys.VOICE_MODE]?.let { runCatching { VoiceMode.valueOf(it) }.getOrNull() } ?: VoiceMode.BILINGUAL,
                voiceSpeed = prefs[Keys.VOICE_SPEED] ?: 1.0f,
                voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.0f,
                voiceVolume = prefs[Keys.VOICE_VOLUME] ?: 0.9f,
                defaultAlarmSound = prefs[Keys.ALARM_SOUND]?.let { runCatching { AlarmSoundType.valueOf(it) }.getOrNull() } ?: AlarmSoundType.SYSTEM_DEFAULT,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                preAlarmNotificationsEnabled = prefs[Keys.PRE_ALARM_NOTIFICATIONS] ?: true,
                morningBriefingEnabled = prefs[Keys.MORNING_ENABLED] ?: true,
                morningBriefingHour = prefs[Keys.MORNING_HOUR] ?: 6,
                morningBriefingMinute = prefs[Keys.MORNING_MINUTE] ?: 30,
                morningIncludeTasks = prefs[Keys.MORNING_TASKS] ?: true,
                morningIncludeStudyGoal = prefs[Keys.MORNING_STUDY] ?: true,
                morningIncludeReminders = prefs[Keys.MORNING_REMINDERS] ?: true,
                nightSummaryEnabled = prefs[Keys.NIGHT_ENABLED] ?: true,
                nightSummaryHour = prefs[Keys.NIGHT_HOUR] ?: 22,
                nightSummaryMinute = prefs[Keys.NIGHT_MINUTE] ?: 0,
                use24HourFormat = prefs[Keys.USE_24H] ?: false,
                useDarkTheme = prefs[Keys.USE_DARK_THEME] ?: true,
                hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
                showBengaliDate = prefs[Keys.SHOW_BENGALI_DATE] ?: true,
                dailyStudyGoalMinutes = prefs[Keys.DAILY_STUDY_GOAL] ?: 180,
                aiCloudEnabled = prefs[Keys.AI_CLOUD_ENABLED] ?: true,
                privacyStoreVoiceHistory = prefs[Keys.PRIVACY_VOICE_HISTORY] ?: true
            )
            val updated = transform(current)
            prefs[Keys.APP_LANGUAGE] = updated.appLanguage.name
            prefs[Keys.VOICE_MODE] = updated.voiceMode.name
            prefs[Keys.VOICE_SPEED] = updated.voiceSpeed
            prefs[Keys.VOICE_PITCH] = updated.voicePitch
            prefs[Keys.VOICE_VOLUME] = updated.voiceVolume
            prefs[Keys.ALARM_SOUND] = updated.defaultAlarmSound.name
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.PRE_ALARM_NOTIFICATIONS] = updated.preAlarmNotificationsEnabled
            prefs[Keys.MORNING_ENABLED] = updated.morningBriefingEnabled
            prefs[Keys.MORNING_HOUR] = updated.morningBriefingHour
            prefs[Keys.MORNING_MINUTE] = updated.morningBriefingMinute
            prefs[Keys.MORNING_TASKS] = updated.morningIncludeTasks
            prefs[Keys.MORNING_STUDY] = updated.morningIncludeStudyGoal
            prefs[Keys.MORNING_REMINDERS] = updated.morningIncludeReminders
            prefs[Keys.NIGHT_ENABLED] = updated.nightSummaryEnabled
            prefs[Keys.NIGHT_HOUR] = updated.nightSummaryHour
            prefs[Keys.NIGHT_MINUTE] = updated.nightSummaryMinute
            prefs[Keys.USE_24H] = updated.use24HourFormat
            prefs[Keys.USE_DARK_THEME] = updated.useDarkTheme
            prefs[Keys.HAPTIC_FEEDBACK] = updated.hapticFeedbackEnabled
            prefs[Keys.SHOW_BENGALI_DATE] = updated.showBengaliDate
            prefs[Keys.DAILY_STUDY_GOAL] = updated.dailyStudyGoalMinutes
            prefs[Keys.AI_CLOUD_ENABLED] = updated.aiCloudEnabled
            prefs[Keys.PRIVACY_VOICE_HISTORY] = updated.privacyStoreVoiceHistory
        }
    }
}
