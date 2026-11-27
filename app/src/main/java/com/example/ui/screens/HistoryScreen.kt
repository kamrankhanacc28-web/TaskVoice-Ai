package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TaskEntity
import com.example.domain.model.HistoryTimeFilter
import com.example.domain.model.TaskHistoryAnalytics
import com.example.ui.components.AnalyticsHeroSection
import com.example.ui.components.HistoryFilterSegmentedBar
import com.example.ui.components.HistoryTaskRecordCard
import com.example.ui.components.WeeklyProductivityChartCard
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun HistoryScreen(
    analytics: TaskHistoryAnalytics,
    onSelectFilter: (HistoryTimeFilter) -> Unit,
    onToggleTaskCompletion: (TaskEntity) -> Unit,
    onTaskClick: (TaskEntity) -> Unit,
    onClearCompleted: () -> Unit,
    onNavigateBack: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Box(
        modifier = modifier.fillMaxSize(),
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
                        .testTag("history_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }

                Text(
                    text = stringResource(R.string.task_history_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.profileCircleBg)
                        .border(1.5.dp, colors.electricBlueBright, CircleShape)
                        .clickable(onClick = onProfileClick)
                        .testTag("history_profile_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = stringResource(R.string.cd_profile_button),
                        tint = colors.electricBlueBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 10.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "filter_bar") {
                    HistoryFilterSegmentedBar(
                        selectedFilter = analytics.filter,
                        onSelectFilter = onSelectFilter
                    )
                }

                item(key = "hero_metrics") {
                    AnalyticsHeroSection(analytics = analytics)
                }

                item(key = "weekly_chart") {
                    WeeklyProductivityChartCard(bars = analytics.weeklyBars)
                }

                item(key = "history_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.analytics_recent_history),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (analytics.completedCount > 0) {
                            TextButton(
                                onClick = onClearCompleted,
                                modifier = Modifier.testTag("history_clear_completed_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = colors.roseAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = "Clear Done",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.roseAccent
                                )
                            }
                        }
                    }
                }

                if (analytics.historyItems.isEmpty()) {
                    item(key = "empty_history") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_empty_state"),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.rowSurface,
                            border = BorderStroke(1.dp, colors.glassBorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.history_empty_period_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.history_empty_period_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = analytics.historyItems,
                        key = { "${it.task.id}_${it.evaluationEpochDay}" }
                    ) { item ->
                        HistoryTaskRecordCard(
                            item = item,
                            showDateLabel = analytics.filter != HistoryTimeFilter.TODAY,
                            onToggleCompletion = { onToggleTaskCompletion(item.task) },
                            onTaskClick = { onTaskClick(item.task) }
                        )
                    }
                }
            }
        }
    }
}
