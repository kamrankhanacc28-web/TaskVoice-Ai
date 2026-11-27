package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun TodayScheduleSection(
    tasks: List<TaskEntity>,
    use24HourFormat: Boolean,
    onToggleCompletion: (TaskEntity) -> Unit,
    onTaskClick: (TaskEntity) -> Unit,
    onSeeAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.todays_schedule_title),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )

            if (tasks.size > 4) {
                Text(
                    text = "See all (${tasks.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.electricBlueBright,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSeeAllClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("see_all_schedule_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (tasks.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.rowSurface,
                border = BorderStroke(1.dp, colors.glassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.empty_schedule_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.empty_schedule_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tasks.forEach { task ->
                    TaskScheduleRow(
                        task = task,
                        use24HourFormat = use24HourFormat,
                        onToggleCompletion = { onToggleCompletion(task) },
                        onClick = { onTaskClick(task) }
                    )
                }
            }
        }
    }
}

@Composable
fun TaskScheduleRow(
    task: TaskEntity,
    use24HourFormat: Boolean,
    onToggleCompletion: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val formattedTime = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat)

    val badgeBg = when {
        task.isCompleted -> colors.emeraldBadgeBg
        task.category == TaskCategory.STUDY || task.isRecurring -> colors.purpleBadgeBg
        task.category == TaskCategory.HEALTH -> colors.roseBadgeBg
        else -> colors.amberBadgeBg
    }
    val badgeTint = when {
        task.isCompleted -> colors.emeraldAccent
        task.category == TaskCategory.STUDY || task.isRecurring -> colors.purpleAccent
        task.category == TaskCategory.HEALTH -> colors.roseAccent
        else -> colors.amberAccent
    }
    val badgeIcon = when {
        task.isCompleted -> Icons.Rounded.CheckCircleOutline
        task.category == TaskCategory.STUDY || task.isRecurring -> Icons.Rounded.HourglassBottom
        task.category == TaskCategory.HEALTH -> Icons.Rounded.FavoriteBorder
        else -> Icons.Rounded.CalendarMonth
    }

    val toggleCd = stringResource(R.string.cd_toggle_task_status)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("task_row_${task.id}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.rowSurface,
        border = BorderStroke(1.dp, colors.glassBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = badgeTint,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "$formattedTime – ${task.title}",
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = if (task.isCompleted) colors.textPrimary.copy(alpha = 0.88f) else colors.textPrimary,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleCompletion)
                    .testTag("toggle_task_${task.id}")
                    .semantics { contentDescription = toggleCd },
                contentAlignment = Alignment.Center
            ) {
                when {
                    task.isCompleted -> {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.emeraldAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.bgTop,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    task.isRecurring -> {
                        Icon(
                            imageVector = Icons.Rounded.Autorenew,
                            contentDescription = null,
                            tint = colors.purpleAccent,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    else -> {
                        Icon(
                            imageVector = Icons.Rounded.EventNote,
                            contentDescription = null,
                            tint = colors.amberAccent.copy(alpha = 0.85f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}
