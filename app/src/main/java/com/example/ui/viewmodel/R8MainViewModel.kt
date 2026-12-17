package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R8Application
import com.example.data.ai.AiScheduleProposal
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.AlarmRepeatType
import com.example.data.local.entity.CompletedTaskEntity
import com.example.data.local.entity.DailyActivityEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.RepeatFrequency
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.StudySessionEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.TaskPriority
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.domain.command.VoiceCommandIntent
import com.example.domain.command.VoiceCommandParser
import com.example.domain.time.DateTimeHelper
import com.example.system.alarm.ActiveAlarmAlert
import com.example.system.alarm.AlarmForegroundService
import com.example.system.voice.BilingualVoiceEngine
import com.example.system.voice.SpeechInputState
import com.example.system.voice.TtsStatus
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "R8MainViewModel"

data class AiChatMessage(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isOfflineFallback: Boolean = false
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Error(val message: String) : AiUiState
}

data class StudyTimerState(
    val subjectId: Long? = null,
    val subjectName: String = "Physics",
    val studyMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSeconds: Int = 25 * 60,
    val isBreakPhase: Boolean = false,
    val isRunning: Boolean = false
)

data class VoiceCommandDialogState(
    val isOpen: Boolean = false,
    val recognizedText: String = "",
    val parsedIntent: VoiceCommandIntent? = null,
    val resultFeedback: String? = null
)

