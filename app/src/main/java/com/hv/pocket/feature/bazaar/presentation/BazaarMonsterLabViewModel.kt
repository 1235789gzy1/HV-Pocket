package com.hv.pocket.feature.bazaar.presentation

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.R
import com.hv.pocket.core.hv.ItemPriceRepository
import com.hv.pocket.core.hv.ItemPriceSnapshot
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.bazaar.data.MonsterBatchProgress
import com.hv.pocket.feature.bazaar.data.MonsterDetailPage
import com.hv.pocket.feature.bazaar.data.MonsterGiftBatch
import com.hv.pocket.feature.bazaar.data.MonsterLabCatalog
import com.hv.pocket.feature.bazaar.data.MonsterLabParser
import com.hv.pocket.feature.bazaar.data.MonsterLabPersistedData
import com.hv.pocket.feature.bazaar.data.MonsterLabRepository
import com.hv.pocket.feature.bazaar.data.MonsterUpgradeCalculator
import com.hv.pocket.feature.bazaar.data.MonsterUpgradePreset
import com.hv.pocket.feature.bazaar.data.ParsedMonsterCreatePage
import com.hv.pocket.feature.character.data.CharacterSubPagesParser
import com.hv.pocket.feature.character.data.HomeCacheStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MonsterSortKey {
    SLOT,
    GIFTS,
    WINS,
    KILLS,
    MORALE,
    HUNGER,
    POWER_LEVEL,
}

data class MonsterStatsRefreshProgress(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
)

enum class MonsterDisplayMode {
    PAGINATED_20,
    ALL,
}

data class MonsterLabStatus(@StringRes val resId: Int, val number: Int? = null)

data class MonsterCreateError(
    @StringRes val resId: Int? = null,
    val number: Int? = null,
    val rawMessage: String? = null,
)

private data class MonsterCreateInternalState(
    val showDialog: Boolean = false,
    val isLoadingPage: Boolean = false,
    val createPage: ParsedMonsterCreatePage? = null,
    val slotUrl: String? = null,
    val isCreating: Boolean = false,
    val error: MonsterCreateError? = null,
)

data class SingleUpgradeDraft(
    val crystalTargets: Map<String, Int> = emptyMap(),
    val chaosTargets: Map<String, Int> = emptyMap(),
    val renameText: String? = null,
)

data class BatchTemplateDraft(
    val selectedSlots: Set<Int> = emptySet(),
    val initializedSelection: Boolean = false,
    val enableRename: Boolean = true,
    val renameTemplate: String = "Mob-{00n}",
    val startNumberText: String = "1",
    val crystalTargets: Map<String, Int> = emptyMap(),
    val chaosTargets: Map<String, Int> = emptyMap(),
)

data class MonsterDetailUiState(
    val slot: Int? = null,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val page: MonsterDetailPage? = null,
    val statusText: String? = null,
    val errorText: String? = null,
)

data class MonsterLabUiState(
    val data: MonsterLabPersistedData = MonsterLabPersistedData(),
    val isLoading: Boolean = false,
    val statusMessage: MonsterLabStatus? = null,
    val sortKey: MonsterSortKey = MonsterSortKey.SLOT,
    val sortAscending: Boolean = true,
    val displayMode: MonsterDisplayMode = MonsterDisplayMode.PAGINATED_20,
    val currentPage: Int = 0,
    val showEmptySlots: Boolean = true,
    val showCreateDialog: Boolean = false,
    val isLoadingCreatePage: Boolean = false,
    val createPage: ParsedMonsterCreatePage? = null,
    val createSlotUrl: String? = null,
    val isCreatingMonster: Boolean = false,
    val createError: MonsterCreateError? = null,
)

