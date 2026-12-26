package com.hv.pocket.feature.bazaar.data

import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.feature.character.data.HomeCacheStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 彩票页面的「按需自动刷新」协调器。
 *
 * 设计目标（避免频繁请求）：
 * - 页面只读本地缓存，秒开；
 * - 只有跨过开奖边界（武器 UTC 00:00 / 防具 UTC 12:00）、冷启动、或用户手动刷新时才真正请求；
 * - 保活服务的 5 分钟 tick 会调用 [refreshIfDue]，因此即使 App 长时间挂在后台，
 *   新一天的彩票也会自动就位，不需要重建主页 ViewModel。
 */
@Singleton
class LotteryAutoRefresher @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val homeCacheStore: HomeCacheStore,
    private val preferencesRepository: AppPreferencesRepository,
    private val betTracker: LotteryBetTracker,
) {
    private val mutex = Mutex()

    /** 缓存版本号：每次真正写入新数据后 +1，主页据此重新读取缓存。 */
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    @Volatile
    private var lastAttemptAtMillis: Long = 0L

    /**
     * 到期才刷新（开奖边界已过 / 无缓存）。返回是否真的发起了请求。
     * 异世界（赛季服）没有彩票，直接跳过。
     */
    suspend fun refreshIfDue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isIsekai()) return false
        // 防止保活 tick 与界面刷新同时打爆服务器
        if (nowMillis - lastAttemptAtMillis < MIN_ATTEMPT_INTERVAL_MS) return false
        val needWeapon = HomeCacheStore.shouldRefreshLottery(
            lastFetchedMillis = homeCacheStore.loadLottery(false, isWeapon = true)?.fetchedAtMillis ?: 0L,
            nowMillis = nowMillis,
            isWeapon = true,
        )
        val needArmor = HomeCacheStore.shouldRefreshLottery(
            lastFetchedMillis = homeCacheStore.loadLottery(false, isWeapon = false)?.fetchedAtMillis ?: 0L,
            nowMillis = nowMillis,
            isWeapon = false,
        )
        if (!needWeapon && !needArmor) return false
        return refresh(needWeapon = needWeapon, needArmor = needArmor, nowMillis = nowMillis)
    }

    /** 强制刷新（用户点刷新）。 */
    suspend fun refreshNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        refresh(needWeapon = true, needArmor = true, nowMillis = nowMillis)

    private suspend fun refresh(needWeapon: Boolean, needArmor: Boolean, nowMillis: Long): Boolean =
        mutex.withLock {
            lastAttemptAtMillis = nowMillis
            try {
                val (weaponPage, armorPage) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val weaponDeferred = if (needWeapon) async { httpClient.getPersistent(WEAPON_LOTTERY_URL) } else null
                        val armorDeferred = if (needArmor) async { httpClient.getPersistent(ARMOR_LOTTERY_URL) } else null
                        val wRes = weaponDeferred?.await()
                        val aRes = armorDeferred?.await()
                        val w = wRes?.takeIf { it.isSuccess }
                            ?.let { parser.parseLottery(it.body, isWeapon = true) }
                            ?.takeIf { it.isLoggedIn }
                        val a = aRes?.takeIf { it.isSuccess }
                            ?.let { parser.parseLottery(it.body, isWeapon = false) }
                            ?.takeIf { it.isLoggedIn }
                        w to a
                    }
                }
                val fetchedAt = System.currentTimeMillis()
                if (weaponPage != null) {
                    homeCacheStore.saveLottery(false, isWeapon = true, page = weaponPage, fetchedAtMillis = fetchedAt)
                    betTracker.recordBetIfHolding(weaponPage, fetchedAt)
                }
                if (armorPage != null) {
                    homeCacheStore.saveLottery(false, isWeapon = false, page = armorPage, fetchedAtMillis = fetchedAt)
                    betTracker.recordBetIfHolding(armorPage, fetchedAt)
                }
                if (weaponPage != null || armorPage != null) {
                    _revision.value += 1
                    true
                } else {
                    Timber.w("Lottery refresh produced no usable page (session expired or layout changed)")
                    false
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Lottery refresh failed")
                false
            }
        }

    private suspend fun isIsekai(): Boolean =
        runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)

    companion object {
        const val WEAPON_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=lt"
        const val ARMOR_LOTTERY_URL = "https://hentaiverse.org/?s=Bazaar&ss=la"

        /** 两次尝试的最小间隔，避免保活 tick 与界面同时触发。 */
        private const val MIN_ATTEMPT_INTERVAL_MS = 60_000L
    }
}
