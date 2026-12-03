package com.hentaiverse.app.core.hv

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Central HentaiVerse terminology dictionary (items, equipment names, equipment stats, generic UI phrases).
 *
 * All functions take the UI language (`"zh"` / `"en"`, normally
 * `LocalConfiguration.current.locales[0].language`) and return the ORIGINAL text when the language
 * is not Chinese or when no translation is known. Never use translated text as a key for requests,
 * prices or statistics — always keep the English original for logic.
 *
 * Data source: `tools/参考脚本/Hentaiverse 汉化.user.js` and `HV Utils 汉化.user.js`.
 * The data tables live in [HvDictionaryData].
 */
object HvDictionary {

    fun isZh(language: String): Boolean = language.startsWith("zh", ignoreCase = true)

    /** Translate an item name (consumables, materials, trophies, artifacts, figurines, tokens, crystals...). */
    fun item(name: String, language: String): String {
        if (!isZh(language)) return name
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return name
        val lower = trimmed.lowercase(Locale.ROOT)
        HvDictionaryData.itemsLower[lower]?.let { return it }
        HvDictionaryData.itemsNoSpace[lower.replace(" ", "")]?.let { return it }
        if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
            HvDictionaryData.itemsLower[lower.dropLast(1)]?.let { return it }
        }
        return name
    }

    /**
     * Item functional description (consumables, scrolls, infusions, crystals, materials, artifacts...).
     * Sourced from `tools/参考脚本/Hentaiverse 汉化.user.js`.
     */
    fun itemDescription(name: String, language: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        val pair = ITEM_DESCRIPTIONS[lower]
            ?: if (lower.endsWith("s") && !lower.endsWith("ss") && lower.length > 2) {
                ITEM_DESCRIPTIONS[lower.dropLast(1)]
            } else null
        return pair?.let { (zh, en) -> if (isZh(language)) zh else en }
    }

    private val ITEM_DESCRIPTIONS: Map<String, Pair<String, String>> = mapOf(
        // 消耗品（恢复类）
        "health draught" to (
            "持续回复一定量的生命，持续50回合。" to
                "Provides a long-lasting health restoration effect (50 turns)."
            ),
        "health potion" to (
            "立刻回复大量的生命。" to
                "Instantly restores a large amount of health."
            ),
        "health elixir" to (
            "生命值全满，并持续回复一定量的生命，持续100回合。" to
                "Fully restores health, and grants a long-lasting health restoration effect (100 turns)."
            ),
        "mana draught" to (
            "持续回复一定量的魔力值，持续50回合。" to
                "Provides a long-lasting mana restoration effect (50 turns)."
            ),
        "mana potion" to (
            "立刻回复一定量的魔力值。" to
                "Instantly restores a moderate amount of mana."
            ),
        "mana elixir" to (
            "魔力值全满，并持续回复一定量的魔力值，持续100回合。" to
                "Fully restores mana, and grants a long-lasting mana restoration effect (100 turns)."
            ),
        "spirit draught" to (
            "持续回复一定量的灵力值，持续50回合。" to
                "Provides a long-lasting spirit restoration effect (50 turns)."
            ),
        "spirit potion" to (
            "立刻回复一定量的灵力值。" to
                "Instantly restores a moderate amount of spirit."
            ),
        "spirit elixir" to (
            "灵力值全满，并持续回复一定量的灵力值，持续100回合。" to
                "Fully restores spirit, and grants a long-lasting spirit restoration effect (100 turns)."
            ),
        "last elixir" to (
            "生命、魔力、灵力全满，并同时产生三种饮剂的效果，持续100回合。" to
                "Fully restores all vitals, and grants long-lasting restoration effects (100 turns)."
            ),
        "energy drink" to (
            "恢复10点体力（上限99）；战斗中使用另附带10回合每回合+10%灵力与斗气。" to
                "Restores 10 Stamina (max 99); in battle also boosts Overcharge & Spirit by 10% for 10 turns."
            ),
        "caffeinated candy" to (
            "恢复5点体力（上限99）；战斗中使用另附带5回合每回合+10%灵力与斗气。" to
                "Restores 5 Stamina (max 99); in battle also boosts Overcharge & Spirit by 10% for 5 turns."
            ),
        "flower vase" to (
            "持续50回合大幅提升攻击/魔法伤害、命中、暴击、回避与抵抗率。" to
                "Greatly boosts attack/magic damage, accuracy, crit, evade, and resist for 50 turns."
            ),
        "bubble-gum" to (
            "持续50回合攻击和魔法伤害提升100%，必定命中且必定暴击。" to
                "Boosts attack and magic damage by 100% with guaranteed hits and crits for 50 turns."
            ),
        // 元素魔药
        "infusion of flames" to (
            "获得 +25% 火焰抗性与 +25% 额外火焰魔法伤害，持续50回合。" to
                "+25% Fire resistance and +25% Fire magic damage for 50 turns."
            ),
        "infusion of frost" to (
            "获得 +25% 冰冷抗性与 +25% 额外冰冷魔法伤害，持续50回合。" to
                "+25% Cold resistance and +25% Cold magic damage for 50 turns."
            ),
        "infusion of lightning" to (
            "获得 +25% 闪电抗性与 +25% 额外闪电魔法伤害，持续50回合。" to
                "+25% Elec resistance and +25% Elec magic damage for 50 turns."
            ),
        "infusion of storms" to (
            "获得 +25% 疾风抗性与 +25% 额外疾风魔法伤害，持续50回合。" to
                "+25% Wind resistance and +25% Wind magic damage for 50 turns."
            ),
        "infusion of divinity" to (
            "获得 +25% 神圣抗性与 +25% 额外神圣魔法伤害，持续50回合。" to
                "+25% Holy resistance and +25% Holy magic damage for 50 turns."
            ),
        "infusion of darkness" to (
            "获得 +25% 黑暗抗性与 +25% 额外黑暗魔法伤害，持续50回合。" to
                "+25% Dark resistance and +25% Dark magic damage for 50 turns."
            ),
        // 卷轴
        "scroll of swiftness" to (
            "使用后产生加速（60%加速）效果，持续100回合。" to
                "Grants the Haste effect (100 turns)."
            ),
        "scroll of protection" to (
            "使用后产生保护（50%减伤）效果，持续100回合。" to
                "Grants the Protection effect (100 turns)."
            ),
        "scroll of the avatar" to (
            "使用后产生加速和保护效果，持续200回合。" to
                "Grants Haste and Protection with twice the normal duration (200 turns)."
            ),
        "scroll of absorption" to (
            "使用后获得吸收（100%触发）效果，持续100回合。" to
                "Grants the Absorb effect (100 turns)."
            ),
        "scroll of shadows" to (
            "使用后产生暗影面纱（提升25%回避值）效果，持续100回合。" to
                "Grants the Shadow Veil effect (100 turns)."
            ),
        "scroll of life" to (
            "使用后产生生命火花（受到致命伤害后消耗25%基础SP并以50%最大生命复活）效果，持续100回合。" to
                "Grants the Spark of Life effect (100 turns)."
            ),
        "scroll of the gods" to (
            "同时产生吸收、暗影面纱与生命火花效果，持续200回合。" to
                "Grants Absorb, Shadow Veil, and Spark of Life with twice the normal duration (200 turns)."
            ),
        // 怪物实验室用品
        "monster cuisine" to (
            "高级怪物食物，在怪物实验室喂养怪物以大幅降低饥饿度。" to
                "Fine monster food used in the Monster Lab to reduce hunger."
            ),
        "monster chow" to (
            "基础怪物食物，在怪物实验室喂养怪物以降低饥饿度。" to
                "Basic monster food used in the Monster Lab to reduce hunger."
            ),
        "happy pills" to (
            "在怪物实验室使用以提升怪物心情（Morale）。" to
                "Used in the Monster Lab to boost monster Morale."
            ),
        "chaos token" to (
            "用于怪物实验室解锁新槽位及进行令牌加点（寻宝/潜力等）。" to
                "Used in the Monster Lab to unlock slots and upgrade token stats."
            ),
        // 常见水晶
        "crystal of vigor" to ("在怪物实验室融合以提升怪物力量。" to "Fuse with a monster to increase Strength."),
        "crystal of finesse" to ("在怪物实验室融合以提升怪物灵巧。" to "Fuse with a monster to increase Dexterity."),
        "crystal of swiftness" to ("在怪物实验室融合以提升怪物敏捷。" to "Fuse with a monster to increase Agility."),
        "crystal of fortitude" to ("在怪物实验室融合以提升怪物耐力。" to "Fuse with a monster to increase Endurance."),
        "crystal of cunning" to ("在怪物实验室融合以提升怪物智力。" to "Fuse with a monster to increase Intelligence."),
        "crystal of knowledge" to ("在怪物实验室融合以提升怪物智慧。" to "Fuse with a monster to increase Wisdom."),
        "crystal of flames" to ("在怪物实验室融合以提升怪物火焰抗性。" to "Fuse with a monster to increase Fire Resistance."),
        "crystal of frost" to ("在怪物实验室融合以提升怪物冰冷抗性。" to "Fuse with a monster to increase Cold Resistance."),
        "crystal of lightning" to ("在怪物实验室融合以提升怪物闪电抗性。" to "Fuse with a monster to increase Electrical Resistance."),
        "crystal of tempest" to ("在怪物实验室融合以提升怪物疾风抗性。" to "Fuse with a monster to increase Wind Resistance."),
        "crystal of devotion" to ("在怪物实验室融合以提升怪物神圣抗性。" to "Fuse with a monster to increase Holy Resistance."),
        "crystal of corruption" to ("在怪物实验室融合以提升怪物黑暗抗性。" to "Fuse with a monster to increase Dark Resistance."),
        // 圣遗物与强化材料
        "precursor artifact" to (
            "古代文明技术结晶，在雪花祭坛献祭可获得材料与货币奖励。" to
                "An ancient artifact. Hand in at the Shrine of Snowflake for materials & credits."
            ),
        "catalyst" to (
            "用于锻造坊升级与修复装备的催化剂，每次使用消耗一个。" to
                "Catalytic substance required for upgrading and repairing equipment in the forge."
            ),
        "soul fragment" to (
            "在锻造坊中用于将装备永久灵魂绑定，使其随等级成长。" to
                "Used in the forge to permanently soulbind an equipment piece so it levels with you."
            ),
        "scrap cloth" to ("零碎布料，用于修复布甲类装备。" to "Scrap cloth used to repair equipment."),
        "scrap leather" to ("零碎皮革，用于修复轻甲类装备。" to "Scrap leather used to repair equipment."),
        "scrap metal" to ("零碎金属，用于修复重甲与武器。" to "Scrap metal used to repair equipment."),
        "scrap wood" to ("零碎木材，用于修复法杖与盾牌。" to "Scrap wood used to repair equipment."),
        "energy cell" to (
            "充斥奥术能量的圆柱体，用于为护身符与先进装备供电。" to
                "Filled with magitech energy; used to power charms and advanced equipment."
            ),
    )

    /** Returns true if [name] matches a HentaiVerse equipment name (and is not a regular item). */
    fun isEquipmentName(name: String): Boolean = HvDictionaryData.isEquipmentName(name)

    /**
     * Translate a full equipment name such as
     * "Legendary Tempestuous Redwood Staff of Destruction" by composing quality / prefix /
     * material / type / slot / suffix words.
     */
    fun equipment(name: String, language: String): String {
        if (!isZh(language)) return name
        return HvDictionaryData.translateEquipmentName(name.trim()) ?: name
    }

    /** Translate an equipment stat / category / status term (e.g. "Attack Damage", "Soulbound", "One-Handed"). */
    fun equipTerm(term: String, language: String): String {
        if (!isZh(language)) return term
        val trimmed = term.trim()
        return HvDictionaryData.equipTerms[trimmed]
            ?: HvDictionaryData.equipTermsLower[trimmed.lowercase(Locale.ROOT)]
            ?: term
    }

    /** Translate a generic HV UI phrase (page headings, buttons, column titles). */
    fun text(raw: String, language: String): String {
        if (!isZh(language)) return raw
        val trimmed = raw.trim()
        return HvDictionaryData.uiPhrases[trimmed]
            ?: HvDictionaryData.uiPhrasesLower[trimmed.lowercase(Locale.ROOT)]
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
