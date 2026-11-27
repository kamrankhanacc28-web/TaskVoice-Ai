package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.HistoryTimeFilter
import com.example.domain.model.TaskHistoryAnalytics
import com.example.domain.model.TaskHistoryItem
import com.example.domain.model.TaskRecordStatus
import com.example.domain.model.WeeklyProductivityPoint
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun HistoryFilterSegmentedBar(
    selectedFilter: HistoryTimeFilter,
    onSelectFilter: (HistoryTimeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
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
            HistoryTimeFilter.entries.forEach { filter ->
                val isSelected = filter == selectedFilter
                val tag = when (filter) {
                    HistoryTimeFilter.TODAY -> "history_filter_today"
                    HistoryTimeFilter.THIS_WEEK -> "history_filter_week"
                    HistoryTimeFilter.THIS_MONTH -> "history_filter_month"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) {
                                Brush.horizontalGradient(
                                    colors = listOf(colors.electricBlueBright, colors.electricBlue)
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.Transparent)
                                )
                            }
                        )
                        .clickable { onSelectFilter(filter) }
                        .padding(vertical = 10.dp)
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsHeroSection(
    analytics: TaskHistoryAnalytics,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CompletionRingCard(
            percentage = analytics.completionPercentage,
            modifier = Modifier.size(144.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnalyticsMetricCard(
                    value = analytics.totalTasks.toString(),
                    label = stringResource(R.string.analytics_total_tasks),
                    icon = Icons.Rounded.AssignmentTurnedIn,
                    iconTint = colors.electricBlueBright,
                    iconBg = colors.electricBlueBright.copy(alpha = 0.22f),
                    testTag = "analytics_total_count",
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricCard(
                    value = analytics.completedCount.toString(),
                    label = stringResource(R.string.analytics_completed),
                    icon = Icons.Rounded.Check,
                    iconTint = colors.purpleAccent,
                    iconBg = colors.purpleBadgeBg,
                    testTag = "analytics_completed_count",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnalyticsMetricCard(
                    value = analytics.pendingCount.toString(),
                    label = stringResource(R.string.analytics_pending),
                    icon = Icons.Rounded.PieChart,
                    iconTint = colors.amberAccent,
                    iconBg = colors.amberBadgeBg,
                    testTag = "analytics_pending_count",
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricCard(
                    value = analytics.missedCount.toString(),
                    label = stringResource(R.string.analytics_missed),
                    icon = Icons.Rounded.PieChart,
                    iconTint = colors.roseAccent,
                    iconBg = colors.roseBadgeBg,
                    testTag = "analytics_missed_count",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompletionRingCard(
    percentage: Int,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val animatedProgress by animateFloatAsState(
        targetValue = (percentage / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "analytics_completion_ring"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
        ) {
            val strokePx = 11.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val center = Offset(size.width / 2f, size.height / 2f)

            // Ambient radial glow inside ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.violetAmbient.copy(alpha = 0.28f),
                        colors.electricBlue.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = center
            )

            // Inner glass border
            drawCircle(
                color = colors.glassBorderLight,
                radius = (size.minDimension - strokePx * 2.2f) / 2f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Track ring
            drawArc(
                color = colors.progressTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active percentage arc
            if (animatedProgress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            colors.cyanGlow,
                            colors.electricBlueBright,
                            colors.violetAmbient,
                            colors.purpleAccent,
                            colors.cyanGlow
                        ),
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Text(
            text = "$percentage%",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 30.sp,
                fontFeatureSettings = "tnum"
            ),
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .offset(y = (-4).dp)
                .testTag("analytics_completion_percentage")
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 2.dp),
            shape = RoundedCornerShape(50),
            color = colors.cardSurfaceElevated,
            border = BorderStroke(1.dp, colors.glassBorderLight)
        ) {
            Text(
                text = stringResource(R.string.analytics_completed),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AnalyticsMetricCard(
    value: String,
    label: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.glassBorderLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.testTag(testTag)
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WeeklyProductivityChartCard(
    bars: List<WeeklyProductivityPoint>,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val maxCompleted = (bars.maxOfOrNull { it.completedCount } ?: 0).coerceAtLeast(1)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.analytics_weekly_productivity),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Rotated Y-axis label
            Text(
                text = stringResource(R.string.analytics_tasks_completed_axis),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.textSecondary,
                maxLines = 1,
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        layout(placeable.height, placeable.width) {
                            placeable.place(
                                x = -(placeable.width - placeable.height) / 2,
                                y = (placeable.width - placeable.height) / 2
                            )
                        }
                    }
                    .graphicsLayer { rotationZ = -90f }
                    .padding(bottom = 14.dp)
            )

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .drawBehind {
                            // Subtle horizontal grid lines
                            val lineCount = 4
                            for (i in 0..lineCount) {
                                val y = size.height * (i / lineCount.toFloat())
                                drawLine(
                                    color = colors.glassBorderSubtle,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                        .padding(horizontal = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        bars.forEach { bar ->
                            val rawFraction = if (bar.completedCount == 0) {
                                0f
                            } else {
                                (bar.completedCount.toFloat() / maxCompleted.toFloat()).coerceIn(0.18f, 1f)
                            }
                            val animatedFraction by animateFloatAsState(
                                targetValue = rawFraction,
                                animationSpec = tween(durationMillis = 500),
                                label = "bar_${bar.epochDay}"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (bar.completedCount > 0) {
                                    Text(
                                        text = bar.completedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (bar.isToday) colors.cyanSoft else colors.textSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .weight(1f, fill = true),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (bar.completedCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(animatedFraction)
                                                .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                                .background(
                                                    if (bar.isToday) {
                                                        Brush.verticalGradient(
                                                            colors = listOf(colors.cyanGlow, colors.electricBlueBright)
                                                        )
                                                    } else {
                                                        Brush.verticalGradient(
                                                            colors = listOf(colors.purpleAccent, colors.violetAmbient)
                                                        )
                                                    }
                                                )
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                .background(colors.progressTrack)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bars.forEach { bar ->
                        Text(
                            text = bar.dayShortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = if (bar.isToday) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryTaskRecordCard(
    item: TaskHistoryItem,
    showDateLabel: Boolean,
    onToggleCompletion: () -> Unit,
    onTaskClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val shape = RoundedCornerShape(16.dp)

    val borderColor = when (item.status) {
        TaskRecordStatus.COMPLETED -> colors.electricBlueBright.copy(alpha = 0.70f)
        TaskRecordStatus.MISSED -> colors.roseAccent.copy(alpha = 0.72f)
        TaskRecordStatus.PENDING -> colors.amberAccent.copy(alpha = 0.65f)
    }

    val containerColor = when (item.status) {
        TaskRecordStatus.COMPLETED -> colors.cardSurface
        TaskRecordStatus.MISSED -> colors.roseAccent.copy(alpha = 0.10f)
        TaskRecordStatus.PENDING -> colors.amberAccent.copy(alpha = 0.07f)
    }

    val statusTint = when (item.status) {
        TaskRecordStatus.COMPLETED -> colors.emeraldAccent
        TaskRecordStatus.MISSED -> colors.roseAccent
        TaskRecordStatus.PENDING -> colors.amberAccent
    }

    val badgeBg = when (item.status) {
        TaskRecordStatus.COMPLETED -> colors.emeraldBadgeBg
        TaskRecordStatus.MISSED -> colors.roseBadgeBg
        TaskRecordStatus.PENDING -> colors.amberBadgeBg
    }

    val statusIcon = when (item.status) {
        TaskRecordStatus.COMPLETED -> Icons.Rounded.Check
        TaskRecordStatus.MISSED -> Icons.Rounded.Warning
        TaskRecordStatus.PENDING -> Icons.Rounded.Schedule
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardSurface)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onTaskClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("history_item_card_${item.task.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleCompletion)
                    .testTag("history_item_toggle_${item.task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(1.dp, statusTint.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = "Toggle completion status",
                        tint = statusTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.task.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (showDateLabel) {
                        "${item.status.label} • ${item.dateLabel}"
                    } else {
                        item.status.label
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = statusTint,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = item.scheduledTimeFormatted,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.secondaryStatusText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = when (item.status) {
                        TaskRecordStatus.COMPLETED -> colors.textSecondary
                        TaskRecordStatus.MISSED -> colors.roseAccent
                        TaskRecordStatus.PENDING -> colors.amberAccent
                    },
                    fontWeight = if (item.status == TaskRecordStatus.COMPLETED) {
                        FontWeight.Normal
                    } else {
                        FontWeight.Medium
                    }
                )
            }
        }
    }
}
