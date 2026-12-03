package com.hentaiverse.app.core.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * Factory for creating OkHttpClient instances with optional proxy support.
 * The proxy configuration is read from [NetworkPreferences] at build time.
 */
object HttpClientFactory {

    fun create(config: ProxyConfig? = null, cookieJar: SessionCookieJar): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(UserAgentInterceptor())
            .addInterceptor(createLoggingInterceptor())

        config?.let { proxy ->
            if (proxy.enabled && proxy.host.isNotBlank()) {
                val proxyType = when (proxy.type) {
                    ProxyType.HTTP  -> Proxy.Type.HTTP
                    ProxyType.SOCKS -> Proxy.Type.SOCKS
                }
                builder.proxy(
                    Proxy(proxyType, InetSocketAddress(proxy.host, proxy.port))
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
    val host: String = "",
    val port: Int = 7890,
    val username: String? = null,
    val password: String? = null,
)

enum class ProxyType { HTTP, SOCKS }
