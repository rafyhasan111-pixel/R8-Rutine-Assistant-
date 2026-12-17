package com.example

import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.domain.command.VoiceCommandIntent
import com.example.domain.command.VoiceCommandParser
import com.example.domain.time.DateTimeHelper
import com.example.system.voice.BilingualVoiceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandAndTimeUnitTest {

    @Test
    fun `parse Bengali create routine command`() {
        val intent = VoiceCommandParser.parse("সন্ধ্যা ৮টায় Physics পড়ার রুটিন তৈরি করো।")
        assertTrue(intent is VoiceCommandIntent.CreateRoutine)
        val create = intent as VoiceCommandIntent.CreateRoutine
        assertEquals(20, create.hour)
        assertEquals(0, create.minute)
        assertEquals(RoutineCategory.STUDY, create.category)
        assertTrue(create.title.contains("Physics", ignoreCase = true))
        assertTrue(create.requiresConfirmation)
    }

    @Test
    fun `parse English set alarm command`() {
        val intent = VoiceCommandParser.parse("Set an alarm for 6 AM.")
        assertTrue(intent is VoiceCommandIntent.SetAlarm)
        val alarm = intent as VoiceCommandIntent.SetAlarm
        assertEquals(6, alarm.hour)
        assertEquals(0, alarm.minute)
        assertTrue(alarm.requiresConfirmation)
    }

    @Test
    fun `parse Bengali and English study timer commands`() {
        val enIntent = VoiceCommandParser.parse("Start a 45 minute study timer.")
        assertTrue(enIntent is VoiceCommandIntent.StartStudyTimer)
        assertEquals(45, (enIntent as VoiceCommandIntent.StartStudyTimer).durationMinutes)

        val bnIntent = VoiceCommandParser.parse("৪৫ মিনিটের স্টাডি টাইমার শুরু করো।")
        assertTrue(bnIntent is VoiceCommandIntent.StartStudyTimer)
        assertEquals(45, (bnIntent as VoiceCommandIntent.StartStudyTimer).durationMinutes)
    }

    @Test
    fun `parse read routine, next alarm, complete task, cancel reminder, and progress`() {
        assertTrue(VoiceCommandParser.parse("আজকের রুটিন বলো।") is VoiceCommandIntent.ReadTodayRoutine)
        assertTrue(VoiceCommandParser.parse("আমার পরবর্তী অ্যালার্ম কখন?") is VoiceCommandIntent.QueryNextAlarm)

        val complete = VoiceCommandParser.parse("আজকের Biology task complete করো।")
        assertTrue(complete is VoiceCommandIntent.CompleteTask)
        assertEquals("Biology", (complete as VoiceCommandIntent.CompleteTask).keyword)

        assertTrue(VoiceCommandParser.parse("Cancel my next reminder.") is VoiceCommandIntent.CancelNextReminder)
        assertTrue(VoiceCommandParser.parse("Show today's progress.") is VoiceCommandIntent.ShowTodayProgress)
    }

    @Test
    fun `bengali digits and bilingual briefing messages format properly`() {
        assertEquals("০৮:৩০", DateTimeHelper.toBengaliDigits("08:30"))
        val routines = listOf(
            RoutineEntity(title = "Physics", startMinutesOfDay = 480, endMinutesOfDay = 540),
            RoutineEntity(title = "Chemistry", startMinutesOfDay = 600, endMinutesOfDay = 660)
        )
        val (bnMorning, enMorning) = BilingualVoiceEngine.buildMorningBriefingMessages(
            routines = routines,
            studyGoalMinutes = 180,
            activeReminderCount = 1,
            includeTasks = true,
            includeStudyGoal = true,
            includeReminders = true
        )
        assertTrue(bnMorning.contains("সুপ্রভাত"))
        assertTrue(bnMorning.contains("Physics"))
        assertTrue(enMorning.contains("Good morning"))

        val (bnNight, enNight) = BilingualVoiceEngine.buildNightSummaryMessages(
            totalTasks = 8,
            completedTasks = 6,
            studyMinutes = 90,
            tomorrowFirstRoutine = routines.first()
        )
        assertTrue(bnNight.contains("৮টি"))
        assertTrue(bnNight.contains("৬টি"))
        assertTrue(enNight.contains("6 out of 8"))
    }
}
