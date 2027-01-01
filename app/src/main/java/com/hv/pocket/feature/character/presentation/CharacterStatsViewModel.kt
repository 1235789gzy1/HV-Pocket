package com.hv.pocket.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.data.preferences.UiLayoutRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.bazaar.data.BazaarLotteryPage
import com.hv.pocket.feature.bazaar.data.BazaarSubPagesParser
import com.hv.pocket.feature.bazaar.data.LotteryAutoRefresher
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import com.hv.pocket.feature.bazaar.domain.MailMonitorState
import com.hv.pocket.feature.battle.data.PreBattleCheckRepository
import com.hv.pocket.feature.battle.data.PreBattleCheckState
import com.hv.pocket.feature.battle.domain.BattleStateManager
import com.hv.pocket.feature.character.data.CharacterOverviewRepository
import com.hv.pocket.feature.character.data.CharacterOverviewUiState
import com.hv.pocket.feature.character.data.CharacterSubPagesParser
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquippedAbilitiesCache
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.data.HomeCacheStore
import com.hv.pocket.feature.character.data.HvCustomFontHelper
import com.hv.pocket.feature.character.data.SettingsRadioOption
import com.hv.pocket.feature.news.data.NewsMonitorState
import com.hv.pocket.feature.news.domain.EncounterEnterResult
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeLotteryState(
    val isLoading: Boolean = false,
    val weaponLottery: BazaarLotteryPage? = null,
    val armorLottery: BazaarLotteryPage? = null,
)

data class StaminaDialogState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val energyDrinkCount: Int? = null,
    val candyCount: Int? = null,
    val errorMessage: String? = null,
    val restoredOnce: Boolean = false,
)

data class DifficultyDialogState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isSwitchingSet: Boolean = false,
    val isSwitchingPersona: Boolean = false,
    val options: List<SettingsRadioOption> = emptyList(),
    val selectedValue: String = "",
    val rawFormDefaults: Map<String, String> = emptyMap(),
    val activeSet: Int = 1,
    val availableSets: List<Int> = listOf(1),
    val setFormHiddenInputs: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
)

