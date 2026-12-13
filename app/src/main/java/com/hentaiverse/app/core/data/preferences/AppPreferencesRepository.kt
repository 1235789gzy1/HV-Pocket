package com.hentaiverse.app.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_app_prefs")

/**
 * Keys for all persistent app preferences.
 */
object PrefKeys {
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

    // ── Language ──────────────────────────────────────────────────────────────
    /** "zh" (default) or "en" */
    val LANGUAGE = stringPreferencesKey("language")

    // ── Theme ─────────────────────────────────────────────────────────────────
    /** "system" | "light" | "dark" */
    val THEME_MODE = stringPreferencesKey("theme_mode")
    /** true = use Material You dynamic color (Android 12+) */
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    /** "material" — reserved for future styles */
    val THEME_STYLE = stringPreferencesKey("theme_style")
    /** true = hide Android system status & navigation bars (immersive fullscreen) */
    val FULLSCREEN_MODE = booleanPreferencesKey("fullscreen_mode")

    // ── Battle & Display ──────────────────────────────────────────────────────
    /** "icon" | "text" | "both" — 敌人/玩家 buff 显示方式（默认 icon） */
    val BATTLE_BUFF_DISPLAY = stringPreferencesKey("battle_buff_display")
    /** 0f..1f — 战斗日志抽屉高度比例（0=收起，1=全展开，默认 0.44f） */
    val BATTLE_LOG_HEIGHT_FRACTION = floatPreferencesKey("battle_log_height_fraction")
    val BATTLE_SHOW_HIT_EFFECTS = booleanPreferencesKey("battle_show_hit_effects")
    val BATTLE_SHOW_STATUS_BAR = booleanPreferencesKey("battle_show_status_bar")
    val BATTLE_SHOW_ENEMY_LIST = booleanPreferencesKey("battle_show_enemy_list")
    val BATTLE_SHOW_QUICK_BAR = booleanPreferencesKey("battle_show_quick_bar")
    val BATTLE_SHOW_ACTION_BAR = booleanPreferencesKey("battle_show_action_bar")
    val BATTLE_SHOW_LOG_DRAWER = booleanPreferencesKey("battle_show_log_drawer")
    val BATTLE_SHOW_CUSTOM_BAR = booleanPreferencesKey("battle_show_custom_bar")
    /** 逗号分隔的 BattleModuleSlot.key 顺序 */
    val BATTLE_LAYOUT_ORDER = stringPreferencesKey("battle_layout_order")
    /** "name" | "effect" | "both" — 装备前/后缀展示方式（默认 both: 名称(效果)） */
    val EQUIP_AFFIX_DISPLAY = stringPreferencesKey("equip_affix_display")
    /** 最近一次同步的主手与副手装备英文原名与分类提示，供战斗规则引擎跨重启持久化读取 */
    val LAST_MAIN_HAND_NAME = stringPreferencesKey("last_main_hand_name")
    val LAST_MAIN_HAND_CATEGORY = stringPreferencesKey("last_main_hand_category")
    val LAST_OFF_HAND_NAME = stringPreferencesKey("last_off_hand_name")
    val LAST_OFF_HAND_CATEGORY = stringPreferencesKey("last_off_hand_category")

    // 异世界（赛季服）独立装备快照：两个世界的角色完全隔离，装备不能共用。
    val LAST_MAIN_HAND_NAME_ISEKAI = stringPreferencesKey("last_main_hand_name_isekai")
    val LAST_MAIN_HAND_CATEGORY_ISEKAI = stringPreferencesKey("last_main_hand_category_isekai")
    val LAST_OFF_HAND_NAME_ISEKAI = stringPreferencesKey("last_off_hand_name_isekai")
    val LAST_OFF_HAND_CATEGORY_ISEKAI = stringPreferencesKey("last_off_hand_category_isekai")

    // ── Background Keep-Alive ────────────────────────────────────────────────
    val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")

    // ── World (Persistent vs Isekai) ─────────────────────────────────────────
    val ISEKAI_MODE = booleanPreferencesKey("isekai_mode")
    val LAST_ISEKAI_SEASON_TEXT = stringPreferencesKey("last_isekai_season_text")

    // ── Custom HV Endpoint ───────────────────────────────────────────────────
    val HV_BASE_URL = stringPreferencesKey("hv_base_url")

