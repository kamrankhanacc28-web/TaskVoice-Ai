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
        val notesPart = task.notes.trim()
        val cleanTitle = task.title.trim().ifEmpty { "Scheduled Task" }

        return when (task.language) {
            TaskLanguage.ENGLISH -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "Please begin your task now."
                }
                "Your $cleanTitle time has started. $tail"
            }

            TaskLanguage.URDU -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "براہ کرم اپنا کام شروع کریں۔"
                }
                "السلام علیکم! آپ کے $cleanTitle کا وقت ہو گیا ہے۔ $tail"
            }

            TaskLanguage.PASHTO -> {
                val tail = if (notesPart.isNotEmpty()) {
                    notesPart
                } else {
                    "مهرباني وکړئ خپل کار پیل کړئ."
                }
                "سلام! ستاسو د $cleanTitle وخت پیل شو. $tail"
            }
        }
    }
}
