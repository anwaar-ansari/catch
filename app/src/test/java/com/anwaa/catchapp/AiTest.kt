package com.anwaa.catchapp

import com.anwaa.catchapp.ai.AiAnalysis
import com.anwaa.catchapp.ai.AiClient
import com.anwaa.catchapp.ai.AiConfig
import com.anwaa.catchapp.ai.AiException
import com.anwaa.catchapp.ai.AiParser
import com.anwaa.catchapp.ai.AiTaskCandidate
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

class AiTest {

    private fun testConfig(baseUrl: String) = AiConfig(
        enabled = true,
        autoProcess = true,
        baseUrl = baseUrl,
        apiKey = "test-key",
        chatModel = "test-model",
        transcriptionModel = "test-whisper",
    )

    private fun chatEnvelope(content: String): String = buildJsonObject {
        put("choices", buildJsonArray {
            add(buildJsonObject {
                put("message", buildJsonObject {
                    put("role", "assistant")
                    put("content", JsonPrimitive(content))
                })
            })
        })
    }.toString()

    private fun MockWebServer.baseV1(): String = url("/v1").toString().trimEnd('/')

    @Test
    fun parser_acceptsFencedJson_andSanitizes() {
        val raw = """
            ```json
            {"title":"  Call   the dentist  ","gist":"Book the filling.","labels":["#Health","health","Phone","Money","Extra"],"tasks":[{"title":"Call the dentist","due_date":"2026-12-24","time":"09:00","remind":true,"explicit":true,"confidence":1.4},{"title":"  ","explicit":true,"confidence":0.9}]}
            ```
        """.trimIndent()
        val result = AiParser.parseAnalysis(raw)
        assertEquals("Call the dentist", result.title)
        assertEquals(listOf("Health", "Phone", "Money"), result.labels)
        assertEquals(1, result.tasks.size)
        assertEquals(1.0, result.tasks[0].confidence, 0.0001)
    }

    @Test
    fun parser_clean_keepsAtMostFiveTasks() {
        val tasks = (1..8).map { AiTaskCandidate(title = "Task $it", explicit = true, confidence = 0.9) }
        val cleaned = AiParser.clean(AiAnalysis(title = "T", gist = "G", tasks = tasks))
        assertEquals(5, cleaned.tasks.size)
        assertFalse(cleaned.tasks.any { it.title.isBlank() })
    }

    @Test
    fun analyze_sendsJsonModeAndParsesAnalysis() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val content =
                """{"title":"Call the dentist","gist":"Ask about moving the filling to next week.","labels":["health","phone"],"tasks":[{"title":"Call the dentist","due_date":"2026-12-24","time":"09:00","remind":true,"explicit":true,"confidence":0.92}]}"""
            server.enqueue(MockResponse().setResponseCode(200).setBody(chatEnvelope(content)))

            val result = AiClient().analyze(
                config = testConfig(server.baseV1()),
                text = "Remind me tomorrow at 9 to call the dentist",
                transcript = null,
                source = "Catch",
                now = ZonedDateTime.of(2026, 12, 23, 22, 0, 0, 0, ZoneId.of("Asia/Kolkata")),
            )
            assertEquals("Call the dentist", result.title)
            assertEquals("Ask about moving the filling to next week.", result.gist)
            assertEquals(2, result.labels.size)
            assertEquals(1, result.tasks.size)
            assertEquals("2026-12-24", result.tasks[0].dueDate)
            assertEquals("09:00", result.tasks[0].time)
            assertTrue(result.tasks[0].remind)

            val recorded = server.takeRequest()
            assertEquals("/v1/chat/completions", recorded.path)
            assertEquals("Bearer test-key", recorded.getHeader("Authorization"))
            val body = recorded.body.readUtf8()
            assertTrue(body.contains("\"response_format\""))
            assertTrue(body.contains("\"json_object\""))
            assertTrue(body.contains("Remind me tomorrow at 9 to call the dentist"))
            assertTrue(body.contains("test-model"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun breakDown_returnsTinySteps() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    chatEnvelope("""{"steps":["Open the contacts app","Find the dentist's number","Call and ask for the next slot"]}""")
                )
            )
            val steps = AiClient().breakDown(testConfig(server.baseV1()), "Call the dentist", "")
            assertEquals(3, steps.size)
            assertEquals("Open the contacts app", steps.first())
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains("Call the dentist"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun transcribe_postsMultipartAndReturnsText() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"text":" Remind me to call the dentist tomorrow at nine "}"""))
            val file = File.createTempFile("voice", ".m4a").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
                deleteOnExit()
            }
            val text = AiClient().transcribe(testConfig(server.baseV1()), file, "audio/mp4", "voice.m4a")
            assertEquals("Remind me to call the dentist tomorrow at nine", text)
            val recorded = server.takeRequest()
            assertEquals("/v1/audio/transcriptions", recorded.path)
            assertEquals("Bearer test-key", recorded.getHeader("Authorization"))
            val body = recorded.body.readUtf8()
            assertTrue(body.contains("test-whisper"))
            assertTrue(body.contains("voice.m4a"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun analyze_maps401ToFriendlyMessage() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"Incorrect API key provided"}}"""))
            val error = runCatching {
                AiClient().analyze(testConfig(server.baseV1()), "hello", null, "Catch")
            }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error is AiException)
            assertTrue((error as AiException).userMessage.contains("rejected the API key"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun config_normalizesBaseUrl() {
        assertEquals("https://api.openai.com/v1", AiConfig.normalizeBaseUrl("  https://api.openai.com/v1/  "))
        assertEquals("https://example.com/v1", AiConfig.normalizeBaseUrl("example.com/v1/"))
        assertEquals(AiConfig.DEFAULT_BASE_URL, AiConfig.normalizeBaseUrl("   "))
    }
}
