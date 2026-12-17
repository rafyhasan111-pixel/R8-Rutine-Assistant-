package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ActivityLogDao
import com.example.data.local.dao.AlarmDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.RoutineDao
import com.example.data.local.dao.SettingsDao
import com.example.data.local.dao.StudyDao
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        RoutineEntity::class,
        AlarmEntity::class,
        ReminderEntity::class,
        StudySubjectEntity::class,
        StudySessionEntity::class,
        CompletedTaskEntity::class,
        DailyActivityEntity::class,
        UserSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class R8Database : RoomDatabase() {
    abstract fun routineDao(): RoutineDao
    abstract fun alarmDao(): AlarmDao
    abstract fun reminderDao(): ReminderDao
    abstract fun studyDao(): StudyDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: R8Database? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE alarms ADD COLUMN isUltraProSelfie INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): R8Database {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    R8Database::class.java,
                    "r8_daily_assistant.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedDefaultSubjectsIfEmpty(getInstance(context))
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedDefaultSubjectsIfEmpty(database: R8Database) {
            val studyDao = database.studyDao()
            if (studyDao.getSubjectsOnce().isEmpty()) {
                val defaults = listOf(
                    StudySubjectEntity(name = "Physics", iconKey = "bolt", totalChapters = 14, colorHex = 0xFF00F5FF),
                    StudySubjectEntity(name = "Chemistry", iconKey = "science", totalChapters = 12, colorHex = 0xFF2979FF),
                    StudySubjectEntity(name = "Biology", iconKey = "biotech", totalChapters = 12, colorHex = 0xFF00E676),
                    StudySubjectEntity(name = "Mathematics", iconKey = "functions", totalChapters = 15, colorHex = 0xFF9D4EDD),
                    StudySubjectEntity(name = "English", iconKey = "menu_book", totalChapters = 10, colorHex = 0xFFFFB300),
                    StudySubjectEntity(name = "ICT", iconKey = "memory", totalChapters = 8, colorHex = 0xFF26A69A),
                    StudySubjectEntity(name = "General Knowledge", iconKey = "public", totalChapters = 10, colorHex = 0xFF64B5F6)
                )
                defaults.forEach { studyDao.insertSubject(it) }
            }
        }
    }
}
