package com.example.model

enum class StreamResolution(
    val label: String,
    val shortLabel: String,
    val width: Int,
    val height: Int,
    val description: String,
) {
    NATIVE("Auto / Native", "Auto", 0, 0, "Uses your Android device viewport"),
    HD_720P("720p HD (1280×720)", "720p", 1280, 720, "Lower bandwidth & latency"),
    FHD_1080P("1080p FHD (1920×1080)", "1080p", 1920, 1080, "Standard Full HD stream"),
    QHD_1440P(
        "1440p / 2K (2560×1440)",
        "1440p",
        2560,
        1440,
        "Requires GFN Performance/Ultimate & Desktop Chrome UA",
    ),
}

enum class StreamFps(val label: String, val fps: Int, val description: String) {
    FPS_30("30 FPS", 30, "Battery & data saver"),
    FPS_60("60 FPS", 60, "Standard smooth gameplay"),
    FPS_90("90 FPS", 90, "High refresh (if display ≥90Hz)"),
    FPS_120("120 FPS", 120, "Requires GFN Ultimate & 120Hz display"),
}

enum class RecordingResolution(
    val label: String,
    val shortLabel: String,
    val longEdge: Int,
    val shortEdge: Int,
) {
    HD_720P("720p HD", "720p", 1280, 720),
    FHD_1080P("1080p Full HD", "1080p", 1920, 1080),
}

enum class RecordingFps(val label: String, val fps: Int) {
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60),
}

enum class RecordingBitrate(val label: String, val bps: Int) {
    MBPS_6("6 Mbps (Compact)", 6_000_000),
    MBPS_10("10 Mbps (Balanced)", 10_000_000),
    MBPS_14("14 Mbps (High)", 14_000_000),
    MBPS_20("20 Mbps (Ultra)", 20_000_000),
}

enum class UserAgentPreset(
    val label: String,
    val userAgentString: String,
    val description: String,
) {
    LINUX_CHROME(
        label = "Desktop Chrome (Recommended)",
        userAgentString =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        description = "Matches GeForce Infinity desktop default to unlock 1440p & 120 FPS",
    ),
    WINDOWS_CHROME(
        label = "Windows Chrome",
        userAgentString =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
        description = "Spoofs Windows 10/11 Chrome 131 desktop browser",
    ),
    WINDOWS_EDGE(
        label = "Windows Edge",
        userAgentString =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0",
        description = "Spoofs Microsoft Edge desktop browser",
    ),
    ANDROID_DEFAULT(
        label = "Android WebView Default",
        userAgentString = "",
        description = "Uses system Android Chromium User-Agent (may restrict web stream tiers)",
    ),
    CUSTOM(
        label = "Custom User-Agent",
        userAgentString = "",
        description = "Provide any custom User-Agent string",
    ),
}

enum class InfinityThemePreset(
    val label: String,
    val backgroundHex: Long,
    val surfaceHex: Long,
    val surfaceVariantHex: Long,
) {
    INFINITY_DARK("Infinity Dark", 0xFF0B0E14, 0xFF131924, 0xFF1C2433),
    AMOLED_BLACK("AMOLED Pitch", 0xFF000000, 0xFF0A0D12, 0xFF141922),
    STEAM_SLATE("Steam Slate", 0xFF0E141B, 0xFF171F2A, 0xFF222D3D),
}

enum class AccentPreset(val label: String, val colorHex: Long) {
    NVIDIA_GREEN("NVIDIA Green", 0xFF76B900),
    INFINITY_CYAN("Infinity Cyan", 0xFF00E5FF),
    ELECTRIC_VIOLET("Electric Violet", 0xFF8B5CF6),
    CRIMSON_PULSE("Crimson Pulse", 0xFFF43F5E),
    SOLAR_AMBER("Solar Amber", 0xFFF59E0B),
    CUSTOM("Custom Hex", 0xFF76B900),
}

enum class OrientationMode(val label: String) {
    AUTO("Auto Rotate"),
    LANDSCAPE("Landscape (Gaming)"),
    PORTRAIT("Portrait"),
}

enum class SidebarSide(val label: String) {
    LEFT("Left Edge"),
    RIGHT("Right Edge"),
}

data class InfinitySettings(
    val resolution: StreamResolution = StreamResolution.QHD_1440P,
    val fps: StreamFps = StreamFps.FPS_120,
    val userAgentPreset: UserAgentPreset = UserAgentPreset.LINUX_CHROME,
    val customUserAgent: String = "",
    val themePreset: InfinityThemePreset = InfinityThemePreset.INFINITY_DARK,
    val accentPreset: AccentPreset = AccentPreset.NVIDIA_GREEN,
    val customAccentHex: String = "#76B900",
    val sidebarSide: SidebarSide = SidebarSide.LEFT,
    val floatingButtonOpacity: Float = 0.85f,
    val rigReadyNotifications: Boolean = true,
    val afkWarningNotifications: Boolean = true,
    val autoRefocusAlert: Boolean = true,
    val autoMuteOnUnfocus: Boolean = true,
    val fullscreenImmersive: Boolean = true,
    val keepScreenOn: Boolean = true,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val showQuickActionBar: Boolean = false,
    // Screen Recorder preferences
    val recordingResolution: RecordingResolution = RecordingResolution.FHD_1080P,
    val recordingFps: RecordingFps = RecordingFps.FPS_60,
    val recordingBitrate: RecordingBitrate = RecordingBitrate.MBPS_14,
    val captureMicrophone: Boolean = true,
    val micVolume: Float = 1.0f,
    val micNoiseSuppression: Boolean = true,
    val micEchoCancellation: Boolean = true,
    val captureInternalAudio: Boolean = true,
    val internalAudioVolume: Float = 1.0f,
)

data class ControllerInfo(
    val id: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
)

data class DeviceCapabilities(
    val physicalWidth: Int = 1080,
    val physicalHeight: Int = 2400,
    val currentRefreshRateHz: Int = 60,
    val maxRefreshRateHz: Int = 60,
    val androidVersionLabel: String = "Android",
    val abiList: List<String> = emptyList(),
    val connectedControllers: List<ControllerInfo> = emptyList(),
) {
    val supports120Hz: Boolean
        get() = maxRefreshRateHz >= 115

    val supports1440pNative: Boolean
        get() = maxOf(physicalWidth, physicalHeight) >= 2560 && minOf(physicalWidth, physicalHeight) >= 1440
}
