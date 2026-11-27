package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.RecentVoiceCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "taskvoice_prefs")

data class UserPreferences(
    val userName: String = "Kamran",
    val userEmail: String = "",
    val use24HourFormat: Boolean = false,
    val alarmSoundEnabled: Boolean = true,
    val voiceFeedbackEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 5,
    val defaultAlarmSoundUri: String = "",
    val defaultAlarmSoundName: String = "System Default",
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val lastBackupEpochMillis: Long? = null,
    val ttsEnginePackage: String = "",
    val preferredLanguage: TaskLanguage = TaskLanguage.ENGLISH,
    val preferredVoiceGender: VoiceGenderPreference = VoiceGenderPreference.FEMALE,
    val preferredVoiceName: String = "",
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val autoVoiceAnnouncement: Boolean = true,
    val repeatAnnouncement: Boolean = false,
    val recentVoiceCommands: List<RecentVoiceCommand> = emptyList()
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val ALARM_SOUND = booleanPreferencesKey("alarm_sound")
        val VOICE_FEEDBACK = booleanPreferencesKey("voice_feedback")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val DEFAULT_ALARM_SOUND_URI = stringPreferencesKey("default_alarm_sound_uri")
        val DEFAULT_ALARM_SOUND_NAME = stringPreferencesKey("default_alarm_sound_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val TTS_ENGINE_PACKAGE = stringPreferencesKey("tts_engine_package")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val PREFERRED_VOICE_GENDER = stringPreferencesKey("preferred_voice_gender")
        val PREFERRED_VOICE_NAME = stringPreferencesKey("preferred_voice_name")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val AUTO_VOICE_ANNOUNCEMENT = booleanPreferencesKey("auto_voice_announcement")
        val REPEAT_ANNOUNCEMENT = booleanPreferencesKey("repeat_announcement")
        val RECENT_VOICE_COMMANDS = stringPreferencesKey("recent_voice_commands")
    }

    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val languageName = prefs[Keys.PREFERRED_LANGUAGE]
        val parsedLanguage = languageName?.let {
            runCatching { TaskLanguage.valueOf(it) }.getOrNull()
        } ?: TaskLanguage.ENGLISH

        val genderName = prefs[Keys.PREFERRED_VOICE_GENDER]
        val parsedGender = genderName?.let {
            runCatching { VoiceGenderPreference.valueOf(it) }.getOrNull()
        } ?: VoiceGenderPreference.FEMALE

        val themeName = prefs[Keys.THEME_MODE]
        val parsedTheme = themeName?.let {
            runCatching { AppThemeMode.valueOf(it) }.getOrNull()
        } ?: AppThemeMode.DARK

        UserPreferences(
            userName = prefs[Keys.USER_NAME]?.takeIf { it.isNotBlank() } ?: "Kamran",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: false,
            alarmSoundEnabled = prefs[Keys.ALARM_SOUND] ?: true,
            voiceFeedbackEnabled = prefs[Keys.VOICE_FEEDBACK] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            defaultSnoozeMinutes = (prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 5).coerceIn(1, 60),
            defaultAlarmSoundUri = prefs[Keys.DEFAULT_ALARM_SOUND_URI] ?: "",
            defaultAlarmSoundName = prefs[Keys.DEFAULT_ALARM_SOUND_NAME]?.takeIf { it.isNotBlank() }
                ?: "System Default",
            themeMode = parsedTheme,
            lastBackupEpochMillis = prefs[Keys.LAST_BACKUP_MILLIS]?.takeIf { it > 0L },
            ttsEnginePackage = prefs[Keys.TTS_ENGINE_PACKAGE] ?: "",
            preferredLanguage = parsedLanguage,
            preferredVoiceGender = parsedGender,
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE_NAME] ?: "",
            speechSpeed = (prefs[Keys.SPEECH_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.0f, 1.0f),
            autoVoiceAnnouncement = prefs[Keys.AUTO_VOICE_ANNOUNCEMENT] ?: true,
            repeatAnnouncement = prefs[Keys.REPEAT_ANNOUNCEMENT] ?: false,
            recentVoiceCommands = prefs[Keys.RECENT_VOICE_COMMANDS]?.let { raw ->
                runCatching { json.decodeFromString<List<RecentVoiceCommand>>(raw) }.getOrNull()
            } ?: emptyList()
        )
    }

    suspend fun updateUserName(name: String) {
        val trimmed = name.trim().ifEmpty { "Kamran" }
        context.dataStore.edit { it[Keys.USER_NAME] = trimmed }
    }

    suspend fun updateProfile(name: String, email: String) {
        val trimmedName = name.trim().ifEmpty { "Kamran" }
        val trimmedEmail = email.trim()
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = trimmedName
            prefs[Keys.USER_EMAIL] = trimmedEmail
        }
    }

    suspend fun setUse24HourFormat(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_24_HOUR] = enabled }
    }

    suspend fun setAlarmSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_SOUND] = enabled }
    }

    suspend fun setVoiceFeedbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_FEEDBACK] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(1, 60) }
    }

    suspend fun setDefaultAlarmSound(uri: String, displayName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ALARM_SOUND_URI] = uri
            prefs[Keys.DEFAULT_ALARM_SOUND_NAME] = displayName.ifBlank { "System Default" }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPreferredLanguage(language: TaskLanguage) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language.name }
    }

    suspend fun setLastBackupEpochMillis(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = timestamp }
    }

    suspend fun saveVoiceSettings(
        enginePackage: String,
        language: TaskLanguage,
        voiceGender: VoiceGenderPreference,
        voiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float,
        autoAnnouncement: Boolean,
        repeatAnnouncement: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TTS_ENGINE_PACKAGE] = enginePackage
            prefs[Keys.PREFERRED_LANGUAGE] = language.name
            prefs[Keys.PREFERRED_VOICE_GENDER] = voiceGender.name
            prefs[Keys.PREFERRED_VOICE_NAME] = voiceName
            prefs[Keys.SPEECH_SPEED] = speed.coerceIn(0.5f, 2.0f)
            prefs[Keys.SPEECH_PITCH] = pitch.coerceIn(0.5f, 2.0f)
            prefs[Keys.SPEECH_VOLUME] = volume.coerceIn(0.0f, 1.0f)
            prefs[Keys.AUTO_VOICE_ANNOUNCEMENT] = autoAnnouncement
            prefs[Keys.REPEAT_ANNOUNCEMENT] = repeatAnnouncement
        }
    }

    suspend fun restoreFromBackup(restored: UserPreferences) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = restored.userName.ifBlank { "Kamran" }
            prefs[Keys.USER_EMAIL] = restored.userEmail
            prefs[Keys.USE_24_HOUR] = restored.use24HourFormat
            prefs[Keys.ALARM_SOUND] = restored.alarmSoundEnabled
            prefs[Keys.VOICE_FEEDBACK] = restored.voiceFeedbackEnabled
            prefs[Keys.NOTIFICATIONS_ENABLED] = restored.notificationsEnabled
            prefs[Keys.DEFAULT_SNOOZE_MINUTES] = restored.defaultSnoozeMinutes.coerceIn(1, 60)
            prefs[Keys.DEFAULT_ALARM_SOUND_URI] = restored.defaultAlarmSoundUri
            prefs[Keys.DEFAULT_ALARM_SOUND_NAME] = restored.defaultAlarmSoundName.ifBlank { "System Default" }
            prefs[Keys.THEME_MODE] = restored.themeMode.name
            prefs[Keys.TTS_ENGINE_PACKAGE] = restored.ttsEnginePackage
            prefs[Keys.PREFERRED_LANGUAGE] = restored.preferredLanguage.name
            prefs[Keys.PREFERRED_VOICE_GENDER] = restored.preferredVoiceGender.name
            prefs[Keys.PREFERRED_VOICE_NAME] = restored.preferredVoiceName
            prefs[Keys.SPEECH_SPEED] = restored.speechSpeed.coerceIn(0.5f, 2.0f)
            prefs[Keys.SPEECH_PITCH] = restored.speechPitch.coerceIn(0.5f, 2.0f)
            prefs[Keys.SPEECH_VOLUME] = restored.speechVolume.coerceIn(0.0f, 1.0f)
            prefs[Keys.AUTO_VOICE_ANNOUNCEMENT] = restored.autoVoiceAnnouncement
            prefs[Keys.REPEAT_ANNOUNCEMENT] = restored.repeatAnnouncement
        }
    }

    suspend fun addRecentVoiceCommand(command: RecentVoiceCommand) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_VOICE_COMMANDS]?.let { raw ->
                runCatching { json.decodeFromString<List<RecentVoiceCommand>>(raw) }.getOrNull()
            } ?: emptyList()
            val updated = (listOf(command) + current.filterNot {
                it.commandText.equals(command.commandText, ignoreCase = true)
            }).take(12)
            prefs[Keys.RECENT_VOICE_COMMANDS] = json.encodeToString(updated)
        }
    }

    suspend fun clearRecentVoiceCommands() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_VOICE_COMMANDS)
        }
    }
}
