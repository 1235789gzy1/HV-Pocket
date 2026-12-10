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
    /** "icon" | "text" | "both" — 敌人 buff 显示方式（默认 icon） */
    val BATTLE_BUFF_DISPLAY = stringPreferencesKey("battle_buff_display")
    /** 0f..1f — 战斗日志抽屉高度比例（0=收起，1=全展开，默认 0.44f） */
    val BATTLE_LOG_HEIGHT_FRACTION = floatPreferencesKey("battle_log_height_fraction")
    /** "name" | "effect" | "both" — 装备前/后缀展示方式（默认 both: 名称(效果)） */
    val EQUIP_AFFIX_DISPLAY = stringPreferencesKey("equip_affix_display")

    // ── Background Keep-Alive ────────────────────────────────────────────────
    val KEEP_ALIVE_ENABLED = booleanPreferencesKey("keep_alive_enabled")

    // ── World (Persistent vs Isekai) ─────────────────────────────────────────
    val ISEKAI_MODE = booleanPreferencesKey("isekai_mode")

    // ── Proxy ─────────────────────────────────────────────────────────────────
    val PROXY_ENABLED = booleanPreferencesKey("proxy_enabled")
    /** "http" | "socks5" */
    val PROXY_TYPE    = stringPreferencesKey("proxy_type")
    val PROXY_HOST    = stringPreferencesKey("proxy_host")
    val PROXY_PORT    = intPreferencesKey("proxy_port")
    val PROXY_USER    = stringPreferencesKey("proxy_username")
    val PROXY_PASS    = stringPreferencesKey("proxy_password")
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
    val equipAffixDisplay: String = "both",
    val keepAliveEnabled: Boolean = false,
    val isekaiMode: Boolean = false,
    val proxyEnabled: Boolean = false,
    val proxyType: String   = "http",
    val proxyHost: String   = "",
    val proxyPort: Int      = 7890,
    val proxyUser: String   = "",
    val proxyPass: String   = "",
)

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
            equipAffixDisplay = p[PrefKeys.EQUIP_AFFIX_DISPLAY] ?: "both",
            keepAliveEnabled = p[PrefKeys.KEEP_ALIVE_ENABLED] ?: false,
            isekaiMode   = p[PrefKeys.ISEKAI_MODE]   ?: false,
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
    suspend fun setEquipAffixDisplay(mode: String) = context.dataStore.edit { it[PrefKeys.EQUIP_AFFIX_DISPLAY] = mode }
    suspend fun setKeepAliveEnabled(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.KEEP_ALIVE_ENABLED] = enabled }
    suspend fun setIsekaiMode(enabled: Boolean) = context.dataStore.edit { it[PrefKeys.ISEKAI_MODE] = enabled }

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
