package com.voznote.app.data.remote.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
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
data class DriveFileResponse(
    val id: String,
    val name: String? = null
)

@Serializable
data class DriveFileListResponse(
    val files: List<DriveFileResponse> = emptyList()
)

@Serializable
data class DriveFileMetadata(
    val name: String,
    val parents: List<String>? = null,
    val mimeType: String? = null
)

@Singleton
class DriveApiService @Inject constructor(
    private val client: OkHttpClient
) {
    companion object {
        private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
        private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val VOZNOTE_FOLDER_NAME = "VozNote"
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Busca o crea la carpeta "VozNote" en Google Drive.
     * @return ID de la carpeta
     */
    suspend fun getOrCreateFolder(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            // Buscar carpeta existente
            val query = "name='$VOZNOTE_FOLDER_NAME' and mimeType='application/vnd.google-apps.folder' and trashed=false"
            val searchRequest = Request.Builder()
                .url("$DRIVE_FILES_URL?q=$query&fields=files(id,name)")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            val searchResponse = client.newCall(searchRequest).execute()
            if (!searchResponse.isSuccessful) {
                throw DriveApiException("Error buscando carpeta: ${searchResponse.code}")
            }

            val searchBody = searchResponse.body?.string() ?: ""
            val fileList = json.decodeFromString<DriveFileListResponse>(searchBody)

            if (fileList.files.isNotEmpty()) {
                return@runCatching fileList.files.first().id
            }

            // Crear carpeta nueva
            val metadata = json.encodeToString(
                DriveFileMetadata.serializer(),
                DriveFileMetadata(
                    name = VOZNOTE_FOLDER_NAME,
                    mimeType = "application/vnd.google-apps.folder"
                )
            )

            val createRequest = Request.Builder()
                .url("$DRIVE_FILES_URL?fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(metadata.toRequestBody("application/json".toMediaType()))
                .build()

            val createResponse = client.newCall(createRequest).execute()
            if (!createResponse.isSuccessful) {
                throw DriveApiException("Error creando carpeta: ${createResponse.code}")
            }

            val createBody = createResponse.body?.string() ?: ""
            json.decodeFromString<DriveFileResponse>(createBody).id
        }
    }

    /**
     * Sube un archivo de audio a la carpeta VozNote en Google Drive.
     * @return ID del archivo en Drive
     */
    suspend fun uploadFile(
        audioFile: File,
        folderId: String,
        accessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val metadata = json.encodeToString(
                DriveFileMetadata.serializer(),
                DriveFileMetadata(
                    name = audioFile.name,
                    parents = listOf(folderId)
                )
            )

            val requestBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addFormDataPart(
                    "metadata", null,
                    metadata.toRequestBody("application/json; charset=UTF-8".toMediaType())
                )
                .addFormDataPart(
                    "file", audioFile.name,
                    audioFile.asRequestBody("audio/mp4".toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                throw DriveApiException(
                    "Error subiendo archivo: ${response.code} - ${response.body?.string()}"
                )
            }

            val body = response.body?.string() ?: ""
            json.decodeFromString<DriveFileResponse>(body).id
        }
    }
}

class DriveApiException(message: String) : Exception(message)
