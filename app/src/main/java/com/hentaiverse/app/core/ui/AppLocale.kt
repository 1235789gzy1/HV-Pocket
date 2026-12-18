package com.hentaiverse.app.core.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

/**
 * 将 APP 语言偏好（"system" / "zh" / "en"）解析为实际生效语言代码（"zh" 或 "en"）。
 * 跟随系统时读取系统默认 Locale（非 Compose 覆盖后的 Locale），中文环境走简体中文，其余走英文。
 */
fun resolveEffectiveLanguage(language: String): String = when (language.lowercase(Locale.ROOT)) {
    "en" -> "en"
    "zh" -> "zh"
    else -> {
        val sysLang = runCatching {
            Resources.getSystem().configuration.locales[0]?.language
        }.getOrNull().orEmpty().ifBlank { Locale.getDefault().language }
        if (sysLang.startsWith("zh", ignoreCase = true)) "zh" else "en"
    }
}

fun Context.localizedContext(
    language: String,
    configuration: Configuration = resources.configuration,
): Context {
    val effective = resolveEffectiveLanguage(language)
    val locale = if (effective == "en") Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
    val localizedConfiguration = Configuration(configuration).apply { setLocale(locale) }
    return createConfigurationContext(localizedConfiguration)
}
