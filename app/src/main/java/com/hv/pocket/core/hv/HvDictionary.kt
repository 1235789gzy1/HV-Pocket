package com.hv.pocket.core.hv

import com.hv.pocket.core.hv.i18n.EquipmentDictZh
import com.hv.pocket.core.hv.i18n.EquipmentNameTranslator
import com.hv.pocket.core.hv.i18n.ItemDictZh
import com.hv.pocket.core.hv.i18n.UiPhraseDictZh
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Central HentaiVerse terminology dictionary facade.
 *
 * 词库已按领域解耦到 `com.hv.pocket.core.hv.i18n` 包下的纯 Kotlin 静态表（零 I/O、按需 lazy 索引）：
 *  - 物品名与说明：[ItemDictZh]
 *  - 装备组件与术语：[EquipmentDictZh] + [EquipmentNameTranslator]
 *  - 网页通用 UI 短语：[UiPhraseDictZh]
 *  - App 界面静态文案：`app/src/main/res/values-zh/` 目录下的 XML 资源
 *
 * All functions return the ORIGINAL text when the language is not Chinese or when no translation
 * is known. Never use translated text as a key for requests, prices or statistics.
 */
object HvDictionary {

    fun isZh(language: String): Boolean = when {
        language.startsWith("zh", ignoreCase = true) -> true
        language.equals("system", ignoreCase = true) || language.isBlank() ->
            java.util.Locale.getDefault().language.startsWith("zh", ignoreCase = true)
        else -> false
    }

