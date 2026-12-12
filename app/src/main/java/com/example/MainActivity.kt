package com.example

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.OrientationMode
import com.example.ui.InfinityRootScreen
import com.example.ui.InfinityViewModel
import com.example.ui.theme.GeForceInfinityTheme

class MainActivity : ComponentActivity() {

    private val viewModel: InfinityViewModel by viewModels()
    private var isInPipMode by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val supportsPip =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
            val webState by viewModel.webState.collectAsStateWithLifecycle()
            val isSidebarOpen by viewModel.isSidebarOpen.collectAsStateWithLifecycle()
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

            LaunchedEffect(settings.fullscreenImmersive, webState.isHtml5Fullscreen) {
                applySystemBarsMode(settings.fullscreenImmersive || webState.isHtml5Fullscreen)
            }

            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(settings.orientationMode) {
                requestedOrientation =
                    when (settings.orientationMode) {
                        OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        OrientationMode.LANDSCAPE ->
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        OrientationMode.PORTRAIT ->
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
            }

            GeForceInfinityTheme(
                themePreset = settings.themePreset,
                accentPreset = settings.accentPreset,
                customAccentHex = settings.customAccentHex,
            ) {
                InfinityRootScreen(
                    viewModel = viewModel,
                    settings = settings,
                    capabilities = capabilities,
                    webState = webState,
                    isSidebarOpen = isSidebarOpen,
                    selectedTab = selectedTab,
                    isInPipMode = isInPipMode,
                    supportsPip = supportsPip,
                    onEnterPip = { enterInfinityPip() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onForegroundChanged(true)
        viewModel.refreshCapabilities()
    }

    override fun onPause() {
        super.onPause()
        viewModel.onForegroundChanged(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        viewModel.onForegroundChanged(hasFocus)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Preserve GeForce Infinity desktop Ctrl+I shortcut for hardware keyboards
        if (
            event.action == KeyEvent.ACTION_DOWN &&
                event.keyCode == KeyEvent.KEYCODE_I &&
                event.isCtrlPressed
        ) {
            viewModel.toggleSidebar()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun enterInfinityPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val params =
                PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
            enterPictureInPictureMode(params)
        }
    }

    private fun applySystemBarsMode(immersive: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        if (immersive) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
