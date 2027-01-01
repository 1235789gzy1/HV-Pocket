package com.hv.pocket.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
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
import com.hv.pocket.feature.character.data.CharacterOverviewRepository
import com.hv.pocket.feature.character.data.DynEquipData
import com.hv.pocket.feature.character.data.EquipExcellenceRating
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentDetailCache
import com.hv.pocket.feature.character.data.EquipmentParser
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.data.EquippedGearCache
import com.hv.pocket.feature.character.domain.ShopUpgradeEstimator
import com.hv.pocket.feature.character.domain.ShopUpgradeEstimator.ShopUpgradeEstimate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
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
    /** 异步计算好的装备优秀度评分缓存（equipId -> EquipExcellenceRating），避免主线程遍历卡顿。 */
    val ratingMap: Map<Long, EquipExcellenceRating> = emptyMap(),
    /** 异步计算好的「对当前玩家提升」估算缓存（equipId -> ShopUpgradeEstimate），按需在选「按提升」排序时触发。 */
    val upgradeMap: Map<Long, ShopUpgradeEstimate> = emptyMap(),
    val isComputingUpgrades: Boolean = false,
    val upgradeContextLabelZh: String? = null,
    val upgradeContextLabelEn: String? = null,
    /** 当前已穿戴 7 槽位装备详情（逻辑槽位 1..7 -> EquipmentDetail），用于商店/军械库一键对比。 */
    val equippedDetailsBySlot: Map<Int, EquipmentDetail> = emptyMap(),
    /** 一键对比弹窗：(当前穿戴装备详情, 商店/军械库待选装备详情)。 */
    val quickComparePair: Pair<EquipmentDetail, EquipmentDetail>? = null,
    val isComputingRatings: Boolean = false,
    val ratingProgressDone: Int = 0,
    val ratingProgressTotal: Int = 0,
    /** 正在流式拉取「全部」分类列表时的分类进度（done < total 时在顶部展示进度条，首个分类回来即立刻渲染列表）。 */
    val categoryLoadDone: Int = 0,
    val categoryLoadTotal: Int = 0,
    /** 系统装备商店（PURCHASE）持久化品质过滤（空集 = 显示全部品质；非空 = 仅显示并计算选中品质的评分）。 */
    val shopAllowedQualities: Set<EquipmentQuality> = emptySet(),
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
    private val preferencesRepository: AppPreferencesRepository,
    private val equippedGearCache: EquippedGearCache,
    private val overviewRepository: CharacterOverviewRepository,
) : ViewModel() {

    private var upgradeJob: Job? = null
    private var cachedUpgradeContext: ShopUpgradeEstimator.PlayerUpgradeContext? = null

    private fun extractEquippedDetailMap(ctx: ShopUpgradeEstimator.PlayerUpgradeContext): Map<Int, EquipmentDetail> {
        val out = linkedMapOf<Int, EquipmentDetail>()
        ctx.equippedBySlot.forEach { (slot, cand) ->
            val det = cand?.detail ?: cand?.let { detailCache.get(it.equipId, it.equipKey) }
            if (det != null) out[slot] = det
        }
        return out
    }

    /** 商店/军械库一键与当前对应槽位穿戴装备对比（若缓存缺失则自动补拉一次当前装备页）。 */
    fun openCompareWithEquipped(logicalSlot: Int?, candidate: EquipmentDetail) {
        if (logicalSlot == null) return
        val cachedDet = _uiState.value.equippedDetailsBySlot[logicalSlot]
            ?: cachedUpgradeContext?.equippedBySlot?.get(logicalSlot)?.let { c ->
                c.detail ?: detailCache.get(c.equipId, c.equipKey)
            }
        if (cachedDet != null) {
            _uiState.update { it.copy(quickComparePair = cachedDet to candidate) }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val eqPage = equippedGearCache.getOrFetchEquipmentPage(force = true)
            if (eqPage == null || eqPage.slots.isEmpty()) {
                _uiState.update {
                    it.copy(statusMessage = "暂时无法读取当前穿戴装备（若正在战斗中请先结束战斗）")
                }
                return@launch
            }
            val ctx = ShopUpgradeEstimator.prepareContext(eqPage, overviewRepository.state.value.page)
            cachedUpgradeContext = ctx
            val detMap = extractEquippedDetailMap(ctx)
            val resolved = detMap[logicalSlot]
            _uiState.update { cur ->
                if (resolved != null) {
                    cur.copy(
                        equippedDetailsBySlot = detMap,
                        quickComparePair = resolved to candidate,
                    )
                } else {
                    cur.copy(
                        equippedDetailsBySlot = detMap,
                        statusMessage = "当前对应槽位未穿戴装备，无法对比",
                    )
                }
            }
        }
    }

    fun dismissQuickCompare() {
        _uiState.update { it.copy(quickComparePair = null) }
    }

    fun getCachedPlayerLevel(): Int? = cachedUpgradeContext?.playerLevel

    /**
     * 按需触发「对当前玩家提升」后台估算（仅在用户切换到「按提升」排序时调用）：
     * - 复用内存缓存窗口里已解析的装备详情，不额外发大量请求；
     * - 首次调用时读取已缓存的当前 7 槽位穿戴与角色面板（未缓存则静默拉取一次 `?s=Character&ss=eq`）。
     */
    fun requestUpgradeEstimates(forceRefreshPlayer: Boolean = false) {
        val curPage = _uiState.value.page ?: return
        val allowed = if (curPage.screen == ArmoryScreenTab.PURCHASE) _uiState.value.shopAllowedQualities else emptySet()
        val itemsToEval = curPage.items.filter { row ->
            row.inlineDetail != null && (allowed.isEmpty() || row.quality in allowed)
        }
        if (itemsToEval.isEmpty()) return

        val existing = _uiState.value.upgradeMap
        if (!forceRefreshPlayer && cachedUpgradeContext != null && itemsToEval.all { it.equipId in existing }) {
            return
        }

        upgradeJob?.cancel()
        upgradeJob = viewModelScope.launch(Dispatchers.Default) {
            // 防抖：品质筛选连续切换或评分流式入库时合并为一次计算，避免并发堆积与内存暴涨
            kotlinx.coroutines.delay(200L)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            _uiState.update { it.copy(isComputingUpgrades = true) }
            if (overviewRepository.state.value.page == null) {
                runCatching { overviewRepository.refreshCharacter() }
            }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val ctx = if (!forceRefreshPlayer && cachedUpgradeContext != null) {
                cachedUpgradeContext!!
            } else {
                val eqPage = equippedGearCache.getOrFetchEquipmentPage(force = forceRefreshPlayer)
                if (eqPage == null) {
                    _uiState.update { it.copy(isComputingUpgrades = false) }
                    return@launch
                }
                ShopUpgradeEstimator.prepareContext(eqPage, overviewRepository.state.value.page).also {
                    cachedUpgradeContext = it
                }
            }

            val ctxZh = "${ctx.profile.zhLabel} · Lv.${ctx.playerLevel}"
            val ctxEn = "${ctx.profile.enLabel} · Lv.${ctx.playerLevel}"
            val equippedDetMap = extractEquippedDetailMap(ctx)
            val computed = HashMap<Long, ShopUpgradeEstimate>(itemsToEval.size)
            val baseMap = if (forceRefreshPlayer) emptyMap() else _uiState.value.upgradeMap

            for (row in itemsToEval) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (!forceRefreshPlayer && row.equipId in baseMap) continue
                val est = ShopUpgradeEstimator.estimate(
                    equipId = row.equipId,
                    name = row.name,
                    quality = row.quality,
                    detail = row.inlineDetail,
                    ctx = ctx,
                )
                if (est != null) {
                    computed[row.equipId] = est
                }
            }

            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            _uiState.update { cur ->
                cur.copy(
                    upgradeMap = (if (forceRefreshPlayer) emptyMap() else cur.upgradeMap) + computed,
                    isComputingUpgrades = false,
                    upgradeContextLabelZh = ctxZh,
                    upgradeContextLabelEn = ctxEn,
                    equippedDetailsBySlot = equippedDetMap,
                )
            }
        }
    }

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
        val pendingDynUrls: List<String> = emptyList(),
        val cachedAtMillis: Long,
    )

    private var modifyDirty: Boolean = false
    private var loadJob: Job? = null
    private var ratingJob: Job? = null
    private var currentIsIsekai: Boolean = false
    private var lastPendingDynUrls: List<String> = emptyList()

    init {
        viewModelScope.launch {
            preferencesRepository.prefs
                .map { p ->
                    p.isekaiMode to parseShopQualityFilter(
                        if (p.isekaiMode) p.shopQualityFilterIsekai else p.shopQualityFilter,
                    )
                }
                .distinctUntilChanged()
                .collect { (isekai, allowed) ->
                    val worldSwitched = isekai != currentIsIsekai
                    currentIsIsekai = isekai
                    if (worldSwitched) {
                        cachedUpgradeContext = null
                        _uiState.update {
                            it.copy(
                                upgradeMap = emptyMap(),
                                upgradeContextLabelZh = null,
                                upgradeContextLabelEn = null,
                                equippedDetailsBySlot = emptyMap(),
                                quickComparePair = null,
                            )
                        }
                    }
                    val prev = _uiState.value.shopAllowedQualities
                    _uiState.update { it.copy(shopAllowedQualities = allowed) }
                    val curPage = _uiState.value.page
                    if (prev != allowed && curPage != null && curPage.screen == ArmoryScreenTab.PURCHASE) {
                        scheduleAsyncDetailsAndRatings(
                            screen = curPage.screen,
                            filter = curPage.filter,
                            allItems = curPage.items,
                            pendingDynUrls = lastPendingDynUrls,
                            allowedQualities = allowed,
                        )
                    }
                }
        }

        // 监听当前装备页变更（切换装备套装、换装或切换人格）并立即清空军械库/商店对比缓存，彻底杜绝跨人格对比旧装备
        viewModelScope.launch {
            equippedGearCache.equipPageRevision
                .drop(1)
                .collect {
                    cachedUpgradeContext = null
                    _uiState.update {
                        it.copy(
                            upgradeMap = emptyMap(),
                            upgradeContextLabelZh = null,
                            upgradeContextLabelEn = null,
                            equippedDetailsBySlot = emptyMap(),
                            quickComparePair = null,
                        )
                    }
                }
        }

        // 监听人格切换（含外部或主页直接切人格）：立即失效装备缓存与对比快照
        viewModelScope.launch {
            overviewRepository.state
                .map { st -> st.page?.personas?.firstOrNull { p -> p.isSelected }?.id }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    equippedGearCache.invalidateEquipmentPage()
                    cachedUpgradeContext = null
                    _uiState.update {
                        it.copy(
                            upgradeMap = emptyMap(),
                            upgradeContextLabelZh = null,
                            upgradeContextLabelEn = null,
                            equippedDetailsBySlot = emptyMap(),
                            quickComparePair = null,
                        )
                    }
                }
        }
    }

    fun setShopQualityFilter(qualities: Set<EquipmentQuality>) {
        val prev = _uiState.value.shopAllowedQualities
        if (qualities == prev) return
        _uiState.update { it.copy(shopAllowedQualities = qualities) }
        val curPage = _uiState.value.page
        if (curPage != null && curPage.screen == ArmoryScreenTab.PURCHASE) {
            scheduleAsyncDetailsAndRatings(
                screen = curPage.screen,
                filter = curPage.filter,
                allItems = curPage.items,
                pendingDynUrls = lastPendingDynUrls,
                allowedQualities = qualities,
            )
        }
        val isekaiSnapshot = currentIsIsekai
        viewModelScope.launch {
            preferencesRepository.setShopQualityFilter(
                csv = serializeShopQualityFilter(qualities),
                isekai = isekaiSnapshot,
            )
        }
    }

    fun toggleShopQualityFilter(quality: EquipmentQuality) {
        val current = _uiState.value.shopAllowedQualities
        val next = if (quality in current) current - quality else current + quality
        setShopQualityFilter(next)
    }

    fun clearShopQualityFilter() {
        setShopQualityFilter(emptySet())
    }

    private fun getCachedPage(screen: ArmoryScreenTab, filter: ArmoryFilter): CachedArmoryPage? {
        val raw = if (screen == ArmoryScreenTab.PURCHASE) {
            val shopEntry = sharedShopPageCache[currentIsIsekai to filter]
            if (shopEntry != null && System.currentTimeMillis() - shopEntry.cachedAtMillis > SHOP_CACHE_WINDOW_MS) {
                sharedShopPageCache.remove(currentIsIsekai to filter)
                null
            } else shopEntry
        } else {
            val key = Triple(currentIsIsekai, screen, filter)
            val entry = sharedArmoryPageCache[key]
            if (entry != null && System.currentTimeMillis() - entry.cachedAtMillis > CACHE_WINDOW_MS) {
                sharedArmoryPageCache.remove(key)
                null
            } else entry
        } ?: return null
        // 命中页面缓存时顺便用最新的内存详情缓存回填（避免之前未拉完 dynjs 的条目继续缺 equipKey）
        val rehydrated = hydrateAndCacheDetails(raw.page)
        val remainingDynUrls = if (rehydrated.items.any { it.inlineDetail == null || it.equipKey.isNullOrBlank() }) {
            raw.pendingDynUrls
        } else {
            emptyList()
        }
        return raw.copy(page = rehydrated, pendingDynUrls = remainingDynUrls)
    }

    private fun putCachedPage(
        screen: ArmoryScreenTab,
        filter: ArmoryFilter,
        page: ArmoryListPage,
        pendingDynUrls: List<String> = emptyList(),
    ) {
        if (!page.isLoggedIn) return
        val cached = CachedArmoryPage(
            page = page.copy(filter = filter),
            pendingDynUrls = pendingDynUrls,
            cachedAtMillis = System.currentTimeMillis(),
        )
        if (screen == ArmoryScreenTab.PURCHASE) {
            sharedShopPageCache[currentIsIsekai to filter] = cached
        } else {
            sharedArmoryPageCache[Triple(currentIsIsekai, screen, filter)] = cached
        }
    }

    private fun invalidatePageCache(screenOnly: ArmoryScreenTab? = null) {
        if (screenOnly == null || screenOnly == ArmoryScreenTab.PURCHASE) {
            val iter = sharedShopPageCache.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().first == currentIsIsekai) iter.remove()
            }
        }
        if (screenOnly == null) {
            val iter = sharedArmoryPageCache.keys.iterator()
            while (iter.hasNext()) {
                if (iter.next().first == currentIsIsekai) iter.remove()
            }
        } else if (screenOnly != ArmoryScreenTab.PURCHASE) {
            val iter = sharedArmoryPageCache.keys.iterator()
            while (iter.hasNext()) {
                val k = iter.next()
                if (k.first == currentIsIsekai && k.second == screenOnly) iter.remove()
            }
        }
    }

    /** 退出军械库页面时仅停止进行中的评分与加载协程（玩家装备列表与评分缓存按 10 分钟 / 商店 15 分钟跨进出保留，手动刷新或操作变更时即时失效）。 */
    fun clearCacheOnExit() {
        loadJob?.cancel()
        loadJob = null
        ratingJob?.cancel()
        ratingJob = null
        hasLoadedOnce = false
        modifyDirty = false
    }

    override fun onCleared() {
        loadJob?.cancel()
        ratingJob?.cancel()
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
            cachedUpgradeContext = null
            _uiState.update { it.copy(upgradeMap = emptyMap(), upgradeContextLabelZh = null, upgradeContextLabelEn = null) }
            invalidatePageCache(screenOnly = cur.selectedScreen)
            loadPage(cur.selectedScreen, cur.selectedFilter, forceRefresh = true)
        }
    }

    private data class FetchedArmoryResult(
        val page: ArmoryListPage,
        val pendingDynUrls: List<String> = emptyList(),
    )

    private fun loadPage(
        screen: ArmoryScreenTab,
        filter: ArmoryFilter,
        forceRefresh: Boolean = false,
    ) {
        loadJob?.cancel()
        ratingJob?.cancel()
        loadJob = viewModelScope.launch {
            currentIsIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
            if (!forceRefresh) {
                getCachedPage(screen, filter)?.let { cached ->
                    _uiState.update { it.copy(categoryLoadDone = 0, categoryLoadTotal = 0) }
                    applyLoadedPage(cached.page, filter, pendingDynUrls = cached.pendingDynUrls)
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    categoryLoadDone = 0,
                    categoryLoadTotal = 0,
                )
            }
            if (filter == ArmoryFilter.ALL) {
                loadAllCategoriesStreaming(screen, forceRefresh = forceRefresh)
                return@launch
            }
            val result = fetchListPageFast(screen, filter)?.also {
                putCachedPage(screen, filter, it.page, pendingDynUrls = it.pendingDynUrls)
            }
            if (result == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "加载军械库失败")
                }
                return@launch
            }
            applyLoadedPage(result.page, filter, pendingDynUrls = result.pendingDynUrls)
        }
    }

    private fun applyLoadedPage(
        parsed: ArmoryListPage,
        requestedFilter: ArmoryFilter,
        pendingDynUrls: List<String> = emptyList(),
    ) {
        updatePriceCaches(parsed)
        val carriedSelection = if (pendingSalvageIds.isNotEmpty() && parsed.isLoggedIn) {
            parsed.items.map { it.equipId }.filter { it in pendingSalvageIds }.toSet()
        } else {
            emptySet()
        }
        val resolvedFilter = if (requestedFilter == ArmoryFilter.ALL) ArmoryFilter.ALL else parsed.filter
        lastPendingDynUrls = pendingDynUrls
        val allowedQualities = if (parsed.screen == ArmoryScreenTab.PURCHASE) {
            _uiState.value.shopAllowedQualities
        } else {
            emptySet()
        }
        val targetItems = if (allowedQualities.isNotEmpty()) {
            parsed.items.filter { it.quality in allowedQualities }
        } else {
            parsed.items
        }
        val cachedRatings = buildMap<Long, EquipExcellenceRating>(targetItems.size) {
            targetItems.forEach { row ->
                sharedRatingCache[row.equipId]?.let { put(row.equipId, it) }
            }
        }
        val unratedCount = targetItems.count { row ->
            !cachedRatings.containsKey(row.equipId) && (row.inlineDetail != null || pendingDynUrls.isNotEmpty())
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isLoggedIn = parsed.isLoggedIn,
                selectedScreen = parsed.screen,
                selectedFilter = resolvedFilter,
                page = if (parsed.isLoggedIn) parsed.copy(filter = resolvedFilter) else it.page,
                selectedIds = carriedSelection,
                statusMessage = parsed.message ?: it.statusMessage,
                ratingMap = it.ratingMap + cachedRatings,
                isComputingRatings = unratedCount > 0,
                ratingProgressDone = targetItems.size - unratedCount,
                ratingProgressTotal = targetItems.size,
            )
        }
        scheduleAsyncDetailsAndRatings(
            screen = parsed.screen,
            filter = resolvedFilter,
            allItems = parsed.items,
            pendingDynUrls = pendingDynUrls,
            allowedQualities = allowedQualities,
        )
        if (pendingSalvageIds.isNotEmpty()) {
            pendingSalvageIds = emptySet()
            if (parsed.screen == ArmoryScreenTab.SALVAGE && carriedSelection.isNotEmpty()) {
                executeBatchAction()
            }
        }
    }

    /**
     * 第二阶段后台异步加载：
     * 1) 先为已有内联详情但尚未评分的装备逐批计算评分；
     * 2) 再按需逐个拉取 dynjs 详情脚本，解析出每个装备的详情与评分并增量替换列表里的 `-` 占位符，
     *    同时写回缓存，确保列表首屏毫秒级呈现、评分流式就位。
     */
    private fun scheduleAsyncDetailsAndRatings(
        screen: ArmoryScreenTab,
        filter: ArmoryFilter,
        allItems: List<ArmoryEquipRow>,
        pendingDynUrls: List<String>,
        allowedQualities: Set<EquipmentQuality> = emptySet(),
    ) {
        ratingJob?.cancel()
        val targetItems = if (screen == ArmoryScreenTab.PURCHASE && allowedQualities.isNotEmpty()) {
            allItems.filter { it.quality in allowedQualities }
        } else {
            allItems
        }
        if (targetItems.isEmpty()) {
            _uiState.update {
                it.copy(isComputingRatings = false, ratingProgressDone = 0, ratingProgressTotal = 0)
            }
            return
        }
        val total = targetItems.size
        ratingJob = viewModelScope.launch(Dispatchers.Default) {
            val rowById = targetItems.associateBy { it.equipId }
            val resolvedDetails = HashMap<Long, EquipmentDetail>()
            val resolvedKeys = HashMap<Long, String>()
            val newRatings = HashMap<Long, EquipExcellenceRating>()
            var done = targetItems.count { sharedRatingCache.containsKey(it.equipId) }

            fun publishProgress(isDone: Boolean) {
                if (!isActive) return
                val ratingSnap = if (newRatings.isEmpty()) emptyMap() else newRatings.toMap()
                val detailSnap = if (resolvedDetails.isEmpty()) emptyMap() else resolvedDetails.toMap()
                val keySnap = if (resolvedKeys.isEmpty()) emptyMap() else resolvedKeys.toMap()
                // 仅增量发布本批次产物，立刻清空临时 Map，防止 1000+ 装备 O(N²) 重复拷贝撑爆内存
                newRatings.clear()
                resolvedDetails.clear()
                resolvedKeys.clear()
                val progress = done.coerceAtMost(total)
                _uiState.update { cur ->
                    val updatedPage = cur.page?.let { p ->
                        if (detailSnap.isEmpty() && keySnap.isEmpty()) p
                        else p.copy(
                            items = p.items.map { r ->
                                val d = detailSnap[r.equipId]
                                val k = keySnap[r.equipId]
                                if (d != null || (k != null && r.equipKey == null)) {
                                    r.copy(
                                        inlineDetail = d ?: r.inlineDetail,
                                        equipKey = k ?: r.equipKey,
                                    )
                                } else r
                            },
                        )
                    }
                    if (updatedPage != null && updatedPage.screen == screen && updatedPage.filter == filter) {
                        val remainUrls = if (isDone && updatedPage.items.none { it.inlineDetail == null || it.equipKey.isNullOrBlank() }) {
                            emptyList()
                        } else {
                            pendingDynUrls
                        }
                        putCachedPage(screen, filter, updatedPage, pendingDynUrls = remainUrls)
                    }
                    cur.copy(
                        page = updatedPage ?: cur.page,
                        ratingMap = if (ratingSnap.isEmpty()) cur.ratingMap else cur.ratingMap + ratingSnap,
                        ratingProgressDone = if (isDone) total else progress,
                        ratingProgressTotal = total,
                        isComputingRatings = !isDone && progress < total,
                    )
                }
            }

            // 1. 先处理已有 inlineDetail 但无评分的条目（仅限目标品质）
            val readyDetails = targetItems.filter { it.inlineDetail != null && !sharedRatingCache.containsKey(it.equipId) }
            for (chunk in readyDetails.chunked(48)) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                for (row in chunk) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val detail = row.inlineDetail ?: continue
                    val rating = EquipmentStatScaler.computeExcellenceRating(detail)
                    if (rating != null) {
                        sharedRatingCache[row.equipId] = rating
                        newRatings[row.equipId] = rating
                    }
                    done++
                }
                publishProgress(isDone = false)
            }

            // 2. 仅对目标品质中仍缺 inlineDetail 的装备逐个拉取 dynjs 脚本并增量解析与评分（被排除的垃圾装备完全跳过）
            val stillMissingDetail = targetItems.any { it.inlineDetail == null && !sharedShopDetailCache.containsKey(it.equipId) }
            if (stillMissingDetail && pendingDynUrls.isNotEmpty()) {
                for (url in pendingDynUrls) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    val jsRes = withContext(Dispatchers.IO) {
                        runCatching { httpClient.get(url) }.getOrNull()
                    }
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    if (jsRes == null || !jsRes.isSuccess || jsRes.body.isBlank()) continue
                    val dynMap = equipmentParser.parseDynEquipMap(jsRes.body)
                    var batchCounter = 0
                    for ((equipId, dyn) in dynMap) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val row = rowById[equipId] ?: continue
                        if (row.inlineDetail != null && sharedRatingCache.containsKey(equipId)) continue
                        if (!dyn.key.isNullOrBlank()) resolvedKeys[equipId] = dyn.key
                        val detailHtml = dyn.detailHtml
                        if (detailHtml.isNotBlank()) {
                            val quality = if (dyn.qualityGrade > 0) EquipmentQuality.fromGrade(dyn.qualityGrade) else row.quality
                            val detail = equipmentParser.parseDetailFragment(
                                detailHtml = detailHtml,
                                equipId = equipId,
                                equipKey = dyn.key,
                                name = dyn.title.ifBlank { row.name },
                                quality = quality,
                            )
                            if (sharedShopDetailCache.size > MAX_SHOP_DETAIL_CACHE) {
                                sharedShopDetailCache.clear()
                            }
                            sharedShopDetailCache[equipId] = detail
                            resolvedDetails[equipId] = detail
                            val rating = EquipmentStatScaler.computeExcellenceRating(detail)
                            if (rating != null) {
                                sharedRatingCache[equipId] = rating
                                newRatings[equipId] = rating
                            }
                        }
                        done++
                        batchCounter++
                        if (batchCounter >= 48) {
                            batchCounter = 0
                            publishProgress(isDone = false)
                        }
                    }
                    if (batchCounter > 0) {
                        publishProgress(isDone = false)
                    }
                }
            }

            publishProgress(isDone = true)
        }
    }

    /**
     * 第一阶段极速拉取单分类 HTML：绝不等待 dynjs 下载，立刻解析列表并用本地详情缓存回填，
     * 缺失详情的 dynjs URL 交给后台第二阶段流式拉取并逐批替换 `-` 评分。
     */
    private suspend fun fetchListPageFast(screen: ArmoryScreenTab, filter: ArmoryFilter): FetchedArmoryResult? {
        val res = httpClient.get(buildListUrl(screen, filter))
        if (!res.isSuccess) return null
        return withContext(Dispatchers.Default) {
            val base = armoryParser.parseArmoryListPage(res.body, screen, filter, emptyMap())
            val hydrated = hydrateAndCacheDetails(base)
            val needsDyn = hydrated.items.any { it.inlineDetail == null || it.equipKey.isNullOrBlank() }
            val dynUrls = if (needsDyn) equipmentParser.extractDynJsUrls(res.body).distinct() else emptyList()
            FetchedArmoryResult(page = hydrated, pendingDynUrls = dynUrls)
        }
    }

    private fun hydrateAndCacheDetails(page: ArmoryListPage): ArmoryListPage {
        if (sharedShopDetailCache.size > MAX_SHOP_DETAIL_CACHE) {
            sharedShopDetailCache.clear()
        }
        val hydrated = page.items.map { row ->
            val detail = row.inlineDetail
                ?: sharedShopDetailCache[row.equipId]
                ?: detailCache.get(row.equipId, row.equipKey)
            if (row.inlineDetail != null) {
                sharedShopDetailCache[row.equipId] = row.inlineDetail
                detailCache.put(row.inlineDetail)
            }
            if (detail != null && (row.inlineDetail == null || row.equipKey.isNullOrBlank())) {
                row.copy(
                    inlineDetail = row.inlineDetail ?: detail,
                    equipKey = row.equipKey?.takeIf { it.isNotBlank() } ?: detail.equipKey,
                )
            } else {
                row
            }
        }
        return page.copy(items = hydrated)
    }

    /**
     * 第一阶段流式拉取「全部」分类：
     * 并发请求缺失分类的 HTML，每返回一个分类立刻解析并刷新列表（首个分类回来即取消全屏转圈），
     * 避免等待 7~9 个分类全部返回才显示界面；全部 HTML 就位后再在后台流式拉取 dynjs 并更新评分。
     */
    private suspend fun loadAllCategoriesStreaming(
        screen: ArmoryScreenTab,
        forceRefresh: Boolean = false,
        overrideStatusMessage: String? = null,
    ) = coroutineScope {
        val filters = if (screen == ArmoryScreenTab.PURCHASE) {
            listOf(
                ArmoryFilter.WEAPON_1H,
                ArmoryFilter.WEAPON_2H,
                ArmoryFilter.WEAPON_STAFF,
                ArmoryFilter.SHIELD,
                ArmoryFilter.ARMOR_CLOTH,
                ArmoryFilter.ARMOR_LIGHT,
                ArmoryFilter.ARMOR_HEAVY,
            )
        } else {
            listOf(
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
        }
        val pagesByFilter = linkedMapOf<ArmoryFilter, ArmoryListPage>()
        val toFetch = mutableListOf<ArmoryFilter>()
        val dynUrlSet = linkedSetOf<String>()
        for (f in filters) {
            val cached = if (!forceRefresh) getCachedPage(screen, f) else null
            if (cached != null) {
                pagesByFilter[f] = cached.page
                dynUrlSet.addAll(cached.pendingDynUrls)
            } else {
                toFetch += f
            }
        }

        val totalCats = filters.size
        var loadedCats = pagesByFilter.size

        fun buildMergedPage(): ArmoryListPage? {
            val ordered = filters.mapNotNull { pagesByFilter[it] }
            val first = ordered.firstOrNull() ?: return null
            val merged = ordered.asSequence()
                .flatMap { it.items.asSequence() }
                .distinctBy { it.equipId }
                .toList()
            return first.copy(filter = ArmoryFilter.ALL, items = merged, availableFilters = filters)
        }

        fun publishPartial(allPage: ArmoryListPage, doneCount: Int, stillLoadingMore: Boolean) {
            updatePriceCaches(allPage)
            val cachedRatings = buildMap<Long, EquipExcellenceRating>(allPage.items.size) {
                allPage.items.forEach { row ->
                    sharedRatingCache[row.equipId]?.let { put(row.equipId, it) }
                }
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = allPage.isLoggedIn,
                    selectedScreen = allPage.screen,
                    selectedFilter = ArmoryFilter.ALL,
                    page = if (allPage.isLoggedIn) allPage else it.page,
                    statusMessage = allPage.message ?: it.statusMessage,
                    ratingMap = it.ratingMap + cachedRatings,
                    categoryLoadDone = if (stillLoadingMore) doneCount else 0,
                    categoryLoadTotal = if (stillLoadingMore) totalCats else 0,
                )
            }
        }

        // 若已有部分分类命中缓存，立刻先展示
        buildMergedPage()?.let { initial ->
            publishPartial(initial, loadedCats, stillLoadingMore = toFetch.isNotEmpty())
        } ?: run {
            _uiState.update {
                it.copy(categoryLoadDone = loadedCats, categoryLoadTotal = totalCats)
            }
        }

        if (toFetch.isNotEmpty()) {
            val channel = Channel<Pair<ArmoryFilter, String?>>(capacity = Channel.UNLIMITED)
            toFetch.forEach { f ->
                launch(Dispatchers.IO) {
                    val body = runCatching { httpClient.get(buildListUrl(screen, f)) }
                        .getOrNull()
                        ?.takeIf { it.isSuccess }
                        ?.body
                    channel.send(f to body)
                }
            }
            repeat(toFetch.size) {
                val (f, body) = channel.receive()
                loadedCats++
                if (body != null) {
                    val (parsed, urls) = withContext(Dispatchers.Default) {
                        val p = hydrateAndCacheDetails(armoryParser.parseArmoryListPage(body, screen, f, emptyMap()))
                        val u = if (p.items.any { it.inlineDetail == null || it.equipKey.isNullOrBlank() }) {
                            equipmentParser.extractDynJsUrls(body)
                        } else emptyList()
                        p to u
                    }
                    putCachedPage(screen, f, parsed, pendingDynUrls = urls)
                    pagesByFilter[f] = parsed
                    dynUrlSet.addAll(urls)
                    buildMergedPage()?.let { partial ->
                        publishPartial(partial, loadedCats, stillLoadingMore = loadedCats < totalCats)
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            categoryLoadDone = if (loadedCats < totalCats) loadedCats else 0,
                            categoryLoadTotal = if (loadedCats < totalCats) totalCats else 0,
                        )
                    }
                }
            }
            channel.close()
        }

        val finalPage = buildMergedPage()
        if (finalPage == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    categoryLoadDone = 0,
                    categoryLoadTotal = 0,
                    errorMessage = "加载军械库失败",
                )
            }
            return@coroutineScope
        }
        val finalWithMsg = if (overrideStatusMessage != null) finalPage.copy(message = overrideStatusMessage) else finalPage
        putCachedPage(screen, ArmoryFilter.ALL, finalPage, pendingDynUrls = dynUrlSet.toList())
        _uiState.update { it.copy(categoryLoadDone = 0, categoryLoadTotal = 0) }
        applyLoadedPage(finalWithMsg, ArmoryFilter.ALL, pendingDynUrls = dynUrlSet.toList())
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
            val parsed = withContext(Dispatchers.Default) {
                hydrateAndCacheDetails(armoryParser.parseArmoryListPage(body, page.screen, page.filter, emptyMap()))
            }
            val actionMsg = parsed.message ?: page.submitLabel.ifBlank { page.screen.screenParam }
            if (page.filter == ArmoryFilter.ALL && parsed.isLoggedIn) {
                _uiState.update { it.copy(statusMessage = actionMsg, selectedIds = emptySet()) }
                loadAllCategoriesStreaming(
                    screen = page.screen,
                    forceRefresh = true,
                    overrideStatusMessage = actionMsg,
                )
            } else {
                val dynUrls = withContext(Dispatchers.Default) {
                    if (parsed.items.any { it.inlineDetail == null }) {
                        equipmentParser.extractDynJsUrls(body).distinct()
                    } else emptyList()
                }
                putCachedPage(page.screen, page.filter, parsed, pendingDynUrls = dynUrls)
                applyLoadedPage(parsed.copy(message = actionMsg), page.filter, pendingDynUrls = dynUrls)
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
            sharedRatingCache.remove(edit.equipId)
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
            sharedRatingCache.remove(fuse.targetEquipId)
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
            sharedRatingCache.remove(equipId)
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
        val cachedInline = row.inlineDetail
            ?: sharedShopDetailCache[row.equipId]
            ?: detailCache.get(row.equipId, row.equipKey)
        val initialKey = row.equipKey?.takeIf { it.isNotBlank() }
            ?: cachedInline?.equipKey?.takeIf { it.isNotBlank() }

        // 若因流式加载尚未完成或品质过滤跳过了 dynjs，先尝试按需拉取 dynjs 补齐 equipKey 与内联详情，不直接报 no_key
        if (cachedInline == null && initialKey.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    detailSheetOpen = true,
                    activeDetail = null,
                    detailError = null,
                    isLoadingDetail = true,
                )
            }
            viewModelScope.launch {
                val curPage = _uiState.value.page
                val candidateUrls = lastPendingDynUrls.ifEmpty {
                    val screen = curPage?.screen ?: _uiState.value.selectedScreen
                    val filter = curPage?.filter ?: _uiState.value.selectedFilter
                    val fallbackUrl = buildListUrl(screen, if (filter == ArmoryFilter.ALL) ArmoryFilter.ALL else filter)
                    val html = runCatching { httpClient.get(fallbackUrl) }.getOrNull()
                        ?.takeIf { it.isSuccess }?.body.orEmpty()
                    if (html.isNotBlank()) equipmentParser.extractDynJsUrls(html).distinct() else emptyList()
                }
                val dynMap = fetchDynEquipMapFromUrls(candidateUrls)
                val dyn = dynMap[row.equipId]
                val resolvedKey = dyn?.key?.takeIf { it.isNotBlank() }
                val resolvedInline = if (dyn != null && dyn.detailHtml.isNotBlank()) {
                    val q = if (dyn.qualityGrade > 0) EquipmentQuality.fromGrade(dyn.qualityGrade) else row.quality
                    equipmentParser.parseDetailFragment(
                        detailHtml = dyn.detailHtml,
                        equipId = row.equipId,
                        equipKey = resolvedKey,
                        name = dyn.title.ifBlank { row.name },
                        quality = q,
                    ).also {
                        sharedShopDetailCache[row.equipId] = it
                        detailCache.put(it)
                    }
                } else null

                if (resolvedInline == null && resolvedKey.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(isLoadingDetail = false, activeDetail = null, detailError = "no_key")
                    }
                    return@launch
                }
                // 回写已补齐的详情与 key 到列表状态，避免下次再缺失
                _uiState.update { cur ->
                    val updated = cur.page?.let { p ->
                        p.copy(
                            items = p.items.map { item ->
                                if (item.equipId == row.equipId) {
                                    item.copy(
                                        inlineDetail = resolvedInline ?: item.inlineDetail,
                                        equipKey = resolvedKey ?: item.equipKey,
                                    )
                                } else item
                            },
                        )
                    }
                    cur.copy(
                        page = updated ?: cur.page,
                        activeDetail = resolvedInline,
                        detailError = null,
                        isLoadingDetail = !resolvedKey.isNullOrBlank(),
                    )
                }
                if (!resolvedKey.isNullOrBlank()) {
                    val res = httpClient.get("$BASE_URL/equip/${row.equipId}/$resolvedKey")
                    if (!res.isSuccess) {
                        _uiState.update {
                            it.copy(
                                isLoadingDetail = false,
                                detailError = if (it.activeDetail == null) (res.errorMessage ?: "HTTP ${res.statusCode}") else null,
                            )
                        }
                        return@launch
                    }
                    val detail = equipmentParser.parseEquipDetailPage(res.body, row.equipId, resolvedKey)
                    sharedShopDetailCache[row.equipId] = detail
                    detailCache.put(detail)
                    _uiState.update {
                        it.copy(isLoadingDetail = false, activeDetail = detail, detailError = null)
                    }
                }
            }
            return
        }

        _uiState.update {
            it.copy(
                detailSheetOpen = true,
                activeDetail = cachedInline,
                detailError = null,
                isLoadingDetail = !initialKey.isNullOrBlank(),
            )
        }
        if (!initialKey.isNullOrBlank()) {
            viewModelScope.launch {
                val res = httpClient.get("$BASE_URL/equip/${row.equipId}/$initialKey")
                if (!res.isSuccess) {
                    _uiState.update {
                        it.copy(
                            isLoadingDetail = false,
                            detailError = if (it.activeDetail == null) (res.errorMessage ?: "HTTP ${res.statusCode}") else null,
                        )
                    }
                    return@launch
                }
                val detail = equipmentParser.parseEquipDetailPage(res.body, row.equipId, initialKey)
                sharedShopDetailCache[row.equipId] = detail
                detailCache.put(detail)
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
        val urls = withContext(Dispatchers.Default) { equipmentParser.extractDynJsUrls(html) }
        return fetchDynEquipMapFromUrls(urls)
    }

    private suspend fun fetchDynEquipMapFromUrls(urls: List<String>): Map<Long, DynEquipData> {
        if (urls.isEmpty()) return emptyMap()
        val responses = coroutineScope {
            urls.map { url ->
                async {
                    runCatching { httpClient.get(url) }.getOrNull()
                }
            }.awaitAll()
        }
        return withContext(Dispatchers.Default) {
            val merged = linkedMapOf<Long, DynEquipData>()
            responses.forEach { jsRes ->
                if (jsRes != null && jsRes.isSuccess && jsRes.body.isNotBlank()) {
                    merged.putAll(equipmentParser.parseDynEquipMap(jsRes.body))
                }
            }
            merged
        }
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
        /** 玩家装备库存（军械库）跨页面缓存有效期（10 分钟）；手动刷新或任何装备状态变更会立即失效。 */
        const val CACHE_WINDOW_MS = 10 * 60_000L
        /** 系统装备商店（PURCHASE）列表跨页面缓存有效期（15 分钟）；手动刷新或购买后仅刷新装备列表，复用已知装备属性与评分缓存。 */
        const val SHOP_CACHE_WINDOW_MS = 15 * 60_000L
        private const val MAX_SHOP_DETAIL_CACHE = 5000

        private val sharedArmoryPageCache = ConcurrentHashMap<Triple<Boolean, ArmoryScreenTab, ArmoryFilter>, CachedArmoryPage>()
        private val sharedShopPageCache = ConcurrentHashMap<Pair<Boolean, ArmoryFilter>, CachedArmoryPage>()
        private val sharedShopDetailCache = ConcurrentHashMap<Long, EquipmentDetail>()
        private val sharedRatingCache = ConcurrentHashMap<Long, EquipExcellenceRating>()

        fun parseShopQualityFilter(csv: String): Set<EquipmentQuality> {
            if (csv.isBlank()) return emptySet()
            return csv.split(",")
                .mapNotNull { token ->
                    val name = token.trim()
                    EquipmentQuality.entries.firstOrNull {
                        it != EquipmentQuality.UNKNOWN && it.name.equals(name, ignoreCase = true)
                    }
                }
                .toSet()
        }

        fun serializeShopQualityFilter(qualities: Set<EquipmentQuality>): String =
            qualities
                .filter { it != EquipmentQuality.UNKNOWN }
                .sortedByDescending { it.grade }
                .joinToString(",") { it.name }

        fun buildListUrl(screen: ArmoryScreenTab, filter: ArmoryFilter): String =
            buildString {
                append(ARMORY_BASE_URL)
                append("&screen=").append(screen.screenParam)
                // 「全部」不带 filter，服务器返回整个军械库（所有类别）
                if (filter.hasQueryParam) append("&filter=").append(filter.filterParam)
            }
    }
}
