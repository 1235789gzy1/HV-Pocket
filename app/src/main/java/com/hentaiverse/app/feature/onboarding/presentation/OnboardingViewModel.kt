package com.hentaiverse.app.feature.onboarding.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.WebViewProxyManager
import com.hentaiverse.app.feature.settings.data.AppBackupManager
import com.hentaiverse.app.feature.settings.data.BackupRestoreSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingRestoreUiState(
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val restoredSummary: BackupRestoreSummary? = null,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefsRepo: AppPreferencesRepository,
    private val webViewProxyManager: WebViewProxyManager,
    private val backupManager: AppBackupManager,
) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = prefsRepo.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    private val _restoreState = MutableStateFlow(OnboardingRestoreUiState())
    val restoreState: StateFlow<OnboardingRestoreUiState> = _restoreState.asStateFlow()

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefsRepo.setLanguage(lang)
        }
    }

    fun clearRestoreState() {
        _restoreState.value = OnboardingRestoreUiState()
    }

    fun restoreFromLocalBytes(bytes: ByteArray) {
        viewModelScope.launch {
            _restoreState.value = OnboardingRestoreUiState(isBusy = true)
            val res = backupManager.importBackupBytes(bytes)
            _restoreState.value = res.fold(
                onSuccess = { OnboardingRestoreUiState(restoredSummary = it) },
                onFailure = { OnboardingRestoreUiState(errorMessage = it.localizedMessage ?: it.javaClass.simpleName) },
            )
        }
    }

    fun restoreFromWebDav(url: String, user: String, pass: String, fileName: String) {
        viewModelScope.launch {
            _restoreState.value = OnboardingRestoreUiState(isBusy = true)
            prefsRepo.saveWebDavConfig(url, user, pass, fileName)
            val dl = backupManager.downloadWebDavBytes(url, user, pass, fileName)
            dl.fold(
                onSuccess = { bytes ->
                    val res = backupManager.importBackupBytes(bytes)
                    _restoreState.value = res.fold(
                        onSuccess = { OnboardingRestoreUiState(restoredSummary = it) },
                        onFailure = { OnboardingRestoreUiState(errorMessage = it.localizedMessage ?: it.javaClass.simpleName) },
                    )
                },
                onFailure = { e ->
                    _restoreState.value = OnboardingRestoreUiState(
                        errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                    )
                },
            )
        }
    }

    fun finishAfterRestore(onReady: () -> Unit) {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
            val latest = prefsRepo.prefs.first()
            webViewProxyManager.applyProxy(latest) {
                onReady()
            }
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
