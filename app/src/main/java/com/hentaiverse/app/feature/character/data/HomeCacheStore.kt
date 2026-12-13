package com.hentaiverse.app.feature.character.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hentaiverse.app.feature.bazaar.data.BazaarLotteryPage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private val Context.homeCacheDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_home_cache")

@Serializable
data class CachedHomeOverview(
    val page: CharacterOverviewPage? = null,
    val currencies: CurrencyBalances = CurrencyBalances(),
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class CachedLotteryEntry(
    val page: BazaarLotteryPage,
    val fetchedAtMillis: Long,
)

/**
 * 主页冷启动数据与彩票本地持久化缓存（按主世界/异世界隔离）：
 * - 冷启动先秒开展示上次缓存的角色属性、货币余额与当期彩票，再于后台拉取最新数据覆盖；
 * - 武器彩票每日 UTC 00:00 开奖、防具彩票每日 UTC 12:00 开奖：记录上次刷新时间，未跨过开奖时间点时不主动重复请求。
 */
@Singleton
class HomeCacheStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun loadOverview(isIsekai: Boolean): CachedHomeOverview? {
        val key = if (isIsekai) KEY_OVERVIEW_ISEKAI else KEY_OVERVIEW_PERSISTENT
        val raw = runCatching { context.homeCacheDataStore.data.first()[key] }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<CachedHomeOverview>(raw) }
            .onFailure { Timber.w(it, "Failed to decode cached home overview") }
            .getOrNull()
    }

    suspend fun saveOverview(
        isIsekai: Boolean,
        page: CharacterOverviewPage?,
        currencies: CurrencyBalances,
    ) {
        val key = if (isIsekai) KEY_OVERVIEW_ISEKAI else KEY_OVERVIEW_PERSISTENT
        val payload = CachedHomeOverview(
            page = page,
            currencies = currencies,
            updatedAtMillis = System.currentTimeMillis(),
        )
        runCatching {
            val encoded = json.encodeToString(payload)
            context.homeCacheDataStore.edit { it[key] = encoded }
        }.onFailure { Timber.w(it, "Failed to save cached home overview") }
    }

    suspend fun loadLottery(isIsekai: Boolean, isWeapon: Boolean): CachedLotteryEntry? {
        val key = lotteryKey(isIsekai, isWeapon)
        val raw = runCatching { context.homeCacheDataStore.data.first()[key] }.getOrNull() ?: return null
        return runCatching { json.decodeFromString<CachedLotteryEntry>(raw) }
            .onFailure { Timber.w(it, "Failed to decode cached lottery") }
            .getOrNull()
    }

    suspend fun saveLottery(
        isIsekai: Boolean,
        isWeapon: Boolean,
        page: BazaarLotteryPage,
        fetchedAtMillis: Long = System.currentTimeMillis(),
    ) {
        val key = lotteryKey(isIsekai, isWeapon)
        val payload = CachedLotteryEntry(page = page, fetchedAtMillis = fetchedAtMillis)
        runCatching {
            val encoded = json.encodeToString(payload)
            context.homeCacheDataStore.edit { it[key] = encoded }
        }.onFailure { Timber.w(it, "Failed to save cached lottery") }
    }

    private fun lotteryKey(isIsekai: Boolean, isWeapon: Boolean): Preferences.Key<String> = when {
        isIsekai && isWeapon -> KEY_WEAPON_LOTTERY_ISEKAI
        isIsekai && !isWeapon -> KEY_ARMOR_LOTTERY_ISEKAI
        !isIsekai && isWeapon -> KEY_WEAPON_LOTTERY_PERSISTENT
        else -> KEY_ARMOR_LOTTERY_PERSISTENT
    }

    /**
     * 清空指定世界的缓存快照。
     * 用于异世界赛季重置：旧赛季的角色属性/货币/彩票快照必须丢弃，否则会被当作当前赛季数据展示。
     */
    suspend fun clear(isIsekai: Boolean) {
        runCatching {
            context.homeCacheDataStore.edit { prefs ->
                if (isIsekai) {
                    prefs.remove(KEY_OVERVIEW_ISEKAI)
                    prefs.remove(KEY_WEAPON_LOTTERY_ISEKAI)
                    prefs.remove(KEY_ARMOR_LOTTERY_ISEKAI)
                } else {
                    prefs.remove(KEY_OVERVIEW_PERSISTENT)
                    prefs.remove(KEY_WEAPON_LOTTERY_PERSISTENT)
                    prefs.remove(KEY_ARMOR_LOTTERY_PERSISTENT)
                }
            }
        }.onFailure { Timber.w(it, "Failed to clear home cache") }
    }

    companion object {
        private const val DAY_MS = 24L * 60L * 60L * 1000L
        private const val HALF_DAY_MS = 12L * 60L * 60L * 1000L

        private val KEY_OVERVIEW_PERSISTENT = stringPreferencesKey("overview_persistent_json")
        private val KEY_OVERVIEW_ISEKAI = stringPreferencesKey("overview_isekai_json")
        private val KEY_WEAPON_LOTTERY_PERSISTENT = stringPreferencesKey("lottery_weapon_persistent_json")
        private val KEY_WEAPON_LOTTERY_ISEKAI = stringPreferencesKey("lottery_weapon_isekai_json")
        private val KEY_ARMOR_LOTTERY_PERSISTENT = stringPreferencesKey("lottery_armor_persistent_json")
        private val KEY_ARMOR_LOTTERY_ISEKAI = stringPreferencesKey("lottery_armor_isekai_json")

        /**
         * 计算最近一次开奖的 UTC 时间戳：
         * - 武器彩票：每日 UTC 00:00 开奖
         * - 防具彩票：每日 UTC 12:00 开奖
         */
        fun lastDrawBoundaryUtcMillis(nowMillis: Long, isWeapon: Boolean): Long {
            val utcDayStart = (nowMillis / DAY_MS) * DAY_MS
            if (isWeapon) return utcDayStart
            val todayNoon = utcDayStart + HALF_DAY_MS
            return if (nowMillis >= todayNoon) todayNoon else (todayNoon - DAY_MS)
        }

        /**
         * 判断是否需要主动请求刷新彩票：
         * - 从未缓存过，或上次刷新时间早于最近一次开奖时间点时返回 true；
         * - 本期尚未开奖且已有本期缓存时返回 false，避免无意义的网络请求。
         */
        fun shouldRefreshLottery(
            lastFetchedMillis: Long,
            nowMillis: Long,
            isWeapon: Boolean,
        ): Boolean {
            if (lastFetchedMillis <= 0L) return true
            return lastFetchedMillis < lastDrawBoundaryUtcMillis(nowMillis, isWeapon)
        }
    }
}
