package com.hentaiverse.app.core.network

import android.content.Context
import android.content.SharedPreferences
import android.webkit.CookieManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class PersistedCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAt: Long = Long.MAX_VALUE,
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
)

/**
 * Persistent CookieJar bridging WebView (where Cloudflare & E-Hentai login happen)
 * and OkHttp (which sends direct game / news requests).
 *
 * Cookies are persisted in SharedPreferences so the user's logged-in account
 * survives app restarts.
 */
@Singleton
class SessionCookieJar @Inject constructor(
    @ApplicationContext context: Context,
) : CookieJar {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("hv_cookies_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    @Volatile
    private var customHvHost: String? = null

    init {
        loadFromPrefs()
    }

    /** 记录当前配置的自定义 HV 通讯域名（含 alt.hentaiverse.org 或反代域名），使其共享主站登录 Cookie。 */
    fun setCustomHvBaseUrl(baseUrl: String) {
        val host = baseUrl.toHttpUrlOrNull()?.host?.lowercase()
        customHvHost = if (host.isNullOrBlank() || host == "hentaiverse.org") null else host
    }

    private fun isHvMirrorHost(host: String): Boolean {
        val h = host.lowercase()
        return h == "alt.hentaiverse.org" || (customHvHost != null && h == customHvHost)
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val existing = cookieStore.getOrPut(host) { mutableListOf() }
        synchronized(existing) {
            cookies.forEach { newCookie ->
                existing.removeAll { it.name == newCookie.name && it.domain == newCookie.domain }
                existing.add(newCookie)
            }
        }
        // 备用站/反代站下发的会话 Cookie 同步镜像到 hentaiverse.org，切换域名时不会掉登录态
        if (isHvMirrorHost(host)) {
            val hvList = cookieStore.getOrPut("hentaiverse.org") { mutableListOf() }
            synchronized(hvList) {
                cookies.forEach { c ->
                    val mirrored = Cookie.Builder()
                        .domain("hentaiverse.org")
                        .path("/")
                        .name(c.name)
                        .value(c.value)
                        .expiresAt(c.expiresAt)
                        .build()
                    hvList.removeAll { it.name == mirrored.name && it.domain == mirrored.domain }
                    hvList.add(mirrored)
                }
            }
        }
        persistToPrefs()
        Timber.d("Saved ${cookies.size} cookies for $host")
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val matched = mutableListOf<Cookie>()
        val seenNames = mutableSetOf<String>()
        val canonicalHvUrl = if (isHvMirrorHost(url.host)) {
            "https://hentaiverse.org${url.encodedPath}".toHttpUrlOrNull()
        } else null

        cookieStore.values.forEach { list ->
            synchronized(list) {
                list.removeAll { it.expiresAt != Long.MAX_VALUE && it.expiresAt < now }
                list.forEach { cookie ->
                    val directMatch = cookie.matches(url)
                    val mirroredMatch = !directMatch && canonicalHvUrl != null && cookie.matches(canonicalHvUrl)
                    if ((directMatch || mirroredMatch) && seenNames.add(cookie.name)) {
                        matched.add(cookie)
                    }
                }
            }
        }
        return matched
    }

    /**
     * Imports cookies from Android WebView's CookieManager after login / CF check.
     * Must be called on the main thread.
     */
    fun importFromWebView(urlString: String) {
        val cookieManager = CookieManager.getInstance()
        val rawCookies = cookieManager.getCookie(urlString) ?: return
        val url = urlString.toHttpUrlOrNull() ?: return

        val parsed = rawCookies.split(";")
            .mapNotNull { pair ->
                val parts = pair.trim().split("=", limit = 2)
                if (parts.size == 2 && parts[0].isNotBlank()) {
                    // Use parent domain for e-hentai.org cookies so both forums and main site share them
                    val cookieDomain = when {
                        url.host.endsWith("e-hentai.org") -> "e-hentai.org"
                        else -> url.host
                    }
                    Cookie.Builder()
                        .domain(cookieDomain)
                        .path("/")
                        .name(parts[0].trim())
                        .value(parts[1].trim())
                        .build()
                } else null
            }

        if (parsed.isNotEmpty()) {
            saveFromResponse(url, parsed)
            Timber.d("Imported ${parsed.size} cookies from WebView for $urlString")
        }
    }

    fun clearAll() {
        cookieStore.clear()
        prefs.edit().remove(KEY_COOKIES).apply()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        Timber.d("All session cookies cleared")
    }

    fun getAccountSummary(): String? {
        val memberId = findCookieValue("ipb_member_id") ?: return null
        return "UID: $memberId"
    }

    fun hasValidSession(): Boolean {
        val hasMemberId = findCookieValue("ipb_member_id") != null
        val hasPassHash = findCookieValue("ipb_pass_hash") != null
        return hasMemberId && hasPassHash
    }

    private fun findCookieValue(name: String): String? {
        val now = System.currentTimeMillis()
        return cookieStore.values.flatten().firstOrNull {
            it.name == name && (it.expiresAt == Long.MAX_VALUE || it.expiresAt >= now)
        }?.value
    }

    private fun persistToPrefs() {
        try {
            val serialized = cookieStore.values.flatten().map { c ->
                PersistedCookie(
                    name = c.name,
                    value = c.value,
                    domain = c.domain,
                    path = c.path,
                    expiresAt = c.expiresAt,
                    secure = c.secure,
                    httpOnly = c.httpOnly,
                    hostOnly = c.hostOnly,
                )
            }
            prefs.edit().putString(KEY_COOKIES, json.encodeToString(serialized)).apply()
        } catch (e: Exception) {
            Timber.e(e, "Failed to persist cookies")
        }
    }

    private fun loadFromPrefs() {
        try {
            val raw = prefs.getString(KEY_COOKIES, null) ?: return
            val list = json.decodeFromString<List<PersistedCookie>>(raw)
            val now = System.currentTimeMillis()
            list.filter { it.expiresAt == Long.MAX_VALUE || it.expiresAt >= now }
                .forEach { pc ->
                    val builder = Cookie.Builder()
                        .name(pc.name)
                        .value(pc.value)
                        .path(pc.path)
                        .expiresAt(pc.expiresAt)
                    if (pc.hostOnly) builder.hostOnlyDomain(pc.domain) else builder.domain(pc.domain)
                    if (pc.secure) builder.secure()
                    if (pc.httpOnly) builder.httpOnly()
                    val cookie = builder.build()
                    cookieStore.getOrPut(pc.domain) { mutableListOf() }.add(cookie)
                }
            Timber.d("Loaded ${list.size} persisted cookies")
        } catch (e: Exception) {
            Timber.e(e, "Failed to load persisted cookies")
        }
    }

    companion object {
        private const val KEY_COOKIES = "cookies_json"
    }
}
