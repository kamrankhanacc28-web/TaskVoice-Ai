package com.example.data.local

import java.util.Calendar
import java.util.Locale

enum class RepeatOption(val label: String) {
    NEVER("Never"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

enum class TaskLanguage(
    val label: String,
    val localeTag: String,
    val fallbackTags: List<String> = emptyList()
) {
    ENGLISH("English", "en-US", listOf("en-GB", "en")),
    URDU("Urdu", "ur-PK", listOf("ur-IN", "ur")),
    PASHTO("Pashto", "ps-AF", listOf("ps-PK", "ps"));

    fun toLocale(): Locale = Locale.forLanguageTag(localeTag)

    fun candidateLocales(): List<Locale> =
        (listOf(localeTag) + fallbackTags).map { Locale.forLanguageTag(it) }
}

enum class VoiceGenderPreference(val label: String) {
    AUTO("Any / Selected Voice"),
    MALE("Male Voice"),
    FEMALE("Female Voice")
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

object WeekdayHelper {
    // Ordered Sunday .. Saturday matching S M T W T F S in UI and Calendar constants (1..7)
    val orderedDays: List<Pair<Int, String>> = listOf(
        Calendar.SUNDAY to "S",
        Calendar.MONDAY to "M",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "W",
        Calendar.THURSDAY to "T",
        Calendar.FRIDAY to "F",
        Calendar.SATURDAY to "S"
    )

    val defaultWeeklyDays: Set<Int> = setOf(
        Calendar.MONDAY,
        Calendar.WEDNESDAY,
        Calendar.FRIDAY
    )

    val allDays: Set<Int> = setOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY
    )

    // Ordered Monday .. Sunday matching M T W T F S S in Daily Routine Manager
    val mondayFirstDays: List<Pair<Int, String>> = listOf(
        Calendar.MONDAY to "M",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "W",
        Calendar.THURSDAY to "T",
        Calendar.FRIDAY to "F",
        Calendar.SATURDAY to "S",
        Calendar.SUNDAY to "S"
    )
}
