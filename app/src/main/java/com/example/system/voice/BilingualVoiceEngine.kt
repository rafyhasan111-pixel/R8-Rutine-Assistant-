package com.example.system.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.local.entity.RoutineEntity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.VoiceMode
import com.example.domain.time.DateTimeHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "BilingualVoiceEngine"

data class TtsStatus(
    val isInitialized: Boolean = false,
    val isBengaliAvailable: Boolean = false,
    val isEnglishAvailable: Boolean = false,
    val isSpeaking: Boolean = false,
    val availableBengaliLocale: Locale? = null,
    val errorMessage: String? = null
)

class BilingualVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private val pendingQueue = mutableListOf<Pair<String, Locale>>()

    init {
        initTts()
    }

    fun initTts() {
        try {
            tts?.shutdown()
            tts = TextToSpeech(appContext) { initResult ->
                if (initResult == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val bnBd = Locale("bn", "BD")
                    val bnIn = Locale("bn", "IN")
                    val bnBdAvail = engine.isLanguageAvailable(bnBd) >= TextToSpeech.LANG_AVAILABLE
                    val bnInAvail = engine.isLanguageAvailable(bnIn) >= TextToSpeech.LANG_AVAILABLE
                    val chosenBn = when {
                        bnBdAvail -> bnBd
                        bnInAvail -> bnIn
                        else -> null
                    }
                    val enAvail = engine.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE

                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _status.value = _status.value.copy(isSpeaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _status.value = _status.value.copy(isSpeaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _status.value = _status.value.copy(isSpeaking = false)
                        }
                    })

                    _status.value = TtsStatus(
                        isInitialized = true,
                        isBengaliAvailable = chosenBn != null,
                        isEnglishAvailable = enAvail,
                        isSpeaking = false,
                        availableBengaliLocale = chosenBn,
                        errorMessage = null
                    )

                    if (pendingQueue.isNotEmpty()) {
                        val copy = pendingQueue.toList()
                        pendingQueue.clear()
                        copy.forEachIndexed { index, (text, locale) ->
                            speakWithLocale(
                                text = text,
                                locale = locale,
                                queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                            )
                        }
                    }
                } else {
                    _status.value = TtsStatus(
                        isInitialized = false,
                        errorMessage = "TextToSpeech engine initialization failed (code $initResult)."
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize TTS", e)
            _status.value = TtsStatus(isInitialized = false, errorMessage = e.localizedMessage)
        }
    }

    fun speakBilingual(
        bengaliText: String,
        englishText: String,
        prefs: UserPreferences,
        volumeOverride: Float? = null,
        speedOverride: Float? = null
    ) {
        val speed = (speedOverride ?: prefs.voiceSpeed).coerceIn(0.5f, 2.0f)
        val pitch = prefs.voicePitch.coerceIn(0.5f, 2.0f)
        val volume = (volumeOverride ?: prefs.voiceVolume).coerceIn(0f, 1f)

        when (prefs.voiceMode) {
            VoiceMode.BENGALI_ONLY -> {
                speakStrictBengali(bengaliText, speed, pitch, volume)
            }
            VoiceMode.ENGLISH_ONLY -> {
                speakEnglish(englishText, speed, pitch, volume)
            }
            VoiceMode.BILINGUAL -> {
                if (_status.value.isBengaliAvailable) {
                    val bnLoc = _status.value.availableBengaliLocale ?: Locale("bn", "BD")
                    speakWithLocale(bengaliText, bnLoc, TextToSpeech.QUEUE_FLUSH, speed, pitch, volume)
                    speakWithLocale(englishText, Locale.US, TextToSpeech.QUEUE_ADD, speed, pitch, volume)
                } else {
                    // Never silently replace Bengali with English for the Bengali segment; notify status error
                    _status.value = _status.value.copy(
                        errorMessage = "Bengali TTS voice not installed. Speaking English part only; install Bengali voice in TTS settings."
                    )
                    speakEnglish(englishText, speed, pitch, volume)
                }
            }
            VoiceMode.AUTO -> {
                if (prefs.appLanguage == AppLanguage.BENGALI) {
                    speakStrictBengali(bengaliText, speed, pitch, volume)
                } else {
                    speakEnglish(englishText, speed, pitch, volume)
                }
            }
        }
    }

    fun speakAutoDetected(
        text: String,
        prefs: UserPreferences,
        volumeOverride: Float? = null,
        speedOverride: Float? = null
    ) {
        val hasBengaliScript = text.any { it in '\u0980'..'\u09FF' }
        val speed = (speedOverride ?: prefs.voiceSpeed).coerceIn(0.5f, 2.0f)
        val pitch = prefs.voicePitch.coerceIn(0.5f, 2.0f)
        val volume = (volumeOverride ?: prefs.voiceVolume).coerceIn(0f, 1f)

        if (hasBengaliScript || prefs.voiceMode == VoiceMode.BENGALI_ONLY) {
            speakStrictBengali(text, speed, pitch, volume)
        } else {
            speakEnglish(text, speed, pitch, volume)
        }
    }

    private fun speakStrictBengali(
        text: String,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        volume: Float = 0.9f
    ) {
        val bnLoc = _status.value.availableBengaliLocale
        if (!_status.value.isInitialized) {
            pendingQueue.add(text to Locale("bn", "BD"))
            return
        }
        if (bnLoc == null || !_status.value.isBengaliAvailable) {
            // Explicit rule: Do NOT silently replace Bengali with English!
            _status.value = _status.value.copy(
                errorMessage = "Bengali voice pack is unavailable on this device. Please install Bengali TTS data in Android Settings."
            )
            Log.w(TAG, "Bengali TTS requested, but Bengali voice is not installed.")
            return
        }
        speakWithLocale(text, bnLoc, TextToSpeech.QUEUE_FLUSH, speed, pitch, volume)
    }

    private fun speakEnglish(
        text: String,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        volume: Float = 0.9f
    ) {
        if (!_status.value.isInitialized) {
            pendingQueue.add(text to Locale.US)
            return
        }
        speakWithLocale(text, Locale.US, TextToSpeech.QUEUE_FLUSH, speed, pitch, volume)
    }

    private fun speakWithLocale(
        text: String,
        locale: Locale,
        queueMode: Int,
        speed: Float = 1.0f,
        pitch: Float = 1.0f,
        volume: Float = 0.9f
    ) {
        val engine = tts ?: return
        engine.language = locale
        engine.setSpeechRate(speed)
        engine.setPitch(pitch)
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }
        val utteranceId = "r8_${System.currentTimeMillis()}_${text.hashCode()}"
        engine.speak(text, queueMode, params, utteranceId)
    }

    fun stop() {
        tts?.stop()
        _status.value = _status.value.copy(isSpeaking = false)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    fun clearError() {
        _status.value = _status.value.copy(errorMessage = null)
    }

    companion object {
        fun openTtsSettings(context: Context) {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure {
                    val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(installIntent) }
                }
        }

        fun buildMorningBriefingMessages(
            routines: List<RoutineEntity>,
            studyGoalMinutes: Int,
            activeReminderCount: Int,
            includeTasks: Boolean,
            includeStudyGoal: Boolean,
            includeReminders: Boolean
        ): Pair<String, String> {
            val bnDay = DateTimeHelper.dayNameForVoice(true)
            val enDay = DateTimeHelper.dayNameForVoice(false)

            val bnSb = StringBuilder("সুপ্রভাত! আজ $bnDay। ")
            val enSb = StringBuilder("Good morning! Today is $enDay. ")

            if (includeTasks) {
                if (routines.isEmpty()) {
                    bnSb.append("আজকের জন্য কোনো নির্ধারিত রুটিন নেই। ")
                    enSb.append("You have no routines scheduled yet for today. ")
                } else {
                    bnSb.append("আজ তোমার মোট ${DateTimeHelper.toBengaliNumber(routines.size)}টি কাজ রয়েছে। ")
                    enSb.append("You have ${routines.size} tasks scheduled today. ")
                    val first = routines.first()
                    val bnTime = DateTimeHelper.formatMinutesOfDay(first.startMinutesOfDay, false, true)
                    val enTime = DateTimeHelper.formatMinutesOfDay(first.startMinutesOfDay, false, false)
                    bnSb.append("প্রথম কাজ ${first.title}, সময় $bnTime। ")
                    enSb.append("Your first activity is ${first.title} at $enTime. ")
                }
            }
            if (includeReminders && activeReminderCount > 0) {
                bnSb.append("তোমার ${DateTimeHelper.toBengaliNumber(activeReminderCount)}টি গুরুত্বপূর্ণ রিমাইন্ডার রয়েছে। ")
                enSb.append("You have $activeReminderCount active reminders. ")
            }
            if (includeStudyGoal && studyGoalMinutes > 0) {
                bnSb.append("আজকের পড়াশোনার লক্ষ্য ${DateTimeHelper.toBengaliNumber(studyGoalMinutes)} মিনিট। ")
                enSb.append("Daily study target is $studyGoalMinutes minutes. ")
            }
            bnSb.append("তোমার দিনটি সুন্দর হোক।")
            enSb.append("Have a productive day ahead.")
            return bnSb.toString() to enSb.toString()
        }

        fun buildNightSummaryMessages(
            totalTasks: Int,
            completedTasks: Int,
            studyMinutes: Int,
            tomorrowFirstRoutine: RoutineEntity?
        ): Pair<String, String> {
            val incomplete = (totalTasks - completedTasks).coerceAtLeast(0)
            val pct = if (totalTasks > 0) (completedTasks * 100) / totalTasks else 0

            val bnSb = StringBuilder(
                "শুভ রাত্রি! আজকের সারসংক্ষেপ: তোমার ${DateTimeHelper.toBengaliNumber(totalTasks)}টি কাজের মধ্যে " +
                    "${DateTimeHelper.toBengaliNumber(completedTasks)}টি সম্পন্ন হয়েছে এবং " +
                    "${DateTimeHelper.toBengaliNumber(incomplete)}টি বাকি রয়েছে। " +
                    "উৎপাদনশীলতা ${DateTimeHelper.toBengaliNumber(pct)} শতাংশ। " +
                    "আজ পড়াশোনা হয়েছে ${DateTimeHelper.toBengaliNumber(studyMinutes)} মিনিট। "
            )
            val enSb = StringBuilder(
                "Good night! Here is today's summary: $completedTasks out of $totalTasks tasks completed, " +
                    "$incomplete remaining. Productivity is $pct percent. " +
                    "Total study time today is $studyMinutes minutes. "
            )

            if (tomorrowFirstRoutine != null) {
                val bnT = DateTimeHelper.formatMinutesOfDay(tomorrowFirstRoutine.startMinutesOfDay, false, true)
                val enT = DateTimeHelper.formatMinutesOfDay(tomorrowFirstRoutine.startMinutesOfDay, false, false)
                bnSb.append("আগামীকালের প্রথম কাজ ${tomorrowFirstRoutine.title} সকাল $bnT-এ।")
                enSb.append("Tomorrow's first activity is ${tomorrowFirstRoutine.title} at $enT.")
            }
            return bnSb.toString() to enSb.toString()
        }
    }
}
