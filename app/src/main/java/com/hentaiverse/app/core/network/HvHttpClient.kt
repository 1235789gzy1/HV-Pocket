package com.hentaiverse.app.core.network

import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

data class HttpFetchResult(
    val isSuccess: Boolean,
    val statusCode: Int,
    val finalUrl: String,
    val body: String,
    val errorMessage: String? = null,
)

/**
 * Provides an OkHttpClient that always respects the latest proxy settings
 * from [AppPreferencesRepository] and shares [SessionCookieJar].
 */
@Singleton
class HvHttpClient @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    val cookieJar: SessionCookieJar,
) {
    @Volatile
    private var cachedProxyConfig: ProxyConfig? = null

    @Volatile
    private var cachedClient: OkHttpClient? = null

    suspend fun getClient(): OkHttpClient {
        val prefs = preferencesRepository.prefs.first()
        val config = prefs.toProxyConfig()
        val current = cachedClient
        if (current != null && cachedProxyConfig == config) {
            return current
        }
        return synchronized(this) {
            if (cachedClient != null && cachedProxyConfig == config) {
                cachedClient!!
            } else {
                Timber.d("Rebuilding OkHttpClient with proxy=$config")
                HttpClientFactory.create(config = config, cookieJar = cookieJar).also {
                    cachedProxyConfig = config
                    cachedClient = it
                }
            }
        }
    }

    suspend fun get(url: String): HttpFetchResult {
        val target = resolveWorldUrl(url)
        return executeRequest(
            Request.Builder().url(target).get().build(),
            fallbackUrl = target,
        )
    }

    /**
     * 强制访问主世界（永久区）页面，忽略当前 isekaiMode。
     *
     * 随机遭遇战只存在于主世界：即使正在玩异世界，也要能发现并进入主世界的遭遇战，
     * 打完后继续回异世界爬塔。若走 [get]，URL 会被改写成 `/isekai/...` 而必然失败。
     */
    suspend fun getPersistent(url: String): HttpFetchResult = getInWorld(url, isekai = false)

    /** 按指定世界访问页面（战斗期间用于锁定「这场战斗实际所在的世界」）。 */
    suspend fun getInWorld(url: String, isekai: Boolean): HttpFetchResult {
        val target = resolveUrlInWorld(url, isekai)
        return executeRequest(Request.Builder().url(target).get().build(), fallbackUrl = target)
    }

    /** 按指定世界提交 JSON（战斗动作必须发到战斗实际所在的世界）。 */
    suspend fun postJsonInWorld(url: String, jsonBody: String, isekai: Boolean): HttpFetchResult {
        val target = resolveUrlInWorld(url, isekai)
        val request = Request.Builder().url(target)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return executeRequest(request, fallbackUrl = target)
    }

    /** 按指定世界提交多值表单（小马验证答案）。 */
    suspend fun postFormEntriesInWorld(
        url: String,
        formEntries: List<Pair<String, String>>,
        isekai: Boolean,
    ): HttpFetchResult {
        val target = resolveUrlInWorld(url, isekai)
        val bodyBuilder = FormBody.Builder()
        formEntries.forEach { (k, v) -> bodyBuilder.add(k, v) }
        val request = Request.Builder().url(target).post(bodyBuilder.build()).build()
        return executeRequest(request, fallbackUrl = target)
    }

    private suspend fun resolveUrlInWorld(url: String, isekai: Boolean): String {
        val prefs = preferencesRepository.prefs.first()
        cookieJar.setCustomHvBaseUrl(prefs.hvBaseUrl)
        return rewriteUrlForWorld(url, isekai, prefs.hvBaseUrl)
    }

    /** 以当前会话 Cookie 与代理设置拉取二进制资源（例如小马验证图）。 */
    suspend fun getBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        val target = resolveWorldUrl(url)
        try {
            val client = getClient()
            val request = Request.Builder().url(target).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.bytes()
            }
        } catch (e: Exception) {
            Timber.e(e, "HTTP binary fetch failed for $target")
            null
        }
    }

    suspend fun postForm(url: String, formParams: Map<String, String> = emptyMap()): HttpFetchResult {
        val target = resolveWorldUrl(url)
        val bodyBuilder = FormBody.Builder()
        formParams.forEach { (k, v) -> bodyBuilder.add(k, v) }
        val request = Request.Builder().url(target).post(bodyBuilder.build()).build()
        return executeRequest(request, fallbackUrl = target)
    }

    /** 提交允许同名多值的表单（如多选 checkbox：`riddleanswer[]`）。 */
    suspend fun postFormEntries(url: String, formEntries: List<Pair<String, String>>): HttpFetchResult {
        val target = resolveWorldUrl(url)
        val bodyBuilder = FormBody.Builder()
        formEntries.forEach { (k, v) -> bodyBuilder.add(k, v) }
        val request = Request.Builder().url(target).post(bodyBuilder.build()).build()
        return executeRequest(request, fallbackUrl = target)
    }

    /** 发送 JSON 请求（战斗动作 /json 接口）。 */
    suspend fun postJson(url: String, jsonBody: String): HttpFetchResult {
        val target = resolveWorldUrl(url)
        val request = Request.Builder().url(target)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return executeRequest(request, fallbackUrl = target)
    }

    private suspend fun resolveWorldUrl(url: String): String {
        val prefs = preferencesRepository.prefs.first()
        cookieJar.setCustomHvBaseUrl(prefs.hvBaseUrl)
        return rewriteUrlForWorld(url, prefs.isekaiMode, prefs.hvBaseUrl)
    }

    companion object {
        private val HV_HOST_REGEX = Regex("""^(https?://(?:alt\.)?hentaiverse\.org)(/.*)?$""", RegexOption.IGNORE_CASE)

        /**
         * Rewrite HentaiVerse URLs to the configured HV base URL (e.g. `https://hentaiverse.org`,
         * `https://alt.hentaiverse.org`, or a custom reverse proxy) AND between Persistent (`/`)
         * and Isekai (`/isekai/`), leaving external hosts (e.g. `e-hentai.org`) untouched.
         */
        fun rewriteUrlForWorld(
            url: String,
            isekaiMode: Boolean,
            hvBaseUrl: String = com.hentaiverse.app.core.data.preferences.AppPreferences.DEFAULT_HV_BASE_URL,
        ): String {
            val trimmedUrl = url.trim()
            val normalizedBase = com.hentaiverse.app.core.data.preferences.AppPreferences.normalizeHvBaseUrl(hvBaseUrl)
            val match = HV_HOST_REGEX.matchEntire(trimmedUrl)
            val pathAndQuery = when {
                match != null -> match.groupValues[2].ifEmpty { "/" }
                trimmedUrl.startsWith(normalizedBase, ignoreCase = true) -> {
                    val rest = trimmedUrl.substring(normalizedBase.length)
                    if (rest.isEmpty() || rest.startsWith("/") || rest.startsWith("?")) {
                        rest.ifEmpty { "/" }
                    } else {
                        return url
                    }
                }
                else -> return url
            }

            val normalizedPath = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
            if (normalizedPath.startsWith("/y/", ignoreCase = true)) {
                return "$normalizedBase$normalizedPath"
            }
            return if (isekaiMode) {
                if (normalizedPath.startsWith("/isekai/", ignoreCase = true) || normalizedPath.equals("/isekai", ignoreCase = true)) {
                    "$normalizedBase$normalizedPath"
                } else {
                    "$normalizedBase/isekai$normalizedPath"
                }
            } else {
                if (normalizedPath.startsWith("/isekai/", ignoreCase = true)) {
                    "$normalizedBase/${normalizedPath.removePrefix("/isekai/")}"
                } else if (normalizedPath.equals("/isekai", ignoreCase = true)) {
                    "$normalizedBase/"
                } else {
                    "$normalizedBase$normalizedPath"
                }
            }
        }
    }

    private suspend fun executeRequest(request: Request, fallbackUrl: String): HttpFetchResult =
        withContext(Dispatchers.IO) {
            try {
                val client = getClient()
                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    HttpFetchResult(
                        isSuccess = response.isSuccessful,
                        statusCode = response.code,
                        finalUrl = response.request.url.toString(),
                        body = bodyStr,
                        errorMessage = if (!response.isSuccessful) "HTTP ${response.code}" else null,
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "HTTP request failed for $fallbackUrl")
                HttpFetchResult(
                    isSuccess = false,
                    statusCode = -1,
                    finalUrl = fallbackUrl,
                    body = "",
                    errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                )
            }
        }

    private fun AppPreferences.toProxyConfig(): ProxyConfig = ProxyConfig(
        enabled = proxyEnabled,
        type = if (proxyType.equals("socks5", ignoreCase = true)) ProxyType.SOCKS else ProxyType.HTTP,
        host = proxyHost.trim(),
        port = proxyPort,
        username = proxyUser.takeIf { it.isNotBlank() },
        password = proxyPass.takeIf { it.isNotBlank() },
    )
}
