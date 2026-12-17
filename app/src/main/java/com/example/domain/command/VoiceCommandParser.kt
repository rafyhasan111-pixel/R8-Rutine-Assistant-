package com.example.domain.command

import com.example.data.local.entity.RoutineCategory

sealed class VoiceCommandIntent(
    open val rawInput: String,
    open val intentLabelEn: String,
    open val intentLabelBn: String,
    open val previewSummaryEn: String,
    open val previewSummaryBn: String,
    open val requiresConfirmation: Boolean
) {
    data class ReadTodayRoutine(override val rawInput: String) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Read Today's Routine",
        intentLabelBn = "আজকের রুটিন শোনানো",
        previewSummaryEn = "Announce all scheduled routines for today.",
        previewSummaryBn = "আজকের নির্ধারিত সব রুটিন পড়ে শোনানো হবে।",
        requiresConfirmation = false
    )

    data class QueryNextAlarm(override val rawInput: String) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Check Next Alarm",
        intentLabelBn = "পরবর্তী অ্যালার্ম দেখা",
        previewSummaryEn = "Find and announce your next upcoming alarm.",
        previewSummaryBn = "তোমার পরবর্তী অ্যালার্মের সময় জানানো হবে।",
        requiresConfirmation = false
    )

    data class CreateRoutine(
        override val rawInput: String,
        val title: String,
        val hour: Int,
        val minute: Int,
        val category: RoutineCategory
    ) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Create Routine",
        intentLabelBn = "নতুন রুটিন তৈরি",
        previewSummaryEn = "Create '${title}' (${category.displayNameEn}) at ${formatHourMin(hour, minute)}.",
        previewSummaryBn = "${formatHourMin(hour, minute)}-এ '${title}' রুটিন তৈরি করা হবে।",
        requiresConfirmation = true
    )

    data class CompleteTask(
        override val rawInput: String,
        val keyword: String
    ) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Complete Routine Task",
        intentLabelBn = "কাজ সম্পন্ন চিহ্নিত করা",
        previewSummaryEn = "Mark routine matching '$keyword' as completed for today.",
        previewSummaryBn = "'$keyword' সম্পর্কিত আজকের কাজটি সম্পন্ন হিসেবে চিহ্নিত করা হবে।",
        requiresConfirmation = true
    )

    data class SetAlarm(
        override val rawInput: String,
        val title: String,
        val hour: Int,
        val minute: Int
    ) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Set Smart Alarm",
        intentLabelBn = "অ্যালার্ম সেট করা",
        previewSummaryEn = "Schedule alarm '$title' at ${formatHourMin(hour, minute)}.",
        previewSummaryBn = "${formatHourMin(hour, minute)}-এ '$title' অ্যালার্ম সেট করা হবে।",
        requiresConfirmation = true
    )

    data class StartStudyTimer(
        override val rawInput: String,
        val durationMinutes: Int,
        val subjectKeyword: String?
    ) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Start Study Timer",
        intentLabelBn = "স্টাডি টাইমার শুরু",
        previewSummaryEn = "Open Study Planner and start a $durationMinutes-minute focus timer.",
        previewSummaryBn = "$durationMinutes মিনিটের ফোকাস স্টাডি টাইমার শুরু করা হবে।",
        requiresConfirmation = false
    )

    data class CancelNextReminder(override val rawInput: String) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Cancel Next Reminder",
        intentLabelBn = "পরবর্তী রিমাইন্ডার বাতিল",
        previewSummaryEn = "Disable your next upcoming reminder.",
        previewSummaryBn = "তোমার পরবর্তী সক্রিয় রিমাইন্ডারটি বাতিল করা হবে।",
        requiresConfirmation = true
    )

    data class ShowTodayProgress(override val rawInput: String) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Today's Progress",
        intentLabelBn = "আজকের অগ্রগতি",
        previewSummaryEn = "Display and announce today's task completion & productivity.",
        previewSummaryBn = "আজকের কাজের অগ্রগতি ও উৎপাদনশীলতা শোনানো হবে।",
        requiresConfirmation = false
    )

    data class AskAiOrUnrecognized(override val rawInput: String) : VoiceCommandIntent(
        rawInput = rawInput,
        intentLabelEn = "Ask AI / General Query",
        intentLabelBn = "এআই সহকারী প্রশ্ন",
        previewSummaryEn = "Send '$rawInput' to R8 Assistant.",
        previewSummaryBn = "'$rawInput' — R8 এআই সহকারীর কাছে পাঠানো হবে।",
        requiresConfirmation = false
    )
}

