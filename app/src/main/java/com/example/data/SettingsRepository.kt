package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AccentPreset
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.infinityDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "geforce_infinity_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val RESOLUTION = stringPreferencesKey("stream_resolution")
        val FPS = stringPreferencesKey("stream_fps")
        val UA_PRESET = stringPreferencesKey("ua_preset")
        val CUSTOM_UA = stringPreferencesKey("custom_ua")
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val SIDEBAR_SIDE = stringPreferencesKey("sidebar_side")
        val FLOATING_OPACITY = floatPreferencesKey("floating_button_opacity")
        val RIG_READY_NOTIFICATIONS = booleanPreferencesKey("rig_ready_notifications")
        val AFK_WARNING_NOTIFICATIONS = booleanPreferencesKey("afk_warning_notifications")
        val AUTO_REFOCUS_ALERT = booleanPreferencesKey("auto_refocus_alert")
        val AUTO_MUTE_UNFOCUS = booleanPreferencesKey("auto_mute_unfocus")
        val FULLSCREEN_IMMERSIVE = booleanPreferencesKey("fullscreen_immersive")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val SHOW_QUICK_ACTION_BAR = booleanPreferencesKey("show_quick_action_bar")

        // Recorder Keys
        val REC_RESOLUTION = stringPreferencesKey("rec_resolution")
        val REC_FPS = stringPreferencesKey("rec_fps")
        val REC_BITRATE = stringPreferencesKey("rec_bitrate")
        val CAPTURE_MIC = booleanPreferencesKey("rec_capture_mic")
        val MIC_VOLUME = floatPreferencesKey("rec_mic_volume")
        val MIC_NOISE_SUPPRESSION = booleanPreferencesKey("rec_mic_noise_suppression")
        val MIC_ECHO_CANCELLATION = booleanPreferencesKey("rec_mic_echo_cancellation")
        val CAPTURE_INTERNAL_AUDIO = booleanPreferencesKey("rec_capture_internal_audio")
        val INTERNAL_AUDIO_VOLUME = floatPreferencesKey("rec_internal_audio_volume")
    }

    val settingsFlow: Flow<InfinitySettings> =
        context.infinityDataStore.data.map { prefs ->
            InfinitySettings(
                resolution = enumOrDefault(prefs[Keys.RESOLUTION], StreamResolution.QHD_1440P),
                fps = enumOrDefault(prefs[Keys.FPS], StreamFps.FPS_120),
                userAgentPreset = enumOrDefault(prefs[Keys.UA_PRESET], UserAgentPreset.LINUX_CHROME),
                customUserAgent = prefs[Keys.CUSTOM_UA].orEmpty(),
                themePreset = enumOrDefault(prefs[Keys.THEME_PRESET], InfinityThemePreset.INFINITY_DARK),
                accentPreset = enumOrDefault(prefs[Keys.ACCENT_PRESET], AccentPreset.NVIDIA_GREEN),
                customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: "#76B900",
                sidebarSide = enumOrDefault(prefs[Keys.SIDEBAR_SIDE], SidebarSide.LEFT),
                floatingButtonOpacity = (prefs[Keys.FLOATING_OPACITY] ?: 0.85f).coerceIn(0.25f, 1.0f),
                rigReadyNotifications = prefs[Keys.RIG_READY_NOTIFICATIONS] ?: true,
                afkWarningNotifications = prefs[Keys.AFK_WARNING_NOTIFICATIONS] ?: true,
                autoRefocusAlert = prefs[Keys.AUTO_REFOCUS_ALERT] ?: true,
                autoMuteOnUnfocus = prefs[Keys.AUTO_MUTE_UNFOCUS] ?: true,
                fullscreenImmersive = prefs[Keys.FULLSCREEN_IMMERSIVE] ?: true,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                orientationMode = enumOrDefault(prefs[Keys.ORIENTATION_MODE], OrientationMode.AUTO),
                showQuickActionBar = prefs[Keys.SHOW_QUICK_ACTION_BAR] ?: false,
                recordingResolution =
                    enumOrDefault(prefs[Keys.REC_RESOLUTION], RecordingResolution.FHD_1080P),
                recordingFps = enumOrDefault(prefs[Keys.REC_FPS], RecordingFps.FPS_60),
                recordingBitrate =
                    enumOrDefault(prefs[Keys.REC_BITRATE], RecordingBitrate.MBPS_14),
                captureMicrophone = prefs[Keys.CAPTURE_MIC] ?: true,
                micVolume = (prefs[Keys.MIC_VOLUME] ?: 1.0f).coerceIn(0f, 2.0f),
                micNoiseSuppression = prefs[Keys.MIC_NOISE_SUPPRESSION] ?: true,
                micEchoCancellation = prefs[Keys.MIC_ECHO_CANCELLATION] ?: true,
                captureInternalAudio = prefs[Keys.CAPTURE_INTERNAL_AUDIO] ?: true,
                internalAudioVolume =
                    (prefs[Keys.INTERNAL_AUDIO_VOLUME] ?: 1.0f).coerceIn(0f, 2.0f),
            )
        }

    suspend fun setResolution(resolution: StreamResolution) {
        context.infinityDataStore.edit { it[Keys.RESOLUTION] = resolution.name }
    }

    suspend fun setFps(fps: StreamFps) {
        context.infinityDataStore.edit { it[Keys.FPS] = fps.name }
    }

    suspend fun setUserAgentPreset(preset: UserAgentPreset) {
        context.infinityDataStore.edit { it[Keys.UA_PRESET] = preset.name }
    }

    suspend fun setCustomUserAgent(userAgent: String) {
        context.infinityDataStore.edit { it[Keys.CUSTOM_UA] = userAgent.trim() }
    }

    suspend fun setThemePreset(preset: InfinityThemePreset) {
        context.infinityDataStore.edit { it[Keys.THEME_PRESET] = preset.name }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.infinityDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setCustomAccentHex(hex: String) {
        context.infinityDataStore.edit { it[Keys.CUSTOM_ACCENT_HEX] = normalizeHexInput(hex) }
    }

    suspend fun setSidebarSide(side: SidebarSide) {
        context.infinityDataStore.edit { it[Keys.SIDEBAR_SIDE] = side.name }
    }

    suspend fun setFloatingButtonOpacity(opacity: Float) {
        context.infinityDataStore.edit { it[Keys.FLOATING_OPACITY] = opacity.coerceIn(0.25f, 1.0f) }
    }

    suspend fun setRigReadyNotifications(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.RIG_READY_NOTIFICATIONS] = enabled }
    }

    suspend fun setAfkWarningNotifications(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.AFK_WARNING_NOTIFICATIONS] = enabled }
    }

    suspend fun setAutoRefocusAlert(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.AUTO_REFOCUS_ALERT] = enabled }
    }

    suspend fun setAutoMuteOnUnfocus(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.AUTO_MUTE_UNFOCUS] = enabled }
    }

    suspend fun setFullscreenImmersive(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.FULLSCREEN_IMMERSIVE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setOrientationMode(mode: OrientationMode) {
        context.infinityDataStore.edit { it[Keys.ORIENTATION_MODE] = mode.name }
    }

    suspend fun setShowQuickActionBar(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.SHOW_QUICK_ACTION_BAR] = enabled }
    }

    suspend fun setRecordingResolution(resolution: RecordingResolution) {
        context.infinityDataStore.edit { it[Keys.REC_RESOLUTION] = resolution.name }
    }

    suspend fun setRecordingFps(fps: RecordingFps) {
        context.infinityDataStore.edit { it[Keys.REC_FPS] = fps.name }
    }

    suspend fun setRecordingBitrate(bitrate: RecordingBitrate) {
        context.infinityDataStore.edit { it[Keys.REC_BITRATE] = bitrate.name }
    }

    suspend fun setCaptureMicrophone(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.CAPTURE_MIC] = enabled }
    }

    suspend fun setMicVolume(volume: Float) {
        context.infinityDataStore.edit { it[Keys.MIC_VOLUME] = volume.coerceIn(0f, 2.0f) }
    }

    suspend fun setMicNoiseSuppression(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.MIC_NOISE_SUPPRESSION] = enabled }
    }

    suspend fun setMicEchoCancellation(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.MIC_ECHO_CANCELLATION] = enabled }
    }

    suspend fun setCaptureInternalAudio(enabled: Boolean) {
        context.infinityDataStore.edit { it[Keys.CAPTURE_INTERNAL_AUDIO] = enabled }
    }

    suspend fun setInternalAudioVolume(volume: Float) {
        context.infinityDataStore.edit { it[Keys.INTERNAL_AUDIO_VOLUME] = volume.coerceIn(0f, 2.0f) }
    }

    suspend fun resetToDefaults() {
        context.infinityDataStore.edit { it.clear() }
    }

    companion object {
        private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
        }

        fun resolveEffectiveUserAgent(
            preset: UserAgentPreset,
            customUa: String,
            systemDefaultUa: String,
        ): String {
            return when (preset) {
                UserAgentPreset.ANDROID_DEFAULT -> systemDefaultUa
                UserAgentPreset.CUSTOM -> customUa.trim().ifBlank { systemDefaultUa }
                else -> preset.userAgentString
            }
        }

        fun normalizeHexInput(input: String): String {
            val cleaned = input.trim().removePrefix("#").uppercase().filter {
                it in '0'..'9' || it in 'A'..'F'
            }
            return "#${cleaned.take(6)}"
        }

        fun parseAccentColorLong(preset: AccentPreset, customHex: String): Long {
            if (preset != AccentPreset.CUSTOM) return preset.colorHex
            val hexDigits = customHex.trim().removePrefix("#")
            if (hexDigits.length == 6) {
                val parsed = hexDigits.toLongOrNull(16)
                if (parsed != null) return 0xFF000000L or parsed
            }
            return AccentPreset.NVIDIA_GREEN.colorHex
        }
    }
}
