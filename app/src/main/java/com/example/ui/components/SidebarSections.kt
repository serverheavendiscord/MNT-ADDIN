package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SettingsRepository
import com.example.model.AccentPreset
import com.example.model.DeviceCapabilities
import com.example.model.InfinitySettings
import com.example.model.InfinityThemePreset
import com.example.model.OrientationMode
import com.example.model.SidebarSide
import com.example.model.StreamFps
import com.example.model.StreamResolution
import com.example.model.UserAgentPreset
import com.example.ui.WebStreamUiState
import kotlin.math.roundToInt

@Composable
internal fun SidebarCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun SelectableOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val borderColor =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val bgColor =
        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 4.dp)
                .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreamSection(
    settings: InfinitySettings,
    capabilities: DeviceCapabilities,
    webState: WebStreamUiState,
    onResolutionSelected: (StreamResolution) -> Unit,
    onFpsSelected: (StreamFps) -> Unit,
    onUserAgentPresetSelected: (UserAgentPreset) -> Unit,
    onCustomUserAgentChanged: (String) -> Unit,
    onApplyAndReload: () -> Unit,
    onClearCache: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Quick Telemetry Strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${settings.resolution.shortLabel} • ${settings.fps.fps} FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text =
                            "Display: ${capabilities.physicalWidth}×${capabilities.physicalHeight} @ ${capabilities.maxRefreshRateHz}Hz",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Gamepad,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${capabilities.connectedControllers.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Resolution Card
        SidebarCard(
            title = "Stream Resolution",
            subtitle = "Overrides browser viewport capabilities for GeForce NOW",
        ) {
            StreamResolution.entries.forEach { res ->
                SelectableOptionRow(
                    title = res.label,
                    subtitle = res.description,
                    selected = settings.resolution == res,
                    tag = "res_${res.name.lowercase()}",
                    onClick = { onResolutionSelected(res) },
                )
            }
        }

        // FPS Card
        SidebarCard(
            title = "Frame Rate Target",
            subtitle =
                if (!capabilities.supports120Hz && settings.fps == StreamFps.FPS_120) {
                    "Note: Hardware display max is ${capabilities.maxRefreshRateHz}Hz"
                } else {
                    "120 FPS requires GFN Ultimate & 120Hz display"
                },
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StreamFps.entries.forEach { fpsOption ->
                    val selected = settings.fps == fpsOption
                    Surface(
                        modifier =
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .clickable { onFpsSelected(fpsOption) }
                                .testTag("fps_${fpsOption.fps}"),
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
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // User-Agent Card
        SidebarCard(
            title = "User-Agent Preset",
            subtitle = "Use Desktop Chrome to unlock 1440p and 120 FPS in GFN web",
        ) {
            UserAgentPreset.entries.forEach { preset ->
                SelectableOptionRow(
                    title = preset.label,
                    subtitle = preset.description,
                    selected = settings.userAgentPreset == preset,
                    tag = "ua_${preset.name.lowercase()}",
                    onClick = { onUserAgentPresetSelected(preset) },
                )
            }

            if (settings.userAgentPreset == UserAgentPreset.CUSTOM) {
                OutlinedTextField(
                    value = settings.customUserAgent,
                    onValueChange = onCustomUserAgentChanged,
                    label = { Text("Custom User-Agent String") },
                    placeholder = { Text("Mozilla/5.0 ...") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().testTag("custom_ua_input"),
                )
            }
        }

        if (webState.pendingReloadHint) {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Reload GeForce NOW below to apply updated stream/User-Agent overrides.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Button(
            onClick = onApplyAndReload,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("apply_reload_gfn_button"),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_reload_stream))
        }

        OutlinedButton(
            onClick = onClearCache,
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("clear_cache_button"),
        ) {
            Icon(
                Icons.Rounded.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Clear Web Cache & Reload")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSection(
    settings: InfinitySettings,
    onThemeSelected: (InfinityThemePreset) -> Unit,
    onAccentSelected: (AccentPreset) -> Unit,
    onCustomHexChanged: (String) -> Unit,
    onSidebarSideSelected: (SidebarSide) -> Unit,
    onFloatingOpacityChanged: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SidebarCard(
            title = "Interface Theme",
            subtitle = "SteamOS-inspired GeForce Infinity surfaces",
        ) {
            InfinityThemePreset.entries.forEach { theme ->
                SelectableOptionRow(
                    title = theme.label,
                    selected = settings.themePreset == theme,
                    tag = "theme_${theme.name.lowercase()}",
                    onClick = { onThemeSelected(theme) },
                )
            }
        }

        SidebarCard(
            title = "Accent Color",
            subtitle = "Applies instantly across sidebar, indicators, and focus highlights",
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AccentPreset.entries.forEach { preset ->
                    val isSelected = settings.accentPreset == preset
                    val swatchColor =
                        Color(
                            SettingsRepository.parseAccentColorLong(
                                preset,
                                settings.customAccentHex,
                            )
                        )
                    Row(
                        modifier =
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) swatchColor.copy(alpha = 0.20f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.5.dp,
                                    if (isSelected) swatchColor
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onAccentSelected(preset) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("accent_${preset.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier.size(16.dp).clip(CircleShape).background(swatchColor)
                        )
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (settings.accentPreset == AccentPreset.CUSTOM) {
                OutlinedTextField(
                    value = settings.customAccentHex,
                    onValueChange = onCustomHexChanged,
                    label = { Text("Custom Hex Color (#RRGGBB)") },
                    placeholder = { Text("#76B900") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth().testTag("custom_accent_hex_input"),
                )
            }
        }

        SidebarCard(title = "Sidebar Layout") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SidebarSide.entries.forEach { side ->
                    val selected = settings.sidebarSide == side
                    Surface(
                        modifier =
                            Modifier.weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSidebarSideSelected(side) }
                                .testTag("sidebar_side_${side.name.lowercase()}"),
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
                            text = side.label,
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Floating Trigger Opacity: ${(settings.floatingButtonOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = settings.floatingButtonOpacity,
                onValueChange = onFloatingOpacityChanged,
                valueRange = 0.25f..1.0f,
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        }
    }
}

@Composable
fun AlertsSection(
    settings: InfinitySettings,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRigReadyChanged: (Boolean) -> Unit,
    onAfkWarningChanged: (Boolean) -> Unit,
    onAutoRefocusChanged: (Boolean) -> Unit,
    onAutoMuteChanged: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "Notification permission required on Android 13+",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Button(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.fillMaxWidth().testTag("grant_notifications_button"),
                    ) {
                        Text("Grant Notification Permission")
                    }
                }
            }
        }

        SidebarCard(
            title = "Smart Notifications & Focus",
            subtitle = "Monitors GeForce NOW queue & inactivity state",
        ) {
            ToggleSettingRow(
                title = "Rig-Ready Notifications",
                subtitle = "Alert when your cloud gaming rig finishes queuing while in background",
                checked = settings.rigReadyNotifications,
                tag = "toggle_rig_ready",
                onCheckedChange = onRigReadyChanged,
            )
            ToggleSettingRow(
                title = "Inactivity / AFK Warning",
                subtitle = "Warn before NVIDIA disconnects an idle session",
                checked = settings.afkWarningNotifications,
                tag = "toggle_afk_warning",
                onCheckedChange = onAfkWarningChanged,
            )
            ToggleSettingRow(
                title = "High-Priority Return Alert",
                subtitle =
                    "Android adaptation of desktop Autofocus: triggers heads-up tap-to-return alert",
                checked = settings.autoRefocusAlert,
                tag = "toggle_auto_refocus",
                onCheckedChange = onAutoRefocusChanged,
            )
            ToggleSettingRow(
                title = "Automute on Unfocus",
                subtitle = "Mutes game audio automatically when switching apps or locking screen",
                checked = settings.autoMuteOnUnfocus,
                tag = "toggle_auto_mute",
                onCheckedChange = onAutoMuteChanged,
            )
        }

        OutlinedButton(
            onClick = onSendTestNotification,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_notification_button"),
        ) {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Send Test Notification")
        }
    }
}

@Composable
fun SystemSection(
    settings: InfinitySettings,
    capabilities: DeviceCapabilities,
    supportsPip: Boolean,
    onFullscreenChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onQuickBarChanged: (Boolean) -> Unit,
    onOrientationSelected: (OrientationMode) -> Unit,
    onEnterPip: () -> Unit,
    onResetDefaults: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SidebarCard(title = "Display & Controls") {
            ToggleSettingRow(
                title = "Fullscreen Immersive Mode",
                subtitle = "Hides Android status and navigation bars during gameplay",
                checked = settings.fullscreenImmersive,
                tag = "toggle_fullscreen",
                onCheckedChange = onFullscreenChanged,
            )
            ToggleSettingRow(
                title = "Keep Screen On",
                subtitle = "Prevents display sleep during controller sessions",
                checked = settings.keepScreenOn,
                tag = "toggle_keep_screen_on",
                onCheckedChange = onKeepScreenOnChanged,
            )
            ToggleSettingRow(
                title = "Touch Quick Action Bar",
                subtitle = "Show floating Back, Reload, Mute & PiP controls",
                checked = settings.showQuickActionBar,
                tag = "toggle_quick_action_bar",
                onCheckedChange = onQuickBarChanged,
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "Screen Orientation",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OrientationMode.entries.forEach { mode ->
                SelectableOptionRow(
                    title = mode.label,
                    selected = settings.orientationMode == mode,
                    tag = "orientation_${mode.name.lowercase()}",
                    onClick = { onOrientationSelected(mode) },
                )
            }

            if (supportsPip) {
                OutlinedButton(
                    onClick = onEnterPip,
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("enter_pip_button"),
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Enter Picture-in-Picture")
                }
            }
        }

        SidebarCard(
            title = "Device & Gamepad Telemetry",
            subtitle = "${capabilities.androidVersionLabel} • ABIs: ${capabilities.abiList.joinToString()}",
        ) {
            Text(
                text =
                    "Display: ${capabilities.physicalWidth}×${capabilities.physicalHeight} (Current ${capabilities.currentRefreshRateHz}Hz / Max ${capabilities.maxRefreshRateHz}Hz)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (capabilities.connectedControllers.isEmpty()) {
                Text(
                    text = "No Bluetooth or USB game controller detected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                capabilities.connectedControllers.forEach { controller ->
                    Text(
                        text = "• ${controller.name} (VID:${controller.vendorId} PID:${controller.productId})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        SidebarCard(
            title = "Android Platform Notes",
            subtitle = "Transparent differences vs Desktop Electron",
        ) {
            Text(
                text =
                    "• Discord Rich Presence: Unsupported on Android because Discord Mobile does not provide a local IPC socket (discord-ipc).\n" +
                        "• Auto-Focus: Android 10+ restricts background apps from stealing focus; enabled as high-priority return notifications + PiP.\n" +
                        "• 1440p / 120 FPS: Browser capability spoofed via Desktop Chrome UA; final stream output depends on your GFN tier & display Hz.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedButton(
            onClick = onResetDefaults,
            modifier = Modifier.fillMaxWidth().height(46.dp).testTag("reset_defaults_button"),
        ) {
            Icon(
                Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Reset Settings to Defaults")
        }
    }
}
