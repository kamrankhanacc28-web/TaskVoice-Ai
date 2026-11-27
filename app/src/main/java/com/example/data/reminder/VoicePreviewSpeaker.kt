package com.example.data.reminder

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.local.TaskLanguage
import com.example.data.local.UserPreferences
import com.example.domain.usecase.DateTimeHelper
import java.util.Locale

class VoicePreviewSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var activeEnginePkg: String = ""
    private var isReady = false
    private var pendingSpeak: (() -> Unit)? = null

    private fun ensureInitialized(
        enginePackage: String,
        onReady: () -> Unit,
        onInitError: () -> Unit
    ) {
        if (tts != null && isReady && activeEnginePkg == enginePackage) {
            onReady()
            return
        }
        if (tts != null && activeEnginePkg != enginePackage) {
            shutdown()
        }
        pendingSpeak = onReady
        activeEnginePkg = enginePackage
        val listener = TextToSpeech.OnInitListener { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                pendingSpeak?.invoke()
                pendingSpeak = null
            } else {
                pendingSpeak = null
                onInitError()
            }
        }
        tts = if (enginePackage.isNotBlank()) {
            TextToSpeech(appContext, listener, enginePackage)
        } else {
            TextToSpeech(appContext, listener)
        }
    }

    fun preview(
        title: String,
        hour: Int,
        minute: Int,
        use24Hour: Boolean,
        language: TaskLanguage,
        preferences: UserPreferences = UserPreferences(),
        onSpeakingStateChanged: (isSpeaking: Boolean, feedbackMessage: String?) -> Unit
    ) {
        val speakAction = {
            val engine = tts
            if (engine == null || !isReady) {
                onSpeakingStateChanged(false, "Text-to-Speech service is unavailable on this device.")
            } else {
                val matchedLocale = language.candidateLocales().firstOrNull { locale ->
                    runCatching { engine.isLanguageAvailable(locale) }
                        .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
                }

                if (matchedLocale == null) {
                    onSpeakingStateChanged(
                        false,
                        "${language.label} TTS voice is not installed on this device."
                    )
                } else {
                    val targetVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
                    val descriptors = targetVoices.map { v ->
                        VoiceDescriptor(
                            name = v.name,
                            languageCode = v.locale?.language.orEmpty(),
                            countryCode = v.locale?.country.orEmpty(),
                            features = v.features?.toSet().orEmpty(),
                            isNetworkRequired = v.isNetworkConnectionRequired,
                            quality = v.quality
                        )
                    }
                    val availability = VoiceGenderClassifier.buildLanguageAvailability(
                        language = language,
                        installedVoices = descriptors,
                        ttsLanguageCheckResult = TextToSpeech.LANG_AVAILABLE,
                        engineLabel = ""
                    )
                    val preferredVoiceName = if (language == preferences.preferredLanguage) {
                        preferences.preferredVoiceName
                    } else ""
                    val resolvedDescriptor = VoiceGenderClassifier.resolveBestVoiceForPreferences(
                        availability = availability,
                        preferredGender = preferences.preferredVoiceGender,
                        preferredVoiceName = preferredVoiceName
                    )
                    val resolvedVoice = resolvedDescriptor?.let { desc ->
                        targetVoices.firstOrNull { it.name == desc.name }
                    }
                    if (resolvedVoice != null) {
                        engine.voice = resolvedVoice
                    } else {
                        engine.language = matchedLocale
                    }

                    engine.setSpeechRate(preferences.speechSpeed.coerceIn(0.5f, 2.0f))
                    engine.setPitch(preferences.speechPitch.coerceIn(0.5f, 2.0f))

                    val taskLabel = title.trim().ifEmpty {
                        when (language) {
                            TaskLanguage.URDU -> "صبح کا معمول"
                            TaskLanguage.PASHTO -> "د سهار معمول"
                            TaskLanguage.ENGLISH -> "Morning Routine"
                        }
                    }
                    val formattedTime = DateTimeHelper.formatTime(hour, minute, use24Hour)
                    val utteranceText = when (language) {
                        TaskLanguage.URDU -> "یاد دہانی: $taskLabel، وقت $formattedTime"
                        TaskLanguage.PASHTO -> "یادونه: $taskLabel، وخت $formattedTime"
                        TaskLanguage.ENGLISH -> "Reminder: $taskLabel at $formattedTime"
                    }

                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            onSpeakingStateChanged(true, null)
                        }

                        override fun onDone(utteranceId: String?) {
                            onSpeakingStateChanged(false, null)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            onSpeakingStateChanged(false, "Unable to play voice preview.")
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            onSpeakingStateChanged(false, "Unable to play voice preview.")
                        }
                    })

                    val params = Bundle().apply {
                        putFloat(
                            TextToSpeech.Engine.KEY_PARAM_VOLUME,
                            preferences.speechVolume.coerceIn(0.0f, 1.0f)
                        )
                    }
                    val result = engine.speak(
                        utteranceText,
                        TextToSpeech.QUEUE_FLUSH,
                        params,
                        "taskvoice_preview_${System.currentTimeMillis()}"
                    )
                    if (result == TextToSpeech.ERROR) {
                        onSpeakingStateChanged(false, "Text-to-Speech failed to start.")
                    }
                }
            }
        }

        ensureInitialized(
            enginePackage = preferences.ttsEnginePackage,
            onReady = {
                onSpeakingStateChanged(true, null)
                speakAction()
            },
            onInitError = {
                onSpeakingStateChanged(false, "Text-to-Speech engine failed to initialize.")
            }
        )
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        pendingSpeak = null
        isReady = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
