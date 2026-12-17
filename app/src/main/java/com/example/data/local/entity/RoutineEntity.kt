package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RoutineCategory(
    val displayNameEn: String,
    val displayNameBn: String,
    val colorHex: Long
) {
    STUDY("Study", "পড়াশোনা", 0xFF00F5FF),
    WORK("Work", "কাজ", 0xFF2979FF),
    SLEEP("Sleep", "ঘুম", 0xFF7B2CBF),
    FOOD("Food", "খাবার", 0xFFFFB300),
    EXERCISE("Exercise", "ব্যায়াম", 0xFF00E676),
    PRAYER("Prayer", "নামাজ / প্রার্থনা", 0xFF26A69A),
    PERSONAL("Personal", "ব্যক্তিগত", 0xFF9D4EDD),
    OTHER("Other", "অন্যান্য", 0xFF64B5F6)
}

enum class TaskPriority(val displayEn: String, val displayBn: String) {
    LOW("Low", "কম"),
    MEDIUM("Medium", "মাঝারি"),
    HIGH("High", "জরুরি")
}

enum class RepeatFrequency(val displayEn: String, val displayBn: String) {
    DAILY("Daily", "প্রতিদিন"),
    WEEKLY("Weekly", "সাপ্তাহিক"),
    CUSTOM("Custom Days", "নির্দিষ্ট দিন"),
    ONCE("One-time", "একবার")
}

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val category: String = RoutineCategory.STUDY.name,
    val startMinutesOfDay: Int,
    val endMinutesOfDay: Int,
    val repeatDaysMask: Int = 127, // bit 0 = Mon .. bit 6 = Sun
    val repeatFrequency: String = RepeatFrequency.DAILY.name,
    val scheduledDateEpochDay: Long? = null,
    val reminderOffsetMinutes: Int = 10,
    val priority: String = TaskPriority.MEDIUM.name,
    val isEnabled: Boolean = true,
    val voiceAnnouncementEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)
