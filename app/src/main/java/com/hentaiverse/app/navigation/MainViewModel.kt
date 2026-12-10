package com.hentaiverse.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.news.domain.EncounterEnterResult
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主导航宿主 ViewModel：向导航层暴露全局「是否在战斗中」状态，并处理通知直达遭遇战。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val battleStateManager: BattleStateManager,
    private val newsMonitorManager: NewsMonitorManager,
) : ViewModel() {

    val inBattle: StateFlow<Boolean> = battleStateManager.inBattle

    private var isEnteringEncounter = false

    fun refreshBattleState() {
        viewModelScope.launch { battleStateManager.refresh() }
    }

    fun markInBattle() = battleStateManager.markInBattle()

    fun markBattleEnded() = battleStateManager.markEnded()

    /** 点击遭遇战通知后直接进入缓存的遭遇战；若当前已在战斗中则静默忽略，保留缓存 key。 */
    fun enterCachedEncounterFromNotification(onFailed: () -> Unit) {
        if (isEnteringEncounter || battleStateManager.inBattle.value) return
        isEnteringEncounter = true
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
                        newsMonitorManager.clearCurrentEncounter()
                        onFailed()
                    }
                }
            } finally {
                isEnteringEncounter = false
            }
        }
    }
}