data class CustomFontPromptState(
    val visible: Boolean = false,
    val isApplying: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class CharacterStatsViewModel @Inject constructor(
    private val newsMonitorManager: NewsMonitorManager,
    private val battleStateManager: BattleStateManager,
    private val repository: CharacterOverviewRepository,
    private val httpClient: HvHttpClient,
    private val bazaarParser: BazaarSubPagesParser,
    private val characterSubPagesParser: CharacterSubPagesParser,
    private val equipmentParser: EquipmentParser,
    private val preferencesRepository: AppPreferencesRepository,
    private val equippedGearCache: EquippedGearCache,
    private val equippedAbilitiesCache: EquippedAbilitiesCache,
    private val preBattleCheckRepository: PreBattleCheckRepository,
    private val homeCacheStore: HomeCacheStore,
    private val uiLayoutRepository: UiLayoutRepository,
    private val lotteryAutoRefresher: LotteryAutoRefresher,
    private val mailMonitorManager: MailMonitorManager,
    private val customFontHelper: HvCustomFontHelper,
) : ViewModel() {

    fun toggleStatGroup(groupKey: String) {
        viewModelScope.launch { uiLayoutRepository.toggleHomeStatGroup(groupKey) }
    }

    val activeEquipmentSet: StateFlow<Int> = equippedGearCache.activeEquipmentSet
    val availableEquipmentSets: StateFlow<List<Int>> = equippedGearCache.availableEquipmentSets

    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state
    val mailMonitorState: StateFlow<MailMonitorState> = mailMonitorManager.state
    val uiState: StateFlow<CharacterOverviewUiState> = repository.state
    val preBattleCheck: StateFlow<PreBattleCheckState> = preBattleCheckRepository.state

    fun loadPreBattleCheck(force: Boolean = false, forcePersistent: Boolean = false) {
        viewModelScope.launch { preBattleCheckRepository.load(force = force, forcePersistent = forcePersistent) }
    }

    fun quickRepairEquipped(forcePersistent: Boolean = false) {
        viewModelScope.launch { preBattleCheckRepository.quickRepairEquipped(forcePersistent = forcePersistent) }
    }

    val appPrefs: StateFlow<AppPreferences> = preferencesRepository.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val isIsekaiMode: StateFlow<Boolean> = preferencesRepository.prefs
        .map { it.isekaiMode }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _lotteryState = MutableStateFlow(HomeLotteryState())
    val lotteryState: StateFlow<HomeLotteryState> = _lotteryState.asStateFlow()
    private var lastLotteryFetchAtMs: Long = 0L

    private val _staminaDialog = MutableStateFlow(StaminaDialogState())
    val staminaDialog: StateFlow<StaminaDialogState> = _staminaDialog.asStateFlow()

    private val _difficultyDialog = MutableStateFlow(DifficultyDialogState())
    val difficultyDialog: StateFlow<DifficultyDialogState> = _difficultyDialog.asStateFlow()

    private val _encounterFeedback = MutableStateFlow<Int?>(null)
    val encounterFeedback: StateFlow<Int?> = _encounterFeedback.asStateFlow()

    private val _isEnteringEncounter = MutableStateFlow(false)
    val isEnteringEncounter: StateFlow<Boolean> = _isEnteringEncounter.asStateFlow()

    private val _customFontPrompt = MutableStateFlow(CustomFontPromptState())
    val customFontPrompt: StateFlow<CustomFontPromptState> = _customFontPrompt.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureLoadedIfNeeded()
        }
        viewModelScope.launch {
            equippedGearCache.syncFromServer(force = false)
        }
        checkCustomFontOnceForCurrentWorld()
        refreshLotteries(force = false)
        // 保活服务/其他入口在后台刷新彩票缓存后，这里同步重新读取（不再触发网络请求）
        viewModelScope.launch {
            lotteryAutoRefresher.revision.collect {
                val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
                if (!isIsekai) applyCachedLottery(isIsekai = false)
            }
        }
        // 监听世界切换（包含桌面快捷方式与页内切换），同步清空弹窗/彩票并刷新装备缓存与字体检测
        viewModelScope.launch {
            preferencesRepository.prefs
                .map { it.isekaiMode }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    _staminaDialog.value = StaminaDialogState()
                    _difficultyDialog.value = DifficultyDialogState()
                    _lotteryState.value = HomeLotteryState()
                    equippedGearCache.syncFromServer(force = true)
                    refreshLotteries(force = true)
                    checkCustomFontOnceForCurrentWorld()
                }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            repository.refreshAll()
            equippedGearCache.syncFromServer(force = true)
        }
        refreshLotteries(force = true)
    }

    fun refreshLotteries(force: Boolean = true) {
        if (_lotteryState.value.isLoading) return
        viewModelScope.launch {
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            if (isIsekai) {
                _lotteryState.value = HomeLotteryState()
                return@launch
            }
            // 1) 先秒开本地缓存（不产生任何网络请求）
            applyCachedLottery(isIsekai)
            // 2) 只有手动刷新或跨过开奖边界时才真正请求；日常进入页面只读缓存，避免频繁请求。
            _lotteryState.update { it.copy(isLoading = force) }
            try {
                val refreshed = if (force) {
                    lotteryAutoRefresher.refreshNow()
                } else {
                    lotteryAutoRefresher.refreshIfDue()
                }
                if (refreshed) applyCachedLottery(isIsekai)
            } finally {
                _lotteryState.update { it.copy(isLoading = false) }
            }
        }
    }

    /** 从本地缓存刷新界面状态（不做任何网络请求）。 */
    private suspend fun applyCachedLottery(isIsekai: Boolean) {
        val cachedWeapon = homeCacheStore.loadLottery(isIsekai, isWeapon = true)
        val cachedArmor = homeCacheStore.loadLottery(isIsekai, isWeapon = false)
        if (cachedWeapon == null && cachedArmor == null) return
        lastLotteryFetchAtMs = maxOf(cachedWeapon?.fetchedAtMillis ?: 0L, cachedArmor?.fetchedAtMillis ?: 0L)
        _lotteryState.update {
            it.copy(
                weaponLottery = cachedWeapon?.page ?: it.weaponLottery,
                armorLottery = cachedArmor?.page ?: it.armorLottery,
            )
        }
    }

    fun fetchCurrencies() {
        viewModelScope.launch {
            repository.refreshCurrencies()
        }
    }

    fun adjustAttribute(key: String, delta: Int) = repository.adjustAttribute(key, delta)

    fun setAttributeTarget(key: String, targetValue: Int) = repository.setAttributeTarget(key, targetValue)

    fun resetAttributes() = repository.resetAttributes()

    fun applyAttributes() {
        viewModelScope.launch {
            repository.applyAttributes()
        }
    }

    fun switchPersona(personaId: String) {
        viewModelScope.launch {
            repository.switchPersona(personaId)
            equippedGearCache.invalidateEquipmentPage()
            equippedAbilitiesCache.invalidateAll()
            equippedGearCache.syncFromServer(force = true)
        }
    }

    fun renamePersona(newName: String) {
        viewModelScope.launch {
            repository.renamePersona(newName)
        }
    }

    fun createPersona(mode: String) {
        viewModelScope.launch {
            repository.createPersona(mode)
            equippedGearCache.invalidateEquipmentPage()
            equippedAbilitiesCache.invalidateAll()
            equippedGearCache.syncFromServer(force = true)
        }
    }

    fun dismissStatusMessage() = repository.dismissStatusMessage()

    fun checkNewsNow() {
        viewModelScope.launch {
            val cur = newsMonitorManager.state.value.currentEncounter
            // 仅当当前没有有效（ACTIVE）遭遇战时才强制请求 news.php，避免覆盖手里尚未打的旧 key
            val force = cur == null || cur.status != com.hv.pocket.feature.news.data.EncounterStatus.ACTIVE
            newsMonitorManager.checkNewsNow(force = force)
        }
    }

    fun markDawnHomeSeen(utcDate: String, sessionId: String, dismiss: Boolean = false) {
        newsMonitorManager.updateDawnHomeState(utcDate, sessionId, dismiss)
    }

    fun enterCachedEncounter() {
        if (_isEnteringEncounter.value) return
        viewModelScope.launch {
            _isEnteringEncounter.value = true
            try {
                when (newsMonitorManager.tryEnterCachedEncounter()) {
                    is EncounterEnterResult.EnteredBattle -> {
                        newsMonitorManager.clearCurrentEncounter()
                        battleStateManager.markInBattle()
                    }
                    is EncounterEnterResult.MarkedInvalid -> {
                        // 保留缓存记录（标记为 INVALIDATED），避免误删导致少打一场遭遇战
                        _encounterFeedback.value = R.string.encounter_enter_failed
                    }
                }
            } finally {
                _isEnteringEncounter.value = false
            }
        }
    }

    fun dismissFeedback() {
        _encounterFeedback.value = null
    }

    // ── Quick Stamina Recovery (Energy Drink +10 / Caffeinated Candy +5) ──────
    fun openStaminaDialog() {
        _staminaDialog.update {
            it.copy(isOpen = true, isLoading = true, errorMessage = null, restoredOnce = false)
        }
        refreshStaminaStock()
    }

    fun dismissStaminaDialog() {
        _staminaDialog.update { it.copy(isOpen = false, errorMessage = null) }
    }

    private fun refreshStaminaStock() {
        viewModelScope.launch {
            val res = httpClient.get(INVENTORY_URL)
            if (!res.isSuccess) {
                _staminaDialog.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            val inv = characterSubPagesParser.parseInventory(res.body)
            val energyDrink = inv.items.firstOrNull { it.name.equals("Energy Drink", ignoreCase = true) }?.quantity?.toInt() ?: 0
            val candy = inv.items.firstOrNull { it.name.equals("Caffeinated Candy", ignoreCase = true) }?.quantity?.toInt() ?: 0
            _staminaDialog.update {
                it.copy(
                    isLoading = false,
                    energyDrinkCount = energyDrink,
                    candyCount = candy,
                    errorMessage = null,
                )
            }
        }
    }

    fun useStaminaRestorative() {
        if (_staminaDialog.value.isSubmitting) return
        viewModelScope.launch {
            _staminaDialog.update { it.copy(isSubmitting = true, errorMessage = null) }
            val res = httpClient.postForm(HOME_URL, mapOf("recover" to "stamina"))
            if (!res.isSuccess) {
                _staminaDialog.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            repository.refreshCharacter()
            _staminaDialog.update { it.copy(isSubmitting = false, restoredOnce = true) }
            refreshStaminaStock()
        }
    }

    // ── Quick Difficulty / Equipment Set / Persona Switcher ───────────────────
    fun openDifficultyDialog() {
        _difficultyDialog.update {
            it.copy(
                isOpen = true,
                isLoading = true,
                errorMessage = null,
                activeSet = equippedGearCache.activeEquipmentSet.value,
                availableSets = equippedGearCache.availableEquipmentSets.value,
            )
        }
        viewModelScope.launch {
            val settingsDeferred = async { runCatching { httpClient.get(SETTINGS_URL) }.getOrNull() }
            val eqDeferred = async { runCatching { httpClient.get(EQUIP_URL) }.getOrNull() }
            val res = settingsDeferred.await()
            val eqRes = eqDeferred.await()

            val eqParsed = eqRes?.takeIf { it.isSuccess }?.let {
                equipmentParser.parseEquipmentPage(it.body, emptyMap())
            }
            if (eqParsed != null && eqParsed.isLoggedIn) {
                equippedGearCache.updateFromEquipmentPage(eqParsed)
            }
            val sets = eqParsed?.sets?.map { it.setNumber }?.distinct()?.sorted()?.takeIf { it.isNotEmpty() }
                ?: equippedGearCache.availableEquipmentSets.value
            val activeSet = eqParsed?.takeIf { it.isLoggedIn }?.activeSet
                ?: equippedGearCache.activeEquipmentSet.value

            if (res == null || !res.isSuccess) {
                _difficultyDialog.update {
                    it.copy(
                        isLoading = false,
                        activeSet = activeSet,
                        availableSets = sets,
                        setFormHiddenInputs = eqParsed?.setFormHiddenInputs.orEmpty(),
                        errorMessage = res?.errorMessage ?: "HTTP ${res?.statusCode ?: -1}",
                    )
                }
                return@launch
            }
            val parsed = characterSubPagesParser.parseSettings(res.body)
            val selected = parsed.challengeLevels.firstOrNull { it.selected }?.value
                ?: parsed.rawFormDefaults["difflevel"].orEmpty()
            _difficultyDialog.update {
                it.copy(
                    isLoading = false,
                    options = parsed.challengeLevels,
                    selectedValue = selected,
                    rawFormDefaults = parsed.rawFormDefaults,
                    activeSet = activeSet,
                    availableSets = sets,
                    setFormHiddenInputs = eqParsed?.setFormHiddenInputs.orEmpty(),
                    errorMessage = null,
                )
            }
        }
    }

    fun dismissDifficultyDialog() {
        _difficultyDialog.update { it.copy(isOpen = false, errorMessage = null) }
    }

    fun applyDifficulty(option: SettingsRadioOption) {
        val current = _difficultyDialog.value
        if (current.isSubmitting || current.isSwitchingSet || current.isSwitchingPersona) return
        viewModelScope.launch {
            _difficultyDialog.update { it.copy(isSubmitting = true, errorMessage = null) }
            val form = LinkedHashMap(current.rawFormDefaults)
            form["difflevel"] = option.value
            form["submit"] = "Apply Changes"
            val res = httpClient.postForm(SETTINGS_URL, form)
            if (!res.isSuccess) {
                _difficultyDialog.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            _difficultyDialog.update { it.copy(isOpen = false, isSubmitting = false, selectedValue = option.value) }
            repository.refreshCharacter()
        }
    }

    fun switchEquipmentSetFromQuickDialog(
        setNumber: Int,
        onSwitched: () -> Unit = {},
    ) {
        val current = _difficultyDialog.value
        if (current.isSubmitting || current.isSwitchingSet || current.isSwitchingPersona) return
        if (current.activeSet == setNumber) return
        viewModelScope.launch {
            _difficultyDialog.update { it.copy(isSwitchingSet = true, errorMessage = null) }
            val params = LinkedHashMap(current.setFormHiddenInputs)
            params["equip_set"] = setNumber.toString()
            val res = httpClient.postForm(EQUIP_URL, params)
            if (!res.isSuccess) {
                _difficultyDialog.update {
                    it.copy(isSwitchingSet = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            val parsed = equipmentParser.parseEquipmentPage(res.body, emptyMap())
            equippedGearCache.invalidateEquipmentPage()
            equippedAbilitiesCache.invalidateAll()
            if (parsed.isLoggedIn) {
                equippedGearCache.updateFromEquipmentPage(parsed)
                if (parsed.slots.isEmpty()) equippedGearCache.syncFromServer(force = true)
            }
            runCatching { repository.refreshCharacter() }
            _difficultyDialog.update {
                it.copy(
                    isSwitchingSet = false,
                    activeSet = if (parsed.isLoggedIn) parsed.activeSet else setNumber,
                    availableSets = parsed.sets.map { s -> s.setNumber }.distinct().sorted().ifEmpty { it.availableSets },
                    setFormHiddenInputs = parsed.setFormHiddenInputs.ifEmpty { it.setFormHiddenInputs },
                )
            }
            onSwitched()
        }
    }

    fun switchPersonaFromQuickDialog(
        personaId: String,
        onSwitched: () -> Unit = {},
    ) {
        val current = _difficultyDialog.value
        if (current.isSubmitting || current.isSwitchingSet || current.isSwitchingPersona) return
        viewModelScope.launch {
            _difficultyDialog.update { it.copy(isSwitchingPersona = true, errorMessage = null) }
            runCatching {
                repository.switchPersona(personaId)
                equippedGearCache.invalidateEquipmentPage()
                equippedAbilitiesCache.invalidateAll()
                equippedGearCache.syncFromServer(force = true)
            }
            _difficultyDialog.update { it.copy(isOpen = false, isSwitchingPersona = false) }
            onSwitched()
        }
    }

    private fun checkCustomFontOnceForCurrentWorld() {
        viewModelScope.launch {
            val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            if (isIsekai in checkedCustomFontWorlds) return@launch
            customFontHelper.checkCustomFontEnabled().onSuccess { enabled ->
                checkedCustomFontWorlds += isIsekai
                if (!enabled) {
                    _customFontPrompt.value = CustomFontPromptState(visible = true)
                }
            }
        }
    }

    fun enableCustomFontAndRefresh() {
        if (_customFontPrompt.value.isApplying) return
        viewModelScope.launch {
            _customFontPrompt.update { it.copy(isApplying = true, errorMessage = null) }
            customFontHelper.enableCustomFont()
                .onSuccess {
                    _customFontPrompt.value = CustomFontPromptState(visible = false)
                    refreshAll()
                }
                .onFailure { err ->
                    _customFontPrompt.update {
                        it.copy(
                            isApplying = false,
                            errorMessage = err.message ?: "开启失败，请前往「角色 → 游戏设置」手动勾选 Use Custom Font",
                        )
                    }
                }
        }
    }

    fun dismissCustomFontPrompt() {
        _customFontPrompt.value = CustomFontPromptState(visible = false)
    }

    // ── World Switcher (Persistent <-> Isekai) ────────────────────────────────
    fun switchWorld(toIsekai: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIsekaiMode(toIsekai)
        }
    }

    companion object {
        private val checkedCustomFontWorlds = java.util.Collections.synchronizedSet(mutableSetOf<Boolean>())
        private const val HOME_URL = "https://hentaiverse.org/"
        private const val EQUIP_URL = "https://hentaiverse.org/?s=Character&ss=eq"
        private const val INVENTORY_URL = "https://hentaiverse.org/?s=Character&ss=it"
        private const val SETTINGS_URL = "https://hentaiverse.org/?s=Character&ss=se"
        private const val WEAPON_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=lt"
        private const val ARMOR_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=la"
        private const val LOTTERY_TTL_MS = 5 * 60 * 1000L
    }
}
