package com.voznote.app.ui.screen.settings

import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voznote.app.data.remote.google.GoogleAuthManager
import kotlinx.coroutines.launch
import com.voznote.app.util.AppLogger
import com.voznote.app.worker.AnalysisWorker
import com.voznote.app.worker.TranscriptionWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class SettingsState(
    val whisperApiKey: String = "",
    val claudeApiKey: String = "",
    val triggerMethod: TriggerMethod = TriggerMethod.SCREEN_TRIPLE_PRESS,
    val recordingLanguage: String = "es",
    val loggingEnabled: Boolean = false,
    val logSize: String = "0 B",
    val googleSignedIn: Boolean = false,
    val googleEmail: String = "",
    val googleClientId: String = "",
    val googleClientSecret: String = ""
)

enum class TriggerMethod(val label: String) {
    SCREEN_TRIPLE_PRESS("Triple-press botón bloqueo"),
    VOLUME_TRIPLE_PRESS("Triple-press botón volumen"),
    BOTH("Ambos métodos")
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: SharedPreferences,
    val googleAuth: GoogleAuthManager
) : ViewModel() {

    companion object {
        const val PREF_TRIGGER_METHOD = "trigger_method"
        const val PREF_RECORDING_LANGUAGE = "recording_language"
    }

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    private fun loadState(): SettingsState = SettingsState(
        whisperApiKey = prefs.getString(TranscriptionWorker.PREF_WHISPER_API_KEY, "") ?: "",
        claudeApiKey = prefs.getString(AnalysisWorker.PREF_CLAUDE_API_KEY, "") ?: "",
        triggerMethod = TriggerMethod.valueOf(
            prefs.getString(PREF_TRIGGER_METHOD, TriggerMethod.SCREEN_TRIPLE_PRESS.name)
                ?: TriggerMethod.SCREEN_TRIPLE_PRESS.name
        ),
        recordingLanguage = prefs.getString(PREF_RECORDING_LANGUAGE, "es") ?: "es",
        loggingEnabled = prefs.getBoolean(AppLogger.PREF_LOGGING_ENABLED, false),
        logSize = AppLogger.getLogSizeFormatted(),
        googleSignedIn = googleAuth.isSignedIn,
        googleEmail = googleAuth.userEmail ?: "",
        googleClientId = googleAuth.clientId,
        googleClientSecret = googleAuth.clientSecret
    )

    fun setWhisperApiKey(key: String) {
        prefs.edit().putString(TranscriptionWorker.PREF_WHISPER_API_KEY, key).apply()
        _state.update { it.copy(whisperApiKey = key) }
    }

    fun setClaudeApiKey(key: String) {
        prefs.edit().putString(AnalysisWorker.PREF_CLAUDE_API_KEY, key).apply()
        _state.update { it.copy(claudeApiKey = key) }
    }

    fun setTriggerMethod(method: TriggerMethod) {
        prefs.edit().putString(PREF_TRIGGER_METHOD, method.name).apply()
        _state.update { it.copy(triggerMethod = method) }
    }

    fun setRecordingLanguage(language: String) {
        prefs.edit().putString(PREF_RECORDING_LANGUAGE, language).apply()
        _state.update { it.copy(recordingLanguage = language) }
    }

    fun setLoggingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(AppLogger.PREF_LOGGING_ENABLED, enabled).apply()
        _state.update { it.copy(loggingEnabled = enabled) }
        AppLogger.i("Settings", if (enabled) "Logging enabled" else "Logging disabled")
    }

    fun setGoogleClientCredentials(clientId: String, clientSecret: String) {
        googleAuth.setClientCredentials(clientId, clientSecret)
        _state.update { it.copy(googleClientId = clientId, googleClientSecret = clientSecret) }
    }

    fun onGoogleAuthCode(authCode: String, email: String) {
        viewModelScope.launch {
            googleAuth.exchangeAuthCode(authCode, email).fold(
                onSuccess = {
                    _state.update { it.copy(googleSignedIn = true, googleEmail = email) }
                },
                onFailure = { error ->
                    AppLogger.e("Settings", "Google auth failed", error)
                }
            )
        }
    }

    fun signOutGoogle() {
        googleAuth.signOut()
        _state.update { it.copy(googleSignedIn = false, googleEmail = "") }
    }

    fun clearLogs() {
        AppLogger.clearLogs()
        _state.update { it.copy(logSize = AppLogger.getLogSizeFormatted()) }
    }

    fun refreshLogSize() {
        _state.update { it.copy(logSize = AppLogger.getLogSizeFormatted()) }
    }
}
