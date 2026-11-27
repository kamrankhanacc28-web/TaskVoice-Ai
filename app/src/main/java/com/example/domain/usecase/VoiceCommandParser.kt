package com.example.domain.usecase

import com.example.data.local.TaskCategory
import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage
import com.example.domain.model.VoiceNavigationTarget
import com.example.domain.model.VoiceScheduleFilter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

sealed interface ParsedVoiceCommand {
    data class AddTask(
        val title: String,
        val hour: Int,
        val minute: Int,
        val hasAlarm: Boolean,
        val category: TaskCategory,
        val scheduledDateEpochDay: Long = DateTimeHelper.todayEpochDay(),
        val language: TaskLanguage = TaskLanguage.ENGLISH,
        val hasExplicitTime: Boolean = true
    ) : ParsedVoiceCommand

    data class CompleteTask(val titleQuery: String) : ParsedVoiceCommand

    data class RescheduleTask(
        val titleQuery: String,
        val requestedEpochDay: Long? = null,
        val requestedHour: Int? = null,
        val requestedMinute: Int? = null
    ) : ParsedVoiceCommand

    data class ShowSchedule(val filter: VoiceScheduleFilter) : ParsedVoiceCommand
    data class ShowTaskStatus(val showCompleted: Boolean) : ParsedVoiceCommand
    data class StartFocusTimer(val durationMinutes: Int, val label: String) : ParsedVoiceCommand
    data object ShowGoals : ParsedVoiceCommand
    data object ShowTodayProgress : ParsedVoiceCommand
    data class Navigate(val target: VoiceNavigationTarget) : ParsedVoiceCommand
    data object OpenAddScreen : ParsedVoiceCommand

    data class InvalidDateTime(val rawText: String, val reason: String) : ParsedVoiceCommand
    data class Ambiguous(
        val rawText: String,
        val reason: String,
        val suggestions: List<String>
    ) : ParsedVoiceCommand

    data class Unrecognized(val rawText: String) : ParsedVoiceCommand
}

object VoiceCommandParser {

    private data class TimeExtraction(
        val hour24: Int,
        val minute: Int,
        val matchedRange: IntRange?,
        val isExplicit: Boolean
    )

    private data class DateExtraction(
        val epochDay: Long,
        val matchedRange: IntRange?,
        val isExplicit: Boolean
    )

    private val timeRegex = Regex(
        pattern = """(?i)\b(?:at\s+|for\s+|by\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?\b"""
    )

    private val urduTimeRegex = Regex(
        pattern = """(?:(صبح|شام|رات|دوپہر|subah|shaam|sham|raat|dopahar)\s+)?(\d{1,2})(?::(\d{2}))?\s*(?:بجے|baje|bjy)(?:\s+(صبح|شام|رات|دوپہر|subah|shaam|sham|raat|dopahar))?""",
        option = RegexOption.IGNORE_CASE
    )

    private val monthNames = mapOf(
        "january" to Calendar.JANUARY, "jan" to Calendar.JANUARY,
        "february" to Calendar.FEBRUARY, "feb" to Calendar.FEBRUARY,
        "march" to Calendar.MARCH, "mar" to Calendar.MARCH,
        "april" to Calendar.APRIL, "apr" to Calendar.APRIL,
        "may" to Calendar.MAY,
        "june" to Calendar.JUNE, "jun" to Calendar.JUNE,
        "july" to Calendar.JULY, "jul" to Calendar.JULY,
        "august" to Calendar.AUGUST, "aug" to Calendar.AUGUST,
        "september" to Calendar.SEPTEMBER, "sep" to Calendar.SEPTEMBER, "sept" to Calendar.SEPTEMBER,
        "october" to Calendar.OCTOBER, "oct" to Calendar.OCTOBER,
        "november" to Calendar.NOVEMBER, "nov" to Calendar.NOVEMBER,
        "december" to Calendar.DECEMBER, "dec" to Calendar.DECEMBER
    )

