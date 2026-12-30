package com.hv.pocket.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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
    /** "system" (default) | "zh" | "en" */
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
    /** true = 相机式「锁定竖屏 + 控件原地旋转」（旧开关，兼容迁移） */
    val IN_PLACE_ROTATION = booleanPreferencesKey("in_place_rotation")
    /** "native"（原生横屏双列+扁平双侧栏）| "camera"（相机式锁定竖屏原地旋转）| "off"（关闭双列适配） */
    val LANDSCAPE_ROTATION_MODE = stringPreferencesKey("landscape_rotation_mode")

    // ── Battle & Display ──────────────────────────────────────────────────────
    /** "icon" | "text" | "both" — 敌人/玩家 buff 显示方式（默认 icon） */
    val BATTLE_BUFF_DISPLAY = stringPreferencesKey("battle_buff_display")
    /** 0f..1f — 战斗日志抽屉高度比例（0=收起，1=全展开，默认 0.44f） */
    val BATTLE_LOG_HEIGHT_FRACTION = floatPreferencesKey("battle_log_height_fraction")
    val BATTLE_SHOW_HIT_EFFECTS = booleanPreferencesKey("battle_show_hit_effects")
    val BATTLE_SHOW_SPIKE_HIT_EFFECTS = booleanPreferencesKey("battle_show_spike_hit_effects")
    val BATTLE_SHOW_MONSTER_HP = booleanPreferencesKey("battle_show_monster_hp")
    val BATTLE_SHORTEN_MONSTER_HP_BARS = booleanPreferencesKey("battle_shorten_monster_hp_bars")
    val BATTLE_QUICK_BAR_AUTO_COMPACT = booleanPreferencesKey("battle_quick_bar_auto_compact")
    val BATTLE_DISABLE_SPARK_ALERT = booleanPreferencesKey("battle_disable_spark_alert")
    val BATTLE_RIDDLE_ALERT = booleanPreferencesKey("battle_riddle_alert")
    val BATTLE_PIP_AUTO_ENTER = booleanPreferencesKey("battle_pip_auto_enter")
    val BATTLE_SHOW_STATUS_BAR = booleanPreferencesKey("battle_show_status_bar")
    val BATTLE_SHOW_ENEMY_LIST = booleanPreferencesKey("battle_show_enemy_list")
    val BATTLE_SHOW_QUICK_BAR = booleanPreferencesKey("battle_show_quick_bar")
    val BATTLE_SHOW_ACTION_BAR = booleanPreferencesKey("battle_show_action_bar")
    val BATTLE_SHOW_LOG_DRAWER = booleanPreferencesKey("battle_show_log_drawer")
    val BATTLE_SHOW_CUSTOM_BAR = booleanPreferencesKey("battle_show_custom_bar")
    val BATTLE_SHORTCUT_COLUMNS = intPreferencesKey("battle_shortcut_columns")
    val BATTLE_SHORTCUT_ROWS = intPreferencesKey("battle_shortcut_rows")
    /** 逗号分隔的 BattleModuleSlot.key 顺序 */
    val BATTLE_LAYOUT_ORDER = stringPreferencesKey("battle_layout_order")
    /** "name" | "effect" | "both" — 装备前/后缀展示方式（默认 both: 名称(效果)） */
    val EQUIP_AFFIX_DISPLAY = stringPreferencesKey("equip_affix_display")
    /** 系统装备商店（PURCHASE）允许显示与评分的品质过滤 CSV（空=全部品质，主世界与异世界独立保存） */
    val SHOP_QUALITY_FILTER = stringPreferencesKey("shop_quality_filter")
    val SHOP_QUALITY_FILTER_ISEKAI = stringPreferencesKey("shop_quality_filter_isekai")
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

    // ── Background Keep-Alive & Daemon Monitor ───────────────────────────────
    val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")
    val DAEMON_ENCOUNTER_INTERVAL_MIN = intPreferencesKey("daemon_encounter_interval_min")
    val DAEMON_TRAINING_ENABLED = booleanPreferencesKey("daemon_training_enabled")
    val DAEMON_TRAINING_INTERVAL_MIN = intPreferencesKey("daemon_training_interval_min")
    val DAEMON_LOTTERY_ENABLED = booleanPreferencesKey("daemon_lottery_enabled")
    val DAEMON_LOTTERY_UTC_HOURS = stringPreferencesKey("daemon_lottery_utc_hours")
    val DAEMON_MAIL_ENABLED = booleanPreferencesKey("daemon_mail_enabled")
    val DAEMON_MAIL_INTERVAL_MIN = intPreferencesKey("daemon_mail_interval_min")
    val DAEMON_MAIL_IN_APP_POPUP = booleanPreferencesKey("daemon_mail_in_app_popup")
    val DAEMON_MONSTER_LAB_ENABLED = booleanPreferencesKey("daemon_monster_lab_enabled")
    val DAEMON_MONSTER_LAB_INTERVAL_HOURS = intPreferencesKey("daemon_monster_lab_interval_hours")
    val ENCOUNTER_DAILY_COUNT = intPreferencesKey("encounter_daily_count")
    val ENCOUNTER_UTC_DATE = stringPreferencesKey("encounter_utc_date")
    val BATTLE_LOG_RETENTION_DAYS = intPreferencesKey("battle_log_retention_days")

    // ── World (Persistent vs Isekai) ─────────────────────────────────────────
    val ISEKAI_MODE = booleanPreferencesKey("isekai_mode")
    val LAST_ISEKAI_SEASON_TEXT = stringPreferencesKey("last_isekai_season_text")

    // ── Custom HV & EH Endpoints ─────────────────────────────────────────────
    val HV_BASE_URL = stringPreferencesKey("hv_base_url")
    val EH_BASE_URL = stringPreferencesKey("eh_base_url")
    val PING_TIMEOUT_MS = longPreferencesKey("ping_timeout_ms")

    // ── Proxy ─────────────────────────────────────────────────────────────────
    val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
    /** "http" | "socks5" */
    val PROXY_TYPE    = stringPreferencesKey("proxy_type")
    /** "both" | "hv" | "eh" */
    val PROXY_SCOPE   = stringPreferencesKey("proxy_scope")
    val PROXY_HOST    = stringPreferencesKey("proxy_host")
    val PROXY_PORT    = intPreferencesKey("proxy_port")
    val PROXY_USER    = stringPreferencesKey("proxy_username")
    val PROXY_PASS    = stringPreferencesKey("proxy_password")

    // ── WebDAV Backup Sync ───────────────────────────────────────────────────
    val WEBDAV_URL      = stringPreferencesKey("webdav_url")
    val WEBDAV_USER     = stringPreferencesKey("webdav_user")
    val WEBDAV_PASS     = stringPreferencesKey("webdav_pass")
    val WEBDAV_FILENAME = stringPreferencesKey("webdav_filename")
    val WEBDAV_AUTO_BACKUP_ENABLED = booleanPreferencesKey("webdav_auto_backup_enabled")
    val WEBDAV_AUTO_BACKUP_INTERVAL_VALUE = intPreferencesKey("webdav_auto_backup_interval_value")
    val WEBDAV_AUTO_BACKUP_INTERVAL_UNIT = stringPreferencesKey("webdav_auto_backup_interval_unit")
    val WEBDAV_LAST_AUTO_BACKUP_MILLIS = androidx.datastore.preferences.core.longPreferencesKey("webdav_last_auto_backup_millis")
    val BACKUP_EXPORT_OPTIONS_JSON = stringPreferencesKey("backup_export_options_json")
    val ACCOUNT_PROFILE_UID = stringPreferencesKey("account_profile_uid")
    val ACCOUNT_INFERRED_USERNAME = stringPreferencesKey("account_inferred_username")
    val ACCOUNT_FORUM_USERNAME = stringPreferencesKey("account_forum_username")
    val ACCOUNT_FORUM_AVATAR_PATH = stringPreferencesKey("account_forum_avatar_path")

    // ── App Update Check ─────────────────────────────────────────────────────
    val AUTO_CHECK_UPDATE_ENABLED = booleanPreferencesKey("auto_check_update_enabled")
    /** "stable" | "beta" */
    val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
    val IGNORED_UPDATE_TAG = stringPreferencesKey("ignored_update_tag")
    val LAST_AUTO_UPDATE_CHECK_MILLIS = longPreferencesKey("last_auto_update_check_millis")
}

