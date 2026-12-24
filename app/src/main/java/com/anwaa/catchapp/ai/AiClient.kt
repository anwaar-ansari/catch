package com.anwaa.catchapp.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class AiClient(
    private val http: OkHttpClient = defaultClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun transcribe(
        config: AiConfig,
        file: File,
        mimeType: String,
        displayName: String,
    ): String = withContext(Dispatchers.IO) {
        if (!config.isUsable) throw AiException("Add an assistant key in Settings first.")
        if (config.transcriptionModel.isBlank()) throw AiException("Add a transcription model in Settings first.")
        if (!file.exists()) throw AiException("That voice note's audio file is missing.")
        val mediaType = (mimeType.takeIf { it.isNotBlank() } ?: "audio/mpeg").toMediaTypeOrNull()
            ?: "application/octet-stream".toMediaTypeOrNull()
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", config.transcriptionModel)
            .addFormDataPart("response_format", "json")
            .addFormDataPart("file", displayName.ifBlank { "voice-note.m4a" }, file.asRequestBody(mediaType))
            .build()
        val request = Request.Builder()
            .url(endpoint(config, "/audio/transcriptions"))
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(multipart)
            .build()
        val raw = execute(request)
        val parsed = runCatching { json.decodeFromString<TranscriptionResponse>(raw) }
            .getOrElse { throw AiException("The transcription provider returned an unexpected reply.") }
        parsed.text.trim().ifBlank { throw AiException("The voice note came back empty. Try again or type the important bit.") }
    }

    suspend fun analyze(
        config: AiConfig,
        text: String,
        transcript: String?,
        source: String,
        photoText: String? = null,
        now: ZonedDateTime = ZonedDateTime.now(),
    ): AiAnalysis = withContext(Dispatchers.IO) {
        if (!config.isUsable) throw AiException("Add an assistant key in Settings first.")
        val local = now.withZoneSameInstant(ZoneId.systemDefault())
        val date = local.toLocalDate()
        val dayName = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()).format(date)
        val time = local.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))
        val zone = ZoneId.systemDefault().id
        val userPrompt = buildString {
            appendLine("Local date: $date ($dayName)")
            appendLine("Local time: $time")
            appendLine("Timezone: $zone")
            appendLine("Capture source: $source")
            appendLine("Raw capture text:")
            appendLine("<capture>")
            appendLine(text.trim().ifBlank { "(none)" })
            appendLine("</capture>")
            appendLine("Transcript (may be empty):")
            appendLine("<transcript>")
            appendLine(transcript.orEmpty().trim().ifBlank { "(none)" })
            appendLine("</transcript>")
            if (!photoText.isNullOrBlank()) {
                appendLine("Text read from photos (OCR):")
                appendLine("<photo_text>")
                appendLine(photoText.trim())
                appendLine("</photo_text>")
            }
            appendLine()
            appendLine(ANALYZE_SCHEMA)
        }
        val content = completeJson(config, ANALYZE_SYSTEM_PROMPT, userPrompt)
        AiParser.parseAnalysis(content)
    }

    suspend fun breakDown(
        config: AiConfig,
        title: String,
        notes: String,
    ): List<String> = withContext(Dispatchers.IO) {
        if (!config.isUsable) throw AiException("Add an assistant key in Settings first.")
        val userPrompt = buildString {
            appendLine("Task: ${title.trim()}")
            if (notes.isNotBlank()) {
                appendLine("Extra detail: ${notes.trim().take(1200)}")
            }
            appendLine()
            appendLine("Return exactly three tiny steps as JSON: {\"steps\":[\"…\",\"…\",\"…\"]}")
        }
        val content = completeJson(config, STEPS_SYSTEM_PROMPT, userPrompt)
        AiParser.parseSteps(content).ifEmpty { throw AiException("The assistant didn't return any steps. Try again.") }
    }

    private fun completeJson(config: AiConfig, systemPrompt: String, userPrompt: String): String {
        val payload = ChatRequest(
            model = config.chatModel,
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userPrompt),
            ),
        )
        val request = Request.Builder()
            .url(endpoint(config, "/chat/completions"))
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("Content-Type", "application/json")
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val raw = execute(request)
        val response = runCatching { json.decodeFromString<ChatResponse>(raw) }
            .getOrElse { throw AiException("The assistant provider returned an unexpected reply. Check the base URL and model name.") }
        return response.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
            ?: throw AiException("The assistant returned an empty reply. Try again.")
    }

    private fun execute(request: Request): String {
        try {
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw AiException(httpErrorMessage(response.code, raw))
                return raw
            }
        } catch (e: AiException) {
            throw e
        } catch (e: IOException) {
            throw AiException("Couldn't reach the assistant. Check your connection and the base URL in Settings.", e)
        }
    }

    private fun httpErrorMessage(code: Int, raw: String): String {
        val detail = runCatching { json.decodeFromString<ErrorEnvelope>(raw).error?.message }
            .getOrNull()
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(140)
            ?.takeIf { it.isNotBlank() }
        val base = when (code) {
            401, 403 -> "The assistant rejected the API key. Check it in Settings."
            404 -> "The provider couldn't find that endpoint or model. Check the base URL and model names."
            429 -> "The assistant is rate-limiting or out of credits. Try again a little later."
            400 -> "The provider rejected the request. Check the model names and that they support this feature."
            in 500..599 -> "The assistant provider had a problem. Try again in a moment."
            else -> "The assistant request failed ($code)."
        }
        return if (detail != null) "$base ($detail)" else base
    }

    private fun endpoint(config: AiConfig, path: String): String =
        config.baseUrl.trimEnd('/') + path

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaTypeOrNull()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .build()

        private const val ANALYZE_SYSTEM_PROMPT =
            "You are the quiet backstage assistant inside Catch, a personal notes and tasks app. " +
                "Turn messy captures into calm, useful notes. Reply with one JSON object only. " +
                "Never invent facts, dates, or tasks. Be concise and warm. Do not diagnose, coach, or give medical advice. " +
                "The user's own words are the source of truth."

        private val ANALYZE_SCHEMA = """
            Return JSON exactly in this shape:
            {"title":"...","gist":"...","labels":["..."],"tasks":[{"title":"...","due_date":"YYYY-MM-DD" or null,"time":"HH:MM" or null,"remind":true or false,"explicit":true or false,"confidence":0.0}]}

            Rules:
            - title: a short, specific, human title (at most 8 words). Not generic like "Note".
            - gist: one or two short sentences about what matters (at most 30 words), in the user's voice. Add no new facts.
            - labels: up to 3 short lowercase labels.
            - tasks: only actions the user clearly committed to do, explicitly said they need to do, or asked to be reminded about. Do not extract vague ideas or things other people might do. If none, return [].
            - due_date: resolve relative dates ("today", "tomorrow", "Friday", "next week") from the local date and time above. Null if no date is stated or clearly implied.
            - time: 24-hour HH:MM only when a specific time is stated or clearly implied. Otherwise null.
            - remind: true only if the user asked to be reminded or gave a specific time for a time-sensitive task. If remind is true, include due_date and time.
            - explicit: true only when the action is clearly the user's own commitment. confidence is between 0 and 1.
            - Return at most 5 tasks.
        """.trimIndent()

        private const val STEPS_SYSTEM_PROMPT =
            "You help someone start a task by shrinking it. Reply with one JSON object only. " +
                "Never add guilt, pressure, or commentary. Make every step tiny, concrete, and doable in 15 minutes or less."
    }
}

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String? = null,
)

@Serializable
private data class ResponseFormat(
    val type: String = "json_object",
)

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    @SerialName("response_format") val responseFormat: ResponseFormat = ResponseFormat(),
    val temperature: Double = 0.2,
)

@Serializable
private data class ChatResponse(
    val choices: List<ChatChoice> = emptyList(),
)

@Serializable
private data class ChatChoice(
    val message: ChatMessage? = null,
)

@Serializable
private data class TranscriptionResponse(
    val text: String = "",
)

@Serializable
private data class ErrorEnvelope(
    val error: ErrorBody? = null,
)

@Serializable
private data class ErrorBody(
    val message: String? = null,
)