private fun formatHourMin(hour: Int, minute: Int): String {
    val period = if (hour < 12) "AM" else "PM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format("%02d:%02d %s", h12, minute, period)
}

object VoiceCommandParser {

    private val bnToAsciiMap = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(bnToAsciiMap[ch] ?: ch)
        }
        return sb.toString()
    }

    fun parse(rawInput: String): VoiceCommandIntent {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return VoiceCommandIntent.AskAiOrUnrecognized("")
        val normalized = normalizeDigits(trimmed)
        val lower = normalized.lowercase()

        // 1. Read today's routine
        if ((lower.contains("routine") && (lower.contains("read") || lower.contains("tell") || lower.contains("today") || lower.contains("what") || lower.contains("show"))) ||
            (trimmed.contains("রুটিন") && (trimmed.contains("বলো") || trimmed.contains("শোনাও") || trimmed.contains("দেখাও") || trimmed.contains("আজকের")) &&
                !trimmed.contains("তৈরি") && !trimmed.contains("যোগ") && !trimmed.contains("create"))
        ) {
            return VoiceCommandIntent.ReadTodayRoutine(trimmed)
        }

        // 2. Query next alarm
        if ((lower.contains("next") && lower.contains("alarm")) ||
            (trimmed.contains("পরবর্তী") && (trimmed.contains("অ্যালার্ম") || trimmed.contains("এলার্ম"))) ||
            (trimmed.contains("অ্যালার্ম") && trimmed.contains("কখন"))
        ) {
            return VoiceCommandIntent.QueryNextAlarm(trimmed)
        }

        // 3. Cancel next reminder
        if ((lower.contains("cancel") || lower.contains("delete") || lower.contains("remove") || trimmed.contains("বাতিল") || trimmed.contains("মুছে")) &&
            (lower.contains("reminder") || trimmed.contains("রিমাইন্ডার"))
        ) {
            return VoiceCommandIntent.CancelNextReminder(trimmed)
        }

        // 4. Show today's progress
        if ((lower.contains("progress") || lower.contains("productivity") || lower.contains("status") ||
                trimmed.contains("অগ্রগতি") || trimmed.contains("প্রগতি") || trimmed.contains("কতটুকু"))
        ) {
            return VoiceCommandIntent.ShowTodayProgress(trimmed)
        }

        // 5. Start study timer
        if ((lower.contains("timer") || lower.contains("pomodoro") || trimmed.contains("টাইমার")) &&
            (lower.contains("study") || lower.contains("minute") || lower.contains("start") || trimmed.contains("শুরু") || trimmed.contains("মিনিট"))
        ) {
            val mins = extractNumber(normalized) ?: 25
            val subject = extractSubjectKeyword(normalized)
            return VoiceCommandIntent.StartStudyTimer(trimmed, mins.coerceIn(5, 180), subject)
        }

        // 6. Complete task
        if (lower.contains("complete") || lower.contains("done") || lower.contains("finish") ||
            trimmed.contains("সম্পন্ন") || trimmed.contains("শেষ") || trimmed.contains("কমপ্লিট")
        ) {
            val keyword = extractSubjectKeyword(normalized) ?: extractTaskKeyword(normalized)
            return VoiceCommandIntent.CompleteTask(trimmed, keyword)
        }

        // 7. Create routine
        if ((lower.contains("routine") || trimmed.contains("রুটিন")) &&
            (lower.contains("create") || lower.contains("add") || lower.contains("make") ||
                trimmed.contains("তৈরি") || trimmed.contains("যোগ") || trimmed.contains("বানাও"))
        ) {
            val (hour, minute) = extractTime(normalized) ?: (20 to 0)
            val title = extractRoutineTitle(normalized)
            val category = inferCategory(title + " " + normalized)
            return VoiceCommandIntent.CreateRoutine(trimmed, title, hour, minute, category)
        }

        // 8. Set alarm
        if (lower.contains("alarm") || trimmed.contains("অ্যালার্ম") || trimmed.contains("এলার্ম")) {
            val (hour, minute) = extractTime(normalized) ?: (6 to 0)
            val title = extractAlarmTitle(normalized)
            return VoiceCommandIntent.SetAlarm(trimmed, title, hour, minute)
        }

        return VoiceCommandIntent.AskAiOrUnrecognized(trimmed)
    }

    private fun extractNumber(text: String): Int? {
        val m = Regex("(\\d{1,3})").find(text)
        return m?.groupValues?.get(1)?.toIntOrNull()
    }

    fun extractTime(text: String): Pair<Int, Int>? {
        val lower = text.lowercase()
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(lower) ?: return null
        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val amPm = match.groupValues[3]

        val isEveningOrNightBn = text.contains("সন্ধ্যা") || text.contains("বিকাল") || text.contains("রাত") || text.contains("দুপুর")
        val isMorningBn = text.contains("সকাল") || text.contains("ভোর")

        when {
            amPm == "pm" && hour in 1..11 -> hour += 12
            amPm == "am" && hour == 12 -> hour = 0
            isEveningOrNightBn && hour in 1..11 -> {
                if (!(text.contains("দুপুর") && hour == 12)) {
                    hour += 12
                }
            }
            isMorningBn && hour == 12 -> hour = 0
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    private fun extractSubjectKeyword(text: String): String? {
        val subjects = listOf(
            "Physics", "Chemistry", "Biology", "Mathematics", "Math", "English", "ICT",
            "General Knowledge", "Bangla", "পড়াশোনা", "ফিজিক্স", "কেমিস্ট্রি", "বায়োলজি", "গণিত", "ইংরেজি"
        )
        return subjects.firstOrNull { text.contains(it, ignoreCase = true) }
    }

    private fun extractTaskKeyword(text: String): String {
        val cleaned = text
            .replace(Regex("(?i)(আজকের|task|complete|করো|mark|done|finish|সম্পন্ন|শেষ)"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Study" }
    }

    private fun extractRoutineTitle(text: String): String {
        val subject = extractSubjectKeyword(text)
        if (subject != null) {
            return if (text.contains("পড়") || text.contains("study", ignoreCase = true)) {
                "$subject Study"
            } else {
                subject
            }
        }
        val cleaned = text
            .replace(Regex("(?i)(সকাল|দুপুর|বিকাল|সন্ধ্যা|রাত|টায়|টা|বাজে|রুটিন|তৈরি|করো|যোগ|create|add|make|routine|for|at|am|pm|\\d{1,2}(:\\d{2})?)"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Daily Focus Session" }
    }

    private fun extractAlarmTitle(text: String): String {
        val cleaned = text
            .replace(Regex("(?i)(set|an|alarm|for|at|am|pm|সকাল|দুপুর|বিকাল|সন্ধ্যা|রাত|টায়|টা|অ্যালার্ম|এলার্ম|দাও|সেট|করো|\\d{1,2}(:\\d{2})?)"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Smart Alarm" }
    }

    private fun inferCategory(text: String): RoutineCategory {
        val lower = text.lowercase()
        return when {
            lower.contains("physics") || lower.contains("chem") || lower.contains("bio") ||
                lower.contains("math") || lower.contains("study") || lower.contains("পড়") -> RoutineCategory.STUDY
            lower.contains("work") || lower.contains("office") || lower.contains("meeting") || lower.contains("কাজ") -> RoutineCategory.WORK
            lower.contains("sleep") || lower.contains("ঘুম") -> RoutineCategory.SLEEP
            lower.contains("eat") || lower.contains("food") || lower.contains("breakfast") || lower.contains("lunch") || lower.contains("dinner") || lower.contains("খাবার") -> RoutineCategory.FOOD
            lower.contains("exercise") || lower.contains("gym") || lower.contains("run") || lower.contains("walk") || lower.contains("ব্যায়াম") -> RoutineCategory.EXERCISE
            lower.contains("prayer") || lower.contains("namaz") || lower.contains("fajr") || lower.contains("নামাজ") -> RoutineCategory.PRAYER
            else -> RoutineCategory.PERSONAL
        }
    }
}
