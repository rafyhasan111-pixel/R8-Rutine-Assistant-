package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_subjects ORDER BY id ASC")
    fun observeSubjects(): Flow<List<StudySubjectEntity>>

    @Query("SELECT * FROM study_subjects ORDER BY id ASC")
    suspend fun getSubjectsOnce(): List<StudySubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: StudySubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: StudySubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: StudySubjectEntity)

    @Query("DELETE FROM study_subjects")
    suspend fun deleteAllSubjects()

    @Query("SELECT * FROM study_sessions ORDER BY completedAtMillis DESC")
    fun observeSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY completedAtMillis DESC")
    suspend fun getSessionsOnce(): List<StudySessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Query("DELETE FROM study_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM completed_tasks WHERE dateEpochDay = :epochDay")
    fun observeCompletedTasksForDay(epochDay: Long): Flow<List<CompletedTaskEntity>>

    @Query("SELECT * FROM completed_tasks ORDER BY completedAtMillis DESC")
    fun observeAllCompletedTasks(): Flow<List<CompletedTaskEntity>>

    @Query("SELECT * FROM completed_tasks ORDER BY completedAtMillis DESC")
    suspend fun getAllCompletedTasksOnce(): List<CompletedTaskEntity>

    @Query("SELECT * FROM completed_tasks WHERE routineId = :routineId AND dateEpochDay = :epochDay LIMIT 1")
    suspend fun getTaskLog(routineId: Long, epochDay: Long): CompletedTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletedTask(task: CompletedTaskEntity): Long

    @Query("DELETE FROM completed_tasks WHERE routineId = :routineId AND dateEpochDay = :epochDay")
    suspend fun deleteTaskLog(routineId: Long, epochDay: Long)

    @Query("DELETE FROM completed_tasks")
    suspend fun deleteAllCompletedTasks()

    @Query("SELECT * FROM daily_activity ORDER BY dateEpochDay DESC")
    fun observeDailyActivities(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity ORDER BY dateEpochDay DESC")
    suspend fun getDailyActivitiesOnce(): List<DailyActivityEntity>

    @Query("SELECT * FROM daily_activity WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getDailyActivity(epochDay: Long): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity)

    @Query("DELETE FROM daily_activity")
    suspend fun deleteAllDailyActivities()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings_snapshot WHERE id = 1")
    fun observeSettingsSnapshot(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings_snapshot WHERE id = 1")
    suspend fun getSettingsSnapshotOnce(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettingsSnapshot(settings: UserSettingsEntity)
}
