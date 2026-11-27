package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.RepeatOption
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.WeekdayHelper
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.theme.TaskVoiceTheme
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeWheelSelectorCard(
    hour24: Int,
    minute: Int,
    use24HourFormat: Boolean,
    onTimeChange: (newHour24: Int, newMinute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val shape = RoundedCornerShape(18.dp)

    val safeHour24 = hour24.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val isPm = safeHour24 >= 12
    val displayHour = DateTimeHelper.toDisplayHour(safeHour24, use24HourFormat)

    // Keep latest state references so wheel/switch lambdas never read stale defaults across recompositions
    val currentHour24 by rememberUpdatedState(safeHour24)
    val currentMinute by rememberUpdatedState(safeMinute)
    val currentIsPm by rememberUpdatedState(isPm)
    val currentDisplayHour by rememberUpdatedState(displayHour)
    val currentOnTimeChange by rememberUpdatedState(onTimeChange)

    var showManualTimeDialog by remember { mutableStateOf(false) }

    val hourRange = remember(use24HourFormat) {
        if (use24HourFormat) (0..23).toList() else (1..12).toList()
    }
    val minuteRange = remember { (0..59).toList() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.cardSurface,
                            colors.bgMiddle,
                            colors.cardSurface
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.violetAmbient.copy(alpha = 0.22f),
                            colors.indigoAmbient.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.52f)
                )
            }
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.violetAmbient.copy(alpha = 0.85f),
                        colors.indigoAmbient.copy(alpha = 0.65f),
                        colors.violetAmbient.copy(alpha = 0.80f)
                    )
                ),
                shape = shape
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("time_wheel_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.task_time_header),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { showManualTimeDialog = true }
                        .testTag("manual_time_input_button"),
                    shape = RoundedCornerShape(50),
                    color = colors.electricBlueBright.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, colors.cyanSoft.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = DateTimeHelper.formatTime(safeHour24, safeMinute, use24HourFormat),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.cyanSoft,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_manual_time_input),
                            tint = colors.cyanSoft,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelNumberColumn(
                    values = hourRange,
                    selectedValue = displayHour,
                    onValueSelected = { newDisplayHour ->
                        val updatedHour24 = DateTimeHelper.toHour24(
                            displayHour = newDisplayHour,
                            isPm = currentIsPm,
                            use24Hour = use24HourFormat
                        )
                        currentOnTimeChange(updatedHour24, currentMinute)
                    },
                    testTagPrefix = "hour_wheel"
                )

                Text(
                    text = ":",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                WheelNumberColumn(
                    values = minuteRange,
                    selectedValue = safeMinute,
                    onValueSelected = { newMinute ->
                        currentOnTimeChange(currentHour24, newMinute)
                    },
                    testTagPrefix = "minute_wheel"
                )

                if (!use24HourFormat) {
                    Spacer(modifier = Modifier.width(18.dp))
                    AmPmVerticalSwitch(
                        isPm = isPm,
                        onToggle = { targetPm ->
                            if (targetPm != currentIsPm) {
                                val updatedHour24 = DateTimeHelper.toHour24(
                                    displayHour = currentDisplayHour,
                                    isPm = targetPm,
                                    use24Hour = false
                                )
                                currentOnTimeChange(updatedHour24, currentMinute)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showManualTimeDialog) {
        ManualTimeInputDialog(
            initialHour24 = safeHour24,
            initialMinute = safeMinute,
            use24HourFormat = use24HourFormat,
            onDismiss = { showManualTimeDialog = false },
            onConfirm = { newHour24, newMinute ->
                currentOnTimeChange(newHour24, newMinute)
                showManualTimeDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualTimeInputDialog(
    initialHour24: Int,
    initialMinute: Int,
    use24HourFormat: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (hour24: Int, minute: Int) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var useKeyboardInput by remember { mutableStateOf(true) }
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour24.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = use24HourFormat
    )
    val pickerColors = TimePickerDefaults.colors(
        clockDialColor = colors.cardSurfaceElevated,
        clockDialSelectedContentColor = Color.White,
        clockDialUnselectedContentColor = colors.textPrimary,
        selectorColor = colors.electricBlueBright,
        containerColor = colors.cardSurface,
        periodSelectorBorderColor = colors.glassBorderLight,
        periodSelectorSelectedContainerColor = colors.electricBlueBright,
        periodSelectorUnselectedContainerColor = colors.rowSurface,
        periodSelectorSelectedContentColor = Color.White,
        periodSelectorUnselectedContentColor = colors.textSecondary,
        timeSelectorSelectedContainerColor = colors.electricBlueBright.copy(alpha = 0.25f),
        timeSelectorUnselectedContainerColor = colors.rowSurface,
        timeSelectorSelectedContentColor = colors.textPrimary,
        timeSelectorUnselectedContentColor = colors.textSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.manual_time_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                IconButton(
                    onClick = { useKeyboardInput = !useKeyboardInput },
                    modifier = Modifier.testTag("toggle_manual_time_mode")
                ) {
                    Icon(
                        imageVector = if (useKeyboardInput) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                        contentDescription = stringResource(
                            if (useKeyboardInput) R.string.cd_switch_to_dial_time else R.string.cd_switch_to_keyboard_time
                        ),
                        tint = colors.cyanSoft
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (useKeyboardInput) {
                    TimeInput(
                        state = timePickerState,
                        colors = pickerColors
                    )
                } else {
                    TimePicker(
                        state = timePickerState,
                        colors = pickerColors
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag("confirm_manual_time_button")
            ) {
                Text(
                    text = stringResource(R.string.manual_time_confirm),
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.manual_time_cancel),
                    color = colors.textSecondary
                )
            }
        }
    )
}

private fun findCenteredIndex(listState: LazyListState, maxIndex: Int): Int {
    if (maxIndex < 0) return 0
    val layoutInfo = listState.layoutInfo
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return listState.firstVisibleItemIndex.coerceIn(0, maxIndex)
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return visible.minByOrNull { item ->
        abs((item.offset + item.size / 2) - viewportCenter)
    }?.index?.coerceIn(0, maxIndex) ?: listState.firstVisibleItemIndex.coerceIn(0, maxIndex)
}

@Composable
private fun WheelNumberColumn(
    values: List<Int>,
    selectedValue: Int,
    onValueSelected: (Int) -> Unit,
    testTagPrefix: String
) {
    val colors = TaskVoiceTheme.colors
    val itemHeight = 36.dp
    val selectedIndex = values.indexOf(selectedValue).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()

    val currentSelectedValue by rememberUpdatedState(selectedValue)
    val currentOnValueSelected by rememberUpdatedState(onValueSelected)
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    LaunchedEffect(selectedValue, values) {
        val targetIdx = values.indexOf(selectedValue)
        if (targetIdx >= 0 && !listState.isScrollInProgress && findCenteredIndex(listState, values.lastIndex) != targetIdx) {
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIdx)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    LaunchedEffect(listState, values) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .drop(1)
            .filter { inProgress -> !inProgress && !isProgrammaticScroll }
            .collect {
                val centerIdx = findCenteredIndex(listState, values.lastIndex)
                val newVal = values[centerIdx]
                if (newVal != currentSelectedValue) {
                    currentOnValueSelected(newVal)
                }
            }
    }

    Box(
        modifier = Modifier
            .width(64.dp)
            .height(itemHeight * 3),
        contentAlignment = Alignment.Center
    ) {
        // Center selection highlight frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.electricBlue.copy(alpha = 0.16f))
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(colors.cyanSoft, colors.electricBlueBright)
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * 3)
                .testTag(testTagPrefix)
        ) {
            items(values.size) { index ->
                val value = values[index]
                val isSelected = value == selectedValue
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clickable {
                            scope.launch {
                                isProgrammaticScroll = true
                                try {
                                    listState.animateScrollToItem(index)
                                } finally {
                                    isProgrammaticScroll = false
                                }
                                if (value != currentSelectedValue) {
                                    currentOnValueSelected(value)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d", value),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (isSelected) 18.sp else 15.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) colors.textPrimary else colors.textMuted.copy(alpha = 0.55f),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AmPmVerticalSwitch(
    isPm: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "AM",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = if (!isPm) colors.cyanSoft else colors.textMuted,
            fontWeight = if (!isPm) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onToggle(false) }
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("time_am_button")
        )

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (isPm) colors.electricBlueBright else colors.progressTrack
                )
                .border(1.dp, colors.glassBorderLight, RoundedCornerShape(50))
                .clickable { onToggle(!isPm) }
                .padding(3.dp)
                .testTag("time_ampm_switch"),
            contentAlignment = if (isPm) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.textPrimary)
            )
        }

        Text(
            text = "PM",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = if (isPm) colors.cyanSoft else colors.textMuted,
            fontWeight = if (isPm) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onToggle(true) }
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("time_pm_button")
        )
    }
}

@Composable
fun RepeatSelectorSection(
    selectedRepeat: RepeatOption,
    selectedWeekdays: Set<Int>,
    weekdayError: String?,
    onSelectRepeat: (RepeatOption) -> Unit,
    onToggleWeekday: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.repeat_options_label),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Segmented pill bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            color = colors.rowSurface,
            border = BorderStroke(1.dp, colors.glassBorderLight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                RepeatOption.entries.forEach { option ->
                    val selected = option == selectedRepeat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(
                                        colors = listOf(colors.electricBlueBright, colors.electricBlue)
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Transparent)
                                    )
                                }
                            )
                            .clickable { onSelectRepeat(option) }
                            .padding(vertical = 10.dp)
                            .testTag("repeat_${option.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Weekday selector bar (highlighted when Weekly is active; tapping any day activates Weekly & toggles day)
        val isWeekly = selectedRepeat == RepeatOption.WEEKLY
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.rowSurface,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    weekdayError != null -> colors.roseAccent
                    isWeekly -> colors.electricBlueBright.copy(alpha = 0.55f)
                    else -> colors.glassBorderSubtle
                }
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WeekdayHelper.orderedDays.forEach { (dayConstant, dayLetter) ->
                        val isDaySelected = dayConstant in selectedWeekdays
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isWeekly && isDaySelected -> colors.electricBlueBright
                                        !isWeekly && isDaySelected -> colors.electricBlue.copy(alpha = 0.35f)
                                        else -> colors.cardSurfaceElevated
                                    }
                                )
                                .clickable { onToggleWeekday(dayConstant) }
                                .testTag("weekday_chip_$dayConstant"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayLetter,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = if (isDaySelected) {
                                    colors.textPrimary
                                } else {
                                    colors.textSecondary
                                },
                                fontWeight = if (isDaySelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (weekdayError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = weekdayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.roseAccent,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PrioritySelectorSection(
    selectedPriority: TaskPriority,
    onSelectPriority: (TaskPriority) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.priority_selection_label),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TaskPriority.entries.forEach { priority ->
                val selected = priority == selectedPriority
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectPriority(priority) }
                        .testTag("priority_${priority.name.lowercase()}"),
                    shape = RoundedCornerShape(50),
                    color = if (selected) colors.cardSurfaceElevated else colors.rowSurface,
                    border = BorderStroke(
                        width = if (selected) 1.6.dp else 1.dp,
                        color = if (selected) colors.electricBlueBright else colors.glassBorderLight
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = priority.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LanguageSelectorCard(
    selectedLanguage: TaskLanguage,
    onSelectLanguage: (TaskLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.language_selection_label),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = true }
                    .testTag("language_selector_card"),
                shape = RoundedCornerShape(14.dp),
                color = colors.rowSurface,
                border = BorderStroke(1.dp, colors.glassBorderLight)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )

                        TaskLanguage.entries.forEach { lang ->
                            val isSelected = lang == selectedLanguage
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = if (isSelected) colors.textPrimary else colors.textMuted,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) {
                                            colors.electricBlueBright.copy(alpha = 0.20f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectLanguage(lang) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("language_${lang.name.lowercase()}")
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Choose language",
                        tint = colors.textSecondary
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.cardSurfaceElevated
            ) {
                TaskLanguage.entries.forEach { lang ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = lang.label,
                                color = if (lang == selectedLanguage) colors.cyanSoft else colors.textPrimary,
                                fontWeight = if (lang == selectedLanguage) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelectLanguage(lang)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
