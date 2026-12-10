package com.hentaiverse.app.feature.settings.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.WebViewProxyManager
import com.hentaiverse.app.core.service.KeepAliveController
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: AppPreferencesRepository,
    private val webViewProxyManager: WebViewProxyManager,
    private val newsMonitorManager: NewsMonitorManager,
) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = repo.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    /** 遭遇战 / 新的一天奖励 自动检测状态（开关已在设置页账号分组下）。 */
    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state

    fun setLanguage(lang: String) = viewModelScope.launch { repo.setLanguage(lang) }
    fun setThemeMode(mode: String) = viewModelScope.launch { repo.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.setDynamicColor(enabled) }
    fun setFullscreenMode(enabled: Boolean) = viewModelScope.launch { repo.setFullscreenMode(enabled) }
    fun setBattleBuffDisplay(mode: String) = viewModelScope.launch { repo.setBattleBuffDisplay(mode) }
    fun setEquipAffixDisplay(mode: String) = viewModelScope.launch { repo.setEquipAffixDisplay(mode) }
    fun setKeepAliveEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setKeepAliveEnabled(enabled)
        if (enabled) {
            KeepAliveController.start(context)
        } else {
            KeepAliveController.stop(context)
        }
    }

    fun setEncounterAutoCheckEnabled(enabled: Boolean) = viewModelScope.launch {
        newsMonitorManager.setAutoCheckEnabled(enabled)
    }

    fun checkEncounterNow() = viewModelScope.launch { newsMonitorManager.checkNewsNow() }

    fun saveProxy(
        enabled: Boolean, type: String, host: String, port: Int,
        user: String = "", pass: String = "",
    ) = viewModelScope.launch {
        repo.saveProxy(enabled, type, host, port, user, pass)
        webViewProxyManager.applyProxy(
            prefs.value.copy(
                proxyEnabled = enabled,
                proxyType = type,
                proxyHost = host,
                proxyPort = port,
                proxyUser = user,
                proxyPass = pass,
            )
        )
    }
}
