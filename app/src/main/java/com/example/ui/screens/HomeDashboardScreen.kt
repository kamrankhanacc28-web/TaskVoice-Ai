package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.TaskEntity
import com.example.ui.components.DailyProgressCard
import com.example.ui.components.NextAlarmCard
import com.example.ui.components.TaskVoiceHeader
import com.example.ui.components.TodayScheduleSection
import com.example.ui.components.VoiceAssistantSection
import com.example.ui.viewmodel.TaskVoiceUiState

@Composable
fun HomeDashboardScreen(
    uiState: TaskVoiceUiState,
    isVoiceListening: Boolean,
    onProfileClick: () -> Unit,
    onNextAlarmClick: () -> Unit,
    onMicClick: () -> Unit,
    onToggleTaskCompletion: (TaskEntity) -> Unit,
    onTaskClick: (TaskEntity) -> Unit,
    onSeeAllScheduleClick: () -> Unit,
    onAddTaskClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                TaskVoiceHeader(
                    greeting = uiState.greeting,
                    userName = uiState.userName,
                    formattedDate = uiState.formattedDate,
                    onProfileClick = onProfileClick
                )

                NextAlarmCard(
                    nextAlarm = uiState.nextAlarm,
                    onClick = onNextAlarmClick
                )

                VoiceAssistantSection(
                    userName = uiState.userName,
                    isListening = isVoiceListening,
                    onMicClick = onMicClick
                )

                TodayScheduleSection(
                    tasks = uiState.todayTasks,
                    use24HourFormat = uiState.use24HourFormat,
                    onToggleCompletion = onToggleTaskCompletion,
                    onTaskClick = onTaskClick,
                    onSeeAllClick = onSeeAllScheduleClick
                )

                Spacer(modifier = Modifier.height(6.dp))
            }

            DailyProgressCard(
                progress = uiState.dailyProgress,
                onAddTaskClick = onAddTaskClick,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
            )
        }
    }
}
