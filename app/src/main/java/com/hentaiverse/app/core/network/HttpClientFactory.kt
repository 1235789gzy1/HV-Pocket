package com.hentaiverse.app.core.network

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
 * Factory for creating OkHttpClient instances with optional scoped proxy support
 * (HV only / EH only / Both).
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

        config?.let { proxy ->
            if (proxy.enabled && proxy.host.isNotBlank()) {
                val proxyType = when (proxy.type) {
                    ProxyType.HTTP -> Proxy.Type.HTTP
                    ProxyType.SOCKS -> Proxy.Type.SOCKS
                }
                val configuredProxy = Proxy(proxyType, InetSocketAddress(proxy.host, proxy.port))
                if (proxy.scope == ProxyScope.BOTH) {
                    builder.proxy(configuredProxy)
                } else {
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
                                val useProxy = when (proxy.scope) {
                                    ProxyScope.BOTH -> true
                                    ProxyScope.HV_ONLY -> isHv
                                    ProxyScope.EH_ONLY -> isEh
                                }
                                return mutableListOf(if (useProxy) configuredProxy else Proxy.NO_PROXY)
                            }

                            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
                                timber.log.Timber.w(ioe, "Scoped proxy connection failed for $uri via $sa")
                            }
                        },
                    )
                }
                if (!proxy.username.isNullOrBlank() && !proxy.password.isNullOrBlank()) {
                    builder.proxyAuthenticator { _, response ->
                        val credential = okhttp3.Credentials.basic(proxy.username, proxy.password)
                        response.request.newBuilder()
                            .header("Proxy-Authorization", credential)
                            .build()
                    }
                }
            }
        }

        return builder.build()
    }

    private fun createLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor { message ->
            timber.log.Timber.tag("OkHttp").d(message)
        }.apply {
            level = if (com.hentaiverse.app.BuildConfig.DEBUG) {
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
    val scope: ProxyScope = ProxyScope.BOTH,
    val host: String = "",
    val port: Int = 7890,
    val username: String? = null,
    val password: String? = null,
    val hvHost: String? = null,
    val ehHost: String? = null,
)

enum class ProxyType { HTTP, SOCKS }

enum class ProxyScope { BOTH, HV_ONLY, EH_ONLY }
