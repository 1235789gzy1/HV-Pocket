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
    private val battleRuleRepository: BattleRuleRepository,
    private val battleMacroRepository: BattleMacroRepository,
    private val equippedGearCache: EquippedGearCache,
    private val equippedBattleItemsCache: EquippedBattleItemsCache,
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
    fun setHvBaseUrl(url: String) = viewModelScope.launch { repo.setHvBaseUrl(url) }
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
