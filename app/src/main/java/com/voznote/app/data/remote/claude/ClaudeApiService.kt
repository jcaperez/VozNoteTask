package com.voznote.app.data.remote.claude

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ClaudeRequest(
    val model: String = "claude-sonnet-4-20250514",
    @SerialName("max_tokens") val maxTokens: Int = 1024,
    val messages: List<ClaudeMessage>
)

@Serializable
data class ClaudeMessage(
    val role: String,
    val content: String
)

@Serializable
data class ClaudeResponse(
    val content: List<ClaudeContent>
)

@Serializable
data class ClaudeContent(
    val type: String,
    val text: String? = null
)

@Serializable
data class AnalysisResult(
    val summary: String,
    val category: String,
    val tags: List<String>,
    val tasks: List<ExtractedTask>
)

@Serializable
data class ExtractedTask(
    val title: String,
    val description: String? = null,
    val priority: String = "MEDIUM",
    val category: String = "general"
)

@Singleton
class ClaudeApiService @Inject constructor(
    private val client: OkHttpClient
) {
    companion object {
        private const val CLAUDE_URL = "https://api.anthropic.com/v1/messages"
        private const val API_VERSION = "2023-06-01"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /**
     * Analiza una transcripcion y retorna resumen, categoria, tags y tareas extraidas.
     */
    suspend fun analyzeTranscription(
        transcription: String,
        apiKey: String
    ): Result<AnalysisResult> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = buildAnalysisPrompt(transcription)

            val requestBody = json.encodeToString(
                ClaudeRequest(
                    messages = listOf(ClaudeMessage(role = "user", content = prompt))
                )
            )

            val request = Request.Builder()
                .url(CLAUDE_URL)
                .header("x-api-key", apiKey)
                .header("anthropic-version", API_VERSION)
                .header("content-type", "application/json")
                .post(requestBody.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                throw ClaudeApiException(
                    "Claude API error ${response.code}: ${response.body?.string()}"
                )
            }

            val body = response.body?.string()
                ?: throw ClaudeApiException("Empty response from Claude API")

            val claudeResponse = json.decodeFromString<ClaudeResponse>(body)
            val text = claudeResponse.content.firstOrNull { it.type == "text" }?.text
                ?: throw ClaudeApiException("No text content in Claude response")

            // Extraer el JSON de la respuesta (puede estar envuelto en markdown)
            val jsonText = extractJson(text)
            json.decodeFromString<AnalysisResult>(jsonText)
        }
    }

    private fun buildAnalysisPrompt(transcription: String): String = """
Analiza la siguiente transcripcion de una nota de voz y responde UNICAMENTE con un JSON valido (sin markdown, sin explicaciones) con esta estructura exacta:

{
  "summary": "Resumen conciso en 1-2 oraciones",
  "category": "Una de: trabajo, personal, idea, recordatorio, reunion, compras, salud, estudio, otro",
  "tags": ["tag1", "tag2"],
  "tasks": [
    {
      "title": "Titulo de la tarea",
      "description": "Descripcion opcional",
      "priority": "HIGH, MEDIUM o LOW",
      "category": "general, trabajo, personal, etc."
    }
  ]
}

Si no hay tareas identificables, devuelve "tasks" como array vacio.

Transcripcion:
$transcription
""".trimIndent()

    private fun extractJson(text: String): String {
        // Si viene envuelto en ```json ... ```
        val codeBlockRegex = Regex("```(?:json)?\\s*(.+?)\\s*```", RegexOption.DOT_MATCHES_ALL)
        val match = codeBlockRegex.find(text)
        if (match != null) return match.groupValues[1].trim()

        // Si ya es JSON directo
        val trimmed = text.trim()
        if (trimmed.startsWith("{")) return trimmed

        throw ClaudeApiException("Could not extract JSON from Claude response: $text")
    }
}

class ClaudeApiException(message: String) : Exception(message)