    private val weekdayNames = mapOf(
        "sunday" to Calendar.SUNDAY, "sun" to Calendar.SUNDAY, "itwar" to Calendar.SUNDAY,
        "monday" to Calendar.MONDAY, "mon" to Calendar.MONDAY, "peer" to Calendar.MONDAY,
        "tuesday" to Calendar.TUESDAY, "tue" to Calendar.TUESDAY, "tues" to Calendar.TUESDAY, "mangal" to Calendar.TUESDAY,
        "wednesday" to Calendar.WEDNESDAY, "wed" to Calendar.WEDNESDAY, "budh" to Calendar.WEDNESDAY,
        "thursday" to Calendar.THURSDAY, "thu" to Calendar.THURSDAY, "thurs" to Calendar.THURSDAY, "jumerat" to Calendar.THURSDAY,
        "friday" to Calendar.FRIDAY, "fri" to Calendar.FRIDAY, "jumma" to Calendar.FRIDAY,
        "saturday" to Calendar.SATURDAY, "sat" to Calendar.SATURDAY, "hafta" to Calendar.SATURDAY
    )

    private val focusDurationRegex = Regex("""(?i)\b(\d{1,3})\s*(?:min|mins|minute|minutes|منٹ)\b""")
    private val inDaysRegex = Regex("""(?i)\bin\s+(\d{1,3})\s+days?\b""")
    private val monthDayRegex = Regex(
        pattern = """(?i)\b(?:on\s+)?(january|jan|february|feb|march|mar|april|apr|may|june|jun|july|jul|august|aug|september|sep|sept|october|oct|november|nov|december|dec)\s+(\d{1,2})\b"""
    )
    private val numericDateRegex = Regex("""(?i)\b(?:on\s+)?(\d{1,2})[/-](\d{1,2})\b""")

    fun parse(
        input: String,
        nowMillis: Long = System.currentTimeMillis(),
        preferredLanguage: TaskLanguage = TaskLanguage.ENGLISH,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ParsedVoiceCommand {
        val raw = input.trim()
        if (raw.isEmpty()) return ParsedVoiceCommand.Unrecognized(raw)

        val lower = raw.lowercase(Locale.getDefault())
        val containsUrduScript = raw.any { it in '\u0600'..'\u06FF' }
        val detectedLanguage = if (containsUrduScript) TaskLanguage.URDU else preferredLanguage

        // 1. Schedule queries (skip if command is rescheduling)
        val hasRescheduleWord = lower.contains("reschedule")
        if (!hasRescheduleWord) {
            when {
                lower.contains("tomorrow's schedule") || lower.contains("tomorrow schedule") ||
                    lower.contains("schedule for tomorrow") || lower.contains("kal ka schedule") ||
                    raw.contains("کل کا شیڈول") ||
                    (lower.contains("tomorrow") && (Regex("""\bschedule\b""").containsMatchIn(lower) || lower.contains("what do i have") || lower.contains("tasks"))) ->
                    return ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.TOMORROW)

                lower.contains("today's schedule") || lower.contains("today schedule") ||
                    lower.contains("schedule for today") || lower.contains("aaj ka schedule") ||
                    raw.contains("آج کا شیڈول") ->
                    return ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.TODAY)

                lower.contains("upcoming tasks") || lower.contains("show upcoming") ||
                    lower.contains("open schedule") || lower.contains("show schedule") ||
                    lower.contains("show my schedule") || lower == "schedule" ||
                    raw.contains("آنے والے کام") || raw.contains("شیڈول دکھائیں") ->
                    return ParsedVoiceCommand.ShowSchedule(VoiceScheduleFilter.UPCOMING)
            }
        }

        // 2. Task status queries
        when {
            lower.contains("pending tasks") || lower.contains("show pending") ||
                lower.contains("incomplete tasks") || lower.contains("what is pending") ||
                lower.contains("remaining tasks") || raw.contains("باقی کام") ->
                return ParsedVoiceCommand.ShowTaskStatus(showCompleted = false)

            lower.contains("completed tasks") || lower.contains("show completed") ||
                lower.contains("finished tasks") || lower.contains("done tasks") ||
                raw.contains("مکمل کام") ->
                return ParsedVoiceCommand.ShowTaskStatus(showCompleted = true)
        }

