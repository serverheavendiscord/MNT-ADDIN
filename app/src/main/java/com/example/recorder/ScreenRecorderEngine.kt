package com.example.recorder

import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.MediaStore
import android.view.Surface
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ScreenRecorderEngine(
    private val context: Context,
    private val mediaProjection: MediaProjection,
    private val config: RecorderConfig,
    private val onStateUpdate: (RecorderState) -> Unit,
    private val onFinished: (RecorderState) -> Unit,
) {
    private val syncClock = SyncClock()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val stopped = AtomicBoolean(false)
    private val muxerLock = Any()

    private var videoCodec: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var audioEngine: AudioMixerEngine? = null
    private var mediaMuxer: MediaMuxer? = null

    private var outputUri: Uri? = null
    private var outputFile: File? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var outputDisplayName: String = ""

    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private var hasAudioTrack = false
    private var muxerStarted = false

    private val pendingSamples = mutableListOf<PendingMuxSample>()
    private var videoThread: Thread? = null
    private var timerThread: Thread? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private var currentState = RecorderState(status = RecorderStatus.PREPARING)

    private data class PendingMuxSample(
        val isVideo: Boolean,
        val data: ByteArray,
        val info: MediaCodec.BufferInfo,
    )

    fun start() {
        try {
            ensureSufficientStorage()

            val (initWidth, initHeight, initFps) = prepareVideoEncoderWithFallback()
            val (uri, file, pfd, displayName) = createOutputTarget()
            outputUri = uri
            outputFile = file
            outputPfd = pfd
            outputDisplayName = displayName

            mediaMuxer =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && pfd != null) {
                    MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                } else {
                    MediaMuxer(
                        requireNotNull(file).absolutePath,
                        MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                    )
                }

            val audio =
                AudioMixerEngine(
                    mediaProjection = mediaProjection,
                    config = config,
                    syncClock = syncClock,
                    onAudioFormatReady = { format -> onTrackFormatReady(isVideo = false, format) },
                    onEncodedAudioSample = { buf, info -> writeMuxSample(isVideo = false, buf, info) },
                    onAudioError = { msg -> handleRuntimeError(msg) },
                )
            audioEngine = audio
            val audioSetup = audio.prepare()
            hasAudioTrack = audioSetup.hasAudioTrack

            val callback =
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        if (!stopped.get()) {
                            stop(reasonNote = null)
                        }
                    }
                }
            projectionCallback = callback
            mediaProjection.registerCallback(callback, mainHandler)

            virtualDisplay =
                mediaProjection.createVirtualDisplay(
                    "GeForceInfinityCapture",
                    initWidth,
                    initHeight,
                    config.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    inputSurface,
                    null,
                    mainHandler,
                )

            syncClock.start()
            videoCodec?.start()
            if (hasAudioTrack) {
                audio.start()
            }

            currentState =
                RecorderState(
                    status = RecorderStatus.RECORDING,
                    elapsedSeconds = 0L,
                    maxDurationSeconds = MAX_RECORDING_SECONDS,
                    actualWidth = initWidth,
                    actualHeight = initHeight,
                    actualFps = initFps,
                    micActive = audioSetup.micActive,
                    noiseSuppressorActive = audioSetup.noiseSuppressorActive,
                    echoCancelerActive = audioSetup.echoCancelerActive,
                    internalAudioActive = audioSetup.internalAudioActive,
                    internalAudioNote = audioSetup.internalAudioNote,
                    savedUri = uri,
                    savedDisplayName = displayName,
                )
            onStateUpdate(currentState)

            startVideoDrainLoop()
            startTimerLoop()
        } catch (t: Throwable) {
            currentState =
                currentState.copy(
                    status = RecorderStatus.ERROR,
                    errorMessage = t.message ?: "Failed to start screen recording",
                )
            onStateUpdate(currentState)
            cleanupResources(finalizeSuccess = false)
            onFinished(currentState)
        }
    }

    fun pause() {
        if (stopped.get() || currentState.status != RecorderStatus.RECORDING) return
        syncClock.pause()
        try {
            videoCodec?.setParameters(
                Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_SUSPEND, 1) }
            )
        } catch (_: Throwable) {
        }
        currentState = currentState.copy(status = RecorderStatus.PAUSED)
        onStateUpdate(currentState)
    }

    fun resume() {
        if (stopped.get() || currentState.status != RecorderStatus.PAUSED) return
        syncClock.resume()
        try {
            videoCodec?.setParameters(
                Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_SUSPEND, 0) }
            )
        } catch (_: Throwable) {
        }
        currentState = currentState.copy(status = RecorderStatus.RECORDING)
        onStateUpdate(currentState)
    }

    fun updateVolumes(micVolume: Float, internalVolume: Float) {
        audioEngine?.micVolume = micVolume.coerceIn(0f, 2.0f)
        audioEngine?.internalVolume = internalVolume.coerceIn(0f, 2.0f)
    }

    fun stop(reasonNote: String? = null) {
        if (!stopped.compareAndSet(false, true)) return

        currentState = currentState.copy(status = RecorderStatus.STOPPING)
        onStateUpdate(currentState)

        if (syncClock.isPaused()) {
            syncClock.resume()
        }

        try {
            videoCodec?.signalEndOfInputStream()
        } catch (_: Throwable) {
        }

        try {
            videoThread?.join(2000L)
        } catch (_: InterruptedException) {
        }
        try {
            timerThread?.join(500L)
        } catch (_: InterruptedException) {
        }

        audioEngine?.stopAndRelease()
        val finalElapsed = (syncClock.currentTimestampUs() / 1_000_000L).coerceAtLeast(currentState.elapsedSeconds)
        val savedOk = cleanupResources(finalizeSuccess = true, durationMs = finalElapsed * 1000L)

        currentState =
            currentState.copy(
                status = if (savedOk) RecorderStatus.IDLE else RecorderStatus.ERROR,
                elapsedSeconds = finalElapsed,
                savedUri = if (savedOk) outputUri else null,
                savedDisplayName = if (savedOk) outputDisplayName else null,
                errorMessage = reasonNote ?: if (!savedOk) "Recording could not be finalized" else null,
            )
        onStateUpdate(currentState)
        onFinished(currentState)
    }

    private fun prepareVideoEncoderWithFallback(): Triple<Int, Int, Int> {
        val attempts =
            listOf(
                Triple(config.width, config.height, config.fps.fps),
                Triple(config.width, config.height, RecordingFps.FPS_30.fps),
                RecorderMath.computeVideoDimensions(
                    config.width,
                    config.height,
                    RecordingResolution.HD_720P,
                ).let { (w720, h720) -> Triple(w720, h720, RecordingFps.FPS_30.fps) },
            ).distinct()

        var lastError: Throwable? = null
        for ((w, h, fps) in attempts) {
            try {
                val format =
                    MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                        setInteger(
                            MediaFormat.KEY_COLOR_FORMAT,
                            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
                        )
                        setInteger(MediaFormat.KEY_BIT_RATE, config.bitrate.bps)
                        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                    }
                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = codec.createInputSurface()
                videoCodec = codec
                return Triple(w, h, fps)
            } catch (t: Throwable) {
                lastError = t
                try {
                    videoCodec?.release()
                } catch (_: Throwable) {
                }
                videoCodec = null
                inputSurface?.release()
                inputSurface = null
            }
        }
        throw lastError ?: IllegalStateException("No H.264 hardware encoder available")
    }

    private fun startVideoDrainLoop() {
        val codec = videoCodec ?: return
        videoThread =
            Thread(
                {
                    val bufferInfo = MediaCodec.BufferInfo()
                    var lastVideoPtsUs = -1L
                    try {
                        while (true) {
                            val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                            when {
                                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                                    if (stopped.get()) {
                                        // Give encoder a moment to flush EOS
                                        val retry = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                                        if (retry < 0) break
                                    }
                                }
                                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                    onTrackFormatReady(isVideo = true, codec.outputFormat)
                                }
                                outIndex >= 0 -> {
                                    val outBuf = codec.getOutputBuffer(outIndex)
                                    val isConfig =
                                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                                    if (outBuf != null && !isConfig && bufferInfo.size > 0) {
                                        if (!syncClock.isPaused()) {
                                            outBuf.position(bufferInfo.offset)
                                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                            val syncedPts =
                                                syncClock.currentTimestampUs().let { nowPts ->
                                                    if (nowPts <= lastVideoPtsUs) lastVideoPtsUs + 1L
                                                    else nowPts
                                                }
                                            lastVideoPtsUs = syncedPts
                                            val adjustedInfo =
                                                MediaCodec.BufferInfo().apply {
                                                    set(
                                                        0,
                                                        bufferInfo.size,
                                                        syncedPts,
                                                        bufferInfo.flags,
                                                    )
                                                }
                                            writeMuxSample(isVideo = true, outBuf, adjustedInfo)
                                        }
                                    }
                                    codec.releaseOutputBuffer(outIndex, false)
                                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                        break
                                    }
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        if (!stopped.get()) {
                            handleRuntimeError(t.message ?: "Video encoding failed")
                        }
                    }
                },
                "InfinityVideoEncoderThread",
            ).apply { start() }
    }

    private fun startTimerLoop() {
        timerThread =
            Thread(
                {
                    while (!stopped.get()) {
                        val elapsed = (syncClock.currentTimestampUs() / 1_000_000L).coerceAtLeast(0L)
                        if (elapsed != currentState.elapsedSeconds && currentState.isActive) {
                            currentState = currentState.copy(elapsedSeconds = elapsed)
                            onStateUpdate(currentState)
                        }
                        if (elapsed >= MAX_RECORDING_SECONDS) {
                            mainHandler.post {
                                stop(reasonNote = "30-minute max recording limit reached — saved to Gallery")
                            }
                            break
                        }
                        try {
                            Thread.sleep(250L)
                        } catch (_: InterruptedException) {
                            break
                        }
                    }
                },
                "InfinityRecorderTimerThread",
            ).apply { start() }
    }

    private fun onTrackFormatReady(isVideo: Boolean, format: MediaFormat) {
        synchronized(muxerLock) {
            val muxer = mediaMuxer ?: return
            if (isVideo && videoTrackIndex == -1) {
                videoTrackIndex = muxer.addTrack(format)
            } else if (!isVideo && audioTrackIndex == -1) {
                audioTrackIndex = muxer.addTrack(format)
            }

            val videoReady = videoTrackIndex >= 0
            val audioReady = !hasAudioTrack || audioTrackIndex >= 0
            if (videoReady && audioReady && !muxerStarted) {
                muxer.start()
                muxerStarted = true
                for (sample in pendingSamples) {
                    val track = if (sample.isVideo) videoTrackIndex else audioTrackIndex
                    if (track >= 0) {
                        muxer.writeSampleData(track, ByteBuffer.wrap(sample.data), sample.info)
                    }
                }
                pendingSamples.clear()
            }
        }
    }

    private fun writeMuxSample(
        isVideo: Boolean,
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
    ) {
        synchronized(muxerLock) {
            val muxer = mediaMuxer ?: return
            if (!muxerStarted) {
                if (pendingSamples.size < 250) {
                    val copy = ByteArray(info.size)
                    buffer.get(copy)
                    val clonedInfo =
                        MediaCodec.BufferInfo().apply {
                            set(0, info.size, info.presentationTimeUs, info.flags)
                        }
                    pendingSamples.add(PendingMuxSample(isVideo, copy, clonedInfo))
                }
                return
            }

            val track = if (isVideo) videoTrackIndex else audioTrackIndex
            if (track >= 0) {
                try {
                    muxer.writeSampleData(track, buffer, info)
                } catch (t: Throwable) {
                    if (!stopped.get()) {
                        handleRuntimeError("Storage write error: ${t.message ?: "disk full"}")
                    }
                }
            }
        }
    }

    private fun handleRuntimeError(message: String) {
        mainHandler.post {
            if (!stopped.get()) {
                stop(reasonNote = message)
            }
        }
    }

    private fun ensureSufficientStorage() {
        val targetPath =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                ?.takeIf { it.exists() } ?: context.filesDir
        val stat = StatFs(targetPath.absolutePath)
        val availableMb = stat.availableBytes / (1024L * 1024L)
        if (availableMb < 150L) {
            throw IllegalStateException("At least 150 MB of free storage is required to start recording.")
        }
    }

    private data class OutputTarget(
        val uri: Uri?,
        val file: File?,
        val pfd: ParcelFileDescriptor?,
        val displayName: String,
    )

    private fun createOutputTarget(): OutputTarget {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "GeForce_Infinity_$stamp.mp4"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values =
                ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/GeForce Infinity",
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            val resolver = context.contentResolver
            val uri =
                resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create MediaStore entry in Movies/GeForce Infinity")
            val pfd =
                resolver.openFileDescriptor(uri, "rw")
                    ?: throw IllegalStateException("Unable to open MediaStore file descriptor")
            return OutputTarget(uri = uri, file = null, pfd = pfd, displayName = fileName)
        } else {
            val moviesDir =
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "GeForce Infinity",
                ).apply { mkdirs() }
            val outFile = File(moviesDir, fileName)
            return OutputTarget(
                uri = Uri.fromFile(outFile),
                file = outFile,
                pfd = null,
                displayName = fileName,
            )
        }
    }

    private fun cleanupResources(finalizeSuccess: Boolean, durationMs: Long = 0L): Boolean {
        var muxerOk = false
        try {
            projectionCallback?.let { mediaProjection.unregisterCallback(it) }
        } catch (_: Throwable) {
        }
        projectionCallback = null

        try {
            virtualDisplay?.release()
        } catch (_: Throwable) {
        }
        virtualDisplay = null

        try {
            videoCodec?.stop()
        } catch (_: Throwable) {
        }
        try {
            videoCodec?.release()
        } catch (_: Throwable) {
        }
        videoCodec = null

        try {
            inputSurface?.release()
        } catch (_: Throwable) {
        }
        inputSurface = null

        synchronized(muxerLock) {
            try {
                if (muxerStarted) {
                    mediaMuxer?.stop()
                    muxerOk = finalizeSuccess
                }
            } catch (_: Throwable) {
                muxerOk = false
            }
            try {
                mediaMuxer?.release()
            } catch (_: Throwable) {
            }
            mediaMuxer = null
            muxerStarted = false
            pendingSamples.clear()
        }

        try {
            outputPfd?.close()
        } catch (_: Throwable) {
        }
        outputPfd = null

        try {
            mediaProjection.stop()
        } catch (_: Throwable) {
        }

        // Publish to Android Gallery if finalized, never deleting existing completed files
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            outputUri?.let { uri ->
                if (muxerOk) {
                    val publishValues =
                        ContentValues().apply {
                            put(MediaStore.Video.Media.IS_PENDING, 0)
                            if (durationMs > 0L) {
                                put(MediaStore.Video.Media.DURATION, durationMs)
                            }
                        }
                    try {
                        context.contentResolver.update(uri, publishValues, null, null)
                    } catch (_: Throwable) {
                    }
                } else {
                    // Clean up only an empty/unstarted pending row if start itself failed before muxing
                    try {
                        context.contentResolver.delete(uri, null, null)
                    } catch (_: Throwable) {
                    }
                }
            }
        } else if (muxerOk) {
            outputFile?.let { file ->
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("video/mp4"),
                    null,
                )
            }
        }
        return muxerOk
    }
}
