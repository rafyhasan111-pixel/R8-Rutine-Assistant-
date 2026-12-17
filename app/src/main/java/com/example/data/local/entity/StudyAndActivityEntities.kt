package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_subjects")
data class StudySubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "science",
    val examDateEpochDay: Long? = null,
    val targetMinutesPerDay: Int = 60,
    val totalChapters: Int = 10,
    val completedChapters: Int = 0,
    val colorHex: Long = 0xFF00F5FF
)

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val subjectName: String,
    val durationMinutes: Int,
    val breakMinutes: Int = 5,
    val mode: String = "POMODORO",
    val completedAtMillis: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "completed_tasks")
data class CompletedTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val routineTitle: String = "",
    val category: String = RoutineCategory.STUDY.name,
    val dateEpochDay: Long,
    val status: String = "COMPLETED", // COMPLETED, SKIPPED, MISSED
    val completedAtMillis: Long = System.currentTimeMillis(),
    val durationMinutes: Int = 30
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val dateEpochDay: Long,
    val totalTasks: Int = 0,
    val completedTasks: Int = 0,
    val skippedTasks: Int = 0,
    val missedTasks: Int = 0,
    val studyMinutes: Int = 0,
    val morningBriefingDone: Boolean = false,
    val nightSummaryDone: Boolean = false
)

@Entity(tableName = "user_settings_snapshot")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val appLanguage: String = "BENGALI",
    val voiceMode: String = "BILINGUAL",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val voiceVolume: Float = 0.9f,
    val defaultAlarmSound: String = AlarmSoundType.SYSTEM_DEFAULT.name,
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
    val aiCloudEnabled: Boolean = true
)
