package com.example.domain.usecase

import com.example.data.local.TaskEntity
import com.example.data.local.TaskLanguage

object AlarmMessageFormatter {

    fun samplePhrase(language: TaskLanguage): String {
        return when (language) {
            TaskLanguage.ENGLISH -> "Hello! This is your TaskVoice AI assistant."
            TaskLanguage.URDU -> "السلام علیکم! یہ آپ کا ٹاسک وائس اے آئی اسسٹنٹ ہے۔"
            TaskLanguage.PASHTO -> "سلام! دا ستاسو د ټاسک وائس اې آی مرستیال دی."
        }
    }

    fun buildSpokenAnnouncement(
        task: TaskEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val (hourNow, _) = DateTimeHelper.currentHourAndMinute(nowMillis)
        val greeting = DateTimeHelper.greetingForHour(hourNow)
        val notesPart = task.notes.trim()

        return when (task.language) {
            TaskLanguage.ENGLISH -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "Please begin your scheduled task."
                }
                "$greeting! Your ${task.title} session starts now. $tail"
            }

            TaskLanguage.URDU -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "براہ کرم اپنا مقررہ کام شروع کریں۔"
                }
                "یاد دہانی: ${task.title} کا وقت ہو گیا ہے۔ $tail"
            }

            TaskLanguage.PASHTO -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "مهرباني وکړئ خپل ټاکل شوی کار پیل کړئ."
                }
                "یادونه: د ${task.title} وخت شو. $tail"
            }
        }
    }
}
