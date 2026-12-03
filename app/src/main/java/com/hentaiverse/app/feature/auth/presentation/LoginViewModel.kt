package com.hentaiverse.app.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.core.network.WebViewProxyManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class LoginUiState(
    val isLoggedIn: Boolean = false,
    val isCheckingSession: Boolean = true,
    val isProxyReady: Boolean = false,
    val proxySummary: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val cookieJar: SessionCookieJar,
    private val prefsRepo: AppPreferencesRepository,
    private val webViewProxyManager: WebViewProxyManager,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    companion object {
        /** The E-Hentai forums login URL that initiates the CF+login flow */
        const val LOGIN_URL =
            "https://forums.e-hentai.org/index.php?act=Login&CODE=00&b=d&bt=6"

        /** After successful login, the user is redirected to these domains */
        private val SUCCESS_HOSTS = setOf("hentaiverse.org", "www.hentaiverse.org")

        /** Cookie URLs to import after WebView login */
        private val COOKIE_URLS = listOf(
            "https://hentaiverse.org",
            "https://forums.e-hentai.org",
            "https://e-hentai.org",
        )
    }

    init {
        prepareLoginEnvironment()
    }

    fun prepareLoginEnvironment() {
        viewModelScope.launch {
            val hasSession = cookieJar.hasValidSession()
            val prefs = prefsRepo.prefs.first()
            val summary = if (prefs.proxyEnabled && prefs.proxyHost.isNotBlank()) {
                "${prefs.proxyType.uppercase()} ${prefs.proxyHost}:${prefs.proxyPort}"
            } else null

            webViewProxyManager.applyProxy(prefs) {
                _state.update {
                    it.copy(
                        isCheckingSession = false,
                        isLoggedIn = hasSession,
                        isProxyReady = true,
                        proxySummary = summary,
                    )
                }
            }
            Timber.d("Login init: hasSession=$hasSession, proxy=$summary")
        }
    }

    /**
     * Called by the WebView's WebViewClient.onPageFinished.
     * Detects when the user has successfully logged in by watching the URL.
     */
    fun onPageLoaded(url: String) {
        val host = try {
            java.net.URL(url).host.removePrefix("www.")
        } catch (e: Exception) {
            return
        }

        if (host in SUCCESS_HOSTS || url.contains("hentaiverse.org")) {
            Timber.d("Login success detected at URL: $url")
            importCookiesAndConfirm()
        }
    }

    private fun importCookiesAndConfirm() {
        viewModelScope.launch {
            COOKIE_URLS.forEach { url ->
                cookieJar.importFromWebView(url)
            }
            _state.update { it.copy(isLoggedIn = true) }
        }
    }
}
