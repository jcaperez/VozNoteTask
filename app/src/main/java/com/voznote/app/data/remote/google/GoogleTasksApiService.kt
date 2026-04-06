package com.voznote.app.data.remote.google

import com.voznote.app.util.AppLogger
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
data class GoogleTaskList(
    val id: String? = null,
    val title: String? = null
)

@Serializable
data class GoogleTaskListsResponse(
    val items: List<GoogleTaskList> = emptyList()
)

@Serializable
data class GoogleTask(
    val id: String? = null,
    val title: String? = null,
    val notes: String? = null,
    val status: String? = null, // "needsAction" or "completed"
    val due: String? = null     // RFC 3339 date
)

@Serializable
data class GoogleTasksResponse(
    val items: List<GoogleTask> = emptyList()
)

@Serializable
data class GoogleTaskInsert(
    val title: String,
    val notes: String? = null,
    val status: String = "needsAction"
)

@Singleton
class GoogleTasksApiService @Inject constructor(
    private val client: OkHttpClient
) {
    companion object {
        private const val TAG = "GoogleTasksApi"
        private const val BASE_URL = "https://tasks.googleapis.com/tasks/v1"
        private const val VOZNOTE_LIST_NAME = "VozNote"
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    /**
     * Gets or creates the "VozNote" task list.
     * @return task list ID
     */
    suspend fun getOrCreateTaskList(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            AppLogger.d(TAG, "Searching for VozNote task list")

            // List all task lists
            val listRequest = Request.Builder()
                .url("$BASE_URL/users/@me/lists")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            val listResponse = client.newCall(listRequest).execute()
            if (!listResponse.isSuccessful) {
                throw GoogleTasksException("Error listing task lists: ${listResponse.code} - ${listResponse.body?.string()}")
            }

            val listBody = listResponse.body?.string() ?: ""
            val taskLists = json.decodeFromString<GoogleTaskListsResponse>(listBody)

            // Find existing VozNote list
            val existing = taskLists.items.find { it.title == VOZNOTE_LIST_NAME }
            if (existing != null) {
                AppLogger.d(TAG, "Found existing task list", mapOf("id" to existing.id))
                return@runCatching existing.id!!
            }

            // Create new list
            AppLogger.i(TAG, "Creating VozNote task list")
            val createBody = json.encodeToString(GoogleTaskList(title = VOZNOTE_LIST_NAME))
            val createRequest = Request.Builder()
                .url("$BASE_URL/users/@me/lists")
                .header("Authorization", "Bearer $accessToken")
                .post(createBody.toRequestBody("application/json".toMediaType()))
                .build()

            val createResponse = client.newCall(createRequest).execute()
            if (!createResponse.isSuccessful) {
                throw GoogleTasksException("Error creating task list: ${createResponse.code} - ${createResponse.body?.string()}")
            }

            val created = json.decodeFromString<GoogleTaskList>(createResponse.body?.string() ?: "")
            AppLogger.i(TAG, "Task list created", mapOf("id" to created.id))
            created.id!!
        }
    }

    /**
     * Creates a task in the specified task list.
     * @return task ID
     */
    suspend fun createTask(
        taskListId: String,
        title: String,
        notes: String?,
        accessToken: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val taskBody = json.encodeToString(GoogleTaskInsert(
                title = title,
                notes = notes
            ))

            val request = Request.Builder()
                .url("$BASE_URL/lists/$taskListId/tasks")
                .header("Authorization", "Bearer $accessToken")
                .post(taskBody.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                throw GoogleTasksException("Error creating task: ${response.code} - ${response.body?.string()}")
            }

            val created = json.decodeFromString<GoogleTask>(response.body?.string() ?: "")
            AppLogger.d(TAG, "Task created", mapOf("id" to created.id, "title" to title))
            created.id!!
        }
    }
}

class GoogleTasksException(message: String) : Exception(message)