/** 战斗界面可自由排序的六大模块槽位。 */
enum class BattleModuleSlot(val key: String) {
    STATUS_BAR("status_bar"),
    ENEMY_LIST("enemy_list"),
    LOG_DRAWER("log_drawer"),
    CUSTOM_BAR("custom_bar"),
    QUICK_BAR("quick_bar"),
    ACTION_BAR("action_bar"),
    ;

    companion object {
        val DEFAULT_ORDER: List<BattleModuleSlot> = listOf(
            STATUS_BAR, ENEMY_LIST, LOG_DRAWER, CUSTOM_BAR, QUICK_BAR, ACTION_BAR,
        )

        fun parseOrder(raw: String?): List<BattleModuleSlot> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.key == token.trim() } }
                .distinct()
                .toMutableList()
            val missing = DEFAULT_ORDER.filter { it !in parsed }
            for (slot in missing) {
                if (slot == LOG_DRAWER) {
                    val enemyIdx = parsed.indexOf(ENEMY_LIST)
                    if (enemyIdx >= 0) {
                        parsed.add(enemyIdx + 1, slot)
                    } else {
                        parsed.add(slot)
                    }
                } else {
                    parsed.add(slot)
                }
            }
            return parsed
        }

        fun serializeOrder(order: List<BattleModuleSlot>): String =
            order.distinct().joinToString(",") { it.key }
    }
}

