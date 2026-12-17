package com.hentaiverse.app.core.data.preferences

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private val Context.uiLayoutDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_ui_layout")

/**
 * 全应用「自定义界面」持久化配置：
 * - 底栏一级菜单固定不动；
 * - 二级菜单（角色 / 市场 / 战斗子标签）与三级菜单（军械库 / 交易市场 / 莫古力邮局子标签）支持自由排序；
 * - 首页模块（顶部状态栏固定不动）支持自由排序与显示/隐藏开关；
 * - 首页战斗属性信息面板的折叠/展开状态跨重启持久化保存。
 */
@Serializable
data class UiLayoutConfig(
    val characterTabOrder: List<String> = DEFAULT_CHARACTER_TABS,
    val bazaarTabOrder: List<String> = DEFAULT_BAZAAR_TABS,
    val battleTabOrder: List<String> = DEFAULT_BATTLE_TABS,
    val armoryTabOrder: List<String> = DEFAULT_ARMORY_TABS,
    val marketTabOrder: List<String> = DEFAULT_MARKET_TABS,
    val mailTabOrder: List<String> = DEFAULT_MAIL_TABS,
    val homeModuleOrder: List<String> = DEFAULT_HOME_MODULES,
    val hiddenHomeModules: Set<String> = emptySet(),
    val expandedStatGroups: Set<String> = DEFAULT_EXPANDED_STAT_GROUPS,
    @kotlinx.serialization.Transient val isIsekaiLayout: Boolean = false,
) {
    fun normalizedCharacterTabs(): List<String> = normalizeOrder(characterTabOrder, DEFAULT_CHARACTER_TABS)
        .filterNot { isIsekaiLayout && it in ISEKAI_UNAVAILABLE_CHARACTER_TABS }
    fun normalizedBazaarTabs(): List<String> = normalizeOrder(bazaarTabOrder, DEFAULT_BAZAAR_TABS)
        .filterNot { isIsekaiLayout && it in ISEKAI_UNAVAILABLE_BAZAAR_TABS }
    fun normalizedBattleTabs(): List<String> = normalizeOrder(battleTabOrder, DEFAULT_BATTLE_TABS)
        .filterNot { !isIsekaiLayout && it in PERSISTENT_UNAVAILABLE_BATTLE_TABS }
    fun normalizedArmoryTabs(): List<String> = normalizeOrder(armoryTabOrder, DEFAULT_ARMORY_TABS)
    fun normalizedMarketTabs(): List<String> = normalizeOrder(marketTabOrder, DEFAULT_MARKET_TABS)
    fun normalizedMailTabs(): List<String> = normalizeOrder(mailTabOrder, DEFAULT_MAIL_TABS)
    fun normalizedHomeModules(): List<String> = normalizeOrder(homeModuleOrder, DEFAULT_HOME_MODULES)

    /** 运行时过滤不改变保存的排序，两个世界分别保留各自的配置。 */
    fun forWorld(isIsekai: Boolean): UiLayoutConfig = copy(
        isIsekaiLayout = isIsekai,
        hiddenHomeModules = if (isIsekai) {
            hiddenHomeModules + ISEKAI_UNAVAILABLE_HOME_MODULES
        } else {
            hiddenHomeModules
        },
    )

    fun availableCharacterTabs(isIsekai: Boolean): List<String> = normalizedCharacterTabs()
        .filterNot { isIsekai && it in ISEKAI_UNAVAILABLE_CHARACTER_TABS }

    fun availableBazaarTabs(isIsekai: Boolean): List<String> = normalizedBazaarTabs()
        .filterNot { isIsekai && it in ISEKAI_UNAVAILABLE_BAZAAR_TABS }

    fun availableHomeModules(isIsekai: Boolean): List<String> = normalizedHomeModules()
        .filterNot { isIsekai && it in ISEKAI_UNAVAILABLE_HOME_MODULES }

    companion object {
        // 二级菜单：角色
        const val CHAR_STATS = "stats"
        const val CHAR_EQUIPMENT = "equipment"
        const val CHAR_ABILITIES = "abilities"
        const val CHAR_TRAINING = "training"
        const val CHAR_INVENTORY = "inventory"
        const val CHAR_HATH_PERKS = "hath_perks"
        const val CHAR_SETTINGS = "settings"

        val DEFAULT_CHARACTER_TABS = listOf(
            CHAR_STATS, CHAR_EQUIPMENT, CHAR_ABILITIES, CHAR_TRAINING,
            CHAR_INVENTORY, CHAR_HATH_PERKS, CHAR_SETTINGS,
        )

        // 二级菜单：市场
        const val BAZAAR_MONSTER_LAB = "monster_lab"
        const val BAZAAR_ITEM_SHOP = "item_shop"
        const val BAZAAR_SHRINE = "shrine"
        const val BAZAAR_MARKET = "market"
        const val BAZAAR_ARMORY = "armory"
        const val BAZAAR_MAIL = "moogle_mail"
        const val BAZAAR_LOTTERY = "lottery"
        const val BAZAAR_EXCHANGE = "currency_exchange"

        val DEFAULT_BAZAAR_TABS = listOf(
            BAZAAR_MONSTER_LAB, BAZAAR_ITEM_SHOP, BAZAAR_SHRINE, BAZAAR_MARKET,
            BAZAAR_ARMORY, BAZAAR_MAIL, BAZAAR_LOTTERY, BAZAAR_EXCHANGE,
        )

        val ISEKAI_UNAVAILABLE_CHARACTER_TABS = setOf(CHAR_TRAINING, CHAR_HATH_PERKS)
        val ISEKAI_UNAVAILABLE_BAZAAR_TABS = setOf(BAZAAR_MONSTER_LAB, BAZAAR_LOTTERY, BAZAAR_EXCHANGE)

        /**
         * 异世界首页不应出现的模块：彩票（赛季服无彩票）与随机遭遇战/新闻面板
         * （Random Encounter 只存在于主世界，留在异世界首页只会显示主世界的状态）。
         */
        val ISEKAI_UNAVAILABLE_HOME_MODULES = setOf(HOME_LOTTERIES, HOME_NEWS_ENCOUNTER)

        // 二级菜单：战斗
        const val BATTLE_ARENA = "arena"
        const val BATTLE_TOWER = "tower"
        const val BATTLE_ROB = "rob"
        const val BATTLE_GRINDFEST = "grindfest"
        const val BATTLE_ITEM_WORLD = "item_world"

        val DEFAULT_BATTLE_TABS = listOf(
            BATTLE_ARENA, BATTLE_TOWER, BATTLE_ROB, BATTLE_GRINDFEST, BATTLE_ITEM_WORLD,
        )

        /** 仅异世界拥有的战斗模式，主世界自动隐藏。 */
        val PERSISTENT_UNAVAILABLE_BATTLE_TABS = setOf(BATTLE_TOWER)

        // 三级菜单：军械库
        val DEFAULT_ARMORY_TABS = listOf(
            "organize", "modify", "repair", "soulbind", "purchase", "sell", "salvage",
        )

        // 三级菜单：交易市场
        val DEFAULT_MARKET_TABS = listOf(
            "browse", "buy_orders", "sell_orders", "account_log", "trade_log",
        )

        // 三级菜单：莫古力邮局
        val DEFAULT_MAIL_TABS = listOf(
            "inbox", "write", "read", "sent",
        )

        // 首页可排序 & 可开关模块（顶部状态栏固定不在此列表）
        const val HOME_NEWS_ENCOUNTER = "news_encounter"
        const val HOME_CURRENCIES = "currencies"
        const val HOME_LOTTERIES = "home_lotteries"
        const val HOME_PERSONA = "persona"
        const val HOME_ATTRIBUTES = "attributes"
        const val HOME_PROFICIENCIES = "proficiencies"
        const val HOME_COMBAT_STATS = "combat_stats"

        val DEFAULT_HOME_MODULES = listOf(
            HOME_NEWS_ENCOUNTER,
            HOME_CURRENCIES,
            HOME_LOTTERIES,
            HOME_PERSONA,
            HOME_ATTRIBUTES,
            HOME_PROFICIENCIES,
            HOME_COMBAT_STATS,
        )

        val DEFAULT_EXPANDED_STAT_GROUPS = setOf(
            "vitals", "mainhand", "Vitals", "Mainhand Attack",
        )

        fun normalizeOrder(saved: List<String>, defaults: List<String>): List<String> {
            val allowed = defaults.toSet()
            val cleaned = saved.filter { it in allowed }.distinct()
            val missing = defaults.filterNot { it in cleaned }
            return cleaned + missing
        }
    }
}

