package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DeviceCapabilities
import com.example.model.InfinitySettings
import com.example.model.SidebarSide
import com.example.recorder.RecorderMath
import com.example.recorder.RecorderState
import com.example.recorder.RecorderStatus
import com.example.recorder.RecordingsRepository
import com.example.recorder.ScreenRecordingService
import com.example.ui.components.GeForceWebViewContainer
import com.example.ui.components.InfinitySidebarOverlay
import com.example.ui.components.VideoPreviewDialog
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun InfinityRootScreen(
    viewModel: InfinityViewModel,
    settings: InfinitySettings,
    capabilities: DeviceCapabilities,
    webState: WebStreamUiState,
    isSidebarOpen: Boolean,
    selectedTab: SidebarTab,
    isInPipMode: Boolean,
    supportsPip: Boolean,
    onEnterPip: () -> Unit,
) {
    val context = LocalContext.current
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val savedRecordings by viewModel.savedRecordings.collectAsStateWithLifecycle()
    val previewRecording by viewModel.previewRecording.collectAsStateWithLifecycle()

    var hasNotificationPermission by remember {
        mutableStateOf(viewModel.hasNotificationPermission())
    }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasNotificationPermission = granted || viewModel.hasNotificationPermission()
        }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // MediaProjection consent launcher
    val projectionConsentLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                val metrics = context.resources.displayMetrics
                val width = metrics.widthPixels.coerceAtLeast(capabilities.physicalWidth)
                val height = metrics.heightPixels.coerceAtLeast(capabilities.physicalHeight)
                ScreenRecordingService.startRecording(
                    context = context,
                    resultCode = result.resultCode,
                    resultData = data,
                    displayWidth = width,
                    displayHeight = height,
                    densityDpi = metrics.densityDpi,
                    settings = settings,
                )
            } else {
                viewModel.showStatusMessage("Screen recording consent cancelled")
            }
        }

    val launchProjectionConsent: () -> Unit = {
        val manager =
            context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionConsentLauncher.launch(manager.createScreenCaptureIntent())
    }

    // Audio & Notification permission launcher before MediaProjection prompt
    val recorderPermissionsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            hasNotificationPermission = viewModel.hasNotificationPermission()
            launchProjectionConsent()
        }

    val startRecordingFlow: () -> Unit = {
        val neededPermissions = mutableListOf<String>()
        val needsAudio = settings.captureMicrophone || settings.captureInternalAudio
        if (
            needsAudio &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                    PackageManager.PERMISSION_GRANTED
        ) {
            neededPermissions.add(Manifest.permission.RECORD_AUDIO)
        }
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        ) {
            neededPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (neededPermissions.isNotEmpty()) {
            recorderPermissionsLauncher.launch(neededPermissions.toTypedArray())
        } else {
            launchProjectionConsent()
        }
    }

    LaunchedEffect(webState.statusMessage) {
        if (webState.statusMessage != null) {
            delay(3200)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val webViewModifier =
            if (settings.fullscreenImmersive || webState.isHtml5Fullscreen || isInPipMode) {
                Modifier.fillMaxSize()
            } else {
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            }

        GeForceWebViewContainer(
            settings = settings,
            webState = webState,
            onProgress = viewModel::onWebProgress,
            onPageFinished = viewModel::onWebPageFinished,
            onNetworkError = viewModel::onWebNetworkError,
            onHtml5FullscreenChanged = viewModel::onHtml5FullscreenChanged,
            onRigReady = viewModel::onRigReadyFromBridge,
            onAfkWarning = viewModel::onAfkWarningFromBridge,
            onStreamStateChanged = viewModel::onStreamStateChanged,
            onRetry = viewModel::triggerReloadGfn,
            onOpenSidebar = { viewModel.openSidebar(SidebarTab.STREAM) },
            modifier = webViewModifier,
        )

        if (!isInPipMode) {
            var offsetY by remember { mutableFloatStateOf(0f) }
            val alignEnd = settings.sidebarSide == SidebarSide.RIGHT

            // Floating SteamOS Trigger Pill (with live recording timer dot when recording)
            AnimatedVisibility(
                visible = !isSidebarOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier.align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp)
                        .offset { IntOffset(0, offsetY.roundToInt()) },
            ) {
                Surface(
                    modifier =
                        Modifier.alpha(settings.floatingButtonOpacity)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    offsetY = (offsetY + dragAmount.y).coerceIn(-380f, 380f)
                                }
                            }
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                if (recorderState.isActive) {
                                    viewModel.openSidebar(SidebarTab.RECORDER)
                                } else {
                                    viewModel.openSidebar()
                                }
                            }
                            .testTag("floating_sidebar_trigger"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border =
                        BorderStroke(
                            1.5.dp,
                            if (recorderState.isActive) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        ),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(
                            painter =
                                painterResource(R.drawable.ic_infinity_foreground_1797051903858),
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            modifier = Modifier.size(26.dp).clip(CircleShape),
                        )
                        if (recorderState.isActive) {
                            Box(
                                modifier =
                                    Modifier.size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (recorderState.status == RecorderStatus.PAUSED)
                                                Color(0xFFF59E0B)
                                            else MaterialTheme.colorScheme.error
                                        )
                            )
                            Text(
                                text = RecorderMath.formatDuration(recorderState.elapsedSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            // Optional Touch Quick Action Bar
            AnimatedVisibility(
                visible = settings.showQuickActionBar && !isSidebarOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("quick_action_bar"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = viewModel::triggerReloadGfn,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_reload_gfn),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = viewModel::toggleManualMute,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (webState.effectiveMuted) Icons.AutoMirrored.Rounded.VolumeOff
                                else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute_audio),
                                tint =
                                    if (webState.effectiveMuted) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.setFullscreenImmersive(!settings.fullscreenImmersive)
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                if (settings.fullscreenImmersive) Icons.Rounded.FullscreenExit
                                else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.cd_toggle_fullscreen),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (supportsPip) {
                            IconButton(
                                onClick = onEnterPip,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.cd_pip_mode),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        Surface(
                            modifier =
                                Modifier.clip(RoundedCornerShape(16.dp))
                                    .clickable { viewModel.openSidebar() },
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                text = "${settings.resolution.shortLabel} ${settings.fps.fps}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Status Banner Toast
            AnimatedVisibility(
                visible = webState.statusMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier =
                    Modifier.align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = webState.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // SteamOS-Style Slide-Over Sidebar
            InfinitySidebarOverlay(
                isOpen = isSidebarOpen,
                selectedTab = selectedTab,
                settings = settings,
                capabilities = capabilities,
                webState = webState,
                recorderState = recorderState,
                savedRecordings = savedRecordings,
                hasNotificationPermission = hasNotificationPermission,
                supportsPip = supportsPip,
                onClose = viewModel::closeSidebar,
                onSelectTab = viewModel::selectTab,
                onResolutionSelected = viewModel::setResolution,
                onFpsSelected = viewModel::setFps,
                onUserAgentPresetSelected = viewModel::setUserAgentPreset,
                onCustomUserAgentChanged = viewModel::setCustomUserAgent,
                onApplyAndReload = {
                    viewModel.triggerReloadGfn()
                    viewModel.closeSidebar()
                },
                onClearCache = {
                    viewModel.triggerClearCache()
                    viewModel.closeSidebar()
                },
                onStartRecording = startRecordingFlow,
                onPauseOrResumeRecording = {
                    if (recorderState.status == RecorderStatus.PAUSED) {
                        ScreenRecordingService.resumeRecording(context)
                    } else {
                        ScreenRecordingService.pauseRecording(context)
                    }
                },
                onStopRecording = { ScreenRecordingService.stopRecording(context) },
                onRecordingResolutionSelected = viewModel::setRecordingResolution,
                onRecordingFpsSelected = viewModel::setRecordingFps,
                onRecordingBitrateSelected = viewModel::setRecordingBitrate,
                onCaptureMicChanged = viewModel::setCaptureMicrophone,
                onMicVolumeChanged = viewModel::setMicVolume,
                onMicNoiseSuppressionChanged = viewModel::setMicNoiseSuppression,
                onMicEchoCancellationChanged = viewModel::setMicEchoCancellation,
                onCaptureInternalAudioChanged = viewModel::setCaptureInternalAudio,
                onInternalAudioVolumeChanged = viewModel::setInternalAudioVolume,
                onRefreshRecordings = viewModel::refreshRecordings,
                onPreviewRecording = viewModel::openRecordingPreview,
                onOpenRecordingInGallery = { item ->
                    if (!RecordingsRepository.openInExternalGallery(context, item)) {
                        viewModel.showStatusMessage("No external video player found; use in-app Preview")
                    }
                },
                onThemeSelected = viewModel::setThemePreset,
                onAccentSelected = viewModel::setAccentPreset,
                onCustomHexChanged = viewModel::setCustomAccentHex,
                onSidebarSideSelected = viewModel::setSidebarSide,
                onFloatingOpacityChanged = viewModel::setFloatingButtonOpacity,
                onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
                onRigReadyChanged = { enabled ->
                    viewModel.setRigReadyNotifications(enabled)
                    if (enabled && !hasNotificationPermission) {
                        requestNotificationPermissionIfNeeded()
                    }
                },
                onAfkWarningChanged = { enabled ->
                    viewModel.setAfkWarningNotifications(enabled)
                    if (enabled && !hasNotificationPermission) {
                        requestNotificationPermissionIfNeeded()
                    }
                },
                onAutoRefocusChanged = viewModel::setAutoRefocusAlert,
                onAutoMuteChanged = viewModel::setAutoMuteOnUnfocus,
                onSendTestNotification = {
                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        requestNotificationPermissionIfNeeded()
                    } else {
                        viewModel.sendTestNotification()
                    }
                },
                onFullscreenChanged = viewModel::setFullscreenImmersive,
                onKeepScreenOnChanged = viewModel::setKeepScreenOn,
                onQuickBarChanged = viewModel::setShowQuickActionBar,
                onOrientationSelected = viewModel::setOrientationMode,
                onEnterPip = {
                    viewModel.closeSidebar()
                    onEnterPip()
                },
                onResetDefaults = viewModel::resetSettingsToDefaults,
            )

            previewRecording?.let { item ->
                VideoPreviewDialog(
                    recording = item,
                    onDismiss = viewModel::closeRecordingPreview,
                    onOpenExternal = { selected ->
                        if (!RecordingsRepository.openInExternalGallery(context, selected)) {
                            viewModel.showStatusMessage("No external Gallery player available")
                        }
                    },
                )
            }
        }
    }
}
