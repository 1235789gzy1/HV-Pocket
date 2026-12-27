package com.hv.pocket.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.BuildConfig
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.feature.battle.data.BattleWorldSession
import com.hv.pocket.feature.battle.data.PreBattleCheckRepository
import com.hv.pocket.feature.battle.data.PreBattleCheckState
import com.hv.pocket.feature.battle.domain.BattleStateManager
import com.hv.pocket.feature.bazaar.data.MoogleMailDetailPage
import com.hv.pocket.feature.bazaar.data.MoogleMailSummary
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import com.hv.pocket.feature.bazaar.domain.MailMonitorState
import com.hv.pocket.feature.news.domain.EncounterEnterResult
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import com.hv.pocket.feature.settings.data.AppReleaseInfo
import com.hv.pocket.feature.settings.data.AppUpdateChecker
import com.hv.pocket.feature.settings.data.UpdateCheckResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主导航宿主 ViewModel：向导航层暴露全局「是否在战斗中」状态，并处理通知直达遭遇战（含战前检查）。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val battleStateManager: BattleStateManager,
    private val battleWorldSession: BattleWorldSession,
    private val newsMonitorManager: NewsMonitorManager,
    private val mailMonitorManager: MailMonitorManager,
    private val preBattleCheckRepository: PreBattleCheckRepository,
    private val appUpdateChecker: AppUpdateChecker,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

    val inBattle: StateFlow<Boolean> = battleStateManager.inBattle
    val forceOpenBattleToken: StateFlow<Long> = battleStateManager.forceOpenBattleToken
    val battleWorldIsIsekai: StateFlow<Boolean?> = battleWorldSession.isekaiFlow
    val preBattleCheck: StateFlow<PreBattleCheckState> = preBattleCheckRepository.state
    val mailMonitorState: StateFlow<MailMonitorState> = mailMonitorManager.state

    private val _autoUpdateRelease = MutableStateFlow<AppReleaseInfo?>(null)
    val autoUpdateRelease: StateFlow<AppReleaseInfo?> = _autoUpdateRelease.asStateFlow()

    fun maybeAutoCheckUpdate() {
        if (hasAutoCheckedThisProcess) return
        hasAutoCheckedThisProcess = true
        viewModelScope.launch {
            val prefs = preferencesRepository.prefs.first()
            if (!prefs.autoCheckUpdateEnabled) return@launch
            val now = System.currentTimeMillis()
            if (now - prefs.lastAutoUpdateCheckMillis < AUTO_UPDATE_COOLDOWN_MS) return@launch
            delay(1_500L)
            val includeBeta = prefs.updateChannel.equals("beta", ignoreCase = true)
            when (val res = appUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME, includePrerelease = includeBeta)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    preferencesRepository.setLastAutoUpdateCheckMillis(System.currentTimeMillis())
                    if (res.release.tagName != prefs.ignoredUpdateTag) {
                        _autoUpdateRelease.value = res.release
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    preferencesRepository.setLastAutoUpdateCheckMillis(System.currentTimeMillis())
                }
                is UpdateCheckResult.Error -> Unit
            }
        }
    }

    fun dismissAutoUpdateDialog() {
        _autoUpdateRelease.value = null
    }

    fun ignoreAutoUpdateRelease(tagName: String) {
        _autoUpdateRelease.value = null
        viewModelScope.launch {
            preferencesRepository.setIgnoredUpdateTag(tagName)
        }
    }

    companion object {
        private const val AUTO_UPDATE_COOLDOWN_MS = 6L * 60L * 60L * 1_000L

        @Volatile
        private var hasAutoCheckedThisProcess: Boolean = false
    }

    fun loadMailPopupPreview(mail: MoogleMailSummary) = mailMonitorManager.loadPreviewForPopup(mail)
    fun closeMailPopupPreview() = mailMonitorManager.closePreviewInPopup()
    fun dismissMailPopup() = mailMonitorManager.dismissPopup()
    fun sendMailQuickReply(detail: MoogleMailDetailPage, body: String, onSuccess: () -> Unit) =
        mailMonitorManager.sendQuickReply(detail, body, onSuccess)

    private val _isEnteringEncounter = MutableStateFlow(false)
    val isEnteringEncounter: StateFlow<Boolean> = _isEnteringEncounter.asStateFlow()

    fun loadPreBattleCheck(force: Boolean = false) {
        viewModelScope.launch { preBattleCheckRepository.load(force = force, forcePersistent = true) }
    }

    fun quickRepairEquipped() {
        viewModelScope.launch { preBattleCheckRepository.quickRepairEquipped(forcePersistent = true) }
    }

    fun refreshBattleState() {
        viewModelScope.launch { battleStateManager.refresh() }
    }

    fun markInBattle() = battleStateManager.markInBattle()

    fun markBattleEnded() = battleStateManager.markEnded()

    fun recordBattleReturnRoute(route: String?) = battleStateManager.recordReturnRoute(route)

    /**
     * 点击遭遇战通知确认后进入缓存的主世界遭遇战：
     * - 若当前已在**主世界**战斗中，静默忽略并保留缓存 key；
     * - 若当前处于**异世界**战斗中，允许直接切入主世界遭遇战（两边战斗状态在服务端相互独立，打完后自动回到异世界战斗）。
     */
    fun enterCachedEncounterFromNotification(onFailed: () -> Unit) {
        val inIsekaiBattle = battleStateManager.inBattle.value && battleWorldSession.isekai == true
        if (_isEnteringEncounter.value || (battleStateManager.inBattle.value && !inIsekaiBattle)) return
        _isEnteringEncounter.value = true
        viewModelScope.launch {
            try {
                // 仅检查主世界是否已处于战斗中，避免异世界战斗误拦主世界遭遇战
                if (battleStateManager.isInPersistentBattle()) {
                    battleWorldSession.enter(isekai = false, forceSwitch = true)
                    battleStateManager.markInBattle()
                    battleStateManager.requestOpenBattle()
                    return@launch
                }

                when (newsMonitorManager.tryEnterCachedEncounter()) {
                    is EncounterEnterResult.EnteredBattle -> {
                        newsMonitorManager.clearCurrentEncounter()
                        battleStateManager.markInBattle()
                        battleStateManager.requestOpenBattle()
                    }
                    is EncounterEnterResult.MarkedInvalid -> {
                        // 失败时不删除也不拉黑缓存 key，保留在主页供退出当前战斗后重试或手动刷新
                        onFailed()
                    }
                }
            } finally {
                _isEnteringEncounter.value = false
            }
        }
    }
}
