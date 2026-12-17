package com.example.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.RoutineCategory
import com.example.data.local.entity.RoutineEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.domain.time.DateTimeHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ProposedRoutineItem(
    val title: String,
    val category: RoutineCategory,
    val startMinutes: Int,
    val endMinutes: Int,
    val notes: String
)

data class AiScheduleProposal(
    val rationale: String,
    val items: List<ProposedRoutineItem>
)

class GeminiAssistantRepository(private val context: Context) {

    private val systemPrompt = content {
        text(
            "You are R8 Daily Assistant (developed by RAFI HASAN), a helpful, concise bilingual " +
                "(Bengali & English) personal productivity and study planner assistant. " +
                "Always base advice on the user's real saved routines, alarms, study subjects, and completion stats. " +
                "Reply in the user's language (Bengali if asked in Bengali, English if asked in English, or clear bilingual tips). " +
                "Never claim you have already modified saved routines or alarms—only propose recommendations for user confirmation."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val scheduleProposalSchema = Schema.obj(
        properties = mapOf(
            "rationale" to Schema.string(description = "Brief explanation of the suggested schedule optimization"),
            "items" to Schema.array(
                description = "List of proposed routine activities",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short activity title"),
                        "category" to Schema.enumeration(
                            values = RoutineCategory.entries.map { it.name },
                            description = "Activity category"
                        ),
                        "startHour" to Schema.integer(description = "Start hour 0..23"),
                        "startMinute" to Schema.integer(description = "Start minute 0..59"),
                        "durationMinutes" to Schema.integer(description = "Duration in minutes 15..240"),
                        "notes" to Schema.string(description = "Short helpful note")
                    )
                )
            )
        )
    )

    private fun createProposalModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scheduleProposalSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryProposalModel by lazy {
        createProposalModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackProposalModel by lazy {
        createProposalModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over to lite model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model transient failure; failing over to lite model", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildUserContextSummary(
        routines: List<RoutineEntity>,
        alarms: List<AlarmEntity>,
        subjects: List<StudySubjectEntity>,
        completedCountToday: Int,
        studyMinutesToday: Int
    ): String {
        val routineText = if (routines.isEmpty()) {
            "No saved routines yet."
        } else {
            routines.joinToString("; ") { r ->
                "${r.title} (${r.category}) ${DateTimeHelper.formatMinutesOfDay(r.startMinutesOfDay, true)}-${DateTimeHelper.formatMinutesOfDay(r.endMinutesOfDay, true)}"
            }
        }
        val alarmText = if (alarms.isEmpty()) {
            "No alarms."
        } else {
            alarms.joinToString("; ") { a ->
                "${a.title} at ${DateTimeHelper.formatTime(a.hour, a.minute, true)} (${if (a.isEnabled) "ON" else "OFF"})"
            }
        }
        val subjectText = subjects.joinToString("; ") { s ->
            "${s.name}: ${s.completedChapters}/${s.totalChapters} chapters, target ${s.targetMinutesPerDay}m/day"
        }
        return """
            [USER REAL DATA SNAPSHOT]
            Date: ${DateTimeHelper.formatEnglishDate()}
            Today's Completed Tasks: $completedCountToday / ${routines.size}
            Today's Study Minutes: $studyMinutesToday
            Routines: $routineText
            Alarms: $alarmText
            Study Subjects: $subjectText
        """.trimIndent()
    }

    suspend fun streamChatReply(
        userPrompt: String,
        contextSnapshot: String,
        history: List<Content>,
        onChunk: (String) -> Unit
    ): String {
        val fullPrompt = "$contextSnapshot\n\nUser request: $userPrompt"
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val sb = StringBuilder()
            chat.sendMessageStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun generateScheduleProposal(
        goalPrompt: String,
        contextSnapshot: String
    ): AiScheduleProposal {
        val fullPrompt = """
            $contextSnapshot
            
            Create a practical daily routine or study schedule proposal for this goal:
            "$goalPrompt"
            Keep items non-overlapping and realistic.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryProposalModel, fallbackProposalModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(jsonStr)
        val rationale = json.optString("rationale", "Suggested schedule based on your current routine.")
        val itemsArr = json.getJSONArray("items")
        val items = mutableListOf<ProposedRoutineItem>()
        for (i in 0 until itemsArr.length()) {
            val o = itemsArr.getJSONObject(i)
            val startHour = o.optInt("startHour", 8).coerceIn(0, 23)
            val startMin = o.optInt("startMinute", 0).coerceIn(0, 59)
            val duration = o.optInt("durationMinutes", 45).coerceIn(15, 240)
            val startTotal = startHour * 60 + startMin
            val endTotal = (startTotal + duration).coerceAtMost(1439)
            val cat = runCatching {
                RoutineCategory.valueOf(o.optString("category", "STUDY"))
            }.getOrDefault(RoutineCategory.STUDY)

            items.add(
                ProposedRoutineItem(
                    title = o.optString("title", "Focus Block"),
                    category = cat,
                    startMinutes = startTotal,
                    endMinutes = endTotal,
                    notes = o.optString("notes", "")
                )
            )
        }
        return AiScheduleProposal(rationale, items)
    }
}
