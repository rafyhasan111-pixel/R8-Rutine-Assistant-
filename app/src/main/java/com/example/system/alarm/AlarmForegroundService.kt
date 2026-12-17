package com.example.system.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.R8Application
import com.example.data.local.entity.AlarmSoundType
import com.example.domain.time.DateTimeHelper
import com.example.system.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "AlarmForegroundService"

data class ActiveAlarmAlert(
    val alarmId: Long,
    val title: String,
    val snoozeMinutes: Int,
    val isUltraProSelfie: Boolean = false,
    val startedAtMillis: Long = System.currentTimeMillis()
)

class AlarmForegroundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var serviceJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        const val ACTION_START_ALARM = "com.example.r8.START_ALARM"
        const val ACTION_STOP_ALARM = "com.example.r8.STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.r8.SNOOZE_ALARM"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_IS_ULTRA_PRO = "extra_is_ultra_pro"
        private const val FOREGROUND_NOTIFICATION_ID = 8001

        private val _activeAlert = MutableStateFlow<ActiveAlarmAlert?>(null)
        val activeAlert: StateFlow<ActiveAlarmAlert?> = _activeAlert.asStateFlow()

        fun startAlarmNow(
            context: Context,
            alarmId: Long,
            title: String,
            snoozeMinutes: Int,
            isUltraProSelfie: Boolean
        ) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_START_ALARM
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(EXTRA_IS_ULTRA_PRO, isUltraProSelfie)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopActiveAlarm(context: Context) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            context.startService(intent)
        }

        fun snoozeActiveAlarm(context: Context, alarmId: Long, title: String, snoozeMinutes: Int) {
            val intent = Intent(context, AlarmForegroundService::class.java).apply {
                action = ACTION_SNOOZE_ALARM
                putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
            context.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE_ALARM -> {
                val alarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L)
                val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Alarm"
                val snoozeMin = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
                if (alarmId > 0) {
                    AlarmScheduler(this).scheduleSnooze(alarmId, title, snoozeMin)
                }
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                val alarmId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, -1L) ?: -1L
                val title = intent?.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "R8 Alarm"
                val snoozeMin = intent?.getIntExtra(EXTRA_SNOOZE_MINUTES, 10) ?: 10
                val isUltraPro = intent?.getBooleanExtra(EXTRA_IS_ULTRA_PRO, false) ?: false

                acquireWakeLock()
                val notification = NotificationHelper.buildAlarmForegroundNotification(
                    this, alarmId, title, snoozeMin, isUltraPro
                )
                startForeground(FOREGROUND_NOTIFICATION_ID, notification)
                _activeAlert.value = ActiveAlarmAlert(
                    alarmId = alarmId,
                    title = title,
                    snoozeMinutes = snoozeMin,
                    isUltraProSelfie = isUltraPro
                )

                startContinuousAlarmAudioAndVoice(alarmId, title, isUltraPro)
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "R8Assistant:AlarmWakeLock").apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1000L) // Safety ceiling; released immediately on stop/snooze
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun startContinuousAlarmAudioAndVoice(
        alarmId: Long,
        fallbackTitle: String,
        fallbackUltraPro: Boolean
    ) {
        serviceJob?.cancel()
        serviceJob = CoroutineScope(Dispatchers.Main).launch {
            val app = application as R8Application
            val alarm = if (alarmId > 0) app.repository.getAlarmById(alarmId) else null
            val prefs = app.repository.getPreferencesOnce()
            val isUltraPro = alarm?.isUltraProSelfie ?: fallbackUltraPro

            // Ensure activeAlert reflects persisted DB flag if fetched from DB
            _activeAlert.value = _activeAlert.value?.copy(isUltraProSelfie = isUltraPro)

            playAlarmTone(alarm?.soundType ?: prefs.defaultAlarmSound.name)
            vibratePulse()

            // Continuous alarm loop: keeps ringing & repeating voice reminder until user explicitly stops or snoozes
            while (isActive) {
                if (alarm == null || alarm.voiceAnnouncementEnabled) {
                    delay(1500)
                    mediaPlayer?.setVolume(0.25f, 0.25f)
                    val customMsg = alarm?.customVoiceMessage.orEmpty().trim()
                    val title = alarm?.title ?: fallbackTitle
                    val timeStrEn = alarm?.let { DateTimeHelper.formatTime(it.hour, it.minute, false, false) } ?: ""
                    val timeStrBn = alarm?.let { DateTimeHelper.formatTime(it.hour, it.minute, false, true) } ?: ""

                    if (customMsg.isNotBlank()) {
                        app.voiceEngine.speakAutoDetected(
                            text = customMsg,
                            prefs = prefs,
                            volumeOverride = alarm?.voiceVolume,
                            speedOverride = alarm?.speechSpeed
                        )
                    } else if (isUltraPro) {
                        val bnMsg = "আল্ট্রা প্রো অ্যালার্ম! সময় $timeStrBn। অ্যালার্ম বন্ধ করতে উঠে দাঁড়ান এবং সেলফি তুলুন: $title।"
                        val enMsg = "Ultra Pro Alarm! $timeStrEn. Wake up and take a selfie to stop: $title."
                        app.voiceEngine.speakBilingual(
                            bengaliText = bnMsg,
                            englishText = enMsg,
                            prefs = prefs,
                            volumeOverride = alarm?.voiceVolume,
                            speedOverride = alarm?.speechSpeed
                        )
                    } else {
                        val bnMsg = "এখন $timeStrBn বাজে। তোমার অ্যালার্ম: $title।"
                        val enMsg = "It is $timeStrEn. Alarm reminder: $title."
                        app.voiceEngine.speakBilingual(
                            bengaliText = bnMsg,
                            englishText = enMsg,
                            prefs = prefs,
                            volumeOverride = alarm?.voiceVolume,
                            speedOverride = alarm?.speechSpeed
                        )
                    }
                    delay(5000)
                    mediaPlayer?.setVolume(0.95f, 0.95f)
                }
                delay(20_000)
            }
        }
    }

    private fun playAlarmTone(soundType: String) {
        stopAudio()
        try {
            val uri = when (soundType) {
                AlarmSoundType.SOFT_DAWN.name ->
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                AlarmSoundType.CYBER_CHIME.name,
                AlarmSoundType.COSMIC_PULSE.name ->
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            if (uri != null) {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(this@AlarmForegroundService, uri)
                    isLooping = true
                    setVolume(0.95f, 0.95f)
                    prepare()
                    start()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to play alarm ringtone", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse() {
        runCatching {
            val pattern = longArrayOf(0, 600, 400, 600, 400)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                val vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    vib.vibrate(pattern, 0)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun stopVibration() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.cancel()
            } else {
                val vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                vib.cancel()
            }
        }
    }

    private fun stopAudio() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun stopAlarmAndSelf() {
        serviceJob?.cancel()
        stopAudio()
        stopVibration()
        releaseWakeLock()
        _activeAlert.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceJob?.cancel()
        stopAudio()
        stopVibration()
        releaseWakeLock()
        _activeAlert.value = null
        super.onDestroy()
    }
}
