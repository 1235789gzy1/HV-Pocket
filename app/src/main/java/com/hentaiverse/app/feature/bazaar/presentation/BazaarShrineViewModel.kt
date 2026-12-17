package com.hentaiverse.app.feature.bazaar.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.bazaar.data.BazaarShrinePage
import com.hentaiverse.app.feature.bazaar.data.BazaarSubPagesParser
import com.hentaiverse.app.feature.bazaar.data.ShrineHistoryRepository
import com.hentaiverse.app.feature.bazaar.data.ShrineHistoryState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ShrineJackpotTier {
    PEERLESS,
    LEGENDARY,
}

data class ShrineJackpotEvent(
    val tier: ShrineJackpotTier,
    val equipmentName: String?,
    val id: Long = System.nanoTime(),
)

data class ShrineRewardLog(
    val rawMessage: String,
    val equipmentName: String?,
    val quality: String? = null,
)

data class BazaarShrineUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val batchCurrent: Int = 0,
    val batchTotal: Int = 0,
    val batchItemName: String = "",
    val page: BazaarShrinePage = BazaarShrinePage(),
    val rewardLogs: List<ShrineRewardLog> = emptyList(),
    val latestJackpot: ShrineJackpotEvent? = null,
    val errorMessage: String? = null,
    val historyState: ShrineHistoryState = ShrineHistoryState(),
    val forceNewSessionNext: Boolean = false,
)

@HiltViewModel
class BazaarShrineViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val historyRepository: ShrineHistoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BazaarShrineUiState(isLoading = true))
    val uiState: StateFlow<BazaarShrineUiState> = _uiState.asStateFlow()

    private var donateJob: Job? = null

    init {
        viewModelScope.launch {
            historyRepository.historyState.collect { history ->
                _uiState.update { it.copy(historyState = history) }
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(SHRINE_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = parser.parseShrine(res.body)
                _uiState.update { it.copy(isLoading = false, page = parsed) }
            }
        }
    }

    fun donate(
        itemId: String,
        itemName: String,
        times: Int,
        rewardType: String,
        rewardSlot: String,
    ) {
        if (_uiState.value.isSubmitting || itemId.isBlank() || times <= 0) return
        val safeCount = times.coerceIn(1, MAX_BATCH_COUNT)
        val shouldStartNewSession = _uiState.value.forceNewSessionNext

        donateJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    batchCurrent = 0,
                    batchTotal = safeCount,
                    batchItemName = itemName,
                    errorMessage = null,
                )
            }
            var errorMsg: String? = null

            try {
                for (i in 1..safeCount) {
                    if (!isActive) break
                    _uiState.update { it.copy(batchCurrent = i) }

                    val res = httpClient.postForm(
                        SHRINE_URL,
                        mapOf(
                            "select_item" to itemId,
                            "select_reward_type" to rewardType,
                            "select_reward_slot" to rewardSlot,
                        ),
                    )
                    if (!res.isSuccess) {
                        errorMsg = res.errorMessage ?: "HTTP ${res.statusCode}"
                        break
                    }

                    val parsed = parser.parseShrine(res.body)
                    val msg = parsed.rewardMessage
                    val parsedReward = historyRepository.recordOffering(
                        itemName = itemName,
                        rawMessage = msg,
                        equipmentName = parsed.rewardEquipmentName,
                        forceNewSession = (i == 1 && shouldStartNewSession),
                    )

                    if (i == 1 && shouldStartNewSession) {
                        _uiState.update { it.copy(forceNewSessionNext = false) }
                    }

                    val newLog = if (!msg.isNullOrBlank()) {
                        ShrineRewardLog(
                            rawMessage = msg,
                            equipmentName = parsed.rewardEquipmentName,
                            quality = parsedReward.equipmentQuality,
                        )
                    } else {
                        null
                    }

                    val jackpotEvent = when (parsedReward.equipmentQuality) {
                        "Peerless" -> ShrineJackpotEvent(
                            tier = ShrineJackpotTier.PEERLESS,
                            equipmentName = parsedReward.equipmentName ?: parsed.rewardEquipmentName,
                        )
                        "Legendary" -> ShrineJackpotEvent(
                            tier = ShrineJackpotTier.LEGENDARY,
                            equipmentName = parsedReward.equipmentName ?: parsed.rewardEquipmentName,
                        )
                        else -> null
                    }

                    _uiState.update { cur ->
                        cur.copy(
                            page = parsed,
                            rewardLogs = if (newLog != null) (listOf(newLog) + cur.rewardLogs).take(30) else cur.rewardLogs,
                            latestJackpot = jackpotEvent ?: cur.latestJackpot,
                        )
                    }

                    if (parsedReward.isInventoryFullError) {
                        errorMsg = msg
                        break
                    }

                    val offeringEntry = parsed.offerings.firstOrNull { it.itemId == itemId }
                    val remaining = offeringEntry?.ownedQuantity ?: 0L
                    val required = offeringEntry?.requiredQuantity?.coerceAtLeast(1L) ?: 1L
                    if (remaining < required) break

                    if (i < safeCount && isActive) {
                        delay(BATCH_PACING_MS)
                    }
                }
            } finally {
                _uiState.update { cur ->
                    cur.copy(
                        isSubmitting = false,
                        batchCurrent = 0,
                        batchTotal = 0,
                        batchItemName = "",
                        errorMessage = errorMsg ?: cur.errorMessage,
                    )
                }
                donateJob = null
            }
        }
    }

    fun cancelBatch() {
        donateJob?.cancel()
    }

    fun startNewSession() {
        _uiState.update { it.copy(forceNewSessionNext = true) }
    }

    fun toggleFilter(enabled: Boolean) {
        viewModelScope.launch { historyRepository.toggleFilter(enabled) }
    }

    fun setItemHidden(name: String, hidden: Boolean) {
        viewModelScope.launch { historyRepository.setItemHidden(name, hidden) }
    }

    fun resetHiddenItemsToDefault() {
        viewModelScope.launch { historyRepository.resetHiddenItemsToDefault() }
    }

    fun resetHistory() {
        viewModelScope.launch { historyRepository.resetHistory() }
    }

    fun deleteSession(id: String) {
        viewModelScope.launch { historyRepository.deleteSession(id) }
    }

    fun clearRewards() {
        _uiState.update { it.copy(rewardLogs = emptyList(), errorMessage = null) }
    }

    companion object {
        const val SHRINE_URL = "https://hentaiverse.org/?s=Bazaar&ss=ss"
        const val MAX_BATCH_COUNT = 500
        const val BATCH_PACING_MS = 250L
    }
}
