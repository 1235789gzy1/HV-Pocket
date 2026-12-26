package com.hv.pocket.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.hv.ItemPriceRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.bazaar.data.ArmoryCharmEditState
import com.hv.pocket.feature.bazaar.data.ArmoryCharmSlot
import com.hv.pocket.feature.bazaar.data.ArmoryEquipRow
import com.hv.pocket.feature.bazaar.data.ArmoryFilter
import com.hv.pocket.feature.bazaar.data.ArmoryListPage
import com.hv.pocket.feature.bazaar.data.ArmoryModifyAction
import com.hv.pocket.feature.bazaar.data.ArmoryModifyPage
import com.hv.pocket.feature.bazaar.data.ArmoryOrganizeAction
import com.hv.pocket.feature.bazaar.data.ArmoryParser
import com.hv.pocket.feature.bazaar.data.ArmoryScreenTab
import com.hv.pocket.feature.bazaar.data.ArmoryStatFusePage
import com.hv.pocket.feature.bazaar.data.StatFusionPlanner
import com.hv.pocket.feature.character.data.DynEquipData
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentDetailCache
import com.hv.pocket.feature.character.data.EquipmentParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import javax.inject.Inject

data class ArmoryUiState(
    val selectedScreen: ArmoryScreenTab = ArmoryScreenTab.ORGANIZE,
    val selectedFilter: ArmoryFilter = ArmoryFilter.NEW,
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = true,
    val page: ArmoryListPage? = null,
    val selectedIds: Set<Long> = emptySet(),
    val sellSalvageRemains: Boolean = true,
    val replaceCharms: Boolean = false,
    /** Cross-tab sell price cache (equipId -> sell credits) for Sell vs Salvage comparison. */
    val sellPriceMap: Map<Long, Long> = emptyMap(),
    /** Cross-tab exact salvage value cache (equipId -> credits). */
    val salvageValueMap: Map<Long, Long> = emptyMap(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    // Single-item Modify mode
    val modifyPage: ArmoryModifyPage? = null,
    val isLoadingModify: Boolean = false,
    val charmEdit: ArmoryCharmEditState? = null,
    val isLoadingCharmEdit: Boolean = false,
    val statFusePage: ArmoryStatFusePage? = null,
    val isLoadingStatFuse: Boolean = false,
    val statFusePlan: StatFusionPlanner.OptimalFusionPlan? = null,
    val isComputingStatFusePlan: Boolean = false,
    val statFuseIncludeProtected: Boolean = false,
    val statFuseMinimizePeerless: Boolean = true,
    // Equipment Detail Sheet
    val detailSheetOpen: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val activeDetail: EquipmentDetail? = null,
    val detailError: String? = null,
)

@HiltViewModel
class BazaarArmoryViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val armoryParser: ArmoryParser,
    private val equipmentParser: EquipmentParser,
    private val itemPriceRepository: ItemPriceRepository,
    private val detailCache: EquipmentDetailCache,
) : ViewModel() {

    fun cacheInlineDetail(detail: EquipmentDetail?) {
        if (detail != null) detailCache.put(detail)
    }

    private val _uiState = MutableStateFlow(ArmoryUiState())
    val uiState: StateFlow<ArmoryUiState> = _uiState.asStateFlow()

    val priceSnapshot = itemPriceRepository.snapshot

    private var hasLoadedOnce = false

    /**
     * 军械库列表内存缓存窗口（按 (screen, filter) 索引）：
     * - 切换分类时命中缓存直接展示，避免重复网络请求；
     * - 访问「全部」时同步缓存所有子分类，后续切到任意单类目零请求秒开；
     * - 退出军械库、手动刷新或执行任何改变装备状态的操作时立即失效。
     */
    private data class CachedArmoryPage(
        val page: ArmoryListPage,
        val cachedAtMillis: Long,
    )

    private val pageCache = mutableMapOf<Pair<ArmoryScreenTab, ArmoryFilter>, CachedArmoryPage>()
    private var modifyDirty: Boolean = false

    private fun getCachedPage(screen: ArmoryScreenTab, filter: ArmoryFilter): ArmoryListPage? {
        val entry = pageCache[screen to filter] ?: return null
        if (System.currentTimeMillis() - entry.cachedAtMillis > CACHE_WINDOW_MS) {
            pageCache.remove(screen to filter)
            return null
        }
        return entry.page
    }

    private fun putCachedPage(screen: ArmoryScreenTab, filter: ArmoryFilter, page: ArmoryListPage) {
        if (!page.isLoggedIn) return
        pageCache[screen to filter] = CachedArmoryPage(
            page = page.copy(filter = filter),
            cachedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun invalidatePageCache(screenOnly: ArmoryScreenTab? = null) {
        if (screenOnly == null) {
            pageCache.clear()
        } else {
            val iter = pageCache.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().first == screenOnly) iter.remove()
            }
        }
    }

    /** 退出军械库页面时清空缓存窗口，下次重新进入自动拉取最新数据。 */
    fun clearCacheOnExit() {
        pageCache.clear()
        hasLoadedOnce = false
        modifyDirty = false
    }

    override fun onCleared() {
        pageCache.clear()
        super.onCleared()
    }

    /** 从非「分解」页面发起分解时，暂存选中的装备 ID，切页后自动带上并执行。 */
    private var pendingSalvageIds: Set<Long> = emptySet()

    /**
     * 在整个军械库内分解当前选中的装备：
     * 已经在分解页时直接执行，否则先切到分解页、把选中项带过去再执行。
     */
    fun salvageSelected() {
        val state = _uiState.value
        if (state.selectedIds.isEmpty()) return
        if (state.page?.screen == ArmoryScreenTab.SALVAGE) {
            executeBatchAction()
        } else {
            pendingSalvageIds = state.selectedIds
            selectScreen(ArmoryScreenTab.SALVAGE)
        }
    }

    fun ensureLoaded() {
        if (!hasLoadedOnce && !_uiState.value.isLoading) {
            hasLoadedOnce = true
            loadPage(_uiState.value.selectedScreen, _uiState.value.selectedFilter, forceRefresh = false)
        }
    }

    fun selectScreen(screen: ArmoryScreenTab) {
        if (screen == _uiState.value.selectedScreen && _uiState.value.modifyPage == null) return
        // 改造页只列已装备；其余页面默认「全部」，这样进入军械库先看到二级标签行
        val defaultFilter = if (screen == ArmoryScreenTab.MODIFY) ArmoryFilter.EQUIPPED else ArmoryFilter.ALL
        _uiState.update {
            it.copy(
                selectedScreen = screen,
                selectedFilter = defaultFilter,
                selectedIds = emptySet(),
                modifyPage = null,
                errorMessage = null,
            )
        }
        loadPage(screen, defaultFilter, forceRefresh = false)
    }

    fun selectFilter(filter: ArmoryFilter) {
        val screen = _uiState.value.selectedScreen
        _uiState.update {
            it.copy(
                selectedFilter = filter,
                selectedIds = emptySet(),
                modifyPage = null,
                errorMessage = null,
            )
        }
        loadPage(screen, filter, forceRefresh = false)
    }

    fun refresh() {
        val cur = _uiState.value
        if (cur.modifyPage != null) {
            openModifyItem(cur.modifyPage.equipId)
        } else {
            invalidatePageCache(screenOnly = cur.selectedScreen)
            loadPage(cur.selectedScreen, cur.selectedFilter, forceRefresh = true)
        }
    }

    private fun loadPage(
        screen: ArmoryScreenTab,
        filter: ArmoryFilter,
        forceRefresh: Boolean = false,
    ) {
        if (!forceRefresh) {
            getCachedPage(screen, filter)?.let { cached ->
                applyLoadedPage(cached, filter)
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val parsed = if (filter == ArmoryFilter.ALL) {
                fetchAllCategories(screen, forceRefresh = forceRefresh)
            } else {
                fetchListPage(screen, filter)?.also { putCachedPage(screen, filter, it) }
            }
            if (parsed == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "加载军械库失败")
                }
                return@launch
            }
            applyLoadedPage(parsed, filter)
        }
    }

    private fun applyLoadedPage(parsed: ArmoryListPage, requestedFilter: ArmoryFilter) {
        updatePriceCaches(parsed)
        // 从其他页面发起「分解」时，切页后要把原来的选中项带过来
        val carriedSelection = if (pendingSalvageIds.isNotEmpty() && parsed.isLoggedIn) {
            parsed.items.map { it.equipId }.filter { it in pendingSalvageIds }.toSet()
        } else {
            emptySet()
        }
        // 「全部」在服务器上没有对应的 filter 链接（它由本地聚合多个分类得到），
        // 不能被解析结果覆盖，否则会立刻弹回第二个标签。
        val resolvedFilter = if (requestedFilter == ArmoryFilter.ALL) ArmoryFilter.ALL else parsed.filter
        _uiState.update {
            it.copy(
                isLoading = false,
                isLoggedIn = parsed.isLoggedIn,
                selectedScreen = parsed.screen,
                selectedFilter = resolvedFilter,
                page = if (parsed.isLoggedIn) parsed.copy(filter = resolvedFilter) else it.page,
                selectedIds = carriedSelection,
                statusMessage = parsed.message ?: it.statusMessage,
            )
        }
        if (pendingSalvageIds.isNotEmpty()) {
            pendingSalvageIds = emptySet()
            if (parsed.screen == ArmoryScreenTab.SALVAGE && carriedSelection.isNotEmpty()) {
                executeBatchAction()
            }
        }
    }

    /** 单次请求某个分类的列表页。 */
    private suspend fun fetchListPage(screen: ArmoryScreenTab, filter: ArmoryFilter): ArmoryListPage? {
        val res = httpClient.get(buildListUrl(screen, filter))
        if (!res.isSuccess) return null
        val extraDyn = fetchDynEquipMap(res.body)
        return armoryParser.parseArmoryListPage(res.body, screen, filter, extraDyn)
    }

    /**
     * 「全部」类别：HV 的 filterbar 只提供 new / 各类别 / salvaged，没有 all 参数，
     * 所以并发拉取所有分类再按 equipId 合并去重，并将每个子分类一并写入缓存窗口，
     * 后续切到任意单类目无需再重新拉取。
     */
    private suspend fun fetchAllCategories(
        screen: ArmoryScreenTab,
        forceRefresh: Boolean = false,
    ): ArmoryListPage? = coroutineScope {
        val filters = listOf(
            ArmoryFilter.NEW,
            ArmoryFilter.WEAPON_1H,
            ArmoryFilter.WEAPON_2H,
            ArmoryFilter.WEAPON_STAFF,
            ArmoryFilter.SHIELD,
            ArmoryFilter.ARMOR_CLOTH,
            ArmoryFilter.ARMOR_LIGHT,
            ArmoryFilter.ARMOR_HEAVY,
            ArmoryFilter.SALVAGED,
        )
        val fetchedPairs = filters
            .map { f ->
                async {
                    val cached = if (!forceRefresh) getCachedPage(screen, f) else null
                    val page = cached ?: runCatching { fetchListPage(screen, f) }.getOrNull()
                    if (page != null && cached == null) {
                        putCachedPage(screen, f, page)
                    }
                    f to page
                }
            }
            .awaitAll()
        val pages = fetchedPairs.mapNotNull { it.second }
        val first = pages.firstOrNull() ?: return@coroutineScope null
        val merged = pages.asSequence()
            .flatMap { it.items.asSequence() }
            .distinctBy { it.equipId }
            .toList()
        val allPage = first.copy(filter = ArmoryFilter.ALL, items = merged, availableFilters = filters)
        putCachedPage(screen, ArmoryFilter.ALL, allPage)
        allPage
    }

    private fun updatePriceCaches(page: ArmoryListPage) {
        val newSell = _uiState.value.sellPriceMap.toMutableMap()
        val newSalvage = _uiState.value.salvageValueMap.toMutableMap()
        val priceLookup: (String) -> Double? = { name -> itemPriceRepository.priceOf(name) }

        page.items.forEach { row ->
            when (page.screen) {
                ArmoryScreenTab.SELL -> {
                    row.credits?.let { newSell[row.equipId] = it }
                    newSalvage[row.equipId] = armoryParser.estimateSalvageValue(
                        row = row,
                        filter = page.filter,
                        isPurchasePrice = false,
                        priceLookup = priceLookup,
                    )
                }
                ArmoryScreenTab.SALVAGE -> {
                    newSalvage[row.equipId] = armoryParser.estimateSalvageValue(
                        row = row,
                        filter = page.filter,
                        isPurchasePrice = false,
                        priceLookup = priceLookup,
                    )
                }
                ArmoryScreenTab.PURCHASE -> {
                    newSalvage[row.equipId] = armoryParser.estimateSalvageValue(
                        row = row,
                        filter = page.filter,
                        isPurchasePrice = true,
                        priceLookup = priceLookup,
                    )
                }
                else -> Unit
            }
        }
        _uiState.update { it.copy(sellPriceMap = newSell, salvageValueMap = newSalvage) }
    }

    fun estimatedSalvageValue(row: ArmoryEquipRow): Long {
        val state = _uiState.value
        val filter = state.page?.filter ?: state.selectedFilter
        val isPurchase = state.selectedScreen == ArmoryScreenTab.PURCHASE
        val computed = armoryParser.estimateSalvageValue(
            row = row,
            filter = filter,
            isPurchasePrice = isPurchase,
            priceLookup = { itemPriceRepository.priceOf(it) },
        )
        if (computed > 0L) return computed
        // 参考价表缺少该材料价格时（例如只有单手类别录过价），用页面给出的 credits 兜底，
        // 保证每个类别的行都还有可比数值，而不是整列消失。
        return row.credits ?: 0L
    }

    fun sellPriceOf(row: ArmoryEquipRow): Long? {
        // 页面本身给出的出售价在所有类别下都存在，优先使用；
        // 过去只读 SELL 页填充的缓存，切到别的类别后比价就整列消失了。
        row.credits?.let { return it }
        return _uiState.value.sellPriceMap[row.equipId]
    }

    fun estimatedUpgradeCost(modifyPage: ArmoryModifyPage): Long {
        val matCost = itemPriceRepository.valueOf(modifyPage.upgradeMaterials).toLong()
        return matCost + modifyPage.upgradeCredits
    }

    fun toggleSelect(equipId: Long) {
        _uiState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (!next.add(equipId)) next.remove(equipId)
            state.copy(selectedIds = next)
        }
    }

    /** Select all unprotected items (skipping Peerless, Legendary, locked, protected, pinned, disabled). */
    fun selectAllUnprotected(visibleIds: Set<Long>? = null) {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter {
            !it.isProtectedForBatch && (visibleIds == null || it.equipId in visibleIds)
        }.map { it.equipId }.toSet()
        _uiState.update { it.copy(selectedIds = ids) }
    }

    /** Select unprotected items where Sell value >= Salvage value (HV Utils `$armory.select.sell`). */
    fun selectBetterToSell(visibleIds: Set<Long>? = null) {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter { row ->
            !row.isProtectedForBatch &&
                (visibleIds == null || row.equipId in visibleIds) &&
                (sellPriceOf(row) ?: 0L) >= estimatedSalvageValue(row)
        }.map { it.equipId }.toSet()
        _uiState.update { it.copy(selectedIds = ids) }
    }

    /** Select unprotected items where Salvage value > Sell value (HV Utils `$armory.select.salvage`). */
    fun selectBetterToSalvage(visibleIds: Set<Long>? = null) {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter { row ->
            !row.isProtectedForBatch &&
                (visibleIds == null || row.equipId in visibleIds) &&
                estimatedSalvageValue(row) > (sellPriceOf(row) ?: 0L)
        }.map { it.equipId }.toSet()
        _uiState.update { it.copy(selectedIds = ids) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun setSellSalvageRemains(enabled: Boolean) {
        _uiState.update { it.copy(sellSalvageRemains = enabled) }
    }

    fun setReplaceCharms(enabled: Boolean) {
        _uiState.update { it.copy(replaceCharms = enabled) }
    }

    /** Execute batch action (Sell / Salvage / Repair / Soulbind / Purchase / Organize). */
    fun executeBatchAction(organizeAction: ArmoryOrganizeAction? = null) {        val state = _uiState.value
        val page = state.page ?: return
        if (state.selectedIds.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            val url = page.formAction ?: buildListUrl(page.screen, page.filter)
            val fields = mutableListOf<Pair<String, String>>()
            page.hiddenInputs.forEach { (k, v) -> fields += k to v }

            val selectedRows = page.items.filter { it.equipId in state.selectedIds }
            selectedRows.forEach { row ->
                fields += row.checkboxName to row.checkboxValue
            }

            when (page.screen) {
                ArmoryScreenTab.ORGANIZE -> {
                    if (organizeAction != null) {
                        fields += organizeAction.paramName to organizeAction.paramValue
                    }
                }
                ArmoryScreenTab.SALVAGE -> {
                    if (state.sellSalvageRemains) {
                        fields += "sell_salvage" to "on"
                    }
                }
                ArmoryScreenTab.REPAIR -> {
                    if (state.replaceCharms) {
                        fields += "replace_charms" to "on"
                    }
                }
                else -> Unit
            }

            val (ok, body, err) = postMultiValueForm(url, fields)
            if (!ok) {
                _uiState.update { it.copy(isLoading = false, errorMessage = err) }
                return@launch
            }
            // 任何批量操作都会改变装备状态/库存，立即清空全量缓存窗口
            invalidatePageCache()
            val extraDyn = fetchDynEquipMap(body)
            val parsed = armoryParser.parseArmoryListPage(body, page.screen, page.filter, extraDyn)
            val actionMsg = parsed.message ?: page.submitLabel.ifBlank { page.screen.screenParam }
            if (page.filter == ArmoryFilter.ALL && parsed.isLoggedIn) {
                // 在「全部」视图执行批量操作后，重新聚合最新全部列表并同步更新全部子分类缓存
                val refreshedAll = fetchAllCategories(page.screen, forceRefresh = true)
                val finalPage = refreshedAll ?: parsed
                updatePriceCaches(finalPage)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = finalPage.isLoggedIn,
                        page = if (finalPage.isLoggedIn) finalPage.copy(filter = ArmoryFilter.ALL) else it.page,
                        selectedIds = emptySet(),
                        statusMessage = actionMsg,
                    )
                }
            } else {
                updatePriceCaches(parsed)
                putCachedPage(page.screen, page.filter, parsed)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = parsed.isLoggedIn,
                        page = if (parsed.isLoggedIn) parsed else it.page,
                        selectedIds = emptySet(),
                        statusMessage = actionMsg,
                    )
                }
            }
        }
    }

    /** Open single-item Modify screen (`?s=Bazaar&ss=am&screen=modify&filter=<f>&eqids[]=<id>`). */
    fun openModifyItem(equipId: Long) {
        val filter = _uiState.value.page?.filter ?: _uiState.value.selectedFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModify = true, errorMessage = null) }
            val url = "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=$equipId"
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoadingModify = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val parsed = armoryParser.parseModifyPage(res.body, equipId)
            _uiState.update {
                it.copy(
                    isLoadingModify = false,
                    isLoggedIn = parsed.isLoggedIn,
                    modifyPage = if (parsed.isLoggedIn) parsed else it.modifyPage,
                    statusMessage = parsed.message ?: it.statusMessage,
                )
            }
        }
    }

    fun closeModifyItem() {
        val shouldRefresh = modifyDirty
        modifyDirty = false
        val cur = _uiState.value
        _uiState.update {
            it.copy(
                modifyPage = null,
                charmEdit = null,
                statFusePage = null,
                statFusePlan = null,
                isComputingStatFusePlan = false,
            )
        }
        if (shouldRefresh) {
            loadPage(cur.selectedScreen, cur.selectedFilter, forceRefresh = true)
        }
    }

    fun executeUpgrade() {
        val mod = _uiState.value.modifyPage ?: return
        if (!mod.canUpgrade) return
        val filter = _uiState.value.selectedFilter
        val url = mod.upgradeFormAction
            ?: "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${mod.equipId}"
        val fields = mod.upgradeHiddenInputs.entries.map { it.key to it.value }
        executeModifyPost(url, fields, mod.equipId)
    }

    fun executeModifyRepair(replaceCharms: Boolean = true) {
        val mod = _uiState.value.modifyPage ?: return
        val filter = _uiState.value.selectedFilter
        val url = mod.upgradeFormAction
            ?: "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${mod.equipId}"
        val fields = buildList {
            mod.upgradeHiddenInputs.forEach { (k, v) ->
                if (k != "action" && k != "targetlevel") add(k to v)
            }
            if (replaceCharms) add("replace_charms" to "on")
            add("action" to "repair")
        }
        executeModifyPost(url, fields, mod.equipId)
    }

    fun openCharmSlot(slot: ArmoryCharmSlot) {
        val mod = _uiState.value.modifyPage ?: return
        val filter = _uiState.value.selectedFilter
        val url = slot.clickUrl
            ?: "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${mod.equipId}&charmslot=${slot.slotNumber}"
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCharmEdit = true, errorMessage = null) }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoadingCharmEdit = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            val parsed = armoryParser.parseCharmEditPage(res.body, mod.equipId, slot.slotNumber)
            _uiState.update { it.copy(isLoadingCharmEdit = false, charmEdit = parsed) }
        }
    }

    fun closeCharmSlot() {
        _uiState.update { it.copy(charmEdit = null) }
    }

    fun submitCharmEdit(charmValue: String, pouchValue: String) {
        val edit = _uiState.value.charmEdit ?: return
        val filter = _uiState.value.selectedFilter
        val url = edit.formAction
            ?: "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${edit.equipId}&charmslot=${edit.slotNumber}"
        val fields = buildList {
            edit.hiddenInputs.forEach { (k, v) -> add(k to v) }
            add("charmtype" to charmValue)
            add("pouchtype" to pouchValue)
            add("action" to "setcharm")
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingCharmEdit = true, errorMessage = null, statusMessage = null) }
            val (ok, body, err) = postMultiValueForm(url, fields)
            if (!ok) {
                _uiState.update { it.copy(isLoadingCharmEdit = false, errorMessage = err) }
                return@launch
            }
            invalidatePageCache()
            modifyDirty = true
            val parsed = armoryParser.parseModifyPage(body, edit.equipId)
            _uiState.update {
                it.copy(
                    isLoadingCharmEdit = false,
                    charmEdit = null,
                    isLoggedIn = parsed.isLoggedIn,
                    modifyPage = if (parsed.isLoggedIn) parsed else it.modifyPage,
                    statusMessage = parsed.message,
                )
            }
        }
    }

    fun openStatFuse() {
        val mod = _uiState.value.modifyPage ?: return
        val url = mod.statFuseUrl ?: "$ARMORY_BASE_URL&screen=statfuse&upgrade_eqid=${mod.equipId}"
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingStatFuse = true,
                    statFusePlan = null,
                    isComputingStatFusePlan = false,
                    errorMessage = null,
                )
            }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoadingStatFuse = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = armoryParser.parseStatFusePage(res.body, mod.equipId, extraDyn)
            _uiState.update {
                it.copy(
                    isLoadingStatFuse = false,
                    isLoggedIn = parsed.isLoggedIn,
                    statFusePage = if (parsed.isLoggedIn) parsed else null,
                )
            }
        }
    }

    fun closeStatFuse() {
        _uiState.update {
            it.copy(
                statFusePage = null,
                statFusePlan = null,
                isComputingStatFusePlan = false,
            )
        }
    }

    fun setStatFuseIncludeProtected(enabled: Boolean) {
        _uiState.update { it.copy(statFuseIncludeProtected = enabled, statFusePlan = null) }
    }

    fun setStatFuseMinimizePeerless(enabled: Boolean) {
        _uiState.update { it.copy(statFuseMinimizePeerless = enabled, statFusePlan = null) }
    }

    fun computeStatFusePlan() {
        val state = _uiState.value
        val mod = state.modifyPage ?: return
        val fuse = state.statFusePage ?: return
        val targetAttrs = StatFusionPlanner.extractBaseStats(mod.detail)
        if (targetAttrs.isEmpty()) return

        val inferredBaseType = StatFusionPlanner.extractBaseEquipmentType(
            name = mod.name,
            groupLabel = fuse.donors.firstOrNull { it.groupLabel.isNotBlank() }?.groupLabel.orEmpty(),
        )
        val target = StatFusionPlanner.FusionCandidate(
            equipId = mod.equipId,
            name = mod.name,
            quality = mod.quality,
            baseType = inferredBaseType,
            attrs = targetAttrs,
        )
        val donors = fuse.donors.map { row ->
            StatFusionPlanner.FusionCandidate(
                equipId = row.equipId,
                name = row.name,
                quality = row.quality,
                baseType = StatFusionPlanner.extractBaseEquipmentType(row.name, row.groupLabel),
                attrs = StatFusionPlanner.extractBaseStats(row.inlineDetail),
                creditsCost = row.credits ?: 0L,
                isProtected = row.isProtected || row.isLocked || row.isCheckboxDisabled,
            )
        }
        val includeProtected = state.statFuseIncludeProtected
        val minimizePeerless = state.statFuseMinimizePeerless

        viewModelScope.launch {
            _uiState.update { it.copy(isComputingStatFusePlan = true) }
            val plan = withContext(Dispatchers.Default) {
                StatFusionPlanner.findOptimalPlan(
                    target = target,
                    allDonors = donors,
                    includeProtected = includeProtected,
                    minimizePeerless = minimizePeerless,
                )
            }
            _uiState.update {
                it.copy(
                    isComputingStatFusePlan = false,
                    statFusePlan = plan,
                )
            }
        }
    }

    fun executeStatFuse(donorId: Long, keepOpenAndReplan: Boolean = false) {
        val fuse = _uiState.value.statFusePage ?: return
        val url = fuse.formAction ?: "$ARMORY_BASE_URL&screen=statfuse&upgrade_eqid=${fuse.targetEquipId}"
        val fields = buildList {
            fuse.hiddenInputs.forEach { (k, v) -> add(k to v) }
            add("eqids[]" to donorId.toString())
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStatFuse = true, errorMessage = null, statusMessage = null) }
            val (ok, body, err) = postMultiValueForm(url, fields)
            if (!ok) {
                _uiState.update { it.copy(isLoadingStatFuse = false, errorMessage = err) }
                return@launch
            }
            invalidatePageCache()
            modifyDirty = true
            // Reload the target item's modify page to reflect the fused stats
            var parsedMod = armoryParser.parseModifyPage(body, fuse.targetEquipId)
            if (parsedMod.name.isBlank()) {
                val filter = _uiState.value.selectedFilter
                val modUrl = "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${fuse.targetEquipId}"
                val modRes = httpClient.get(modUrl)
                if (modRes.isSuccess) {
                    parsedMod = armoryParser.parseModifyPage(modRes.body, fuse.targetEquipId)
                }
            }

            if (!keepOpenAndReplan || parsedMod.statFuseUrl == null) {
                _uiState.update {
                    it.copy(
                        isLoadingStatFuse = false,
                        statFusePage = null,
                        statFusePlan = null,
                        modifyPage = if (parsedMod.name.isNotBlank()) parsedMod else it.modifyPage,
                        statusMessage = parsedMod.message,
                    )
                }
                return@launch
            }

            // Keep Stat Fusion open and reload remaining donors + recompute plan for the next step
            _uiState.update {
                it.copy(
                    modifyPage = if (parsedMod.name.isNotBlank()) parsedMod else it.modifyPage,
                    statusMessage = parsedMod.message,
                    statFusePlan = null,
                )
            }
            val nextFuseUrl = parsedMod.statFuseUrl ?: "$ARMORY_BASE_URL&screen=statfuse&upgrade_eqid=${fuse.targetEquipId}"
            val nextRes = httpClient.get(nextFuseUrl)
            if (!nextRes.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoadingStatFuse = false,
                        statFusePage = null,
                        errorMessage = nextRes.errorMessage ?: "HTTP ${nextRes.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(nextRes.body)
            val nextFusePage = armoryParser.parseStatFusePage(nextRes.body, fuse.targetEquipId, extraDyn)
            _uiState.update {
                it.copy(
                    isLoadingStatFuse = false,
                    isLoggedIn = nextFusePage.isLoggedIn,
                    statFusePage = if (nextFusePage.isLoggedIn) nextFusePage else null,
                )
            }
            if (nextFusePage.isLoggedIn && nextFusePage.donors.isNotEmpty()) {
                computeStatFusePlan()
            }
        }
    }

    fun executeExtraModifyAction(action: ArmoryModifyAction) {
        val mod = _uiState.value.modifyPage ?: return
        if (!action.enabled) return
        val filter = _uiState.value.selectedFilter
        val url = action.formAction
            ?: "$ARMORY_BASE_URL&screen=modify&filter=${filter.filterParam}&eqids[]=${mod.equipId}"
        val fields = action.hiddenInputs.entries.map { it.key to it.value }
        executeModifyPost(url, fields, mod.equipId)
    }

    private fun executeModifyPost(
        url: String,
        fields: List<Pair<String, String>>,
        equipId: Long,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModify = true, errorMessage = null, statusMessage = null) }
            val (ok, body, err) = postMultiValueForm(url, fields)
            if (!ok) {
                _uiState.update { it.copy(isLoadingModify = false, errorMessage = err) }
                return@launch
            }
            invalidatePageCache()
            modifyDirty = true
            val parsed = armoryParser.parseModifyPage(body, equipId)
            _uiState.update {
                it.copy(
                    isLoadingModify = false,
                    isLoggedIn = parsed.isLoggedIn,
                    modifyPage = if (parsed.isLoggedIn) parsed else it.modifyPage,
                    statusMessage = parsed.message,
                )
            }
        }
    }

    fun openEquipmentDetail(row: ArmoryEquipRow) {
        val inline = row.inlineDetail
        val key = row.equipKey
        if (inline == null && key.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    detailSheetOpen = true,
                    isLoadingDetail = false,
                    activeDetail = null,
                    detailError = "no_key",
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                detailSheetOpen = true,
                activeDetail = inline,
                detailError = null,
                isLoadingDetail = !key.isNullOrBlank(),
            )
        }
        if (!key.isNullOrBlank()) {
            viewModelScope.launch {
                val res = httpClient.get("$BASE_URL/equip/${row.equipId}/$key")
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            detailError = if (it.activeDetail == null) (res.errorMessage ?: "HTTP ${res.statusCode}") else null,
                        )
                    }
                    return@launch
                }
                val detail = equipmentParser.parseEquipDetailPage(res.body, row.equipId, key)
                _uiState.update {
                    it.copy(isLoadingDetail = false, activeDetail = detail, detailError = null)
                }
            }
        }
    }

    fun dismissDetailSheet() {
        _uiState.update {
            it.copy(detailSheetOpen = false, isLoadingDetail = false, activeDetail = null, detailError = null)
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private suspend fun fetchDynEquipMap(html: String): Map<Long, DynEquipData> {
        val urls = equipmentParser.extractDynJsUrls(html)
        if (urls.isEmpty()) return emptyMap()
        val merged = linkedMapOf<Long, DynEquipData>()
        coroutineScope {
            urls.map { url ->
                async {
                    runCatching { httpClient.get(url) }.getOrNull()
                }
            }.awaitAll().forEach { jsRes ->
                if (jsRes != null && jsRes.isSuccess && jsRes.body.isNotBlank()) {
                    merged.putAll(equipmentParser.parseDynEquipMap(jsRes.body))
                }
            }
        }
        return merged
    }

    /**
     * Execute a form POST that supports repeated keys such as `eqids[]=1&eqids[]=2`
     * through [HvHttpClient.postFormEntries] so Isekai mode URL rewriting is always applied.
     */
    private suspend fun postMultiValueForm(
        url: String,
        fields: List<Pair<String, String>>,
    ): Triple<Boolean, String, String?> {
        val res = httpClient.postFormEntries(url, fields)
        return Triple(res.isSuccess, res.body, res.errorMessage)
    }

    companion object {
        const val BASE_URL = "https://hentaiverse.org"
        const val ARMORY_BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=am"
        /** 军械库列表缓存窗口有效期（3 分钟）；退出军械库或改变装备状态时会立即清空。 */
        const val CACHE_WINDOW_MS = 3 * 60_000L

        fun buildListUrl(screen: ArmoryScreenTab, filter: ArmoryFilter): String =
            buildString {
                append(ARMORY_BASE_URL)
                append("&screen=").append(screen.screenParam)
                // 「全部」不带 filter，服务器返回整个军械库（所有类别）
                if (filter.hasQueryParam) append("&filter=").append(filter.filterParam)
            }
    }
}
