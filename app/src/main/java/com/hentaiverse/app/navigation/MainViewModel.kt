package com.hentaiverse.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.feature.battle.data.PreBattleCheckRepository
import com.hentaiverse.app.feature.battle.data.PreBattleCheckState
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.news.domain.EncounterEnterResult
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主导航宿主 ViewModel：向导航层暴露全局「是否在战斗中」状态，并处理通知直达遭遇战（含战前检查）。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val battleStateManager: BattleStateManager,
    private val newsMonitorManager: NewsMonitorManager,
    private val preBattleCheckRepository: PreBattleCheckRepository,
) : ViewModel() {

    val inBattle: StateFlow<Boolean> = battleStateManager.inBattle
    val preBattleCheck: StateFlow<PreBattleCheckState> = preBattleCheckRepository.state

    private val _isEnteringEncounter = MutableStateFlow(false)
    val isEnteringEncounter: StateFlow<Boolean> = _isEnteringEncounter.asStateFlow()

    fun loadPreBattleCheck(force: Boolean = false) {
        viewModelScope.launch { preBattleCheckRepository.load(force) }
    }

    fun quickRepairEquipped() {
        viewModelScope.launch { preBattleCheckRepository.quickRepairEquipped() }
    }

    fun refreshBattleState() {
        viewModelScope.launch { battleStateManager.refresh() }
    }

    fun markInBattle() = battleStateManager.markInBattle()

    fun markBattleEnded() = battleStateManager.markEnded()

    /** 点击遭遇战通知确认后进入缓存的遭遇战；若当前已在战斗中则静默忽略，保留缓存 key。 */
    fun enterCachedEncounterFromNotification(onFailed: () -> Unit) {
        if (_isEnteringEncounter.value || battleStateManager.inBattle.value) return
        _isEnteringEncounter.value = true
        viewModelScope.launch {
            try {
                // 冷启动兜底：先向服务端确认是否已在其他战斗（如竞技场）中，避免误消费缓存 key
                battleStateManager.refresh()
                if (battleStateManager.inBattle.value) return@launch

                when (newsMonitorManager.tryEnterCachedEncounter()) {
                    is EncounterEnterResult.EnteredBattle -> {
                        newsMonitorManager.clearCurrentEncounter()
                        battleStateManager.markInBattle()
                    }
                    is EncounterEnterResult.MarkedInvalid -> {
                        // 失败时不删除也不拉黑缓存 key，保留在主页供退出当前战斗后重试或手动刷新
                        onFailed()
                    }
                }
            } finally {
                _isEnteringEncounter.value = false
            }
        }
    }
}
