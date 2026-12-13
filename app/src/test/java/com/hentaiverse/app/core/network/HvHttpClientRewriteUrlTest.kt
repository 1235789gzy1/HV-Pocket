package com.hentaiverse.app.core.network

import com.hentaiverse.app.core.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

/** 世界 URL 重写与基础地址规范化：主世界请求绝不能被拼到 /isekai 下。 */
class HvHttpClientRewriteUrlTest {

    private val inventoryUrl = "https://hentaiverse.org/?s=Character&ss=it"
    private val base = AppPreferences.DEFAULT_HV_BASE_URL

    @Test
    fun `main world keeps inventory url untouched`() {
        assertEquals(inventoryUrl, HvHttpClient.rewriteUrlForWorld(inventoryUrl, isekaiMode = false, hvBaseUrl = base))
    }

    @Test
    fun `isekai base url is normalized away so main world stays on persistent pages`() {
        val polluted = "https://hentaiverse.org/isekai"
        val normalized = AppPreferences.normalizeHvBaseUrl(polluted)
        assertEquals("https://hentaiverse.org", normalized)
        assertEquals(
            inventoryUrl,
            HvHttpClient.rewriteUrlForWorld(inventoryUrl, isekaiMode = false, hvBaseUrl = polluted),
        )
    }

    @Test
    fun `isekai mode prefixes path with isekai segment`() {
        assertEquals(
            "https://hentaiverse.org/isekai/?s=Character&ss=it",
            HvHttpClient.rewriteUrlForWorld(inventoryUrl, isekaiMode = true, hvBaseUrl = base),
        )
    }

    @Test
    fun `isekai prefixed url is stripped for main world`() {
        assertEquals(
            inventoryUrl,
            HvHttpClient.rewriteUrlForWorld(
                "https://hentaiverse.org/isekai/?s=Character&ss=it",
                isekaiMode = false,
                hvBaseUrl = base,
            ),
        )
    }

    @Test
    fun `static y resources never get world prefix`() {
        val icon = "https://hentaiverse.org/y/a/0530.png"
        assertEquals(icon, HvHttpClient.rewriteUrlForWorld(icon, isekaiMode = false, hvBaseUrl = base))
        assertEquals(icon, HvHttpClient.rewriteUrlForWorld(icon, isekaiMode = true, hvBaseUrl = base))
    }

    @Test
    fun `external hosts are left alone`() {
        val eh = "https://e-hentai.org/exchange.php?t=hath"
        assertEquals(eh, HvHttpClient.rewriteUrlForWorld(eh, isekaiMode = true, hvBaseUrl = base))
    }

    @Test
    fun `blank base falls back to default`() {
        assertEquals(AppPreferences.DEFAULT_HV_BASE_URL, AppPreferences.normalizeHvBaseUrl("   "))
        assertEquals(AppPreferences.DEFAULT_HV_BASE_URL, AppPreferences.normalizeHvBaseUrl("https://hentaiverse.org/isekai/"))
    }
}
