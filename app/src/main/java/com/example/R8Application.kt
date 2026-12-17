package com.example

import android.app.Application
import com.example.data.ai.GeminiAssistantRepository
import com.example.data.backup.BackupManager
import com.example.data.local.R8Database
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.R8Repository
import com.example.system.alarm.AlarmScheduler
import com.example.system.notification.NotificationHelper
import com.example.system.voice.BilingualVoiceEngine
import com.example.system.voice.SpeechInputManager
import com.example.system.worker.DailyMaintenanceWorker

class R8Application : Application() {

    lateinit var database: R8Database
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var repository: R8Repository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var alarmScheduler: AlarmScheduler
        private set
    lateinit var voiceEngine: BilingualVoiceEngine
        private set
    lateinit var speechInputManager: SpeechInputManager
        private set
    lateinit var geminiRepository: GeminiAssistantRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = R8Database.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        repository = R8Repository(database, settingsDataStore)
        backupManager = BackupManager(database, settingsDataStore)
        alarmScheduler = AlarmScheduler(this)
        voiceEngine = BilingualVoiceEngine(this)
        speechInputManager = SpeechInputManager(this)
        geminiRepository = GeminiAssistantRepository(this)

        NotificationHelper.ensureChannels(this)
        DailyMaintenanceWorker.enqueuePeriodic(this)
    }

    override fun onTerminate() {
        voiceEngine.shutdown()
        super.onTerminate()
    }
}
