package com.hentaiverse.app.core.network

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PersistentSpriteCacheTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private fun cache() = PersistentSpriteCache(temporaryFolder.root) { bytes ->
        bytes.toString(Charsets.UTF_8).takeIf { it.startsWith("image:") }
    }

    @Test
    fun repeatedLoadsAndNewInstance_reuseMemoryAndDisk() = runBlocking {
        var requests = 0
        val first = cache()
        val url = "https://hentaiverse.org/y/ab/general.png?v=1"
        val fetch: suspend () -> ByteArray? = { requests++; "image:general".toByteArray() }
        assertEquals("image:general", first.load(url, fetch))
        assertEquals("image:general", first.getCached(url))
        assertEquals("image:general", first.load(url, fetch))
        assertEquals("image:general", cache().load(url, fetch))
        assertEquals(1, requests)
        first.load("$url-new", fetch)
        assertEquals(2, requests)
    }

    @Test
    fun concurrentLoads_downloadOnlyOnce() = runBlocking {
        val cache = cache()
        var requests = 0
        val results = List(8) {
            async { cache.load("sprite") { requests++; "image:shared".toByteArray() } }
        }.awaitAll()
        assertEquals(1, requests)
        assertEquals(List(8) { "image:shared" }, results)
    }

    @Test
    fun invalidResponseIsNotCached_andCorruptDiskIsRefetched() = runBlocking {
        val store = cache()
        assertNull(store.load("sprite") { "html error".toByteArray() })
        assertNull(store.getCached("sprite"))
        assertEquals("image:valid", store.load("sprite") { "image:valid".toByteArray() })
        temporaryFolder.root.listFiles()!!.single().writeText("corrupt")
        assertEquals("image:repaired", cache().load("sprite") { "image:repaired".toByteArray() })
    }
}
