package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.RepeatOption
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.UserPreferences
import com.example.data.local.WeekdayHelper
import com.example.data.reminder.VoicePreviewSpeaker
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.components.LanguageSelectorCard
import com.example.ui.components.PrioritySelectorSection
import com.example.ui.components.RepeatSelectorSection
import com.example.ui.components.TimeWheelSelectorCard
import com.example.ui.theme.TaskVoiceTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTaskScreen(
    existingTaskId: Long?,
    initialEpochDay: Long? = null,
    use24HourFormat: Boolean,
    userPreferences: UserPreferences = UserPreferences(),
    onLoadTask: suspend (Long) -> TaskEntity?,
    onSaveTask: (
        existingId: Long?,
        title: String,
        notes: String,
        scheduledDateEpochDay: Long,
        hour: Int,
        minute: Int,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>,
        priority: TaskPriority,
        voiceAnnouncementEnabled: Boolean,
        language: TaskLanguage
    ) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateHomeAfterSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val context = LocalContext.current

    val defaultTime = remember(existingTaskId) {
        val (h, m) = DateTimeHelper.currentHourAndMinute()
        val total = (h * 60 + m + 30) % (24 * 60)
        (total / 60) to (total % 60)
    }

    var title by remember(existingTaskId) { mutableStateOf("") }
    var notes by remember(existingTaskId) { mutableStateOf("") }
    var scheduledDateEpochDay by remember(existingTaskId, initialEpochDay) {
        mutableLongStateOf(initialEpochDay ?: DateTimeHelper.todayEpochDay())
    }
    var hour by remember(existingTaskId) { mutableIntStateOf(defaultTime.first) }
    var minute by remember(existingTaskId) { mutableIntStateOf(defaultTime.second) }
    var hasUserEditedTime by remember(existingTaskId) { mutableStateOf(false) }
    var repeatOption by remember(existingTaskId) { mutableStateOf(RepeatOption.NEVER) }
    var selectedWeekdays by remember(existingTaskId) { mutableStateOf(WeekdayHelper.defaultWeeklyDays) }
    var priority by remember(existingTaskId) { mutableStateOf(TaskPriority.HIGH) }
    var voiceAnnouncementEnabled by remember(existingTaskId) {
        mutableStateOf(userPreferences.autoVoiceAnnouncement)
    }
    var language by remember(existingTaskId) {
        mutableStateOf(userPreferences.preferredLanguage)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var weekdayError by remember { mutableStateOf<String?>(null) }
    var isSpeakingPreview by remember { mutableStateOf(false) }
    var ttsStatusMessage by remember { mutableStateOf<String?>(null) }

    val voiceSpeaker = remember(context) { VoicePreviewSpeaker(context) }
    DisposableEffect(voiceSpeaker) {
        onDispose { voiceSpeaker.shutdown() }
    }

    LaunchedEffect(existingTaskId) {
        if (existingTaskId != null) {
            onLoadTask(existingTaskId)?.let { existing ->
                title = existing.title
                notes = existing.notes
                scheduledDateEpochDay = existing.scheduledDateEpochDay
                if (!hasUserEditedTime) {
                    hour = existing.hour
                    minute = existing.minute
                }
                repeatOption = existing.repeatOption
                selectedWeekdays = if (existing.repeatWeekdays.isNotEmpty()) {
                    existing.repeatWeekdays
                } else {
                    WeekdayHelper.defaultWeeklyDays
                }
                priority = existing.priority
                voiceAnnouncementEnabled = existing.voiceAnnouncementEnabled
                language = existing.language
            }
        }
    }

    val titleRequiredErrorMsg = stringResource(R.string.error_title_required)
    val weekdaysRequiredErrorMsg = stringResource(R.string.error_weekdays_required)
    val datePastErrorMsg = stringResource(R.string.error_date_in_past)

    fun validateAndCommitSave() {
        val trimmedTitle = title.trim()
        var hasError = false

        if (trimmedTitle.isEmpty()) {
            titleError = titleRequiredErrorMsg
            hasError = true
        } else {
            titleError = null
        }

        if (repeatOption == RepeatOption.NEVER && scheduledDateEpochDay < DateTimeHelper.todayEpochDay()) {
            dateError = datePastErrorMsg
            hasError = true
        } else {
            dateError = null
        }

        if (repeatOption == RepeatOption.WEEKLY && selectedWeekdays.isEmpty()) {
            weekdayError = weekdaysRequiredErrorMsg
            hasError = true
        } else {
            weekdayError = null
        }

        if (hasError) return

        onSaveTask(
            existingTaskId,
            trimmedTitle,
            notes,
            scheduledDateEpochDay,
            hour,
            minute,
            repeatOption,
            selectedWeekdays,
            priority,
            voiceAnnouncementEnabled,
            language
        )
        onNavigateHomeAfterSave()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        validateAndCommitSave()
    }

    fun onSaveClicked() {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            titleError = titleRequiredErrorMsg
            return
        }
        if (repeatOption == RepeatOption.NEVER && scheduledDateEpochDay < DateTimeHelper.todayEpochDay()) {
            dateError = datePastErrorMsg
            return
        }
        if (repeatOption == RepeatOption.WEEKLY && selectedWeekdays.isEmpty()) {
            weekdayError = weekdaysRequiredErrorMsg
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            validateAndCommitSave()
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
            Spacer(modifier = Modifier.height(6.dp))

            // Top App Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("add_task_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }

                Text(
                    text = if (existingTaskId == null) {
                        stringResource(R.string.add_task_screen_title)
                    } else {
                        stringResource(R.string.edit_task_screen_title)
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Task Title Input (Required)
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (it.isNotBlank()) titleError = null
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.task_title_hint),
                                color = colors.textMuted
                            )
                        },
                        isError = titleError != null,
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.rowSurface,
                            unfocusedContainerColor = colors.rowSurface,
                            errorContainerColor = colors.rowSurface,
                            focusedBorderColor = colors.electricBlueBright,
                            unfocusedBorderColor = colors.glassBorderLight,
                            errorBorderColor = colors.roseAccent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_title_input")
                    )
                    if (titleError != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = titleError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.roseAccent,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .testTag("task_title_error")
                        )
                    }
                }

                // Detailed Notes Input (Optional)
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = stringResource(R.string.task_notes_title),
                                color = colors.textSecondary
                            )
                            Text(
                                text = stringResource(R.string.task_notes_optional),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    },
                    minLines = 3,
                    maxLines = 5,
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
                        .fillMaxWidth()
                        .testTag("task_notes_input")
                )

                // Date Selector Card
                Column {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showDatePicker = true }
                            .testTag("task_date_picker_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.rowSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (dateError != null) colors.roseAccent else colors.glassBorderLight
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.task_date_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                    Text(
                                        text = DateTimeHelper.formatEpochDay(scheduledDateEpochDay),
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Select date",
                                tint = colors.textSecondary
                            )
                        }
                    }

                    if (dateError != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dateError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.roseAccent,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }

                // Glowing Time Wheel Card
                TimeWheelSelectorCard(
                    hour24 = hour,
                    minute = minute,
                    use24HourFormat = use24HourFormat,
                    onTimeChange = { newHour24, newMinute ->
                        hasUserEditedTime = true
                        hour = newHour24
                        minute = newMinute
                    }
                )

                // Repeat Options + Weekday Selector
                RepeatSelectorSection(
                    selectedRepeat = repeatOption,
                    selectedWeekdays = selectedWeekdays,
                    weekdayError = weekdayError,
                    onSelectRepeat = { option ->
                        repeatOption = option
                        weekdayError = null
                        if (option == RepeatOption.WEEKLY && selectedWeekdays.isEmpty()) {
                            selectedWeekdays = WeekdayHelper.defaultWeeklyDays
                        }
                    },
                    onToggleWeekday = { dayConstant ->
                        if (repeatOption != RepeatOption.WEEKLY) {
                            repeatOption = RepeatOption.WEEKLY
                        }
                        selectedWeekdays = if (dayConstant in selectedWeekdays) {
                            selectedWeekdays - dayConstant
                        } else {
                            selectedWeekdays + dayConstant
                        }
                        if (selectedWeekdays.isNotEmpty()) {
                            weekdayError = null
                        }
                    }
                )

                // Priority Selection (Low, Medium, High)
                PrioritySelectorSection(
                    selectedPriority = priority,
                    onSelectPriority = { priority = it }
                )

                // Voice Announcement Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.voice_announcement_label),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = voiceAnnouncementEnabled,
                        onCheckedChange = { voiceAnnouncementEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.electricBlueBright,
                            uncheckedThumbColor = colors.textSecondary,
                            uncheckedTrackColor = colors.progressTrack
                        ),
                        modifier = Modifier.testTag("voice_announcement_switch")
                    )
                }

                // Language Selection (English / Urdu)
                LanguageSelectorCard(
                    selectedLanguage = language,
                    onSelectLanguage = {
                        language = it
                        ttsStatusMessage = null
                    }
                )

                // Preview Voice Button
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isSpeakingPreview) {
                                voiceSpeaker.stop()
                                isSpeakingPreview = false
                            } else {
                                ttsStatusMessage = null
                                voiceSpeaker.preview(
                                    title = title,
                                    hour = hour,
                                    minute = minute,
                                    use24Hour = use24HourFormat,
                                    language = language,
                                    preferences = userPreferences
                                ) { speaking, feedback ->
                                    isSpeakingPreview = speaking
                                    if (feedback != null) {
                                        ttsStatusMessage = feedback
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.glassBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.rowSurface,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("preview_voice_button")
                    ) {
                        if (isSpeakingPreview) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = colors.cyanSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (isSpeakingPreview) {
                                stringResource(R.string.preview_voice_speaking)
                            } else {
                                stringResource(R.string.preview_voice_button)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSpeakingPreview) colors.cyanSoft else colors.textPrimary
                        )
                    }

                    if (ttsStatusMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = ttsStatusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom Save CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(50),
                            ambientColor = colors.electricBlueBright,
                            spotColor = colors.electricBlueBright
                        )
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.electricBlueBright, colors.electricBlue)
                            )
                        )
                        .clickable(onClick = ::onSaveClicked)
                        .testTag("save_reminder_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (existingTaskId == null) {
                            stringResource(R.string.save_reminder_button)
                        } else {
                            stringResource(R.string.update_reminder_button)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (existingTaskId != null) {
                    TextButton(
                        onClick = {
                            onDeleteTask(existingTaskId)
                            onNavigateBack()
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("delete_task_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = colors.roseAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.delete_task_button),
                            color = colors.roseAccent
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeHelper.epochDayToUtcPickerMillis(scheduledDateEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = colors.cardSurface),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtcMillis ->
                            scheduledDateEpochDay = DateTimeHelper.utcPickerMillisToEpochDay(selectedUtcMillis)
                            dateError = null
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
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = colors.cardSurface,
                    titleContentColor = colors.textPrimary,
                    headlineContentColor = colors.textPrimary,
                    weekdayContentColor = colors.textSecondary,
                    dayContentColor = colors.textPrimary,
                    selectedDayContainerColor = colors.electricBlueBright,
                    selectedDayContentColor = colors.textPrimary,
                    todayContentColor = colors.cyanSoft,
                    todayDateBorderColor = colors.cyanSoft
                )
            )
        }
    }
}
