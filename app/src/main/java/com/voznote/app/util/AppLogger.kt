package com.voznote.app.util

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Sistema de logging a archivo para VozNote.
 *
 * Formato: JSON Lines (una linea JSON por evento).
 * Cada linea es un objeto JSON con campos estandar compatibles con
 * herramientas de analisis de logs (ELK, Loki, jq, etc.).
 *
 * Ejemplo:
 * {"ts":"2026-04-04T15:30:00.123Z","level":"INFO","tag":"TranscriptionWorker","msg":"Starting transcription","data":{"recordingId":42}}
 */
object AppLogger {

    private const val LOG_FILE_NAME = "voznote_debug.jsonl"
    const val PREF_LOGGING_ENABLED = "logging_enabled"

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private var logFile: File? = null
    private var prefs: SharedPreferences? = null

    fun init(context: Context, sharedPreferences: SharedPreferences) {
        logFile = File(context.filesDir, LOG_FILE_NAME)
        prefs = sharedPreferences
    }

    val isEnabled: Boolean
        get() = prefs?.getBoolean(PREF_LOGGING_ENABLED, false) ?: false

    fun d(tag: String, msg: String, data: Map<String, Any?>? = null) =
        log("DEBUG", tag, msg, data)

    fun i(tag: String, msg: String, data: Map<String, Any?>? = null) =
        log("INFO", tag, msg, data)

    fun w(tag: String, msg: String, data: Map<String, Any?>? = null) =
        log("WARN", tag, msg, data)

    fun e(tag: String, msg: String, error: Throwable? = null, data: Map<String, Any?>? = null) {
        val fullData = buildMap {
            data?.let { putAll(it) }
            error?.let {
                put("error_class", it.javaClass.simpleName)
                put("error_message", it.message ?: "")
                put("stacktrace", it.stackTraceToString().take(500))
            }
        }
        log("ERROR", tag, msg, fullData.ifEmpty { null })
    }

    private fun log(level: String, tag: String, msg: String, data: Map<String, Any?>?) {
        if (!isEnabled) return
        val file = logFile ?: return

        val ts = isoFormat.format(Date())
        val escapedMsg = escapeJson(msg)
        val escapedTag = escapeJson(tag)

        val sb = StringBuilder()
        sb.append("{\"ts\":\"$ts\",\"level\":\"$level\",\"tag\":\"$escapedTag\",\"msg\":\"$escapedMsg\"")

        if (data != null && data.isNotEmpty()) {
            sb.append(",\"data\":{")
            data.entries.forEachIndexed { index, (key, value) ->
                if (index > 0) sb.append(",")
                sb.append("\"${escapeJson(key)}\":")
                when (value) {
                    null -> sb.append("null")
                    is Number -> sb.append(value)
                    is Boolean -> sb.append(value)
                    else -> sb.append("\"${escapeJson(value.toString())}\"")
                }
            }
            sb.append("}")
        }

        sb.append("}")

        try {
            file.appendText(sb.toString() + "\n")
        } catch (_: Exception) {
            // Silently fail - logging should never crash the app
        }
    }

    fun getLogFile(): File? = logFile?.takeIf { it.exists() }

    fun getLogContent(): String {
        return logFile?.takeIf { it.exists() }?.readText() ?: ""
    }

    fun getLogSizeFormatted(): String {
        val size = logFile?.takeIf { it.exists() }?.length() ?: 0L
        return when {
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> "${size / 1024} KB"
            else -> String.format(Locale.US, "%.1f MB", size / (1024.0 * 1024.0))
        }
    }

    fun clearLogs() {
        try {
            logFile?.writeText("")
        } catch (_: Exception) {
        }
    }

    private val sensitivePatterns = listOf(
        Regex("sk-[A-Za-z0-9_-]{20,}"),        // OpenAI keys
        Regex("sk-ant-[A-Za-z0-9_-]{20,}"),     // Anthropic keys
        Regex("ya29\\.[A-Za-z0-9_-]{50,}"),      // Google access tokens
        Regex("1//[A-Za-z0-9_-]{30,}"),           // Google refresh tokens
        Regex("GOCSPX-[A-Za-z0-9_-]{20,}"),      // Google client secrets
        Regex("eyJ[A-Za-z0-9_-]{50,}")            // JWT tokens
    )

    private fun redactSensitive(text: String): String {
        var result = text
        sensitivePatterns.forEach { pattern ->
            result = pattern.replace(result) { match ->
                val value = match.value
                if (value.length > 8) value.take(4) + "***REDACTED***" else "***REDACTED***"
            }
        }
        return result
    }

    private fun escapeJson(text: String): String = redactSensitive(text)
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
}