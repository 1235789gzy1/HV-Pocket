package com.hentaiverse.app.feature.settings.data

import android.os.SystemClock
import com.hentaiverse.app.BuildConfig
import com.hentaiverse.app.core.data.preferences.AppPreferences
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.data.preferences.BattleModuleSlot
import com.hentaiverse.app.core.data.preferences.UiLayoutConfig
import com.hentaiverse.app.core.data.preferences.UiLayoutRepository
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.feature.battle.data.BattleMacroRepository
import com.hentaiverse.app.feature.battle.data.BattleRuleRepository
import com.hentaiverse.app.feature.battle.domain.BattleMacro
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.bazaar.data.MonsterLabPersistedData
import com.hentaiverse.app.feature.bazaar.data.MonsterLabRepository
import com.hentaiverse.app.feature.bazaar.data.MoogleMailDao
import com.hentaiverse.app.feature.bazaar.data.MoogleMailEntity
import com.hentaiverse.app.feature.bazaar.data.SentEquipLinkDao
import com.hentaiverse.app.feature.bazaar.data.SentEquipLinkEntity
import com.hentaiverse.app.feature.bazaar.data.ShrineHistoryRepository
import com.hentaiverse.app.feature.bazaar.data.ShrineHistoryState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class EndpointPingResult(
    val url: String,
    val success: Boolean,
    val latencyMs: Long? = null,
    val statusCode: Int? = null,
    val error: String? = null,
)

data class BackupRestoreSummary(
    val memberId: String? = null,
    val rulesCount: Int = 0,
    val macrosCount: Int = 0,
    val mailCount: Int = 0,
    val monsterLogCount: Int = 0,
    val shrineSessionCount: Int = 0,
    val restoredPrefs: Boolean = false,
    val restoredLayout: Boolean = false,
)

@Serializable
data class AppPreferencesBackup(
    val language: String = "zh",
    val themeMode: String = "system",
    val dynamicColor: Boolean = true,
    val fullscreenMode: Boolean = false,
    val landscapeRotationMode: String = "native",
    val battleBuffDisplay: String = "icon",
    val battleShowHitEffects: Boolean = true,
    val battleShowStatusBar: Boolean = true,
    val battleShowEnemyList: Boolean = true,
    val battleShowQuickBar: Boolean = true,
    val battleShowActionBar: Boolean = true,
    val battleShowLogDrawer: Boolean = true,
    val battleShowCustomBar: Boolean = false,
    val battleLayoutOrder: List<String> = BattleModuleSlot.DEFAULT_ORDER.map { it.key },
    val equipAffixDisplay: String = "both",
    val hvBaseUrl: String = AppPreferences.DEFAULT_HV_BASE_URL,
    val ehBaseUrl: String = AppPreferences.DEFAULT_EH_BASE_URL,
    val proxyEnabled: Boolean = false,
    val proxyType: String = "http",
    val proxyScope: String = "both",
    val proxyHost: String = "",
    val proxyPort: Int = 7890,
    val proxyUser: String = "",
    val proxyPass: String = "",
)

@Serializable
data class AppBackupBundle(
    val schemaVersion: Int = 2,
    val appVersion: String = BuildConfig.VERSION_NAME,
    /** 玩家 Cookie 中的公开数字用户 ID（ipb_member_id），用于多账号防串数据校验，不含密码哈希 */
    val memberId: String? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: AppPreferencesBackup? = null,
    val uiLayoutPersistent: UiLayoutConfig? = null,
    val uiLayoutIsekai: UiLayoutConfig? = null,
    val battleRules: List<BattleRule>? = null,
    val battleMacros: List<BattleMacro>? = null,
    val moogleMails: List<MoogleMailEntity>? = null,
    val sentEquipLinks: List<SentEquipLinkEntity>? = null,
    val monsterLab: MonsterLabPersistedData? = null,
    val shrinePersistent: ShrineHistoryState? = null,
    val shrineIsekai: ShrineHistoryState? = null,
)