/** Typed snapshot of all app preferences. */
data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val language: String    = "system",
    val themeMode: String   = "system",
    val dynamicColor: Boolean = true,
    val themeStyle: String  = "material",
    val fullscreenMode: Boolean = false,
    val inPlaceRotation: Boolean = true,
    val landscapeRotationMode: String = "native",
    val battleBuffDisplay: String = "icon",
    val battleLogHeightFraction: Float = 0.44f,
    val battleShowHitEffects: Boolean = true,
    val battleShowSpikeHitEffects: Boolean = true,
    val battleShowMonsterHp: Boolean = true,
    val battleShortenMonsterHpBars: Boolean = true,
    val battleQuickBarAutoCompact: Boolean = true,
    /** 危险开关：关闭爆生命火花时的强提醒弹窗与中断（默认关闭）。 */
    val battleDisableSparkAlert: Boolean = false,
    /** 战斗中遇到小马答题（Riddlemaster）时触发振动与提示音警告（默认开启，可在战斗设置中关闭）。 */
    val battleRiddleAlert: Boolean = true,
    /** 战斗小窗（画中画）：战斗中回到桌面或切换应用时自动进入原生 PiP 小窗（默认开启）。 */
    val battlePipAutoEnter: Boolean = true,
    val battleShowStatusBar: Boolean = true,
    val battleShowEnemyList: Boolean = true,
    val battleShowQuickBar: Boolean = true,
    val battleShowActionBar: Boolean = true,
    val battleShowLogDrawer: Boolean = true,
    val battleShowCustomBar: Boolean = true,
    /** 战斗快捷按钮栏每行列数（0 = 自动按数量均分，1..4 = 固定列数）。 */
    val battleShortcutColumns: Int = 0,
    /** 战斗快捷按钮栏显示行数（1..3 = 固定行数，0 = 自动换行铺开）。 */
    val battleShortcutRows: Int = 1,
    val battleLayoutOrder: List<BattleModuleSlot> = BattleModuleSlot.DEFAULT_ORDER,
    val equipAffixDisplay: String = "both",
    val shopQualityFilter: String = "",
    val shopQualityFilterIsekai: String = "",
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
    val daemonEncounterIntervalMin: Int = 10,
    val daemonTrainingEnabled: Boolean = true,
    /** 0 = 自动模式（按训练倒计时自动划分 3 次校准时机）；>0 = 固定抓取间隔（分钟，不走自动划分管线） */
    val daemonTrainingIntervalMin: Int = 0,
    val daemonLotteryEnabled: Boolean = true,
    val daemonLotteryUtcHours: String = "0,12",
    val daemonMailEnabled: Boolean = true,
    val daemonMailIntervalMin: Int = 30,
    val daemonMailInAppPopup: Boolean = true,
    val daemonMonsterLabEnabled: Boolean = true,
    val daemonMonsterLabIntervalHours: Int = 8,
    val encounterDailyCount: Int = 0,
    val encounterUtcDate: String = "",
    val battleLogRetentionDays: Int = 7,
    val isekaiMode: Boolean = false,
    /** 上次见到的异世界赛季文本（如 "2026 Season 2"），用于识别赛季重置并清理旧赛季缓存。 */
    val lastIsekaiSeasonText: String = "",
    val hvBaseUrl: String = DEFAULT_HV_BASE_URL,
    val ehBaseUrl: String = DEFAULT_EH_BASE_URL,
    val pingTimeoutMs: Long = DEFAULT_PING_TIMEOUT_MS,
    val proxyEnabled: Boolean = false,
    val proxyType: String   = "http",
    /** "both" | "hv" | "eh" */
    val proxyScope: String  = "both",
    val proxyHost: String   = "",
    val proxyPort: Int      = 7890,
    val proxyUser: String   = "",
    val proxyPass: String   = "",
    val webdavUrl: String   = "",
    val webdavUser: String  = "",
    val webdavPass: String  = "",
    val webdavFileName: String = "hentaiverse_backup.zip",
    val webdavAutoBackupEnabled: Boolean = false,
    val webdavAutoBackupIntervalValue: Int = 1,
    val webdavAutoBackupIntervalUnit: String = "day",
    val webdavLastAutoBackupMillis: Long = 0L,
    val backupExportOptionsJson: String = "",
    val accountProfileUid: String = "",
    val accountInferredUsername: String = "",
    val accountForumUsername: String = "",
    val accountForumAvatarPath: String = "",
    val autoCheckUpdateEnabled: Boolean = true,
    /** 更新通道："stable"（仅稳定版）| "beta"（含 Beta 预发布版）。 */
    val updateChannel: String = "stable",
    val ignoredUpdateTag: String = "",
    val lastAutoUpdateCheckMillis: Long = 0L,
) {
    /** 按 UTC 日期返回当日有效遭遇战计数（跨 UTC 0 点自动归零）。 */
    fun effectiveEncounterDailyCount(nowUtcDate: String = currentUtcDateString()): Int =
        if (encounterUtcDate == nowUtcDate) encounterDailyCount.coerceAtLeast(0) else 0

    companion object {
        const val MAX_DAILY_ENCOUNTERS = 24
        const val DEFAULT_HV_BASE_URL = "https://hentaiverse.org"

        fun currentUtcDateString(): String =
            java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
        const val ALT_HV_BASE_URL = "https://alt.hentaiverse.org"
        const val DEFAULT_EH_BASE_URL = "https://e-hentai.org"
        const val DEFAULT_PING_TIMEOUT_MS = 6000L

        fun normalizeEhBaseUrl(raw: String?): String {
            var trimmed = raw?.trim().orEmpty().trimEnd('/')
            if (trimmed.isBlank()) return DEFAULT_EH_BASE_URL
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                trimmed = "https://$trimmed"
            }
            return trimmed.ifBlank { DEFAULT_EH_BASE_URL }
        }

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
    val prefs: Flow<AppPreferences> = context.dataStore.data
        .catch { e ->
            if (e is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
        }
        .map { p ->
        AppPreferences(
            onboardingCompleted = p[PrefKeys.ONBOARDING_COMPLETED] ?: false,
            language     = p[PrefKeys.LANGUAGE]      ?: "system",
            themeMode    = p[PrefKeys.THEME_MODE]    ?: "system",
            dynamicColor = p[PrefKeys.DYNAMIC_COLOR] ?: true,
            themeStyle   = p[PrefKeys.THEME_STYLE]   ?: "material",
            fullscreenMode = p[PrefKeys.FULLSCREEN_MODE] ?: false,
            inPlaceRotation = p[PrefKeys.IN_PLACE_ROTATION] ?: true,
            landscapeRotationMode = p[PrefKeys.LANDSCAPE_ROTATION_MODE]
                ?: if (p[PrefKeys.IN_PLACE_ROTATION] == false) "off" else "native",
            battleBuffDisplay = p[PrefKeys.BATTLE_BUFF_DISPLAY] ?: "icon",
            battleLogHeightFraction = (p[PrefKeys.BATTLE_LOG_HEIGHT_FRACTION] ?: 0.44f).coerceIn(0f, 1f),
            battleShowHitEffects = p[PrefKeys.BATTLE_SHOW_HIT_EFFECTS] ?: true,
            battleShowSpikeHitEffects = p[PrefKeys.BATTLE_SHOW_SPIKE_HIT_EFFECTS] ?: true,
            battleShowMonsterHp = p[PrefKeys.BATTLE_SHOW_MONSTER_HP] ?: true,
            battleShortenMonsterHpBars = p[PrefKeys.BATTLE_SHORTEN_MONSTER_HP_BARS] ?: true,
            battleQuickBarAutoCompact = p[PrefKeys.BATTLE_QUICK_BAR_AUTO_COMPACT] ?: true,
            battleDisableSparkAlert = p[PrefKeys.BATTLE_DISABLE_SPARK_ALERT] ?: false,
            battleRiddleAlert = p[PrefKeys.BATTLE_RIDDLE_ALERT] ?: true,
            battlePipAutoEnter = p[PrefKeys.BATTLE_PIP_AUTO_ENTER] ?: true,
            battleShowStatusBar = p[PrefKeys.BATTLE_SHOW_STATUS_BAR] ?: true,
            battleShowEnemyList = p[PrefKeys.BATTLE_SHOW_ENEMY_LIST] ?: true,
            battleShowQuickBar = p[PrefKeys.BATTLE_SHOW_QUICK_BAR] ?: true,
            battleShowActionBar = p[PrefKeys.BATTLE_SHOW_ACTION_BAR] ?: true,
            battleShowLogDrawer = p[PrefKeys.BATTLE_SHOW_LOG_DRAWER] ?: true,
            battleShowCustomBar = p[PrefKeys.BATTLE_SHOW_CUSTOM_BAR] ?: true,
            battleShortcutColumns = (p[PrefKeys.BATTLE_SHORTCUT_COLUMNS] ?: 0).coerceIn(0, 5),
            battleShortcutRows = (p[PrefKeys.BATTLE_SHORTCUT_ROWS] ?: 1).coerceIn(0, 6),
            battleLayoutOrder = BattleModuleSlot.parseOrder(p[PrefKeys.BATTLE_LAYOUT_ORDER]),
            equipAffixDisplay = p[PrefKeys.EQUIP_AFFIX_DISPLAY] ?: "both",
            shopQualityFilter = p[PrefKeys.SHOP_QUALITY_FILTER] ?: "",
            shopQualityFilterIsekai = p[PrefKeys.SHOP_QUALITY_FILTER_ISEKAI] ?: "",
            lastMainHandName = p[PrefKeys.LAST_MAIN_HAND_NAME] ?: "",
            lastMainHandCategory = p[PrefKeys.LAST_MAIN_HAND_CATEGORY] ?: "",
            lastOffHandName = p[PrefKeys.LAST_OFF_HAND_NAME] ?: "",
            lastOffHandCategory = p[PrefKeys.LAST_OFF_HAND_CATEGORY] ?: "",
            lastMainHandNameIsekai = p[PrefKeys.LAST_MAIN_HAND_NAME_ISEKAI] ?: "",
            lastMainHandCategoryIsekai = p[PrefKeys.LAST_MAIN_HAND_CATEGORY_ISEKAI] ?: "",
            lastOffHandNameIsekai = p[PrefKeys.LAST_OFF_HAND_NAME_ISEKAI] ?: "",
            lastOffHandCategoryIsekai = p[PrefKeys.LAST_OFF_HAND_CATEGORY_ISEKAI] ?: "",
            keepAliveEnabled = p[PrefKeys.KEEP_ALIVE_ENABLED] ?: false,
            daemonEncounterIntervalMin = (p[PrefKeys.DAEMON_ENCOUNTER_INTERVAL_MIN] ?: 10).coerceIn(1, 180),
            daemonTrainingEnabled = p[PrefKeys.DAEMON_TRAINING_ENABLED] ?: true,
            daemonTrainingIntervalMin = (p[PrefKeys.DAEMON_TRAINING_INTERVAL_MIN] ?: 0).coerceIn(0, 180),
            daemonLotteryEnabled = p[PrefKeys.DAEMON_LOTTERY_ENABLED] ?: true,
            daemonLotteryUtcHours = (p[PrefKeys.DAEMON_LOTTERY_UTC_HOURS] ?: "0,12").ifBlank { "0,12" },
            daemonMailEnabled = p[PrefKeys.DAEMON_MAIL_ENABLED] ?: true,
            daemonMailIntervalMin = (p[PrefKeys.DAEMON_MAIL_INTERVAL_MIN] ?: 30).coerceIn(1, 180),
            daemonMailInAppPopup = p[PrefKeys.DAEMON_MAIL_IN_APP_POPUP] ?: true,
            daemonMonsterLabEnabled = p[PrefKeys.DAEMON_MONSTER_LAB_ENABLED] ?: true,
            daemonMonsterLabIntervalHours = (p[PrefKeys.DAEMON_MONSTER_LAB_INTERVAL_HOURS] ?: 8).coerceIn(1, 24),
            encounterDailyCount = (p[PrefKeys.ENCOUNTER_DAILY_COUNT] ?: 0).coerceAtLeast(0),
            encounterUtcDate = p[PrefKeys.ENCOUNTER_UTC_DATE] ?: "",
            battleLogRetentionDays = (p[PrefKeys.BATTLE_LOG_RETENTION_DAYS] ?: 7).let {
                if (it in setOf(1, 3, 7, 30)) it else 7
            },
            isekaiMode   = p[PrefKeys.ISEKAI_MODE]   ?: false,
            lastIsekaiSeasonText = p[PrefKeys.LAST_ISEKAI_SEASON_TEXT] ?: "",
            hvBaseUrl    = AppPreferences.normalizeHvBaseUrl(p[PrefKeys.HV_BASE_URL]),
            ehBaseUrl    = AppPreferences.normalizeEhBaseUrl(p[PrefKeys.EH_BASE_URL]),
            pingTimeoutMs = (p[PrefKeys.PING_TIMEOUT_MS] ?: AppPreferences.DEFAULT_PING_TIMEOUT_MS).coerceIn(500L, 60_000L),
            proxyEnabled = p[PrefKeys.PROXY_ENABLED] ?: false,
            proxyType    = p[PrefKeys.PROXY_TYPE]    ?: "http",
            proxyScope   = com.hv.pocket.core.network.ProxyTarget.serializeScope(
                com.hv.pocket.core.network.ProxyTarget.parseScope(p[PrefKeys.PROXY_SCOPE]),
            ),
            proxyHost    = p[PrefKeys.PROXY_HOST]    ?: "",
            proxyPort    = p[PrefKeys.PROXY_PORT]    ?: 7890,
            proxyUser    = p[PrefKeys.PROXY_USER]    ?: "",
            proxyPass    = p[PrefKeys.PROXY_PASS]    ?: "",
            webdavUrl    = p[PrefKeys.WEBDAV_URL]    ?: "",
            webdavUser   = p[PrefKeys.WEBDAV_USER]   ?: "",
            webdavPass   = p[PrefKeys.WEBDAV_PASS]   ?: "",
            webdavFileName = (p[PrefKeys.WEBDAV_FILENAME] ?: "").ifBlank { "hentaiverse_backup.zip" },
            webdavAutoBackupEnabled = p[PrefKeys.WEBDAV_AUTO_BACKUP_ENABLED] ?: false,
            webdavAutoBackupIntervalValue = (p[PrefKeys.WEBDAV_AUTO_BACKUP_INTERVAL_VALUE] ?: 1).coerceAtLeast(1),
            webdavAutoBackupIntervalUnit = (p[PrefKeys.WEBDAV_AUTO_BACKUP_INTERVAL_UNIT] ?: "day").ifBlank { "day" },
            webdavLastAutoBackupMillis = p[PrefKeys.WEBDAV_LAST_AUTO_BACKUP_MILLIS] ?: 0L,
            backupExportOptionsJson = p[PrefKeys.BACKUP_EXPORT_OPTIONS_JSON] ?: "",
            accountProfileUid = p[PrefKeys.ACCOUNT_PROFILE_UID] ?: "",
            accountInferredUsername = p[PrefKeys.ACCOUNT_INFERRED_USERNAME] ?: "",
            accountForumUsername = p[PrefKeys.ACCOUNT_FORUM_USERNAME] ?: "",
            accountForumAvatarPath = p[PrefKeys.ACCOUNT_FORUM_AVATAR_PATH] ?: "",
            autoCheckUpdateEnabled = p[PrefKeys.AUTO_CHECK_UPDATE_ENABLED] ?: true,
            updateChannel = (p[PrefKeys.UPDATE_CHANNEL] ?: defaultUpdateChannel()).let {
                if (it.equals("beta", ignoreCase = true)) "beta" else "stable"
            },
            ignoredUpdateTag = p[PrefKeys.IGNORED_UPDATE_TAG] ?: "",
            lastAutoUpdateCheckMillis = p[PrefKeys.LAST_AUTO_UPDATE_CHECK_MILLIS] ?: 0L,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) =
        context.dataStore.edit { it[PrefKeys.ONBOARDING_COMPLETED] = completed }

    suspend fun setAutoCheckUpdateEnabled(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.AUTO_CHECK_UPDATE_ENABLED] = enabled }

    suspend fun setUpdateChannel(channel: String) =
        context.dataStore.edit {
            it[PrefKeys.UPDATE_CHANNEL] = if (channel.equals("beta", ignoreCase = true)) "beta" else "stable"
        }

    private fun defaultUpdateChannel(): String =
        if (com.hv.pocket.BuildConfig.VERSION_NAME.contains("beta", ignoreCase = true) ||
            com.hv.pocket.BuildConfig.VERSION_NAME.contains("alpha", ignoreCase = true) ||
            com.hv.pocket.BuildConfig.VERSION_NAME.contains("rc", ignoreCase = true)
        ) {
            "beta"
        } else {
            "stable"
        }

    suspend fun setIgnoredUpdateTag(tag: String) =
        context.dataStore.edit { it[PrefKeys.IGNORED_UPDATE_TAG] = tag.trim() }

    suspend fun setLastAutoUpdateCheckMillis(tsMillis: Long) =
        context.dataStore.edit { it[PrefKeys.LAST_AUTO_UPDATE_CHECK_MILLIS] = tsMillis }

    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[PrefKeys.LANGUAGE] = lang }
    suspend fun setThemeMode(mode: String) = context.dataStore.edit { it[PrefKeys.THEME_MODE] = mode }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.DYNAMIC_COLOR] = enabled }
    suspend fun setThemeStyle(style: String) = context.dataStore.edit { it[PrefKeys.THEME_STYLE] = style }
    suspend fun setFullscreenMode(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.FULLSCREEN_MODE] = enabled }
    suspend fun setInPlaceRotation(enabled: Boolean) = context.dataStore.edit {
        it[PrefKeys.IN_PLACE_ROTATION] = enabled
        it[PrefKeys.LANDSCAPE_ROTATION_MODE] = if (enabled) "native" else "off"
    }
    suspend fun setLandscapeRotationMode(mode: String) = context.dataStore.edit {
        it[PrefKeys.LANDSCAPE_ROTATION_MODE] = mode
        it[PrefKeys.IN_PLACE_ROTATION] = mode != "off"
    }
    suspend fun setBattleBuffDisplay(mode: String) = context.dataStore.edit { it[PrefKeys.BATTLE_BUFF_DISPLAY] = mode }
    suspend fun setBattleLogHeightFraction(fraction: Float) =
        context.dataStore.edit { it[PrefKeys.BATTLE_LOG_HEIGHT_FRACTION] = fraction.coerceIn(0f, 1f) }
    suspend fun setBattleShowHitEffects(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_HIT_EFFECTS] = enabled }
    suspend fun setBattleShowSpikeHitEffects(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_SPIKE_HIT_EFFECTS] = enabled }
    suspend fun setBattleShowMonsterHp(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHOW_MONSTER_HP] = enabled }
    suspend fun setBattleShortenMonsterHpBars(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_SHORTEN_MONSTER_HP_BARS] = enabled }
    suspend fun setBattleQuickBarAutoCompact(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_QUICK_BAR_AUTO_COMPACT] = enabled }
    suspend fun setBattleDisableSparkAlert(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_DISABLE_SPARK_ALERT] = enabled }
    suspend fun setBattleRiddleAlert(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_RIDDLE_ALERT] = enabled }
    suspend fun setBattlePipAutoEnter(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.BATTLE_PIP_AUTO_ENTER] = enabled }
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
    suspend fun setBattleShortcutLayout(columns: Int, rows: Int) =
        context.dataStore.edit {
            it[PrefKeys.BATTLE_SHORTCUT_COLUMNS] = columns.coerceIn(0, 5)
            it[PrefKeys.BATTLE_SHORTCUT_ROWS] = rows.coerceIn(0, 6)
        }
    suspend fun setBattleLayoutOrder(order: List<BattleModuleSlot>) =
        context.dataStore.edit { it[PrefKeys.BATTLE_LAYOUT_ORDER] = BattleModuleSlot.serializeOrder(order) }
    suspend fun setEquipAffixDisplay(mode: String) = context.dataStore.edit { it[PrefKeys.EQUIP_AFFIX_DISPLAY] = mode }
    suspend fun setShopQualityFilter(csv: String, isekai: Boolean = false) = context.dataStore.edit {
        val key = if (isekai) PrefKeys.SHOP_QUALITY_FILTER_ISEKAI else PrefKeys.SHOP_QUALITY_FILTER
        it[key] = csv.trim()
    }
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
    suspend fun setDaemonEncounterIntervalMin(minutes: Int) =
        context.dataStore.edit { it[PrefKeys.DAEMON_ENCOUNTER_INTERVAL_MIN] = minutes.coerceIn(1, 180) }
    suspend fun setDaemonTrainingEnabled(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.DAEMON_TRAINING_ENABLED] = enabled }
    suspend fun setDaemonTrainingIntervalMin(minutes: Int) =
        context.dataStore.edit { it[PrefKeys.DAEMON_TRAINING_INTERVAL_MIN] = minutes.coerceIn(0, 180) }
    suspend fun setDaemonLotteryEnabled(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.DAEMON_LOTTERY_ENABLED] = enabled }
    suspend fun setDaemonLotteryUtcHours(hoursCsv: String) =
        context.dataStore.edit { it[PrefKeys.DAEMON_LOTTERY_UTC_HOURS] = hoursCsv.ifBlank { "0,12" } }
    suspend fun setDaemonMailEnabled(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.DAEMON_MAIL_ENABLED] = enabled }
    suspend fun setDaemonMailIntervalMin(minutes: Int) =
        context.dataStore.edit { it[PrefKeys.DAEMON_MAIL_INTERVAL_MIN] = minutes.coerceIn(1, 180) }
    suspend fun setDaemonMailInAppPopup(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.DAEMON_MAIL_IN_APP_POPUP] = enabled }
    suspend fun setDaemonMonsterLabEnabled(enabled: Boolean) =
        context.dataStore.edit { it[PrefKeys.DAEMON_MONSTER_LAB_ENABLED] = enabled }
    suspend fun setDaemonMonsterLabIntervalHours(hours: Int) =
        context.dataStore.edit { it[PrefKeys.DAEMON_MONSTER_LAB_INTERVAL_HOURS] = hours.coerceIn(1, 24) }

    /** 设置战斗原始日志本地保留天数（1 / 3 / 7 / 30 天），超期自动清理原始日志但永久保留统计数据。 */
    suspend fun setBattleLogRetentionDays(days: Int) {
        val safe = if (days in setOf(1, 3, 7, 30)) days else 7
        context.dataStore.edit { it[PrefKeys.BATTLE_LOG_RETENTION_DAYS] = safe }
    }

    /** 遭遇战结算（含胜利/战败/逃跑）时按 UTC 日期 +1；若跨 UTC 0 点则重置为 1。 */
    suspend fun incrementEncounterDailyCount() {
        val today = AppPreferences.currentUtcDateString()
        context.dataStore.edit { prefs ->
            val prevDate = prefs[PrefKeys.ENCOUNTER_UTC_DATE] ?: ""
            val prevCount = if (prevDate == today) (prefs[PrefKeys.ENCOUNTER_DAILY_COUNT] ?: 0).coerceAtLeast(0) else 0
            prefs[PrefKeys.ENCOUNTER_UTC_DATE] = today
            prefs[PrefKeys.ENCOUNTER_DAILY_COUNT] = prevCount + 1
        }
    }
    suspend fun setIsekaiMode(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.ISEKAI_MODE] = enabled }
    suspend fun setLastIsekaiSeasonText(text: String) =
        context.dataStore.edit { it[PrefKeys.LAST_ISEKAI_SEASON_TEXT] = text }
    suspend fun setHvBaseUrl(url: String) = context.dataStore.edit {
        it[PrefKeys.HV_BASE_URL] = AppPreferences.normalizeHvBaseUrl(url)
    }
    suspend fun setEhBaseUrl(url: String) = context.dataStore.edit {
        it[PrefKeys.EH_BASE_URL] = AppPreferences.normalizeEhBaseUrl(url)
    }
    suspend fun setPingTimeoutMs(timeoutMs: Long) = context.dataStore.edit {
        it[PrefKeys.PING_TIMEOUT_MS] = timeoutMs.coerceIn(500L, 60_000L)
    }

    suspend fun saveProxy(
        enabled: Boolean, type: String, host: String, port: Int,
        user: String = "", pass: String = "",
        scope: String? = null,
        ehBaseUrl: String? = null,
    ) = context.dataStore.edit { p ->
        p[PrefKeys.PROXY_ENABLED] = enabled
        p[PrefKeys.PROXY_TYPE]    = type
        p[PrefKeys.PROXY_HOST]    = host
        p[PrefKeys.PROXY_PORT]    = port
        p[PrefKeys.PROXY_USER]    = user
        p[PrefKeys.PROXY_PASS]    = pass
        if (scope != null) {
            p[PrefKeys.PROXY_SCOPE] = com.hv.pocket.core.network.ProxyTarget.serializeScope(
                com.hv.pocket.core.network.ProxyTarget.parseScope(scope),
            )
        }
        if (ehBaseUrl != null) {
            p[PrefKeys.EH_BASE_URL] = AppPreferences.normalizeEhBaseUrl(ehBaseUrl)
        }
    }

    suspend fun saveWebDavConfig(
        url: String,
        user: String,
        pass: String,
        fileName: String,
    ) = context.dataStore.edit { p ->
        p[PrefKeys.WEBDAV_URL] = url.trim().trimEnd('/')
        p[PrefKeys.WEBDAV_USER] = user.trim()
        p[PrefKeys.WEBDAV_PASS] = pass
        p[PrefKeys.WEBDAV_FILENAME] = fileName.trim().ifBlank { "hentaiverse_backup.zip" }
    }

    suspend fun saveWebDavAutoBackupConfig(
        enabled: Boolean,
        intervalValue: Int,
        intervalUnit: String,
    ) = context.dataStore.edit { p ->
        p[PrefKeys.WEBDAV_AUTO_BACKUP_ENABLED] = enabled
        p[PrefKeys.WEBDAV_AUTO_BACKUP_INTERVAL_VALUE] = intervalValue.coerceIn(1, 9999)
        p[PrefKeys.WEBDAV_AUTO_BACKUP_INTERVAL_UNIT] = intervalUnit.ifBlank { "day" }
    }

    suspend fun setWebDavLastAutoBackupMillis(millis: Long) =
        context.dataStore.edit { it[PrefKeys.WEBDAV_LAST_AUTO_BACKUP_MILLIS] = millis }

    suspend fun saveBackupExportOptionsJson(rawJson: String) =
        context.dataStore.edit { it[PrefKeys.BACKUP_EXPORT_OPTIONS_JSON] = rawJson }

    suspend fun restoreCoreSettings(
        language: String,
        themeMode: String,
        dynamicColor: Boolean,
        fullscreenMode: Boolean,
        landscapeRotationMode: String,
        battleBuffDisplay: String,
        battleShowHitEffects: Boolean,
        battleShowStatusBar: Boolean,
        battleShowEnemyList: Boolean,
        battleShowQuickBar: Boolean,
        battleQuickBarAutoCompact: Boolean = true,
        battleDisableSparkAlert: Boolean = false,
        battleRiddleAlert: Boolean = true,
        battlePipAutoEnter: Boolean = true,
        battleShowActionBar: Boolean,
        battleShowLogDrawer: Boolean,
        battleShowCustomBar: Boolean,
        battleLayoutOrder: List<BattleModuleSlot>,
        equipAffixDisplay: String,
        shopQualityFilter: String = "",
        shopQualityFilterIsekai: String = "",
        hvBaseUrl: String,
        ehBaseUrl: String = AppPreferences.DEFAULT_EH_BASE_URL,
        proxyEnabled: Boolean,
        proxyType: String,
        proxyScope: String = "both",
        proxyHost: String,
        proxyPort: Int,
        proxyUser: String,
        proxyPass: String,
    ) = context.dataStore.edit { p ->
        p[PrefKeys.LANGUAGE] = language
        p[PrefKeys.THEME_MODE] = themeMode
        p[PrefKeys.DYNAMIC_COLOR] = dynamicColor
        p[PrefKeys.FULLSCREEN_MODE] = fullscreenMode
        val normMode = when (landscapeRotationMode) {
            "camera", "off" -> landscapeRotationMode
            else -> "native"
        }
        p[PrefKeys.LANDSCAPE_ROTATION_MODE] = normMode
        p[PrefKeys.IN_PLACE_ROTATION] = normMode == "camera"
        p[PrefKeys.BATTLE_BUFF_DISPLAY] = battleBuffDisplay
        p[PrefKeys.BATTLE_SHOW_HIT_EFFECTS] = battleShowHitEffects
        p[PrefKeys.BATTLE_SHOW_STATUS_BAR] = battleShowStatusBar
        p[PrefKeys.BATTLE_SHOW_ENEMY_LIST] = battleShowEnemyList
        p[PrefKeys.BATTLE_SHOW_QUICK_BAR] = battleShowQuickBar
        p[PrefKeys.BATTLE_QUICK_BAR_AUTO_COMPACT] = battleQuickBarAutoCompact
        p[PrefKeys.BATTLE_DISABLE_SPARK_ALERT] = battleDisableSparkAlert
        p[PrefKeys.BATTLE_RIDDLE_ALERT] = battleRiddleAlert
        p[PrefKeys.BATTLE_PIP_AUTO_ENTER] = battlePipAutoEnter
        p[PrefKeys.BATTLE_SHOW_ACTION_BAR] = battleShowActionBar
        p[PrefKeys.BATTLE_SHOW_LOG_DRAWER] = battleShowLogDrawer
        p[PrefKeys.BATTLE_SHOW_CUSTOM_BAR] = battleShowCustomBar
        p[PrefKeys.BATTLE_LAYOUT_ORDER] = BattleModuleSlot.serializeOrder(battleLayoutOrder)
        p[PrefKeys.EQUIP_AFFIX_DISPLAY] = equipAffixDisplay
        p[PrefKeys.SHOP_QUALITY_FILTER] = shopQualityFilter.trim()
        p[PrefKeys.SHOP_QUALITY_FILTER_ISEKAI] = shopQualityFilterIsekai.trim()
        p[PrefKeys.HV_BASE_URL] = AppPreferences.normalizeHvBaseUrl(hvBaseUrl)
        p[PrefKeys.EH_BASE_URL] = AppPreferences.normalizeEhBaseUrl(ehBaseUrl)
        p[PrefKeys.PROXY_ENABLED] = proxyEnabled
        p[PrefKeys.PROXY_TYPE] = proxyType
        p[PrefKeys.PROXY_SCOPE] = com.hv.pocket.core.network.ProxyTarget.serializeScope(
            com.hv.pocket.core.network.ProxyTarget.parseScope(proxyScope),
        )
        p[PrefKeys.PROXY_HOST] = proxyHost
        p[PrefKeys.PROXY_PORT] = proxyPort
        p[PrefKeys.PROXY_USER] = proxyUser
        p[PrefKeys.PROXY_PASS] = proxyPass
    }

    suspend fun saveInferredUsername(uid: String, username: String) = context.dataStore.edit { p ->
        val prevUid = p[PrefKeys.ACCOUNT_PROFILE_UID] ?: ""
        if (prevUid != uid) {
            p[PrefKeys.ACCOUNT_PROFILE_UID] = uid
            p[PrefKeys.ACCOUNT_FORUM_USERNAME] = ""
            p[PrefKeys.ACCOUNT_FORUM_AVATAR_PATH] = ""
        }
        p[PrefKeys.ACCOUNT_INFERRED_USERNAME] = username.trim()
    }

    suspend fun saveForumProfile(uid: String, username: String, avatarPath: String?) = context.dataStore.edit { p ->
        val prevUid = p[PrefKeys.ACCOUNT_PROFILE_UID] ?: ""
        if (prevUid != uid) {
            p[PrefKeys.ACCOUNT_PROFILE_UID] = uid
            p[PrefKeys.ACCOUNT_INFERRED_USERNAME] = ""
        }
        if (username.isNotBlank()) {
            p[PrefKeys.ACCOUNT_FORUM_USERNAME] = username.trim()
        }
        if (!avatarPath.isNullOrBlank()) {
            p[PrefKeys.ACCOUNT_FORUM_AVATAR_PATH] = avatarPath
        }
    }

    suspend fun clearAccountProfile() = context.dataStore.edit { p ->
        p[PrefKeys.ACCOUNT_PROFILE_UID] = ""
        p[PrefKeys.ACCOUNT_INFERRED_USERNAME] = ""
        p[PrefKeys.ACCOUNT_FORUM_USERNAME] = ""
        p[PrefKeys.ACCOUNT_FORUM_AVATAR_PATH] = ""
    }
}
