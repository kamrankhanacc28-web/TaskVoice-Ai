package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.TaskCategory
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.reminder.VoiceRecognitionController
import com.example.domain.model.RecentVoiceCommand
import com.example.domain.model.VoiceConfirmationState
import com.example.domain.model.VoiceRecognitionCapability
import com.example.domain.model.VoiceStatusMode
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.components.VoiceAssistantOrb
import com.example.ui.components.VoiceExampleCommandChips
import com.example.ui.components.VoiceFocusTimerCard
import com.example.ui.components.VoiceHeroMicrophone
import com.example.ui.components.VoiceLanguageAndControlsBar
import com.example.ui.components.VoiceSpeechAndConfirmationCard
import com.example.ui.theme.TaskVoiceTheme
import com.example.ui.viewmodel.VoiceAssistantUiState

@Composable
fun VoiceAssistantScreen(
    voiceState: VoiceAssistantUiState,
    recentCommands: List<RecentVoiceCommand>,
    use24HourFormat: Boolean,
    onNavigateBack: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onLanguageChange: (TaskLanguage) -> Unit,
    onCapabilityChecked: (VoiceRecognitionCapability) -> Unit,
    onAllowSystemFallback: (Boolean) -> Unit,
    onListeningStarted: () -> Unit,
    onRmsChanged: (Float) -> Unit,
    onPartialTranscript: (String) -> Unit,
    onFinalTranscript: (String) -> Unit,
    onListeningError: (title: String, msg: String, retryPerm: Boolean, openSettings: Boolean, allowFallback: Boolean) -> Unit,
    onStopListeningState: () -> Unit,
    onConfirmAction: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onUpdateCreateTaskDraft: (String, Long, Int, Int, TaskCategory, TaskPriority, Boolean, TaskLanguage) -> Unit,
    onSelectCompleteCandidate: (Long) -> Unit,
    onUpdateRescheduleCandidate: (Long, Long?, Int?, Int?) -> Unit,
    onClearRecentCommands: () -> Unit,
    onToggleFocusPause: () -> Unit,
    onResetFocusTimer: () -> Unit,
    onStopFocusTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val context = LocalContext.current
    val controller = remember(context) { VoiceRecognitionController(context) }

    var showManualInput by remember { mutableStateOf(false) }
    var showRecentCommands by remember { mutableStateOf(false) }
    var manualInputText by remember { mutableStateOf("") }
    var showEditDraftDialog by remember { mutableStateOf(false) }

    DisposableEffect(controller) {
        onDispose {
            controller.stopAndDestroy()
            onStopListeningState()
        }
    }

    LaunchedEffect(controller) {
        controller.inspectCapabilities { capability ->
            onCapabilityChecked(capability)
        }
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    fun startVoiceRecognition(forceAllowSystemFallback: Boolean = voiceState.allowSystemSpeechFallback) {
        controller.startListening(
            language = voiceState.selectedLanguage,
            allowSystemEngineFallback = forceAllowSystemFallback,
            onReady = onListeningStarted,
            onRmsNormalized = onRmsChanged,
            onPartialTranscript = onPartialTranscript,
            onFinalTranscript = onFinalTranscript,
            onError = { title, message, canOfferFallback ->
                if (canOfferFallback) showManualInput = true
                onListeningError(title, message, false, false, canOfferFallback)
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecognition()
        } else {
            val activity = context as? Activity
            val showRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
            } ?: true
            showManualInput = true
            onListeningError(
                "Microphone Permission Denied",
                "Microphone access was denied. You can grant permission or type your command manually below.",
                showRationale,
                !showRationale,
                false
            )
        }
    }

    fun onMainMicTapped() {
        if (voiceState.isListening) {
            controller.stopListening()
            onStopListeningState()
            return
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            startVoiceRecognition()
        }
    }

    val statusHeadline = when (voiceState.statusMode) {
        VoiceStatusMode.READY -> stringResource(R.string.voice_status_ready)
        VoiceStatusMode.LISTENING -> stringResource(R.string.voice_status_listening)
        VoiceStatusMode.PROCESSING -> stringResource(R.string.voice_status_processing)
        VoiceStatusMode.ERROR -> stringResource(R.string.voice_status_error)
    }

    val offlineWarning: String? = remember(voiceState.capability, voiceState.selectedLanguage, voiceState.allowSystemSpeechFallback) {
        val cap = voiceState.capability
        when {
            !cap.isOnDeviceSupported && cap.detailMessage.isNotBlank() -> cap.detailMessage
            cap.isLanguageOfflineSupported(voiceState.selectedLanguage) == false ->
                "${voiceState.selectedLanguage.label} offline speech pack is unavailable on this device. Manual text input is ready below."
            else -> null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.bgTop, colors.bgMiddle, colors.bgBottom)
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        controller.stopAndDestroy()
                        onNavigateBack()
                    },
                    modifier = Modifier.testTag("voice_assistant_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }

                Text(
                    text = stringResource(R.string.voice_assistant_screen_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )

                IconButton(
                    onClick = onOpenVoiceSettings,
                    modifier = Modifier.testTag("voice_assistant_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_voice_settings),
                        tint = colors.textPrimary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 6.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Assistant Status + AI Orb
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.voice_assistant_status_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = stringResource(R.string.voice_assistant_personal_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Text(
                            text = statusHeadline,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                            color = if (voiceState.statusMode == VoiceStatusMode.ERROR) colors.roseAccent else colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    VoiceAssistantOrb(isListening = voiceState.isListening)
                }

                // Offline/On-device capability banner when unavailable
                if (offlineWarning != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.rowSurface,
                        border = BorderStroke(1.dp, colors.amberAccent.copy(alpha = 0.40f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflineBolt,
                                contentDescription = null,
                                tint = colors.amberAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = offlineWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Main Microphone + Waveform
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.voice_main_mic_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    VoiceHeroMicrophone(
                        isListening = voiceState.isListening,
                        rmsNormalized = voiceState.micRmsNormalized,
                        onMicClick = ::onMainMicTapped
                    )

                    Text(
                        text = if (voiceState.isListening) {
                            stringResource(R.string.voice_tap_to_stop)
                        } else {
                            stringResource(R.string.voice_tap_to_speak)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = stringResource(R.string.voice_tell_me_what_you_need),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                // Active Focus Timer Card (when started via voice command)
                if (voiceState.focusTimerRunning) {
                    VoiceFocusTimerCard(
                        label = voiceState.focusTimerLabel,
                        remainingSeconds = voiceState.focusTimerRemainingSeconds,
                        totalSeconds = voiceState.focusTimerTotalSeconds,
                        isPaused = voiceState.focusTimerPaused,
                        onTogglePause = onToggleFocusPause,
                        onReset = onResetFocusTimer,
                        onStop = onStopFocusTimer
                    )
                }

                // Example Voice Commands
                VoiceExampleCommandChips(
                    onChipSelected = { exampleCommand ->
                        manualInputText = exampleCommand
                        onFinalTranscript(exampleCommand)
                    }
                )

                // Recognized Speech + Command Confirmation Card
                VoiceSpeechAndConfirmationCard(
                    transcript = voiceState.transcript,
                    statusMessage = voiceState.statusMessage,
                    confirmation = voiceState.confirmation,
                    use24HourFormat = use24HourFormat,
                    onEditTranscript = {
                        manualInputText = voiceState.transcript
                        showManualInput = true
                    },
                    onConfirm = onConfirmAction,
                    onEditConfirmation = { showEditDraftDialog = true },
                    onDismissConfirmation = onDismissConfirmation,
                    onSelectCompleteCandidate = onSelectCompleteCandidate,
                    onSelectRescheduleCandidate = { id -> onUpdateRescheduleCandidate(id, null, null, null) },
                    onApplySuggestion = { suggestion ->
                        manualInputText = suggestion
                        onFinalTranscript(suggestion)
                    },
                    onRetryPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onOpenAppSettings = ::openAppSettings,
                    onAllowSystemFallback = {
                        onAllowSystemFallback(true)
                        startVoiceRecognition(forceAllowSystemFallback = true)
                    }
                )

                // Manual Text Input Fallback
                AnimatedVisibility(visible = showManualInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualInputText,
                            onValueChange = { manualInputText = it },
                            placeholder = {
                                Text(
                                    text = if (voiceState.selectedLanguage == TaskLanguage.URDU) {
                                        "Type Urdu or Roman Urdu command…"
                                    } else {
                                        "Type command, e.g. Remind me tomorrow at 8 AM…"
                                    },
                                    color = colors.textMuted
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (manualInputText.isNotBlank()) {
                                        onFinalTranscript(manualInputText)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.rowSurface,
                                unfocusedContainerColor = colors.rowSurface,
                                focusedBorderColor = colors.electricBlueBright,
                                unfocusedBorderColor = colors.glassBorderLight,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_manual_text_input")
                        )

                        IconButton(
                            onClick = {
                                if (manualInputText.isNotBlank()) {
                                    onFinalTranscript(manualInputText)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.electricBlueBright)
                                .testTag("voice_manual_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Submit command",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Recent Commands Section
                AnimatedVisibility(visible = showRecentCommands) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(1.dp, colors.glassBorderSubtle)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_recent_commands_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (recentCommands.isNotEmpty()) {
                                    TextButton(onClick = onClearRecentCommands) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Clear", color = colors.textSecondary)
                                    }
                                }
                            }

                            if (recentCommands.isEmpty()) {
                                Text(
                                    text = "Recent voice and manual commands will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            } else {
                                recentCommands.forEach { item ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                manualInputText = item.commandText
                                                onFinalTranscript(item.commandText)
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.rowSurface,
                                        border = BorderStroke(1.dp, colors.glassBorderSubtle)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.commandText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.outcomeSummary.isNotBlank()) {
                                                Text(
                                                    text = "${item.language.label} • ${item.outcomeSummary}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (item.succeeded) colors.cyanSoft else colors.amberAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Controls Bar: English/Urdu + Keyboard + Recent Commands
            VoiceLanguageAndControlsBar(
                selectedLanguage = voiceState.selectedLanguage,
                showKeyboardInput = showManualInput,
                showRecentCommands = showRecentCommands,
                recentCount = recentCommands.size,
                onSelectLanguage = onLanguageChange,
                onToggleKeyboardInput = { showManualInput = !showManualInput },
                onToggleRecentCommands = { showRecentCommands = !showRecentCommands },
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            )
        }
    }

    if (showEditDraftDialog) {
        when (val conf = voiceState.confirmation) {
            is VoiceConfirmationState.CreateTask -> {
                EditVoiceTaskConfirmationDialog(
                    draft = conf,
                    use24HourFormat = use24HourFormat,
                    onDismiss = { showEditDraftDialog = false },
                    onApply = { title, epochDay, hour, minute, category, priority, hasAlarm, lang ->
                        onUpdateCreateTaskDraft(title, epochDay, hour, minute, category, priority, hasAlarm, lang)
                        showEditDraftDialog = false
                    }
                )
            }
            is VoiceConfirmationState.RescheduleTask -> {
                EditVoiceRescheduleDialog(
                    initialEpochDay = conf.suggestedEpochDay,
                    initialHour = conf.suggestedHour,
                    initialMinute = conf.suggestedMinute,
                    use24HourFormat = use24HourFormat,
                    onDismiss = { showEditDraftDialog = false },
                    onApply = { newDay, newHour, newMin ->
                        val targetId = conf.selectedTaskId ?: conf.matchingTasks.firstOrNull()?.id
                        if (targetId != null) {
                            onUpdateRescheduleCandidate(targetId, newDay, newHour, newMin)
                        }
                        showEditDraftDialog = false
                    }
                )
            }
            else -> showEditDraftDialog = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditVoiceTaskConfirmationDialog(
    draft: VoiceConfirmationState.CreateTask,
    use24HourFormat: Boolean,
    onDismiss: () -> Unit,
    onApply: (String, Long, Int, Int, TaskCategory, TaskPriority, Boolean, TaskLanguage) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var title by remember { mutableStateOf(draft.title) }
    var epochDay by remember { mutableLongStateOf(draft.scheduledDateEpochDay) }
    var category by remember { mutableStateOf(draft.category) }
    var showDatePicker by remember { mutableStateOf(false) }
    val timeState = rememberTimePickerState(
        initialHour = draft.hour,
        initialMinute = draft.minute,
        is24Hour = use24HourFormat
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Text("Edit Extracted Task", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.electricBlueBright,
                        unfocusedBorderColor = colors.glassBorderLight,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    border = BorderStroke(1.dp, colors.glassBorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.cyanSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(DateTimeHelper.formatEpochDay(epochDay), color = colors.textPrimary)
                }

                TimeInput(
                    state = timeState,
                    colors = TimePickerDefaults.colors(
                        containerColor = colors.cardSurface,
                        periodSelectorSelectedContainerColor = colors.electricBlueBright,
                        periodSelectorSelectedContentColor = Color.White,
                        periodSelectorUnselectedContentColor = colors.textSecondary,
                        timeSelectorSelectedContainerColor = colors.electricBlueBright.copy(alpha = 0.25f),
                        timeSelectorSelectedContentColor = colors.textPrimary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(TaskCategory.STUDY, TaskCategory.WORK, TaskCategory.HEALTH, TaskCategory.PERSONAL).forEach { cat ->
                        val selected = cat == category
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { category = cat },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) colors.electricBlueBright.copy(alpha = 0.22f) else colors.rowSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.electricBlueBright else colors.glassBorderSubtle
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.cyanSoft else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        title,
                        epochDay,
                        timeState.hour,
                        timeState.minute,
                        category,
                        draft.priority,
                        draft.hasAlarm,
                        draft.language
                    )
                }
            ) {
                Text("Apply", color = colors.cyanSoft, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeHelper.epochDayToUtcPickerMillis(epochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = colors.cardSurface),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            epochDay = DateTimeHelper.utcPickerMillisToEpochDay(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = colors.cyanSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditVoiceRescheduleDialog(
    initialEpochDay: Long,
    initialHour: Int,
    initialMinute: Int,
    use24HourFormat: Boolean,
    onDismiss: () -> Unit,
    onApply: (Long, Int, Int) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var epochDay by remember { mutableLongStateOf(initialEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    val timeState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = use24HourFormat
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = { Text("Adjust Reschedule Time", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    border = BorderStroke(1.dp, colors.glassBorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.cyanSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(DateTimeHelper.formatEpochDay(epochDay), color = colors.textPrimary)
                }
                TimeInput(
                    state = timeState,
                    colors = TimePickerDefaults.colors(
                        containerColor = colors.cardSurface,
                        periodSelectorSelectedContainerColor = colors.electricBlueBright,
                        periodSelectorSelectedContentColor = Color.White,
                        periodSelectorUnselectedContentColor = colors.textSecondary,
                        timeSelectorSelectedContainerColor = colors.electricBlueBright.copy(alpha = 0.25f),
                        timeSelectorSelectedContentColor = colors.textPrimary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(epochDay, timeState.hour, timeState.minute) }) {
                Text("Apply", color = colors.cyanSoft, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeHelper.epochDayToUtcPickerMillis(epochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = colors.cardSurface),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            epochDay = DateTimeHelper.utcPickerMillisToEpochDay(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = colors.cyanSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
