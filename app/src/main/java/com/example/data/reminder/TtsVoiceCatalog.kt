package com.example.data.reminder

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.local.TaskLanguage
import com.example.data.local.VoiceGenderPreference
import java.util.Locale

data class TtsEngineItem(
    val label: String,
    val packageName: String
)

data class VoiceDescriptor(
    val name: String,
    val languageCode: String,
    val countryCode: String,
    val features: Set<String>,
    val isNetworkRequired: Boolean,
    val quality: Int
)

data class LanguageVoiceAvailability(
    val language: TaskLanguage,
    val isLanguageInstalled: Boolean,
    val availableVoices: List<VoiceDescriptor>,
    val maleVoice: VoiceDescriptor?,
    val femaleVoice: VoiceDescriptor?,
    val defaultVoice: VoiceDescriptor?,
    val statusMessage: String?
) {
    val supportsMale: Boolean get() = maleVoice != null
    val supportsFemale: Boolean get() = femaleVoice != null
    val supportsBothGenders: Boolean get() = maleVoice != null && femaleVoice != null
}

data class TtsCatalogSnapshot(
    val isLoaded: Boolean = false,
    val engines: List<TtsEngineItem> = emptyList(),
    val activeEnginePackage: String = "",
    val activeEngineLabel: String = "",
    val languageAvailability: Map<TaskLanguage, LanguageVoiceAvailability> = emptyMap(),
    val engineError: String? = null
)

object VoiceGenderClassifier {

    private val femaleTokens = setOf(
        "female", "woman", "girl", "sfg", "tpf", "iob", "iol", "tpc", "esf", "vpf", "kpf", "af0"
    )
    private val maleTokens = setOf(
        "male", "man", "boy", "iom", "tpd", "sfb", "gba", "vpm", "kpm", "am0"
    )

    fun classifyGender(voice: VoiceDescriptor): VoiceGenderPreference? {
        val featureText = voice.features.joinToString(" ").lowercase(Locale.US)
        val nameLower = voice.name.lowercase(Locale.US)

        if (featureText.contains("female") || nameLower.contains("female")) {
            return VoiceGenderPreference.FEMALE
        }
        if (featureText.contains("male") || Regex("""\bmale\b""").containsMatchIn(nameLower)) {
            return VoiceGenderPreference.MALE
        }

        val nameParts = nameLower.split('-', '_', '#', ' ')
        if (nameParts.any { it in femaleTokens }) return VoiceGenderPreference.FEMALE
        if (nameParts.any { it in maleTokens }) return VoiceGenderPreference.MALE

        return null
    }

