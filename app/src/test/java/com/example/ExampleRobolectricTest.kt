package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsRepository
import com.example.model.AccentPreset
import com.example.model.DeviceCapabilities
import com.example.model.InfinitySettings
import com.example.model.StreamFps
import com.example.model.StreamResolution
import com.example.model.UserAgentPreset
import com.example.recorder.RecorderState
import com.example.ui.SidebarTab
import com.example.ui.WebStreamUiState
import com.example.ui.components.InfinitySidebarOverlay
import com.example.ui.theme.GeForceInfinityTheme
import com.example.webview.InfinityBridgeScript
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `app name matches GeForce Infinity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("GeForce Infinity", context.getString(R.string.app_name))
    }

    @Test
    fun `user agent and accent color helpers resolve accurately`() {
        val systemDefault = "Mozilla/5.0 (Linux; Android 14) Chrome/120.0 Mobile"
        assertEquals(
            UserAgentPreset.LINUX_CHROME.userAgentString,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.LINUX_CHROME,
                "",
                systemDefault,
            ),
        )
        assertEquals(
            systemDefault,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.ANDROID_DEFAULT,
                "",
                systemDefault,
            ),
        )
        assertEquals(
            "MyCustomUA/1.0",
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.CUSTOM,
                "MyCustomUA/1.0",
                systemDefault,
            ),
        )

        assertEquals("#00E5FF", SettingsRepository.normalizeHexInput("00e5ff"))
        assertEquals(
            0xFF00E5FF,
            SettingsRepository.parseAccentColorLong(AccentPreset.CUSTOM, "#00E5FF"),
        )
    }

    @Test
    fun `settings repository persists updates across reads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)
        repo.resetToDefaults()
        repo.setResolution(StreamResolution.FHD_1080P)
        repo.setFps(StreamFps.FPS_90)
        repo.setUserAgentPreset(UserAgentPreset.WINDOWS_EDGE)
        repo.setAccentPreset(AccentPreset.INFINITY_CYAN)
        repo.setAutoMuteOnUnfocus(false)

        val saved = repo.settingsFlow.first()
        assertEquals(StreamResolution.FHD_1080P, saved.resolution)
        assertEquals(StreamFps.FPS_90, saved.fps)
        assertEquals(UserAgentPreset.WINDOWS_EDGE, saved.userAgentPreset)
        assertEquals(AccentPreset.INFINITY_CYAN, saved.accentPreset)
        assertFalse(saved.autoMuteOnUnfocus)
    }

    @Test
    fun `bridge script validates trusted hosts and encodes 1440p 120fps`() {
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("play.geforcenow.com"))
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("login.nvidia.com"))
        assertFalse(InfinityBridgeScript.isTrustedGeForceHost("evil.example.com"))

        val script =
            InfinityBridgeScript.buildBootstrapScript(
                InfinitySettings(
                    resolution = StreamResolution.QHD_1440P,
                    fps = StreamFps.FPS_120,
                )
            )
        assertTrue(script.contains("width: 2560"))
        assertTrue(script.contains("height: 1440"))
        assertTrue(script.contains("fps: 120"))
        assertTrue(script.contains("overrideScreen: true"))
    }

    @Test
    fun `sidebar renders recorder tab and dispatches resolution selection`() {
        var selectedResolution = StreamResolution.NATIVE
        var activeTab = SidebarTab.STREAM

        composeTestRule.setContent {
            GeForceInfinityTheme {
                InfinitySidebarOverlay(
                    isOpen = true,
                    selectedTab = activeTab,
                    settings = InfinitySettings(resolution = selectedResolution),
                    capabilities =
                        DeviceCapabilities(
                            physicalWidth = 1440,
                            physicalHeight = 3120,
                            maxRefreshRateHz = 120,
                        ),
                    webState = WebStreamUiState(),
                    recorderState = RecorderState(),
                    savedRecordings = emptyList(),
                    hasNotificationPermission = true,
                    supportsPip = true,
                    onClose = {},
                    onSelectTab = { activeTab = it },
                    onResolutionSelected = { selectedResolution = it },
                    onFpsSelected = {},
                    onUserAgentPresetSelected = {},
                    onCustomUserAgentChanged = {},
                    onApplyAndReload = {},
                    onClearCache = {},
                    onStartRecording = {},
                    onPauseOrResumeRecording = {},
                    onStopRecording = {},
                    onRecordingResolutionSelected = {},
                    onRecordingFpsSelected = {},
                    onRecordingBitrateSelected = {},
                    onCaptureMicChanged = {},
                    onMicVolumeChanged = {},
                    onMicNoiseSuppressionChanged = {},
                    onMicEchoCancellationChanged = {},
                    onCaptureInternalAudioChanged = {},
                    onInternalAudioVolumeChanged = {},
                    onRefreshRecordings = {},
                    onPreviewRecording = {},
                    onOpenRecordingInGallery = {},
                    onThemeSelected = {},
                    onAccentSelected = {},
                    onCustomHexChanged = {},
                    onSidebarSideSelected = {},
                    onFloatingOpacityChanged = {},
                    onRequestNotificationPermission = {},
                    onRigReadyChanged = {},
                    onAfkWarningChanged = {},
                    onAutoRefocusChanged = {},
                    onAutoMuteChanged = {},
                    onSendTestNotification = {},
                    onFullscreenChanged = {},
                    onKeepScreenOnChanged = {},
                    onQuickBarChanged = {},
                    onOrientationSelected = {},
                    onEnterPip = {},
                    onResetDefaults = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("infinity_sidebar_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("GEFORCE INFINITY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("res_qhd_1440p").performClick()
        assertEquals(StreamResolution.QHD_1440P, selectedResolution)

        composeTestRule.onNodeWithTag("sidebar_tab_recorder").performClick()
        assertEquals(SidebarTab.RECORDER, activeTab)
    }
}
