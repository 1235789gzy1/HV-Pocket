package com.hv.pocket.feature.settings.data

import com.hv.pocket.BuildConfig
import com.hv.pocket.core.network.HvHttpClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class AppReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val isPrerelease: Boolean,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

@Singleton
class AppUpdateChecker @Inject constructor(
    private val httpClient: HvHttpClient,
) {
    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
        includePrerelease: Boolean = false,
    ): UpdateCheckResult {
        val res = httpClient.get(RELEASES_API_URL)
        if (!res.isSuccess) {
            return UpdateCheckResult.Error(res.errorMessage ?: "HTTP ${res.statusCode}")
        }
        val latest = parseLatestRelease(res.body, includePrerelease = includePrerelease)
            ?: return UpdateCheckResult.UpToDate(currentVersion = currentVersion, latestTag = null)
        return if (compareVersions(latest.tagName, currentVersion) > 0) {
            UpdateCheckResult.UpdateAvailable(latest)
        } else {
            UpdateCheckResult.UpToDate(currentVersion = currentVersion, latestTag = latest.tagName)
        }
    }

    companion object {
        const val GITHUB_REPO_URL = "https://github.com/1235789gzy1/HV-Pocket"
        const val RELEASES_API_URL = "https://api.github.com/repos/1235789gzy1/HV-Pocket/releases?per_page=10"

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * 从 GitHub Releases API 响应中解析符合通道要求的最新一条非草稿发行版：
         * - [includePrerelease] = false（稳定版通道）：仅返回正式版（prerelease == false）；
         * - [includePrerelease] = true（测试版通道）：同时考虑正式版与 Beta 预发布版，按语义化版本号取最高。
         */
        fun parseLatestRelease(body: String, includePrerelease: Boolean = true): AppReleaseInfo? {
            val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return null
            val array = root as? JsonArray ?: return null
            val candidates = array.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val isDraft = obj["draft"]?.jsonPrimitive?.booleanOrNull == true
                if (isDraft) return@mapNotNull null
                val isPrerelease = obj["prerelease"]?.jsonPrimitive?.booleanOrNull == true
                if (!includePrerelease && isPrerelease) return@mapNotNull null

                val tagName = obj["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (tagName.isBlank()) return@mapNotNull null
                val title = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { tagName }
                val notes = obj["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    .ifBlank { "$GITHUB_REPO_URL/releases/tag/$tagName" }
                val assets = obj["assets"]?.jsonArray.orEmpty()
                val apkUrls = assets.mapNotNull { asset ->
                    val a = asset as? JsonObject ?: return@mapNotNull null
                    val name = a["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val url = a["browser_download_url"]?.jsonPrimitive?.contentOrNull
                    if (name.endsWith(".apk", ignoreCase = true) && !url.isNullOrBlank()) name to url else null
                }
                val preferredApk = apkUrls.firstOrNull { (name, _) ->
                    name.contains("release", ignoreCase = true) &&
                        !name.contains("unsigned", ignoreCase = true) &&
                        !name.contains("debug", ignoreCase = true)
                }?.second
                    ?: apkUrls.firstOrNull { (name, _) ->
                        !name.contains("debug", ignoreCase = true) &&
                            !name.contains("unsigned", ignoreCase = true)
                    }?.second
                    ?: apkUrls.firstOrNull { (name, _) ->
                        name.contains("release", ignoreCase = true)
                    }?.second
                    ?: apkUrls.firstOrNull()?.second

                AppReleaseInfo(
                    tagName = tagName,
                    title = title,
                    notes = notes,
                    htmlUrl = htmlUrl,
                    apkDownloadUrl = preferredApk,
                    isPrerelease = isPrerelease,
                )
            }
            return candidates.maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
        }

        /**
         * 语义化版本比较（支持 `v0.3.0-beta1` / `0.3.0-beta.2` / `0.3.0`）。
         * 返回 >0 表示 remote 新于 current，0 表示相同，<0 表示更旧。
         */
        fun compareVersions(remote: String, current: String): Int {
            val r = parseVersion(remote)
            val c = parseVersion(current)
            val maxCore = maxOf(r.core.size, c.core.size)
            for (i in 0 until maxCore) {
                val rv = r.core.getOrElse(i) { 0 }
                val cv = c.core.getOrElse(i) { 0 }
                if (rv != cv) return rv.compareTo(cv)
            }
            // 同主版本号时：正式版 > 预发布版（rc > beta > alpha）
            if (r.preRank != c.preRank) return r.preRank.compareTo(c.preRank)
            return r.preNum.compareTo(c.preNum)
        }

        private data class ParsedVersion(
            val core: List<Int>,
            val preRank: Int, // 3 = stable, 2 = rc, 1 = beta, 0 = alpha/other
            val preNum: Int,
        )

        private fun parseVersion(raw: String): ParsedVersion {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            val parts = cleaned.split('-', limit = 2)
            val core = parts[0].split('.').map { it.toIntOrNull() ?: 0 }
            val pre = parts.getOrNull(1)?.lowercase().orEmpty()
            if (pre.isBlank()) return ParsedVersion(core, preRank = 3, preNum = Int.MAX_VALUE)
            val rank = when {
                pre.startsWith("rc") -> 2
                pre.startsWith("beta") -> 1
                else -> 0
            }
            val num = Regex("""(\d+)""").find(pre)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            return ParsedVersion(core, preRank = rank, preNum = num)
        }
    }
}
