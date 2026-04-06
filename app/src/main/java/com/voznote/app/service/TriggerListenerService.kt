package com.voznote.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.voznote.app.R
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.receiver.ScreenStateReceiver
import com.voznote.app.ui.MainActivity
import com.voznote.app.util.AppLogger
import com.voznote.app.util.AudioFileUtils
import com.voznote.app.util.TriplePressDetector
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.voznote.app.worker.TranscriptionWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * Foreground Service principal de VozNote.
 *
 * Responsabilidades:
 * 1. Registrar BroadcastReceiver para SCREEN_OFF/ON (deteccion de triple-press)
 * 2. Iniciar/detener grabacion de audio con MediaRecorder
 * 3. Guardar grabaciones en Room DB
 * 4. Mostrar notificacion persistente con estado actual
 *
 * El servicio se mantiene vivo como Foreground Service con tipo "microphone".
 */
@AndroidEntryPoint
class TriggerListenerService : Service() {

    companion object {
        private const val TAG = "TriggerListenerService"
        const val CHANNEL_ID = "voznote_service"
        const val NOTIFICATION_ID = 1
        const val ACTION_STOP_RECORDING = "com.voznote.app.STOP_RECORDING"
        const val ACTION_START_RECORDING = "com.voznote.app.START_RECORDING"
        const val EXTRA_PARENT_TASK_ID = "extra_parent_task_id"

        private val _isRecordingFlow = MutableStateFlow(false)
        val isRecordingFlow: StateFlow<Boolean> = _isRecordingFlow.asStateFlow()

        private val _recordingStartTimeFlow = MutableStateFlow(0L)
        val recordingStartTimeFlow: StateFlow<Long> = _recordingStartTimeFlow.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, TriggerListenerService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, TriggerListenerService::class.java)
            context.stopService(intent)
        }
    }

    @Inject
    lateinit var recordingDao: RecordingDao

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var screenStateReceiver: ScreenStateReceiver? = null
    private var accessibilityReceiver: BroadcastReceiver? = null
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingStartTime: Long = 0
    private var isRecording = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastLatitude: Double? = null
    private var lastLongitude: Double? = null
    private var currentParentTaskId: Long? = null

    private val triplePressDetector = TriplePressDetector {
        // Callback cuando se detecta triple-press
        if (isRecording) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification(isRecording = false))
        registerScreenReceiver()
        registerAccessibilityReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RECORDING -> if (isRecording) stopRecording()
            ACTION_START_RECORDING -> {
                if (!isRecording) {
                    val parentId = intent.getLongExtra(EXTRA_PARENT_TASK_ID, -1L)
                    currentParentTaskId = if (parentId > 0) parentId else null
                    startRecording()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isRecording) stopRecording()
        unregisterScreenReceiver()
        unregisterAccessibilityReceiver()
        releaseWakeLock()
    }

    // ── Registro del BroadcastReceiver ──────────────────────────────────

    private fun registerScreenReceiver() {
        screenStateReceiver = ScreenStateReceiver(triplePressDetector)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenStateReceiver, filter)
    }

    private fun unregisterScreenReceiver() {
        screenStateReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
                // Ya desregistrado
            }
        }
        screenStateReceiver = null
    }

    private fun registerAccessibilityReceiver() {
        accessibilityReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == VozNoteAccessibilityService.TRIPLE_PRESS_ACTION) {
                    if (isRecording) stopRecording() else startRecording()
                }
            }
        }
        val filter = IntentFilter(VozNoteAccessibilityService.TRIPLE_PRESS_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(accessibilityReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(accessibilityReceiver, filter)
        }
    }

    private fun unregisterAccessibilityReceiver() {
        accessibilityReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
                // Ya desregistrado
            }
        }
        accessibilityReceiver = null
    }

    // ── Grabacion ───────────────────────────────────────────────────────

    private fun startRecording() {
        if (isRecording) return
        AppLogger.i(TAG, "Starting recording")

        try {
            val file = AudioFileUtils.createRecordingFile(this)
            currentRecordingFile = file

            mediaRecorder = (if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recordingStartTime = System.currentTimeMillis()
            isRecording = true
            _isRecordingFlow.value = true
            _recordingStartTimeFlow.value = recordingStartTime

            acquireWakeLock()
            captureLocation()
            vibrateConfirmation(longPattern = false)
            updateNotification(isRecording = true)
            VozNoteTileService.updateTileState(this, true)
            AppLogger.i(TAG, "Recording started", mapOf("file" to file.name))

        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to start recording", e)
            e.printStackTrace()
            cleanupFailedRecording()
        }
    }

    private fun stopRecording() {
        if (!isRecording) return
        AppLogger.i(TAG, "Stopping recording")

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        mediaRecorder = null
        val durationMs = System.currentTimeMillis() - recordingStartTime
        isRecording = false
        _isRecordingFlow.value = false
        _recordingStartTimeFlow.value = 0L

        releaseWakeLock()
        vibrateConfirmation(longPattern = true)
        updateNotification(isRecording = false)
        VozNoteTileService.updateTileState(this, false)

        // Guardar en base de datos y encolar transcripcion
        currentRecordingFile?.let { file ->
            if (file.exists() && file.length() > 0) {
                serviceScope.launch {
                    val entity = RecordingEntity(
                        filePath = file.absolutePath,
                        fileName = file.name,
                        durationMs = durationMs,
                        createdAt = recordingStartTime,
                        fileSizeBytes = file.length(),
                        latitude = lastLatitude,
                        longitude = lastLongitude
                    )
                    val recordingId = recordingDao.insert(entity)
                    AppLogger.i(TAG, "Recording saved", mapOf(
                        "recordingId" to recordingId,
                        "durationMs" to durationMs,
                        "fileSize" to file.length(),
                        "fileName" to file.name
                    ))
                    enqueueTranscription(recordingId)
                }
            }
        }

        currentRecordingFile = null
    }

    private fun enqueueTranscription(recordingId: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val dataBuilder = androidx.work.Data.Builder()
            .putLong(TranscriptionWorker.KEY_RECORDING_ID, recordingId)
        currentParentTaskId?.let {
            dataBuilder.putLong(TranscriptionWorker.KEY_PARENT_TASK_ID, it)
        }

        val request = OneTimeWorkRequestBuilder<TranscriptionWorker>()
            .setInputData(dataBuilder.build())
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30_000L, java.util.concurrent.TimeUnit.MILLISECONDS)
            .addTag("transcription_$recordingId")
            .build()

        WorkManager.getInstance(this).enqueue(request)
        AppLogger.i(TAG, "Transcription worker enqueued", mapOf(
            "recordingId" to recordingId,
            "parentTaskId" to (currentParentTaskId ?: "none")
        ))
        currentParentTaskId = null
    }

    private fun cleanupFailedRecording() {
        mediaRecorder?.release()
        mediaRecorder = null
        currentRecordingFile?.delete()
        currentRecordingFile = null
        isRecording = false
        _isRecordingFlow.value = false
        _recordingStartTimeFlow.value = 0L
        releaseWakeLock()
    }

    // ── Geolocalizacion ───────────────────────────────────────────────

    @Suppress("MissingPermission")
    private fun captureLocation() {
        lastLatitude = null
        lastLongitude = null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            AppLogger.d(TAG, "Location permission not granted, skipping")
            return
        }
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(this)
            fusedClient.lastLocation.addOnSuccessListener { location: Location? ->
                if (location != null) {
                    lastLatitude = location.latitude
                    lastLongitude = location.longitude
                    AppLogger.d(TAG, "Location captured", mapOf(
                        "lat" to location.latitude, "lng" to location.longitude
                    ))
                }
            }
        } catch (e: Exception) {
            AppLogger.w(TAG, "Failed to capture location", data = mapOf("error" to (e.message ?: "")))
        }
    }

    // ── WakeLock ────────────────────────────────────────────────────────

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "VozNote::RecordingWakeLock"
        ).apply {
            acquire(10 * 60 * 1000L) // Max 10 minutos
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
        wakeLock = null
    }

    // ── Vibracion ───────────────────────────────────────────────────────

    private fun vibrateConfirmation(longPattern: Boolean) {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        val effect = if (longPattern) {
            // Patron largo: grabacion detenida (dos vibraciones cortas)
            VibrationEffect.createWaveform(longArrayOf(0, 100, 100, 100), -1)
        } else {
            // Patron corto: grabacion iniciada (una vibracion)
            VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vibrator.vibrate(effect)
    }

    // ── Notificaciones ──────────────────────────────────────────────────

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(isRecording: Boolean): Notification {
        // Intent para abrir la app al tocar la notificacion
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)

        if (isRecording) {
            // Boton para detener grabacion desde la notificacion
            val stopIntent = PendingIntent.getService(
                this, 0,
                Intent(this, TriggerListenerService::class.java).apply {
                    action = ACTION_STOP_RECORDING
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            builder
                .setContentTitle(getString(R.string.notification_recording))
                .setUsesChronometer(true) // Muestra timer en la notificacion
                .setWhen(recordingStartTime)
                .setColor(0xFFE53935.toInt()) // Rojo
                .addAction(
                    R.drawable.ic_stop,
                    getString(R.string.notification_stop_recording),
                    stopIntent
                )
        } else {
            val startIntent = PendingIntent.getService(
                this, 1,
                Intent(this, TriggerListenerService::class.java).apply {
                    action = ACTION_START_RECORDING
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            builder
                .setContentTitle(getString(R.string.notification_listening))
                .setContentText(getString(R.string.notification_tap_to_open))
                .setColor(0xFF43A047.toInt()) // Verde
                .addAction(
                    R.drawable.ic_mic,
                    getString(R.string.notification_start_recording),
                    startIntent
                )
        }

        return builder.build()
    }

    private fun updateNotification(isRecording: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(isRecording))
    }
}
