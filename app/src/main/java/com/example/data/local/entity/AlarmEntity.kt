package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AlarmRepeatType(val displayEn: String, val displayBn: String) {
    ONCE("One-time", "একবার"),
    DAILY("Daily", "প্রতিদিন"),
    WEEKLY("Weekly", "সাপ্তাহিক"),
    CUSTOM("Custom", "কাস্টম")
}

enum class AlarmSoundType(val displayEn: String, val displayBn: String) {
    CYBER_CHIME("Cyber Chime", "সাইবার চাইম"),
    COSMIC_PULSE("Cosmic Pulse", "কসমিক পালস"),
    SOFT_DAWN("Soft Dawn", "সফট ডন"),
    SYSTEM_DEFAULT("System Alarm", "সিস্টেম অ্যালার্ম")
}

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val hour: Int,
    val minute: Int,
    val repeatDaysMask: Int = 0, // 0 = one-time, 127 = daily, bits 0..6 Mon..Sun
    val repeatType: String = AlarmRepeatType.DAILY.name,
    val isEnabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val soundType: String = AlarmSoundType.SYSTEM_DEFAULT.name,
    val voiceAnnouncementEnabled: Boolean = true,
    val customVoiceMessage: String = "",
    val voiceVolume: Float = 0.95f,
    val speechSpeed: Float = 1.0f,
    val preAlarmMinutes: Int = 10,
    val isUltraProSelfie: Boolean = false,
    val skipNextEpochDay: Long? = null,
    val lastTriggeredKey: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
