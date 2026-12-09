package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.ArmoryEquipRow
import com.hentaiverse.app.feature.bazaar.data.ArmoryFilter
import com.hentaiverse.app.feature.bazaar.data.ArmoryListPage
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryModifyPage
import com.hentaiverse.app.feature.bazaar.data.ArmoryOrganizeAction
import com.hentaiverse.app.feature.bazaar.data.ArmoryParser
import com.hentaiverse.app.feature.bazaar.data.ArmoryScreenTab
import com.hentaiverse.app.feature.character.data.DynEquipData
import com.hentaiverse.app.feature.character.data.EquipmentDetail
import com.hentaiverse.app.feature.character.data.EquipmentDetailCache
import com.hentaiverse.app.feature.character.data.EquipmentParser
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

    fun ensureLoaded() {
        if (!hasLoadedOnce && !_uiState.value.isLoading) {
            hasLoadedOnce = true
            loadPage(_uiState.value.selectedScreen, _uiState.value.selectedFilter)
        }
    }

    fun selectScreen(screen: ArmoryScreenTab) {
        if (screen == _uiState.value.selectedScreen && _uiState.value.modifyPage == null) return
        val defaultFilter = if (screen == ArmoryScreenTab.MODIFY) ArmoryFilter.EQUIPPED else ArmoryFilter.NEW
        _uiState.update {
            it.copy(
                selectedScreen = screen,
                selectedFilter = defaultFilter,
                selectedIds = emptySet(),
                modifyPage = null,
                errorMessage = null,
            )
        }
        loadPage(screen, defaultFilter)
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
        loadPage(screen, filter)
    }

    fun refresh() {
        val cur = _uiState.value
        if (cur.modifyPage != null) {
            openModifyItem(cur.modifyPage.equipId)
        } else {
            loadPage(cur.selectedScreen, cur.selectedFilter)
        }
    }

    private fun loadPage(screen: ArmoryScreenTab, filter: ArmoryFilter) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val url = buildListUrl(screen, filter)
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}",
                    )
                }
                return@launch
            }
            val extraDyn = fetchDynEquipMap(res.body)
            val parsed = armoryParser.parseArmoryListPage(res.body, screen, filter, extraDyn)
            updatePriceCaches(parsed)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    selectedScreen = parsed.screen,
                    selectedFilter = parsed.filter,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    selectedIds = emptySet(),
                    statusMessage = parsed.message ?: it.statusMessage,
                )
            }
        }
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
        return armoryParser.estimateSalvageValue(
            row = row,
            filter = filter,
            isPurchasePrice = isPurchase,
            priceLookup = { itemPriceRepository.priceOf(it) },
        )
    }

    fun sellPriceOf(row: ArmoryEquipRow): Long? {
        return when (_uiState.value.selectedScreen) {
            ArmoryScreenTab.SELL -> row.credits
            else -> _uiState.value.sellPriceMap[row.equipId]
        }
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
    fun selectAllUnprotected() {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter { !it.isProtectedForBatch }.map { it.equipId }.toSet()
        _uiState.update { it.copy(selectedIds = ids) }
    }

    /** Select unprotected items where Sell value >= Salvage value (HV Utils `$armory.select.sell`). */
    fun selectBetterToSell() {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter { row ->
            !row.isProtectedForBatch &&
                (sellPriceOf(row) ?: 0L) >= estimatedSalvageValue(row)
        }.map { it.equipId }.toSet()
        _uiState.update { it.copy(selectedIds = ids) }
    }

    /** Select unprotected items where Salvage value > Sell value (HV Utils `$armory.select.salvage`). */
    fun selectBetterToSalvage() {
        val items = _uiState.value.page?.items.orEmpty()
        val ids = items.filter { row ->
            !row.isProtectedForBatch &&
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
    fun executeBatchAction(organizeAction: ArmoryOrganizeAction? = null) {
        val state = _uiState.value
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
            val extraDyn = fetchDynEquipMap(body)
            val parsed = armoryParser.parseArmoryListPage(body, page.screen, page.filter, extraDyn)
            updatePriceCaches(parsed)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoggedIn = parsed.isLoggedIn,
                    page = if (parsed.isLoggedIn) parsed else it.page,
                    selectedIds = emptySet(),
                    statusMessage = parsed.message ?: page.submitLabel.ifBlank { page.screen.screenParam },
                )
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
        _uiState.update { it.copy(modifyPage = null) }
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
     * Execute a form POST that supports repeated keys such as `eqids[]=1&eqids[]=2`.
     */
    private suspend fun postMultiValueForm(
        url: String,
        fields: List<Pair<String, String>>,
    ): Triple<Boolean, String, String?> = withContext(Dispatchers.IO) {
        try {
            val formBuilder = FormBody.Builder()
            fields.forEach { (k, v) -> formBuilder.add(k, v) }
            val request = Request.Builder().url(url).post(formBuilder.build()).build()
            val client = httpClient.getClient()
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Triple(true, bodyStr, null)
                } else {
                    Triple(false, bodyStr, "HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            Triple(false, "", e.localizedMessage ?: e.javaClass.simpleName)
        }
    }

    companion object {
        const val BASE_URL = "https://hentaiverse.org"
        const val ARMORY_BASE_URL = "https://hentaiverse.org/?s=Bazaar&ss=am"

        fun buildListUrl(screen: ArmoryScreenTab, filter: ArmoryFilter): String =
            "$ARMORY_BASE_URL&screen=${screen.screenParam}&filter=${filter.filterParam}"
    }
}
