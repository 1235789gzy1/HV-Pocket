package com.hv.pocket.feature.settings.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.network.WebViewProxyManager
import com.hv.pocket.core.service.KeepAliveController
import com.hv.pocket.core.ui.localizedContext
import com.hv.pocket.core.ui.resolveEffectiveLanguage
import com.hv.pocket.feature.battle.data.BattleMacroRepository
import com.hv.pocket.feature.battle.data.BattleRuleRepository
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
import com.hv.pocket.feature.battle.data.RuleSkillCatalogEntry
import com.hv.pocket.feature.battle.domain.BattleMacro
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.bazaar.data.LotteryAutoRefresher
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import com.hv.pocket.feature.bazaar.domain.MailMonitorState
import com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorManager
import com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorState
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot
import com.hv.pocket.feature.character.domain.TrainingPlanManager
import com.hv.pocket.feature.news.data.NewsMonitorState
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import com.hv.pocket.feature.settings.data.AppBackupManager
import com.hv.pocket.feature.settings.data.BackupExportOptions
import com.hv.pocket.feature.settings.data.BackupRestoreSummary
import com.hv.pocket.feature.settings.data.WebDavAutoBackupScheduler
import com.hv.pocket.feature.settings.data.EndpointPingResult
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
    val rawBytes: ByteArray,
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
    private val mailMonitorManager: MailMonitorManager,
    private val monsterLabMonitorManager: MonsterLabMonitorManager,
    private val trainingPlanManager: TrainingPlanManager,
    private val lotteryAutoRefresher: LotteryAutoRefresher,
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

    val isekaiBattleRules: StateFlow<List<BattleRule>> = battleRuleRepository.isekaiRules.stateIn(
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

    fun toggleBattleRule(id: String, enabled: Boolean, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.toggleRule(id, enabled, isIsekai) }
    fun moveBattleRule(id: String, delta: Int, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.moveRule(id, delta, isIsekai) }
    fun reorderBattleRule(fromId: String, toId: String, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.reorderRule(fromId, toId, isIsekai) }
    fun deleteBattleRule(id: String, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.deleteRule(id, isIsekai) }
    fun saveBattleRule(rule: BattleRule, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.updateRule(rule, isIsekai) }
    fun saveBattleRulesBatch(rules: List<BattleRule>, isIsekai: Boolean = false) =
        viewModelScope.launch { battleRuleRepository.updateRulesBatch(rules, isIsekai) }
    fun importBattleRules(
        rawJson: String,
        isIsekai: Boolean = false,
        overwrite: Boolean = false,
        forceTriggerKind: com.hv.pocket.feature.battle.domain.RuleTriggerKind? = null,
        onResult: (Result<Int>) -> Unit,
    ) =
        viewModelScope.launch {
            onResult(battleRuleRepository.importFromJson(rawJson, isIsekai, overwrite, forceTriggerKind))
        }
    fun syncBattleRulesBetweenWorlds(fromIsekai: Boolean, overwrite: Boolean, onDone: (Int) -> Unit = {}) =
        viewModelScope.launch {
            val count = battleRuleRepository.syncRulesBetweenWorlds(fromIsekai, overwrite)
            onDone(count)
        }
    fun toggleBattleMacro(id: String, enabled: Boolean) = viewModelScope.launch { battleMacroRepository.toggleMacro(id, enabled) }
    fun moveBattleMacro(id: String, delta: Int) = viewModelScope.launch { battleMacroRepository.moveMacro(id, delta) }
    fun deleteBattleMacro(id: String) = viewModelScope.launch { battleMacroRepository.deleteMacro(id) }
    fun saveBattleMacro(macro: BattleMacro) = viewModelScope.launch { battleMacroRepository.updateMacro(macro) }
    fun importBattleMacros(rawJson: String, onResult: (Result<Int>) -> Unit) = viewModelScope.launch {
        onResult(battleMacroRepository.importFromJson(rawJson))
    }
    fun resetBattleMacros() = viewModelScope.launch { battleMacroRepository.resetDefaults() }

    /** 遭遇战 / 新的一天奖励 自动检测状态。 */
    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state

    /** 莫古力新邮件监控状态。 */
    val mailMonitorState: StateFlow<MailMonitorState> = mailMonitorManager.state

    /** 怪物实验室收礼监控状态。 */
    val monsterLabMonitorState: StateFlow<MonsterLabMonitorState> = monsterLabMonitorManager.state

    private val _watchedTrainingSnapshot = MutableStateFlow<Pair<String?, Long>>(null to 0L)
    val watchedTrainingSnapshot: StateFlow<Pair<String?, Long>> = _watchedTrainingSnapshot.asStateFlow()

    fun refreshWatchedTrainingSnapshot() = viewModelScope.launch {
        _watchedTrainingSnapshot.value = trainingPlanManager.watchedTrainingSnapshot()
    }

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
    fun setBattleShowSpikeHitEffects(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowSpikeHitEffects(enabled) }
    fun setBattleShowMonsterHp(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowMonsterHp(enabled) }
    fun setBattleShortenMonsterHpBars(enabled: Boolean) = viewModelScope.launch { repo.setBattleShortenMonsterHpBars(enabled) }
    fun setBattleQuickBarAutoCompact(enabled: Boolean) = viewModelScope.launch { repo.setBattleQuickBarAutoCompact(enabled) }
    fun setBattleRiddleAlert(enabled: Boolean) = viewModelScope.launch { repo.setBattleRiddleAlert(enabled) }
    fun setBattlePipAutoEnter(enabled: Boolean) = viewModelScope.launch { repo.setBattlePipAutoEnter(enabled) }
    fun setBattleDisableSparkAlert(enabled: Boolean) = viewModelScope.launch { repo.setBattleDisableSparkAlert(enabled) }
    fun setBattleShowStatusBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowStatusBar(enabled) }
    fun setBattleShowEnemyList(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowEnemyList(enabled) }
    fun setBattleShowQuickBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowQuickBar(enabled) }
    fun setBattleShowActionBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowActionBar(enabled) }
    fun setBattleShowLogDrawer(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowLogDrawer(enabled) }
    fun setBattleShowCustomBar(enabled: Boolean) = viewModelScope.launch { repo.setBattleShowCustomBar(enabled) }
    fun setBattleShortcutLayout(columns: Int, rows: Int) = viewModelScope.launch {
        repo.setBattleShortcutLayout(columns, rows)
    }
    fun setBattleLayoutOrder(order: List<BattleModuleSlot>) = viewModelScope.launch { repo.setBattleLayoutOrder(order) }
    fun setEquipAffixDisplay(mode: String) = viewModelScope.launch { repo.setEquipAffixDisplay(mode) }
    fun setAutoCheckUpdateEnabled(enabled: Boolean) = viewModelScope.launch { repo.setAutoCheckUpdateEnabled(enabled) }
    fun setUpdateChannel(channel: String) = viewModelScope.launch { repo.setUpdateChannel(channel) }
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

    fun setEncounterIntervalMinutes(minutes: Int) = viewModelScope.launch {
        val safe = minutes.coerceIn(1, 180)
        repo.setDaemonEncounterIntervalMin(safe)
        newsMonitorManager.setCheckIntervalMinutes(safe)
    }

    fun checkEncounterNow() = viewModelScope.launch {
        newsMonitorManager.checkNewsNow(force = true, renotifyIfActive = true)
    }

    fun setDaemonTrainingEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setDaemonTrainingEnabled(enabled)
    }

    fun setDaemonTrainingIntervalMin(minutes: Int) = viewModelScope.launch {
        repo.setDaemonTrainingIntervalMin(minutes)
    }

    fun setDaemonLotteryEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setDaemonLotteryEnabled(enabled)
    }

    fun setDaemonLotteryUtcHours(hoursCsv: String) = viewModelScope.launch {
        repo.setDaemonLotteryUtcHours(hoursCsv)
    }

    fun refreshLotteryNow() = viewModelScope.launch {
        lotteryAutoRefresher.refreshNow()
    }

    fun setDaemonMailEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setDaemonMailEnabled(enabled)
        if (enabled) {
            mailMonitorManager.scheduleNextBackgroundCheck(prefs.value.daemonMailIntervalMin.toLong())
        } else {
            mailMonitorManager.cancelBackgroundCheck()
        }
    }

    fun setDaemonMailIntervalMin(minutes: Int) = viewModelScope.launch {
        val safe = minutes.coerceIn(1, 180)
        repo.setDaemonMailIntervalMin(safe)
        if (prefs.value.daemonMailEnabled) {
            mailMonitorManager.scheduleNextBackgroundCheck(safe.toLong())
        }
    }

    fun setDaemonMailInAppPopup(enabled: Boolean) = viewModelScope.launch {
        repo.setDaemonMailInAppPopup(enabled)
    }

    fun checkMailNow() = viewModelScope.launch {
        mailMonitorManager.checkMailNow(force = true)
    }

    fun setDaemonMonsterLabEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.setDaemonMonsterLabEnabled(enabled)
        if (enabled) {
            monsterLabMonitorManager.scheduleNextBackgroundCheck(prefs.value.daemonMonsterLabIntervalHours.toLong())
        } else {
            monsterLabMonitorManager.cancelBackgroundCheck()
        }
    }

    fun setDaemonMonsterLabIntervalHours(hours: Int) = viewModelScope.launch {
        val safe = hours.coerceIn(1, 24)
        repo.setDaemonMonsterLabIntervalHours(safe)
        if (prefs.value.daemonMonsterLabEnabled) {
            monsterLabMonitorManager.scheduleNextBackgroundCheck(safe.toLong())
        }
    }

    fun checkMonsterLabNow() = viewModelScope.launch {
        monsterLabMonitorManager.checkMonsterLabNow(force = true)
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

    // ── 手动通讯延迟检测（不限制点击次数，支持自定义超时并自动丢弃超时请求） ──
    private val _pingState = MutableStateFlow(EndpointPingUiState())
    val pingState: StateFlow<EndpointPingUiState> = _pingState.asStateFlow()
    private var pingJob: kotlinx.coroutines.Job? = null

    fun setPingTimeoutMs(timeoutMs: Long) = viewModelScope.launch {
        repo.setPingTimeoutMs(timeoutMs)
    }

    fun pingEndpoint(url: String, timeoutMs: Long = prefs.value.pingTimeoutMs) {
        pingJob?.cancel()
        val nextCount = _pingState.value.testCount + 1
        _pingState.value = _pingState.value.copy(isPinging = true, testCount = nextCount)
        pingJob = viewModelScope.launch {
            val result = backupManager.pingEndpoint(url, timeoutMs)
            _pingState.value = _pingState.value.copy(isPinging = false, lastResult = result)
        }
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

    fun decodeExportOptions(raw: String): BackupExportOptions = backupManager.decodeExportOptions(raw)

    fun saveBackupExportOptions(options: BackupExportOptions) = viewModelScope.launch {
        repo.saveBackupExportOptionsJson(backupManager.encodeExportOptions(options))
    }

    fun saveWebDavAutoBackup(
        enabled: Boolean,
        intervalValue: Int,
        intervalUnit: String,
    ) = viewModelScope.launch {
        val safeVal = intervalValue.coerceIn(1, 9999)
        repo.saveWebDavAutoBackupConfig(enabled, safeVal, intervalUnit)
        if (enabled) {
            WebDavAutoBackupScheduler.scheduleNext(context, safeVal, intervalUnit)
        } else {
            WebDavAutoBackupScheduler.cancel(context)
        }
    }

    fun confirmUidMismatchImport() {
        val pending = _backupState.value.pendingMismatch ?: return
        _backupState.value = _backupState.value.copy(pendingMismatch = null)
        performImport(pending.rawBytes, pending.sourceLabel)
    }

    fun exportBackupZip(
        options: BackupExportOptions = BackupExportOptions(),
        onReady: (Result<ByteArray>) -> Unit,
    ) = viewModelScope.launch {
        repo.saveBackupExportOptionsJson(backupManager.encodeExportOptions(options))
        _backupState.value = BackupUiState(isBusy = true)
        val res = runCatching { backupManager.exportBackupZipBytes(options) }
        _backupState.value = BackupUiState(isBusy = false)
        onReady(res)
    }

    private fun lctx(): Context = context.localizedContext(prefs.value.language)

    fun importBackupBytes(rawBytes: ByteArray, sourceLabel: String? = null) {
        val label = sourceLabel ?: lctx().getString(R.string.backup_source_local)
        val backupUid = backupManager.peekBackupMemberId(rawBytes)
        val currentUid = backupManager.currentMemberId()
        if (backupUid != null && currentUid != null && backupUid != currentUid) {
            _backupState.value = BackupUiState(
                isBusy = false,
                pendingMismatch = BackupUidMismatch(
                    sourceLabel = label,
                    backupMemberId = backupUid,
                    currentMemberId = currentUid,
                    rawBytes = rawBytes,
                ),
            )
            return
        }
        performImport(rawBytes, label)
    }

    private fun performImport(rawBytes: ByteArray, sourceLabel: String) = viewModelScope.launch {
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.importBackupBytes(rawBytes)
        val ctx = lctx()
        _backupState.value = res.fold(
            onSuccess = { summary ->
                BackupUiState(
                    isBusy = false,
                    statusMessage = ctx.getString(R.string.backup_restore_ok, sourceLabel, formatRestoreSummary(summary)),
                    isError = false,
                )
            },
            onFailure = { e ->
                BackupUiState(
                    isBusy = false,
                    statusMessage = ctx.getString(R.string.backup_restore_fail, sourceLabel, e.localizedMessage ?: e.javaClass.simpleName),
                    isError = true,
                )
            },
        )
    }

    fun saveWebDavConfig(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(
            isBusy = false,
            statusMessage = lctx().getString(R.string.backup_webdav_saved),
            isError = false,
        )
    }

    fun testWebDav(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.testWebDav(url, user, pass)
        val ctx = lctx()
        _backupState.value = res.fold(
            onSuccess = { msg -> BackupUiState(isBusy = false, statusMessage = msg, isError = false) },
            onFailure = { e -> BackupUiState(isBusy = false, statusMessage = e.localizedMessage ?: ctx.getString(R.string.backup_webdav_conn_fail), isError = true) },
        )
    }

    fun uploadToWebDav(
        url: String,
        user: String,
        pass: String,
        fileName: String,
        options: BackupExportOptions = BackupExportOptions(),
    ) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val res = backupManager.uploadToWebDav(url, user, pass, fileName, options)
        val ctx = lctx()
        _backupState.value = res.fold(
            onSuccess = { msg -> BackupUiState(isBusy = false, statusMessage = msg, isError = false) },
            onFailure = { e -> BackupUiState(isBusy = false, statusMessage = e.localizedMessage ?: ctx.getString(R.string.backup_webdav_upload_fail), isError = true) },
        )
    }

    fun downloadFromWebDav(url: String, user: String, pass: String, fileName: String) = viewModelScope.launch {
        repo.saveWebDavConfig(url, user, pass, fileName)
        _backupState.value = BackupUiState(isBusy = true)
        val rawRes = backupManager.downloadWebDavBytes(url, user, pass, fileName)
        val ctx = lctx()
        rawRes.fold(
            onSuccess = { bytes ->
                importBackupBytes(bytes, sourceLabel = ctx.getString(R.string.backup_source_webdav))
            },
            onFailure = { e ->
                _backupState.value = BackupUiState(
                    isBusy = false,
                    statusMessage = ctx.getString(R.string.backup_webdav_download_fail, e.localizedMessage ?: e.javaClass.simpleName),
                    isError = true,
                )
            },
        )
    }

    fun notifyLocalBackupMessage(message: String, isError: Boolean = false) {
        _backupState.value = BackupUiState(isBusy = false, statusMessage = message, isError = isError)
    }

    private fun formatRestoreSummary(s: BackupRestoreSummary): String {
        val ctx = lctx()
        val isZh = resolveEffectiveLanguage(prefs.value.language) == "zh"
        val parts = mutableListOf<String>()
        if (s.restoredPrefs) parts += ctx.getString(R.string.backup_summary_prefs)
        if (s.restoredLayout) parts += ctx.getString(R.string.backup_summary_layout)
        if (s.rulesCount > 0) parts += ctx.getString(R.string.backup_summary_rules, s.rulesCount)
        if (s.macrosCount > 0) parts += ctx.getString(R.string.backup_summary_macros, s.macrosCount)
        if (s.mailCount > 0) parts += ctx.getString(R.string.backup_summary_mails, s.mailCount)
        if (s.monsterLogCount > 0) parts += ctx.getString(R.string.backup_summary_monster_logs, s.monsterLogCount)
        if (s.shrineSessionCount > 0) parts += ctx.getString(R.string.backup_summary_shrine, s.shrineSessionCount)
        if (s.trainingPlanCount > 0) parts += ctx.getString(R.string.backup_summary_training, s.trainingPlanCount)
        if (s.battleHistoryCount > 0) parts += ctx.getString(R.string.backup_summary_battle_history, s.battleHistoryCount)
        if (s.restoredCookies) parts += ctx.getString(R.string.backup_summary_cookies)
        val joined = if (parts.isEmpty()) ctx.getString(R.string.backup_summary_fallback) else parts.joinToString(if (isZh) "、" else ", ")
        val prefix = s.memberId?.let { "[UID $it] " }.orEmpty()
        return prefix + ctx.getString(R.string.backup_summary_prefix, joined)
    }
}
