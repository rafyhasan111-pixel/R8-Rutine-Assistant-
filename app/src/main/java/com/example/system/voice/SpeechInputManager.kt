package com.example.system.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechInputState(
    val isAvailable: Boolean = false,
    val isListening: Boolean = false,
    val rmsDb: Float = 0f,
    val partialText: String = "",
    val finalText: String = "",
    val error: String? = null,
    val localeTag: String = "bn-BD"
)

class SpeechInputManager(context: Context) {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        SpeechInputState(isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val state: StateFlow<SpeechInputState> = _state.asStateFlow()

    fun refreshAvailability() {
        _state.value = _state.value.copy(
            isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    }

    fun startListening(localeTag: String = _state.value.localeTag) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                isAvailable = false,
                isListening = false,
                error = "Speech recognition service is unavailable on this device. Please use text input."
            )
            return
        }

        stopListening()
        _state.value = _state.value.copy(
            isAvailable = true,
            isListening = true,
            partialText = "",
            finalText = "",
            error = null,
            localeTag = localeTag
        )

        recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    _state.value = _state.value.copy(rmsDb = rmsdB.coerceIn(0f, 12f))
                }

                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
                }

                override fun onError(errorCode: Int) {
                    val msg = when (errorCode) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Speech client error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice recognition offline engine busy; try text input"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again or type your command."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer is busy"
                        SpeechRecognizer.ERROR_SERVER -> "Speech service error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                        else -> "Speech recognition error ($errorCode)"
                    }
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        error = msg
                    )
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        finalText = text,
                        error = if (text.isBlank()) "No speech recognized." else null
                    )
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        _state.value = _state.value.copy(partialText = text)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer?.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun clearResult() {
        _state.value = _state.value.copy(partialText = "", finalText = "", error = null)
    }

    fun toggleLocale() {
        val next = if (_state.value.localeTag == "bn-BD") "en-US" else "bn-BD"
        _state.value = _state.value.copy(localeTag = next)
    }
}
