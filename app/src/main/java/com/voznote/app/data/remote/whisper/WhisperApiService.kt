package com.voznote.app.data.remote.whisper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class WhisperResponse(
    val text: String
)

@Singleton
class WhisperApiService @Inject constructor(
    private val client: OkHttpClient
) {
    companion object {
        private const val WHISPER_URL = "https://api.openai.com/v1/audio/transcriptions"
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Envia un archivo de audio a la API de Whisper y retorna la transcripcion.
     * @param audioFile Archivo .m4a a transcribir
     * @param apiKey OpenAI API key
     * @param language Codigo de idioma (ej: "es" para español)
     * @return Texto transcrito
     */
    suspend fun transcribe(
        audioFile: File,
        apiKey: String,
        language: String = "es"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    audioFile.name,
                    audioFile.asRequestBody("audio/mp4".toMediaType())
                )
                .addFormDataPart("model", "whisper-1")
                .addFormDataPart("language", language)
                .addFormDataPart("response_format", "json")
                .build()

            val request = Request.Builder()
                .url(WHISPER_URL)
                .header("Authorization", "Bearer $apiKey")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                throw WhisperApiException(
                    "Whisper API error ${response.code}: ${response.body?.string()}"
                )
            }

            val body = response.body?.string()
                ?: throw WhisperApiException("Empty response from Whisper API")

            json.decodeFromString<WhisperResponse>(body).text
        }
    }
}

class WhisperApiException(message: String) : Exception(message)
