package com.voznote.app.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AudioFileUtils {

    private const val RECORDINGS_DIR = "recordings"
    private const val FILE_PREFIX = "note_"
    private const val FILE_EXTENSION = ".m4a"
    private val DATE_FORMAT = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    /** Directorio donde se guardan las grabaciones */
    fun getRecordingsDir(context: Context): File {
        val dir = File(context.filesDir, RECORDINGS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Genera un nuevo archivo con nombre unico basado en timestamp */
    fun createRecordingFile(context: Context): File {
        val timestamp = DATE_FORMAT.format(Date())
        val fileName = "$FILE_PREFIX$timestamp$FILE_EXTENSION"
        return File(getRecordingsDir(context), fileName)
    }

    /** Formatea duracion en milisegundos a "MM:SS" o "HH:MM:SS" */
    fun formatDuration(durationMs: Long): String {
        val totalSeconds = durationMs / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
