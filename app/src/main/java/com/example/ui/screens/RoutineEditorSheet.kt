package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RepeatOption
import com.example.data.local.RoutinePeriod
import com.example.data.local.TaskCategory
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.UserPreferences
import com.example.data.local.WeekdayHelper
import com.example.ui.components.LanguageSelectorCard
import com.example.ui.components.PrioritySelectorSection
import com.example.ui.components.RepeatSelectorSection
import com.example.ui.components.TimeWheelSelectorCard
import com.example.ui.theme.TaskVoiceTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineEditorSheet(
    editingRoutine: DailyRoutineEntity?,
    initialPeriod: RoutinePeriod,
    use24HourFormat: Boolean,
    userPreferences: UserPreferences,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        notes: String,
        period: RoutinePeriod,
        hour: Int,
        minute: Int,
        repeatOption: RepeatOption,
        repeatWeekdays: Set<Int>,
        priority: TaskPriority,
        category: TaskCategory,
        hasAlarm: Boolean,
        voiceAnnouncementEnabled: Boolean,
        language: TaskLanguage,
        isEnabled: Boolean,
        sortOrder: Int
    ) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val routineKey = editingRoutine?.id
    var title by remember(routineKey) { mutableStateOf(editingRoutine?.title.orEmpty()) }
    var notes by remember(routineKey) { mutableStateOf(editingRoutine?.notes.orEmpty()) }
    var period by remember(routineKey, initialPeriod) {
        mutableStateOf(editingRoutine?.period ?: initialPeriod)
    }
    var hour by remember(routineKey, initialPeriod) {
        mutableIntStateOf(editingRoutine?.hour ?: initialPeriod.defaultHour)
    }
    var minute by remember(routineKey, initialPeriod) {
        mutableIntStateOf(editingRoutine?.minute ?: initialPeriod.defaultMinute)
    }
    var hasManuallyEditedTime by remember(routineKey, initialPeriod) {
        mutableStateOf(false)
    }
    var repeatOption by remember(routineKey) {
        mutableStateOf(editingRoutine?.repeatOption ?: RepeatOption.DAILY)
    }
    var weekdays by remember(routineKey) {
        mutableStateOf(
            editingRoutine?.repeatWeekdays?.takeIf { it.isNotEmpty() } ?: WeekdayHelper.allDays
        )
    }
    var priority by remember(routineKey) {
        mutableStateOf(editingRoutine?.priority ?: TaskPriority.MEDIUM)
    }
    var category by remember(routineKey) {
        mutableStateOf(editingRoutine?.category ?: TaskCategory.ROUTINE)
    }
    var hasAlarm by remember(routineKey) {
        mutableStateOf(editingRoutine?.hasAlarm ?: true)
    }
    var voiceEnabled by remember(routineKey) {
        mutableStateOf(editingRoutine?.voiceAnnouncementEnabled ?: userPreferences.autoVoiceAnnouncement)
    }
    var language by remember(routineKey) {
        mutableStateOf(editingRoutine?.language ?: userPreferences.preferredLanguage)
    }
    var isEnabled by remember(routineKey) {
        mutableStateOf(editingRoutine?.isEnabled ?: true)
    }

    var titleError by remember { mutableStateOf<String?>(null) }
    var weekdayError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingRoutine == null) "Add Daily Routine" else "Edit Routine",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )

            // Period selector (Morning / Afternoon / Evening / Night)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RoutinePeriod.entries.forEach { itemPeriod ->
                    val selected = itemPeriod == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) colors.electricBlueBright.copy(alpha = 0.22f) else colors.rowSurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.electricBlueBright else colors.glassBorderLight,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                period = itemPeriod
                                if (editingRoutine == null && !hasManuallyEditedTime) {
                                    hour = itemPeriod.defaultHour
                                    minute = itemPeriod.defaultMinute
                                }
                            }
                            .padding(vertical = 9.dp)
                            .testTag("routine_editor_period_${itemPeriod.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = itemPeriod.title.removeSuffix(" Routine"),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (selected) colors.cyanSoft else colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) titleError = null
                    },
                    label = { Text("Routine title") },
                    singleLine = true,
                    isError = titleError != null,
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
                        .testTag("routine_title_input")
                )
                if (titleError != null) {
                    Text(
                        text = titleError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.roseAccent,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 3,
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
                    .testTag("routine_notes_input")
            )

            TimeWheelSelectorCard(
                hour24 = hour,
                minute = minute,
                use24HourFormat = use24HourFormat,
                onTimeChange = { newHour, newMin ->
                    hasManuallyEditedTime = true
                    hour = newHour
                    minute = newMin
                }
            )

            RepeatSelectorSection(
                selectedRepeat = repeatOption,
                selectedWeekdays = weekdays,
                weekdayError = weekdayError,
                onSelectRepeat = { option ->
                    repeatOption = option
                    weekdayError = null
                    if (option == RepeatOption.WEEKLY && weekdays.isEmpty()) {
                        weekdays = WeekdayHelper.defaultWeeklyDays
                    }
                },
                onToggleWeekday = { day ->
                    if (repeatOption != RepeatOption.WEEKLY) {
                        repeatOption = RepeatOption.WEEKLY
                    }
                    weekdays = if (day in weekdays) weekdays - day else weekdays + day
                    if (weekdays.isNotEmpty()) weekdayError = null
                }
            )

            PrioritySelectorSection(
                selectedPriority = priority,
                onSelectPriority = { priority = it }
            )

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        val selected = cat == category
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { category = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.cardSurfaceElevated else colors.rowSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.electricBlueBright else colors.glassBorderSubtle
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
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

            LanguageSelectorCard(
                selectedLanguage = language,
                onSelectLanguage = { language = it }
            )

            RoutineEditorSwitchRow("Enable routine", isEnabled) { isEnabled = it }
            RoutineEditorSwitchRow("Alarm reminder", hasAlarm) { hasAlarm = it }
            RoutineEditorSwitchRow("Voice announcement", voiceEnabled) { voiceEnabled = it }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.electricBlueBright, colors.electricBlue)
                        )
                    )
                    .clickable {
                        val cleanTitle = title.trim()
                        if (cleanTitle.isEmpty()) {
                            titleError = "Please enter a routine title."
                            return@clickable
                        }
                        if (repeatOption == RepeatOption.WEEKLY && weekdays.isEmpty()) {
                            weekdayError = "Select at least one weekday."
                            return@clickable
                        }
                        onSave(
                            editingRoutine?.id,
                            cleanTitle,
                            notes,
                            period,
                            hour,
                            minute,
                            repeatOption,
                            weekdays,
                            priority,
                            category,
                            hasAlarm,
                            voiceEnabled,
                            language,
                            isEnabled,
                            editingRoutine?.sortOrder ?: 0
                        )
                        onDismiss()
                    }
                    .testTag("save_routine_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (editingRoutine == null) "Save Routine" else "Update Routine",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (editingRoutine != null) {
                TextButton(
                    onClick = {
                        onDelete(editingRoutine.id)
                        onDismiss()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("delete_routine_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = colors.roseAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Routine", color = colors.roseAccent)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun RoutineEditorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.electricBlueBright,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.progressTrack
            )
        )
    }
}
