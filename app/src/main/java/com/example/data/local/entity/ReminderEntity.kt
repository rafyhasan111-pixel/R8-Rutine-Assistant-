package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val customAnnouncementText: String = "",
    val triggerTimeMillis: Long,
    val repeatIntervalMinutes: Int = 0, // 0 = no repeat
    val priority: String = TaskPriority.MEDIUM.name,
    val advanceMinutes: Int = 0, // 0, 5, 10, 15, 30, or custom
    val isEnabled: Boolean = true,
    val isSnoozed: Boolean = false,
    val isCompleted: Boolean = false,
    val isMissed: Boolean = false,
    val lastAnnouncedKey: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
