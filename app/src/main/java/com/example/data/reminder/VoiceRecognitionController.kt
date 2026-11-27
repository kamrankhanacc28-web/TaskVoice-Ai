package com.example.data.reminder

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.data.local.TaskLanguage
import com.example.domain.model.VoiceRecognitionCapability
import java.util.Locale

class VoiceRecognitionController(
    private val context: Context
) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var usingOnDeviceRecognizer: Boolean = false
    private var isListeningActive: Boolean = false

    fun inspectCapabilities(
        onResult: (VoiceRecognitionCapability) -> Unit
    ) {
        val systemAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

        val baseMessage = when {
            onDeviceAvailable -> "On-device offline speech recognition is available."
            systemAvailable -> "Offline on-device recognition is unavailable. Use manual text input or explicitly enable the system speech engine."
            else -> "No speech recognition service is installed on this device. Use manual text input below."
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && onDeviceAvailable) {
            val checker = runCatching {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            }.getOrNull()

            if (checker != null) {
                val executor = ContextCompat.getMainExecutor(context)
                var enSupported: Boolean? = null
                var urSupported: Boolean? = null

                fun emitIfReady() {
                    if (enSupported != null && urSupported != null) {
                        runCatching { checker.destroy() }
                        val urduNote = if (urSupported == false) {
                            " Urdu offline pack is not installed; English offline is ${if (enSupported == true) "ready" else "unavailable"}."
                        } else {
                            ""
                        }
                        onResult(
                            VoiceRecognitionCapability(
                                isOnDeviceSupported = true,
                                isSystemRecognizerAvailable = systemAvailable,
                                englishOfflineSupported = enSupported,
                                urduOfflineSupported = urSupported,
                                detailMessage = baseMessage + urduNote
                            )
                        )
                    }
                }

                checkLanguageSupport(checker, executor, TaskLanguage.ENGLISH) { supported ->
                    enSupported = supported
                    emitIfReady()
                }
                checkLanguageSupport(checker, executor, TaskLanguage.URDU) { supported ->
                    urSupported = supported
                    emitIfReady()
                }
                return
            }
        }

        onResult(
            VoiceRecognitionCapability(
                isOnDeviceSupported = onDeviceAvailable,
                isSystemRecognizerAvailable = systemAvailable,
                englishOfflineSupported = if (onDeviceAvailable) true else null,
                urduOfflineSupported = null,
                detailMessage = baseMessage
            )
        )
    }

    private fun checkLanguageSupport(
        recognizer: SpeechRecognizer,
        executor: java.util.concurrent.Executor,
        language: TaskLanguage,
        callback: (Boolean) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            callback(false)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        }
        runCatching {
            recognizer.checkRecognitionSupport(
                intent,
                executor,
                object : android.speech.RecognitionSupportCallback {
                    override fun onSupportResult(support: android.speech.RecognitionSupport) {
                        val allSupported = (
                            support.installedOnDeviceLanguages +
                                support.supportedOnDeviceLanguages
                            ).map { it.lowercase(Locale.US) }
                        val prefix = language.toLocale().language.lowercase(Locale.US)
                        callback(allSupported.any { it.startsWith(prefix) })
                    }

                    override fun onError(error: Int) {
                        callback(false)
                    }
                }
            )
        }.onFailure {
            callback(false)
        }
    }

    fun startListening(
        language: TaskLanguage,
        allowSystemEngineFallback: Boolean,
        onReady: () -> Unit,
        onRmsNormalized: (Float) -> Unit,
        onPartialTranscript: (String) -> Unit,
        onFinalTranscript: (String) -> Unit,
        onError: (title: String, message: String, allowFallbackOption: Boolean) -> Unit
    ) {
        stopAndDestroy()

        val onDeviceAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        val systemAvailable = SpeechRecognizer.isRecognitionAvailable(context)

        if (!onDeviceAvailable && !allowSystemEngineFallback) {
            onError(
                "Offline Recognition Unavailable",
                "On-device offline speech recognition isn't available on this device, and audio is never sent externally without your consent. Type your command below or tap \"Use System Speech\".",
                systemAvailable
            )
            return
        }

        if (!onDeviceAvailable && !systemAvailable) {
            onError(
                "Speech Engine Unavailable",
                "No speech recognition service is available on this device. Please type your command manually below.",
                false
            )
            return
        }

        val recognizer = try {
            if (onDeviceAvailable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                usingOnDeviceRecognizer = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                usingOnDeviceRecognizer = false
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (_: Throwable) {
            onError(
                "Speech Engine Unavailable",
                "Could not initialize speech recognizer. Please use manual text input below.",
                false
            )
            return
        }

        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningActive = true
                onReady()
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                // Typical speech RMS range: -2f..10f dB -> normalize cleanly into 0.1f..1.0f
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.12f, 1.0f)
                onRmsNormalized(normalized)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListeningActive = false
                onRmsNormalized(0.15f)
            }

            override fun onError(error: Int) {
                isListeningActive = false
                val (title, msg) = mapSpeechError(error, language, usingOnDeviceRecognizer)
                onError(title, msg, false)
            }

            override fun onResults(results: Bundle?) {
                isListeningActive = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty().trim()
                if (spoken.isBlank()) {
                    onError(
                        "No Speech Detected",
                        "No speech was detected. Tap the microphone to speak again or type your command below.",
                        false
                    )
                } else {
                    onFinalTranscript(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!partial.isNullOrBlank()) {
                    onPartialTranscript(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

        try {
            recognizer.startListening(intent)
        } catch (_: SecurityException) {
            isListeningActive = false
            onError(
                "Microphone Permission Required",
                "Grant microphone permission to use voice recognition, or type your command below.",
                false
            )
        } catch (_: Throwable) {
            isListeningActive = false
            onError(
                "Speech Recognition Error",
                "Unable to start speech capture. Please try again or type your command below.",
                false
            )
        }
    }

    fun stopListening() {
        isListeningActive = false
        runCatching { speechRecognizer?.stopListening() }
    }

    fun stopAndDestroy() {
        isListeningActive = false
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun mapSpeechError(
        errorCode: Int,
        language: TaskLanguage,
        wasOnDevice: Boolean
    ): Pair<String, String> {
        return when (errorCode) {
            SpeechRecognizer.ERROR_NO_MATCH ->
                "No Speech Detected" to "I didn't catch a clear command. Tap the microphone to try again or type manually below."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "Recognition Timeout" to "Listening timed out before speech was detected. Tap the mic to speak again or type below."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone Permission Denied" to "Microphone permission is required for voice commands. Grant permission or use manual text input."
            SpeechRecognizer.ERROR_AUDIO ->
                "Microphone Audio Error" to "Could not read audio from the microphone. Ensure no other app is recording, or type below."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "Language Unavailable" to "${language.label} speech recognition is not installed on this engine. Switch language or use manual text input."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Offline Recognition Unavailable" to if (wasOnDevice) {
                    "Offline speech pack for ${language.label} is not available. Please type your command below."
                } else {
                    "Network unavailable for system speech recognition. Switch to manual text input below."
                }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                "Recognizer Busy" to "The speech engine is resetting. Tap the microphone again in a moment."
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                "Speech Service Unavailable" to "The speech service disconnected. You can continue using manual text input below."
            else ->
                "Recognition Error" to "Speech recognition could not complete (code $errorCode). Please retry or type your command below."
        }
    }
}
