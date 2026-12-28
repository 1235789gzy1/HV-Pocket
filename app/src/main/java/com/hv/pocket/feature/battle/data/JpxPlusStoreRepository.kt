package com.hv.pocket.feature.battle.data

import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.battle.domain.JpxConfigImporter
import com.hv.pocket.feature.battle.domain.JpxImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class JpxPlusStoreRating(
    val count: Int = 0,
    val sum: Int = 0,
) {
    val average: Double get() = if (count > 0) sum.toDouble() / count.toDouble() else 0.0
}

@Serializable
data class JpxPlusStoreEntry(
    val id: Int = 0,
    val author: String = "",
    val title: String = "",
    val description: String = "",
    val world: String = "Any",
    val kind: String = "battle-mode",
    val mode: String? = null,
    val modes: List<String> = emptyList(),
    val scriptVersion: String = "",
    val updatedAt: String = "",
    val sha256: String = "",
    val configPath: String = "",
    val issueUrl: String = "",
    val rating: JpxPlusStoreRating = JpxPlusStoreRating(),
) {
    val isBattleConfig: Boolean
        get() = (kind == "battle-mode" || kind == "battle") && configPath.isNotBlank()

    fun displayWorld(isZh: Boolean): String = when (world.lowercase()) {
        "persistent" -> if (isZh) "主世界" else "Persistent"
        "isekai" -> if (isZh) "异世界" else "Isekai"
        else -> if (isZh) "通用" else "Any"
    }

    fun shortDate(): String = updatedAt.take(10)

    fun effectiveModes(): List<String> = when {
        modes.isNotEmpty() -> modes
        !mode.isNullOrBlank() -> listOf(mode)
        else -> emptyList()
    }
}

@Serializable
data class JpxPlusStoreCatalog(
    val schemaVersion: Int = 1,
    val updatedAt: String = "",
    val entries: List<JpxPlusStoreEntry> = emptyList(),
)

/**
 * 只读接入社区开源策略库 MeiYongAI/JPX-PLUS-Configs：
 * - 仅执行公开 HTTP GET 读取目录与过审配置快照；
 * - 校验 SHA-256 完整性后提取 `envelope.config` 交由 [JpxConfigImporter] 转为本应用积木规则；
 * - 不触碰任何 OAuth / Issues / 统计接口，页面保留完整来源与原作者链接。
 */
object JpxPlusStoreRepository {

    const val REPO_URL = "https://github.com/MeiYongAI/JPX-PLUS-Configs"
    private const val RAW_BASE = "https://raw.githubusercontent.com/MeiYongAI/JPX-PLUS-Configs/main/"
    private const val CATALOG_URL = "${RAW_BASE}catalog/index.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var proxyConfigProvider: (suspend () -> com.hv.pocket.core.network.ProxyConfig?)? = null

    @Volatile
    private var cachedProxyConfig: com.hv.pocket.core.network.ProxyConfig? = null

    @Volatile
    private var cachedClient: OkHttpClient? = null

    fun bindProxyProvider(provider: suspend () -> com.hv.pocket.core.network.ProxyConfig?) {
        proxyConfigProvider = provider
    }

    private suspend fun getClient(): OkHttpClient {
        val cfg = runCatching { proxyConfigProvider?.invoke() }.getOrNull()
        val cur = cachedClient
        if (cur != null && cachedProxyConfig == cfg) return cur
        return synchronized(this) {
            if (cachedClient != null && cachedProxyConfig == cfg) {
                cachedClient!!
            } else {
                com.hv.pocket.core.network.HttpClientFactory.createPlain(cfg).also {
                    cachedProxyConfig = cfg
                    cachedClient = it
                }
            }
        }
    }

    @Volatile
    private var cachedCatalog: JpxPlusStoreCatalog? = null

    suspend fun fetchCatalog(forceRefresh: Boolean = false): Result<JpxPlusStoreCatalog> =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                cachedCatalog?.let { return@withContext Result.success(it) }
            }
            runCatching {
                val body = httpGetText(CATALOG_URL)
                val parsed = json.decodeFromString<JpxPlusStoreCatalog>(body)
                val filtered = parsed.copy(entries = parsed.entries.filter { it.isBattleConfig })
                cachedCatalog = filtered
                filtered
            }
        }

    suspend fun fetchAndConvert(entry: JpxPlusStoreEntry): Result<JpxImportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val relPath = entry.configPath.trimStart('/')
                require(relPath.startsWith("catalog/configs/") && !relPath.contains("..")) {
                    "无效的策略文件路径"
                }
                val rawBytes = httpGetBytes(RAW_BASE + relPath)
                if (entry.sha256.isNotBlank()) {
                    val actualHash = sha256Hex(rawBytes)
                    require(actualHash.equals(entry.sha256.trim(), ignoreCase = true)) {
                        "配置完整性校验失败（SHA-256 不匹配）"
                    }
                }
                val rawText = rawBytes.toString(Charsets.UTF_8)
                val envelope = json.parseToJsonElement(rawText) as? JsonObject
                    ?: error("策略文件不是有效的 JSON 对象")
                val configObj = envelope["config"] as? JsonObject
                    ?: error("策略文件缺少 config 字段")
                val converted = JpxConfigImporter.convert(configObj.toString()).getOrThrow()
                val taggedRules: List<BattleRule> = if (converted.rules.size == 1 && entry.title.isNotBlank()) {
                    val single = converted.rules.first()
                    listOf(single.copy(name = "[JPXP] ${entry.title}"))
                } else {
                    converted.rules
                }
                converted.copy(rules = taggedRules)
            }
        }

    private suspend fun httpGetText(url: String): String = httpGetBytes(url).toString(Charsets.UTF_8)

    private suspend fun httpGetBytes(url: String): ByteArray {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "HV-Pocket-Android")
            .get()
            .build()
        getClient().newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.bytes() ?: error("空响应内容")
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