        // 3. Productivity queries
        when {
            lower.contains("focus timer") || lower.contains("pomodoro") ||
                lower.contains("start timer") || raw.contains("فوکس ٹائمر") -> {
                val minsMatch = focusDurationRegex.find(raw)
                val mins = minsMatch?.groupValues?.get(1)?.toIntOrNull() ?: 25
                if (mins <= 0 || mins > 180) {
                    return ParsedVoiceCommand.InvalidDateTime(
                        rawText = raw,
                        reason = "Focus timer duration must be between 1 and 180 minutes."
                    )
                }
                return ParsedVoiceCommand.StartFocusTimer(
                    durationMinutes = mins,
                    label = "Deep Focus Session"
                )
            }

            lower.contains("my goals") || lower.contains("show goals") ||
                lower.contains("open routine") || lower.contains("show routine") ||
                lower == "routines" || lower == "routine" || lower == "goals" ||
                lower.contains("daily routine") || raw.contains("میرے اہداف") ||
                raw.contains("مقاصد") ->
                return ParsedVoiceCommand.ShowGoals

            lower.contains("today's progress") || lower.contains("today progress") ||
                lower.contains("my progress") || lower.contains("show progress") ||
                lower.contains("analytics") || lower.contains("productivity") ||
                raw.contains("آج کی پیش رفت") || raw.contains("کارکردگی") ->
                return ParsedVoiceCommand.ShowTodayProgress

            lower.contains("open history") || lower.contains("show history") || lower == "history" ->
                return ParsedVoiceCommand.Navigate(VoiceNavigationTarget.HISTORY)

            lower.contains("open settings") || lower.contains("show settings") || lower == "settings" ->
                return ParsedVoiceCommand.Navigate(VoiceNavigationTarget.SETTINGS)
        }

        // 4. Bare creation commands -> ambiguous/prompt for details or open editor
        if (lower in setOf("add task", "new task", "create task", "create a task", "set a reminder", "set reminder")) {
            return ParsedVoiceCommand.OpenAddScreen
        }

        // 5. Rescheduling intent (validate any date/time if provided)
        val isRescheduleIntent = lower.startsWith("reschedule") ||
            lower.startsWith("suggest a new time") ||
            lower.startsWith("suggest new time") ||
            lower.startsWith("move ") ||
            lower.contains("new time for") ||
            lower.contains("change time") ||
            raw.contains("وقت تبدیل")
        if (isRescheduleIntent) {
            val dateResult = extractDate(raw, nowMillis, timeZone)
            if (dateResult.isLeftInvalid != null) {
                return ParsedVoiceCommand.InvalidDateTime(raw, dateResult.isLeftInvalid)
            }
            val timeResult = extractTime(raw, nowMillis, timeZone)
            if (timeResult.invalidReason != null) {
                return ParsedVoiceCommand.InvalidDateTime(raw, timeResult.invalidReason)
            }

            var query = raw
            timeResult.extraction?.matchedRange?.let { range ->
                if (range.first in query.indices && range.last in query.indices) {
                    query = query.removeRange(range).trim()
                }
            }
            dateResult.extraction?.matchedRange?.let { range ->
                // Re-find in remaining string if needed
                extractDate(query, nowMillis, timeZone).extraction?.matchedRange?.let { r2 ->
                    if (r2.first in query.indices && r2.last in query.indices) {
                        query = query.removeRange(r2).trim()
                    }
                }
            }
            query = stripPrefixes(
                query,
                listOf(
                    "suggest a new time for ",
                    "suggest new time for ",
                    "suggest a new time",
                    "suggest new time",
                    "reschedule task ",
                    "reschedule a task",
                    "reschedule ",
                    "move task ",
                    "move ",
                    "change time for ",
                    "change time of "
                )
            )
                .replace(Regex("""(?i)\s+(?:to|for|at|on)$"""), "")
                .trim(',', '.', ' ', '-')

            if (query.lowercase(Locale.getDefault()) in setOf("", "task", "a task", "my task", "selected task")) {
                query = ""
            }

            return ParsedVoiceCommand.RescheduleTask(
                titleQuery = query,
                requestedEpochDay = dateResult.extraction?.takeIf { it.isExplicit }?.epochDay,
                requestedHour = timeResult.extraction?.takeIf { it.isExplicit }?.hour24,
                requestedMinute = timeResult.extraction?.takeIf { it.isExplicit }?.minute
            )
        }

