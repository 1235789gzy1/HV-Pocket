package com.hv.pocket.feature.settings.data

import android.os.SystemClock
import com.hv.pocket.BuildConfig
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.data.preferences.BattleModuleSlot
import com.hv.pocket.core.data.preferences.UiLayoutConfig
import com.hv.pocket.core.data.preferences.UiLayoutRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.network.PersistedCookie
import com.hv.pocket.core.network.SessionCookieJar
import com.hv.pocket.feature.battle.data.BattleHistoryDao
import com.hv.pocket.feature.battle.data.BattleHistoryEntity
import com.hv.pocket.feature.battle.data.BattleMacroRepository
import com.hv.pocket.feature.battle.data.BattleRuleRepository
import com.hv.pocket.feature.battle.domain.BattleMacro
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.bazaar.data.MonsterLabPersistedData
import com.hv.pocket.feature.bazaar.data.MonsterLabRepository
import com.hv.pocket.feature.bazaar.data.MoogleMailDao
import com.hv.pocket.feature.bazaar.data.MoogleMailEntity
import com.hv.pocket.feature.bazaar.data.SentEquipLinkDao
import com.hv.pocket.feature.bazaar.data.SentEquipLinkEntity
import com.hv.pocket.feature.bazaar.data.ShrineHistoryRepository
import com.hv.pocket.feature.bazaar.data.ShrineHistoryState
import com.hv.pocket.feature.character.data.TrainingPlanRepository
import com.hv.pocket.feature.character.data.TrainingPlanState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class EndpointPingResult(
    val url: String,
    val success: Boolean,
    val latencyMs: Long? = null,
    val statusCode: Int? = null,
    val timedOut: Boolean = false,
    val error: String? = null,
)

@Serializable
data class BackupExportOptions(
    val includePreferencesAndLayout: Boolean = true,
    val includeBattleRules: Boolean = true,
    val includeBattleMacros: Boolean = true,
    val includeMonsterLab: Boolean = true,
    val includeShrine: Boolean = true,
    val includeMails: Boolean = true,
    val includeTrainingPlan: Boolean = true,
    val includeBattleHistory: Boolean = false,
    val includeCookies: Boolean = false,
) {
    val hasAnySelected: Boolean
        get() = includePreferencesAndLayout ||
            includeBattleRules ||
            includeBattleMacros ||
            includeMonsterLab ||
            includeShrine ||
            includeMails ||
            includeTrainingPlan ||
            includeBattleHistory ||
            includeCookies
}