/**
 * 统一负责：
 * 1. 手动通讯地址延迟检测（支持不限次即时 Ping）；
 * 2. 全量配置与记录导出 / 导入（JSON 文件，含 UID 数据头、偏好设置、界面布局、战斗规则/宏、莫古力邮件、怪物实验室、祭坛献祭历史）；
 * 3. WebDAV 云端测试、上传与下载恢复。
 */
@Singleton
class AppBackupManager @Inject constructor(
    private val cookieJar: SessionCookieJar,
    private val prefsRepo: AppPreferencesRepository,
    private val uiLayoutRepo: UiLayoutRepository,
    private val battleRuleRepo: BattleRuleRepository,
    private val battleMacroRepo: BattleMacroRepository,
    private val moogleMailDao: MoogleMailDao,
    private val sentEquipLinkDao: SentEquipLinkDao,
    private val monsterLabRepo: MonsterLabRepository,
    private val shrineHistoryRepo: ShrineHistoryRepository,
    private val okHttpClient: OkHttpClient,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun currentMemberId(): String? = cookieJar.getMemberId()

    fun peekBackupMemberId(rawJson: String): String? =
        runCatching { json.decodeFromString<AppBackupBundle>(rawJson).memberId?.takeIf { it.isNotBlank() } }.getOrNull()

    private fun shortTimeoutClient(): OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    /** 手动检测指定 HV 通讯地址往返延迟（ms），不限次数。 */
    suspend fun pingEndpoint(rawUrl: String): EndpointPingResult = withContext(Dispatchers.IO) {
        val normalized = AppPreferences.normalizeHvBaseUrl(rawUrl)
        val client = shortTimeoutClient()
        val start = SystemClock.elapsedRealtime()
        try {
            val headReq = Request.Builder()
                .url("$normalized/")
                .head()
                .header("Cache-Control", "no-cache")
                .build()
            val code = client.newCall(headReq).execute().use { it.code }
            val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
            if (code == 405) {
                val getStart = SystemClock.elapsedRealtime()
                val getReq = Request.Builder()
                    .url("$normalized/")
                    .get()
                    .header("Cache-Control", "no-cache")
                    .build()
                val getCode = client.newCall(getReq).execute().use { it.code }
                val getElapsed = (SystemClock.elapsedRealtime() - getStart).coerceAtLeast(1L)
                EndpointPingResult(
                    url = normalized,
                    success = getCode in 200..499,
                    latencyMs = getElapsed,
                    statusCode = getCode,
                )
            } else {
                EndpointPingResult(
                    url = normalized,
                    success = code in 200..499,
                    latencyMs = elapsed,
                    statusCode = code,
                )
            }
        } catch (e: Exception) {
            EndpointPingResult(
                url = normalized,
                success = false,
                error = e.localizedMessage ?: e.javaClass.simpleName,
            )
        }
    }

    /** 导出全量用户配置与历史记录为格式化 JSON 字符串（头部带 ipb_member_id，不含密码哈希）。 */
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.prefs.first()
        val (persistentLayout, isekaiLayout) = uiLayoutRepo.exportRawConfigs()
        val rules = battleRuleRepo.rules.first()
        val macros = battleMacroRepo.macros.first()
        val mails = moogleMailDao.getAll()
        val sentLinks = sentEquipLinkDao.getAll()
        val monsterData = monsterLabRepo.exportPersistedData()
        val (shrinePersistent, shrineIsekai) = shrineHistoryRepo.exportStates()

        val bundle = AppBackupBundle(
            memberId = cookieJar.getMemberId(),
            preferences = AppPreferencesBackup(
                language = prefs.language,
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
                fullscreenMode = prefs.fullscreenMode,
                landscapeRotationMode = prefs.landscapeRotationMode,
                battleBuffDisplay = prefs.battleBuffDisplay,
                battleShowHitEffects = prefs.battleShowHitEffects,
                battleShowStatusBar = prefs.battleShowStatusBar,
                battleShowEnemyList = prefs.battleShowEnemyList,
                battleShowQuickBar = prefs.battleShowQuickBar,
                battleShowActionBar = prefs.battleShowActionBar,
                battleShowLogDrawer = prefs.battleShowLogDrawer,
                battleShowCustomBar = prefs.battleShowCustomBar,
                battleLayoutOrder = prefs.battleLayoutOrder.map { it.key },
                equipAffixDisplay = prefs.equipAffixDisplay,
                hvBaseUrl = prefs.hvBaseUrl,
                ehBaseUrl = prefs.ehBaseUrl,
                proxyEnabled = prefs.proxyEnabled,
                proxyType = prefs.proxyType,
                proxyScope = prefs.proxyScope,
                proxyHost = prefs.proxyHost,
                proxyPort = prefs.proxyPort,
                proxyUser = prefs.proxyUser,
                proxyPass = prefs.proxyPass,
            ),
            uiLayoutPersistent = persistentLayout,
            uiLayoutIsekai = isekaiLayout,
            battleRules = rules,
            battleMacros = macros,
            moogleMails = mails,
            sentEquipLinks = sentLinks,
            monsterLab = monsterData,
            shrinePersistent = shrinePersistent,
            shrineIsekai = shrineIsekai,
        )
        json.encodeToString(bundle)
    }

    /** 从 JSON 字符串恢复全部配置与历史记录。 */
    suspend fun importBackupJson(rawJson: String): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = json.decodeFromString<AppBackupBundle>(rawJson)
            var restoredPrefs = false
            bundle.preferences?.let { p ->
                val order = BattleModuleSlot.parseOrder(p.battleLayoutOrder.joinToString(","))
                prefsRepo.restoreCoreSettings(
                    language = p.language,
                    themeMode = p.themeMode,
                    dynamicColor = p.dynamicColor,
                    fullscreenMode = p.fullscreenMode,
                    landscapeRotationMode = p.landscapeRotationMode,
                    battleBuffDisplay = p.battleBuffDisplay,
                    battleShowHitEffects = p.battleShowHitEffects,
                    battleShowStatusBar = p.battleShowStatusBar,
                    battleShowEnemyList = p.battleShowEnemyList,
                    battleShowQuickBar = p.battleShowQuickBar,
                    battleShowActionBar = p.battleShowActionBar,
                    battleShowLogDrawer = p.battleShowLogDrawer,
                    battleShowCustomBar = p.battleShowCustomBar,
                    battleLayoutOrder = order,
                    equipAffixDisplay = p.equipAffixDisplay,
                    hvBaseUrl = p.hvBaseUrl,
                    ehBaseUrl = p.ehBaseUrl,
                    proxyEnabled = p.proxyEnabled,
                    proxyType = p.proxyType,
                    proxyScope = p.proxyScope,
                    proxyHost = p.proxyHost,
                    proxyPort = p.proxyPort,
                    proxyUser = p.proxyUser,
                    proxyPass = p.proxyPass,
                )
                restoredPrefs = true
            }
            var restoredLayout = false
            if (bundle.uiLayoutPersistent != null || bundle.uiLayoutIsekai != null) {
                uiLayoutRepo.restoreRawConfigs(bundle.uiLayoutPersistent, bundle.uiLayoutIsekai)
                restoredLayout = true
            }
            val rulesCount = bundle.battleRules?.let { rules ->
                battleRuleRepo.saveRules(rules)
                rules.size
            } ?: 0
            val macrosCount = bundle.battleMacros?.let { macros ->
                battleMacroRepo.saveMacros(macros)
                macros.size
            } ?: 0
            val mailCount = bundle.moogleMails?.let { mails ->
                if (mails.isNotEmpty()) moogleMailDao.upsertAll(mails)
                mails.size
            } ?: 0
            bundle.sentEquipLinks?.let { links ->
                if (links.isNotEmpty()) sentEquipLinkDao.insertAll(links)
            }
            val monsterLogCount = bundle.monsterLab?.let { ml ->
                monsterLabRepo.restorePersistedData(ml)
                ml.rewardLogs.size
            } ?: 0
            var shrineSessionCount = 0
            if (bundle.shrinePersistent != null || bundle.shrineIsekai != null) {
                shrineHistoryRepo.restoreStates(bundle.shrinePersistent, bundle.shrineIsekai)
                shrineSessionCount = (bundle.shrinePersistent?.sessions?.size ?: 0) +
                    (bundle.shrineIsekai?.sessions?.size ?: 0)
            }

            BackupRestoreSummary(
                memberId = bundle.memberId,
                rulesCount = rulesCount,
                macrosCount = macrosCount,
                mailCount = mailCount,
                monsterLogCount = monsterLogCount,
                shrineSessionCount = shrineSessionCount,
                restoredPrefs = restoredPrefs,
                restoredLayout = restoredLayout,
            )
        }
    }

    private fun buildWebDavFileUrl(baseUrl: String, fileName: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        require(cleanBase.startsWith("http://", true) || cleanBase.startsWith("https://", true)) {
            "WebDAV 地址需以 http:// 或 https:// 开头"
        }
        val cleanFile = fileName.trim().trimStart('/').ifBlank { "hentaiverse_backup.json" }
        return if (cleanBase.endsWith(".json", ignoreCase = true)) cleanBase else "$cleanBase/$cleanFile"
    }

    private fun authHeader(user: String, pass: String): String? =
        if (user.isNotBlank() || pass.isNotBlank()) Credentials.basic(user, pass, Charsets.UTF_8) else null

    /** 测试 WebDAV 连通性与鉴权（PROPFIND / OPTIONS）。 */
    suspend fun testWebDav(baseUrl: String, user: String, pass: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            require(cleanBase.startsWith("http://", true) || cleanBase.startsWith("https://", true)) {
                "WebDAV 地址需以 http:// 或 https:// 开头"
            }
            val client = shortTimeoutClient()
            val reqBuilder = Request.Builder()
                .url("$cleanBase/")
                .method("PROPFIND", ByteArray(0).toRequestBody(null))
                .header("Depth", "0")
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            val code = client.newCall(reqBuilder.build()).execute().use { it.code }
            if (code in 200..299 || code == 207) {
                "连接成功 (HTTP $code)"
            } else if (code == 405) {
                val optBuilder = Request.Builder().url("$cleanBase/").method("OPTIONS", null)
                authHeader(user, pass)?.let { optBuilder.header("Authorization", it) }
                val optCode = client.newCall(optBuilder.build()).execute().use { it.code }
                if (optCode in 200..299) "连接成功 (HTTP $optCode)" else error("服务器返回 HTTP $optCode")
            } else {
                error("鉴权或连接失败 (HTTP $code)")
            }
        }
    }

    /** 将当前全量备份上传到 WebDAV（PUT）。 */
    suspend fun uploadToWebDav(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavFileUrl(baseUrl, fileName)
            val payload = exportBackupJson()
            val client = shortTimeoutClient()
            val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .put(body)
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 201 || resp.code == 204) {
                    val kb = payload.toByteArray(Charsets.UTF_8).size / 1024.0
                    val uidTag = cookieJar.getMemberId()?.let { " · UID $it" }.orEmpty()
                    "上传成功 (${String.format("%.1f", kb)} KB$uidTag · HTTP ${resp.code})"
                } else {
                    error("上传失败 (HTTP ${resp.code})")
                }
            }
        }
    }

    /** 从 WebDAV 下载原始 JSON 文本（供 UI 校验 UID 后再执行恢复）。 */
    suspend fun downloadWebDavRawJson(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavFileUrl(baseUrl, fileName)
            val client = shortTimeoutClient()
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .get()
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            val rawJson = client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("下载失败 (HTTP ${resp.code})")
                resp.body?.string().orEmpty()
            }
            require(rawJson.isNotBlank()) { "云端备份文件为空" }
            rawJson
        }
    }
}
