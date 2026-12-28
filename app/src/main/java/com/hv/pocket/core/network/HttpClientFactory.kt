package com.hv.pocket.core.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Factory for creating OkHttpClient instances with multi-target scoped proxy support
 * (any combination of HV / EH / JPX-PLUS Store).
 */
object HttpClientFactory {

    fun create(config: ProxyConfig? = null, cookieJar: SessionCookieJar): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(UserAgentInterceptor())
            .addInterceptor(createLoggingInterceptor())

        applyProxyConfig(builder, config)
        return builder.build()
    }

    /** 创建不含 HV CookieJar 的独立客户端（用于 JPX-PLUS 社区策略商店等外部公开数据源）。 */
    fun createPlain(config: ProxyConfig? = null): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)

        applyProxyConfig(builder, config)
        return builder.build()
    }

    private fun applyProxyConfig(builder: OkHttpClient.Builder, config: ProxyConfig?) {
        val proxy = config ?: return
        if (!proxy.enabled || proxy.host.isBlank() || proxy.targets.isEmpty()) return

        val proxyType = when (proxy.type) {
            ProxyType.HTTP -> Proxy.Type.HTTP
            ProxyType.SOCKS -> Proxy.Type.SOCKS
        }
        val configuredProxy = Proxy(proxyType, InetSocketAddress(proxy.host, proxy.port))
        val targets = proxy.targets
        val customHvHost = proxy.hvHost?.lowercase()?.takeIf { it.isNotBlank() }
        val customEhHost = proxy.ehHost?.lowercase()?.takeIf { it.isNotBlank() }

        builder.proxySelector(
            object : ProxySelector() {
                override fun select(uri: URI?): MutableList<Proxy> {
                    val host = uri?.host?.lowercase().orEmpty()
                    val isHv = host == "hentaiverse.org" ||
                        host.endsWith(".hentaiverse.org") ||
                        (customHvHost != null && host == customHvHost)
                    val isEh = host == "e-hentai.org" ||
                        host.endsWith(".e-hentai.org") ||
                        host == "exhentai.org" ||
                        host.endsWith(".exhentai.org") ||
                        (customEhHost != null && host == customEhHost)
                    val isJpxp = host == "raw.githubusercontent.com" ||
                        host == "github.com"
                    val isUpdate = host == "api.github.com"

                    val useProxy = when {
                        isHv -> ProxyTarget.HV in targets
                        isEh -> ProxyTarget.EH in targets
                        isJpxp -> ProxyTarget.JPXP in targets
                        isUpdate -> ProxyTarget.UPDATE in targets
                        else -> ProxyTarget.HV in targets && ProxyTarget.EH in targets
                    }
                    return mutableListOf(if (useProxy) configuredProxy else Proxy.NO_PROXY)
                }

                override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
                    timber.log.Timber.w(ioe, "Scoped proxy connection failed for $uri via $sa")
                }
            },
        )
        if (!proxy.username.isNullOrBlank() && !proxy.password.isNullOrBlank()) {
            builder.proxyAuthenticator { _, response ->
                val credential = okhttp3.Credentials.basic(proxy.username, proxy.password)
                response.request.newBuilder()
                    .header("Proxy-Authorization", credential)
                    .build()
            }
        }
    }

    private fun createLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor { message ->
            timber.log.Timber.tag("OkHttp").d(message)
        }.apply {
            level = if (com.hv.pocket.BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }
}

/**
 * Proxy configuration data class.
 */
data class ProxyConfig(
    val enabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val targets: Set<ProxyTarget> = ProxyTarget.ALL,
    val host: String = "",
    val port: Int = 7890,
    val username: String? = null,
    val password: String? = null,
    val hvHost: String? = null,
    val ehHost: String? = null,
)

enum class ProxyType { HTTP, SOCKS }

enum class ProxyTarget(val key: String) {
    HV("hv"),
    EH("eh"),
    JPXP("jpxp"),
    UPDATE("update"),
    ;

    companion object {
        val ALL: Set<ProxyTarget> = setOf(HV, EH, JPXP, UPDATE)

        /** 兼容旧版 "both" / "hv" / "eh" 以及新版逗号多选字符串（如 "hv,jpxp,update" / "none"）。 */
        fun parseScope(raw: String?): Set<ProxyTarget> {
            val s = raw?.trim()?.lowercase().orEmpty()
            if (s.isEmpty() || s == "both" || s == "all") return ALL
            if (s == "none") return emptySet()
            val out = linkedSetOf<ProxyTarget>()
            s.split(",").forEach { token ->
                when (token.trim()) {
                    "hv" -> out += HV
                    "eh" -> out += EH
                    "jpxp" -> out += JPXP
                    "update" -> out += UPDATE
                    "both", "all" -> out += ALL
                }
            }
            return out
        }

        fun serializeScope(targets: Set<ProxyTarget>): String {
            if (targets.isEmpty()) return "none"
            return entries.filter { it in targets }.joinToString(",") { it.key }
        }
    }
}