    // ── Proxy ─────────────────────────────────────────────────────────────────
    val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
    /** "http" | "socks5" */
    val PROXY_TYPE    = stringPreferencesKey("proxy_type")
    val PROXY_HOST    = stringPreferencesKey("proxy_host")
    val PROXY_PORT    = intPreferencesKey("proxy_port")
    val PROXY_USER    = stringPreferencesKey("proxy_username")
    val PROXY_PASS    = stringPreferencesKey("proxy_password")
}

/** 战斗界面可自由排序的五大模块槽位。 */
enum class BattleModuleSlot(val key: String) {
    STATUS_BAR("status_bar"),
    ENEMY_LIST("enemy_list"),
    CUSTOM_BAR("custom_bar"),
    QUICK_BAR("quick_bar"),
    ACTION_BAR("action_bar"),
    ;

    companion object {
        val DEFAULT_ORDER: List<BattleModuleSlot> = listOf(
            STATUS_BAR, ENEMY_LIST, CUSTOM_BAR, QUICK_BAR, ACTION_BAR,
        )

        fun parseOrder(raw: String?): List<BattleModuleSlot> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.key == token.trim() } }
                .distinct()
            val missing = DEFAULT_ORDER.filter { it !in parsed }
            return parsed + missing
        }

        fun serializeOrder(order: List<BattleModuleSlot>): String =
            order.distinct().joinToString(",") { it.key }
    }
}

/** Typed snapshot of all app preferences. */
data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val language: String    = "zh",
    val themeMode: String   = "system",
    val dynamicColor: Boolean = true,
    val themeStyle: String  = "material",
    val fullscreenMode: Boolean = false,
    val battleBuffDisplay: String = "icon",
    val battleLogHeightFraction: Float = 0.44f,
    val battleShowHitEffects: Boolean = true,
    val battleShowStatusBar: Boolean = true,
    val battleShowEnemyList: Boolean = true,
    val battleShowQuickBar: Boolean = true,
    val battleShowActionBar: Boolean = true,
    val battleShowLogDrawer: Boolean = true,
    val battleShowCustomBar: Boolean = false,
    val battleLayoutOrder: List<BattleModuleSlot> = BattleModuleSlot.DEFAULT_ORDER,
    val equipAffixDisplay: String = "both",
    val lastMainHandName: String = "",
    val lastMainHandCategory: String = "",
    val lastOffHandName: String = "",
    val lastOffHandCategory: String = "",
    /**
     * 异世界（赛季服）的主手/副手快照。异世界与主世界角色完全隔离，装备互不相同，
     * 必须分开保存，否则战斗规则里的「主手前缀/类型」条件会读到另一个世界的武器。
     */
    val lastMainHandNameIsekai: String = "",
    val lastMainHandCategoryIsekai: String = "",
    val lastOffHandNameIsekai: String = "",
    val lastOffHandCategoryIsekai: String = "",
    val keepAliveEnabled: Boolean = false,
    val isekaiMode: Boolean = false,
    /** 上次见到的异世界赛季文本（如 "2026 Season 2"），用于识别赛季重置并清理旧赛季缓存。 */
    val lastIsekaiSeasonText: String = "",
    val hvBaseUrl: String = DEFAULT_HV_BASE_URL,
    val proxyEnabled: Boolean = false,
    val proxyType: String   = "http",
    val proxyHost: String   = "",
    val proxyPort: Int      = 7890,
    val proxyUser: String   = "",
    val proxyPass: String   = "",
) {
    companion object {
        const val DEFAULT_HV_BASE_URL = "https://hentaiverse.org"
        const val ALT_HV_BASE_URL = "https://alt.hentaiverse.org"

        fun normalizeHvBaseUrl(raw: String?): String {
            var trimmed = raw?.trim().orEmpty().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_HV_BASE_URL
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                trimmed = "https://$trimmed"
            }
            // 世界段由 isekaiMode 决定，不能留在基础地址里：否则主世界请求会被拼成
            // `https://host/isekai/?s=...`（异世界页面），导致主世界物品栏/属性等拿到空数据。
            val lower = trimmed.lowercase()
            for (suffix in listOf("/isekai", "/isekai/")) {
                if (lower.endsWith(suffix)) {
                    trimmed = trimmed.dropLast(suffix.length).trimEnd('/')
                    break
                }
            }
            return trimmed.ifBlank { DEFAULT_HV_BASE_URL }
        }
    }
}

