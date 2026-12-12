package com.example.recorder

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.media.projection.MediaProjection
import android.os.Build
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.tanh

object AudioMixerMath {
    private const val SOFT_KNEE_THRESHOLD = 27500f
    private const val SOFT_KNEE_HEADROOM = 5267f // 32767 - 27500

    fun softLimit(sample: Float): Short {
        val absVal = abs(sample)
        val limited =
            if (absVal <= SOFT_KNEE_THRESHOLD) {
                sample
            } else {
                val sign = if (sample >= 0f) 1f else -1f
                val excess = absVal - SOFT_KNEE_THRESHOLD
                sign * (SOFT_KNEE_THRESHOLD + SOFT_KNEE_HEADROOM * tanh(excess / SOFT_KNEE_HEADROOM))
            }
        return limited.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    /**
     * Mixes mono microphone PCM16 and stereo internal playback PCM16 into stereo PCM16 output
     * with independent gain controls and soft-knee anti-clipping.
     */
    fun mixMicAndInternal(
        micMono: ShortArray?,
        micFrames: Int,
        micGain: Float,
        internalStereo: ShortArray?,
        internalFrames: Int,
        internalGain: Float,
        outStereo: ShortArray,
        frameCount: Int,
    ) {
        for (i in 0 until frameCount) {
            val micSample =
                if (micMono != null && i < micFrames && micGain > 0f) {
                    micMono[i].toFloat() * micGain
                } else {
                    0f
                }
            val intLeft =
                if (internalStereo != null && i < internalFrames && internalGain > 0f) {
                    internalStereo[i * 2].toFloat() * internalGain
                } else {
                    0f
                }
            val intRight =
                if (internalStereo != null && i < internalFrames && internalGain > 0f) {
                    internalStereo[i * 2 + 1].toFloat() * internalGain
                } else {
                    0f
                }

            outStereo[i * 2] = softLimit(intLeft + micSample)
            outStereo[i * 2 + 1] = softLimit(intRight + micSample)
        }
    }
}

data class AudioSetupResult(
    val hasAudioTrack: Boolean,
    val micActive: Boolean,
    val noiseSuppressorActive: Boolean,
    val echoCancelerActive: Boolean,
    val internalAudioActive: Boolean,
    val internalAudioNote: String?,
)

class AudioMixerEngine(
    private val mediaProjection: MediaProjection,
    private val config: RecorderConfig,
    private val syncClock: SyncClock,
    private val onAudioFormatReady: (MediaFormat) -> Unit,
    private val onEncodedAudioSample: (ByteBuffer, MediaCodec.BufferInfo) -> Unit,
    private val onAudioError: (String) -> Unit,
) {
    @Volatile var micVolume: Float = config.micVolume.coerceIn(0f, 2.0f)
    @Volatile var internalVolume: Float = config.internalAudioVolume.coerceIn(0f, 2.0f)

    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var audioCodec: MediaCodec? = null

    private val running = AtomicBoolean(false)
    private var workerThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun prepare(): AudioSetupResult {
        var micActive = false
        var nsActive = false
        var aecActive = false
        var internalActive = false
        var internalNote: String? = null

        val minMonoBuf =
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        val minStereoBuf =
            AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            )

        if (config.captureMicrophone) {
            try {
                val source =
                    if (config.micNoiseSuppression || config.micEchoCancellation) {
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION
                    } else {
                        MediaRecorder.AudioSource.MIC
                    }
                val bufBytes = maxOf(minMonoBuf, FRAME_SAMPLES * 2 * 4)
                val record =
                    AudioRecord(
                        source,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes,
                    )
                if (record.state == AudioRecord.STATE_INITIALIZED) {
                    micRecord = record
                    micActive = true
                    if (config.micNoiseSuppression && NoiseSuppressor.isAvailable()) {
                        noiseSuppressor =
                            NoiseSuppressor.create(record.audioSessionId)?.also {
                                it.enabled = true
                                nsActive = it.enabled
                            }
                    }
                    if (config.micEchoCancellation && AcousticEchoCanceler.isAvailable()) {
                        echoCanceler =
                            AcousticEchoCanceler.create(record.audioSessionId)?.also {
                                it.enabled = true
                                aecActive = it.enabled
                            }
                    }
                } else {
                    record.release()
                }
            } catch (_: Throwable) {
                micActive = false
            }
        }

        if (config.captureInternalAudio) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val playbackConfig =
                        AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                            .addMatchingUsage(AudioAttributes.USAGE_GAME)
                            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                            .build()
                    val audioFormat =
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                            .build()
                    val bufBytes = maxOf(minStereoBuf, FRAME_SAMPLES * 4 * 4)
                    val record =
                        AudioRecord.Builder()
                            .setAudioFormat(audioFormat)
                            .setBufferSizeInBytes(bufBytes)
                            .setAudioPlaybackCaptureConfig(playbackConfig)
                            .build()
                    if (record.state == AudioRecord.STATE_INITIALIZED) {
                        internalRecord = record
                        internalActive = true
                    } else {
                        record.release()
                        internalNote = "Internal audio capture failed to initialize on this device."
                    }
                } catch (_: Throwable) {
                    internalNote = "Internal playback capture unavailable for this session."
                }
            } else {
                internalNote = "Internal game audio requires Android 10 (API 29) or newer."
            }
        }

        val hasAnyAudio = micActive || internalActive
        if (hasAnyAudio) {
            val format =
                MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    SAMPLE_RATE,
                    CHANNEL_COUNT,
                ).apply {
                    setInteger(
                        MediaFormat.KEY_AAC_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AACObjectLC,
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, FRAME_SAMPLES * CHANNEL_COUNT * 2 * 2)
                }
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            audioCodec = codec
        }

        return AudioSetupResult(
            hasAudioTrack = hasAnyAudio,
            micActive = micActive,
            noiseSuppressorActive = nsActive,
            echoCancelerActive = aecActive,
            internalAudioActive = internalActive,
            internalAudioNote = internalNote,
        )
    }

    fun start() {
        val codec = audioCodec ?: return
        if (!running.compareAndSet(false, true)) return

        micRecord?.startRecording()
        internalRecord?.startRecording()

        workerThread =
            Thread(
                {
                    runCaptureLoop(codec)
                },
                "InfinityAudioMixerThread",
            ).apply { start() }
    }

    private fun runCaptureLoop(codec: MediaCodec) {
        val micBuf = if (micRecord != null) ShortArray(FRAME_SAMPLES) else null
        val intBuf = if (internalRecord != null) ShortArray(FRAME_SAMPLES * 2) else null
        val mixedBuf = ShortArray(FRAME_SAMPLES * 2)
        val byteBuf = ByteArray(FRAME_SAMPLES * 4)
        val bufferInfo = MediaCodec.BufferInfo()
        var lastPtsUs = -1L

        try {
            while (running.get()) {
                val micFrames =
                    if (micRecord != null && micBuf != null) {
                        val read = micRecord!!.read(micBuf, 0, FRAME_SAMPLES, AudioRecord.READ_BLOCKING)
                        read.coerceAtLeast(0)
                    } else {
                        0
                    }

                val intFrames =
                    if (internalRecord != null && intBuf != null) {
                        val read =
                            internalRecord!!.read(
                                intBuf,
                                0,
                                FRAME_SAMPLES * 2,
                                AudioRecord.READ_BLOCKING,
                            )
                        (read / 2).coerceAtLeast(0)
                    } else {
                        0
                    }

                if (syncClock.isPaused()) {
                    drainCodecOutput(codec, bufferInfo)
                    continue
                }

                val frames =
                    when {
                        micRecord != null && internalRecord != null ->
                            maxOf(micFrames, intFrames).coerceAtMost(FRAME_SAMPLES)
                        micRecord != null -> micFrames
                        else -> intFrames
                    }

                if (frames <= 0) {
                    drainCodecOutput(codec, bufferInfo)
                    continue
                }

                AudioMixerMath.mixMicAndInternal(
                    micMono = micBuf,
                    micFrames = micFrames,
                    micGain = micVolume,
                    internalStereo = intBuf,
                    internalFrames = intFrames,
                    internalGain = internalVolume,
                    outStereo = mixedBuf,
                    frameCount = frames,
                )

                val sampleCount = frames * 2
                var bIdx = 0
                for (i in 0 until sampleCount) {
                    val s = mixedBuf[i].toInt()
                    byteBuf[bIdx++] = (s and 0xFF).toByte()
                    byteBuf[bIdx++] = ((s ushr 8) and 0xFF).toByte()
                }

                val inputIndex = codec.dequeueInputBuffer(10_000L)
                if (inputIndex >= 0) {
                    val inputBuffer = codec.getInputBuffer(inputIndex)
                    if (inputBuffer != null) {
                        inputBuffer.clear()
                        val writeSize = bIdx.coerceAtMost(inputBuffer.remaining())
                        inputBuffer.put(byteBuf, 0, writeSize)
                        val pts = syncClock.currentTimestampUs().let { nowPts ->
                            if (nowPts <= lastPtsUs) lastPtsUs + 1L else nowPts
                        }
                        lastPtsUs = pts
                        codec.queueInputBuffer(inputIndex, 0, writeSize, pts, 0)
                    }
                }

                drainCodecOutput(codec, bufferInfo)
            }

            // Signal EOS cleanly
            val eosIndex = codec.dequeueInputBuffer(10_000L)
            if (eosIndex >= 0) {
                val eosPts = syncClock.currentTimestampUs().coerceAtLeast(lastPtsUs + 1L)
                codec.queueInputBuffer(eosIndex, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainCodecOutput(codec, bufferInfo, drainUntilEos = true)
        } catch (t: Throwable) {
            if (running.get()) {
                onAudioError(t.message ?: "Audio encoding error")
            }
        }
    }

    private fun drainCodecOutput(
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        drainUntilEos: Boolean = false,
    ) {
        var attempts = 0
        while (attempts < 64) {
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, if (drainUntilEos) 10_000L else 0L)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!drainUntilEos) break
                    attempts++
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onAudioFormatReady(codec.outputFormat)
                }
                outIndex >= 0 -> {
                    val outBuffer = codec.getOutputBuffer(outIndex)
                    if (
                        outBuffer != null &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            bufferInfo.size > 0
                    ) {
                        outBuffer.position(bufferInfo.offset)
                        outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        onEncodedAudioSample(outBuffer, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
    }

    fun stopAndRelease() {
        running.set(false)
        try {
            workerThread?.join(1500L)
        } catch (_: InterruptedException) {
        }
        workerThread = null

        try {
            noiseSuppressor?.release()
        } catch (_: Throwable) {
        }
        noiseSuppressor = null

        try {
            echoCanceler?.release()
        } catch (_: Throwable) {
        }
        echoCanceler = null

        try {
            micRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            micRecord?.release()
        } catch (_: Throwable) {
        }
        micRecord = null

        try {
            internalRecord?.stop()
        } catch (_: Throwable) {
        }
        try {
            internalRecord?.release()
        } catch (_: Throwable) {
        }
        internalRecord = null

        try {
            audioCodec?.stop()
        } catch (_: Throwable) {
        }
        try {
            audioCodec?.release()
        } catch (_: Throwable) {
        }
        audioCodec = null
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        const val CHANNEL_COUNT = 2
        const val AUDIO_BITRATE = 192_000
        const val FRAME_SAMPLES = 1024
    }
}
