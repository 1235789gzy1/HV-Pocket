package com.hentaiverse.app.core.ui

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

fun Context.localizedContext(
    language: String,
    configuration: Configuration = resources.configuration,
): Context {
    val locale = if (language == "en") Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
    val localizedConfiguration = Configuration(configuration).apply { setLocale(locale) }
    return createConfigurationContext(localizedConfiguration)
}
