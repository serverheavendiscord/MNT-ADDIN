package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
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
import com.example.platform.DeviceCapabilitiesProvider
import com.example.platform.InfinityNotificationManager
import com.example.recorder.RecorderController
import com.example.recorder.RecorderState
import com.example.recorder.RecorderStatus
import com.example.recorder.RecordingsRepository
import com.example.recorder.SavedRecordingItem
import com.example.webview.InfinityBridgeScript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SidebarTab(val label: String) {
    STREAM("Stream"),
    RECORDER("Recorder"),
    RECORDINGS("Videos"),
    THEME("Theme"),
    ALERTS("Alerts"),
    SYSTEM("System"),
}

data class WebStreamUiState(
    val isLoading: Boolean = true,
    val loadProgress: Int = 0,
    val currentUrl: String = InfinityBridgeScript.GFN_HOME_URL,
    val sessionTitle: String = "GeForce NOW",
    val isStreamingActive: Boolean = false,
    val networkError: String? = null,
    val isOnline: Boolean = true,
    val isHtml5Fullscreen: Boolean = false,
    val isManualMuted: Boolean = false,
    val isAutoMutedByUnfocus: Boolean = false,
    val reloadNonce: Int = 0,
    val clearCacheNonce: Int = 0,
    val pendingReloadHint: Boolean = false,
    val statusMessage: String? = null,
) {
    val effectiveMuted: Boolean
        get() = isManualMuted || isAutoMutedByUnfocus
}

class InfinityViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository(application)
    private val capabilitiesProvider = DeviceCapabilitiesProvider(application)
    private val notificationManager = InfinityNotificationManager(application)
    private val recordingsRepo = RecordingsRepository(application)

    val settings: StateFlow<InfinitySettings> =
        settingsRepo.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = InfinitySettings(),
        )

    val recorderState: StateFlow<RecorderState> = RecorderController.state

    private val _savedRecordings = MutableStateFlow<List<SavedRecordingItem>>(emptyList())
    val savedRecordings: StateFlow<List<SavedRecordingItem>> = _savedRecordings.asStateFlow()

    private val _previewRecording = MutableStateFlow<SavedRecordingItem?>(null)
    val previewRecording: StateFlow<SavedRecordingItem?> = _previewRecording.asStateFlow()

    private val _capabilities = MutableStateFlow(capabilitiesProvider.readSnapshot())
    val capabilities: StateFlow<DeviceCapabilities> = _capabilities.asStateFlow()

    private val _webState = MutableStateFlow(WebStreamUiState())
    val webState: StateFlow<WebStreamUiState> = _webState.asStateFlow()

    private val _isSidebarOpen = MutableStateFlow(false)
    val isSidebarOpen: StateFlow<Boolean> = _isSidebarOpen.asStateFlow()

    private val _selectedTab = MutableStateFlow(SidebarTab.STREAM)
    val selectedTab: StateFlow<SidebarTab> = _selectedTab.asStateFlow()

    private var isAppInForeground = true
    private var unregisterControllerListener: (() -> Unit)? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        notificationManager.ensureChannel()
        unregisterControllerListener =
            capabilitiesProvider.registerControllerListener { controllers ->
                _capabilities.update { it.copy(connectedControllers = controllers) }
            }
        registerNetworkMonitor(application)
        refreshRecordings()

        viewModelScope.launch {
            var lastStatus = RecorderStatus.IDLE
            recorderState.collect { rec ->
                if (
                    (lastStatus == RecorderStatus.STOPPING ||
                        lastStatus == RecorderStatus.RECORDING ||
                        lastStatus == RecorderStatus.PAUSED) &&
                        rec.status == RecorderStatus.IDLE &&
                        rec.savedUri != null
                ) {
                    refreshRecordings()
                    _webState.update {
                        it.copy(
                            statusMessage =
                                rec.errorMessage
                                    ?: "Recording saved to Movies/GeForce Infinity"
                        )
                    }
                }
                lastStatus = rec.status
            }
        }
    }

    private fun registerNetworkMonitor(context: Context) {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            connectivityManager = cm
            if (cm != null) {
                val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
                val initiallyOnline =
                    activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                _webState.update { it.copy(isOnline = initiallyOnline) }

                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            _webState.update { it.copy(isOnline = true) }
                        }

                        override fun onLost(network: Network) {
                            _webState.update { it.copy(isOnline = false) }
                        }
                    }
                networkCallback = callback
                cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
            }
        } catch (_: Exception) {
        }
    }

    fun refreshCapabilities() {
        _capabilities.value = capabilitiesProvider.readSnapshot()
    }

    fun refreshRecordings() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { recordingsRepo.loadSavedRecordings() }
            _savedRecordings.value = list
        }
    }

    fun openRecordingPreview(item: SavedRecordingItem) {
        _previewRecording.value = item
    }

    fun closeRecordingPreview() {
        _previewRecording.value = null
    }

    fun openSidebar(tab: SidebarTab? = null) {
        if (tab != null) {
            _selectedTab.value = tab
            if (tab == SidebarTab.RECORDINGS) refreshRecordings()
        }
        _isSidebarOpen.value = true
    }

    fun closeSidebar() {
        _isSidebarOpen.value = false
    }

    fun toggleSidebar() {
        _isSidebarOpen.update { !it }
    }

    fun selectTab(tab: SidebarTab) {
        _selectedTab.value = tab
        if (tab == SidebarTab.RECORDINGS) {
            refreshRecordings()
        }
    }

    fun setResolution(resolution: StreamResolution) {
        viewModelScope.launch {
            settingsRepo.setResolution(resolution)
            _webState.update { it.copy(pendingReloadHint = true) }
        }
    }

    fun setFps(fps: StreamFps) {
        viewModelScope.launch {
            settingsRepo.setFps(fps)
            _webState.update { it.copy(pendingReloadHint = true) }
        }
    }

    fun setUserAgentPreset(preset: UserAgentPreset) {
        viewModelScope.launch {
            settingsRepo.setUserAgentPreset(preset)
            _webState.update { it.copy(pendingReloadHint = true) }
        }
    }

    fun setCustomUserAgent(ua: String) {
        viewModelScope.launch {
            settingsRepo.setCustomUserAgent(ua)
            _webState.update { it.copy(pendingReloadHint = true) }
        }
    }

    fun setThemePreset(preset: InfinityThemePreset) {
        viewModelScope.launch { settingsRepo.setThemePreset(preset) }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { settingsRepo.setAccentPreset(preset) }
    }

    fun setCustomAccentHex(hex: String) {
        viewModelScope.launch { settingsRepo.setCustomAccentHex(hex) }
    }

    fun setSidebarSide(side: SidebarSide) {
        viewModelScope.launch { settingsRepo.setSidebarSide(side) }
    }

    fun setFloatingButtonOpacity(opacity: Float) {
        viewModelScope.launch { settingsRepo.setFloatingButtonOpacity(opacity) }
    }

    fun setRigReadyNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setRigReadyNotifications(enabled) }
    }

    fun setAfkWarningNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAfkWarningNotifications(enabled) }
    }

    fun setAutoRefocusAlert(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoRefocusAlert(enabled) }
    }

    fun setAutoMuteOnUnfocus(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoMuteOnUnfocus(enabled)
            if (!enabled) {
                _webState.update { it.copy(isAutoMutedByUnfocus = false) }
            }
        }
    }

    fun setFullscreenImmersive(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setFullscreenImmersive(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepScreenOn(enabled) }
    }

    fun setOrientationMode(mode: OrientationMode) {
        viewModelScope.launch { settingsRepo.setOrientationMode(mode) }
    }

    fun setShowQuickActionBar(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowQuickActionBar(enabled) }
    }

    // Recorder settings
    fun setRecordingResolution(resolution: RecordingResolution) {
        viewModelScope.launch { settingsRepo.setRecordingResolution(resolution) }
    }

    fun setRecordingFps(fps: RecordingFps) {
        viewModelScope.launch { settingsRepo.setRecordingFps(fps) }
    }

    fun setRecordingBitrate(bitrate: RecordingBitrate) {
        viewModelScope.launch { settingsRepo.setRecordingBitrate(bitrate) }
    }

    fun setCaptureMicrophone(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setCaptureMicrophone(enabled) }
    }

    fun setMicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 2.0f)
        RecorderController.updateLiveVolumes(clamped, settings.value.internalAudioVolume)
        viewModelScope.launch { settingsRepo.setMicVolume(clamped) }
    }

    fun setMicNoiseSuppression(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setMicNoiseSuppression(enabled) }
    }

    fun setMicEchoCancellation(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setMicEchoCancellation(enabled) }
    }

    fun setCaptureInternalAudio(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setCaptureInternalAudio(enabled) }
    }

    fun setInternalAudioVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 2.0f)
        RecorderController.updateLiveVolumes(settings.value.micVolume, clamped)
        viewModelScope.launch { settingsRepo.setInternalAudioVolume(clamped) }
    }

    fun showStatusMessage(message: String) {
        _webState.update { it.copy(statusMessage = message) }
    }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            settingsRepo.resetToDefaults()
            _webState.update {
                it.copy(pendingReloadHint = true, statusMessage = "Settings reset to defaults")
            }
        }
    }

    fun triggerReloadGfn() {
        _webState.update {
            it.copy(
                reloadNonce = it.reloadNonce + 1,
                networkError = null,
                pendingReloadHint = false,
                isLoading = true,
            )
        }
    }

    fun triggerClearCache() {
        _webState.update {
            it.copy(
                clearCacheNonce = it.clearCacheNonce + 1,
                reloadNonce = it.reloadNonce + 1,
                pendingReloadHint = false,
                statusMessage = "Web cache cleared and reloading GeForce NOW",
            )
        }
    }

    fun toggleManualMute() {
        _webState.update { it.copy(isManualMuted = !it.isManualMuted) }
    }

    fun onForegroundChanged(inForeground: Boolean) {
        isAppInForeground = inForeground
        val shouldAutoMute = !inForeground && settings.value.autoMuteOnUnfocus
        _webState.update { it.copy(isAutoMutedByUnfocus = shouldAutoMute) }
    }

    fun onWebProgress(progress: Int, url: String?) {
        _webState.update {
            it.copy(
                loadProgress = progress,
                isLoading = progress < 100,
                currentUrl = url ?: it.currentUrl,
            )
        }
    }

    fun onWebPageFinished(url: String?, title: String?) {
        _webState.update {
            it.copy(
                isLoading = false,
                loadProgress = 100,
                currentUrl = url ?: it.currentUrl,
                sessionTitle = title?.takeIf { t -> t.isNotBlank() } ?: it.sessionTitle,
            )
        }
    }

    fun onWebNetworkError(description: String?) {
        _webState.update {
            it.copy(
                isLoading = false,
                networkError = description?.takeIf { d -> d.isNotBlank() }
                    ?: "Unable to reach play.geforcenow.com",
            )
        }
    }

    fun onHtml5FullscreenChanged(fullscreen: Boolean) {
        _webState.update { it.copy(isHtml5Fullscreen = fullscreen) }
    }

    fun onRigReadyFromBridge(sessionTitle: String) {
        val currentSettings = settings.value
        _webState.update {
            it.copy(
                sessionTitle = sessionTitle.ifBlank { it.sessionTitle },
                statusMessage = "Rig ready: $sessionTitle",
            )
        }
        if (currentSettings.rigReadyNotifications && !isAppInForeground) {
            notificationManager.sendRigReadyNotification(currentSettings.autoRefocusAlert)
        }
    }

    fun onAfkWarningFromBridge(message: String) {
        val currentSettings = settings.value
        _webState.update { it.copy(statusMessage = message) }
        if (currentSettings.afkWarningNotifications) {
            notificationManager.sendAfkWarningNotification(currentSettings.autoRefocusAlert)
        }
    }

    fun onStreamStateChanged(isStreaming: Boolean, title: String) {
        _webState.update {
            it.copy(
                isStreamingActive = isStreaming,
                sessionTitle = title.ifBlank { it.sessionTitle },
            )
        }
    }

    fun sendTestNotification(): Boolean {
        val sent = notificationManager.sendTestNotification()
        _webState.update {
            it.copy(
                statusMessage =
                    if (sent) "Test notification sent"
                    else "Enable notification permission in Android settings"
            )
        }
        return sent
    }

    fun hasNotificationPermission(): Boolean = notificationManager.hasNotificationPermission()

    fun clearStatusMessage() {
        _webState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        unregisterControllerListener?.invoke()
        try {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {
        }
    }
}