        // 6. Complete task intent
        val completePrefixes = listOf(
            "mark a selected task ",
            "mark selected task ",
            "mark task ",
            "mark ",
            "complete task ",
            "complete ",
            "finish task ",
            "finish ",
            "done "
        )
        for (prefix in completePrefixes) {
            if (lower.startsWith(prefix)) {
                var query = raw.substring(prefix.length)
                    .replace(Regex("(?i)\\s+(?:as\\s+)?(?:done|completed|complete)$"), "")
                    .trim(',', '.', ' ')
                if (query.lowercase(Locale.getDefault()) in setOf("", "a task", "selected task", "task", "a selected task", "one")) {
                    query = ""
                }
                return ParsedVoiceCommand.CompleteTask(query)
            }
        }
        if (lower.contains("mark a task completed") || lower.contains("mark selected task completed") ||
            raw.contains("مکمل کریں")
        ) {
            return ParsedVoiceCommand.CompleteTask("")
        }

        // 7. Task creation / Reminder extraction
        val dateResult = extractDate(raw, nowMillis, timeZone)
        if (dateResult.isLeftInvalid != null) {
            return ParsedVoiceCommand.InvalidDateTime(raw, dateResult.isLeftInvalid)
        }
        val timeResult = extractTime(raw, nowMillis, timeZone)
        if (timeResult.invalidReason != null) {
            return ParsedVoiceCommand.InvalidDateTime(raw, timeResult.invalidReason)
        }

        val hasTaskVerb = listOf(
            "remind", "add", "create", "schedule", "alarm", "remember", "task",
            "یاد", "الارم", "ٹاسک", "کام", "yaad", "alarm"
        ).any { lower.contains(it) }

        val dateExtraction = dateResult.extraction!!
        val timeExtraction = timeResult.extraction!!

        if (!hasTaskVerb && !timeExtraction.isExplicit && !dateExtraction.isExplicit) {
            return ParsedVoiceCommand.Ambiguous(
                rawText = raw,
                reason = "Could not determine whether to create a reminder, check schedule, or update a task.",
                suggestions = listOf(
                    "Remind me tomorrow at 8 AM to study Accounting",
                    "Show today's schedule",
                    "Reschedule Study Accounting to 5 PM"
                )
            )
        }

        var cleaned = raw
        val rangesToRemove = listOfNotNull(timeExtraction.matchedRange, dateExtraction.matchedRange)
            .sortedByDescending { it.first }
        for (range in rangesToRemove) {
            if (range.first >= 0 && range.last < cleaned.length) {
                cleaned = cleaned.removeRange(range).replace(Regex("\\s{2,}"), " ").trim()
            }
        }

