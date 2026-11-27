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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RepeatOption
import com.example.data.local.RoutinePeriod
import com.example.data.local.TaskCategory
import com.example.data.local.TaskLanguage
import com.example.data.local.TaskPriority
import com.example.data.local.UserPreferences
import com.example.domain.model.RoutineManagerState
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.components.RoutinePeriodCard
import com.example.ui.components.RoutineProgressBanner
import com.example.ui.components.WeeklyRepeatSelectionBar
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun RoutinesScreen(
    state: RoutineManagerState,
    use24HourFormat: Boolean,
    userPreferences: UserPreferences,
    onToggleSectionEnabled: (RoutinePeriod, Boolean) -> Unit,
    onUpdateSectionRepeat: (RoutinePeriod, RepeatOption, Set<Int>) -> Unit,
    onToggleRoutineEnabled: (DailyRoutineEntity) -> Unit,
    onToggleRoutineCompletion: (DailyRoutineEntity) -> Unit,
    onMoveRoutine: (DailyRoutineEntity, Boolean) -> Unit,
    onSaveRoutine: (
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
    onDeleteRoutine: (Long) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val todayEpoch = DateTimeHelper.todayEpochDay()
    var isReorderMode by remember { mutableStateOf(false) }
    var selectedRepeatPeriod by remember { mutableStateOf(RoutinePeriod.MORNING) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<DailyRoutineEntity?>(null) }
    var initialEditorPeriod by remember { mutableStateOf(RoutinePeriod.MORNING) }

    val selectedGroup = state.sectionGroups.firstOrNull { it.period == selectedRepeatPeriod }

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

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.routines_screen_title),
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 25.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.routines_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isReorderMode) {
                                    colors.electricBlueBright.copy(alpha = 0.22f)
                                } else {
                                    colors.cardSurfaceElevated
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isReorderMode) colors.cyanSoft else colors.glassBorderLight,
                                shape = CircleShape
                            )
                            .clickable { isReorderMode = !isReorderMode }
                            .testTag("routine_reorder_mode_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isReorderMode) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                            contentDescription = "Reorder routines",
                            tint = if (isReorderMode) colors.cyanSoft else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.profileCircleBg)
                            .border(1.5.dp, colors.electricBlueBright, CircleShape)
                            .clickable(onClick = onProfileClick)
                            .testTag("routines_profile_button"),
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
            }

            Spacer(modifier = Modifier.height(12.dp))

            RoutineProgressBanner(progress = state.progress)

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = state.sectionGroups,
                    key = { it.period.name }
                ) { group ->
                    RoutinePeriodCard(
                        group = group,
                        use24HourFormat = use24HourFormat,
                        todayEpochDay = todayEpoch,
                        isReorderMode = isReorderMode,
                        onToggleSection = { enabled ->
                            onToggleSectionEnabled(group.period, enabled)
                        },
                        onToggleCompletion = onToggleRoutineCompletion,
                        onToggleEnabled = onToggleRoutineEnabled,
                        onMoveUp = { routine -> onMoveRoutine(routine, true) },
                        onMoveDown = { routine -> onMoveRoutine(routine, false) },
                        onEditRoutine = { routine ->
                            editingRoutine = routine
                            initialEditorPeriod = routine.period
                            showEditorSheet = true
                        },
                        onDeleteRoutine = { routine -> onDeleteRoutine(routine.id) },
                        onAddForPeriod = { period ->
                            editingRoutine = null
                            initialEditorPeriod = period
                            showEditorSheet = true
                        }
                    )
                }

                if (selectedGroup != null) {
                    item(key = "weekly_repeat_bar") {
                        WeeklyRepeatSelectionBar(
                            selectedPeriod = selectedRepeatPeriod,
                            section = selectedGroup.section,
                            onSelectPeriod = { selectedRepeatPeriod = it },
                            onToggleDay = { dayConstant ->
                                val currentDays = selectedGroup.section.repeatWeekdays
                                val nextDays = if (dayConstant in currentDays) {
                                    (currentDays - dayConstant).ifEmpty { setOf(dayConstant) }
                                } else {
                                    currentDays + dayConstant
                                }
                                onUpdateSectionRepeat(
                                    selectedRepeatPeriod,
                                    RepeatOption.WEEKLY,
                                    nextDays
                                )
                            }
                        )
                    }
                }

                item(key = "add_routine_cta") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                editingRoutine = null
                                initialEditorPeriod = selectedRepeatPeriod
                                showEditorSheet = true
                            }
                            .testTag("add_routine_button"),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurfaceElevated,
                        border = BorderStroke(1.dp, colors.glassBorderLight)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Add Routine",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        RoutineEditorSheet(
            editingRoutine = editingRoutine,
            initialPeriod = initialEditorPeriod,
            use24HourFormat = use24HourFormat,
            userPreferences = userPreferences,
            onDismiss = { showEditorSheet = false },
            onSave = onSaveRoutine,
            onDelete = onDeleteRoutine
        )
    }
}
