package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object ScheduleRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

@Serializable
data class AddTaskRoute(
    val taskId: Long? = null,
    val initialEpochDay: Long? = null
)

@Serializable
data object VoiceSettingsRoute

@Serializable
data object RoutinesRoute

@Serializable
data object VoiceAssistantRoute