    /** 查询奖杯 / 分级礼券的献祭等级（T2~T10），非奖杯返回 null。 */
    fun trophyTier(name: String): Int? {
        val trimmed = name.trim()
            .replace("&#039;", "'")
            .replace("&amp;", "&")
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        ItemDictZh.trophyTiers[lower]?.let { return it }
        ItemDictZh.trophyTiersNoSpace[lower.replace(" ", "")]?.let { return it }
        if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
            ItemDictZh.trophyTiers[lower.dropLast(1)]?.let { return it }
        }
        return null
    }

    /** 翻译物品名，若为奖杯/分级礼券则附带 `[T2]`~`[T10]` 等级标注。 */
    fun itemWithTrophyTier(name: String, language: String): String {
        val base = item(name, language)
        val tier = trophyTier(name) ?: return base
        return "$base [T$tier]"
    }

    /** Translate an item name (consumables, materials, trophies, artifacts, figurines, tokens, crystals...). */
    fun item(name: String, language: String): String {
        if (!isZh(language)) return name
        val trimmed = name.trim()
            .replace("&#039;", "'")
            .replace("&amp;", "&")
        if (trimmed.isEmpty()) return name
        val lower = trimmed.lowercase(Locale.ROOT)
        ItemDictZh.itemsLower[lower]?.let { return it }
        ItemDictZh.itemsNoSpace[lower.replace(" ", "")]?.let { return it }
        if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
            ItemDictZh.itemsLower[lower.dropLast(1)]?.let { return it }
        }
        // Compound event artifact patterns (e.g. "Bunny Girl: ...", "... - Final Edition", "Easter Egg S")
        if (lower.startsWith("bunny girl:")) {
            val part = trimmed.substringAfter(":").trim()
            val partZh = ItemDictZh.itemsLower[part.lowercase(Locale.ROOT)] ?: part
            return "兔女郎装扮：$partZh"
        }
        if (lower.endsWith("final edition")) {
            val base = trimmed.replace(Regex("""[\s\-:(]*Final Edition\)?$""", RegexOption.IGNORE_CASE), "").trim()
            val baseZh = ItemDictZh.itemsLower[base.lowercase(Locale.ROOT)] ?: base
            return "${baseZh}·终极版"
        }
        if (lower.startsWith("easter egg ") && trimmed.length == "Easter Egg X".length) {
            val letter = trimmed.last().uppercaseChar()
            return "复活节彩蛋 $letter"
        }
        return name
    }

    private val embeddedItemRegex: Regex by lazy {
        val alternation = ItemDictZh.items.keys
            .filter { it.length >= 3 }
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        Regex("""(?<![A-Za-z])(?:$alternation)(?:s)?(?![A-Za-z])""", RegexOption.IGNORE_CASE)
    }

    /**
     * 翻译任意英文句子中内嵌的 HV 物品名（如交易市场账户记录中的 `"Order 12345 (Health Draught)"`、
     * `"Purchased 10x Soul Fragments for 5,000 Credits"` 等），支持复数 `s` 形态。
     */
    fun translateEmbeddedItems(text: String, language: String): String {
        if (!isZh(language) || text.isBlank()) return text
        return embeddedItemRegex.replace(text) { m ->
            val raw = m.value
            val translated = item(raw, language)
            if (translated != raw) translated else raw
        }
    }

    /** Translate HV Snowflake Shrine reward message lines into Chinese. */
    fun shrineRewardMessage(raw: String, language: String): String {
        if (!isZh(language) || raw.isBlank()) return raw
        var out = raw
            .replace("Snowflake has blessed you with an item:", "雪花女神赐予了你一件物品：", ignoreCase = true)
            .replace("Snowflake has blessed you with an item!", "雪花女神赐予了你一件物品！", ignoreCase = true)
            .replace("Snowflake has blessed you with an item", "雪花女神赐予了你一件物品", ignoreCase = true)
            .replace("Snowflake has blessed you with", "雪花女神赐予了你", ignoreCase = true)
            .replace("Your equipment inventory is full!", "装备栏已满！", ignoreCase = true)
            .replace("Your equipment inventory is full.", "装备栏已满。", ignoreCase = true)
            .replace("Your equipment inventory is full", "装备栏已满", ignoreCase = true)
            .replace("Salvaged it for", "已自动分解获得", ignoreCase = true)
            .replace("Sold the remains for", "已自动出售残骸获得", ignoreCase = true)
            .replace("Sold it for", "已自动出售，获得", ignoreCase = true)
            .replace(Regex("""(\d[\d,]*)\s+credits""", RegexOption.IGNORE_CASE), "$1 C")
            .replace("Hit Space Bar to offer another item like this.", "", ignoreCase = true)
            .replace("You gain a permanent", "你获得了永久", ignoreCase = true)
            .replace("bonus to", "加成：", ignoreCase = true)
            .replace("Strength", "力量")
            .replace("Dexterity", "灵巧")
            .replace("Agility", "敏捷")
            .replace("Endurance", "体质")
            .replace("Intelligence", "智力")
            .replace("Wisdom", "智慧")
        // Translate any item names inside "Nx Item Name" segments
        out = Regex("""(\d+x\s+)([A-Za-z][A-Za-z0-9'\-\s]+)""").replace(out) { m ->
            val prefix = m.groupValues[1]
            val itemName = m.groupValues[2].trim()
            val zh = item(itemName, language)
            if (zh != itemName) "$prefix$zh" else m.value
        }
        return out.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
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
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return name
        EquipmentNameTranslator.translate(trimmed)?.let { return it }
        // 规则条件里常常只存一个孤立的前缀/后缀词（如 "Tempestuous"、"of the Fleet"），
        // 完整装备名翻译器不会处理这种单词，这里补上词表查询。
        return equipmentAffix(trimmed) ?: name
    }

    /**
     * 单个装备前缀/后缀词翻译（条件判断引擎预览与详情使用）。
     * 未收录、或本身就是中文时返回 null，由调用方决定回退。
     */
    fun equipmentAffix(raw: String, language: String = "zh"): String? {
        if (!isZh(language)) return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        EquipmentDictZh.prefixes[lower]?.let { return it }
        EquipmentDictZh.suffixes[lower]?.let { return it }
        for (prefix in listOf("of the ", "of ")) {
            if (lower.startsWith(prefix)) {
                EquipmentDictZh.suffixes[lower.removePrefix(prefix)]?.let { return it }
            }
        }
        return null
    }

    /** Translate an equipment stat / category / status term (e.g. "Attack Damage", "Soulbound", "One-Handed"). */
    fun equipTerm(term: String, language: String): String {
        if (!isZh(language)) return term
        val trimmed = term.trim()
        if (trimmed.isEmpty()) return term
        EquipmentDictZh.terms[trimmed]?.let { return it }
        EquipmentDictZh.termsLower[trimmed.lowercase(Locale.ROOT)]?.let { return it }
        // 组合词回退：装备属性里大量出现「伤害类型 + 属性」的写法，
        // 例如 "Crushing Mitigation"、"Void Damage"、"Fire Accuracy"。
        return compositeEquipTerm(trimmed) ?: term
    }

    /** 组合属性的后缀（按长度降序匹配，避免 "Critical Chance" 被 "Crit Chance" 抢先）。 */
    private val compositeEquipSuffixes = listOf(
        "Critical Chance", "Crit Chance", "Mitigation", "Accuracy", "Damage",
        "Speed", "Resist", "Bonus",
    )

    private fun compositeEquipTerm(term: String): String? {
        val lower = term.lowercase(Locale.ROOT)
        for (suffix in compositeEquipSuffixes) {
            val suffixLower = suffix.lowercase(Locale.ROOT)
            if (lower.length <= suffixLower.length || !lower.endsWith(suffixLower)) continue
            val head = term.dropLast(suffix.length).trim()
            if (head.isEmpty()) continue
            val headZh = EquipmentDictZh.terms[head]
                ?: EquipmentDictZh.termsLower[head.lowercase(Locale.ROOT)]
                ?: continue
            val suffixZh = EquipmentDictZh.terms[suffix]
                ?: EquipmentDictZh.termsLower[suffixLower]
                ?: continue
            return headZh + suffixZh
        }
        return null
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
