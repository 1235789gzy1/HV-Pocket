package com.hentaiverse.app.feature.onboarding.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.WebViewProxyManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefsRepo: AppPreferencesRepository,
    private val webViewProxyManager: WebViewProxyManager,
) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = prefsRepo.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefsRepo.setLanguage(lang)
        }
    }

    fun completeOnboarding(
        hvBaseUrl: String,
        proxyEnabled: Boolean,
        proxyType: String,
        proxyHost: String,
        proxyPort: Int,
        proxyUser: String,
        proxyPass: String,
        onReady: () -> Unit,
    ) {
        viewModelScope.launch {
            val normalizedUrl = AppPreferences.normalizeHvBaseUrl(hvBaseUrl)
            prefsRepo.setHvBaseUrl(normalizedUrl)
            prefsRepo.saveProxy(
                enabled = proxyEnabled,
                type = proxyType,
                host = proxyHost.trim(),
                port = proxyPort,
                user = proxyUser.trim(),
                pass = proxyPass,
            )
            prefsRepo.setOnboardingCompleted(true)
            val updated = prefs.value.copy(
                onboardingCompleted = true,
                hvBaseUrl = normalizedUrl,
                proxyEnabled = proxyEnabled,
                proxyType = proxyType,
                proxyHost = proxyHost.trim(),
                proxyPort = proxyPort,
                proxyUser = proxyUser.trim(),
                proxyPass = proxyPass,
            )
            webViewProxyManager.applyProxy(updated) {
                onReady()
            }
        }
    }
}
