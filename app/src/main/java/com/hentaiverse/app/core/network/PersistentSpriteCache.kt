package com.hentaiverse.app.core.network

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 页面重建后复用解码结果，进程重启后复用磁盘数据；仅缓存成功解码的资源。 */
class PersistentSpriteCache<T : Any>(
    private val directory: File,
    private val decode: (ByteArray) -> T?,
) {
    private val memory = ConcurrentHashMap<String, T>()
    private val mutex = Mutex()

    fun getCached(url: String): T? = memory[url]

    suspend fun load(url: String, fetch: suspend () -> ByteArray?): T? = mutex.withLock {
        memory[url]?.let { return@withLock it }
        // 使用完整 URL 作为身份，保留资源版本参数，避免混淆不同来源的图片。
        val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val file = File(directory, "$key.bin")
        val cached = runCatching { decode(file.readBytes()) }.getOrNull()
        if (cached != null) {
            memory[url] = cached
            return@withLock cached
        }
        val bytes = fetch() ?: return@withLock null
        val decoded = runCatching { decode(bytes) }.getOrNull() ?: return@withLock null
        memory[url] = decoded
        // 磁盘写入失败时仍可展示图片；下次启动会重新获取。
        runCatching {
            directory.mkdirs()
            file.writeBytes(bytes)
        }
        decoded
    }
}
