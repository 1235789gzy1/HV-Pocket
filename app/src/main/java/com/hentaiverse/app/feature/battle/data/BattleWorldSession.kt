package com.hentaiverse.app.feature.battle.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 当前战斗所属世界的会话标记。
 *
 * 典型场景：在异世界爬塔/战斗时收到随机遭遇战通知 → 进入的是**主世界**战斗 → 打完再回异世界继续战斗。
 * 这期间所有战斗请求（页面拉取、动作提交、小马验证答案）都必须发往战斗实际所在的世界，
 * 不能跟着全局 isekaiMode 走，否则会拉到另一个世界的页面导致战斗界面直接失效。
 *
 * 生命周期：进入战斗时锁定（[enter]），结算/退出战斗时清除（[clear]）。
 */
@Singleton
class BattleWorldSession @Inject constructor() {

    private val _isekaiFlow = MutableStateFlow<Boolean?>(null)
    val isekaiFlow: StateFlow<Boolean?> = _isekaiFlow.asStateFlow()

    private val epochGen = AtomicLong(0L)
    private val _sessionEpoch = MutableStateFlow(0L)
    /** 每次跨世界切换战斗（例如异世界战斗中切入主世界遭遇战）时递增，驱动 BattleViewModel 重置并重新加载。 */
    val sessionEpoch: StateFlow<Long> = _sessionEpoch.asStateFlow()

    val isekai: Boolean?
        get() = _isekaiFlow.value

    fun enter(isekai: Boolean, forceSwitch: Boolean = false) {
        val prev = _isekaiFlow.value
        _isekaiFlow.value = isekai
        if (forceSwitch || (prev != null && prev != isekai)) {
            _sessionEpoch.value = epochGen.incrementAndGet()
        }
    }

    fun clear() {
        _isekaiFlow.value = null
    }

    /** 未锁定时沿用全局世界设置。 */
    fun resolve(defaultIsekai: Boolean): Boolean = _isekaiFlow.value ?: defaultIsekai
}
