package com.example.domain.model

import com.example.data.local.DailyRoutineEntity
import com.example.data.local.RoutinePeriod
import com.example.data.local.RoutineSectionEntity

data class RoutineProgressSummary(
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val percentage: Int = 0
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

data class RoutineSectionGroup(
    val period: RoutinePeriod,
    val section: RoutineSectionEntity,
    val routines: List<DailyRoutineEntity>,
    val completedCount: Int
)

data class RoutineManagerState(
    val sectionGroups: List<RoutineSectionGroup> = emptyList(),
    val progress: RoutineProgressSummary = RoutineProgressSummary(),
    val isLoading: Boolean = true
)
