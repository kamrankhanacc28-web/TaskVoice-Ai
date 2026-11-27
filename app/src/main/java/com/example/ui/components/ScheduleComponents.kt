package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RepeatOption
import com.example.data.local.TaskEntity
import com.example.data.local.TaskPriority
import com.example.data.local.WeekdayHelper
import com.example.domain.usecase.CalendarDayInfo
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun ScheduleTopHeader(
    isMonthExpanded: Boolean,
    onToggleMonthExpanded: () -> Unit,
    onJumpToToday: () -> Unit,
    onAddTaskClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Box(modifier = Modifier.align(Alignment.CenterStart)) {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("schedule_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Schedule options",
                    tint = colors.textPrimary
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = colors.cardSurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Jump to Today", color = colors.textPrimary) },
                    onClick = {
                        menuExpanded = false
                        onJumpToToday()
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (isMonthExpanded) "Collapse Month View" else "Expand Month View",
                            color = colors.textPrimary
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleMonthExpanded()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Create New Task", color = colors.cyanSoft) },
                    onClick = {
                        menuExpanded = false
                        onAddTaskClick()
                    }
                )
            }
        }

        Text(
            text = "My Schedule",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Center)
        )

        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick)
                .testTag("schedule_profile_button"),
            shape = CircleShape,
            color = colors.profileCircleBg,
            border = BorderStroke(1.dp, colors.glassBorderLight)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = "Profile and Settings",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ScheduleCalendarCard(
    selectedEpochDay: Long,
    weekDays: List<CalendarDayInfo>,
    monthGrid: List<CalendarDayInfo?>,
    isMonthExpanded: Boolean,
    hasTasksOnDate: (Long) -> Boolean,
    onToggleMonthExpanded: () -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onSelectDate: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("schedule_calendar_card"),
        shape = shape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.glassBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            // Month-Year Header with < and > navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPreviousPeriod,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("calendar_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = if (isMonthExpanded) "Previous month" else "Previous week",
                        tint = colors.textSecondary
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleMonthExpanded)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("calendar_month_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = DateTimeHelper.formatMonthYear(selectedEpochDay),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (isMonthExpanded) {
                            Icons.Rounded.ExpandLess
                        } else {
                            Icons.Rounded.ExpandMore
                        },
                        contentDescription = "Toggle full month calendar",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onNextPeriod,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("calendar_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = if (isMonthExpanded) "Next month" else "Next week",
                        tint = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Weekday header labels (Mon .. Sun)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                weekDays.forEach { day ->
                    Text(
                        text = day.dayOfWeekShort,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = if (day.epochDay == selectedEpochDay) colors.cyanSoft else colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Week strip (always visible when collapsed)
            AnimatedVisibility(visible = !isMonthExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    weekDays.forEach { day ->
                        CalendarDayCell(
                            day = day,
                            isSelected = day.epochDay == selectedEpochDay,
                            hasTasks = hasTasksOnDate(day.epochDay),
                            onClick = { onSelectDate(day.epochDay) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Full month grid when expanded
            AnimatedVisibility(visible = isMonthExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    monthGrid.chunked(7).forEach { weekRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (i in 0 until 7) {
                                val cell = weekRow.getOrNull(i)
                                if (cell == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(42.dp))
                                } else {
                                    CalendarDayCell(
                                        day = cell,
                                        isSelected = cell.epochDay == selectedEpochDay,
                                        hasTasks = hasTasksOnDate(cell.epochDay),
                                        onClick = { onSelectDate(cell.epochDay) },
                                        modifier = Modifier.weight(1f)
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

@Composable
private fun CalendarDayCell(
    day: CalendarDayInfo,
    isSelected: Boolean,
    hasTasks: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("calendar_day_${day.epochDay}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .then(
                    if (isSelected) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = colors.electricBlueBright,
                            spotColor = colors.electricBlueBright
                        )
                    } else Modifier
                )
                .clip(CircleShape)
                .background(
                    when {
                        isSelected -> colors.electricBlueBright
                        day.isToday -> colors.cardSurfaceElevated
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = when {
                    isSelected -> Color.White
                    day.isToday -> colors.cyanSoft
                    else -> colors.textPrimary
                },
                fontWeight = if (isSelected || day.isToday) FontWeight.Bold else FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(
                    if (hasTasks) {
                        if (isSelected) Color.White else colors.cyanSoft
                    } else {
                        Color.Transparent
                    }
                )
        )
    }
}

@Composable
fun WeeklyDaySelectorStrip(
    weekDays: List<CalendarDayInfo>,
    selectedEpochDay: Long,
    onSelectDate: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_day_selector"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        weekDays.forEach { day ->
            val isSelected = day.epochDay == selectedEpochDay
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 12.dp,
                                shape = shape,
                                ambientColor = colors.electricBlueBright,
                                spotColor = colors.electricBlueBright
                            )
                        } else Modifier
                    )
                    .clip(shape)
                    .background(
                        if (isSelected) {
                            Brush.verticalGradient(
                                colors = listOf(colors.electricBlueBright, colors.electricBlue)
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(colors.rowSurface, colors.cardSurface)
                            )
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.cyanSoft.copy(alpha = 0.7f) else colors.glassBorderSubtle,
                        shape = shape
                    )
                    .clickable { onSelectDate(day.epochDay) }
                    .padding(vertical = 8.dp, horizontal = 2.dp)
                    .testTag("week_pill_${day.epochDay}"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = day.dayOfWeekShort,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (isSelected) Color.White else colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                    Text(
                        text = if (isSelected) day.monthShortDay else day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = if (isSelected) 11.sp else 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isSelected) Color.White else colors.textPrimary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ScheduleTimelineTaskRow(
    task: TaskEntity,
    isFirst: Boolean,
    isLast: Boolean,
    use24HourFormat: Boolean,
    onCardClick: () -> Unit,
    onToggleCompletion: () -> Unit,
    onToggleVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val cardShape = RoundedCornerShape(16.dp)
    val hourLabel = DateTimeHelper.formatHourLabel(task.hour, use24HourFormat)
    val formattedTime = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat)

    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> colors.roseAccent
        TaskPriority.MEDIUM -> colors.amberAccent
        TaskPriority.LOW -> colors.emeraldAccent
    }
    val priorityBg = when (task.priority) {
        TaskPriority.HIGH -> colors.roseBadgeBg
        TaskPriority.MEDIUM -> colors.amberBadgeBg
        TaskPriority.LOW -> colors.emeraldBadgeBg
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("schedule_task_row_${task.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Hour Label + Glowing Vertical Timeline Rail
        Row(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = hourLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textSecondary,
                maxLines = 1,
                modifier = Modifier.width(46.dp)
            )

            Canvas(
                modifier = Modifier
                    .width(24.dp)
                    .fillMaxHeight()
            ) {
                val railX = size.width * 0.45f
                val midY = size.height / 2f
                val topY = if (isFirst) midY - 20.dp.toPx() else 0f
                val bottomY = if (isLast) midY + 20.dp.toPx() else size.height

                // Vertical glowing rail segment
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.violetAmbient.copy(alpha = 0.85f),
                            colors.electricBlueBright,
                            colors.cyanGlow
                        )
                    ),
                    start = Offset(railX, topY),
                    end = Offset(railX, bottomY),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Horizontal tick mark
                drawLine(
                    color = colors.cyanSoft,
                    start = Offset(railX - 5.dp.toPx(), midY),
                    end = Offset(railX + 6.dp.toPx(), midY),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Node dot
                drawCircle(
                    color = if (task.isCompleted) colors.emeraldAccent else colors.cyanGlow,
                    radius = 4.dp.toPx(),
                    center = Offset(railX, midY)
                )
            }
        }

        // Right Glowing Task Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 5.dp)
                .clip(cardShape)
                .clickable(onClick = onCardClick)
                .testTag("schedule_task_card_${task.id}"),
            shape = cardShape,
            color = colors.rowSurface,
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = if (task.isCompleted) {
                        listOf(
                            colors.emeraldAccent.copy(alpha = 0.50f),
                            colors.glassBorderLight
                        )
                    } else {
                        listOf(
                            colors.electricBlueBright.copy(alpha = 0.70f),
                            colors.violetAmbient.copy(alpha = 0.55f)
                        )
                    }
                )
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append(formattedTime)
                                if (task.repeatOption != RepeatOption.NEVER) {
                                    append(" • ")
                                    append(task.repeatOption.label)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textSecondary
                        )
                    }

                    // Completion toggle button
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleCompletion)
                            .testTag("schedule_toggle_complete_${task.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.isCompleted) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.emeraldAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Completed",
                                    tint = colors.bgTop,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(colors.amberBadgeBg)
                                    .border(1.2.dp, colors.amberAccent.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Mark complete",
                                    tint = colors.amberAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Priority badge
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = priorityBg,
                            border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(priorityColor)
                                )
                                Text(
                                    text = task.priority.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Completion state icon
                        Icon(
                            imageVector = if (task.isCompleted) {
                                Icons.Rounded.Check
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = if (task.isCompleted) "Completed" else "Pending",
                            tint = if (task.isCompleted) colors.emeraldAccent else colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Voice status icon button
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                if (task.voiceAnnouncementEnabled) {
                                    colors.electricBlueBright.copy(alpha = 0.16f)
                                } else {
                                    colors.cardSurfaceElevated
                                }
                            )
                            .clickable(onClick = onToggleVoice)
                            .testTag("schedule_toggle_voice_${task.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (task.voiceAnnouncementEnabled) {
                                Icons.Rounded.Mic
                            } else {
                                Icons.Rounded.MicOff
                            },
                            contentDescription = if (task.voiceAnnouncementEnabled) {
                                "Voice announcement enabled"
                            } else {
                                "Voice announcement muted"
                            },
                            tint = if (task.voiceAnnouncementEnabled) colors.cyanSoft else colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailsBottomSheet(
    task: TaskEntity,
    use24HourFormat: Boolean,
    onDismiss: () -> Unit,
    onToggleCompletion: () -> Unit,
    onRescheduleClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> colors.roseAccent
        TaskPriority.MEDIUM -> colors.amberAccent
        TaskPriority.LOW -> colors.emeraldAccent
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = priorityColor.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, priorityColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${task.priority.label} Priority",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (task.isCompleted) colors.emeraldBadgeBg else colors.amberBadgeBg
                ) {
                    Text(
                        text = if (task.isCompleted) "Completed" else "Pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (task.isCompleted) colors.emeraldAccent else colors.amberAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )

            if (task.notes.isNotBlank()) {
                Text(
                    text = task.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.rowSurface,
                border = BorderStroke(1.dp, colors.glassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailRow(
                        icon = Icons.Rounded.CalendarMonth,
                        label = "Date & Time",
                        value = "${DateTimeHelper.formatEpochDay(task.scheduledDateEpochDay)} • ${
                            DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat)
                        }"
                    )
                    DetailRow(
                        icon = Icons.Rounded.EventRepeat,
                        label = "Repeat",
                        value = if (task.repeatOption == RepeatOption.WEEKLY && task.repeatWeekdays.isNotEmpty()) {
                            val dayNames = WeekdayHelper.orderedDays
                                .filter { it.first in task.repeatWeekdays }
                                .joinToString(" ") { it.second }
                            "Weekly ($dayNames)"
                        } else {
                            task.repeatOption.label
                        }
                    )
                    DetailRow(
                        icon = if (task.voiceAnnouncementEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        label = "Voice Announcement",
                        value = if (task.voiceAnnouncementEnabled) {
                            "Enabled (${task.language.label})"
                        } else {
                            "Disabled"
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleCompletion,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (task.isCompleted) colors.cardSurfaceElevated else colors.emeraldAccent,
                        contentColor = if (task.isCompleted) colors.textPrimary else colors.bgTop
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_toggle_complete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (task.isCompleted) "Reopen" else "Complete")
                }

                OutlinedButton(
                    onClick = onRescheduleClick,
                    border = BorderStroke(1.dp, colors.electricBlueBright),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_reschedule_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = colors.cyanSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reschedule", color = colors.cyanSoft)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    border = BorderStroke(1.dp, colors.glassBorderLight),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Task", color = colors.textPrimary)
                }

                OutlinedButton(
                    onClick = onDeleteClick,
                    border = BorderStroke(1.dp, colors.roseAccent.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = colors.roseAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete", color = colors.roseAccent)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    val colors = TaskVoiceTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.cyanSoft,
            modifier = Modifier.size(18.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        }
    }
}
