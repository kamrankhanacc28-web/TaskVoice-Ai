package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RepeatOption
import com.example.data.local.RoutinePeriod
import com.example.data.local.RoutineSectionEntity
import com.example.data.local.TaskCategory
import com.example.data.local.WeekdayHelper
import com.example.domain.model.RoutineProgressSummary
import com.example.domain.model.RoutineSectionGroup
import com.example.domain.usecase.DateTimeHelper
import com.example.domain.usecase.RoutineManagerLogic
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun RoutineProgressBanner(
    progress: RoutineProgressSummary,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val animatedFraction by animateFloatAsState(
        targetValue = progress.progressFraction,
        animationSpec = tween(durationMillis = 500),
        label = "routine_progress_fraction"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val trackWidth = maxWidth
                // Background track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.progressTrack)
                )
                // Active gradient fill
                if (animatedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceIn(0.04f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        colors.cyanGlow,
                                        colors.electricBlueBright,
                                        colors.violetAmbient
                                    )
                                )
                            )
                    )
                }
                // Progress badge thumb
                val thumbOffset = ((trackWidth - 20.dp) * animatedFraction).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffset)
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardSurfaceElevated)
                        .border(1.2.dp, colors.cyanSoft, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = colors.emeraldAccent,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.cardSurfaceElevated)
                    .border(1.dp, colors.glassBorderLight, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checklist,
                    contentDescription = null,
                    tint = colors.purpleAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = colors.cyanSoft,
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("${progress.percentage}%")
                }
                withStyle(SpanStyle(color = colors.textSecondary)) {
                    append(" of Daily Routine Completed (${progress.completedCount}/${progress.totalCount})")
                }
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            modifier = Modifier.testTag("routine_progress_text")
        )
    }
}

