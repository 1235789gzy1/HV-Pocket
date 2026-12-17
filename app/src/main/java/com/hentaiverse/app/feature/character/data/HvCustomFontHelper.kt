package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.network.HvHttpClient
import org.jsoup.nodes.Document
import javax.inject.Inject
import javax.inject.Singleton

/**
 * HV「Use Custom Font（自定义字体）」检测与一键开启工具：
 *
 * 未开启自定义字体时，HV 服务端会使用原版像素位图字体引擎（.f2b/.f4b 等 CSS 雪碧图），
 * 页面 HTML 中缺少纯文本，导致竞技场/浴血擂台/角色等界面无法解析。
 * 本工具拉取用户当前游戏设置页，仅勾选 `fontlocal` 并填入通用默认字体（保留其余所有设置不动）。
 */
@Singleton
class HvCustomFontHelper @Inject constructor(
    private val httpClient: HvHttpClient,
    private val subPagesParser: CharacterSubPagesParser,
) {
    /** 检查当前世界账号是否已开启 Use Custom Font；未登录或请求失败时返回 failure。 */
    suspend fun checkCustomFontEnabled(): Result<Boolean> {
        val res = httpClient.get(SETTINGS_URL)
        if (!res.isSuccess) return Result.failure(IllegalStateException(res.errorMessage ?: "HTTP ${res.statusCode}"))
        val parsed = subPagesParser.parseSettings(res.body)
        if (!parsed.isLoggedIn) return Result.failure(IllegalStateException("Not logged in"))
        return Result.success(parsed.useCustomFont)
    }

    /** 一键开启 Use Custom Font（保留用户原本的所有其他游戏设置不变）。 */
    suspend fun enableCustomFont(): Result<Unit> {
        val getRes = httpClient.get(SETTINGS_URL)
        if (!getRes.isSuccess) {
            return Result.failure(IllegalStateException(getRes.errorMessage ?: "HTTP ${getRes.statusCode}"))
        }
        val parsed = subPagesParser.parseSettings(getRes.body)
        if (!parsed.isLoggedIn) return Result.failure(IllegalStateException("Not logged in"))
        if (parsed.useCustomFont) return Result.success(Unit)

        val form = LinkedHashMap(parsed.rawFormDefaults)
        form["fontlocal"] = "on"
        if (form["fontface"].isNullOrBlank()) form["fontface"] = DEFAULT_FONT_FACE
        if (form["fontsize"].isNullOrBlank()) form["fontsize"] = DEFAULT_FONT_SIZE
        if (form["fontwght"].isNullOrBlank()) form["fontwght"] = DEFAULT_FONT_WEIGHT
        form["submit"] = "Apply Changes"

        val postRes = httpClient.postForm(SETTINGS_URL, form)
        if (!postRes.isSuccess) {
            return Result.failure(IllegalStateException(postRes.errorMessage ?: "HTTP ${postRes.statusCode}"))
        }
        val after = subPagesParser.parseSettings(postRes.body)
        return if (after.isLoggedIn && after.useCustomFont) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(after.serverMessage ?: "Enable custom font failed"))
        }
    }

    companion object {
        const val SETTINGS_URL = "https://hentaiverse.org/?s=Character&ss=se"
        const val DEFAULT_FONT_FACE = "sans-serif"
        const val DEFAULT_FONT_SIZE = "10"
        const val DEFAULT_FONT_WEIGHT = "bold"

        /**
         * 判断 HTML DOM 是否使用了 HV 原版位图字体引擎（.f2b/.f4b 等雪碧图 div）。
         * 当用户未勾选 Use Custom Font 时，页面里会出现大量此类元素且自身无纯文本。
         */
        fun isBitmapFontDom(doc: Document): Boolean {
            val spriteNodes = doc.select(".f1b, .f1r, .f1a, .f2b, .f2r, .f2a, .f3b, .f3r, .f3a, .f4b, .f4r, .f4a")
            if (spriteNodes.isEmpty()) return false
            // 若存在至少 3 个无文本的位图字体容器，基本可确认未开启自定义字体
            val emptyCount = spriteNodes.count { it.text().isBlank() }
            return emptyCount >= 3
        }
    }
}
