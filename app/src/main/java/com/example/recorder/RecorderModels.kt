package com.example.recorder

import android.net.Uri
import com.example.model.RecordingBitrate
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class RecorderStatus {
    IDLE,
    PREPARING,
    RECORDING,
    PAUSED,
    STOPPING,
    ERROR,
}

data class RecorderConfig(
    val width: Int,
    val height: Int,
    val densityDpi: Int,
    val fps: RecordingFps,
    val bitrate: RecordingBitrate,
    val captureMicrophone: Boolean,
    val micVolume: Float,
    val micNoiseSuppression: Boolean,
    val micEchoCancellation: Boolean,
    val captureInternalAudio: Boolean,
    val internalAudioVolume: Float,
)

data class RecorderState(
    val status: RecorderStatus = RecorderStatus.IDLE,
    val elapsedSeconds: Long = 0L,
    val maxDurationSeconds: Long = MAX_RECORDING_SECONDS,
    val actualWidth: Int = 0,
    val actualHeight: Int = 0,
    val actualFps: Int = 0,
    val micActive: Boolean = false,
    val noiseSuppressorActive: Boolean = false,
    val echoCancelerActive: Boolean = false,
    val internalAudioActive: Boolean = false,
    val internalAudioNote: String? = null,
    val savedUri: Uri? = null,
    val savedDisplayName: String? = null,
    val errorMessage: String? = null,
) {
    val isActive: Boolean
        get() = status == RecorderStatus.RECORDING || status == RecorderStatus.PAUSED
}

data class SavedRecordingItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
)

class SyncClock {
    private val startTimeUs = AtomicLong(0L)
    private val totalPausedUs = AtomicLong(0L)
    private val pauseStartedUs = AtomicLong(0L)
    private val paused = AtomicBoolean(false)

    fun start() {
        val now = System.nanoTime() / 1000L
        startTimeUs.set(now)
        totalPausedUs.set(0L)
        pauseStartedUs.set(0L)
        paused.set(false)
    }

    fun pause() {
        if (paused.compareAndSet(false, true)) {
            pauseStartedUs.set(System.nanoTime() / 1000L)
        }
    }

    fun resume() {
        if (paused.compareAndSet(true, false)) {
            val now = System.nanoTime() / 1000L
            val delta = (now - pauseStartedUs.get()).coerceAtLeast(0L)
            totalPausedUs.addAndGet(delta)
        }
    }

    fun isPaused(): Boolean = paused.get()

    fun currentTimestampUs(): Long {
        val start = startTimeUs.get()
        if (start == 0L) return 0L
        val now = System.nanoTime() / 1000L
        val extraPause =
            if (paused.get()) (now - pauseStartedUs.get()).coerceAtLeast(0L) else 0L
        return (now - start - totalPausedUs.get() - extraPause).coerceAtLeast(0L)
    }
}

object RecorderMath {
    fun computeVideoDimensions(
        displayWidth: Int,
        displayHeight: Int,
        target: RecordingResolution,
    ): Pair<Int, Int> {
        val safeW = displayWidth.coerceAtLeast(2)
        val safeH = displayHeight.coerceAtLeast(2)
        val isLandscape = safeW >= safeH

        val maxLong = minOf(target.longEdge, maxOf(safeW, safeH))
        val aspect = maxOf(safeW, safeH).toDouble() / minOf(safeW, safeH).toDouble()
        val rawShort = (maxLong / aspect).toInt().coerceAtLeast(240)

        // Align to multiples of 16 (or at minimum 2) for strict H.264 hardware encoder compatibility
        val alignedLong = alignEven16(maxLong)
        val alignedShort = alignEven16(rawShort)

        return if (isLandscape) {
            alignedLong to alignedShort
        } else {
            alignedShort to alignedLong
        }
    }

    private fun alignEven16(value: Int): Int {
        val rounded = ((value + 8) / 16) * 16
        return rounded.coerceAtLeast(16)
    }

    fun formatDuration(seconds: Long): String {
        val clamped = seconds.coerceAtLeast(0L)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return String.format("%02d:%02d", mins, secs)
    }
}

const val MAX_RECORDING_SECONDS: Long = 30L * 60L
