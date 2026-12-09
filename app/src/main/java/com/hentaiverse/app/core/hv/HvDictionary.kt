package com.hentaiverse.app.core.hv

import com.hentaiverse.app.core.hv.i18n.EquipmentDictZh
import com.hentaiverse.app.core.hv.i18n.EquipmentNameTranslator
import com.hentaiverse.app.core.hv.i18n.ItemDictZh
import com.hentaiverse.app.core.hv.i18n.UiPhraseDictZh
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Central HentaiVerse terminology dictionary facade.
 *
 * 词库已按领域解耦到 `com.hentaiverse.app.core.hv.i18n` 包下的纯 Kotlin 静态表（零 I/O、按需 lazy 索引）：
 *  - 物品名与说明：[ItemDictZh]
 *  - 装备组件与术语：[EquipmentDictZh] + [EquipmentNameTranslator]
 *  - 网页通用 UI 短语：[UiPhraseDictZh]
 *  - App 界面静态文案：`app/src/main/res/values-zh/` 目录下的 XML 资源
 *
 * All functions return the ORIGINAL text when the language is not Chinese or when no translation
 * is known. Never use translated text as a key for requests, prices or statistics.
 */
object HvDictionary {

    fun isZh(language: String): Boolean = language.startsWith("zh", ignoreCase = true)

    /** Translate an item name (consumables, materials, trophies, artifacts, figurines, tokens, crystals...). */
    fun item(name: String, language: String): String {
        if (!isZh(language)) return name
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return name
        val lower = trimmed.lowercase(Locale.ROOT)
        ItemDictZh.itemsLower[lower]?.let { return it }
        ItemDictZh.itemsNoSpace[lower.replace(" ", "")]?.let { return it }
        if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
            ItemDictZh.itemsLower[lower.dropLast(1)]?.let { return it }
        }
        return name
    }

    /** Restore canonical spaced English item name from space-stripped bitmap text (e.g. `"HealthDraught"` -> `"Health Draught"`). */
    fun restoreCanonicalItemName(noSpaceRaw: String): String {
        val key = noSpaceRaw.trim().lowercase(Locale.ROOT).replace(" ", "")
        return ItemDictZh.canonicalNameByNoSpace[key] ?: noSpaceRaw
    }

    /** Item functional description (consumables, scrolls, infusions, crystals, materials, artifacts...). */
    fun itemDescription(name: String, language: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        val pair = ItemDictZh.descriptions[lower]
            ?: if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
                ItemDictZh.descriptions[lower.dropLast(1)]
            } else null
        return pair?.let { (zh, en) -> if (isZh(language)) zh else en }
    }

    /** Returns true if [name] matches a HentaiVerse equipment name (and is not a regular item). */
    fun isEquipmentName(name: String): Boolean = EquipmentNameTranslator.isEquipmentName(name)

    /**
     * Translate a full equipment name such as
     * "Legendary Tempestuous Redwood Staff of Destruction" by composing quality / prefix /
     * material / type / slot / suffix words.
     */
    fun equipment(name: String, language: String): String {
        if (!isZh(language)) return name
        return EquipmentNameTranslator.translate(name.trim()) ?: name
    }

    /** Translate an equipment stat / category / status term (e.g. "Attack Damage", "Soulbound", "One-Handed"). */
    fun equipTerm(term: String, language: String): String {
        if (!isZh(language)) return term
        val trimmed = term.trim()
        return EquipmentDictZh.terms[trimmed]
            ?: EquipmentDictZh.termsLower[trimmed.lowercase(Locale.ROOT)]
            ?: term
    }

    /** Translate a generic HV UI phrase (page headings, buttons, column titles). */
    fun text(raw: String, language: String): String {
        if (!isZh(language)) return raw
        val trimmed = raw.trim()
        return UiPhraseDictZh.phrases[trimmed]
            ?: UiPhraseDictZh.phrasesLower[trimmed.lowercase(Locale.ROOT)]
            ?: raw
    }

    /** Format an integer Credit value with thousands separators (e.g. `1,234,567`). */
    fun formatCredits(value: Long): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)

    /** Format a floating-point Credit value with thousands separators, omitting decimals when integral. */
    fun formatCredits(value: Double): String {
        val rounded = value.roundToLong()
        return if (abs(value - rounded.toDouble()) < 0.005) {
            NumberFormat.getIntegerInstance(Locale.US).format(rounded)
        } else {
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 2
            }.format(value)
        }
    }
}
