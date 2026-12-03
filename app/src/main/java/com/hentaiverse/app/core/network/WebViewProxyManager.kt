package com.hentaiverse.app.core.network

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.hentaiverse.app.core.data.preferences.AppPreferences
import timber.log.Timber
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Applies the user's in-app proxy configuration to Android WebView using
 * androidx.webkit.ProxyController so that Cloudflare + E-Hentai login works
 * directly with the configured proxy without needing system-wide proxy changes.
 */
@Singleton
class WebViewProxyManager @Inject constructor() {

    private val directExecutor = Executor { runnable -> runnable.run() }

    fun applyProxy(prefs: AppPreferences, onApplied: () -> Unit = {}) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            Timber.w("WebView PROXY_OVERRIDE feature is not supported on this device")
            onApplied()
            return
        }

        val controller = ProxyController.getInstance()
        if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
            val scheme = if (prefs.proxyType.equals("socks5", ignoreCase = true)) "socks5" else "http"
            val rule = "$scheme://${prefs.proxyHost.trim()}:${prefs.proxyPort}"
            val config = ProxyConfig.Builder()
                .addProxyRule(rule)
                .build()
            controller.setProxyOverride(config, directExecutor) {
                Timber.i("Applied WebView proxy override: $rule")
                onApplied()
            }
        } else {
            controller.clearProxyOverride(directExecutor) {
                Timber.i("Cleared WebView proxy override")
                onApplied()
            }
        }
    }
}
