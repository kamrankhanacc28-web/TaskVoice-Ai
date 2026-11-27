package com.example.data.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskVoiceDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.domain.usecase.AlarmMessageFormatter
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.alarm.VoiceAlarmActivity
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ActiveAlarmSession(
    val instanceKey: String,
    val taskId: Long,
    val title: String,
    val notes: String,
    val scheduledTimeFormatted: String,
    val announcementText: String,
    val language: TaskLanguage,
    val voiceAnnouncementEnabled: Boolean,
    val isSnoozeInstance: Boolean,
    val isSpeaking: Boolean = false,
    val snoozeDurationMinutes: Int = 5
)

class AlarmAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady: Boolean = false
    private var activeEnginePkg: String = ""
    private var spokenInstanceKey: String? = null
    private var pendingSpeechSession: ActiveAlarmSession? = null
    private var pendingSpeechPrefs: UserPreferences? = null
    private var repeatAnnouncementJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureAlarmNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_ALARM -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                val instanceKey = intent.getStringExtra(EXTRA_INSTANCE_KEY)
                    ?: "$taskId:${System.currentTimeMillis()}"
                val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
                if (taskId <= 0L) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                if (_activeSession.value?.instanceKey == instanceKey) {
                    return START_NOT_STICKY
                }

                startForeground(
                    NOTIFICATION_ID,
                    buildAlarmNotification(
                        taskId = taskId,
                        title = "TaskVoice AI Reminder",
                        body = "Opening scheduled reminder…",
                        instanceKey = instanceKey
                    )
                )

                serviceScope.launch {
                    val dao = TaskVoiceDatabase.getInstance(applicationContext).taskDao()
                    val task = dao.getTaskById(taskId)
                    if (task == null || task.isCompleted) {
                        stopAlarmPlaybackAndService()
                        return@launch
                    }

                    val prefs = UserPreferencesRepository(applicationContext)
                        .preferencesFlow
                        .first()

                    val formattedTime = DateTimeHelper.formatTime(
                        task.hour,
                        task.minute,
                        prefs.use24HourFormat
                    )
                    val announcementText = AlarmMessageFormatter.buildSpokenAnnouncement(task)
                    val shouldAnnounce = task.voiceAnnouncementEnabled && prefs.autoVoiceAnnouncement

                    val session = ActiveAlarmSession(
                        instanceKey = instanceKey,
                        taskId = task.id,
                        title = task.title,
                        notes = task.notes,
                        scheduledTimeFormatted = formattedTime,
                        announcementText = announcementText,
                        language = task.language,
                        voiceAnnouncementEnabled = shouldAnnounce,
                        isSnoozeInstance = isSnooze,
                        isSpeaking = false,
                        snoozeDurationMinutes = prefs.defaultSnoozeMinutes.coerceIn(1, 60)
                    )
                    _activeSession.value = session

                    val notificationManager =
                        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    notificationManager.notify(
                        NOTIFICATION_ID,
                        buildAlarmNotification(
                            taskId = task.id,
                            title = "$formattedTime • ${task.title}",
                            body = task.notes.ifBlank { "It's time to start your scheduled task" },
                            instanceKey = instanceKey,
                            snoozeMinutes = session.snoozeDurationMinutes
                        )
                    )

                    launchFullScreenAlarmActivity(task.id, instanceKey)

                    if (prefs.alarmSoundEnabled) {
                        startAlarmTone(prefs.speechVolume, prefs.defaultAlarmSoundUri)
                    }
                    if (shouldAnnounce) {
                        triggerSingleSpeechAnnouncement(session, prefs)
                    }
                }
            }

            ACTION_SNOOZE_5_MIN -> {
                val targetTaskId = intent.getLongExtra(
                    EXTRA_TASK_ID,
                    _activeSession.value?.taskId ?: -1L
                )
                stopMediaAndSpeech()
                serviceScope.launch {
                    if (targetTaskId > 0L) {
                        val dao = TaskVoiceDatabase.getInstance(applicationContext).taskDao()
                        val task = dao.getTaskById(targetTaskId)
                        if (task != null && !task.isCompleted) {
                            val prefs = UserPreferencesRepository(applicationContext)
                                .preferencesFlow
                                .first()
                            val snoozeMillis = prefs.defaultSnoozeMinutes.coerceIn(1, 60) * 60_000L
                            val snoozeAt = System.currentTimeMillis() + snoozeMillis
                            dao.updateSnoozeUntil(targetTaskId, snoozeAt)
                            AlarmManagerReminderScheduler(applicationContext)
                                .scheduleSnooze(task, snoozeAt)
                        }
                    }
                    stopAlarmPlaybackAndService()
                }
            }

            ACTION_DISMISS -> {
                val targetTaskId = intent.getLongExtra(
                    EXTRA_TASK_ID,
                    _activeSession.value?.taskId ?: -1L
                )
                stopMediaAndSpeech()
                serviceScope.launch {
                    if (targetTaskId > 0L) {
                        val dao = TaskVoiceDatabase.getInstance(applicationContext).taskDao()
                        dao.updateSnoozeUntil(targetTaskId, null)
                        AlarmManagerReminderScheduler(applicationContext).cancelSnooze(targetTaskId)
                    }
                    stopAlarmPlaybackAndService()
                }
            }

            ACTION_MARK_COMPLETED -> {
                val targetTaskId = intent.getLongExtra(
                    EXTRA_TASK_ID,
                    _activeSession.value?.taskId ?: -1L
                )
                stopMediaAndSpeech()
                serviceScope.launch {
                    if (targetTaskId > 0L) {
                        val db = TaskVoiceDatabase.getInstance(applicationContext)
                        val dao = db.taskDao()
                        val task = dao.getTaskById(targetTaskId)
                        val nowMillis = System.currentTimeMillis()
                        dao.markTaskCompleted(targetTaskId, nowMillis)
                        task?.routineId?.let { routineId ->
                            db.routineDao().updateLastCompletedEpochDay(
                                routineId = routineId,
                                epochDay = DateTimeHelper.todayEpochDay(nowMillis)
                            )
                        }
                        AlarmManagerReminderScheduler(applicationContext).cancel(targetTaskId)
                    }
                    stopAlarmPlaybackAndService()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun launchFullScreenAlarmActivity(taskId: Long, instanceKey: String) {
        val activityIntent = Intent(applicationContext, VoiceAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_INSTANCE_KEY, instanceKey)
        }
        try {
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Notification fullScreenIntent handles lock-screen / background wakeups
        }
    }

    private fun startAlarmTone(volumePref: Float, preferredSoundUri: String) {
        if (preferredSoundUri == DeviceSettingsHelper.ALARM_SOUND_SILENT) return
        try {
            mediaPlayer?.release()
            val customUri = preferredSoundUri
                .takeIf { it.isNotBlank() }
                ?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
            val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val alarmUri = customUri ?: fallbackUri ?: return
            val baseVol = (0.35f * volumePref.coerceIn(0.15f, 1.0f))
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                try {
                    setDataSource(applicationContext, alarmUri)
                } catch (_: Exception) {
                    if (fallbackUri != null && fallbackUri != alarmUri) {
                        setDataSource(applicationContext, fallbackUri)
                    } else {
                        throw IllegalStateException("No playable alarm tone URI")
                    }
                }
                isLooping = true
                setVolume(baseVol, baseVol)
                prepare()
                start()
            }
        } catch (_: Exception) {
            // Continue smoothly with TTS announcement
        }
    }

    private fun triggerSingleSpeechAnnouncement(
        session: ActiveAlarmSession,
        prefs: UserPreferences
    ) {
        if (spokenInstanceKey == session.instanceKey) return
        spokenInstanceKey = session.instanceKey

        if (tts != null && activeEnginePkg != prefs.ttsEnginePackage) {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isTtsReady = false
        }

        if (tts == null) {
            activeEnginePkg = prefs.ttsEnginePackage
            pendingSpeechSession = session
            pendingSpeechPrefs = prefs
            val listener = TextToSpeech.OnInitListener { status ->
                isTtsReady = status == TextToSpeech.SUCCESS
                val pending = pendingSpeechSession
                val pendingPrefs = pendingSpeechPrefs
                pendingSpeechSession = null
                pendingSpeechPrefs = null
                if (isTtsReady && pending != null && pendingPrefs != null &&
                    _activeSession.value?.instanceKey == pending.instanceKey
                ) {
                    speakWithPreferences(pending, pendingPrefs)
                }
            }
            tts = if (prefs.ttsEnginePackage.isNotBlank()) {
                TextToSpeech(applicationContext, listener, prefs.ttsEnginePackage)
            } else {
                TextToSpeech(applicationContext, listener)
            }
        } else if (isTtsReady) {
            speakWithPreferences(session, prefs)
        } else {
            pendingSpeechSession = session
            pendingSpeechPrefs = prefs
        }
    }

    private fun speakWithPreferences(
        session: ActiveAlarmSession,
        prefs: UserPreferences
    ) {
        val engine = tts ?: return

        val matchedLocale = session.language.candidateLocales().firstOrNull { locale ->
            runCatching { engine.isLanguageAvailable(locale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
        }

        var textToSpeak = session.announcementText
        if (matchedLocale != null) {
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
            val availability = VoiceGenderClassifier.buildLanguageAvailability(
                language = session.language,
                installedVoices = descriptors,
                ttsLanguageCheckResult = TextToSpeech.LANG_AVAILABLE,
                engineLabel = ""
            )
            val savedVoiceName = if (session.language == prefs.preferredLanguage) {
                prefs.preferredVoiceName
            } else ""
            val bestDescriptor = VoiceGenderClassifier.resolveBestVoiceForPreferences(
                availability = availability,
                preferredGender = prefs.preferredVoiceGender,
                preferredVoiceName = savedVoiceName
            )
            val bestVoice = bestDescriptor?.let { desc ->
                rawVoices.firstOrNull { it.name == desc.name }
            }
            if (bestVoice != null) {
                engine.voice = bestVoice
            } else {
                engine.language = matchedLocale
            }
        } else {
            // Fall back honestly to English if task's language voice pack is unavailable on device
            engine.language = Locale.US
            if (session.language != TaskLanguage.ENGLISH) {
                textToSpeak = "Reminder: ${session.title}. ${session.notes}"
            }
        }

        engine.setSpeechRate(prefs.speechSpeed.coerceIn(0.5f, 2.0f))
        engine.setPitch(prefs.speechPitch.coerceIn(0.5f, 2.0f))

        val normalToneVol = (0.30f * prefs.speechVolume.coerceIn(0.15f, 1.0f))
        val duckedToneVol = (0.10f * prefs.speechVolume.coerceIn(0.15f, 1.0f))

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mediaPlayer?.setVolume(duckedToneVol, duckedToneVol)
                _activeSession.value = _activeSession.value?.copy(isSpeaking = true)
            }

            override fun onDone(utteranceId: String?) {
                mediaPlayer?.setVolume(normalToneVol, normalToneVol)
                _activeSession.value = _activeSession.value?.copy(isSpeaking = false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mediaPlayer?.setVolume(normalToneVol, normalToneVol)
                _activeSession.value = _activeSession.value?.copy(isSpeaking = false)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mediaPlayer?.setVolume(normalToneVol, normalToneVol)
                _activeSession.value = _activeSession.value?.copy(isSpeaking = false)
            }
        })

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.speechVolume.coerceIn(0.0f, 1.0f))
        }

        engine.speak(
            textToSpeak,
            TextToSpeech.QUEUE_FLUSH,
            params,
            "alarm_speak_${session.instanceKey}"
        )

        // If user explicitly enabled "Repeat announcement" in Voice Settings, repeat once after pause
        repeatAnnouncementJob?.cancel()
        if (prefs.repeatAnnouncement) {
            repeatAnnouncementJob = serviceScope.launch {
                delay(12_000L)
                if (_activeSession.value?.instanceKey == session.instanceKey) {
                    engine.speak(
                        textToSpeak,
                        TextToSpeech.QUEUE_FLUSH,
                        params,
                        "alarm_repeat_${session.instanceKey}"
                    )
                }
            }
        }
    }

    private fun stopMediaAndSpeech() {
        repeatAnnouncementJob?.cancel()
        repeatAnnouncementJob = null
        pendingSpeechSession = null
        pendingSpeechPrefs = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null

        tts?.stop()
        _activeSession.value = null
    }

    private fun stopAlarmPlaybackAndService() {
        stopMediaAndSpeech()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureAlarmNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TaskVoice Active Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen voice alarms and snooze controls"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableVibration(true)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildAlarmNotification(
        taskId: Long,
        title: String,
        body: String,
        instanceKey: String,
        snoozeMinutes: Int = 5
    ): Notification {
        val fullScreenIntent = Intent(applicationContext, VoiceAlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_INSTANCE_KEY, instanceKey)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            applicationContext,
            taskId.toInt(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = PendingIntent.getService(
            applicationContext,
            200_000 + taskId.toInt(),
            Intent(applicationContext, AlarmAlertService::class.java).apply {
                action = ACTION_SNOOZE_5_MIN
                putExtra(EXTRA_TASK_ID, taskId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = PendingIntent.getService(
            applicationContext,
            300_000 + taskId.toInt(),
            Intent(applicationContext, AlarmAlertService::class.java).apply {
                action = ACTION_DISMISS
                putExtra(EXTRA_TASK_ID, taskId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = PendingIntent.getService(
            applicationContext,
            400_000 + taskId.toInt(),
            Intent(applicationContext, AlarmAlertService::class.java).apply {
                action = ACTION_MARK_COMPLETED
                putExtra(EXTRA_TASK_ID, taskId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(0, "Snooze ${snoozeMinutes}m", snoozeIntent)
            .addAction(0, "Dismiss", dismissIntent)
            .addAction(0, "Complete", completeIntent)
            .build()
    }

    override fun onDestroy() {
        stopMediaAndSpeech()
        tts?.shutdown()
        tts = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "taskvoice_active_alarms"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START_ALARM = "com.example.action.START_ALARM"
        const val ACTION_SNOOZE_5_MIN = "com.example.action.SNOOZE_5_MIN"
        const val ACTION_DISMISS = "com.example.action.DISMISS_ALARM"
        const val ACTION_MARK_COMPLETED = "com.example.action.MARK_ALARM_COMPLETED"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_INSTANCE_KEY = "extra_instance_key"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"

        private val _activeSession = MutableStateFlow<ActiveAlarmSession?>(null)
        val activeSession: StateFlow<ActiveAlarmSession?> = _activeSession.asStateFlow()
    }
}