    fun buildLanguageAvailability(
        language: TaskLanguage,
        installedVoices: List<VoiceDescriptor>,
        ttsLanguageCheckResult: Int,
        engineLabel: String
    ): LanguageVoiceAvailability {
        val targetLangCodes = language.candidateLocales().map { it.language.lowercase(Locale.US) }.toSet()
        val matchingVoices = installedVoices
            .filter { it.languageCode.lowercase(Locale.US) in targetLangCodes }
            .sortedWith(
                compareBy<VoiceDescriptor> { it.isNetworkRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )

        val isAvailable = matchingVoices.isNotEmpty() ||
            ttsLanguageCheckResult == TextToSpeech.LANG_AVAILABLE ||
            ttsLanguageCheckResult == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            ttsLanguageCheckResult == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE

        if (!isAvailable) {
            return LanguageVoiceAvailability(
                language = language,
                isLanguageInstalled = false,
                availableVoices = emptyList(),
                maleVoice = null,
                femaleVoice = null,
                defaultVoice = null,
                statusMessage = "${language.label} voice data is not installed on ${engineLabel.ifBlank { "this device's TTS engine" }}."
            )
        }

        val classified = matchingVoices.map { it to classifyGender(it) }
        val maleVoice = classified.firstOrNull { it.second == VoiceGenderPreference.MALE }?.first
        val femaleVoice = classified.firstOrNull { it.second == VoiceGenderPreference.FEMALE }?.first
        val defaultVoice = matchingVoices.firstOrNull()

        val statusNote = when {
            matchingVoices.isEmpty() ->
                "${language.label} is supported via the engine default voice; individual male/female voice profiles are not exposed by ${engineLabel.ifBlank { "this engine" }}."
            maleVoice == null && femaleVoice == null ->
                "${language.label} has ${matchingVoices.size} installed voice(s), but ${engineLabel.ifBlank { "this engine" }} does not expose separate Male/Female profiles."
            maleVoice == null ->
                "Male voice is not available for ${language.label} on ${engineLabel.ifBlank { "this engine" }}."
            femaleVoice == null ->
                "Female voice is not available for ${language.label} on ${engineLabel.ifBlank { "this engine" }}."
            else -> null
        }

        return LanguageVoiceAvailability(
            language = language,
            isLanguageInstalled = true,
            availableVoices = matchingVoices,
            maleVoice = maleVoice,
            femaleVoice = femaleVoice,
            defaultVoice = defaultVoice,
            statusMessage = statusNote
        )
    }

    fun resolveBestVoiceForPreferences(
        availability: LanguageVoiceAvailability?,
        preferredGender: VoiceGenderPreference,
        preferredVoiceName: String
    ): VoiceDescriptor? {
        if (availability == null || !availability.isLanguageInstalled) return null
        if (preferredVoiceName.isNotBlank()) {
            availability.availableVoices.firstOrNull { it.name == preferredVoiceName }?.let { return it }
        }
        return when (preferredGender) {
            VoiceGenderPreference.MALE -> availability.maleVoice ?: availability.defaultVoice
            VoiceGenderPreference.FEMALE -> availability.femaleVoice ?: availability.defaultVoice
        }
    }
}

class TtsCatalogController(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var currentEnginePkg: String = ""
    private var isReady: Boolean = false

    fun loadCatalog(
        enginePackage: String,
        onCatalogReady: (TtsCatalogSnapshot) -> Unit
    ) {
        shutdown()
        currentEnginePkg = enginePackage

        val listener = TextToSpeech.OnInitListener { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                isReady = false
                onCatalogReady(
                    TtsCatalogSnapshot(
                        isLoaded = true,
                        activeEnginePackage = enginePackage,
                        engineError = "Unable to initialize the selected Text-to-Speech engine on this device."
                    )
                )
                return@OnInitListener
            }

            isReady = true
            val engines = runCatching {
                engine.engines.orEmpty().map {
                    TtsEngineItem(label = it.label, packageName = it.name)
                }
            }.getOrDefault(emptyList())

            val resolvedPkg = enginePackage.ifBlank {
                runCatching { engine.defaultEngine }.getOrDefault("")
            }
            val resolvedLabel = engines.firstOrNull { it.packageName == resolvedPkg }?.label
                ?: resolvedPkg.ifBlank { "Device TTS" }

            val rawVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
            val descriptors = rawVoices.map { v ->
                VoiceDescriptor(
                    name = v.name,
                    languageCode = v.locale?.language.orEmpty(),
                    countryCode = v.locale?.country.orEmpty(),
                    features = v.features?.toSet().orEmpty(),
                    isNetworkRequired = v.isNetworkConnectionRequired,
                    quality = v.quality
                )
            }

            val availabilityMap = TaskLanguage.entries.associateWith { lang ->
                val checkResult = lang.candidateLocales().maxOfOrNull { locale ->
                    runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                } ?: TextToSpeech.LANG_NOT_SUPPORTED

                VoiceGenderClassifier.buildLanguageAvailability(
                    language = lang,
                    installedVoices = descriptors,
                    ttsLanguageCheckResult = checkResult,
                    engineLabel = resolvedLabel
                )
            }

            onCatalogReady(
                TtsCatalogSnapshot(
                    isLoaded = true,
                    engines = engines,
                    activeEnginePackage = resolvedPkg,
                    activeEngineLabel = resolvedLabel,
                    languageAvailability = availabilityMap,
                    engineError = null
                )
            )
        }

        tts = if (enginePackage.isNotBlank()) {
            TextToSpeech(appContext, listener, enginePackage)
        } else {
            TextToSpeech(appContext, listener)
        }
    }

    fun speakPreview(
        language: TaskLanguage,
        voiceName: String?,
        speed: Float,
        pitch: Float,
        volume: Float,
        sampleText: String,
        onSpeakingChanged: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val engine = tts
        if (!isReady || engine == null) {
            onError("Text-to-Speech engine is not ready.")
            return
        }

        val selectedVoice: Voice? = if (!voiceName.isNullOrBlank()) {
            runCatching { engine.voices?.firstOrNull { it.name == voiceName } }.getOrNull()
        } else null

        if (selectedVoice != null) {
            engine.voice = selectedVoice
        } else {
            val matchedLocale = language.candidateLocales().firstOrNull { locale ->
                val res = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                res >= TextToSpeech.LANG_AVAILABLE
            }
            if (matchedLocale == null) {
                onError("${language.label} TTS voice is not installed on this device.")
                return
            }
            engine.language = matchedLocale
        }

        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onSpeakingChanged(true)
            }

            override fun onDone(utteranceId: String?) {
                onSpeakingChanged(false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onSpeakingChanged(false)
                onError("Unable to play voice preview.")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                onSpeakingChanged(false)
                onError("Unable to play voice preview (code $errorCode).")
            }
        })

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.0f, 1.0f))
        }
        val res = engine.speak(
            sampleText,
            TextToSpeech.QUEUE_FLUSH,
            params,
            "voice_settings_preview_${System.currentTimeMillis()}"
        )
        if (res == TextToSpeech.ERROR) {
            onSpeakingChanged(false)
            onError("Text-to-Speech playback failed.")
        }
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    fun shutdown() {
        isReady = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