class R8MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as R8Application
    private val repo = app.repository
    private val scheduler = app.alarmScheduler
    val voiceEngine = app.voiceEngine
    val speechInput = app.speechInputManager
    private val geminiRepo = app.geminiRepository
    private val backupManager = app.backupManager

    val routines: StateFlow<List<RoutineEntity>> = repo.routinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alarms: StateFlow<List<AlarmEntity>> = repo.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repo.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subjects: StateFlow<List<StudySubjectEntity>> = repo.subjectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studySessions: StateFlow<List<StudySessionEntity>> = repo.sessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayTaskLogs: StateFlow<List<CompletedTaskEntity>> = repo.observeTodayTaskLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCompletedTasks: StateFlow<List<CompletedTaskEntity>> = repo.allCompletedTasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyActivities: StateFlow<List<DailyActivityEntity>> = repo.dailyActivitiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> = repo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val ttsStatus: StateFlow<TtsStatus> = voiceEngine.status
    val speechState: StateFlow<SpeechInputState> = speechInput.state
    val activeAlarmAlert: StateFlow<ActiveAlarmAlert?> = AlarmForegroundService.activeAlert

    private val _voiceCommandState = MutableStateFlow(VoiceCommandDialogState())
    val voiceCommandState: StateFlow<VoiceCommandDialogState> = _voiceCommandState.asStateFlow()

    private val _studyTimer = MutableStateFlow(StudyTimerState())
    val studyTimer: StateFlow<StudyTimerState> = _studyTimer.asStateFlow()
    private var timerJob: Job? = null

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _aiScheduleProposal = MutableStateFlow<AiScheduleProposal?>(null)
    val aiScheduleProposal: StateFlow<AiScheduleProposal?> = _aiScheduleProposal.asStateFlow()

    private val _navigateToStudyTrigger = MutableStateFlow(false)
    val navigateToStudyTrigger: StateFlow<Boolean> = _navigateToStudyTrigger.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val aiHistory = mutableListOf<Content>()

    // Clock ticker for live dashboard clock & countdown
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    val nextAlarmTriggerInfo: StateFlow<Pair<AlarmEntity, Long>?> = combine(alarms, nowMillis) { list, now ->
        list.filter { it.isEnabled }
            .mapNotNull { alarm -> scheduler.computeNextTriggerMillis(alarm, now)?.let { alarm to it } }
            .minByOrNull { it.second }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            while (true) {
                _nowMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
        viewModelScope.launch {
            // Keep daily briefing schedules synced with saved prefs
            val prefs = repo.getPreferencesOnce()
            scheduler.scheduleDailyBriefing(true, prefs.morningBriefingEnabled, prefs.morningBriefingHour, prefs.morningBriefingMinute)
            scheduler.scheduleDailyBriefing(false, prefs.nightSummaryEnabled, prefs.nightSummaryHour, prefs.nightSummaryMinute)
            repo.syncTodayActivitySnapshot()
        }
        viewModelScope.launch {
            // Watch speech recognition final results
            speechInput.state.collect { st ->
                if (st.finalText.isNotBlank() && !st.isListening) {
                    val text = st.finalText
                    speechInput.clearResult()
                    processCommandInput(text)
                }
            }
        }
    }

    fun consumeStudyNavTrigger() {
        _navigateToStudyTrigger.value = false
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    // ---------- Routines ----------
    fun getTodayRoutinesList(): List<RoutineEntity> {
        val cal = Calendar.getInstance()
        val epoch = DateTimeHelper.currentEpochDay()
        return routines.value.filter { repo.isRoutineScheduledForCalendar(it, cal, epoch) }
    }

    fun saveRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            val id = repo.saveRoutine(routine)
            val saved = routine.copy(id = if (routine.id == 0L) id else routine.id)
            if (saved.isEnabled) {
                scheduler.scheduleRoutineReminder(saved)
            } else {
                scheduler.cancelRoutineReminder(saved.id)
            }
        }
    }

    fun duplicateRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            val newId = repo.duplicateRoutine(routine)
            scheduler.scheduleRoutineReminder(routine.copy(id = newId))
        }
    }

    fun deleteRoutine(routine: RoutineEntity) {
        viewModelScope.launch {
            scheduler.cancelRoutineReminder(routine.id)
            repo.deleteRoutine(routine)
        }
    }

    fun toggleRoutineStatus(routine: RoutineEntity, status: String) {
        viewModelScope.launch {
            repo.markRoutineStatus(routine, status)
        }
    }

    fun rescheduleRoutine(routine: RoutineEntity, newStartMinutes: Int, newEndMinutes: Int) {
        viewModelScope.launch {
            repo.rescheduleRoutine(routine, newStartMinutes, newEndMinutes)
            scheduler.scheduleRoutineReminder(
                routine.copy(startMinutesOfDay = newStartMinutes, endMinutesOfDay = newEndMinutes)
            )
        }
    }

    // ---------- Alarms ----------
    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val id = repo.saveAlarm(alarm)
            val saved = alarm.copy(id = if (alarm.id == 0L) id else alarm.id)
            if (saved.isEnabled) {
                scheduler.scheduleAlarm(saved)
            } else {
                scheduler.cancelAlarm(saved.id)
            }
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = enabled, skipNextEpochDay = null)
            repo.updateAlarm(updated)
            if (enabled) scheduler.scheduleAlarm(updated) else scheduler.cancelAlarm(updated.id)
        }
    }

    fun skipNextAlarmOccurrence(alarm: AlarmEntity) {
        viewModelScope.launch {
            val nextTrigger = scheduler.computeNextTriggerMillis(alarm) ?: return@launch
            val nextEpoch = DateTimeHelper.currentEpochDay(nextTrigger)
            val updated = alarm.copy(skipNextEpochDay = nextEpoch)
            repo.updateAlarm(updated)
            scheduler.scheduleAlarm(updated)
            _statusBanner.value = "Skipped next occurrence of '${alarm.title}'."
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            scheduler.cancelAlarm(alarm.id)
            repo.deleteAlarm(alarm)
        }
    }

    fun stopActiveAlarm() {
        AlarmForegroundService.stopActiveAlarm(app)
    }

    fun snoozeActiveAlarm() {
        val active = activeAlarmAlert.value ?: return
        AlarmForegroundService.snoozeActiveAlarm(app, active.alarmId, active.title, active.snoozeMinutes)
    }

    fun testRingAlarm(alarm: AlarmEntity) {
        AlarmForegroundService.startAlarmNow(
            context = app,
            alarmId = alarm.id,
            title = alarm.title,
            snoozeMinutes = alarm.snoozeMinutes,
            isUltraProSelfie = alarm.isUltraProSelfie
        )
    }

    // ---------- Smart Reminders ----------
    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val id = repo.saveReminder(reminder)
            val saved = reminder.copy(id = if (reminder.id == 0L) id else reminder.id)
            if (saved.isEnabled && !saved.isCompleted) {
                scheduler.scheduleReminder(saved)
            } else {
                scheduler.cancelReminder(saved.id)
            }
        }
    }

    fun completeReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            scheduler.cancelReminder(reminder.id)
            repo.updateReminder(reminder.copy(isCompleted = true, isEnabled = false))
        }
    }

    fun snoozeReminder(reminder: ReminderEntity, minutes: Int = 10) {
        viewModelScope.launch {
            val nextTrigger = System.currentTimeMillis() + minutes * 60_000L
            val updated = reminder.copy(
                triggerTimeMillis = nextTrigger,
                isSnoozed = true,
                isMissed = false,
                isEnabled = true
            )
            repo.updateReminder(updated)
            scheduler.scheduleReminder(updated)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            scheduler.cancelReminder(reminder.id)
            repo.deleteReminder(reminder)
        }
    }

    // ---------- Voice Engine & Briefings ----------
    fun speakTestVoice() {
        viewModelScope.launch {
            val prefs = preferences.value
            voiceEngine.speakBilingual(
                bengaliText = "স্বাগতম! আমি আর-এইট ডেইলি অ্যাসিস্ট্যান্ট। এখন তোমার পড়াশোনা ও রুটিন পরিচালনার সেরা সময়।",
                englishText = "Hello! I am R8 Daily Assistant. Your bilingual voice engine is active and ready.",
                prefs = prefs
            )
        }
    }

    fun speakCustomMessage(message: String) {
        if (message.isBlank()) return
        voiceEngine.speakAutoDetected(message, preferences.value)
    }

    fun triggerMorningBriefingNow() {
        viewModelScope.launch {
            val prefs = preferences.value
            val todayRoutines = getTodayRoutinesList()
            val activeReminders = reminders.value.count { it.isEnabled && !it.isCompleted }
            val (bn, en) = BilingualVoiceEngine.buildMorningBriefingMessages(
                routines = todayRoutines,
                studyGoalMinutes = prefs.dailyStudyGoalMinutes,
                activeReminderCount = activeReminders,
                includeTasks = prefs.morningIncludeTasks,
                includeStudyGoal = prefs.morningIncludeStudyGoal,
                includeReminders = prefs.morningIncludeReminders
            )
            voiceEngine.speakBilingual(bn, en, prefs)
            _statusBanner.value = if (prefs.appLanguage == AppLanguage.BENGALI) bn else en
        }
    }

    fun triggerNightSummaryNow() {
        viewModelScope.launch {
            val prefs = preferences.value
            val todayRoutines = getTodayRoutinesList()
            val completedCount = todayTaskLogs.value.count { it.status == "COMPLETED" }
            val todayEpoch = DateTimeHelper.currentEpochDay()
            val studyMins = dailyActivities.value.find { it.dateEpochDay == todayEpoch }?.studyMinutes ?: 0
            val tomorrowRoutines = repo.getRoutinesForToday(System.currentTimeMillis() + 86_400_000L)
            val (bn, en) = BilingualVoiceEngine.buildNightSummaryMessages(
                totalTasks = todayRoutines.size,
                completedTasks = completedCount,
                studyMinutes = studyMins,
                tomorrowFirstRoutine = tomorrowRoutines.firstOrNull()
            )
            voiceEngine.speakBilingual(bn, en, prefs)
            _statusBanner.value = if (prefs.appLanguage == AppLanguage.BENGALI) bn else en
        }
    }

    // ---------- Voice Command Flow ----------
    fun openVoiceCommandSheet() {
        _voiceCommandState.value = VoiceCommandDialogState(isOpen = true)
    }

    fun closeVoiceCommandSheet() {
        speechInput.stopListening()
        _voiceCommandState.value = VoiceCommandDialogState(isOpen = false)
    }

    fun processCommandInput(rawText: String) {
        val parsed = VoiceCommandParser.parse(rawText)
        _voiceCommandState.value = VoiceCommandDialogState(
            isOpen = true,
            recognizedText = rawText,
            parsedIntent = parsed,
            resultFeedback = null
        )
        if (!parsed.requiresConfirmation) {
            confirmAndExecuteVoiceCommand()
        }
    }

    fun confirmAndExecuteVoiceCommand() {
        val intent = _voiceCommandState.value.parsedIntent ?: return
        viewModelScope.launch {
            val prefs = preferences.value
            val isBn = prefs.appLanguage == AppLanguage.BENGALI

            val (bnMsg, enMsg) = when (intent) {
                is VoiceCommandIntent.ReadTodayRoutine -> {
                    val list = getTodayRoutinesList()
                    if (list.isEmpty()) {
                        "আজকের জন্য কোনো রুটিন যোগ করা হয়নি।" to "You have no routines scheduled for today."
                    } else {
                        val bnJoined = list.joinToString("। ") { r ->
                            "${DateTimeHelper.formatMinutesOfDay(r.startMinutesOfDay, false, true)} বাজে ${r.title}"
                        }
                        val enJoined = list.joinToString(". ") { r ->
                            "${r.title} at ${DateTimeHelper.formatMinutesOfDay(r.startMinutesOfDay, false, false)}"
                        }
                        "আজকের রুটিন: $bnJoined।" to "Today's routine: $enJoined."
                    }
                }

                is VoiceCommandIntent.QueryNextAlarm -> {
                    val next = nextAlarmTriggerInfo.value
                    if (next == null) {
                        "কোনো সক্রিয় অ্যালার্ম নেই।" to "You have no upcoming active alarms."
                    } else {
                        val (alarm, triggerMs) = next
                        val bnTime = DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat, true)
                        val enTime = DateTimeHelper.formatTime(alarm.hour, alarm.minute, prefs.use24HourFormat, false)
                        val cdBn = DateTimeHelper.formatCountdown(triggerMs, isBengali = true)
                        val cdEn = DateTimeHelper.formatCountdown(triggerMs, isBengali = false)
                        "তোমার পরবর্তী অ্যালার্ম '${alarm.title}' $bnTime-এ ($cdBn বাকি)।" to
                            "Your next alarm '${alarm.title}' is at $enTime (in $cdEn)."
                    }
                }

                is VoiceCommandIntent.CreateRoutine -> {
                    val startMin = intent.hour * 60 + intent.minute
                    val endMin = (startMin + 60).coerceAtMost(1439)
                    val newRoutine = RoutineEntity(
                        title = intent.title,
                        category = intent.category.name,
                        startMinutesOfDay = startMin,
                        endMinutesOfDay = endMin,
                        repeatDaysMask = 127,
                        repeatFrequency = RepeatFrequency.DAILY.name,
                        priority = TaskPriority.MEDIUM.name
                    )
                    val id = repo.saveRoutine(newRoutine)
                    scheduler.scheduleRoutineReminder(newRoutine.copy(id = id))
                    val bnT = DateTimeHelper.formatTime(intent.hour, intent.minute, prefs.use24HourFormat, true)
                    val enT = DateTimeHelper.formatTime(intent.hour, intent.minute, prefs.use24HourFormat, false)
                    "নতুন রুটিন '${intent.title}' $bnT-এ তৈরি করা হয়েছে।" to
                        "Created routine '${intent.title}' at $enT."
                }

                is VoiceCommandIntent.CompleteTask -> {
                    val todayList = getTodayRoutinesList()
                    val match = todayList.firstOrNull {
                        it.title.contains(intent.keyword, ignoreCase = true) ||
                            it.category.contains(intent.keyword, ignoreCase = true)
                    }
                    if (match != null) {
                        repo.markRoutineStatus(match, "COMPLETED")
                        "আজকের '${match.title}' কাজটি সম্পন্ন হয়েছে।" to
                            "Marked '${match.title}' as completed for today."
                    } else {
                        "'${intent.keyword}' নামে আজকের কোনো রুটিন পাওয়া যায়নি।" to
                            "No routine matching '${intent.keyword}' was found for today."
                    }
                }

                is VoiceCommandIntent.SetAlarm -> {
                    val newAlarm = AlarmEntity(
                        title = intent.title,
                        hour = intent.hour,
                        minute = intent.minute,
                        repeatDaysMask = 0,
                        repeatType = AlarmRepeatType.ONCE.name,
                        isEnabled = true
                    )
                    val id = repo.saveAlarm(newAlarm)
                    scheduler.scheduleAlarm(newAlarm.copy(id = id))
                    val bnT = DateTimeHelper.formatTime(intent.hour, intent.minute, prefs.use24HourFormat, true)
                    val enT = DateTimeHelper.formatTime(intent.hour, intent.minute, prefs.use24HourFormat, false)
                    "$bnT-এ অ্যালার্ম '${intent.title}' সেট করা হয়েছে।" to
                        "Alarm '${intent.title}' set for $enT."
                }

                is VoiceCommandIntent.StartStudyTimer -> {
                    val subject = subjects.value.firstOrNull {
                        intent.subjectKeyword != null && it.name.contains(intent.subjectKeyword, ignoreCase = true)
                    } ?: subjects.value.firstOrNull()
                    startStudyTimer(
                        subjectId = subject?.id,
                        subjectName = subject?.name ?: (intent.subjectKeyword ?: "Study"),
                        studyMinutes = intent.durationMinutes,
                        breakMinutes = 5
                    )
                    _navigateToStudyTrigger.value = true
                    "${DateTimeHelper.toBengaliNumber(intent.durationMinutes)} মিনিটের স্টাডি টাইমার শুরু হয়েছে।" to
                        "Started a ${intent.durationMinutes}-minute study timer."
                }

                is VoiceCommandIntent.CancelNextReminder -> {
                    val nextRem = reminders.value.firstOrNull { it.isEnabled && !it.isCompleted }
                    if (nextRem != null) {
                        scheduler.cancelReminder(nextRem.id)
                        repo.updateReminder(nextRem.copy(isEnabled = false))
                        "পরবর্তী রিমাইন্ডার '${nextRem.title}' বাতিল করা হয়েছে।" to
                            "Cancelled next reminder '${nextRem.title}'."
                    } else {
                        "বাতিল করার মতো কোনো সক্রিয় রিমাইন্ডার নেই।" to
                            "No active reminders to cancel."
                    }
                }

                is VoiceCommandIntent.ShowTodayProgress -> {
                    val todayList = getTodayRoutinesList()
                    val done = todayTaskLogs.value.count { it.status == "COMPLETED" }
                    val total = todayList.size
                    val pct = if (total > 0) (done * 100) / total else 0
                    "আজকের তোমার ${DateTimeHelper.toBengaliNumber(total)}টি কাজের মধ্যে ${DateTimeHelper.toBengaliNumber(done)}টি সম্পন্ন হয়েছে (${DateTimeHelper.toBengaliNumber(pct)}%)।" to
                        "Today you completed $done out of $total tasks ($pct% productivity)."
                }

                is VoiceCommandIntent.AskAiOrUnrecognized -> {
                    sendAiMessage(intent.rawInput)
                    "প্রশ্নটি এআই সহকারীর কাছে পাঠানো হয়েছে।" to "Sent your question to the AI Assistant."
                }
            }

            voiceEngine.speakBilingual(bnMsg, enMsg, prefs)
            _voiceCommandState.value = _voiceCommandState.value.copy(
                resultFeedback = if (isBn) "$bnMsg\n$enMsg" else "$enMsg\n$bnMsg"
            )
        }
    }

    // ---------- Study Planner & Pomodoro ----------
    fun saveSubject(subject: StudySubjectEntity) {
        viewModelScope.launch {
            repo.saveSubject(subject)
        }
    }

    fun deleteSubject(subject: StudySubjectEntity) {
        viewModelScope.launch {
            repo.deleteSubject(subject)
        }
    }

    fun updateCompletedChapters(subject: StudySubjectEntity, completed: Int) {
        viewModelScope.launch {
            repo.updateSubject(
                subject.copy(completedChapters = completed.coerceIn(0, subject.totalChapters))
            )
        }
    }

    fun startStudyTimer(subjectId: Long?, subjectName: String, studyMinutes: Int, breakMinutes: Int) {
        timerJob?.cancel()
        _studyTimer.value = StudyTimerState(
            subjectId = subjectId,
            subjectName = subjectName,
            studyMinutes = studyMinutes,
            breakMinutes = breakMinutes,
            remainingSeconds = studyMinutes * 60,
            isBreakPhase = false,
            isRunning = true
        )
        runTimerLoop()
    }

    fun toggleStudyTimerPause() {
        val current = _studyTimer.value
        if (current.isRunning) {
            timerJob?.cancel()
            _studyTimer.value = current.copy(isRunning = false)
        } else {
            _studyTimer.value = current.copy(isRunning = true)
            runTimerLoop()
        }
    }

    fun resetStudyTimer() {
        timerJob?.cancel()
        val cur = _studyTimer.value
        _studyTimer.value = cur.copy(
            isRunning = false,
            isBreakPhase = false,
            remainingSeconds = cur.studyMinutes * 60
        )
    }

    private fun runTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_studyTimer.value.isRunning && _studyTimer.value.remainingSeconds > 0) {
                delay(1000L)
                val cur = _studyTimer.value
                if (!cur.isRunning) break
                _studyTimer.value = cur.copy(remainingSeconds = cur.remainingSeconds - 1)
            }
            val finished = _studyTimer.value
            if (finished.isRunning && finished.remainingSeconds <= 0) {
                val prefs = preferences.value
                if (!finished.isBreakPhase) {
                    repo.logStudySession(
                        StudySessionEntity(
                            subjectId = finished.subjectId ?: 0L,
                            subjectName = finished.subjectName,
                            durationMinutes = finished.studyMinutes,
                            breakMinutes = finished.breakMinutes,
                            mode = if (finished.studyMinutes == 25) "POMODORO" else "CUSTOM"
                        )
                    )
                    voiceEngine.speakBilingual(
                        bengaliText = "${finished.subjectName} পড়াশোনার সেশন সম্পন্ন হয়েছে। এখন ${DateTimeHelper.toBengaliNumber(finished.breakMinutes)} মিনিটের বিরতি নাও।",
                        englishText = "Study session for ${finished.subjectName} completed. Take a ${finished.breakMinutes}-minute break.",
                        prefs = prefs
                    )
                    _studyTimer.value = finished.copy(
                        isBreakPhase = true,
                        remainingSeconds = finished.breakMinutes * 60,
                        isRunning = true
                    )
                    runTimerLoop()
                } else {
                    voiceEngine.speakBilingual(
                        bengaliText = "বিরতি শেষ! আবার পড়াশোনা শুরু করতে পারো।",
                        englishText = "Break finished! Ready for your next focus session.",
                        prefs = prefs
                    )
                    _studyTimer.value = finished.copy(
                        isBreakPhase = false,
                        isRunning = false,
                        remainingSeconds = finished.studyMinutes * 60
                    )
                }
            }
        }
    }

    // ---------- Gemini AI Assistant (with offline local fallback) ----------
    fun sendAiMessage(userPrompt: String) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty()) return

        val userMsg = AiChatMessage(isUser = true, text = trimmed)
        _chatMessages.value = _chatMessages.value + userMsg

        viewModelScope.launch {
            val prefs = preferences.value
            val todayRoutines = getTodayRoutinesList()
            val completedToday = todayTaskLogs.value.count { it.status == "COMPLETED" }
            val todayEpoch = DateTimeHelper.currentEpochDay()
            val studyToday = dailyActivities.value.find { it.dateEpochDay == todayEpoch }?.studyMinutes ?: 0

            if (!prefs.aiCloudEnabled || !geminiRepo.isOnline()) {
                val localReply = buildOfflineAssistantReply(trimmed, todayRoutines, completedToday, studyToday)
                _chatMessages.value = _chatMessages.value + AiChatMessage(
                    isUser = false,
                    text = localReply,
                    isOfflineFallback = true
                )
                return@launch
            }

            _aiUiState.value = AiUiState.Loading
            val contextSummary = geminiRepo.buildUserContextSummary(
                routines = routines.value,
                alarms = alarms.value,
                subjects = subjects.value,
                completedCountToday = completedToday,
                studyMinutesToday = studyToday
            )

            val streamingId = System.currentTimeMillis() + 1
            var streamAdded = false

            try {
                val reply = geminiRepo.streamChatReply(
                    userPrompt = trimmed,
                    contextSnapshot = contextSummary,
                    history = aiHistory.toList()
                ) { partial ->
                    if (!streamAdded) {
                        streamAdded = true
                        _chatMessages.value = _chatMessages.value + AiChatMessage(
                            id = streamingId,
                            isUser = false,
                            text = partial,
                            isStreaming = true
                        )
                    } else {
                        _chatMessages.value = _chatMessages.value.map { msg ->
                            if (msg.id == streamingId) msg.copy(text = partial) else msg
                        }
                    }
                }

                if (reply.isNotBlank()) {
                    aiHistory.add(content("user") { text(trimmed) })
                    aiHistory.add(content("model") { text(reply) })
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == streamingId) msg.copy(text = reply, isStreaming = false) else msg
                    }
                    _aiUiState.value = AiUiState.Idle
                } else {
                    _aiUiState.value = AiUiState.Error("Gemini returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat timed out", e)
                _aiUiState.value = AiUiState.Error("AI response timed out. Check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat failed", e)
                _aiUiState.value = AiUiState.Error(e.localizedMessage ?: "Failed to connect to Gemini AI.")
            }
        }
    }

    fun requestScheduleProposal(goalPrompt: String) {
        viewModelScope.launch {
            if (!preferences.value.aiCloudEnabled || !geminiRepo.isOnline()) {
                _aiUiState.value = AiUiState.Error(
                    "Internet connection is required for Gemini AI schedule generation. You can still add routines manually or via offline voice commands."
                )
                return@launch
            }
            _aiUiState.value = AiUiState.Loading
            try {
                val todayEpoch = DateTimeHelper.currentEpochDay()
                val completedToday = todayTaskLogs.value.count { it.status == "COMPLETED" }
                val studyToday = dailyActivities.value.find { it.dateEpochDay == todayEpoch }?.studyMinutes ?: 0
                val snapshot = geminiRepo.buildUserContextSummary(
                    routines = routines.value,
                    alarms = alarms.value,
                    subjects = subjects.value,
                    completedCountToday = completedToday,
                    studyMinutesToday = studyToday
                )
                val proposal = geminiRepo.generateScheduleProposal(goalPrompt, snapshot)
                _aiScheduleProposal.value = proposal
                _aiUiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                _aiUiState.value = AiUiState.Error("Schedule generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Schedule proposal failed", e)
                _aiUiState.value = AiUiState.Error(e.localizedMessage ?: "Failed to generate AI schedule proposal.")
            }
        }
    }

    fun confirmAndApplyScheduleProposal() {
        val proposal = _aiScheduleProposal.value ?: return
        viewModelScope.launch {
            proposal.items.forEach { item ->
                val routine = RoutineEntity(
                    title = item.title,
                    notes = item.notes,
                    category = item.category.name,
                    startMinutesOfDay = item.startMinutes,
                    endMinutesOfDay = item.endMinutes,
                    repeatDaysMask = 127,
                    repeatFrequency = RepeatFrequency.DAILY.name
                )
                val id = repo.saveRoutine(routine)
                scheduler.scheduleRoutineReminder(routine.copy(id = id))
            }
            _aiScheduleProposal.value = null
            _statusBanner.value = "Applied ${proposal.items.size} AI-proposed routine items."
        }
    }

    fun dismissScheduleProposal() {
        _aiScheduleProposal.value = null
    }

    fun clearAiError() {
        _aiUiState.value = AiUiState.Idle
    }

    private fun buildOfflineAssistantReply(
        prompt: String,
        todayRoutines: List<RoutineEntity>,
        completedToday: Int,
        studyMinutesToday: Int
    ): String {
        val parsed = VoiceCommandParser.parse(prompt)
        return when (parsed) {
            is VoiceCommandIntent.ReadTodayRoutine,
            is VoiceCommandIntent.QueryNextAlarm,
            is VoiceCommandIntent.ShowTodayProgress -> {
                "Offline Local Engine:\n" +
                    "• Today's Routines: ${todayRoutines.size} scheduled ($completedToday completed)\n" +
                    "• Study Time Today: $studyMinutesToday min\n" +
                    "• Next Alarm: ${nextAlarmTriggerInfo.value?.first?.let { "${it.title} (${DateTimeHelper.formatTime(it.hour, it.minute, false)})" } ?: "None"}\n" +
                    "Connect to internet for full Gemini AI coaching."
            }
            else -> {
                "Offline Mode Active (Internet required for Gemini AI):\n" +
                    "You currently have ${todayRoutines.size} routines today ($completedToday completed) and $studyMinutesToday minutes of study logged.\n" +
                    "Tip: Use the Voice Command bar for offline actions like 'Set an alarm for 6 AM' or 'সন্ধ্যা ৮টায় Physics পড়ার রুটিন তৈরি করো'."
            }
        }
    }

    // ---------- Settings & Backup ----------
    fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            repo.updatePreferences(transform)
            val updated = repo.getPreferencesOnce()
            scheduler.scheduleDailyBriefing(true, updated.morningBriefingEnabled, updated.morningBriefingHour, updated.morningBriefingMinute)
            scheduler.scheduleDailyBriefing(false, updated.nightSummaryEnabled, updated.nightSummaryHour, updated.nightSummaryMinute)
        }
    }

    suspend fun exportBackupJson(): String = backupManager.exportToJson()

    fun importBackupJson(json: String, onDone: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            val res = backupManager.importFromJson(json)
            if (res.isSuccess) {
                repo.getEnabledAlarmsOnce().forEach { scheduler.scheduleAlarm(it) }
                repo.getActiveRemindersOnce().forEach { scheduler.scheduleReminder(it) }
                repo.routinesFlow.first().filter { it.isEnabled }.forEach { scheduler.scheduleRoutineReminder(it) }
            }
            onDone(res)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
