package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.battle.data.BattleEntryAction
import com.hentaiverse.app.feature.battle.data.BattleLobbyParser
import com.hentaiverse.app.feature.battle.data.BattleParser
import com.hentaiverse.app.feature.battle.data.BattleWorldSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BattleEntryResult {
    data object EnteredBattle : BattleEntryResult
    data class Failed(
        val serverMessage: String? = null,
        val statusCode: Int = -1,
    ) : BattleEntryResult
}

/**
 * 全局战斗状态管理器。
 *
 * 核心规则：进入战斗后，网页端无法访问任何战斗之外的内容，必须等待战斗结束。
 * 因此 APP 在 [inBattle] 为 true 时必须强制停留在战斗页面，其余页面一律不可访问。
 *
 * 状态由 [refresh]（抓取 hentaiverse.org 判定是否战斗界面）驱动，
 * 也可由 ViewModel 通过 [markInBattle] / [markEnded] 直接标记。
 */
@Singleton
class BattleStateManager @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BattleParser,
    private val battleWorldSession: BattleWorldSession,
) {
    private val _inBattle = MutableStateFlow(false)
    val inBattle: StateFlow<Boolean> = _inBattle.asStateFlow()

    private val _forceOpenBattleToken = MutableStateFlow(0L)
    val forceOpenBattleToken: StateFlow<Long> = _forceOpenBattleToken.asStateFlow()

    /** 显式请求导航层立即切入战斗页（即使当前位于设置等战斗期可停留页面）。 */
    fun requestOpenBattle() {
        _forceOpenBattleToken.value += 1L
    }

    /** 记录进入战斗前的页面路由（如竞技场/塔楼/浴血擂台/压榨界/道具界），战斗结束后自动返回原处。 */
    @Volatile
    private var returnRoute: String? = null

    /** 当前进行中战斗的战局类型（入场 URL/路由 或 战斗日志自动识别）。 */
    @Volatile
    private var currentBattleType: BattleType = BattleType.UNKNOWN

    fun currentBattleType(): BattleType = currentBattleType

    fun setBattleType(type: BattleType) {
        if (type != BattleType.UNKNOWN) currentBattleType = type
    }

    fun recordReturnRoute(route: String?) {
        val candidate = route?.takeIf { it.isNotBlank() } ?: return
        if (candidate in IGNORED_RETURN_ROUTES || candidate.startsWith("settings/")) return
        returnRoute = candidate
    }

    fun consumeReturnRoute(): String? {
        val r = returnRoute
        returnRoute = null
        return r
    }

    /**
     * 抓取首页并判定当前是否为战斗界面。
     * 未登录、网络失败、非战斗页面均视为「不在战斗中」。
     */
    suspend fun refresh(): Boolean {
        val lockedWorld = battleWorldSession.isekai
        val res = if (lockedWorld != null) {
            httpClient.getInWorld(BATTLE_URL, lockedWorld)
        } else {
            httpClient.get(BATTLE_URL)
        }
        val parsed = if (res.isSuccess) parser.parse(res.body, res.finalUrl) else null
        val inBattle = parsed?.isInBattle == true
        if (parsed != null && parsed.isInBattle) {
            battleWorldSession.enter(parsed.isIsekaiWorld)
        } else if (res.isSuccess) {
            battleWorldSession.clear()
        }
        _inBattle.value = inBattle
        return inBattle
    }

    fun markInBattle() {
        _inBattle.value = true
    }

    fun markEnded() {
        _inBattle.value = false
        currentBattleType = BattleType.UNKNOWN
    }

    /** 仅检测主世界是否已处于战斗中（不改写当前异世界战斗会话锁）。 */
    suspend fun isInPersistentBattle(): Boolean {
        val res = httpClient.getPersistent(BATTLE_URL)
        return res.isSuccess && parser.parse(res.body, res.finalUrl).isInBattle
    }

    /**
     * 提交战斗大厅入场请求（竞技场 / 浴血擂台 / 压榨界 / 道具界），并检查是否成功进入战斗。
     */
    suspend fun enterLobbyBattle(action: BattleEntryAction): BattleEntryResult {
        try {
            val res = if (action.isPost) {
                httpClient.postForm(action.actionUrl, action.params)
            } else {
                httpClient.get(action.actionUrl)
            }
            if (!res.isSuccess) {
                return BattleEntryResult.Failed(statusCode = res.statusCode)
            }
            val parsed = parser.parse(res.body, res.finalUrl)
            if (parsed.isInBattle) {
                battleWorldSession.enter(parsed.isIsekaiWorld)
                BattleType.fromUrl(action.actionUrl)?.let { currentBattleType = it }
                    ?: BattleType.fromRoute(returnRoute)?.let { currentBattleType = it }
                _inBattle.value = true
                return BattleEntryResult.EnteredBattle
            }
            // 二次确认是否已在服务端进入战斗
            if (refresh()) {
                BattleType.fromUrl(action.actionUrl)?.let { currentBattleType = it }
                    ?: BattleType.fromRoute(returnRoute)?.let { currentBattleType = it }
                return BattleEntryResult.EnteredBattle
            }
            val serverErr = BattleLobbyParser.extractErrorMessage(Jsoup.parse(res.body, res.finalUrl))
            return BattleEntryResult.Failed(serverMessage = serverErr, statusCode = res.statusCode)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return BattleEntryResult.Failed()
        }
    }

    companion object {
        const val BATTLE_URL = "https://hentaiverse.org/"
        private val IGNORED_RETURN_ROUTES = setOf(
            "battle",
            "start",
            "onboarding",
            "auth_graph",
            "auth/login",
            "auth/proxy",
            "battle/debug_test",
            "battle/debug_riddle_test",
        )
    }
}
