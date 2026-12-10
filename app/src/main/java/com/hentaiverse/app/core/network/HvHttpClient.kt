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
        val isIsekai = preferencesRepository.prefs.first().isekaiMode
        return rewriteUrlForWorld(url, isIsekai)
    }

    companion object {
        private val HV_HOST_REGEX = Regex("""^(https?://(?:alt\.)?hentaiverse\.org)(/.*)?$""", RegexOption.IGNORE_CASE)

        /**
         * Rewrite HentaiVerse URLs between Persistent (`/`) and Isekai (`/isekai/`),
         * leaving static `/y/` assets and external hosts (e.g. `e-hentai.org`) untouched.
         */
        fun rewriteUrlForWorld(url: String, isekaiMode: Boolean): String {
            val match = HV_HOST_REGEX.matchEntire(url.trim()) ?: return url
            val origin = match.groupValues[1]
            val pathAndQuery = match.groupValues[2].ifEmpty { "/" }
            if (pathAndQuery.startsWith("/y/", ignoreCase = true)) return url
            return if (isekaiMode) {
                if (pathAndQuery.startsWith("/isekai/", ignoreCase = true) || pathAndQuery.equals("/isekai", ignoreCase = true)) {
                    url
                } else {
                    val normalizedPath = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
                    "$origin/isekai$normalizedPath"
                }
            } else {
                if (pathAndQuery.startsWith("/isekai/", ignoreCase = true)) {
                    "$origin/${pathAndQuery.removePrefix("/isekai/")}"
                } else if (pathAndQuery.equals("/isekai", ignoreCase = true)) {
                    "$origin/"
                } else {
                    url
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
