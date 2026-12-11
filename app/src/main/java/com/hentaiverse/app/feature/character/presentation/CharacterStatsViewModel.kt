package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.data.preferences.UiLayoutRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarLotteryPage
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.battle.data.PreBattleCheckRepository
import com.hentaiverse.app.feature.battle.data.PreBattleCheckState
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.character.data.CharacterOverviewRepository
import com.hentaiverse.app.feature.character.data.CharacterOverviewUiState
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.EquippedGearCache
import com.hentaiverse.app.feature.character.data.HomeCacheStore
import com.hentaiverse.app.feature.character.data.SettingsRadioOption
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.domain.EncounterEnterResult
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val options: List<SettingsRadioOption> = emptyList(),
    val selectedValue: String = "",
    val rawFormDefaults: Map<String, String> = emptyMap(),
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
    private val preferencesRepository: AppPreferencesRepository,
    private val equippedGearCache: EquippedGearCache,
    private val preBattleCheckRepository: PreBattleCheckRepository,
    private val homeCacheStore: HomeCacheStore,
    private val uiLayoutRepository: UiLayoutRepository,
) : ViewModel() {

    fun toggleStatGroup(groupKey: String) {
        viewModelScope.launch { uiLayoutRepository.toggleHomeStatGroup(groupKey) }
    }

    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state
    val uiState: StateFlow<CharacterOverviewUiState> = repository.state
    val preBattleCheck: StateFlow<PreBattleCheckState> = preBattleCheckRepository.state

    fun loadPreBattleCheck(force: Boolean = false) {
        viewModelScope.launch { preBattleCheckRepository.load(force) }
    }

    fun quickRepairEquipped() {
        viewModelScope.launch { preBattleCheckRepository.quickRepairEquipped() }
    }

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

    init {
        viewModelScope.launch {
            repository.ensureLoadedIfNeeded()
        }
        viewModelScope.launch {
            equippedGearCache.syncFromServer(force = false)
        }
        refreshLotteries(force = false)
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
            val now = System.currentTimeMillis()
            val cachedWeapon = homeCacheStore.loadLottery(isIsekai, isWeapon = true)
            val cachedArmor = homeCacheStore.loadLottery(isIsekai, isWeapon = false)

            // 冷启动或切换世界时先立即展示本地缓存的当期彩票
            if (cachedWeapon != null || cachedArmor != null) {
                _lotteryState.update {
                    it.copy(
                        weaponLottery = cachedWeapon?.page ?: it.weaponLottery,
                        armorLottery = cachedArmor?.page ?: it.armorLottery,
                    )
                }
            }

            // 武器彩票 UTC 00:00 开奖，防具彩票 UTC 12:00 开奖：未开奖且已有本期缓存时跳过网络请求
            val needWeapon = force || HomeCacheStore.shouldRefreshLottery(
                lastFetchedMillis = cachedWeapon?.fetchedAtMillis ?: 0L,
                nowMillis = now,
                isWeapon = true,
            )
            val needArmor = force || HomeCacheStore.shouldRefreshLottery(
                lastFetchedMillis = cachedArmor?.fetchedAtMillis ?: 0L,
                nowMillis = now,
                isWeapon = false,
            )
            if (!needWeapon && !needArmor) return@launch

            _lotteryState.update { it.copy(isLoading = true) }
            try {
                val weaponDeferred = if (needWeapon) async { httpClient.get(WEAPON_LOTTERY_URL) } else null
                val armorDeferred = if (needArmor) async { httpClient.get(ARMOR_LOTTERY_URL) } else null
                val weaponRes = weaponDeferred?.await()
                val armorRes = armorDeferred?.await()
                val weaponPage = if (weaponRes != null && weaponRes.isSuccess) {
                    bazaarParser.parseLottery(weaponRes.body, isWeapon = true).takeIf { it.isLoggedIn }
                } else null
                val armorPage = if (armorRes != null && armorRes.isSuccess) {
                    bazaarParser.parseLottery(armorRes.body, isWeapon = false).takeIf { it.isLoggedIn }
                } else null
                val fetchedAt = System.currentTimeMillis()
                if (weaponPage != null) {
                    homeCacheStore.saveLottery(isIsekai, isWeapon = true, page = weaponPage, fetchedAtMillis = fetchedAt)
                }
                if (armorPage != null) {
                    homeCacheStore.saveLottery(isIsekai, isWeapon = false, page = armorPage, fetchedAtMillis = fetchedAt)
                }
                if (weaponPage != null || armorPage != null) {
                    lastLotteryFetchAtMs = fetchedAt
                }
                _lotteryState.update {
                    it.copy(
                        isLoading = false,
                        weaponLottery = weaponPage ?: it.weaponLottery,
                        armorLottery = armorPage ?: it.armorLottery,
                    )
                }
            } catch (_: Throwable) {
                _lotteryState.update { it.copy(isLoading = false) }
            }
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
            equippedGearCache.syncFromServer(force = true)
        }
    }

    fun dismissStatusMessage() = repository.dismissStatusMessage()

    fun checkNewsNow() {
        viewModelScope.launch {
            val cur = newsMonitorManager.state.value.currentEncounter
            // 仅当当前没有有效（ACTIVE）遭遇战时才强制请求 news.php，避免覆盖手里尚未打的旧 key
            val force = cur == null || cur.status != com.hentaiverse.app.feature.news.data.EncounterStatus.ACTIVE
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

    // ── Quick Difficulty Switcher (?s=Character&ss=se) ────────────────────────
    fun openDifficultyDialog() {
        _difficultyDialog.update {
            it.copy(isOpen = true, isLoading = true, errorMessage = null)
        }
        viewModelScope.launch {
            val res = httpClient.get(SETTINGS_URL)
            if (!res.isSuccess) {
                _difficultyDialog.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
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
        if (current.isSubmitting) return
        viewModelScope.launch {
            _difficultyDialog.update { it.copy(isSubmitting = true, errorMessage = null) }
            val form = LinkedHashMap(current.rawFormDefaults)
            form["difflevel"] = option.value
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

    // ── World Switcher (Persistent <-> Isekai) ────────────────────────────────
    fun switchWorld(toIsekai: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIsekaiMode(toIsekai)
            repository.hydrateFromCacheIfEmpty(forceApply = true)
            repository.refreshAll()
            equippedGearCache.syncFromServer(force = true)
            refreshLotteries(force = true)
        }
    }

    companion object {
        private const val HOME_URL = "https://hentaiverse.org/"
        private const val INVENTORY_URL = "https://hentaiverse.org/?s=Character&ss=it"
        private const val SETTINGS_URL = "https://hentaiverse.org/?s=Character&ss=se"
        private const val WEAPON_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=lt"
        private const val ARMOR_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=la"
        private const val LOTTERY_TTL_MS = 5 * 60 * 1000L
    }
}
