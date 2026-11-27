package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.components.ScheduleCalendarCard
import com.example.ui.components.ScheduleTimelineTaskRow
import com.example.ui.components.ScheduleTopHeader
import com.example.ui.components.TaskDetailsBottomSheet
import com.example.ui.components.WeeklyDaySelectorStrip
import com.example.ui.theme.TaskVoiceTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    selectedEpochDay: Long,
    tasksForSelectedDate: List<TaskEntity>,
    allTasks: List<TaskEntity>,
    use24HourFormat: Boolean,
    onSelectDate: (Long) -> Unit,
    onToggleCompletion: (TaskEntity) -> Unit,
    onToggleVoice: (TaskEntity) -> Unit,
    onRescheduleTask: (taskId: Long, newEpochDay: Long, newHour: Int, newMinute: Int) -> Unit,
    onEditTaskClick: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onAddTaskClick: (Long) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    var isMonthExpanded by remember { mutableStateOf(false) }
    var selectedTaskForDetailId by remember { mutableStateOf<Long?>(null) }
    var reschedulingTask by remember { mutableStateOf<TaskEntity?>(null) }

    val todayEpoch = remember { DateTimeHelper.todayEpochDay() }
    val weekDays = remember(selectedEpochDay, todayEpoch) {
        DateTimeHelper.weekDaysFor(selectedEpochDay, todayEpoch)
    }
    val monthGrid = remember(selectedEpochDay, todayEpoch) {
        DateTimeHelper.monthGridFor(selectedEpochDay, todayEpoch)
    }

    val activeDetailTask = remember(selectedTaskForDetailId, allTasks) {
        selectedTaskForDetailId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                ScheduleTopHeader(
                    isMonthExpanded = isMonthExpanded,
                    onToggleMonthExpanded = { isMonthExpanded = !isMonthExpanded },
                    onJumpToToday = { onSelectDate(DateTimeHelper.todayEpochDay()) },
                    onAddTaskClick = { onAddTaskClick(selectedEpochDay) },
                    onProfileClick = onProfileClick
                )

                Spacer(modifier = Modifier.height(10.dp))

                ScheduleCalendarCard(
                    selectedEpochDay = selectedEpochDay,
                    weekDays = weekDays,
                    monthGrid = monthGrid,
                    isMonthExpanded = isMonthExpanded,
                    hasTasksOnDate = { epoch ->
                        allTasks.any { DateTimeHelper.isTaskActiveOnDate(it, epoch) }
                    },
                    onToggleMonthExpanded = { isMonthExpanded = !isMonthExpanded },
                    onPreviousPeriod = {
                        val target = if (isMonthExpanded) {
                            DateTimeHelper.addMonths(selectedEpochDay, -1)
                        } else {
                            DateTimeHelper.addDays(selectedEpochDay, -7)
                        }
                        onSelectDate(target)
                    },
                    onNextPeriod = {
                        val target = if (isMonthExpanded) {
                            DateTimeHelper.addMonths(selectedEpochDay, 1)
                        } else {
                            DateTimeHelper.addDays(selectedEpochDay, 7)
                        }
                        onSelectDate(target)
                    },
                    onSelectDate = onSelectDate
                )

                Spacer(modifier = Modifier.height(12.dp))

                WeeklyDaySelectorStrip(
                    weekDays = weekDays,
                    selectedEpochDay = selectedEpochDay,
                    onSelectDate = onSelectDate
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (tasksForSelectedDate.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("schedule_empty_state"),
                            shape = RoundedCornerShape(18.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.glassBorderLight)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EventBusy,
                                    contentDescription = null,
                                    tint = colors.cyanSoft,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No tasks scheduled",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Nothing planned for ${DateTimeHelper.formatEpochDay(selectedEpochDay)}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { onAddTaskClick(selectedEpochDay) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.electricBlueBright,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Add Task")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 86.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(
                            items = tasksForSelectedDate,
                            key = { _, task -> task.id }
                        ) { index, task ->
                            ScheduleTimelineTaskRow(
                                task = task,
                                isFirst = index == 0,
                                isLast = index == tasksForSelectedDate.lastIndex,
                                use24HourFormat = use24HourFormat,
                                onCardClick = { selectedTaskForDetailId = task.id },
                                onToggleCompletion = { onToggleCompletion(task) },
                                onToggleVoice = { onToggleVoice(task) }
                            )
                        }
                    }
                }
            }

            // Floating Add Task Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 18.dp)
                    .size(58.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = colors.electricBlueBright,
                        spotColor = colors.electricBlueBright
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(colors.electricBlueBright, colors.electricBlue)
                        )
                    )
                    .clickable { onAddTaskClick(selectedEpochDay) }
                    .testTag("schedule_add_task_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add new task",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }

    if (activeDetailTask != null) {
        TaskDetailsBottomSheet(
            task = activeDetailTask,
            use24HourFormat = use24HourFormat,
            onDismiss = { selectedTaskForDetailId = null },
            onToggleCompletion = { onToggleCompletion(activeDetailTask) },
            onRescheduleClick = {
                selectedTaskForDetailId = null
                reschedulingTask = activeDetailTask
            },
            onEditClick = {
                selectedTaskForDetailId = null
                onEditTaskClick(activeDetailTask)
            },
            onDeleteClick = {
                selectedTaskForDetailId = null
                onDeleteTask(activeDetailTask.id)
            }
        )
    }

    reschedulingTask?.let { targetTask ->
        QuickRescheduleDialog(
            task = targetTask,
            use24HourFormat = use24HourFormat,
            onDismiss = { reschedulingTask = null },
            onConfirm = { newEpochDay, newHour, newMinute ->
                reschedulingTask = null
                onRescheduleTask(targetTask.id, newEpochDay, newHour, newMinute)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickRescheduleDialog(
    task: TaskEntity,
    use24HourFormat: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newEpochDay: Long, newHour: Int, newMinute: Int) -> Unit
) {
    val colors = TaskVoiceTheme.colors
    var pickedEpochDay by remember(task.id) { mutableLongStateOf(task.scheduledDateEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState(
        initialHour = task.hour,
        initialMinute = task.minute,
        is24Hour = use24HourFormat
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = "Reschedule \"${task.title}\"",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    border = BorderStroke(1.dp, colors.glassBorderLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.cyanSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = DateTimeHelper.formatEpochDay(pickedEpochDay),
                        color = colors.textPrimary
                    )
                }

                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = colors.cardSurfaceElevated,
                        selectorColor = colors.electricBlueBright,
                        containerColor = colors.cardSurface,
                        periodSelectorSelectedContainerColor = colors.electricBlueBright.copy(alpha = 0.25f),
                        periodSelectorSelectedContentColor = colors.cyanSoft,
                        timeSelectorSelectedContainerColor = colors.electricBlueBright.copy(alpha = 0.25f),
                        timeSelectorSelectedContentColor = colors.textPrimary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(pickedEpochDay, timePickerState.hour, timePickerState.minute)
                }
            ) {
                Text("Save", color = colors.cyanSoft)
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
            initialSelectedDateMillis = DateTimeHelper.epochDayToUtcPickerMillis(pickedEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = colors.cardSurface),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            pickedEpochDay = DateTimeHelper.utcPickerMillisToEpochDay(utcMillis)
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
                    selectedDayContentColor = Color.White,
                    todayContentColor = colors.cyanSoft,
                    todayDateBorderColor = colors.cyanSoft
                )
            )
        }
    }
}
