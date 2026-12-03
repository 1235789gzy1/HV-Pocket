package com.hentaiverse.app.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Injects a realistic browser User-Agent header so the HentaiVerse server
 * does not reject requests as automated bots.
 */
class UserAgentInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 15; Pixel 9 Build/AP4A.250105.002; wv) " +
                    "AppleWebKit/537.36 (KHTML, like Gecko) " +
                    "Version/4.0 Chrome/131.0.6778.135 Mobile Safari/537.36 " +
                    "HentaiverseApp/1.0"
            )
            .build()
        return chain.proceed(request)
    }
}
