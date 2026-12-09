package com.hentaiverse.app.core.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

    // ── Battle ────────────────────────────────────────────────────────────────
    /** "icon" | "text" | "both" — 敌人 buff 显示方式（默认 icon） */
    val BATTLE_BUFF_DISPLAY = stringPreferencesKey("battle_buff_display")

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