        val addPrefixes = listOf(
            "remind me to ",
            "remind me for ",
            "remind me ",
            "set a reminder to ",
            "set a reminder for ",
            "set reminder to ",
            "set reminder for ",
            "set an alarm to ",
            "set an alarm for ",
            "set alarm to ",
            "set alarm for ",
            "add a task to ",
            "add task to ",
            "add task ",
            "create a task to ",
            "create task to ",
            "create task ",
            "new task ",
            "schedule a ",
            "schedule ",
            "remember to "
        )
        var title = stripPrefixes(cleaned, addPrefixes)
        // Also strip a dangling "to " left after removing "tomorrow at 8 AM" from "Remind me tomorrow at 8 AM to study Accounting"
        title = stripPrefixes(title, listOf("to ", "for ", "about "))
        // Strip Urdu trailing reminder particles
        title = title
            .replace(Regex("""\s*(کی یاد دہانی کرائیں|کی یاد دہانی|کا الارم لگائیں|ka alarm lagao|ki yaad dehani)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim(',', '.', ' ', '-', '،', '۔')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        if (title.isEmpty()) {
            return ParsedVoiceCommand.Ambiguous(
                rawText = raw,
                reason = "Please include what the reminder or task is about.",
                suggestions = listOf(
                    "Remind me tomorrow at 8 AM to study Accounting",
                    "Add task Team Sync at 4 PM"
                )
            )
        }

        val category = inferCategory(title)
        val hasAlarm = lower.contains("alarm") || lower.contains("remind") ||
            timeExtraction.isExplicit || dateExtraction.isExplicit || containsUrduScript

        return ParsedVoiceCommand.AddTask(
            title = title,
            hour = timeExtraction.hour24,
            minute = timeExtraction.minute,
            hasAlarm = hasAlarm,
            category = category,
            scheduledDateEpochDay = dateExtraction.epochDay,
            language = detectedLanguage,
            hasExplicitTime = timeExtraction.isExplicit
        )
    }

    fun suggestNextAvailableSlot(
        targetTask: TaskEntity,
        allTasks: List<TaskEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Triple<Long, Int, Int> {
        val today = DateTimeHelper.todayEpochDay(nowMillis, timeZone)
        val (curHour, curMin) = DateTimeHelper.currentHourAndMinute(nowMillis, timeZone)
        val startEpochDay = maxOf(targetTask.scheduledDateEpochDay, today)

        val candidateStartMinutes = if (startEpochDay == today) {
            val roundedNow = ((curHour * 60 + curMin + 45) / 30) * 30
            maxOf(roundedNow, (targetTask.hour * 60 + targetTask.minute + 60) % (24 * 60))
        } else {
            (targetTask.hour * 60 + targetTask.minute + 60) % (24 * 60)
        }

        for (dayOffset in 0..2) {
            val checkEpoch = startEpochDay + dayOffset
            val dayTasks = allTasks.filter {
                it.id != targetTask.id && !it.isCompleted && DateTimeHelper.isTaskActiveOnDate(it, checkEpoch)
            }
            val startMin = if (dayOffset == 0) candidateStartMinutes.coerceIn(7 * 60, 22 * 60) else 9 * 60
            var probe = startMin
            while (probe <= 21 * 60 + 30) {
                val pHour = probe / 60
                val pMin = probe % 60
                val conflicts = dayTasks.any { other ->
                    kotlin.math.abs((other.hour * 60 + other.minute) - probe) < 30
                }
                if (!conflicts) {
                    return Triple(checkEpoch, pHour, pMin)
                }
                probe += 30
            }
        }
        val fallbackHour = ((targetTask.hour + 1) % 24)
        return Triple(startEpochDay, fallbackHour, targetTask.minute)
    }

    private data class DateParseResult(
        val extraction: DateExtraction? = null,
        val isLeftInvalid: String? = null
    )

    private data class TimeParseResult(
        val extraction: TimeExtraction? = null,
        val invalidReason: String? = null
    )

    private fun extractDate(
        raw: String,
        nowMillis: Long,
        timeZone: TimeZone
    ): DateParseResult {
        val today = DateTimeHelper.todayEpochDay(nowMillis, timeZone)
        val lower = raw.lowercase(Locale.getDefault())

        // "day after tomorrow" / "parson"
        Regex("""(?i)\b(?:day after tomorrow|parson)\b""").find(raw)?.let { m ->
            return DateParseResult(DateExtraction(today + 2L, m.range, true))
        }
        if (raw.contains("پرسوں")) {
            val idx = raw.indexOf("پرسوں")
            return DateParseResult(DateExtraction(today + 2L, idx until (idx + "پرسوں".length), true))
        }

        // "tomorrow" / "kal" / "کل"
        Regex("""(?i)\b(?:tomorrow|tmrw|kal)\b""").find(raw)?.let { m ->
            return DateParseResult(DateExtraction(today + 1L, m.range, true))
        }
        if (raw.contains("کل")) {
            val idx = raw.indexOf("کل")
            return DateParseResult(DateExtraction(today + 1L, idx until (idx + "کل".length), true))
        }

        // "today" / "aaj" / "آج"
        Regex("""(?i)\b(?:today|tonight|aaj)\b""").find(raw)?.let { m ->
            return DateParseResult(DateExtraction(today, m.range, true))
        }
        if (raw.contains("آج")) {
            val idx = raw.indexOf("آج")
            return DateParseResult(DateExtraction(today, idx until (idx + "آج".length), true))
        }

        // "in N days"
        inDaysRegex.find(raw)?.let { m ->
            val days = m.groupValues[1].toIntOrNull()
            if (days == null || days < 0 || days > 365) {
                return DateParseResult(isLeftInvalid = "Day offset is out of valid range.")
            }
            return DateParseResult(DateExtraction(today + days, m.range, true))
        }

        // Month Day (e.g. "February 30", "Dec 5")
        monthDayRegex.find(raw)?.let { m ->
            val monthName = m.groupValues[1].lowercase(Locale.getDefault())
            val day = m.groupValues[2].toIntOrNull() ?: -1
            val month = monthNames[monthName] ?: -1
            if (month < 0 || day !in 1..31) {
                return DateParseResult(isLeftInvalid = "Invalid calendar date: \"${m.value}\".")
            }
            val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
            val year = cal.get(Calendar.YEAR)
            val testCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            val validDay = runCatching {
                testCal.timeInMillis
                true
            }.getOrDefault(false)
            if (!validDay) {
                return DateParseResult(isLeftInvalid = "\"${m.value}\" is not a valid calendar date.")
            }
            var targetEpoch = DateTimeHelper.calendarFieldsToEpochDay(year, month, day)
            if (targetEpoch < today) {
                // Next year if date already passed this year
                val nextYearCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    isLenient = false
                    clear()
                    set(Calendar.YEAR, year + 1)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                if (runCatching { nextYearCal.timeInMillis }.isSuccess) {
                    targetEpoch = DateTimeHelper.calendarFieldsToEpochDay(year + 1, month, day)
                }
            }
            return DateParseResult(DateExtraction(targetEpoch, m.range, true))
        }

        // Numeric MM/DD
        numericDateRegex.find(raw)?.let { m ->
            val month = m.groupValues[1].toIntOrNull() ?: -1
            val day = m.groupValues[2].toIntOrNull() ?: -1
            if (month !in 1..12 || day !in 1..31) {
                return DateParseResult(isLeftInvalid = "Invalid date \"${m.value}\". Use valid month and day.")
            }
            val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
            val year = cal.get(Calendar.YEAR)
            val checkCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
            }
            if (runCatching { checkCal.timeInMillis }.isFailure) {
                return DateParseResult(isLeftInvalid = "Invalid date \"${m.value}\".")
            }
            val epoch = DateTimeHelper.calendarFieldsToEpochDay(year, month - 1, day)
            return DateParseResult(DateExtraction(epoch, m.range, true))
        }

        // Weekday ("next Monday", "on Friday")
        val weekdayPattern = Regex(
            """(?i)\b(?:on\s+|next\s+|this\s+)?(sunday|sun|monday|mon|tuesday|tue|tues|wednesday|wed|thursday|thu|thurs|friday|fri|saturday|sat|itwar|peer|mangal|budh|jumerat|jumma|hafta)\b"""
        )
        weekdayPattern.find(raw)?.let { m ->
            val key = m.groupValues[1].lowercase(Locale.getDefault())
            val targetDow = weekdayNames[key]
            if (targetDow != null) {
                val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
                val currentDow = cal.get(Calendar.DAY_OF_WEEK)
                var delta = (targetDow - currentDow + 7) % 7
                if (delta == 0 && lower.contains("next ")) delta = 7
                return DateParseResult(DateExtraction(today + delta, m.range, true))
            }
        }

        return DateParseResult(DateExtraction(today, null, false))
    }

    private fun extractTime(
        raw: String,
        nowMillis: Long,
        timeZone: TimeZone
    ): TimeParseResult {
        val (curHour, curMinute) = DateTimeHelper.currentHourAndMinute(nowMillis, timeZone)
        val defaultMinutes = (curHour * 60 + curMinute + 30) % (24 * 60)

        // Check Urdu / Roman Urdu time first
        urduTimeRegex.find(raw)?.let { match ->
            val periodPrefix = match.groupValues[1].ifBlank { match.groupValues[4] }
                .lowercase(Locale.getDefault())
            val rawHour = match.groupValues[2].toIntOrNull() ?: -1
            val rawMin = match.groupValues[3].toIntOrNull() ?: 0
            if (rawHour !in 0..23 || rawMin !in 0..59) {
                return TimeParseResult(invalidReason = "Invalid time in \"${match.value}\".")
            }
            val hour24 = when {
                periodPrefix in setOf("شام", "رات", "shaam", "sham", "raat") && rawHour in 1..11 -> rawHour + 12
                periodPrefix in setOf("دوپہر", "dopahar") && rawHour in 1..5 -> rawHour + 12
                periodPrefix in setOf("صبح", "subah") && rawHour == 12 -> 0
                else -> rawHour
            }
            return TimeParseResult(TimeExtraction(hour24, rawMin, match.range, true))
        }

        // Standard English / 24h time matches
        val allMatches = timeRegex.findAll(raw).toList()
        val candidate = allMatches.lastOrNull { match ->
            val hasMeridiem = match.groupValues[3].isNotBlank()
            val hasColon = match.groupValues[2].isNotBlank()
            val hasPrefix = match.value.lowercase(Locale.getDefault()).let {
                it.startsWith("at") || it.startsWith("for") || it.startsWith("by")
            }
            hasMeridiem || hasColon || hasPrefix
        }

        if (candidate != null) {
            val rawHour = candidate.groupValues[1].toIntOrNull() ?: -1
            val hasColon = candidate.groupValues[2].isNotBlank()
            val rawMin = if (hasColon) candidate.groupValues[2].toIntOrNull() ?: -1 else 0
            val meridiem = candidate.groupValues[3].lowercase(Locale.getDefault()).replace(".", "")

            if (rawMin !in 0..59) {
                return TimeParseResult(invalidReason = "Invalid minute in \"${candidate.value}\".")
            }
            if (meridiem.isNotEmpty()) {
                if (rawHour !in 1..12) {
                    return TimeParseResult(
                        invalidReason = "Invalid 12-hour time \"${candidate.value}\". Hour must be between 1 and 12 with AM/PM."
                    )
                }
            } else if (rawHour !in 0..23) {
                return TimeParseResult(
                    invalidReason = "Invalid hour in \"${candidate.value}\". Hour must be between 0 and 23."
                )
            }

            val parsedHour = when {
                meridiem == "pm" && rawHour in 1..11 -> rawHour + 12
                meridiem == "am" && rawHour == 12 -> 0
                meridiem.isEmpty() && !hasColon && rawHour in 1..11 && rawHour < curHour && curHour >= 12 -> rawHour + 12
                else -> rawHour
            }
            return TimeParseResult(TimeExtraction(parsedHour, rawMin, candidate.range, true))
        }

        // Named times ("noon", "midnight")
        Regex("""(?i)\b(?:at\s+)?noon\b""").find(raw)?.let { m ->
            return TimeParseResult(TimeExtraction(12, 0, m.range, true))
        }
        Regex("""(?i)\b(?:at\s+)?midnight\b""").find(raw)?.let { m ->
            return TimeParseResult(TimeExtraction(0, 0, m.range, true))
        }

        return TimeParseResult(
            TimeExtraction(
                hour24 = defaultMinutes / 60,
                minute = defaultMinutes % 60,
                matchedRange = null,
                isExplicit = false
            )
        )
    }

    private fun stripPrefixes(text: String, prefixes: List<String>): String {
        var result = text.trim()
        var changed = true
        while (changed) {
            changed = false
            val lower = result.lowercase(Locale.getDefault())
            for (prefix in prefixes) {
                if (lower.startsWith(prefix)) {
                    result = result.substring(prefix.length).trim()
                    changed = true
                    break
                }
            }
        }
        return result
    }

    fun inferCategory(title: String): TaskCategory {
        val lower = title.lowercase(Locale.getDefault())
        return when {
            lower.contains("study") || lower.contains("read") || lower.contains("accounting") ||
                lower.contains("exam") || lower.contains("lecture") || lower.contains("homework") ||
                lower.contains("اکاؤنٹنگ") || lower.contains("پڑھ") -> TaskCategory.STUDY
            lower.contains("code") || lower.contains("flutter") || lower.contains("meeting") ||
                lower.contains("work") || lower.contains("review") || lower.contains("project") ||
                lower.contains("office") || lower.contains("client") || lower.contains("email") -> TaskCategory.WORK
            lower.contains("walk") || lower.contains("gym") || lower.contains("water") ||
                lower.contains("workout") || lower.contains("run") || lower.contains("doctor") ||
                lower.contains("medicine") || lower.contains("exercise") -> TaskCategory.HEALTH
            lower.contains("morning") || lower.contains("routine") || lower.contains("sleep") ||
                lower.contains("wake") || lower.contains("prayer") || lower.contains("namaz") -> TaskCategory.ROUTINE
            else -> TaskCategory.PERSONAL
        }
    }
}