@Composable
fun RoutinePeriodCard(
    group: RoutineSectionGroup,
    use24HourFormat: Boolean,
    todayEpochDay: Long,
    isReorderMode: Boolean,
    onToggleSection: (Boolean) -> Unit,
    onToggleCompletion: (DailyRoutineEntity) -> Unit,
    onToggleEnabled: (DailyRoutineEntity) -> Unit,
    onMoveUp: (DailyRoutineEntity) -> Unit,
    onMoveDown: (DailyRoutineEntity) -> Unit,
    onEditRoutine: (DailyRoutineEntity) -> Unit,
    onDeleteRoutine: (DailyRoutineEntity) -> Unit,
    onAddForPeriod: (RoutinePeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val sectionEnabled = group.section.isEnabled
    val periodIcon = when (group.period) {
        RoutinePeriod.MORNING -> Icons.Rounded.WbSunny
        RoutinePeriod.AFTERNOON -> Icons.Rounded.LocalCafe
        RoutinePeriod.EVENING -> Icons.Rounded.NightsStay
        RoutinePeriod.NIGHT -> Icons.Rounded.Bedtime
    }
    val periodTint = when (group.period) {
        RoutinePeriod.MORNING -> colors.amberAccent
        RoutinePeriod.AFTERNOON -> colors.pendingWarmCount
        RoutinePeriod.EVENING -> colors.amberAccent
        RoutinePeriod.NIGHT -> colors.purpleAccent
    }
    val taskCountLabel = if (group.routines.size == 1) "1 task" else "${group.routines.size} tasks"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_section_card_${group.period.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (sectionEnabled) colors.glassBorderLight else colors.glassBorderSubtle
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = periodIcon,
                        contentDescription = null,
                        tint = if (sectionEnabled) periodTint else colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.period.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                            color = if (sectionEnabled) colors.textPrimary else colors.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$taskCountLabel, ${group.period.timeWindowLabel}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = sectionEnabled,
                    onCheckedChange = onToggleSection,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.electricBlueBright,
                        uncheckedThumbColor = colors.textSecondary,
                        uncheckedTrackColor = colors.progressTrack
                    ),
                    modifier = Modifier.testTag("routine_section_switch_${group.period.name.lowercase()}")
                )
            }

            if (group.routines.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAddForPeriod(group.period) },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.rowSurface,
                    border = BorderStroke(1.dp, colors.glassBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.cyanSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add ${group.period.title.removeSuffix(" Routine")} task",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cyanSoft
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.routines.forEachIndexed { index, routine ->
                        RoutineTaskItemRow(
                            routine = routine,
                            sectionEnabled = sectionEnabled,
                            use24HourFormat = use24HourFormat,
                            isCompletedToday = RoutineManagerLogic.isRoutineCompletedToday(routine, todayEpochDay),
                            isReorderMode = isReorderMode,
                            canMoveUp = index > 0,
                            canMoveDown = index < group.routines.lastIndex,
                            onToggleCompletion = { onToggleCompletion(routine) },
                            onToggleEnabled = { onToggleEnabled(routine) },
                            onMoveUp = { onMoveUp(routine) },
                            onMoveDown = { onMoveDown(routine) },
                            onDelete = { onDeleteRoutine(routine) },
                            onClick = { onEditRoutine(routine) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineTaskItemRow(
    routine: DailyRoutineEntity,
    sectionEnabled: Boolean,
    use24HourFormat: Boolean,
    isCompletedToday: Boolean,
    isReorderMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleCompletion: () -> Unit,
    onToggleEnabled: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    val isActive = sectionEnabled && routine.isEnabled
    val formattedTime = DateTimeHelper.formatTime(routine.hour, routine.minute, use24HourFormat)

    val itemIcon = routineItemIcon(routine)
    val itemIconTint = when {
        isCompletedToday -> colors.emeraldAccent
        routine.category == TaskCategory.HEALTH -> colors.cyanSoft
        routine.category == TaskCategory.STUDY -> colors.purpleAccent
        routine.category == TaskCategory.WORK -> colors.electricBlueBright
        else -> colors.amberAccent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isActive) 1f else 0.56f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("routine_item_row_${routine.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.rowSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompletedToday && isActive) {
                colors.emeraldAccent.copy(alpha = 0.45f)
            } else {
                colors.glassBorderSubtle
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleCompletion)
                    .testTag("routine_complete_toggle_${routine.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompletedToday) colors.emeraldBadgeBg else colors.cardSurfaceElevated
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCompletedToday) Icons.Rounded.Check else itemIcon,
                        contentDescription = "Toggle routine completion",
                        tint = itemIconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$formattedTime – ${routine.title}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    if (!routine.isEnabled) append("Paused • ")
                    append(
                        when (routine.repeatOption) {
                            RepeatOption.DAILY -> "Daily"
                            RepeatOption.WEEKLY -> "Weekly"
                            RepeatOption.MONTHLY -> "Monthly"
                            RepeatOption.NEVER -> "One-time"
                        }
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = colors.textMuted,
                    maxLines = 1
                )
            }

            if (isReorderMode) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("routine_move_up_${routine.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Move routine up",
                        tint = if (canMoveUp) colors.cyanSoft else colors.textMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("routine_move_down_${routine.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Move routine down",
                        tint = if (canMoveDown) colors.cyanSoft else colors.textMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("routine_delete_${routine.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete routine",
                        tint = colors.roseAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (routine.voiceAnnouncementEnabled) {
                            Icons.Rounded.Mic
                        } else {
                            Icons.Rounded.MicOff
                        },
                        contentDescription = null,
                        tint = if (routine.voiceAnnouncementEnabled && isActive) {
                            colors.cyanSoft
                        } else {
                            colors.textMuted
                        },
                        modifier = Modifier.size(17.dp)
                    )

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (routine.isEnabled && routine.hasAlarm) {
                                    colors.electricBlue.copy(alpha = 0.20f)
                                } else {
                                    colors.cardSurfaceElevated
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (routine.isEnabled) {
                                    colors.electricBlueBright.copy(alpha = 0.55f)
                                } else {
                                    colors.glassBorderSubtle
                                },
                                shape = CircleShape
                            )
                            .clickable(onClick = onToggleEnabled)
                            .testTag("routine_enable_toggle_${routine.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (routine.isEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = "Enable or disable routine",
                            tint = if (routine.isEnabled) colors.electricBlueBright else colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun routineItemIcon(routine: DailyRoutineEntity): ImageVector {
    val lower = routine.title.lowercase()
    return when {
        lower.contains("sleep") || routine.period == RoutinePeriod.NIGHT -> Icons.Rounded.Bedtime
        lower.contains("exercise") || lower.contains("workout") || routine.category == TaskCategory.HEALTH ->
            Icons.Rounded.FitnessCenter
        lower.contains("study") || routine.category == TaskCategory.STUDY -> Icons.Rounded.Psychology
        lower.contains("dev") || lower.contains("code") || routine.category == TaskCategory.WORK ->
            Icons.Rounded.Code
        lower.contains("dinner") || lower.contains("meal") || lower.contains("cook") ->
            Icons.Rounded.Restaurant
        else -> Icons.Rounded.NotificationsActive
    }
}

@Composable
fun WeeklyRepeatSelectionBar(
    selectedPeriod: RoutinePeriod,
    section: RoutineSectionEntity,
    onSelectPeriod: (RoutinePeriod) -> Unit,
    onToggleDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.glassBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RoutinePeriod.entries.forEach { period ->
                    val active = period == selectedPeriod
                    val shortLabel = period.title.removeSuffix(" Routine")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (active) colors.electricBlueBright.copy(alpha = 0.22f) else colors.rowSurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (active) colors.electricBlueBright else colors.glassBorderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectPeriod(period) }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (active) colors.cyanSoft else colors.textSecondary,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.routines_weekly_repeat_label),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WeekdayHelper.mondayFirstDays.forEach { (dayConstant, dayLetter) ->
                        val selected = dayConstant in section.repeatWeekdays
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (selected) colors.electricBlueBright else colors.cardSurfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.cyanSoft else colors.glassBorderSubtle,
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .clickable { onToggleDay(dayConstant) }
                                .testTag("routine_repeat_day_$dayConstant"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayLetter,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = if (selected) Color.White else colors.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
