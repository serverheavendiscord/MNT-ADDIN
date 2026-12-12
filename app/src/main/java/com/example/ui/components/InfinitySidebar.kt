package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccentPreset
import com.example.model.DeviceCapabilities
import com.example.model.InfinitySettings
import com.example.model.InfinityThemePreset
import com.example.model.OrientationMode
import com.example.model.RecordingBitrate
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import com.example.model.SidebarSide
import com.example.model.StreamFps
import com.example.model.StreamResolution
import com.example.model.UserAgentPreset
import com.example.recorder.RecorderState
import com.example.recorder.SavedRecordingItem
import com.example.ui.SidebarTab
import com.example.ui.WebStreamUiState

@Composable
fun InfinitySidebarOverlay(
    isOpen: Boolean,
    selectedTab: SidebarTab,
    settings: InfinitySettings,
    capabilities: DeviceCapabilities,
    webState: WebStreamUiState,
    recorderState: RecorderState,
    savedRecordings: List<SavedRecordingItem>,
    hasNotificationPermission: Boolean,
    supportsPip: Boolean,
    onClose: () -> Unit,
    onSelectTab: (SidebarTab) -> Unit,
    onResolutionSelected: (StreamResolution) -> Unit,
    onFpsSelected: (StreamFps) -> Unit,
    onUserAgentPresetSelected: (UserAgentPreset) -> Unit,
    onCustomUserAgentChanged: (String) -> Unit,
    onApplyAndReload: () -> Unit,
    onClearCache: () -> Unit,
    onStartRecording: () -> Unit,
    onPauseOrResumeRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onRecordingResolutionSelected: (RecordingResolution) -> Unit,
    onRecordingFpsSelected: (RecordingFps) -> Unit,
    onRecordingBitrateSelected: (RecordingBitrate) -> Unit,
    onCaptureMicChanged: (Boolean) -> Unit,
    onMicVolumeChanged: (Float) -> Unit,
    onMicNoiseSuppressionChanged: (Boolean) -> Unit,
    onMicEchoCancellationChanged: (Boolean) -> Unit,
    onCaptureInternalAudioChanged: (Boolean) -> Unit,
    onInternalAudioVolumeChanged: (Float) -> Unit,
    onRefreshRecordings: () -> Unit,
    onPreviewRecording: (SavedRecordingItem) -> Unit,
    onOpenRecordingInGallery: (SavedRecordingItem) -> Unit,
    onThemeSelected: (InfinityThemePreset) -> Unit,
    onAccentSelected: (AccentPreset) -> Unit,
    onCustomHexChanged: (String) -> Unit,
    onSidebarSideSelected: (SidebarSide) -> Unit,
    onFloatingOpacityChanged: (Float) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRigReadyChanged: (Boolean) -> Unit,
    onAfkWarningChanged: (Boolean) -> Unit,
    onAutoRefocusChanged: (Boolean) -> Unit,
    onAutoMuteChanged: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onQuickBarChanged: (Boolean) -> Unit,
    onOrientationSelected: (OrientationMode) -> Unit,
    onEnterPip: () -> Unit,
    onResetDefaults: () -> Unit,
) {
    val isLeft = settings.sidebarSide == SidebarSide.LEFT

    BackHandler(enabled = isOpen) {
        onClose()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.58f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClose,
                        )
            )
        }

        AnimatedVisibility(
            visible = isOpen,
            modifier = Modifier.align(if (isLeft) Alignment.CenterStart else Alignment.CenterEnd),
            enter = slideInHorizontally { fullWidth -> if (isLeft) -fullWidth else fullWidth },
            exit = slideOutHorizontally { fullWidth -> if (isLeft) -fullWidth else fullWidth },
        ) {
            Surface(
                modifier =
                    Modifier.fillMaxHeight()
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 420.dp)
                        .testTag("infinity_sidebar_panel"),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape =
                    if (isLeft) RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
                    else RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                tonalElevation = 8.dp,
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isLeft) {
                        Box(
                            modifier =
                                Modifier.width(4.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                        )
                    }

                    Column(
                        modifier =
                            Modifier.weight(1f)
                                .fillMaxHeight()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        // Sidebar Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Image(
                                    painter =
                                        painterResource(
                                            R.drawable.ic_infinity_foreground_1797051903858
                                        ),
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    modifier =
                                        Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.sidebar_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier.size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            recorderState.isActive ->
                                                                MaterialTheme.colorScheme.error
                                                            webState.isOnline ->
                                                                MaterialTheme.colorScheme.primary
                                                            else -> MaterialTheme.colorScheme.error
                                                        }
                                                    )
                                        )
                                        Text(
                                            text =
                                                when {
                                                    recorderState.isActive -> "Recording Active"
                                                    webState.isStreamingActive -> "Streaming Active"
                                                    else -> webState.sessionTitle
                                                },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onApplyAndReload,
                                    modifier = Modifier.size(48.dp).testTag("sidebar_reload_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_reload_gfn),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.size(48.dp).testTag("sidebar_close_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription =
                                            stringResource(R.string.cd_close_sidebar),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Scrollable SteamOS-Style 6-Tab Bar
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                    )
                                    .horizontalScroll(rememberScrollState())
                                    .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SidebarTab.entries.forEach { tab ->
                                val active = selectedTab == tab
                                val icon: ImageVector =
                                    when (tab) {
                                        SidebarTab.STREAM -> Icons.Rounded.Tune
                                        SidebarTab.RECORDER -> Icons.Rounded.FiberManualRecord
                                        SidebarTab.RECORDINGS -> Icons.Rounded.VideoLibrary
                                        SidebarTab.THEME -> Icons.Rounded.Palette
                                        SidebarTab.ALERTS -> Icons.Rounded.Notifications
                                        SidebarTab.SYSTEM -> Icons.Rounded.Settings
                                    }
                                Column(
                                    modifier =
                                        Modifier.clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary
                                                else Color.Transparent
                                            )
                                            .clickable { onSelectTab(tab) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("sidebar_tab_${tab.name.lowercase()}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        tint =
                                            when {
                                                active -> MaterialTheme.colorScheme.onPrimary
                                                tab == SidebarTab.RECORDER && recorderState.isActive ->
                                                    MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight =
                                            if (active) FontWeight.Bold else FontWeight.Medium,
                                        color =
                                            if (active) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Scrollable Tab Content
                        Column(
                            modifier =
                                Modifier.weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 12.dp)
                        ) {
                            when (selectedTab) {
                                SidebarTab.STREAM ->
                                    StreamSection(
                                        settings = settings,
                                        capabilities = capabilities,
                                        webState = webState,
                                        onResolutionSelected = onResolutionSelected,
                                        onFpsSelected = onFpsSelected,
                                        onUserAgentPresetSelected = onUserAgentPresetSelected,
                                        onCustomUserAgentChanged = onCustomUserAgentChanged,
                                        onApplyAndReload = onApplyAndReload,
                                        onClearCache = onClearCache,
                                    )
                                SidebarTab.RECORDER ->
                                    RecorderSection(
                                        settings = settings,
                                        recorderState = recorderState,
                                        onStartRecording = onStartRecording,
                                        onPauseOrResume = onPauseOrResumeRecording,
                                        onStopRecording = onStopRecording,
                                        onResolutionSelected = onRecordingResolutionSelected,
                                        onFpsSelected = onRecordingFpsSelected,
                                        onBitrateSelected = onRecordingBitrateSelected,
                                        onCaptureMicChanged = onCaptureMicChanged,
                                        onMicVolumeChanged = onMicVolumeChanged,
                                        onMicNoiseSuppressionChanged = onMicNoiseSuppressionChanged,
                                        onMicEchoCancellationChanged = onMicEchoCancellationChanged,
                                        onCaptureInternalAudioChanged =
                                            onCaptureInternalAudioChanged,
                                        onInternalAudioVolumeChanged =
                                            onInternalAudioVolumeChanged,
                                    )
                                SidebarTab.RECORDINGS ->
                                    RecordingsSection(
                                        recordings = savedRecordings,
                                        onRefresh = onRefreshRecordings,
                                        onPreview = onPreviewRecording,
                                        onOpenGallery = onOpenRecordingInGallery,
                                    )
                                SidebarTab.THEME ->
                                    ThemeSection(
                                        settings = settings,
                                        onThemeSelected = onThemeSelected,
                                        onAccentSelected = onAccentSelected,
                                        onCustomHexChanged = onCustomHexChanged,
                                        onSidebarSideSelected = onSidebarSideSelected,
                                        onFloatingOpacityChanged = onFloatingOpacityChanged,
                                    )
                                SidebarTab.ALERTS ->
                                    AlertsSection(
                                        settings = settings,
                                        hasNotificationPermission = hasNotificationPermission,
                                        onRequestNotificationPermission =
                                            onRequestNotificationPermission,
                                        onRigReadyChanged = onRigReadyChanged,
                                        onAfkWarningChanged = onAfkWarningChanged,
                                        onAutoRefocusChanged = onAutoRefocusChanged,
                                        onAutoMuteChanged = onAutoMuteChanged,
                                        onSendTestNotification = onSendTestNotification,
                                    )
                                SidebarTab.SYSTEM ->
                                    SystemSection(
                                        settings = settings,
                                        capabilities = capabilities,
                                        supportsPip = supportsPip,
                                        onFullscreenChanged = onFullscreenChanged,
                                        onKeepScreenOnChanged = onKeepScreenOnChanged,
                                        onQuickBarChanged = onQuickBarChanged,
                                        onOrientationSelected = onOrientationSelected,
                                        onEnterPip = onEnterPip,
                                        onResetDefaults = onResetDefaults,
                                    )
                            }
                        }
                    }

                    if (!isLeft) {
                        Box(
                            modifier =
                                Modifier.width(4.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}
