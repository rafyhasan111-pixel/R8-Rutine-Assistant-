package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.R8Database
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.AlarmRepeatType
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RepeatFrequency
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.R8Repository
import com.example.domain.time.DateTimeHelper
import com.example.system.alarm.AlarmScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R8AssistantRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: R8Database
    private lateinit var settingsStore: SettingsDataStore
    private lateinit var repository: R8Repository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, R8Database::class.java)
            .allowMainThreadQueries()
            .build()
        settingsStore = SettingsDataStore(context)
        repository = R8Repository(db, settingsStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database persistence for routine, completion, skip, and backup roundtrip`() = runTest {
        val routineId = repository.saveRoutine(
            RoutineEntity(
                title = "Physics Revision",
                category = RoutineCategory.STUDY.name,
                startMinutesOfDay = 480,
                endMinutesOfDay = 540,
                repeatFrequency = RepeatFrequency.DAILY.name
            )
        )
        assertTrue(routineId > 0)

        val savedRoutine = repository.routinesFlow.first().first()
        assertEquals("Physics Revision", savedRoutine.title)

        // Complete task
        repository.markRoutineStatus(savedRoutine, "COMPLETED")
        val logsAfterComplete = repository.observeTodayTaskLogs().first()
        assertEquals(1, logsAfterComplete.size)
        assertEquals("COMPLETED", logsAfterComplete.first().status)

        // Skip task
        repository.markRoutineStatus(savedRoutine, "SKIPPED")
        val logsAfterSkip = repository.observeTodayTaskLogs().first()
        assertEquals("SKIPPED", logsAfterSkip.first().status)

        // Alarm persistence
        val alarmId = repository.saveAlarm(
            AlarmEntity(
                title = "Wake Up",
                hour = 6,
                minute = 0,
                repeatDaysMask = 127,
                repeatType = AlarmRepeatType.DAILY.name
            )
        )
        assertTrue(alarmId > 0)

        // Reminder persistence
        val remId = repository.saveReminder(
            ReminderEntity(
                title = "Drink Water",
                triggerTimeMillis = System.currentTimeMillis() + 3600_000L
            )
        )
        assertTrue(remId > 0)

        // JSON Export & Import round-trip
        val backup = BackupManager(db, settingsStore)
        val json = backup.exportToJson()
        assertTrue(json.contains("Physics Revision"))
        assertTrue(json.contains("Wake Up"))

        db.routineDao().deleteAllRoutines()
        db.alarmDao().deleteAllAlarms()
        assertEquals(0, repository.routinesFlow.first().size)

        val importResult = backup.importFromJson(json)
        assertTrue(importResult.isSuccess)
        assertEquals(1, repository.routinesFlow.first().size)
        assertEquals(1, repository.alarmsFlow.first().size)
    }

    @Test
    fun `alarm scheduler computes next trigger and respects skip next occurrence`() {
        val scheduler = AlarmScheduler(context)
        val alarm = AlarmEntity(
            id = 42L,
            title = "Daily Study Alarm",
            hour = 7,
            minute = 30,
            repeatDaysMask = 127,
            repeatType = AlarmRepeatType.DAILY.name,
            isEnabled = true
        )

        val now = System.currentTimeMillis()
        val firstTrigger = scheduler.computeNextTriggerMillis(alarm, now)
        assertNotNull(firstTrigger)

        val firstEpoch = DateTimeHelper.currentEpochDay(firstTrigger!!)
        val skippedAlarm = alarm.copy(skipNextEpochDay = firstEpoch)
        val secondTrigger = scheduler.computeNextTriggerMillis(skippedAlarm, now)
        assertNotNull(secondTrigger)
        assertTrue(secondTrigger!! > firstTrigger)

        // Disabled alarm should compute null
        assertNull(scheduler.computeNextTriggerMillis(alarm.copy(isEnabled = false), now))
    }

    @Test
    fun `alarm scheduler schedules and cancels without duplicate crashes`() {
        val scheduler = AlarmScheduler(context)
        val alarm = AlarmEntity(
            id = 99L,
            title = "Test Alarm",
            hour = 6,
            minute = 15,
            repeatDaysMask = 127,
            repeatType = AlarmRepeatType.DAILY.name,
            preAlarmMinutes = 10
        )
        scheduler.scheduleAlarm(alarm)
        // Re-scheduling same alarm replaces cleanly without duplicates
        scheduler.scheduleAlarm(alarm)
        scheduler.cancelAlarm(alarm.id)
    }

    @Test
    fun `ultra pro selfie alarm persists and roundtrips through backup`() = runTest {
        val alarmId = repository.saveAlarm(
            AlarmEntity(
                title = "Ultra Pro Wakeup",
                hour = 5,
                minute = 30,
                repeatDaysMask = 127,
                repeatType = AlarmRepeatType.DAILY.name,
                isUltraProSelfie = true
            )
        )
        assertTrue(alarmId > 0)

        val saved = repository.getAlarmById(alarmId)
        assertNotNull(saved)
        assertTrue(saved!!.isUltraProSelfie)

        val backup = BackupManager(db, settingsStore)
        val json = backup.exportToJson()
        db.alarmDao().deleteAllAlarms()
        val result = backup.importFromJson(json)
        assertTrue(result.isSuccess)

        val restored = repository.alarmsFlow.first().first { it.title == "Ultra Pro Wakeup" }
        assertTrue(restored.isUltraProSelfie)
    }

    @Test
    fun `routine scheduling supports one-day date, long-term daily, and specific weekdays`() {
        val todayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.MAY, 18, 10, 0, 0) // Monday
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayEpoch = DateTimeHelper.epochDayFromCalendar(todayCal)
        val tomorrowCal = (todayCal.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1) // Tuesday
        }
        val tomorrowEpoch = DateTimeHelper.epochDayFromCalendar(tomorrowCal)

        val oneDayRoutine = RoutineEntity(
            title = "Lab Exam",
            startMinutesOfDay = 600,
            endMinutesOfDay = 660,
            repeatFrequency = RepeatFrequency.ONCE.name,
            repeatDaysMask = 0,
            scheduledDateEpochDay = todayEpoch
        )
        assertTrue(repository.isRoutineScheduledForCalendar(oneDayRoutine, todayCal, todayEpoch))
        org.junit.Assert.assertFalse(
            repository.isRoutineScheduledForCalendar(oneDayRoutine, tomorrowCal, tomorrowEpoch)
        )

        val longTermRoutine = RoutineEntity(
            title = "Morning Meditation",
            startMinutesOfDay = 390,
            endMinutesOfDay = 420,
            repeatFrequency = RepeatFrequency.DAILY.name,
            repeatDaysMask = 127
        )
        assertTrue(repository.isRoutineScheduledForCalendar(longTermRoutine, todayCal, todayEpoch))
        assertTrue(repository.isRoutineScheduledForCalendar(longTermRoutine, tomorrowCal, tomorrowEpoch))

        // Bit 0 = Monday only
        val mondayOnlyRoutine = RoutineEntity(
            title = "Monday Physics Club",
            startMinutesOfDay = 900,
            endMinutesOfDay = 960,
            repeatFrequency = RepeatFrequency.CUSTOM.name,
            repeatDaysMask = 1 shl 0
        )
        assertTrue(repository.isRoutineScheduledForCalendar(mondayOnlyRoutine, todayCal, todayEpoch))
        org.junit.Assert.assertFalse(
            repository.isRoutineScheduledForCalendar(mondayOnlyRoutine, tomorrowCal, tomorrowEpoch)
        )
    }
}
