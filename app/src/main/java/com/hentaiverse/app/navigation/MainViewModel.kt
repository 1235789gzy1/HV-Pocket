package com.hentaiverse.app.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主导航宿主 ViewModel：向导航层暴露全局「是否在战斗中」状态。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val battleStateManager: BattleStateManager,
) : ViewModel() {

    val inBattle: StateFlow<Boolean> = battleStateManager.inBattle

    fun refreshBattleState() {
        viewModelScope.launch { battleStateManager.refresh() }
    }

    fun markInBattle() = battleStateManager.markInBattle()

    fun markBattleEnded() = battleStateManager.markEnded()
}
