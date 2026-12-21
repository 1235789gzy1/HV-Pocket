package com.hv.pocket.core.network

import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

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
                val oldClient = cachedClient
                HttpClientFactory.create(config = config, cookieJar = cookieJar).also {
                    cachedProxyConfig = config
                    cachedClient = it
                    // 代理配置变更后在后台线程中止旧客户端残留请求并清空连接池，避免主线程关闭 TLS Socket 触发 NetworkOnMainThreadException
                    oldClient?.let { old ->
                        old.dispatcher.executorService.execute {
                            runCatching { old.dispatcher.cancelAll() }
                            runCatching { old.connectionPool.evictAll() }
                        }
                    }
                }
            }
        }
    }

    /** 清理当前连接池中的空闲/半开连接（始终切到 OkHttp 后台线程关闭 TLS Socket，避免主线程 NetworkOnMainThreadException）。 */
    fun evictIdleConnections() {
        val client = cachedClient ?: return
        client.dispatcher.executorService.execute {
            runCatching { client.connectionPool.evictAll() }
        }
    }

    suspend fun get(url: String): HttpFetchResult {
        val target = resolveWorldUrl(url)
        return executeRequest(fallbackUrl = target) { Request.Builder().url(target).get().build() }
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
        return executeRequest(fallbackUrl = target) { Request.Builder().url(target).get().build() }
    }

    /** 按指定世界提交 JSON（战斗动作必须发到战斗实际所在的世界）。 */
    suspend fun postJsonInWorld(url: String, jsonBody: String, isekai: Boolean): HttpFetchResult {
        val target = resolveUrlInWorld(url, isekai)
        return executeRequest(fallbackUrl = target) {
            Request.Builder().url(target)
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
    }

    /** 按指定世界提交多值表单（小马验证答案）。 */
    suspend fun postFormEntriesInWorld(
        url: String,
        formEntries: List<Pair<String, String>>,
        isekai: Boolean,
    ): HttpFetchResult {
        val target = resolveUrlInWorld(url, isekai)
        return executeRequest(fallbackUrl = target) {
            val bodyBuilder = FormBody.Builder()
            formEntries.forEach { (k, v) -> bodyBuilder.add(k, v) }
            Request.Builder().url(target).post(bodyBuilder.build()).build()
        }
    }

    private suspend fun resolveUrlInWorld(url: String, isekai: Boolean): String {
        val prefs = preferencesRepository.prefs.first()
        cookieJar.setCustomHvBaseUrl(prefs.hvBaseUrl)
        cookieJar.setCustomEhBaseUrl(prefs.ehBaseUrl)
        return rewriteUrlForWorld(url, isekai, prefs.hvBaseUrl, prefs.ehBaseUrl)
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
        return executeRequest(fallbackUrl = target) {
            val bodyBuilder = FormBody.Builder()
            formParams.forEach { (k, v) -> bodyBuilder.add(k, v) }
            Request.Builder().url(target).post(bodyBuilder.build()).build()
        }
    }

    /** 提交允许同名多值的表单（如多选 checkbox：`riddleanswer[]`）。 */
    suspend fun postFormEntries(url: String, formEntries: List<Pair<String, String>>): HttpFetchResult {
        val target = resolveWorldUrl(url)
        return executeRequest(fallbackUrl = target) {
            val bodyBuilder = FormBody.Builder()
            formEntries.forEach { (k, v) -> bodyBuilder.add(k, v) }
            Request.Builder().url(target).post(bodyBuilder.build()).build()
        }
    }

    /** 发送 JSON 请求（战斗动作 /json 接口）。 */
    suspend fun postJson(url: String, jsonBody: String): HttpFetchResult {
        val target = resolveWorldUrl(url)
        return executeRequest(fallbackUrl = target) {
            Request.Builder().url(target)
                .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
    }

    private suspend fun resolveWorldUrl(url: String): String {
        val prefs = preferencesRepository.prefs.first()
        cookieJar.setCustomHvBaseUrl(prefs.hvBaseUrl)
        cookieJar.setCustomEhBaseUrl(prefs.ehBaseUrl)
        return rewriteUrlForWorld(url, prefs.isekaiMode, prefs.hvBaseUrl, prefs.ehBaseUrl)
    }

    companion object {
        private val HV_HOST_REGEX = Regex("""^(https?://(?:alt\.)?hentaiverse\.org)(/.*)?$""", RegexOption.IGNORE_CASE)
        private val EH_HOST_REGEX = Regex("""^(https?://e-hentai\.org)(/.*)?$""", RegexOption.IGNORE_CASE)

        /**
         * Rewrite HentaiVerse URLs to the configured HV base URL (e.g. `https://hentaiverse.org`,
         * `https://alt.hentaiverse.org`, or a custom reverse proxy) AND between Persistent (`/`)
         * and Isekai (`/isekai/`), and rewrite `https://e-hentai.org/...` to [ehBaseUrl].
         */
        fun rewriteUrlForWorld(
            url: String,
            isekaiMode: Boolean,
            hvBaseUrl: String = com.hv.pocket.core.data.preferences.AppPreferences.DEFAULT_HV_BASE_URL,
            ehBaseUrl: String = com.hv.pocket.core.data.preferences.AppPreferences.DEFAULT_EH_BASE_URL,
        ): String {
            val trimmedUrl = url.trim()
            val normalizedEhBase = com.hv.pocket.core.data.preferences.AppPreferences.normalizeEhBaseUrl(ehBaseUrl)
            val ehMatch = EH_HOST_REGEX.matchEntire(trimmedUrl)
            if (ehMatch != null) {
                val ehPath = ehMatch.groupValues[2].ifEmpty { "/" }
                val normalizedEhPath = if (ehPath.startsWith("/")) ehPath else "/$ehPath"
                return "$normalizedEhBase$normalizedEhPath"
            }

            val normalizedBase = com.hv.pocket.core.data.preferences.AppPreferences.normalizeHvBaseUrl(hvBaseUrl)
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
            val hasIsekaiPrefix = normalizedPath.startsWith("/isekai", ignoreCase = true) &&
                (normalizedPath.length == 7 || normalizedPath[7] == '/' || normalizedPath[7] == '?')
            return if (isekaiMode) {
                if (hasIsekaiPrefix) {
                    "$normalizedBase$normalizedPath"
                } else {
                    "$normalizedBase/isekai$normalizedPath"
                }
            } else {
                if (hasIsekaiPrefix) {
                    val rest = normalizedPath.substring(7)
                    val cleaned = when {
                        rest.isEmpty() -> "/"
                        rest.startsWith("/") -> rest
                        else -> "/$rest"
                    }
                    "$normalizedBase$cleaned"
                } else {
                    "$normalizedBase$normalizedPath"
                }
            }
        }
    }

    private suspend fun executeRequest(fallbackUrl: String, buildRequest: () -> Request): HttpFetchResult =
        withContext(Dispatchers.IO) {
            try {
                val request = buildRequest()
                val client = getClient()
                val call = client.newCall(request)
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation {
                        // invokeOnCancellation 可能在主线程回调（例如按钮触发 job.cancel()），切到后台线程关闭 Socket 避免 NetworkOnMainThreadException
                        client.dispatcher.executorService.execute {
                            runCatching { call.cancel() }
                        }
                    }
                    call.enqueue(
                        object : Callback {
                            override fun onFailure(call: Call, e: IOException) {
                                if (!cont.isActive) return
                                Timber.e(e, "HTTP request failed for $fallbackUrl")
                                cont.resume(
                                    HttpFetchResult(
                                        isSuccess = false,
                                        statusCode = -1,
                                        finalUrl = fallbackUrl,
                                        body = "",
                                        errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                                    ),
                                )
                            }

                            override fun onResponse(call: Call, response: Response) {
                                try {
                                    response.use { res ->
                                        val bodyStr = res.body?.string().orEmpty()
                                        if (!cont.isActive) return
                                        cont.resume(
                                            HttpFetchResult(
                                                isSuccess = res.isSuccessful,
                                                statusCode = res.code,
                                                finalUrl = res.request.url.toString(),
                                                body = bodyStr,
                                                errorMessage = if (!res.isSuccessful) "HTTP ${res.code}" else null,
                                            ),
                                        )
                                    }
                                } catch (e: Exception) {
                                    if (!cont.isActive) return
                                    Timber.e(e, "HTTP response read failed for $fallbackUrl")
                                    cont.resume(
                                        HttpFetchResult(
                                            isSuccess = false,
                                            statusCode = -1,
                                            finalUrl = fallbackUrl,
                                            body = "",
                                            errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                                        ),
                                    )
                                }
                            }
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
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

    private fun AppPreferences.toProxyConfig(): ProxyConfig {
        val hvHost = hvBaseUrl.toHttpUrlOrNull()?.host
        val ehHost = ehBaseUrl.toHttpUrlOrNull()?.host
        return ProxyConfig(
            enabled = proxyEnabled,
            type = if (proxyType.equals("socks5", ignoreCase = true)) ProxyType.SOCKS else ProxyType.HTTP,
            scope = when (proxyScope) {
                "hv" -> ProxyScope.HV_ONLY
                "eh" -> ProxyScope.EH_ONLY
                else -> ProxyScope.BOTH
            },
            host = proxyHost.trim(),
            port = proxyPort,
            username = proxyUser.takeIf { it.isNotBlank() },
            password = proxyPass.takeIf { it.isNotBlank() },
            hvHost = hvHost,
            ehHost = ehHost,
        )
    }
}
