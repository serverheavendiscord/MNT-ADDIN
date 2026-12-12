package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.SettingsRepository
import com.example.model.InfinitySettings
import com.example.ui.WebStreamUiState
import com.example.webview.InfinityBridgeScript
import com.example.webview.InfinityWebBridge

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GeForceWebViewContainer(
    settings: InfinitySettings,
    webState: WebStreamUiState,
    onProgress: (Int, String?) -> Unit,
    onPageFinished: (String?, String?) -> Unit,
    onNetworkError: (String?) -> Unit,
    onHtml5FullscreenChanged: (Boolean) -> Unit,
    onRigReady: (String) -> Unit,
    onAfkWarning: (String) -> Unit,
    onStreamStateChanged: (Boolean, String) -> Unit,
    onRetry: () -> Unit,
    onOpenSidebar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentSettings by rememberUpdatedState(settings)
    val currentEffectiveMuted by rememberUpdatedState(webState.effectiveMuted)
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val systemDefaultUa = remember(context) {
        try {
            WebSettings.getDefaultUserAgent(context)
        } catch (_: Throwable) {
            ""
        }
    }
    var webViewEpoch by remember { mutableIntStateOf(0) }

    // Fullscreen HTML5 custom view support
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // WebRTC microphone permission request support
    var pendingWebPermission by remember { mutableStateOf<PermissionRequest?>(null) }
    val audioPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            val request = pendingWebPermission
            pendingWebPermission = null
            if (request != null) {
                val granted = results.values.all { it }
                if (granted) {
                    request.grant(request.resources)
                } else {
                    request.deny()
                }
            }
        }

    // Back button navigates WebView history or exits HTML5 fullscreen
    BackHandler(enabled = customFullscreenView != null || webViewRef?.canGoBack() == true) {
        val fsCallback = customViewCallback
        if (customFullscreenView != null && fsCallback != null) {
            fsCallback.onCustomViewHidden()
        } else {
            webViewRef?.goBack()
        }
    }

    // Sync lifecycle resume and automute JS state
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                Lifecycle.Event.ON_DESTROY -> {
                    webViewRef?.destroy()
                    webViewRef = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(webState.effectiveMuted, webViewRef) {
        webViewRef?.evaluateJavascript(
            InfinityBridgeScript.buildMuteScript(webState.effectiveMuted),
            null,
        )
    }

    LaunchedEffect(webState.clearCacheNonce) {
        if (webState.clearCacheNonce > 0) {
            webViewRef?.clearCache(true)
            webViewRef?.clearFormData()
        }
    }

    LaunchedEffect(webState.reloadNonce) {
        if (webState.reloadNonce > 0) {
            val wv = webViewRef
            if (wv != null) {
                val effectiveUa =
                    SettingsRepository.resolveEffectiveUserAgent(
                        preset = currentSettings.userAgentPreset,
                        customUa = currentSettings.customUserAgent,
                        systemDefaultUa = systemDefaultUa,
                    )
                if (wv.settings.userAgentString != effectiveUa) {
                    wv.settings.userAgentString = effectiveUa
                }
                val targetUrl =
                    if (webState.networkError != null || wv.url.isNullOrBlank()) {
                        InfinityBridgeScript.GFN_HOME_URL
                    } else {
                        wv.url ?: InfinityBridgeScript.GFN_HOME_URL
                    }
                wv.loadUrl(targetUrl)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        androidx.compose.runtime.key(webViewEpoch) {
            AndroidView(
                modifier = Modifier.fillMaxSize().testTag("gfn_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams =
                            ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        this.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                safeBrowsingEnabled = true
                            }
                            userAgentString =
                                SettingsRepository.resolveEffectiveUserAgent(
                                    preset = currentSettings.userAgentPreset,
                                    customUa = currentSettings.customUserAgent,
                                    systemDefaultUa = systemDefaultUa,
                                )
                        }

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        isFocusable = true
                        isFocusableInTouchMode = true

                        addJavascriptInterface(
                            InfinityWebBridge(
                                onRigReadyCallback = { title -> post { onRigReady(title) } },
                                onAfkWarningCallback = { msg -> post { onAfkWarning(msg) } },
                                onStreamStateCallback = { streaming, title ->
                                    post { onStreamStateChanged(streaming, title) }
                                },
                            ),
                            "InfinityAndroid",
                        )

                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: android.graphics.Bitmap?,
                                ) {
                                    super.onPageStarted(view, url, favicon)
                                    val host = url?.let { Uri.parse(it).host }
                                    if (InfinityBridgeScript.isTrustedGeForceHost(host)) {
                                        view?.evaluateJavascript(
                                            InfinityBridgeScript.buildBootstrapScript(currentSettings),
                                            null,
                                        )
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val host = url?.let { Uri.parse(it).host }
                                    if (InfinityBridgeScript.isTrustedGeForceHost(host)) {
                                        view?.evaluateJavascript(
                                            InfinityBridgeScript.buildBootstrapScript(currentSettings),
                                            null,
                                        )
                                        view?.evaluateJavascript(
                                            InfinityBridgeScript.buildMuteScript(
                                                currentEffectiveMuted
                                            ),
                                            null,
                                        )
                                    }
                                    onPageFinished(url, view?.title)
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase()
                                    if (scheme == "https" || scheme == "http") {
                                        return false
                                    }
                                    return try {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        true
                                    } catch (_: Exception) {
                                        true
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        onNetworkError(error?.description?.toString())
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    webViewRef = null
                                    view?.destroy()
                                    webViewEpoch += 1
                                    return true
                                }
                            }

                        webChromeClient =
                            object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    onProgress(newProgress, view?.url)
                                }

                                override fun onShowCustomView(
                                    view: View?,
                                    callback: CustomViewCallback?,
                                ) {
                                    if (customFullscreenView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customFullscreenView = view
                                    customViewCallback = callback
                                    onHtml5FullscreenChanged(true)
                                }

                                override fun onHideCustomView() {
                                    customFullscreenView = null
                                    customViewCallback?.onCustomViewHidden()
                                    customViewCallback = null
                                    onHtml5FullscreenChanged(false)
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    val req = request ?: return
                                    val host = req.origin?.host
                                    if (!InfinityBridgeScript.isTrustedGeForceHost(host)) {
                                        req.deny()
                                        return
                                    }
                                    val needsMic =
                                        req.resources.contains(
                                            PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                        )
                                    if (needsMic) {
                                        val hasMic =
                                            ContextCompat.checkSelfPermission(
                                                ctx,
                                                Manifest.permission.RECORD_AUDIO,
                                            ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            req.grant(req.resources)
                                        } else {
                                            pendingWebPermission = req
                                            audioPermissionLauncher.launch(
                                                arrayOf(Manifest.permission.RECORD_AUDIO)
                                            )
                                        }
                                    } else {
                                        req.grant(req.resources)
                                    }
                                }
                            }

                        webViewRef = this
                        loadUrl(InfinityBridgeScript.GFN_HOME_URL)
                    }
                },
                onRelease = { wv ->
                    if (webViewRef === wv) {
                        webViewRef = null
                    }
                    wv.destroy()
                },
            )
        }

        // HTML5 Fullscreen Overlay
        val fsView = customFullscreenView
        if (fsView != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
            )
        }

        // Subtle top progress bar while loading
        if (webState.isLoading && webState.loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { webState.loadProgress / 100f },
                modifier = Modifier.fillMaxWidth().height(3.dp).align(Alignment.TopCenter),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            )
        }

        // Network error recovery card
        if (webState.networkError != null) {
            Box(
                modifier =
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                        .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier.widthIn(max = 440.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(20.dp),
                            )
                            .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.error_network_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.error_network_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = webState.networkError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenSidebar,
                            modifier = Modifier.weight(1f).testTag("error_open_sidebar_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Settings")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.weight(1f).testTag("error_retry_button"),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }
    }
}
