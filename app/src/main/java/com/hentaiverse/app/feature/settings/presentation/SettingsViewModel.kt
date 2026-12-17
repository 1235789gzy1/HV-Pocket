package com.hentaiverse.app.feature.settings.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.data.preferences.BattleModuleSlot
import com.hentaiverse.app.core.network.WebViewProxyManager
import com.hentaiverse.app.core.service.KeepAliveController
import com.hentaiverse.app.feature.battle.data.BattleMacroRepository
import com.hentaiverse.app.feature.battle.data.BattleRuleRepository
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.domain.BattleMacro
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.character.data.EquippedGearCache
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import com.hentaiverse.app.feature.settings.data.AppBackupManager
import com.hentaiverse.app.feature.settings.data.BackupRestoreSummary
import com.hentaiverse.app.feature.settings.data.EndpointPingResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EndpointPingUiState(
    val isPinging: Boolean = false,
    val lastResult: EndpointPingResult? = null,
    val testCount: Int = 0,
)

data class BackupUidMismatch(
    val sourceLabel: String,
    val backupMemberId: String,
    val currentMemberId: String,
    val rawJson: String,
)

data class BackupUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val pendingMismatch: BackupUidMismatch? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: AppPreferencesRepository,
    private val webViewProxyManager: WebViewProxyManager,
    private val newsMonitorManager: NewsMonitorManager,
    private val battleRuleRepository: BattleRuleRepository,
    private val battleMacroRepository: BattleMacroRepository,
    private val equippedGearCache: EquippedGearCache,
    private val equippedBattleItemsCache: EquippedBattleItemsCache,
    private val backupManager: AppBackupManager,
) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = repo.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    val battleRules: StateFlow<List<BattleRule>> = battleRuleRepository.rules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val battleMacros: StateFlow<List<BattleMacro>> = battleMacroRepository.macros.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val equippedWeapon: StateFlow<EquippedWeaponSnapshot> = equippedGearCache.mainHand
    val carriedBattleItems: StateFlow<List<CarriedBattleItem>> = equippedBattleItemsCache.carriedItems
    val skillCatalog: StateFlow<List<RuleSkillCatalogEntry>> = equippedBattleItemsCache.skillCatalog

    fun toggleBattleRule(id: String, enabled: Boolean) = viewModelScope.launch { battleRuleRepository.toggleRule(id, enabled) }
    fun moveBattleRule(id: String, delta: Int) = viewModelScope.launch { battleRuleRepository.moveRule(id, delta) }
    fun deleteBattleRule(id: String) = viewModelScope.launch { battleRuleRepository.deleteRule(id) }
    fun saveBattleRule(rule: BattleRule) = viewModelScope.launch { battleRuleRepository.updateRule(rule) }
    fun importBattleRules(rawJson: String, onResult: (Result<Int>) -> Unit) = viewModelScope.launch {
        onResult(battleRuleRepository.importFromJson(rawJson))
    }
    fun resetBattleRules() = viewModelScope.launch { battleRuleRepository.resetDefaults() }
    fun toggleBattleMacro(id: String, enabled: Boolean) = viewModelScope.launch { battleMacroRepository.toggleMacro(id, enabled) }
    fun moveBattleMacro(id: String, delta: Int) = viewModelScope.launch { battleMacroRepository.moveMacro(id, delta) }
    fun deleteBattleMacro(id: String) = viewModelScope.launch { battleMacroRepository.deleteMacro(id) }
    fun saveBattleMacro(macro: BattleMacro) = viewModelScope.launch { battleMacroRepository.updateMacro(macro) }
    fun importBattleMacros(rawJson: String, onResult: (Result<Int>) -> Unit) = viewModelScope.launch {
        onResult(battleMacroRepository.importFromJson(rawJson))
    }
    fun resetBattleMacros() = viewModelScope.launch { battleMacroRepository.resetDefaults() }

    /** 遭遇战 / 新的一天奖励 自动检测状态（开关已在设置页账号分组下）。 */
    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state

    fun setLanguage(lang: String) = viewModelScope.launch { repo.setLanguage(lang) }
    fun setThemeMode(mode: String) = viewModelScope.launch { repo.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.setDynamicColor(enabled) }
    fun setFullscreenMode(enabled: Boolean) = viewModelScope.launch { repo.setFullscreenMode(enabled) }
    fun setInPlaceRotation(enabled: Boolean) = viewModelScope.launch { repo.setInPlaceRotation(enabled) }
    fun setLandscapeRotationMode(mode: String) = viewModelScope.launch { repo.setLandscapeRotationMode(mode) }
    fun setHvBaseUrl(url: String) = viewModelScope.launch { repo.setHvBaseUrl(url) }
    fun setEhBaseUrl(url: String) = viewModelScope.launch { repo.setEhBaseUrl(url) }
    fun setBattleBuffDisplay(mode: String) = viewModelScope.launch { repo.setBattleBuffDisplay(mode) }
    fun setBattleShowHitEffects(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowHitEffects(enabled) }
    fun setBattleShowStatusBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowStatusBar(enabled) }
    fun setBattleShowEnemyList(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowEnemyList(enabled) }
    fun setBattleShowQuickBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowQuickBar(enabled) }
    fun setBattleShowActionBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowActionBar(enabled) }
    fun setBattleShowLogDrawer(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowLogDrawer(enabled) }
    fun setBattleShowCustomBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowCustomBar(enabled) }
    fun setBattleLayoutOrder(order: List<BattleModuleSlot>) = viewModelScope.launch { repo.setBattleLayoutOrder(order) }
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

    fun checkEncounterNow() = viewModelScope.launch {
        newsMonitorManager.checkNewsNow(force = true, renotifyIfActive = true)
    }

    fun saveProxy(
        enabled: Boolean, type: String, host: String, port: Int,
        user: String = "", pass: String = "",
        scope: String? = null,
        ehBaseUrl: String? = null,
    ) = viewModelScope.launch {
        repo.saveProxy(enabled, type, host, port, user, pass, scope = scope, ehBaseUrl = ehBaseUrl)
        webViewProxyManager.applyProxy(
            prefs.value.copy(
                proxyEnabled = enabled,
                proxyType = type,
                proxyScope = scope ?: prefs.value.proxyScope,
                proxyHost = host,
                proxyPort = port,
                proxyUser = user,
                proxyPass = pass,
                ehBaseUrl = ehBaseUrl ?: prefs.value.ehBaseUrl,
            )
        )
    }

    // ── 手动通讯延迟检测（不限制点击次数） ──────────────────────────────────────
    private val _pingState = MutableStateFlow(EndpointPingUiState())
    val pingState: StateFlow<EndpointPingUiState> = _pingState.asStateFlow()

    fun pingEndpoint(url: String) = viewModelScope.launch {
        val nextCount = _pingState.value.testCount + 1
        _pingState.value = _pingState.value.copy(isPinging = true, testCount = nextCount)
        val result = backupManager.pingEndpoint(url)
        _pingState.value = _pingState.value.copy(isPinging = false, lastResult = result)
    }

    // ── 数据备份与恢复（本地 JSON + WebDAV） ────────────────────────────────────
    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    fun currentMemberId(): String? = backupManager.currentMemberId()

    fun clearBackupMessage() {
        _backupState.value = _backupState.value.copy(statusMessage = null, isError = false)
    }

    fun dismissUidMismatch() {
        _backupState.value = _backupState.value.copy(pendingMismatch = null)
    }

    fun confirmUidMismatchImport() {
        val pending = _backupState.value.pendingMismatch ?: return
        _backupState.value = _backupState.value.copy(pendingMismatch = null)
        performImport(pending.rawJson, pending.sourceLabel)
    }

    fun exportBackupJson(onReady: (Result<String>) -> Unit) = viewModelScope.launch {
        _backupState.value = BackupUiState(isBusy = true)
        val res = runCatching { backupManager.exportBackupJson() }
        _backupState.value = BackupUiState(isBusy = false)
        onReady(res)
    }

    fun importBackupJson(rawJson: String, sourceLabel: String = "本地恢复") {
        val backupUid = backupManager.peekBackupMemberId(rawJson)
        val currentUid = backupManager.currentMemberId()
        if (backupUid != null && currentUid != null && backupUid != currentUid) {
            _backupState.value = BackupUiState(
                isBusy = false,
                pendingMismatch = BackupUidMismatch(
                    sourceLabel = sourceLabel,
                    backupMemberId = backupUid,
                    currentMemberId = currentUid,
                    rawJson = rawJson,
                ),
            )
            return
        }
        performImport(rawJson, sourceLabel)
    }

    private fun performImport(rawJson: String, sourceLabel: String) = viewModelScope.launch {
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.importBackupJson(rawJson)
        _backupState.value = res.fold(
            onSuccess = { summary ->
                BackupUiState(
                    isBusy = false,
                    statusMessage = "$sourceLabel 成功：${formatRestoreSummary(summary)}",
                    isError = false,
                )
            },
            onFailure = { e ->
                BackupUiState(
                    isBusy = false,
                    statusMessage = "$sourceLabel 失败：${e.localizedMessage ?: e.javaClass.simpleName}",
                    isError = true,
                )
            },
        )
    }

    fun saveWebDavConfig(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = false, statusMessage = "WebDAV 配置已保存", isError = false)
    }

    fun testWebDav(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.testWebDav(url, user, pass)
        _backupState.value = res.fold(
            onSuccess = { msg -> BackupUiState(isBusy = false, statusMessage = msg, isError = false) },
            onFailure = { e -> BackupUiState(isBusy = false, statusMessage = e.localizedMessage ?: "连接失败", isError = true) },
        )
    }

    fun uploadToWebDav(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.uploadToWebDav(url, user, pass, fileName)
        _backupState.value = res.fold(
            onSuccess = { msg -> BackupUiState(isBusy = false, statusMessage = msg, isError = false) },
            onFailure = { e -> BackupUiState(isBusy = false, statusMessage = e.localizedMessage ?: "上传失败", isError = true) },
        )
    }

    fun downloadFromWebDav(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val rawRes = backupManager.downloadWebDavRawJson(url, user, pass, fileName)
        rawRes.fold(
            onSuccess = { rawJson ->
                importBackupJson(rawJson, sourceLabel = "WebDAV 恢复")
            },
            onFailure = { e ->
                _backupState.value = BackupUiState(
                    isBusy = false,
                    statusMessage = "WebDAV 下载失败：${e.localizedMessage ?: e.javaClass.simpleName}",
                    isError = true,
                )
            },
        )
    }

    fun notifyLocalBackupMessage(message: String, isError: Boolean = false) {
        _backupState.value = BackupUiState(isBusy = false, statusMessage = message, isError = isError)
    }

    private fun formatRestoreSummary(s: BackupRestoreSummary): String = buildString {
        s.memberId?.let { append("[UID $it] ") }
        append("已恢复 ")
        val parts = mutableListOf<String>()
        if (s.restoredPrefs) parts += "基础设置"
        if (s.restoredLayout) parts += "界面布局"
        if (s.rulesCount > 0) parts += "${s.rulesCount} 条规则"
        if (s.macrosCount > 0) parts += "${s.macrosCount} 个快捷宏"
        if (s.mailCount > 0) parts += "${s.mailCount} 封邮寄记录"
        if (s.monsterLogCount > 0) parts += "${s.monsterLogCount} 条怪物送礼"
        if (s.shrineSessionCount > 0) parts += "${s.shrineSessionCount} 条献祭历史"
        append(if (parts.isEmpty()) "配置" else parts.joinToString("、"))
    }
}
