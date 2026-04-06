package com.voznote.app.data.remote.google

import android.content.Context
import android.content.SharedPreferences
import com.voznote.app.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Google OAuth 2.0 tokens for Google Tasks and Drive APIs.
 *
 * Uses the Authorization Code flow:
 * 1. User signs in via Google Sign-In (Credential Manager) → gets a server auth code
 * 2. Auth code is exchanged for access_token + refresh_token
 * 3. Access token is refreshed automatically when expired
 *
 * Required scopes:
 * - https://www.googleapis.com/auth/tasks (Google Tasks)
 * - https://www.googleapis.com/auth/drive.file (Google Drive - app files only)
 */
@Singleton
class GoogleAuthManager @Inject constructor(
    private val prefs: SharedPreferences,
    private val client: OkHttpClient
) {
    companion object {
        private const val TAG = "GoogleAuthManager"
        const val PREF_ACCESS_TOKEN = "google_access_token"
        const val PREF_REFRESH_TOKEN = "google_refresh_token"
        const val PREF_TOKEN_EXPIRY = "google_token_expiry"
        const val PREF_GOOGLE_EMAIL = "google_email"
        const val PREF_CLIENT_ID = "google_client_id"
        const val PREF_CLIENT_SECRET = "google_client_secret"

        private const val TOKEN_URL = "https://oauth2.googleapis.com/token"

        val SCOPES = listOf(
            "https://www.googleapis.com/auth/tasks",
            "https://www.googleapis.com/auth/drive.file"
        )
    }

    private val json = Json { ignoreUnknownKeys = true }

    val isSignedIn: Boolean
        get() = !prefs.getString(PREF_REFRESH_TOKEN, null).isNullOrBlank()

    val userEmail: String?
        get() = prefs.getString(PREF_GOOGLE_EMAIL, null)

    val clientId: String
        get() = prefs.getString(PREF_CLIENT_ID, null) ?: com.voznote.app.BuildConfig.GOOGLE_CLIENT_ID

    val clientSecret: String
        get() = prefs.getString(PREF_CLIENT_SECRET, null) ?: com.voznote.app.BuildConfig.GOOGLE_CLIENT_SECRET

    fun setClientCredentials(clientId: String, clientSecret: String) {
        prefs.edit()
            .putString(PREF_CLIENT_ID, clientId)
            .putString(PREF_CLIENT_SECRET, clientSecret)
            .apply()
    }

    /**
     * Exchange a server auth code for access and refresh tokens.
     * Called after Google Sign-In provides the auth code.
     */
    suspend fun exchangeAuthCode(authCode: String, email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cId = clientId
            val cSecret = clientSecret
            if (cId.isBlank() || cSecret.isBlank()) {
                throw GoogleAuthException("Client ID and Client Secret must be configured first")
            }

            AppLogger.i(TAG, "Exchanging auth code for tokens")

            val body = FormBody.Builder()
                .add("code", authCode)
                .add("client_id", cId)
                .add("client_secret", cSecret)
                .add("grant_type", "authorization_code")
                .build()

            val request = Request.Builder()
                .url(TOKEN_URL)
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                AppLogger.e(TAG, "Token exchange failed", data = mapOf(
                    "code" to response.code,
                    "body" to responseBody.take(300)
                ))
                throw GoogleAuthException("Token exchange failed: ${response.code} - $responseBody")
            }

            val tokenResponse = json.decodeFromString<TokenResponse>(responseBody)

            prefs.edit()
                .putString(PREF_ACCESS_TOKEN, tokenResponse.accessToken)
                .putString(PREF_REFRESH_TOKEN, tokenResponse.refreshToken ?: prefs.getString(PREF_REFRESH_TOKEN, null))
                .putLong(PREF_TOKEN_EXPIRY, System.currentTimeMillis() + (tokenResponse.expiresIn * 1000L))
                .putString(PREF_GOOGLE_EMAIL, email)
                .apply()

            // Also store for Drive compatibility
            prefs.edit().putString("drive_access_token", tokenResponse.accessToken).apply()

            AppLogger.i(TAG, "Tokens stored successfully", mapOf("email" to email))
        }
    }

    /**
     * Get a valid access token, refreshing if needed.
     */
    suspend fun getValidAccessToken(): String? {
        val accessToken = prefs.getString(PREF_ACCESS_TOKEN, null)
        val expiry = prefs.getLong(PREF_TOKEN_EXPIRY, 0L)

        // If token is still valid (with 60s margin), use it
        if (!accessToken.isNullOrBlank() && System.currentTimeMillis() < expiry - 60_000) {
            return accessToken
        }

        // Try to refresh
        return refreshAccessToken()
    }

    private suspend fun refreshAccessToken(): String? = withContext(Dispatchers.IO) {
        val refreshToken = prefs.getString(PREF_REFRESH_TOKEN, null)
        val cId = clientId
        val cSecret = clientSecret

        if (refreshToken.isNullOrBlank() || cId.isBlank() || cSecret.isBlank()) {
            AppLogger.w(TAG, "Cannot refresh: missing credentials")
            return@withContext null
        }

        try {
            AppLogger.d(TAG, "Refreshing access token")

            val body = FormBody.Builder()
                .add("refresh_token", refreshToken)
                .add("client_id", cId)
                .add("client_secret", cSecret)
                .add("grant_type", "refresh_token")
                .build()

            val request = Request.Builder()
                .url(TOKEN_URL)
                .post(body)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                AppLogger.e(TAG, "Token refresh failed", data = mapOf("code" to response.code))
                return@withContext null
            }

            val tokenResponse = json.decodeFromString<TokenResponse>(responseBody)

            prefs.edit()
                .putString(PREF_ACCESS_TOKEN, tokenResponse.accessToken)
                .putLong(PREF_TOKEN_EXPIRY, System.currentTimeMillis() + (tokenResponse.expiresIn * 1000L))
                .apply()

            // Update Drive token too
            prefs.edit().putString("drive_access_token", tokenResponse.accessToken).apply()

            AppLogger.i(TAG, "Token refreshed successfully")
            tokenResponse.accessToken
        } catch (e: Exception) {
            AppLogger.e(TAG, "Token refresh exception", e)
            null
        }
    }

    fun signOut() {
        prefs.edit()
            .remove(PREF_ACCESS_TOKEN)
            .remove(PREF_REFRESH_TOKEN)
            .remove(PREF_TOKEN_EXPIRY)
            .remove(PREF_GOOGLE_EMAIL)
            .remove(PREF_CLIENT_SECRET)
            .remove("drive_access_token")
            .apply()
        AppLogger.i(TAG, "Signed out, all tokens and credentials cleared")
    }
}

@Serializable
data class TokenResponse(
    @kotlinx.serialization.SerialName("access_token")
    val accessToken: String,
    @kotlinx.serialization.SerialName("refresh_token")
    val refreshToken: String? = null,
    @kotlinx.serialization.SerialName("expires_in")
    val expiresIn: Long = 3600,
    @kotlinx.serialization.SerialName("token_type")
    val tokenType: String = "Bearer"
)

class GoogleAuthException(message: String) : Exception(message)