@HiltViewModel
class BazaarMonsterLabViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: MonsterLabParser,
    private val repository: MonsterLabRepository,
    private val itemPriceRepository: ItemPriceRepository,
    private val subPagesParser: CharacterSubPagesParser,
) : ViewModel() {

    val itemPrices: StateFlow<ItemPriceSnapshot> = itemPriceRepository.snapshot

    private val _detailState = MutableStateFlow(MonsterDetailUiState())
    val detailState: StateFlow<MonsterDetailUiState> = _detailState.asStateFlow()

    private val _batchProgress = MutableStateFlow(MonsterBatchProgress())
    val batchProgress: StateFlow<MonsterBatchProgress> = _batchProgress.asStateFlow()

    private val _statsRefreshProgress = MutableStateFlow(MonsterStatsRefreshProgress())
    val statsRefreshProgress: StateFlow<MonsterStatsRefreshProgress> = _statsRefreshProgress.asStateFlow()

    private val _singleDrafts = MutableStateFlow<Map<Int, SingleUpgradeDraft>>(emptyMap())
    val singleDrafts: StateFlow<Map<Int, SingleUpgradeDraft>> = _singleDrafts.asStateFlow()

    private val _batchDraft = MutableStateFlow(BatchTemplateDraft())
    val batchDraft: StateFlow<BatchTemplateDraft> = _batchDraft.asStateFlow()

    private val _giftPopupBatches = MutableStateFlow<List<MonsterGiftBatch>>(emptyList())
    val giftPopupBatches: StateFlow<List<MonsterGiftBatch>> = _giftPopupBatches.asStateFlow()

    init {
        // 后台巡检收到礼物时会将批次暂存在 unviewedGiftBatches；打开怪物实验室时自动补弹送礼弹窗
        viewModelScope.launch {
            repository.data.collect { persisted ->
                if (persisted.unviewedGiftBatches.isNotEmpty() && _giftPopupBatches.value.isEmpty()) {
                    _giftPopupBatches.value = persisted.unviewedGiftBatches
                }
            }
        }
    }

    fun dismissGiftPopup() {
        _giftPopupBatches.value = emptyList()
        viewModelScope.launch {
            repository.clearUnviewedGiftBatches()
        }
    }

    private var batchJob: Job? = null
    private var statsRefreshJob: Job? = null
    private var lastFeedAllFieldName: String = "food_action"
    private var lastUnlockSlotFieldName: String = "unlock_slot"

    private val loadingFlow = MutableStateFlow(false)
    private val messageFlow = MutableStateFlow<MonsterLabStatus?>(null)
    private val sortKeyFlow = MutableStateFlow(MonsterSortKey.SLOT)
    private val sortAscFlow = MutableStateFlow(true)
    private val displayModeFlow = MutableStateFlow(MonsterDisplayMode.PAGINATED_20)
    private val currentPageFlow = MutableStateFlow(0)
    private val showEmptyFlow = MutableStateFlow(true)
    private val createStateFlow = MutableStateFlow(MonsterCreateInternalState())

    val uiState: StateFlow<MonsterLabUiState> = combine(
        repository.data,
        loadingFlow,
        messageFlow,
        sortKeyFlow,
        sortAscFlow,
        displayModeFlow,
        currentPageFlow,
        showEmptyFlow,
        createStateFlow,
    ) { values ->
        val data = values[0] as MonsterLabPersistedData
        val loading = values[1] as Boolean
        val msg = values[2] as MonsterLabStatus?
        val sortKey = values[3] as MonsterSortKey
        val sortAsc = values[4] as Boolean
        val mode = values[5] as MonsterDisplayMode
        val page = values[6] as Int
        val showEmpty = values[7] as Boolean
        val create = values[8] as MonsterCreateInternalState

        MonsterLabUiState(
            data = data,
            isLoading = loading,
            statusMessage = msg,
            sortKey = sortKey,
            sortAscending = sortAsc,
            displayMode = mode,
            currentPage = page,
            showEmptySlots = showEmpty,
            showCreateDialog = create.showDialog,
            isLoadingCreatePage = create.isLoadingPage,
            createPage = create.createPage,
            createSlotUrl = create.slotUrl,
            isCreatingMonster = create.isCreating,
            createError = create.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonsterLabUiState(),
    )

    companion object {
        const val MONSTER_LAB_URL = "https://hentaiverse.org/?s=Bazaar&ss=ml"
        const val MONSTER_CREATE_URL = "https://hentaiverse.org/?s=Bazaar&ss=ml&create=new"
        const val INVENTORY_URL = "https://hentaiverse.org/?s=Character&ss=it"
        const val PAGE_SIZE = 20
    }

    /**
     * 按 UTC 00:00 跨日边界决定是否自动刷新（与武器彩票刷新机制一致）：
     * - 若已有缓存的怪物列表且上次刷新时间已晚于今日 UTC 00:00，则直接使用本地缓存，不再重复拉取；
     * - 手动点击刷新或执行喂食/解锁/创建等操作时仍会立即请求最新页面。
     */
    fun ensureLoadedForUtcDay() {
        if (loadingFlow.value) return
        viewModelScope.launch {
            val cached = repository.data.first()
            val shouldRefresh = cached.monsters.isEmpty() ||
                HomeCacheStore.shouldRefreshLottery(
                    lastFetchedMillis = cached.lastFetchedAtMillis,
                    nowMillis = System.currentTimeMillis(),
                    isWeapon = true,
                )
            if (shouldRefresh) {
                fetchMonsterLab()
            }
        }
    }

    fun fetchMonsterLab() {
        if (loadingFlow.value) return
        viewModelScope.launch {
            loadingFlow.value = true
            messageFlow.value = null
            try {
                val (res, invRes) = coroutineScope {
                    val mlDeferred = async { httpClient.get(MONSTER_LAB_URL) }
                    val invDeferred = async { httpClient.get(INVENTORY_URL) }
                    mlDeferred.await() to invDeferred.await()
                }
                if (!res.isSuccess) {
                    messageFlow.value = requestError(res.statusCode, R.string.monsterlab_refresh_failed)
                    return@launch
                }
                val parsedRaw = parser.parse(res.body)
                if (!parsedRaw.isLoggedIn) {
                    messageFlow.value = MonsterLabStatus(R.string.monsterlab_login_expired)
                    return@launch
                }
                lastFeedAllFieldName = parsedRaw.feedAllFieldName
                lastUnlockSlotFieldName = parsedRaw.unlockSlotFieldName

                // Enrich feedCost with live inventory stocks (Monster Cuisine / Monster Chow / Happy Pills)
                val parsed = if (invRes.isSuccess && parsedRaw.feedCost != null) {
                    val inv = subPagesParser.parseInventory(invRes.body)
                    val stockByName = inv.items.associate { it.name.lowercase() to it.quantity }
                    parsedRaw.copy(
                        feedCost = parsedRaw.feedCost.copy(
                            cuisineStock = stockByName["monster cuisine"] ?: 0L,
                            chowStock = stockByName["monster chow"] ?: stockByName["happy chow"] ?: 0L,
                            happyPillsStock = stockByName["happy pills"] ?: 0L,
                        ),
                    )
                } else parsedRaw

                repository.applyParsedPage(parsed)
                if (!parsed.hasSlotList) {
                    messageFlow.value = MonsterLabStatus(R.string.monsterlab_list_unavailable)
                    return@launch
                }
                val giftCount = parsed.giftBatches.sumOf { it.items.values.sum() }
                if (parsed.giftBatches.isNotEmpty()) {
                    _giftPopupBatches.value = parsed.giftBatches
                }
                messageFlow.value = if (giftCount > 0) {
                    MonsterLabStatus(R.string.monsterlab_refreshed_gifts, giftCount)
                } else {
                    MonsterLabStatus(R.string.monsterlab_refreshed_monsters, parsed.monsters.count { !it.isEmpty })
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    fun feedAllMonsters(action: String) {
        if (loadingFlow.value) return
        viewModelScope.launch {
            loadingFlow.value = true
            try {
                val res = httpClient.postForm(
                    url = MONSTER_LAB_URL,
                    formParams = mapOf(lastFeedAllFieldName to action),
                )
                if (res.isSuccess) {
                    val msgRes = if (action == "drugs") R.string.mlc_drug_all_done else R.string.mlc_feed_all_done
                    fetchMonsterLabAfterAction(MonsterLabStatus(msgRes))
                } else {
                    messageFlow.value = requestError(res.statusCode, R.string.monsterlab_action_failed)
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    fun unlockNewSlot() {
        if (loadingFlow.value) return
        viewModelScope.launch {
            loadingFlow.value = true
            try {
                val res = httpClient.postForm(
                    url = MONSTER_LAB_URL,
                    formParams = mapOf(lastUnlockSlotFieldName to "1"),
                )
                if (res.isSuccess) {
                    fetchMonsterLabAfterAction(MonsterLabStatus(R.string.mlc_unlock_slot_done))
                } else {
                    messageFlow.value = requestError(res.statusCode, R.string.monsterlab_action_failed)
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    fun feedMonster(slot: Int, action: String) {
        if (loadingFlow.value) return
        viewModelScope.launch {
            loadingFlow.value = true
            try {
                val res = httpClient.postForm(
                    url = "$MONSTER_LAB_URL&slot=$slot",
                    formParams = mapOf("food_action" to action),
                )
                if (res.isSuccess) {
                    val parsedDetail = parser.parseMonsterDetailPage(res.body, slot)
                    if (parsedDetail.isLoggedIn) {
                        repository.updateMonsterStatsFromDetail(parsedDetail)
                        if (_detailState.value.slot == slot) {
                            _detailState.update { it.copy(page = parsedDetail) }
                        }
                    }
                    val messageRes = if (action == "drugs") R.string.monsterlab_pills_used
                    else R.string.monsterlab_monster_fed
                    fetchMonsterLabAfterAction(MonsterLabStatus(messageRes, slot))
                } else {
                    messageFlow.value = requestError(res.statusCode, R.string.monsterlab_action_failed)
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    private suspend fun fetchMonsterLabAfterAction(successMsg: MonsterLabStatus) {
        val (res, invRes) = coroutineScope {
            val mlDeferred = async { httpClient.get(MONSTER_LAB_URL) }
            val invDeferred = async { httpClient.get(INVENTORY_URL) }
            mlDeferred.await() to invDeferred.await()
        }
        if (!res.isSuccess) {
            messageFlow.value = requestError(res.statusCode, R.string.monsterlab_refresh_failed)
            return
        }
        val parsedRaw = parser.parse(res.body)
        if (!parsedRaw.isLoggedIn) {
            messageFlow.value = MonsterLabStatus(R.string.monsterlab_login_expired)
            return
        }
        lastFeedAllFieldName = parsedRaw.feedAllFieldName
        lastUnlockSlotFieldName = parsedRaw.unlockSlotFieldName
        val parsed = if (invRes.isSuccess && parsedRaw.feedCost != null) {
            val inv = subPagesParser.parseInventory(invRes.body)
            val stockByName = inv.items.associate { it.name.lowercase() to it.quantity }
            parsedRaw.copy(
                feedCost = parsedRaw.feedCost.copy(
                    cuisineStock = stockByName["monster cuisine"] ?: 0L,
                    chowStock = stockByName["monster chow"] ?: stockByName["happy chow"] ?: 0L,
                    happyPillsStock = stockByName["happy pills"] ?: 0L,
                ),
            )
        } else parsedRaw
        repository.applyParsedPage(parsed)
        if (parsed.giftBatches.isNotEmpty()) {
            _giftPopupBatches.value = parsed.giftBatches
        }
        messageFlow.value = if (parsed.hasSlotList) successMsg
        else MonsterLabStatus(R.string.monsterlab_list_unavailable)
    }

    private fun requestError(statusCode: Int, @StringRes fallback: Int): MonsterLabStatus =
        if (statusCode > 0) MonsterLabStatus(R.string.monsterlab_http_error, statusCode)
        else MonsterLabStatus(fallback)

    fun onSortSelected(key: MonsterSortKey) {
        if (sortKeyFlow.value == key) {
            sortAscFlow.value = !sortAscFlow.value
        } else {
            sortKeyFlow.value = key
            sortAscFlow.value = key == MonsterSortKey.SLOT
        }
        currentPageFlow.value = 0
    }

    fun setDisplayMode(mode: MonsterDisplayMode) {
        displayModeFlow.value = mode
        currentPageFlow.value = 0
    }

    fun setShowEmptySlots(show: Boolean) {
        showEmptyFlow.value = show
        currentPageFlow.value = 0
    }

    fun setPage(page: Int) {
        currentPageFlow.value = page.coerceAtLeast(0)
    }

    fun resetRewardLogs() {
        viewModelScope.launch {
            repository.resetRewardLogs()
            messageFlow.value = MonsterLabStatus(R.string.monsterlab_logs_reset)
        }
    }

    fun openCreateMonster(slotUrl: String? = null) {
        val targetUrl = resolveHvUrl(slotUrl, fallback = MONSTER_CREATE_URL)
        createStateFlow.value = MonsterCreateInternalState(
            showDialog = true,
            isLoadingPage = true,
            createPage = null,
            slotUrl = targetUrl,
            isCreating = false,
            error = null,
        )
        viewModelScope.launch {
            try {
                val res = httpClient.get(targetUrl)
                if (!res.isSuccess) {
                    val err = if (res.statusCode > 0) {
                        MonsterCreateError(resId = R.string.monsterlab_http_error, number = res.statusCode)
                    } else {
                        MonsterCreateError(resId = R.string.mlc_error_load_failed)
                    }
                    createStateFlow.update { it.copy(isLoadingPage = false, error = err) }
                    return@launch
                }
                val parsed = parser.parseCreatePage(res.body)
                if (!parsed.isLoggedIn) {
                    createStateFlow.update {
                        it.copy(
                            isLoadingPage = false,
                            createPage = parsed,
                            error = MonsterCreateError(resId = R.string.monsterlab_login_expired),
                        )
                    }
                    return@launch
                }
                if (!parsed.canCreate) {
                    val err = if (!parsed.messageBoxText.isNullOrBlank()) {
                        MonsterCreateError(rawMessage = parsed.messageBoxText)
                    } else {
                        MonsterCreateError(resId = R.string.mlc_error_unavailable)
                    }
                    createStateFlow.update { it.copy(isLoadingPage = false, createPage = parsed, error = err) }
                    return@launch
                }
                createStateFlow.update {
                    it.copy(
                        isLoadingPage = false,
                        createPage = parsed,
                        error = null,
                    )
                }
            } catch (_: Exception) {
                createStateFlow.update {
                    it.copy(
                        isLoadingPage = false,
                        error = MonsterCreateError(resId = R.string.mlc_error_load_failed),
                    )
                }
            }
        }
    }

    fun dismissCreateMonster() {
        createStateFlow.value = MonsterCreateInternalState()
    }

    fun submitCreateMonster(
        name: String = "",
        selectedClass: String,
        selectedPatk: String,
    ) {
        val current = createStateFlow.value
        if (current.isCreating) return
        val page = current.createPage ?: run {
            createStateFlow.update { it.copy(error = MonsterCreateError(resId = R.string.mlc_error_load_failed)) }
            return
        }
        val trimmedClass = selectedClass.trim()
        val trimmedPatk = selectedPatk.trim()
        val trimmedName = name.trim()

        if (trimmedClass.isEmpty()) {
            createStateFlow.update { it.copy(error = MonsterCreateError(resId = R.string.mlc_error_no_class)) }
            return
        }
        if (trimmedPatk.isEmpty()) {
            createStateFlow.update { it.copy(error = MonsterCreateError(resId = R.string.mlc_error_no_patk)) }
            return
        }
        if (page.nameFieldName != null && trimmedName.isEmpty()) {
            createStateFlow.update { it.copy(error = MonsterCreateError(resId = R.string.mlc_error_no_name)) }
            return
        }

        val formParams = linkedMapOf<String, String>()
        formParams.putAll(page.hiddenFields)
        formParams["selected_class"] = trimmedClass
        formParams["selected_patk"] = trimmedPatk
        if (page.nameFieldName != null && trimmedName.isNotEmpty()) {
            formParams[page.nameFieldName] = trimmedName
        }

        val postUrl = resolveHvUrl(
            raw = page.formAction.takeIf { it.isNotBlank() },
            fallback = current.slotUrl ?: MONSTER_CREATE_URL,
        )

        createStateFlow.update { it.copy(isCreating = true, error = null) }
        viewModelScope.launch {
            try {
                val res = httpClient.postForm(url = postUrl, formParams = formParams)
                if (!res.isSuccess) {
                    val err = if (res.statusCode > 0) {
                        MonsterCreateError(resId = R.string.monsterlab_http_error, number = res.statusCode)
                    } else {
                        MonsterCreateError(resId = R.string.mlc_error_create_failed)
                    }
                    createStateFlow.update { it.copy(isCreating = false, error = err) }
                    return@launch
                }

                val postParsed = parser.parseCreatePage(res.body)
                if (!postParsed.isLoggedIn) {
                    createStateFlow.update {
                        it.copy(
                            isCreating = false,
                            error = MonsterCreateError(resId = R.string.monsterlab_login_expired),
                        )
                    }
                    return@launch
                }
                if (postParsed.canCreate && !postParsed.messageBoxText.isNullOrBlank()) {
                    createStateFlow.update {
                        it.copy(
                            isCreating = false,
                            createPage = postParsed,
                            error = MonsterCreateError(rawMessage = postParsed.messageBoxText),
                        )
                    }
                    return@launch
                }

                createStateFlow.value = MonsterCreateInternalState()
                loadingFlow.value = true
                try {
                    fetchMonsterLabAfterAction(MonsterLabStatus(R.string.mlc_created_success))
                } finally {
                    loadingFlow.value = false
                }
            } catch (_: Exception) {
                createStateFlow.update {
                    it.copy(
                        isCreating = false,
                        error = MonsterCreateError(resId = R.string.mlc_error_create_failed),
                    )
                }
            }
        }
    }

    fun refreshAllMonsterStats() {
        if (_statsRefreshProgress.value.isRunning || _batchProgress.value.isRunning) return
        statsRefreshJob?.cancel()
        statsRefreshJob = viewModelScope.launch {
            val activeMonsters = repository.data.first().monsters.filter { !it.isEmpty }
            if (activeMonsters.isEmpty()) return@launch

            var succeeded = 0
            var failed = 0
            val pendingBatch = mutableListOf<MonsterDetailPage>()
            _statsRefreshProgress.value = MonsterStatsRefreshProgress(
                isRunning = true,
                currentIndex = 0,
                totalCount = activeMonsters.size,
            )
            try {
                for ((idx, mob) in activeMonsters.withIndex()) {
                    _statsRefreshProgress.update {
                        it.copy(currentIndex = idx + 1, succeededCount = succeeded, failedCount = failed)
                    }
                    val res = runCatching { httpClient.get("$MONSTER_LAB_URL&slot=${mob.slot}") }.getOrNull()
                    if (res != null && res.isSuccess) {
                        val parsed = parser.parseMonsterDetailPage(res.body, mob.slot)
                        if (!parsed.isLoggedIn) {
                            messageFlow.value = MonsterLabStatus(R.string.monsterlab_login_expired)
                            break
                        }
                        pendingBatch += parsed
                        succeeded++
                        if (pendingBatch.size >= 10) {
                            repository.updateMonsterStatsBatch(pendingBatch.toList())
                            pendingBatch.clear()
                        }
                    } else {
                        failed++
                    }
                    if (idx < activeMonsters.lastIndex) {
                        delay(200L)
                    }
                }
            } finally {
                if (pendingBatch.isNotEmpty()) {
                    runCatching { repository.updateMonsterStatsBatch(pendingBatch.toList()) }
                }
                _statsRefreshProgress.value = MonsterStatsRefreshProgress(
                    isRunning = false,
                    currentIndex = activeMonsters.size,
                    totalCount = activeMonsters.size,
                    succeededCount = succeeded,
                    failedCount = failed,
                )
                if (succeeded > 0) {
                    messageFlow.value = MonsterLabStatus(R.string.monsterlab_stats_updated_msg, succeeded)
                }
            }
        }
    }

    fun cancelStatsRefresh() {
        statsRefreshJob?.cancel()
        statsRefreshJob = null
    }

    // ─── Single-Monster Detail / Upgrade / Rename / Delete ────────────────────

    fun loadMonsterDetail(slot: Int) {
        _detailState.value = MonsterDetailUiState(slot = slot, isLoading = true)
        viewModelScope.launch {
            try {
                val res = httpClient.get("$MONSTER_LAB_URL&slot=$slot")
                if (!res.isSuccess) {
                    _detailState.update { it.copy(isLoading = false, errorText = "HTTP ${res.statusCode}") }
                    return@launch
                }
                val parsed = parser.parseMonsterDetailPage(res.body, slot)
                if (!parsed.isLoggedIn) {
                    _detailState.update { it.copy(isLoading = false, errorText = "Login expired") }
                    return@launch
                }
                repository.updateMonsterStatsFromDetail(parsed)
                _detailState.update { it.copy(isLoading = false, page = parsed, errorText = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update { it.copy(isLoading = false, errorText = e.localizedMessage ?: "Failed to load") }
            }
        }
    }

    fun clearMonsterDetail() {
        _detailState.value = MonsterDetailUiState()
    }

    fun applySingleMonsterUpgrades(
        slot: Int,
        crystalTargets: Map<String, Int>,
        chaosTargets: Map<String, Int>,
    ) {
        val page = _detailState.value.page ?: return
        if (_detailState.value.isSubmitting) return
        viewModelScope.launch {
            _detailState.update { it.copy(isSubmitting = true, errorText = null, statusText = null) }
            try {
                val url = "$MONSTER_LAB_URL&slot=$slot"
                var lastBody: String? = null
                var ops = 0

                // 1. Crystal upgrades (chunked by max 10 per POST)
                for (stat in page.crystalStats) {
                    val target = crystalTargets[stat.query] ?: stat.level
                    var remaining = (target - stat.level).coerceAtLeast(0)
                    while (remaining > 0) {
                        val step = remaining.coerceAtMost(10)
                        val res = httpClient.postForm(
                            url = url,
                            formParams = mapOf(
                                "crystal_upgrade" to stat.query,
                                "crystal_count" to step.toString(),
                            ),
                        )
                        if (res.isSuccess) {
                            lastBody = res.body
                            ops++
                        }
                        remaining -= step
                        if (remaining > 0) delay(220L)
                    }
                }

                // 2. Chaos Token upgrades (chunked by max 10 per POST)
                for (perk in page.chaosPerks) {
                    val target = chaosTargets[perk.query] ?: perk.level
                    var remaining = (target - perk.level).coerceAtLeast(0)
                    while (remaining > 0) {
                        val step = remaining.coerceAtMost(10)
                        val res = httpClient.postForm(
                            url = url,
                            formParams = mapOf(
                                "chaos_upgrade" to perk.query,
                                "chaos_count" to step.toString(),
                            ),
                        )
                        if (res.isSuccess) {
                            lastBody = res.body
                            ops++
                        }
                        remaining -= step
                        if (remaining > 0) delay(220L)
                    }
                }

                val refreshed = lastBody?.let { parser.parseMonsterDetailPage(it, slot) }
                    ?: run {
                        val res = httpClient.get(url)
                        if (res.isSuccess) parser.parseMonsterDetailPage(res.body, slot) else page
                    }
                if (refreshed.isLoggedIn) {
                    repository.updateMonsterStatsFromDetail(refreshed)
                }
                _detailState.update {
                    it.copy(
                        isSubmitting = false,
                        page = refreshed,
                        statusText = refreshed.serverMessage ?: if (ops > 0) "OK" else null,
                    )
                }
                if (ops > 0) {
                    _singleDrafts.update { it - slot }
                    fetchMonsterLab()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update { it.copy(isSubmitting = false, errorText = e.localizedMessage ?: "Upgrade failed") }
            }
        }
    }

    fun renameSingleMonster(slot: Int, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank() || _detailState.value.isSubmitting) return
        viewModelScope.launch {
            _detailState.update { it.copy(isSubmitting = true, errorText = null, statusText = null) }
            try {
                val url = "$MONSTER_LAB_URL&slot=$slot"
                val res = httpClient.postForm(
                    url = url,
                    formParams = mapOf("rename_monster" to trimmed),
                )
                if (!res.isSuccess) {
                    _detailState.update { it.copy(isSubmitting = false, errorText = "HTTP ${res.statusCode}") }
                    return@launch
                }
                val parsed = parser.parseMonsterDetailPage(res.body, slot)
                if (parsed.isLoggedIn) {
                    repository.updateMonsterStatsFromDetail(parsed)
                }
                _detailState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusText = parsed.serverMessage ?: trimmed,
                    )
                }
                fetchMonsterLab()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detailState.update { it.copy(isSubmitting = false, errorText = e.localizedMessage ?: "Rename failed") }
            }
        }
    }

    // ─── Batch Template Upgrade & Sequential Rename ───────────────────────────

    fun runBatchTemplate(
        slots: List<Int>,
        crystalTargets: Map<String, Int>,
        chaosTargets: Map<String, Int>,
        enableRename: Boolean,
        renameTemplate: String,
        startNumber: Int,
    ) {
        if (slots.isEmpty() || _batchProgress.value.isRunning) return
        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            val total = slots.size
            var succeeded = 0
            var skippedRename = 0
            var failed = 0

            _batchProgress.value = MonsterBatchProgress(
                isRunning = true,
                currentIndex = 0,
                totalCount = total,
                currentSlot = slots.first(),
                currentStep = "Starting…",
            )

            try {
                slots.forEachIndexed { idx, slot ->
                    val seqNum = startNumber + idx
                    _batchProgress.update {
                        it.copy(currentIndex = idx + 1, currentSlot = slot, currentStep = "Loading #$slot")
                    }
                    val url = "$MONSTER_LAB_URL&slot=$slot"
                    val getRes = httpClient.get(url)
                    if (!getRes.isSuccess) {
                        failed++
                        delay(300L)
                        return@forEachIndexed
                    }
                    var detail = parser.parseMonsterDetailPage(getRes.body, slot)
                    if (!detail.isLoggedIn) {
                        failed++
                        return@forEachIndexed
                    }

                    // 1. Apply crystal upgrades FIRST (so PL can reach >= 25 before rename)
                    for (stat in detail.crystalStats) {
                        val target = crystalTargets[stat.query] ?: 0
                        var remaining = (target - stat.level).coerceAtLeast(0)
                        while (remaining > 0) {
                            val step = remaining.coerceAtMost(10)
                            _batchProgress.update {
                                it.copy(currentStep = "#$slot · ${stat.query} +$step")
                            }
                            val res = httpClient.postForm(
                                url = url,
                                formParams = mapOf(
                                    "crystal_upgrade" to stat.query,
                                    "crystal_count" to step.toString(),
                                ),
                            )
                            if (res.isSuccess) {
                                detail = parser.parseMonsterDetailPage(res.body, slot)
                            }
                            remaining -= step
                            delay(250L)
                        }
                    }

                    // 2. Apply Chaos Token upgrades
                    for (perk in detail.chaosPerks) {
                        val target = chaosTargets[perk.query] ?: 0
                        var remaining = (target - perk.level).coerceAtLeast(0)
                        if (remaining > 0 && detail.powerLevel < (MonsterLabCatalog.chaosUpgradeByQuery[perk.query]?.unlockPl ?: 0)) {
                            continue
                        }
                        while (remaining > 0) {
                            val step = remaining.coerceAtMost(10)
                            _batchProgress.update {
                                it.copy(currentStep = "#$slot · ${perk.nameEn} +$step")
                            }
                            val res = httpClient.postForm(
                                url = url,
                                formParams = mapOf(
                                    "chaos_upgrade" to perk.query,
                                    "chaos_count" to step.toString(),
                                ),
                            )
                            if (res.isSuccess) {
                                detail = parser.parseMonsterDetailPage(res.body, slot)
                            }
                            remaining -= step
                            delay(250L)
                        }
                    }

                    // 3. Apply sequential rename if enabled & PL >= 25
                    if (enableRename) {
                        if (detail.powerLevel >= 25 || detail.canRename) {
                            val newName = MonsterUpgradeCalculator.formatRenameTemplate(
                                template = renameTemplate,
                                seqIndex = seqNum,
                                slot = slot,
                                monsterClass = detail.monsterClass,
                            )
                            _batchProgress.update { it.copy(currentStep = "#$slot → $newName") }
                            httpClient.postForm(
                                url = url,
                                formParams = mapOf("rename_monster" to newName),
                            )
                            delay(250L)
                        } else {
                            skippedRename++
                        }
                    }

                    succeeded++
                    delay(250L)
                }

                _batchProgress.value = MonsterBatchProgress(
                    isRunning = false,
                    currentIndex = total,
                    totalCount = total,
                    succeededCount = succeeded,
                    skippedRenameCount = skippedRename,
                    failedCount = failed,
                    summaryMessage = "done",
                )
                fetchMonsterLab()
            } catch (e: CancellationException) {
                _batchProgress.update { it.copy(isRunning = false, summaryMessage = "cancelled") }
                fetchMonsterLab()
            } catch (e: Exception) {
                _batchProgress.update {
                    it.copy(isRunning = false, failedCount = failed + 1, summaryMessage = e.localizedMessage)
                }
                fetchMonsterLab()
            }
        }
    }

    fun cancelBatchTemplate() {
        batchJob?.cancel()
        batchJob = null
    }

    fun updateSingleDraft(slot: Int, transform: (SingleUpgradeDraft) -> SingleUpgradeDraft) {
        _singleDrafts.update { map ->
            val current = map[slot] ?: SingleUpgradeDraft()
            map + (slot to transform(current))
        }
    }

    fun clearSingleDraft(slot: Int) {
        _singleDrafts.update { it - slot }
    }

    fun updateBatchDraft(transform: (BatchTemplateDraft) -> BatchTemplateDraft) {
        _batchDraft.update(transform)
    }

    fun saveUpgradePreset(
        name: String,
        crystalTargets: Map<String, Int>,
        chaosTargets: Map<String, Int>,
        renameTemplate: String? = null,
    ) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val preset = MonsterUpgradePreset(
            id = "preset_${System.currentTimeMillis()}",
            name = trimmed,
            crystalTargets = crystalTargets.filterValues { it > 0 },
            chaosTargets = chaosTargets.filterValues { it > 0 },
            renameTemplate = renameTemplate?.trim()?.takeIf { it.isNotBlank() },
        )
        viewModelScope.launch {
            repository.saveUpgradePreset(preset)
        }
    }

    fun deleteUpgradePreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteUpgradePreset(presetId)
        }
    }

    fun clearBatchSummary() {
        _batchProgress.value = MonsterBatchProgress()
    }

    private fun resolveHvUrl(raw: String?, fallback: String): String {
        val cleaned = raw?.replace("&amp;", "&")?.trim().orEmpty()
        return when {
            cleaned.isEmpty() -> fallback
            cleaned.startsWith("http", ignoreCase = true) -> cleaned
            cleaned.startsWith("/") -> "https://hentaiverse.org$cleaned"
            cleaned.startsWith("?") -> "https://hentaiverse.org/$cleaned"
            else -> fallback
        }
    }
}