val LocalUiLayoutConfig = compositionLocalOf { UiLayoutConfig() }
val LocalIsIsekai = compositionLocalOf { false }

@Singleton
class UiLayoutRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val keyConfig = stringPreferencesKey("ui_layout_config_json")
    private val keyIsekaiConfig = stringPreferencesKey("ui_layout_config_isekai_json")

    val config: Flow<UiLayoutConfig> = combine(
        context.uiLayoutDataStore.data.catch { e ->
            if (e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        },
        preferencesRepository.prefs.map { it.isekaiMode }.distinctUntilChanged(),
    ) { prefs, isIsekai ->
        decodeConfig(prefs[if (isIsekai) keyIsekaiConfig else keyConfig]).forWorld(isIsekai)
    }.distinctUntilChanged()

    private fun decodeConfig(raw: String?): UiLayoutConfig = if (raw.isNullOrBlank()) {
        UiLayoutConfig()
    } else {
        runCatching { json.decodeFromString<UiLayoutConfig>(raw) }
            .onFailure { Timber.w(it, "Failed to decode UiLayoutConfig; using defaults") }
            .getOrElse { UiLayoutConfig() }
    }

    suspend fun updateConfig(transform: (UiLayoutConfig) -> UiLayoutConfig) {
        val key = if (preferencesRepository.prefs.first().isekaiMode) keyIsekaiConfig else keyConfig
        context.uiLayoutDataStore.edit { prefs ->
            val updated = transform(decodeConfig(prefs[key]))
            prefs[key] = json.encodeToString(updated)
        }
    }

    suspend fun toggleHomeStatGroup(groupKey: String) {
        updateConfig { cur ->
            val next = if (groupKey in cur.expandedStatGroups) {
                cur.expandedStatGroups - groupKey
            } else {
                cur.expandedStatGroups + groupKey
            }
            cur.copy(expandedStatGroups = next)
        }
    }

    suspend fun resetAll() {
        val key = if (preferencesRepository.prefs.first().isekaiMode) keyIsekaiConfig else keyConfig
        context.uiLayoutDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    suspend fun exportRawConfigs(): Pair<UiLayoutConfig, UiLayoutConfig> {
        val raw = context.uiLayoutDataStore.data.first()
        return decodeConfig(raw[keyConfig]) to decodeConfig(raw[keyIsekaiConfig])
    }

    suspend fun restoreRawConfigs(persistent: UiLayoutConfig?, isekai: UiLayoutConfig?) {
        context.uiLayoutDataStore.edit { prefs ->
            if (persistent != null) prefs[keyConfig] = json.encodeToString(persistent)
            if (isekai != null) prefs[keyIsekaiConfig] = json.encodeToString(isekai)
        }
    }
}
