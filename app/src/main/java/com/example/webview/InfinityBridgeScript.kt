package com.example.webview

import android.webkit.JavascriptInterface
import com.example.model.InfinitySettings
import com.example.model.StreamResolution

object InfinityBridgeScript {

    const val GFN_HOME_URL = "https://play.geforcenow.com"

    fun isTrustedGeForceHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalized = host.lowercase()
        return normalized == "play.geforcenow.com" ||
            normalized.endsWith(".geforcenow.com") ||
            normalized.endsWith(".nvidia.com") ||
            normalized.endsWith(".nvidiagrid.net")
    }

    fun buildBootstrapScript(settings: InfinitySettings): String {
        val targetWidth = settings.resolution.width
        val targetHeight = settings.resolution.height
        val targetFps = settings.fps.fps
        val overrideScreen = settings.resolution != StreamResolution.NATIVE

        return """
            (function() {
                if (window.__geforceInfinityHooked) {
                    window.__geforceInfinityConfig = {
                        width: $targetWidth,
                        height: $targetHeight,
                        fps: $targetFps,
                        overrideScreen: $overrideScreen
                    };
                    if (typeof window.__geforceInfinityApplyMute === 'function') {
                        window.__geforceInfinityApplyMute(Boolean(window.__geforceInfinityMuted));
                    }
                    return;
                }
                window.__geforceInfinityHooked = true;
                window.__geforceInfinityMuted = false;
                window.__geforceInfinityConfig = {
                    width: $targetWidth,
                    height: $targetHeight,
                    fps: $targetFps,
                    overrideScreen: $overrideScreen
                };

                // 1. Resolution / Screen Spoofing for GFN Web Stream Capability Checks (e.g. 1440p)
                if ($overrideScreen && $targetWidth > 0 && $targetHeight > 0) {
                    try {
                        var defineScreenProp = function(prop, val) {
                            Object.defineProperty(window.screen, prop, {
                                get: function() { return val; },
                                configurable: true
                            });
                        };
                        defineScreenProp('width', $targetWidth);
                        defineScreenProp('height', $targetHeight);
                        defineScreenProp('availWidth', $targetWidth);
                        defineScreenProp('availHeight', $targetHeight);
                        Object.defineProperty(window, 'devicePixelRatio', {
                            get: function() { return 1; },
                            configurable: true
                        });
                    } catch (e) {}
                }

                // 2. Sync stream quality preference hints when GFN web storage keys exist
                try {
                    window.localStorage.setItem('gfn_infinity_target_resolution', '${settings.resolution.shortLabel}');
                    window.localStorage.setItem('gfn_infinity_target_fps', '$targetFps');
                } catch (e) {}

                // 3. Automute helper for video/audio elements during app unfocus
                window.__geforceInfinityApplyMute = function(muted) {
                    window.__geforceInfinityMuted = !!muted;
                    try {
                        var mediaEls = document.querySelectorAll('video, audio');
                        for (var i = 0; i < mediaEls.length; i++) {
                            mediaEls[i].muted = !!muted;
                        }
                    } catch (e) {}
                };

                // 4. Stream / Queue / AFK Observer for Rig-Ready & Inactivity Alerts
                var lastStreaming = false;
                var lastAfkNotifiedAt = 0;
                var lastRigNotifiedAt = 0;

                var inspectPageState = function() {
                    try {
                        var videos = document.querySelectorAll('video');
                        var hasActiveStream = false;
                        for (var i = 0; i < videos.length; i++) {
                            var v = videos[i];
                            if (v.videoWidth > 0 && v.videoHeight > 0 && !v.paused) {
                                hasActiveStream = true;
                            }
                            if (window.__geforceInfinityMuted && !v.muted) {
                                v.muted = true;
                            }
                        }

                        var bodyText = (document.body && document.body.innerText) ? document.body.innerText.toLowerCase() : '';
                        var now = Date.now();

                        // Detect rig-ready transition (e.g. queue finished or stream video started)
                        var rigReadyText = bodyText.indexOf('your rig is ready') !== -1 ||
                            bodyText.indexOf('rig is ready') !== -1;
                        if ((hasActiveStream && !lastStreaming) || rigReadyText) {
                            if (now - lastRigNotifiedAt > 15000 && window.InfinityAndroid) {
                                lastRigNotifiedAt = now;
                                window.InfinityAndroid.onRigReady(document.title || 'GeForce NOW');
                            }
                        }

                        // Detect AFK / inactivity warning dialog
                        var hasAfkText = bodyText.indexOf('inactivity') !== -1 ||
                            bodyText.indexOf('still there') !== -1 ||
                            bodyText.indexOf('session will end') !== -1 ||
                            bodyText.indexOf('unused session') !== -1;
                        if (hasAfkText && now - lastAfkNotifiedAt > 30000 && window.InfinityAndroid) {
                            lastAfkNotifiedAt = now;
                            window.InfinityAndroid.onAfkWarning('Inactivity warning detected on GeForce NOW');
                        }

                        if (hasActiveStream !== lastStreaming) {
                            lastStreaming = hasActiveStream;
                            if (window.InfinityAndroid) {
                                window.InfinityAndroid.onStreamStateChanged(hasActiveStream, document.title || 'GeForce NOW');
                            }
                        }
                    } catch (e) {}
                };

                if (document.body) {
                    var observer = new MutationObserver(function() {
                        if (window.__geforceInfinityMuted) {
                            window.__geforceInfinityApplyMute(true);
                        }
                    });
                    observer.observe(document.body, { childList: true, subtree: true });
                }
                setInterval(inspectPageState, 2500);
            })();
        """.trimIndent()
    }

    fun buildMuteScript(muted: Boolean): String {
        return "if (typeof window.__geforceInfinityApplyMute === 'function') { window.__geforceInfinityApplyMute($muted); }"
    }
}

class InfinityWebBridge(
    private val onRigReadyCallback: (String) -> Unit,
    private val onAfkWarningCallback: (String) -> Unit,
    private val onStreamStateCallback: (Boolean, String) -> Unit,
) {
    @JavascriptInterface
    fun onRigReady(sessionTitle: String) {
        onRigReadyCallback(sessionTitle)
    }

    @JavascriptInterface
    fun onAfkWarning(message: String) {
        onAfkWarningCallback(message)
    }

    @JavascriptInterface
    fun onStreamStateChanged(isStreaming: Boolean, title: String) {
        onStreamStateCallback(isStreaming, title)
    }
}
