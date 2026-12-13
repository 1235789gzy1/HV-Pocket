package com.hentaiverse.app.feature.battle.data

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 当前战斗所属世界的会话标记。
 *
 * 典型场景：在异世界爬塔时收到随机遭遇战通知 → 进入的是**主世界**战斗 → 打完再回异世界继续爬塔。
 * 这期间所有战斗请求（页面拉取、动作提交、小马验证答案）都必须发往战斗实际所在的世界，
 * 不能跟着全局 isekaiMode 走，否则会拉到另一个世界的页面导致战斗界面直接失效。
 *
 * 生命周期：进入战斗时锁定（[enter]），结算/退出战斗时清除（[clear]）。
 */
@Singleton
class BattleWorldSession @Inject constructor() {

    @Volatile
    var isekai: Boolean? = null
        private set

    fun enter(isekai: Boolean) {
        this.isekai = isekai
    }

    fun clear() {
        isekai = null
    }

    /** 未锁定时沿用全局世界设置。 */
    fun resolve(defaultIsekai: Boolean): Boolean = isekai ?: defaultIsekai
}