@Singleton
class AppPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val prefs: Flow<AppPreferences> = context.dataStore.data.map { p ->
        AppPreferences(
            onboardingCompleted = p[PrefKeys.ONBOARDING_COMPLETED] ?: false,
            language     = p[PrefKeys.LANGUAGE]      ?: "zh",
            themeMode    = p[PrefKeys.THEME_MODE]    ?: "system",
            dynamicColor = p[PrefKeys.DYNAMIC_COLOR] ?: true,
            themeStyle   = p[PrefKeys.THEME_STYLE]   ?: "material",
            fullscreenMode = p[PrefKeys.FULLSCREEN_MODE] ?: false,
            battleBuffDisplay = p[PrefKeys.BATTLE_BUFF_DISPLAY] ?: "icon",
            battleLogHeightFraction = (p[PrefKeys.BATTLE_LOG_HEIGHT_FRACTION] ?: 0.44f).coerceIn(0f, 1f),
            battleShowHitEffects = p[PrefKeys.BATTLE_SHOW_HIT_EFFECTS] ?: true,
            battleShowStatusBar = p[PrefKeys.BATTLE_SHOW_STATUS_BAR] ?: true,
            battleShowEnemyList = p[PrefKeys.BATTLE_SHOW_ENEMY_LIST] ?: true,
            battleShowQuickBar = p[PrefKeys.BATTLE_SHOW_QUICK_BAR] ?: true,
            battleShowActionBar = p[PrefKeys.BATTLE_SHOW_ACTION_BAR] ?: true,
            battleShowLogDrawer = p[PrefKeys.BATTLE_SHOW_LOG_DRAWER] ?: true,
            battleShowCustomBar = p[PrefKeys.BATTLE_SHOW_CUSTOM_BAR] ?: false,
            battleLayoutOrder = BattleModuleSlot.parseOrder(p[PrefKeys.BATTLE_LAYOUT_ORDER]),
            equipAffixDisplay = p[PrefKeys.EQUIP_AFFIX_DISPLAY] ?: "both",
            lastMainHandName = p[PrefKeys.LAST_MAIN_HAND_NAME] ?: "",
            lastMainHandCategory = p[PrefKeys.LAST_MAIN_HAND_CATEGORY] ?: "",
            lastOffHandName = p[PrefKeys.LAST_OFF_HAND_NAME] ?: "",
            lastOffHandCategory = p[PrefKeys.LAST_OFF_HAND_CATEGORY] ?: "",
            lastMainHandNameIsekai = p[PrefKeys.LAST_MAIN_HAND_NAME_ISEKAI] ?: "",
            lastMainHandCategoryIsekai = p[PrefKeys.LAST_MAIN_HAND_CATEGORY_ISEKAI] ?: "",
            lastOffHandNameIsekai = p[PrefKeys.LAST_OFF_HAND_NAME_ISEKAI] ?: "",
            lastOffHandCategoryIsekai = p[PrefKeys.LAST_OFF_HAND_CATEGORY_ISEKAI] ?: "",
            keepAliveEnabled = p[PrefKeys.KEEP_ALIVE_ENABLED] ?: false,
            isekaiMode   = p[PrefKeys.ISEKAI_MODE]   ?: false,
            lastIsekaiSeasonText = p[PrefKeys.LAST_ISEKAI_SEASON_TEXT] ?: "",
            hvBaseUrl    = AppPreferences.normalizeHvBaseUrl(p[PrefKeys.HV_BASE_URL]),
            proxyEnabled = p[PrefKeys.PROXY_ENABLED] ?: false,
            proxyType    = p[PrefKeys.PROXY_TYPE]    ?: "http",
            proxyHost    = p[PrefKeys.PROXY_HOST]    ?: "",
            proxyPort    = p[PrefKeys.PROXY_PORT]    ?: 7890,
            proxyUser    = p[PrefKeys.PROXY_USER]    ?: "",
            proxyPass    = p[PrefKeys.PROXY_PASS]    ?: "",
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) =
        context.dataStore.edit { it[PrefKeys.ONBOARDING_COMPLETED] = completed }

    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[PrefKeys.LANGUAGE] = lang }
    suspend fun setThemeMode(mode: String) = context.dataStore.edit { it[PrefKeys.THEME_MODE] = mode }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.DYNAMIC_COLOR] = enabled }
    suspend fun setThemeStyle(style: String) = context.dataStore.edit { it[PrefKeys.THEME_STYLE] = style }
    suspend fun setFullscreenMode(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.FULLSCREEN_MODE] = enabled }
    suspend fun setBattleBuffDisplay(mode: String) = context.dataStore.edit { it[PrefKeys.BATTLE_BUFF_DISPLAY] = mode }
    suspend fun setBattleLogHeightFraction(fraction: Float) =
        context.dataStore.edit { it[PrefKeys.BATTLE_LOG_HEIGHT_FRACTION] = fraction.coerceIn(0f, 1f) }
    suspend fun setBattleShowHitEffects(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_HIT_EFFECTS] = enabled }
    suspend fun setBattleShowStatusBar(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_STATUS_BAR] = enabled }
    suspend fun setBattleShowEnemyList(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_ENEMY_LIST] = enabled }
    suspend fun setBattleShowQuickBar(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_QUICK_BAR] = enabled }
    suspend fun setBattleShowActionBar(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_ACTION_BAR] = enabled }
    suspend fun setBattleShowLogDrawer(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_LOG_DRAWER] = enabled }
    suspend fun setBattleShowCustomBar(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_CUSTOM_BAR] = enabled }
    suspend fun setBattleLayoutOrder(order: List<BattleModuleSlot>) =
        context.dataStore.edit { it[PrefKeys.BATTLE_LAYOUT_ORDER] = BattleModuleSlot.serializeOrder(order) }
    suspend fun setEquipAffixDisplay(mode: String) = context.dataStore.edit { it[PrefKeys.EQUIP_AFFIX_DISPLAY] = mode }
    suspend fun saveLastMainHand(rawName: String, categoryHint: String, isekai: Boolean = false) =
        context.dataStore.edit {
            if (isekai) {
                it[PrefKeys.LAST_MAIN_HAND_NAME_ISEKAI] = rawName
                it[PrefKeys.LAST_MAIN_HAND_CATEGORY_ISEKAI] = categoryHint
            } else {
                it[PrefKeys.LAST_MAIN_HAND_NAME] = rawName
                it[PrefKeys.LAST_MAIN_HAND_CATEGORY] = categoryHint
            }
        }
    suspend fun saveLastOffHand(rawName: String, categoryHint: String, isekai: Boolean = false) =
        context.dataStore.edit {
            if (isekai) {
                it[PrefKeys.LAST_OFF_HAND_NAME_ISEKAI] = rawName
                it[PrefKeys.LAST_OFF_HAND_CATEGORY_ISEKAI] = categoryHint
            } else {
                it[PrefKeys.LAST_OFF_HAND_NAME] = rawName
                it[PrefKeys.LAST_OFF_HAND_CATEGORY] = categoryHint
            }
        }
    suspend fun setKeepAliveEnabled(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.KEEP_ALIVE_ENABLED] = enabled }
    suspend fun setIsekaiMode(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.ISEKAI_MODE] = enabled }
    suspend fun setLastIsekaiSeasonText(text: String) =
        context.dataStore.edit { it[PrefKeys.LAST_ISEKAI_SEASON_TEXT] = text }
    suspend fun setHvBaseUrl(url: String) = context.dataStore.edit {
        it[PrefKeys.HV_BASE_URL] = AppPreferences.normalizeHvBaseUrl(url)
    }

    suspend fun saveProxy(
        enabled: Boolean, type: String, host: String, port: Int,
        user: String = "", pass: String = "",
    ) = context.dataStore.edit { p ->
        p[PrefKeys.PROXY_ENABLED] = enabled
        p[PrefKeys.PROXY_TYPE]    = type
        p[PrefKeys.PROXY_HOST]    = host
        p[PrefKeys.PROXY_PORT]    = port
        p[PrefKeys.PROXY_USER]    = user
        p[PrefKeys.PROXY_PASS]    = pass
    }
}
