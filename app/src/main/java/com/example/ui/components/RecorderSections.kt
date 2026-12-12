package com.example.ui.components

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.InfinitySettings
import com.example.model.RecordingBitrate
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import com.example.recorder.RecorderMath
import com.example.recorder.RecorderState
import com.example.recorder.RecorderStatus
import com.example.recorder.RecordingsRepository
import com.example.recorder.SavedRecordingItem
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecorderSection(
    settings: InfinitySettings,
    recorderState: RecorderState,
    onStartRecording: () -> Unit,
    onPauseOrResume: () -> Unit,
    onStopRecording: () -> Unit,
    onResolutionSelected: (RecordingResolution) -> Unit,
    onFpsSelected: (RecordingFps) -> Unit,
    onBitrateSelected: (RecordingBitrate) -> Unit,
    onCaptureMicChanged: (Boolean) -> Unit,
    onMicVolumeChanged: (Float) -> Unit,
    onMicNoiseSuppressionChanged: (Boolean) -> Unit,
    onMicEchoCancellationChanged: (Boolean) -> Unit,
    onCaptureInternalAudioChanged: (Boolean) -> Unit,
    onInternalAudioVolumeChanged: (Float) -> Unit,
) {
    val isActive = recorderState.isActive
    val isBusy =
        recorderState.status == RecorderStatus.PREPARING ||
            recorderState.status == RecorderStatus.STOPPING

    val nsAvailableOnDevice = NoiseSuppressor.isAvailable()
    val aecAvailableOnDevice = AcousticEchoCanceler.isAvailable()
    val internalCaptureSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Live Recorder Status + Timer Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color =
                when (recorderState.status) {
                    RecorderStatus.RECORDING -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                    RecorderStatus.PAUSED -> Color(0xFFF59E0B).copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                },
            border =
                BorderStroke(
                    1.dp,
                    when (recorderState.status) {
                        RecorderStatus.RECORDING -> MaterialTheme.colorScheme.error
                        RecorderStatus.PAUSED -> Color(0xFFF59E0B)
                        else -> MaterialTheme.colorScheme.outline
                    },
                ),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier.size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (recorderState.status) {
                                            RecorderStatus.RECORDING -> MaterialTheme.colorScheme.error
                                            RecorderStatus.PAUSED -> Color(0xFFF59E0B)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                        )
                        Text(
                            text =
                                when (recorderState.status) {
                                    RecorderStatus.IDLE -> "READY TO RECORD"
                                    RecorderStatus.PREPARING -> "STARTING..."
                                    RecorderStatus.RECORDING -> "RECORDING"
                                    RecorderStatus.PAUSED -> "PAUSED"
                                    RecorderStatus.STOPPING -> "FINALIZING MP4..."
                                    RecorderStatus.ERROR -> "RECORDER ERROR"
                                },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Text(
                        text =
                            "${RecorderMath.formatDuration(recorderState.elapsedSeconds)} / ${RecorderMath.formatDuration(recorderState.maxDurationSeconds)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("recorder_timer_text"),
                    )
                }

                if (isActive) {
                    Text(
                        text =
                            "Video: ${recorderState.actualWidth}×${recorderState.actualHeight} @ ${recorderState.actualFps} FPS • " +
                                "Mic: ${if (recorderState.micActive) "ON" else "OFF"} • " +
                                "Game Audio: ${if (recorderState.internalAudioActive) "ON" else "OFF"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                recorderState.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                recorderState.internalAudioNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF59E0B),
                    )
                }

                // Controls: START, PAUSE/RESUME, STOP
                if (!isActive) {
                    Button(
                        onClick = onStartRecording,
                        enabled = !isBusy,
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(48.dp)
                                .testTag("start_recording_button"),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    ) {
                        Icon(
                            Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_start_recording))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPauseOrResume,
                            modifier =
                                Modifier.weight(1f)
                                    .height(48.dp)
                                    .testTag("pause_resume_recording_button"),
                        ) {
                            Icon(
                                if (recorderState.status == RecorderStatus.PAUSED)
                                    Icons.Rounded.PlayArrow
                                else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text =
                                    if (recorderState.status == RecorderStatus.PAUSED) "RESUME"
                                    else "PAUSE",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }

                        Button(
                            onClick = onStopRecording,
                            modifier =
                                Modifier.weight(1f)
                                    .height(48.dp)
                                    .testTag("stop_recording_button"),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = Color.White,
                                ),
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "STOP & SAVE",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Dual Audio Mixing Card (Microphone + Internal Game Audio)
        SidebarCard(
            title = "Dual Audio Mixer",
            subtitle = "Simultaneous Mic + Internal Game Audio with soft-clipping limiter",
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Microphone Audio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            ToggleSettingRow(
                title = "Capture Microphone",
                subtitle = "Records your voice commentary via phone mic",
                checked = settings.captureMicrophone,
                tag = "toggle_rec_mic",
                onCheckedChange = { if (!isActive) onCaptureMicChanged(it) },
            )

            Text(
                text = "Microphone Volume: ${(settings.micVolume * 100).roundToInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = settings.micVolume,
                onValueChange = onMicVolumeChanged,
                valueRange = 0f..2.0f,
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                modifier = Modifier.testTag("mic_volume_slider"),
            )

            ToggleSettingRow(
                title = "Noise Suppression",
                subtitle =
                    if (nsAvailableOnDevice) "Hardware NoiseSuppressor available"
                    else "Not supported by this device's audio HAL",
                checked = settings.micNoiseSuppression && nsAvailableOnDevice,
                tag = "toggle_rec_ns",
                onCheckedChange = {
                    if (!isActive && nsAvailableOnDevice) onMicNoiseSuppressionChanged(it)
                },
            )

            ToggleSettingRow(
                title = "Echo Cancellation",
                subtitle =
                    if (aecAvailableOnDevice) "Hardware AcousticEchoCanceler available"
                    else "Not supported by this device's audio HAL",
                checked = settings.micEchoCancellation && aecAvailableOnDevice,
                tag = "toggle_rec_aec",
                onCheckedChange = {
                    if (!isActive && aecAvailableOnDevice) onMicEchoCancellationChanged(it)
                },
            )

            Spacer(Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Internal Game Audio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            ToggleSettingRow(
                title = "Capture Game / GFN Audio",
                subtitle =
                    if (internalCaptureSupported)
                        "Uses AudioPlaybackCapture API (apps that forbid capture output silence)"
                    else "Requires Android 10 (API 29) or newer",
                checked = settings.captureInternalAudio && internalCaptureSupported,
                tag = "toggle_rec_internal_audio",
                onCheckedChange = {
                    if (!isActive && internalCaptureSupported) onCaptureInternalAudioChanged(it)
                },
            )

            Text(
                text = "Game Audio Volume: ${(settings.internalAudioVolume * 100).roundToInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = settings.internalAudioVolume,
                onValueChange = onInternalAudioVolumeChanged,
                valueRange = 0f..2.0f,
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                    ),
                modifier = Modifier.testTag("internal_volume_slider"),
            )
        }

        // Video Quality Card
        SidebarCard(
            title = "Video Encoding (H.264 MP4)",
            subtitle =
                if (isActive) "Stop current recording to change video encoding settings"
                else "Up to 30 min • Saved automatically to Movies/GeForce Infinity",
        ) {
            Text(
                text = "Recording Resolution",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecordingResolution.entries.forEach { res ->
                    val selected = settings.recordingResolution == res
                    Surface(
                        modifier =
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isActive) { onResolutionSelected(res) }
                                .testTag("rec_res_${res.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color =
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                        border =
                            BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            ),
                    ) {
                        Text(
                            text = res.label,
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                        )
                    }
                }
            }

            Text(
                text = "Frame Rate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecordingFps.entries.forEach { fpsOption ->
                    val selected = settings.recordingFps == fpsOption
                    Surface(
                        modifier =
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isActive) { onFpsSelected(fpsOption) }
                                .testTag("rec_fps_${fpsOption.fps}"),
                        shape = RoundedCornerShape(10.dp),
                        color =
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                        border =
                            BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            ),
                    ) {
                        Text(
                            text = fpsOption.label,
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
                        )
                    }
                }
            }

            Text(
                text = "Video Bitrate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecordingBitrate.entries.forEach { br ->
                    val selected = settings.recordingBitrate == br
                    Surface(
                        modifier =
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isActive) { onBitrateSelected(br) }
                                .testTag("rec_bitrate_${br.name.lowercase()}"),
                        shape = RoundedCornerShape(10.dp),
                        color =
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface,
                        border =
                            BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            ),
                    ) {
                        Text(
                            text = br.label,
                            style = MaterialTheme.typography.labelSmall,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordingsSection(
    recordings: List<SavedRecordingItem>,
    onRefresh: () -> Unit,
    onPreview: (SavedRecordingItem) -> Unit,
    onOpenGallery: (SavedRecordingItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SidebarCard(
            title = "Saved Recordings",
            subtitle = "Folder: Movies/GeForce Infinity (visible in Phone Gallery)",
        ) {
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("refresh_recordings_btn"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Refresh Recordings")
            }
        }

        if (recordings.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "No recordings saved yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text =
                            "Start a recording in the Recorder tab. Completed videos are automatically saved to Movies/GeForce Infinity and never auto-deleted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            recordings.forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("recording_item_${item.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                "${RecorderMath.formatDuration(item.durationMs / 1000L)} • ${RecordingsRepository.formatFileSize(item.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onPreview(item) },
                                modifier = Modifier.weight(1f).height(44.dp),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Preview", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onOpenGallery(item) },
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Gallery", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPreviewDialog(
    recording: SavedRecordingItem,
    onDismiss: () -> Unit,
    onOpenExternal: (SavedRecordingItem) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).padding(12.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = recording.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }

                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(recording.uri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text =
                            "${RecorderMath.formatDuration(recording.durationMs / 1000L)} • ${RecordingsRepository.formatFileSize(recording.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { onOpenExternal(recording) }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open in Gallery")
                    }
                }
            }
        }
    }
}