data class BackupRestoreSummary(
    val memberId: String? = null,
    val rulesCount: Int = 0,
    val macrosCount: Int = 0,
    val mailCount: Int = 0,
    val monsterLogCount: Int = 0,
    val shrineSessionCount: Int = 0,
    val trainingPlanCount: Int = 0,
    val battleHistoryCount: Int = 0,
    val restoredCookies: Boolean = false,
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
    val battleQuickBarAutoCompact: Boolean = true,
    val battleDisableSparkAlert: Boolean = false,
    val battleRiddleAlert: Boolean = true,
    val battlePipAutoEnter: Boolean = true,
    val battleShowActionBar: Boolean = true,
    val battleShowLogDrawer: Boolean = true,
    val battleShowCustomBar: Boolean = true,
    val battleLayoutOrder: List<String> = BattleModuleSlot.DEFAULT_ORDER.map { it.key },
    val equipAffixDisplay: String = "both",
    val shopQualityFilter: String = "",
    val shopQualityFilterIsekai: String = "",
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
private data class BackupZipManifest(
    val schemaVersion: Int = 4,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val memberId: String? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val includedFiles: List<String> = emptyList(),
)

@Serializable
private data class UiLayoutZipEntry(
    val persistent: UiLayoutConfig? = null,
    val isekai: UiLayoutConfig? = null,
)

@Serializable
private data class ShrineZipEntry(
    val persistent: ShrineHistoryState? = null,
    val isekai: ShrineHistoryState? = null,
)

@Serializable
private data class MoogleMailZipEntry(
    val mails: List<MoogleMailEntity> = emptyList(),
    val sentEquipLinks: List<SentEquipLinkEntity> = emptyList(),
)

@Serializable
data class AppBackupBundle(
    val schemaVersion: Int = 3,
    val appVersion: String = BuildConfig.VERSION_NAME,
    /** 玩家 Cookie 中的公开数字用户 ID（ipb_member_id），用于多账号防串数据校验 */
    val memberId: String? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: AppPreferencesBackup? = null,
    val uiLayoutPersistent: UiLayoutConfig? = null,
    val uiLayoutIsekai: UiLayoutConfig? = null,
    val battleRules: List<BattleRule>? = null,
    val battleRulesIsekai: List<BattleRule>? = null,
    val battleMacros: List<BattleMacro>? = null,
    val moogleMails: List<MoogleMailEntity>? = null,
    val sentEquipLinks: List<SentEquipLinkEntity>? = null,
    val monsterLab: MonsterLabPersistedData? = null,
    val shrinePersistent: ShrineHistoryState? = null,
    val shrineIsekai: ShrineHistoryState? = null,
    val trainingPlan: TrainingPlanState? = null,
    val battleHistory: List<BattleHistoryEntity>? = null,
    /** 仅当用户显式勾选导出 Cookie 时写入，含敏感登录态凭证 */
    val sessionCookies: List<PersistedCookie>? = null,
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
    private val trainingPlanRepo: TrainingPlanRepository,
    private val battleHistoryDao: BattleHistoryDao,
    private val hvHttpClient: HvHttpClient,
    private val okHttpClient: OkHttpClient,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun currentMemberId(): String? = cookieJar.getMemberId()

    fun encodeExportOptions(options: BackupExportOptions): String = json.encodeToString(options)

    fun decodeExportOptions(raw: String): BackupExportOptions =
        if (raw.isBlank()) BackupExportOptions()
        else runCatching { json.decodeFromString<BackupExportOptions>(raw) }.getOrElse { BackupExportOptions() }

    private fun isZipBytes(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

    fun peekBackupMemberId(rawJson: String): String? =
        runCatching { json.decodeFromString<AppBackupBundle>(rawJson).memberId?.takeIf { it.isNotBlank() } }.getOrNull()

    fun peekBackupMemberId(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        if (isZipBytes(bytes)) {
            return runCatching {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name.equals("manifest.json", ignoreCase = true)) {
                            val text = zis.readBytes().toString(Charsets.UTF_8)
                            return@use json.decodeFromString<BackupZipManifest>(text).memberId?.takeIf { it.isNotBlank() }
                        }
                        entry = zis.nextEntry
                    }
                    null
                }
            }.getOrNull()
        }
        return peekBackupMemberId(bytes.toString(Charsets.UTF_8))
    }

    private fun shortTimeoutClient(): OkHttpClient = okHttpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    /** 手动检测指定 HV/EH 通讯地址往返延迟（ms），超过 [timeoutMs] 立即丢弃请求并返回超时。 */
    suspend fun pingEndpoint(
        rawUrl: String,
        timeoutMs: Long = AppPreferences.DEFAULT_PING_TIMEOUT_MS,
    ): EndpointPingResult = withContext(Dispatchers.IO) {
        val normalized = AppPreferences.normalizeHvBaseUrl(rawUrl)
        val effectiveTimeoutMs = timeoutMs.coerceIn(500L, 60_000L)
        val client = hvHttpClient.getClient().newBuilder()
            .connectTimeout(effectiveTimeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(effectiveTimeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(effectiveTimeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(effectiveTimeoutMs, TimeUnit.MILLISECONDS)
            .build()

        suspend fun executeCancellable(req: Request): Int {
            val call = client.newCall(req)
            return suspendCancellableCoroutine { cont ->
                cont.invokeOnCancellation {
                    client.dispatcher.executorService.execute {
                        runCatching { call.cancel() }
                    }
                }
                call.enqueue(
                    object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            if (cont.isActive) cont.resumeWithException(e)
                        }

                        override fun onResponse(call: Call, response: Response) {
                            response.use { res ->
                                if (cont.isActive) cont.resume(res.code)
                            }
                        }
                    },
                )
            }
        }

        val start = SystemClock.elapsedRealtime()
        try {
            withTimeout(effectiveTimeoutMs) {
                val headReq = Request.Builder()
                    .url("$normalized/")
                    .head()
                    .header("Cache-Control", "no-cache")
                    .build()
                val code = executeCancellable(headReq)
                val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                if (elapsed > effectiveTimeoutMs) {
                    return@withTimeout EndpointPingResult(
                        url = normalized,
                        success = false,
                        timedOut = true,
                        error = "TIMEOUT",
                    )
                }
                if (code == 405) {
                    val getStart = SystemClock.elapsedRealtime()
                    val getReq = Request.Builder()
                        .url("$normalized/")
                        .get()
                        .header("Cache-Control", "no-cache")
                        .build()
                    val getCode = executeCancellable(getReq)
                    val getElapsed = (SystemClock.elapsedRealtime() - getStart).coerceAtLeast(1L)
                    if (getElapsed > effectiveTimeoutMs) {
                        EndpointPingResult(
                            url = normalized,
                            success = false,
                            timedOut = true,
                            error = "TIMEOUT",
                        )
                    } else {
                        EndpointPingResult(
                            url = normalized,
                            success = getCode in 200..499,
                            latencyMs = getElapsed,
                            statusCode = getCode,
                        )
                    }
                } else {
                    EndpointPingResult(
                        url = normalized,
                        success = code in 200..499,
                        latencyMs = elapsed,
                        statusCode = code,
                    )
                }
            }
        } catch (_: TimeoutCancellationException) {
            EndpointPingResult(
                url = normalized,
                success = false,
                timedOut = true,
                error = "TIMEOUT",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            EndpointPingResult(
                url = normalized,
                success = false,
                timedOut = true,
                error = "TIMEOUT",
            )
        } catch (e: InterruptedIOException) {
            EndpointPingResult(
                url = normalized,
                success = false,
                timedOut = true,
                error = "TIMEOUT",
            )
        } catch (e: Exception) {
            EndpointPingResult(
                url = normalized,
                success = false,
                error = e.localizedMessage ?: e.javaClass.simpleName,
            )
        }
    }

    /** 打包所选条目为多文件 ZIP 字节流（9 项内容各自独立 JSON + manifest.json，体积小且易于查阅）。 */
    suspend fun exportBackupZipBytes(
        options: BackupExportOptions = BackupExportOptions(),
    ): ByteArray = withContext(Dispatchers.IO) {
        val bundle = buildBackupBundle(options)
        val files = linkedMapOf<String, String>()
        bundle.preferences?.let { files["preferences.json"] = json.encodeToString(it) }
        if (bundle.uiLayoutPersistent != null || bundle.uiLayoutIsekai != null) {
            files["ui_layout.json"] = json.encodeToString(
                UiLayoutZipEntry(bundle.uiLayoutPersistent, bundle.uiLayoutIsekai),
            )
        }
        bundle.battleRules?.let { files["battle_rules.json"] = json.encodeToString(it) }
        bundle.battleRulesIsekai?.let { files["battle_rules_isekai.json"] = json.encodeToString(it) }
        bundle.battleMacros?.let { files["battle_macros.json"] = json.encodeToString(it) }
        bundle.monsterLab?.let { files["monster_lab.json"] = json.encodeToString(it) }
        if (bundle.shrinePersistent != null || bundle.shrineIsekai != null) {
            files["shrine.json"] = json.encodeToString(
                ShrineZipEntry(bundle.shrinePersistent, bundle.shrineIsekai),
            )
        }
        if (bundle.moogleMails != null || bundle.sentEquipLinks != null) {
            files["moogle_mails.json"] = json.encodeToString(
                MoogleMailZipEntry(bundle.moogleMails.orEmpty(), bundle.sentEquipLinks.orEmpty()),
            )
        }
        bundle.trainingPlan?.let { files["training_plan.json"] = json.encodeToString(it) }
        bundle.battleHistory?.let { files["battle_history.json"] = json.encodeToString(it) }
        bundle.sessionCookies?.let { files["cookies.json"] = json.encodeToString(it) }

        val manifest = BackupZipManifest(
            memberId = bundle.memberId,
            exportedAtMillis = bundle.exportedAtMillis,
            includedFiles = files.keys.toList(),
        )

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun putText(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            putText("manifest.json", json.encodeToString(manifest))
            files.forEach { (name, content) -> putText(name, content) }
        }
        baos.toByteArray()
    }

    /** 按所选条目构建内存备份包。 */
    private suspend fun buildBackupBundle(
        options: BackupExportOptions = BackupExportOptions(),
    ): AppBackupBundle {
        val prefsBackup = if (options.includePreferencesAndLayout) {
            val prefs = prefsRepo.prefs.first()
            AppPreferencesBackup(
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
                battleQuickBarAutoCompact = prefs.battleQuickBarAutoCompact,
                battleDisableSparkAlert = prefs.battleDisableSparkAlert,
                battleRiddleAlert = prefs.battleRiddleAlert,
                battlePipAutoEnter = prefs.battlePipAutoEnter,
                battleShowActionBar = prefs.battleShowActionBar,
                battleShowLogDrawer = prefs.battleShowLogDrawer,
                battleShowCustomBar = prefs.battleShowCustomBar,
                battleLayoutOrder = prefs.battleLayoutOrder.map { it.key },
                equipAffixDisplay = prefs.equipAffixDisplay,
                shopQualityFilter = prefs.shopQualityFilter,
                shopQualityFilterIsekai = prefs.shopQualityFilterIsekai,
                hvBaseUrl = prefs.hvBaseUrl,
                ehBaseUrl = prefs.ehBaseUrl,
                proxyEnabled = prefs.proxyEnabled,
                proxyType = prefs.proxyType,
                proxyScope = prefs.proxyScope,
                proxyHost = prefs.proxyHost,
                proxyPort = prefs.proxyPort,
                proxyUser = prefs.proxyUser,
                proxyPass = prefs.proxyPass,
            )
        } else null
        val (persistentLayout, isekaiLayout) = if (options.includePreferencesAndLayout) {
            uiLayoutRepo.exportRawConfigs()
        } else null to null
        val rules = if (options.includeBattleRules) battleRuleRepo.rules.first() else null
        val rulesIsekai = if (options.includeBattleRules) battleRuleRepo.isekaiRules.first() else null
        val macros = if (options.includeBattleMacros) battleMacroRepo.macros.first() else null
        val mails = if (options.includeMails) moogleMailDao.getAll() else null
        val sentLinks = if (options.includeMails) sentEquipLinkDao.getAll() else null
        val monsterData = if (options.includeMonsterLab) monsterLabRepo.exportPersistedData() else null
        val (shrinePersistent, shrineIsekai) = if (options.includeShrine) {
            shrineHistoryRepo.exportStates()
        } else null to null
        val trainingPlan = if (options.includeTrainingPlan) trainingPlanRepo.exportState() else null
        val battleHistory = if (options.includeBattleHistory) battleHistoryDao.getAll() else null
        val cookies = if (options.includeCookies) cookieJar.exportPersistedCookies() else null

        return AppBackupBundle(
            memberId = cookieJar.getMemberId(),
            preferences = prefsBackup,
            uiLayoutPersistent = persistentLayout,
            uiLayoutIsekai = isekaiLayout,
            battleRules = rules,
            battleRulesIsekai = rulesIsekai,
            battleMacros = macros,
            moogleMails = mails,
            sentEquipLinks = sentLinks,
            monsterLab = monsterData,
            shrinePersistent = shrinePersistent,
            shrineIsekai = shrineIsekai,
            trainingPlan = trainingPlan,
            battleHistory = battleHistory,
            sessionCookies = cookies,
        )
    }

    /** 兼容旧调用：导出单文件 JSON 字符串。 */
    suspend fun exportBackupJson(
        options: BackupExportOptions = BackupExportOptions(),
    ): String = withContext(Dispatchers.IO) {
        json.encodeToString(buildBackupBundle(options))
    }

    /** 自动识别新版多文件 ZIP 备份与旧版单文件 JSON 备份并恢复。 */
    suspend fun importBackupBytes(bytes: ByteArray): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = if (isZipBytes(bytes)) {
                decodeZipToBundle(bytes)
            } else {
                json.decodeFromString<AppBackupBundle>(bytes.toString(Charsets.UTF_8))
            }
            applyBackupBundle(bundle)
        }
    }

    private fun decodeZipToBundle(bytes: ByteArray): AppBackupBundle {
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name.lowercase()] = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        val manifest = entries["manifest.json"]?.let { json.decodeFromString<BackupZipManifest>(it) }
        val prefs = entries["preferences.json"]?.let { json.decodeFromString<AppPreferencesBackup>(it) }
        val layout = entries["ui_layout.json"]?.let { json.decodeFromString<UiLayoutZipEntry>(it) }
        val rules = entries["battle_rules.json"]?.let { json.decodeFromString<List<BattleRule>>(it) }
        val rulesIsekai = entries["battle_rules_isekai.json"]?.let { json.decodeFromString<List<BattleRule>>(it) }
        val macros = entries["battle_macros.json"]?.let { json.decodeFromString<List<BattleMacro>>(it) }
        val monsterLab = entries["monster_lab.json"]?.let { json.decodeFromString<MonsterLabPersistedData>(it) }
        val shrine = entries["shrine.json"]?.let { json.decodeFromString<ShrineZipEntry>(it) }
        val mailEntry = entries["moogle_mails.json"]?.let { json.decodeFromString<MoogleMailZipEntry>(it) }
        val training = entries["training_plan.json"]?.let { json.decodeFromString<TrainingPlanState>(it) }
        val history = entries["battle_history.json"]?.let { json.decodeFromString<List<BattleHistoryEntity>>(it) }
        val cookies = entries["cookies.json"]?.let { json.decodeFromString<List<PersistedCookie>>(it) }

        return AppBackupBundle(
            schemaVersion = manifest?.schemaVersion ?: 4,
            appVersion = manifest?.appVersion ?: BuildConfig.VERSION_NAME,
            memberId = manifest?.memberId,
            exportedAtMillis = manifest?.exportedAtMillis ?: System.currentTimeMillis(),
            preferences = prefs,
            uiLayoutPersistent = layout?.persistent,
            uiLayoutIsekai = layout?.isekai,
            battleRules = rules,
            battleRulesIsekai = rulesIsekai,
            battleMacros = macros,
            moogleMails = mailEntry?.mails,
            sentEquipLinks = mailEntry?.sentEquipLinks,
            monsterLab = monsterLab,
            shrinePersistent = shrine?.persistent,
            shrineIsekai = shrine?.isekai,
            trainingPlan = training,
            battleHistory = history,
            sessionCookies = cookies,
        )
    }

    /** 从 JSON 字符串恢复全部配置与历史记录。 */
    suspend fun importBackupJson(rawJson: String): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            applyBackupBundle(json.decodeFromString<AppBackupBundle>(rawJson))
        }
    }

    private suspend fun applyBackupBundle(bundle: AppBackupBundle): BackupRestoreSummary {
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
                    battleQuickBarAutoCompact = p.battleQuickBarAutoCompact,
                    battleDisableSparkAlert = p.battleDisableSparkAlert,
                    battleRiddleAlert = p.battleRiddleAlert,
                    battlePipAutoEnter = p.battlePipAutoEnter,
                    battleShowActionBar = p.battleShowActionBar,
                    battleShowLogDrawer = p.battleShowLogDrawer,
                    battleShowCustomBar = p.battleShowCustomBar,
                    battleLayoutOrder = order,
                    equipAffixDisplay = p.equipAffixDisplay,
                    shopQualityFilter = p.shopQualityFilter,
                    shopQualityFilterIsekai = p.shopQualityFilterIsekai,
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
            val persistentRulesCount = bundle.battleRules?.let { rules ->
                battleRuleRepo.saveRules(rules, isIsekai = false)
                rules.size
            } ?: 0
            val isekaiRulesCount = bundle.battleRulesIsekai?.let { rules ->
                battleRuleRepo.saveRules(rules, isIsekai = true)
                rules.size
            } ?: 0
            val rulesCount = persistentRulesCount + isekaiRulesCount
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
            val trainingPlanCount = bundle.trainingPlan?.let { tp ->
                trainingPlanRepo.restoreState(tp)
                tp.items.size
            } ?: 0
            val battleHistoryCount = bundle.battleHistory?.let { history ->
                if (history.isNotEmpty()) battleHistoryDao.insertAll(history)
                history.size
            } ?: 0
            val restoredCookies = bundle.sessionCookies?.let { cookies ->
                if (cookies.isNotEmpty()) {
                    cookieJar.importPersistedCookies(cookies)
                    true
                } else false
            } ?: false

            return BackupRestoreSummary(
                memberId = bundle.memberId,
                rulesCount = rulesCount,
                macrosCount = macrosCount,
                mailCount = mailCount,
                monsterLogCount = monsterLogCount,
                shrineSessionCount = shrineSessionCount,
                trainingPlanCount = trainingPlanCount,
                battleHistoryCount = battleHistoryCount,
                restoredCookies = restoredCookies,
                restoredPrefs = restoredPrefs,
                restoredLayout = restoredLayout,
            )
    }

    private fun buildWebDavFileUrl(baseUrl: String, fileName: String): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        require(cleanBase.startsWith("http://", true) || cleanBase.startsWith("https://", true)) {
            "WebDAV 地址需以 http:// 或 https:// 开头"
        }
        val cleanFile = fileName.trim().trimStart('/').ifBlank { "hentaiverse_backup.json" }
        return if (cleanBase.endsWith(".json", ignoreCase = true)) cleanBase else "$cleanBase/$cleanFile"
    }

    private fun authHeader(user: String, pass: String): String? {
        val u = user.trim()
        val p = pass.trim()
        return if (u.isNotEmpty() || p.isNotEmpty()) Credentials.basic(u, p, Charsets.UTF_8) else null
    }

    /** WebDAV 专用客户端：自动在 301/302 重定向或 401 Basic 质询时补发 Authorization 头，避免重定向丢鉴权。 */
    private fun webDavClient(user: String, pass: String): OkHttpClient {
        val basic = authHeader(user, pass)
        return shortTimeoutClient().newBuilder()
            .authenticator { _, response ->
                if (basic == null) return@authenticator null
                if (response.request.header("Authorization") == basic) return@authenticator null
                response.request.newBuilder().header("Authorization", basic).build()
            }
            .build()
    }

    /** 测试 WebDAV 连通性与鉴权（PROPFIND / OPTIONS）。 */
    suspend fun testWebDav(baseUrl: String, user: String, pass: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            require(cleanBase.startsWith("http://", true) || cleanBase.startsWith("https://", true)) {
                "WebDAV 地址需以 http:// 或 https:// 开头"
            }
            val client = webDavClient(user, pass)
            val reqBuilder = Request.Builder()
                .url("$cleanBase/")
                .method("PROPFIND", ByteArray(0).toRequestBody(null))
                .header("Depth", "0")
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val code = resp.code
                if (code in 200..299 || code == 207) {
                    "连接成功 (HTTP $code)"
                } else if (code == 405) {
                    val optBuilder = Request.Builder().url("$cleanBase/").method("OPTIONS", null)
                    authHeader(user, pass)?.let { optBuilder.header("Authorization", it) }
                    val optCode = client.newCall(optBuilder.build()).execute().use { it.code }
                    if (optCode in 200..299) "连接成功 (HTTP $optCode)" else error("服务器返回 HTTP $optCode")
                } else if (code == 401) {
                    val wwwAuth = resp.header("WWW-Authenticate").orEmpty()
                    val detail = when {
                        wwwAuth.startsWith("Digest", ignoreCase = true) ->
                            "服务端要求 Digest 鉴权（当前仅支持 Basic 鉴权）"
                        else ->
                            "请检查账号与应用密码是否正确（坚果云需使用「第三方应用密码」而非登录密码）"
                    }
                    error("鉴权失败 (HTTP 401)：$detail")
                } else {
                    error("鉴权或连接失败 (HTTP $code)")
                }
            }
        }
    }

    /** 将当前所选备份条目打包为 ZIP 上传到 WebDAV（PUT）。 */
    suspend fun uploadToWebDav(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
        options: BackupExportOptions = BackupExportOptions(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavFileUrl(baseUrl, fileName)
            val payload = exportBackupZipBytes(options)
            val client = webDavClient(user, pass)
            val body = payload.toRequestBody("application/zip".toMediaType())
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .put(body)
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful || resp.code == 201 || resp.code == 204) {
                    val kb = payload.size / 1024.0
                    val uidTag = cookieJar.getMemberId()?.let { " · UID $it" }.orEmpty()
                    "上传成功 (${String.format("%.1f", kb)} KB$uidTag · HTTP ${resp.code})"
                } else {
                    error("上传失败 (HTTP ${resp.code})")
                }
            }
        }
    }

    /** 从 WebDAV 下载原始备份字节流（兼容新版 .zip 与旧版 .json）。 */
    suspend fun downloadWebDavBytes(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = buildWebDavFileUrl(baseUrl, fileName)
            val client = webDavClient(user, pass)
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .get()
            authHeader(user, pass)?.let { reqBuilder.header("Authorization", it) }

            val bytes = client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("下载失败 (HTTP ${resp.code})")
                resp.body?.bytes() ?: ByteArray(0)
            }
            require(bytes.isNotEmpty()) { "云端备份文件为空" }
            bytes
        }
    }

    /** 兼容旧调用：从 WebDAV 下载原始 JSON 文本。 */
    suspend fun downloadWebDavRawJson(
        baseUrl: String,
        user: String,
        pass: String,
        fileName: String,
    ): Result<String> = downloadWebDavBytes(baseUrl, user, pass, fileName).map { it.toString(Charsets.UTF_8) }
}
