package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.character.data.BattleSlotEntry
import com.hentaiverse.app.feature.character.data.CharacterInventoryPage
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.InventoryCategory
import com.hentaiverse.app.feature.character.data.InventoryItemEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PricedInventoryItem(
    val entry: InventoryItemEntry,
    val unitPrice: Double?,
    val totalValue: Double,
)

data class CharacterInventoryUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val isLoggedIn: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val items: List<PricedInventoryItem> = emptyList(),
    val battleSlots: List<BattleSlotEntry> = emptyList(),
    val totalInventoryValue: Double = 0.0,
    val pricedItemCount: Int = 0,
    val searchQuery: String = "",
    val selectedCategory: InventoryCategory? = null,
)

@HiltViewModel
class CharacterInventoryViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val itemPriceRepository: ItemPriceRepository,
    private val equippedBattleItemsCache: EquippedBattleItemsCache,
) : ViewModel() {

    private val pageFlow = MutableStateFlow(CharacterInventoryPage())
    private val loadingFlow = MutableStateFlow(false)
    private val submittingFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val statusFlow = MutableStateFlow<String?>(null)
    private val searchFlow = MutableStateFlow("")
    private val categoryFlow = MutableStateFlow<InventoryCategory?>(null)

    val uiState: StateFlow<CharacterInventoryUiState> = combine(
        pageFlow,
        itemPriceRepository.snapshot,
        loadingFlow,
        submittingFlow,
        errorFlow,
        statusFlow,
        searchFlow,
        categoryFlow,
    ) { values ->
        val page = values[0] as CharacterInventoryPage
        @Suppress("UNCHECKED_CAST")
        val prices = (values[1] as com.hentaiverse.app.core.hv.ItemPriceSnapshot).prices
        val isLoading = values[2] as Boolean
        val isSubmitting = values[3] as Boolean
        val error = values[4] as String?
        val status = values[5] as String?
        val query = values[6] as String
        val category = values[7] as InventoryCategory?

        var totalVal = 0.0
        var pricedCount = 0
        val pricedItems = page.items.map { item ->
            val unit = prices[item.name]?.takeIf { it > 0.0 }
            val rowVal = if (unit != null) unit * item.quantity else 0.0
            if (unit != null) {
                totalVal += rowVal
                pricedCount++
            }
            PricedInventoryItem(entry = item, unitPrice = unit, totalValue = rowVal)
        }

        CharacterInventoryUiState(
            isLoading = isLoading,
            isSubmitting = isSubmitting,
            isLoggedIn = page.isLoggedIn,
            errorMessage = error,
            statusMessage = status,
            items = pricedItems,
            battleSlots = page.battleSlots,
            totalInventoryValue = totalVal,
            pricedItemCount = pricedCount,
            searchQuery = query,
            selectedCategory = category,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CharacterInventoryUiState(isLoading = true),
    )

    init {
        refresh()
    }

    fun refresh() {
        if (loadingFlow.value) return
        viewModelScope.launch {
            loadingFlow.value = true
            errorFlow.value = null
            try {
                val res = httpClient.get(INVENTORY_URL)
                if (!res.isSuccess) {
                    errorFlow.value = res.errorMessage ?: "HTTP ${res.statusCode}"
                } else {
                    val parsed = parser.parseInventory(res.body)
                    pageFlow.value = parsed
                    if (parsed.isLoggedIn) equippedBattleItemsCache.updateFromInventorySlots(parsed.battleSlots)
                }
            } finally {
                loadingFlow.value = false
            }
        }
    }

    /**
     * Equip an item into a battle slot (or pass slotId = 0 to auto-equip into first available slot,
     * matching HV's ItemSelector.commit_slot(0) behavior).
     */
    fun equipItem(slotId: Int, itemId: String) {
        if (submittingFlow.value || itemId.isBlank()) return
        submitSlotSelection(slotId = slotId, itemId = itemId)
    }

    /** Unequip / clear a battle slot by posting slot=<slotId>&item=0. */
    fun unequipSlot(slotId: Int) {
        if (submittingFlow.value || slotId <= 0) return
        submitSlotSelection(slotId = slotId, itemId = "0")
    }

    private fun submitSlotSelection(slotId: Int, itemId: String) {
        viewModelScope.launch {
            submittingFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            try {
                val res = httpClient.postForm(
                    url = INVENTORY_URL,
                    formParams = mapOf(
                        "slot" to slotId.toString(),
                        "item" to itemId,
                    ),
                )
                if (!res.isSuccess) {
                    errorFlow.value = res.errorMessage ?: "HTTP ${res.statusCode}"
                } else {
                    val parsed = parser.parseInventory(res.body)
                    pageFlow.value = parsed
                    statusFlow.value = parsed.serverMessage
                }
            } finally {
                submittingFlow.value = false
            }
        }
    }

    fun clearStatusMessage() {
        statusFlow.value = null
    }

    fun setSearchQuery(query: String) {
        searchFlow.value = query
    }

    fun setSelectedCategory(category: InventoryCategory?) {
        categoryFlow.value = category
    }

    companion object {
        const val INVENTORY_URL = "https://hentaiverse.org/?s=Character&ss=it"
    }
}
