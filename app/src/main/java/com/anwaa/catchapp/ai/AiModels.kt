package com.anwaa.catchapp.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AiConfig(
    val enabled: Boolean = false,
    val autoProcess: Boolean = true,
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val chatModel: String = DEFAULT_CHAT_MODEL,
    val transcriptionModel: String = DEFAULT_TRANSCRIBE_MODEL,
) {
    val hasKey: Boolean get() = apiKey.isNotBlank()
    val isUsable: Boolean get() = enabled && hasKey && baseUrl.isNotBlank() && chatModel.isNotBlank()
    val canTranscribe: Boolean get() = isUsable && transcriptionModel.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_CHAT_MODEL = "gpt-4o-mini"
        const val DEFAULT_TRANSCRIBE_MODEL = "whisper-1"

        fun normalizeBaseUrl(input: String): String {
            val trimmed = input.trim().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_BASE_URL
            return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }
}

@Serializable
data class AiTaskCandidate(
    val title: String = "",
    @SerialName("due_date") val dueDate: String? = null,
    val time: String? = null,
    val remind: Boolean = false,
    val explicit: Boolean = false,
    val confidence: Double = 0.0,
)

@Serializable
data class AiAnalysis(
    val title: String = "",
    val gist: String = "",
    val labels: List<String> = emptyList(),
    val tasks: List<AiTaskCandidate> = emptyList(),
)

@Serializable
data class AiSteps(val steps: List<String> = emptyList())

object AiParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun extractJsonObject(raw: String): String? {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```JSON").removePrefix("```").trim()
            if (text.endsWith("```")) text = text.removeSuffix("```").trim()
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    fun parseAnalysis(raw: String): AiAnalysis {
        val cleaned = extractJsonObject(raw) ?: throw AiException("The assistant's reply wasn't valid JSON. Try again.")
        val parsed = runCatching { json.decodeFromString<AiAnalysis>(cleaned) }
            .getOrElse { throw AiException("The assistant's reply didn't match the expected shape. Try again.") }
        return clean(parsed)
    }

    fun parseSteps(raw: String): List<String> {
        val cleaned = extractJsonObject(raw) ?: throw AiException("The assistant's reply wasn't valid JSON. Try again.")
        val parsed = runCatching { json.decodeFromString<AiSteps>(cleaned) }
            .getOrElse { throw AiException("The assistant didn't return steps this time. Try again.") }
        return parsed.steps.map { it.trim() }.filter { it.isNotBlank() }.take(3)
    }

    fun clean(analysis: AiAnalysis): AiAnalysis {
        val cleanLabels = analysis.labels
            .map { it.trim().trimStart('#').take(22) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(3)
        val cleanTasks = analysis.tasks
            .map { task ->
                task.copy(
                    title = task.title.trim().take(90),
                    dueDate = task.dueDate?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                    time = task.time?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                    confidence = task.confidence.coerceIn(0.0, 1.0),
                )
            }
            .filter { it.title.isNotBlank() }
            .take(5)
        return analysis.copy(
            title = analysis.title.trim().replace(Regex("\\s+"), " ").take(80),
            gist = analysis.gist.trim().replace(Regex("\\s+"), " ").take(240),
            labels = cleanLabels,
            tasks = cleanTasks,
        )
    }
}

class AiException(
    val userMessage: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause)
