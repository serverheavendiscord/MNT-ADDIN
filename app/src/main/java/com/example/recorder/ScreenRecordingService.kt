package com.example.recorder

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.InfinitySettings
import com.example.model.RecordingBitrate
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RecorderController {
    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    @Volatile private var activeEngine: ScreenRecorderEngine? = null

    internal fun attachEngine(engine: ScreenRecorderEngine?) {
        activeEngine = engine
    }

    internal fun updateState(newState: RecorderState) {
        _state.value = newState
    }

    fun updateLiveVolumes(micVolume: Float, internalVolume: Float) {
        activeEngine?.updateVolumes(micVolume, internalVolume)
    }

    fun clearError() {
        if (_state.value.status == RecorderStatus.ERROR) {
            _state.value = RecorderState()
        }
    }
}

class ScreenRecordingService : Service() {

    private var recorderEngine: ScreenRecorderEngine? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> recorderEngine?.pause()
            ACTION_RESUME -> recorderEngine?.resume()
            ACTION_STOP -> {
                recorderEngine?.stop()
            }
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (recorderEngine != null) return

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        @Suppress("DEPRECATION")
        val projectionData: Intent? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }

        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            RecorderController.updateState(
                RecorderState(
                    status = RecorderStatus.ERROR,
                    errorMessage = "Screen recording permission was cancelled.",
                )
            )
            stopSelf()
            return
        }

        val captureMic = intent.getBooleanExtra(EXTRA_CAPTURE_MIC, true)
        val hasMicPerm =
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        val useMic = captureMic && hasMicPerm

        ensureChannel()
        val notification = buildNotification(RecorderState(status = RecorderStatus.PREPARING))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsTypes =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && useMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                }
            startForeground(NOTIFICATION_ID, notification, fgsTypes)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mediaProjection = projectionManager.getMediaProjection(resultCode, projectionData)
        if (mediaProjection == null) {
            RecorderController.updateState(
                RecorderState(
                    status = RecorderStatus.ERROR,
                    errorMessage = "Unable to obtain MediaProjection session.",
                )
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val width = intent.getIntExtra(EXTRA_WIDTH, 1920)
        val height = intent.getIntExtra(EXTRA_HEIGHT, 1080)
        val density = intent.getIntExtra(EXTRA_DENSITY_DPI, 320)
        val fps =
            RecordingFps.entries.firstOrNull {
                it.name == intent.getStringExtra(EXTRA_FPS_NAME)
            } ?: RecordingFps.FPS_60
        val bitrate =
            RecordingBitrate.entries.firstOrNull {
                it.name == intent.getStringExtra(EXTRA_BITRATE_NAME)
            } ?: RecordingBitrate.MBPS_14

        val config =
            RecorderConfig(
                width = width,
                height = height,
                densityDpi = density,
                fps = fps,
                bitrate = bitrate,
                captureMicrophone = useMic,
                micVolume = intent.getFloatExtra(EXTRA_MIC_VOLUME, 1.0f),
                micNoiseSuppression = intent.getBooleanExtra(EXTRA_MIC_NS, true),
                micEchoCancellation = intent.getBooleanExtra(EXTRA_MIC_AEC, true),
                captureInternalAudio =
                    intent.getBooleanExtra(EXTRA_CAPTURE_INTERNAL, true) && hasMicPerm,
                internalAudioVolume = intent.getFloatExtra(EXTRA_INTERNAL_VOLUME, 1.0f),
            )

        val engine =
            ScreenRecorderEngine(
                context = applicationContext,
                mediaProjection = mediaProjection,
                config = config,
                onStateUpdate = { state ->
                    RecorderController.updateState(state)
                    if (state.isActive) {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm?.notify(NOTIFICATION_ID, buildNotification(state))
                    }
                },
                onFinished = {
                    RecorderController.attachEngine(null)
                    recorderEngine = null
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                },
            )
        recorderEngine = engine
        RecorderController.attachEngine(engine)
        engine.start()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = getString(R.string.notification_channel_rec_id)
            val name = getString(R.string.notification_channel_rec_name)
            val desc = getString(R.string.notification_channel_rec_desc)
            val channel =
                NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_LOW).apply {
                    description = desc
                }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(state: RecorderState): Notification {
        val channelId = getString(R.string.notification_channel_rec_id)
        val openAppIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val toggleActionIntent =
            PendingIntent.getService(
                this,
                1,
                Intent(this, ScreenRecordingService::class.java).apply {
                    action =
                        if (state.status == RecorderStatus.PAUSED) ACTION_RESUME
                        else ACTION_PAUSE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val stopIntent =
            PendingIntent.getService(
                this,
                2,
                Intent(this, ScreenRecordingService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val timerText =
            "${RecorderMath.formatDuration(state.elapsedSeconds)} / ${RecorderMath.formatDuration(state.maxDurationSeconds)}"
        val title =
            if (state.status == RecorderStatus.PAUSED) "Recording Paused • $timerText"
            else "Recording GeForce NOW • $timerText"

        val builder =
            NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.mipmap.ic_launcher_round)
                .setContentTitle(title)
                .setContentText("Saving to Movies/GeForce Infinity")
                .setContentIntent(openAppIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)

        if (state.isActive) {
            builder.addAction(
                0,
                if (state.status == RecorderStatus.PAUSED) "Resume" else "Pause",
                toggleActionIntent,
            )
            builder.addAction(0, "Stop", stopIntent)
        }
        return builder.build()
    }

    override fun onDestroy() {
        recorderEngine?.stop()
        RecorderController.attachEngine(null)
        recorderEngine = null
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001

        const val ACTION_START = "com.example.recorder.ACTION_START"
        const val ACTION_PAUSE = "com.example.recorder.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.recorder.ACTION_RESUME"
        const val ACTION_STOP = "com.example.recorder.ACTION_STOP"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_WIDTH = "extra_width"
        private const val EXTRA_HEIGHT = "extra_height"
        private const val EXTRA_DENSITY_DPI = "extra_density_dpi"
        private const val EXTRA_FPS_NAME = "extra_fps_name"
        private const val EXTRA_BITRATE_NAME = "extra_bitrate_name"
        private const val EXTRA_CAPTURE_MIC = "extra_capture_mic"
        private const val EXTRA_MIC_VOLUME = "extra_mic_volume"
        private const val EXTRA_MIC_NS = "extra_mic_ns"
        private const val EXTRA_MIC_AEC = "extra_mic_aec"
        private const val EXTRA_CAPTURE_INTERNAL = "extra_capture_internal"
        private const val EXTRA_INTERNAL_VOLUME = "extra_internal_volume"

        fun startRecording(
            context: Context,
            resultCode: Int,
            resultData: Intent,
            displayWidth: Int,
            displayHeight: Int,
            densityDpi: Int,
            settings: InfinitySettings,
        ) {
            val (targetW, targetH) =
                RecorderMath.computeVideoDimensions(
                    displayWidth = displayWidth,
                    displayHeight = displayHeight,
                    target = settings.recordingResolution,
                )
            val intent =
                Intent(context, ScreenRecordingService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_RESULT_CODE, resultCode)
                    putExtra(EXTRA_RESULT_DATA, resultData)
                    putExtra(EXTRA_WIDTH, targetW)
                    putExtra(EXTRA_HEIGHT, targetH)
                    putExtra(EXTRA_DENSITY_DPI, densityDpi)
                    putExtra(EXTRA_FPS_NAME, settings.recordingFps.name)
                    putExtra(EXTRA_BITRATE_NAME, settings.recordingBitrate.name)
                    putExtra(EXTRA_CAPTURE_MIC, settings.captureMicrophone)
                    putExtra(EXTRA_MIC_VOLUME, settings.micVolume)
                    putExtra(EXTRA_MIC_NS, settings.micNoiseSuppression)
                    putExtra(EXTRA_MIC_AEC, settings.micEchoCancellation)
                    putExtra(EXTRA_CAPTURE_INTERNAL, settings.captureInternalAudio)
                    putExtra(EXTRA_INTERNAL_VOLUME, settings.internalAudioVolume)
                }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseRecording(context: Context) {
            context.startService(
                Intent(context, ScreenRecordingService::class.java).apply { action = ACTION_PAUSE }
            )
        }

        fun resumeRecording(context: Context) {
            context.startService(
                Intent(context, ScreenRecordingService::class.java).apply { action = ACTION_RESUME }
            )
        }

        fun stopRecording(context: Context) {
            context.startService(
                Intent(context, ScreenRecordingService::class.java).apply { action = ACTION_STOP }
            )
        }
    }
}
