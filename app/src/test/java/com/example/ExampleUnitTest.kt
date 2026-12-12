package com.example

import com.example.data.SettingsRepository
import com.example.model.AccentPreset
import com.example.model.DeviceCapabilities
import com.example.model.InfinitySettings
import com.example.model.RecordingResolution
import com.example.model.StreamFps
import com.example.model.StreamResolution
import com.example.model.UserAgentPreset
import com.example.recorder.AudioMixerMath
import com.example.recorder.MAX_RECORDING_SECONDS
import com.example.recorder.RecorderMath
import com.example.recorder.RecordingsRepository
import com.example.recorder.SyncClock
import com.example.ui.WebStreamUiState
import com.example.webview.InfinityBridgeScript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `user agent resolution matches presets and custom fallback`() {
        val defaultUa = "Mozilla/5.0 (Linux; Android 14) Chrome/120.0 Mobile"

        assertEquals(
            UserAgentPreset.LINUX_CHROME.userAgentString,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.LINUX_CHROME,
                "",
                defaultUa,
            ),
        )
        assertEquals(
            UserAgentPreset.WINDOWS_EDGE.userAgentString,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.WINDOWS_EDGE,
                "",
                defaultUa,
            ),
        )
        assertEquals(
            defaultUa,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.ANDROID_DEFAULT,
                "ignored",
                defaultUa,
            ),
        )
        assertEquals(
            "CustomGamingClient/2.0",
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.CUSTOM,
                "  CustomGamingClient/2.0  ",
                defaultUa,
            ),
        )
        assertEquals(
            defaultUa,
            SettingsRepository.resolveEffectiveUserAgent(
                UserAgentPreset.CUSTOM,
                "   ",
                defaultUa,
            ),
        )
    }

    @Test
    fun `hex normalization and accent parsing handle valid and invalid inputs`() {
        assertEquals("#00E5FF", SettingsRepository.normalizeHexInput("00e5ff"))
        assertEquals("#76B900", SettingsRepository.normalizeHexInput(" #76b900xyz "))
        assertEquals(
            0xFF00E5FF,
            SettingsRepository.parseAccentColorLong(AccentPreset.CUSTOM, "#00E5FF"),
        )
        assertEquals(
            AccentPreset.NVIDIA_GREEN.colorHex,
            SettingsRepository.parseAccentColorLong(AccentPreset.CUSTOM, "#12"),
        )
        assertEquals(
            AccentPreset.ELECTRIC_VIOLET.colorHex,
            SettingsRepository.parseAccentColorLong(AccentPreset.ELECTRIC_VIOLET, "#000000"),
        )
    }

    @Test
    fun `bridge script validates trusted nvidia and geforce hosts only`() {
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("play.geforcenow.com"))
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("eu.geforcenow.com"))
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("accounts.nvgs.nvidia.com"))
        assertTrue(InfinityBridgeScript.isTrustedGeForceHost("edge.nvidiagrid.net"))
        assertFalse(InfinityBridgeScript.isTrustedGeForceHost("geforcenow.evil.com"))
        assertFalse(InfinityBridgeScript.isTrustedGeForceHost(null))
        assertFalse(InfinityBridgeScript.isTrustedGeForceHost(""))
    }

    @Test
    fun `bootstrap script encodes 1440p 120fps and native mode accurately`() {
        val qhdScript =
            InfinityBridgeScript.buildBootstrapScript(
                InfinitySettings(
                    resolution = StreamResolution.QHD_1440P,
                    fps = StreamFps.FPS_120,
                )
            )
        assertTrue(qhdScript.contains("width: 2560"))
        assertTrue(qhdScript.contains("height: 1440"))
        assertTrue(qhdScript.contains("fps: 120"))
        assertTrue(qhdScript.contains("overrideScreen: true"))

        val nativeScript =
            InfinityBridgeScript.buildBootstrapScript(
                InfinitySettings(
                    resolution = StreamResolution.NATIVE,
                    fps = StreamFps.FPS_60,
                )
            )
        assertTrue(nativeScript.contains("overrideScreen: false"))
        assertTrue(nativeScript.contains("fps: 60"))
    }

    @Test
    fun `mute script and effective mute state track manual and unfocus flags`() {
        assertTrue(InfinityBridgeScript.buildMuteScript(true).contains("true"))
        assertTrue(InfinityBridgeScript.buildMuteScript(false).contains("false"))

        assertFalse(WebStreamUiState(isManualMuted = false, isAutoMutedByUnfocus = false).effectiveMuted)
        assertTrue(WebStreamUiState(isManualMuted = true, isAutoMutedByUnfocus = false).effectiveMuted)
        assertTrue(WebStreamUiState(isManualMuted = false, isAutoMutedByUnfocus = true).effectiveMuted)
    }

    @Test
    fun `device capabilities correctly evaluate 120hz and 1440p hardware thresholds`() {
        val lowSpec = DeviceCapabilities(physicalWidth = 1080, physicalHeight = 2400, maxRefreshRateHz = 60)
        assertFalse(lowSpec.supports120Hz)
        assertFalse(lowSpec.supports1440pNative)

        val highSpec = DeviceCapabilities(physicalWidth = 1440, physicalHeight = 3120, maxRefreshRateHz = 120)
        assertTrue(highSpec.supports120Hz)
        assertTrue(highSpec.supports1440pNative)
    }

    @Test
    fun `audio mixer mixes mic and internal audio with independent gains and soft clipping`() {
        val mic = shortArrayOf(4000, -4000, 30000)
        val internal = shortArrayOf(2000, 6000, -2000, -6000, 30000, -30000)
        val out = ShortArray(6)

        AudioMixerMath.mixMicAndInternal(
            micMono = mic,
            micFrames = 3,
            micGain = 1.0f,
            internalStereo = internal,
            internalFrames = 3,
            internalGain = 0.5f,
            outStereo = out,
            frameCount = 3,
        )

        // Frame 0: L = 2000*0.5 + 4000 = 5000, R = 6000*0.5 + 4000 = 7000
        assertEquals(5000.toShort(), out[0])
        assertEquals(7000.toShort(), out[1])

        // Frame 1: L = -2000*0.5 - 4000 = -5000, R = -6000*0.5 - 4000 = -7000
        assertEquals((-5000).toShort(), out[2])
        assertEquals((-7000).toShort(), out[3])

        // Frame 2: 15000 + 30000 = 45000 -> soft limited smoothly without wraparound <= 32767
        assertTrue(out[4] in 27500..32767)
    }

    @Test
    fun `recorder dimensions align to 16px multiples for H264 and format 30min max`() {
        val (wLand, hLand) =
            RecorderMath.computeVideoDimensions(2400, 1080, RecordingResolution.FHD_1080P)
        assertEquals(1920, wLand)
        assertEquals(0, hLand % 16)
        assertTrue(hLand in 840..900)

        val (wPort, hPort) =
            RecorderMath.computeVideoDimensions(1080, 2400, RecordingResolution.HD_720P)
        assertEquals(1280, hPort)
        assertEquals(0, wPort % 16)

        assertEquals(1800L, MAX_RECORDING_SECONDS)
        assertEquals("00:00", RecorderMath.formatDuration(0L))
        assertEquals("30:00", RecorderMath.formatDuration(MAX_RECORDING_SECONDS))
        assertEquals("14.5 MB", RecordingsRepository.formatFileSize((14.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `sync clock pauses and resumes cleanly without negative timestamps`() {
        val clock = SyncClock()
        clock.start()
        Thread.sleep(20)
        val t1 = clock.currentTimestampUs()
        assertTrue(t1 > 0L)

        clock.pause()
        assertTrue(clock.isPaused())
        val pausedT = clock.currentTimestampUs()
        Thread.sleep(30)
        val pausedT2 = clock.currentTimestampUs()
        assertTrue(kotlin.math.abs(pausedT2 - pausedT) < 5_000L)

        clock.resume()
        assertFalse(clock.isPaused())
        Thread.sleep(20)
        val resumedT = clock.currentTimestampUs()
        assertTrue(resumedT >= pausedT)
    }
}
