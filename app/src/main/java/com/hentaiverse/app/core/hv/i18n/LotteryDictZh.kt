package com.hentaiverse.app.core.hv.i18n

import com.hentaiverse.app.core.hv.HvDictionary

/**
 * 武器/防具彩票界面 (?s=Bazaar&ss=lt / ss=la) 专用汉化工具。
 */
object LotteryDictZh {

    private val monthMap = mapOf(
        "january" to "1",
        "february" to "2",
        "march" to "3",
        "april" to "4",
        "may" to "5",
        "june" to "6",
        "july" to "7",
        "august" to "8",
        "september" to "9",
        "october" to "10",
        "november" to "11",
        "december" to "12",
    )

    /** "Grand Prize for November 20th:" -> "11月20日 特等奖" */
    fun headerTitle(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        val m = Regex("""Grand Prize for\s+([A-Za-z]+)\s+(\d+)(?:st|nd|rd|th)?\s*:?""", RegexOption.IGNORE_CASE)
            .find(raw.trim())
        if (m != null) {
            val month = monthMap[m.groupValues[1].lowercase()] ?: m.groupValues[1]
            val day = m.groupValues[2]
            return "${month}月${day}日 特等奖"
        }
        return raw
            .replace("Grand Prize", "特等奖", ignoreCase = true)
            .trimEnd(':')
    }

    /** Translate equipment metadata & weapon special lines inside #lottery_eqstat. */
    fun metaLine(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        var out = raw.replace('\u00A0', ' ').replace(Regex("\\s{2,}"), " · ").trim()

        val replacements = listOf(
            "One-handed Weapon" to "单手武器",
            "Two-handed Weapon" to "双手武器",
            "One-Handed Weapon" to "单手武器",
            "Two-Handed Weapon" to "双手武器",
            "Cloth Armor" to "布甲",
            "Light Armor" to "轻甲",
            "Heavy Armor" to "重甲",
            "Staff" to "法杖",
            "Shield" to "盾牌",
            "Soulbound" to "灵魂绑定",
            "Untradeable" to "不可交易",
            "Tradeable" to "可交易",
            "Condition:" to "耐久：",
            "Energy:" to "能量：",
            "Burden:" to "负重：",
            "Interference:" to "干扰：",
            "Tier " to "潜能 ",
            "Level " to "等级 ",
            "N/A" to "无",
            "None" to "无",
            // Weapon damage types & proc effects
            "Bleeding Wound" to "流血伤口",
            "Penetrated Armor" to "破甲",
            "Stunned" to "眩晕",
            "Searing Skin" to "灼烧皮肤",
            "Freezing Limbs" to "冰冻肢体",
            "Turbulent Air" to "狂风乱流",
            "Blinded" to "致盲",
            "Coalesced Mana" to "魔力凝聚",
            "Ether Tap" to "以太汲取",
            "Void Strike" to "虚空打击",
            "Fire Strike" to "火焰打击",
            "Cold Strike" to "冰冷打击",
            "Elec Strike" to "闪电打击",
            "Wind Strike" to "疾风打击",
            "Holy Strike" to "神圣打击",
            "Dark Strike" to "黑暗打击",
            "Void Damage" to "虚空伤害",
            "Slashing Damage" to "斩击伤害",
            "Crushing Damage" to "打击伤害",
            "Piercing Damage" to "刺击伤害",
            "Fire Damage" to "火焰伤害",
            "Cold Damage" to "冰冷伤害",
            "Elec Damage" to "闪电伤害",
            "Wind Damage" to "疾风伤害",
            "Holy Damage" to "神圣伤害",
            "Dark Damage" to "黑暗伤害",
            "chance" to "几率",
        )
        for ((en, zh) in replacements) {
            out = out.replace(en, zh, ignoreCase = false)
        }
        return out
    }

    /** Translate stat group heading (e.g. "Base Stats" -> "基础属性"). */
    fun statGroupTitle(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        return when (raw.trim().lowercase()) {
            "base stats" -> "基础属性"
            "primary attributes" -> "主要属性"
            "damage mitigation" -> "伤害减免"
            "spell damage" -> "魔法伤害"
            "proficiency" -> "魔法熟练度"
            else -> HvDictionary.equipTerm(raw, language)
        }
    }

    /** "2nd Prize" -> "二等奖" */
    fun prizeRank(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        return when (raw.trim().lowercase()) {
            "2nd prize" -> "二等奖"
            "3rd prize" -> "三等奖"
            "4th prize" -> "四等奖"
            "5th prize" -> "五等奖"
            else -> raw
        }
    }

    /** "2 Golden Lottery Tickets" -> "2 × 黄金彩票券" */
    fun prizeReward(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        val m = Regex("""^([\d,]+)\s+(.+)$""").matchEntire(raw.trim())
        if (m != null) {
            val count = m.groupValues[1]
            val itemName = m.groupValues[2].trim()
            val zh = HvDictionary.item(itemName, language)
            return "$count × $zh"
        }
        return HvDictionary.item(raw, language)
    }

    /** "Today's drawing is in 4 hours and 26 minutes. Ticket sales will close..." -> Chinese */
    fun drawTimer(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        if (raw.contains("ticket sale is closed", ignoreCase = true) ||
            raw.contains("lottery is closed", ignoreCase = true)
        ) {
            return "本期彩票售卖已结束。"
        }
        val hm = Regex("""in\s+(\d+)\s+hours?\s+and\s+(\d+)\s+minutes?""", RegexOption.IGNORE_CASE).find(raw)
        if (hm != null) {
            return "今日开奖剩余：${hm.groupValues[1]} 小时 ${hm.groupValues[2]} 分钟（开奖前 10 分钟停止售票）"
        }
        val hOnly = Regex("""in\s+(\d+)\s+hours?""", RegexOption.IGNORE_CASE).find(raw)
        if (hOnly != null) {
            return "今日开奖剩余：${hOnly.groupValues[1]} 小时（开奖前 10 分钟停止售票）"
        }
        val mOnly = Regex("""in\s+(\d+)\s+minutes?""", RegexOption.IGNORE_CASE).find(raw)
        if (mOnly != null) {
            return "今日开奖剩余：${mOnly.groupValues[1]} 分钟（开奖前 10 分钟停止售票）"
        }
        if (raw.contains("less than a minute", ignoreCase = true)) {
            return "今日开奖剩余：不足 1 分钟"
        }
        if (raw.contains("Weapon Lottery lets you spend GP", ignoreCase = true)) {
            return "使用 GP 购买武器彩票有机会赢取当期「无双」武器。每期持续 24 小时，于 UTC 0:00 开奖并开启新一期。"
        }
        if (raw.contains("Armor Lottery lets you spend GP", ignoreCase = true)) {
            return "使用 GP 购买防具彩票有机会赢取当期「无双」防具。每期持续 24 小时，于 UTC 12:00 开奖并开启新一期。"
        }
        return raw
    }

    /** Translate HV server messages returned after buying tickets / spending golden tickets / opting out. */
    fun serverMessage(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        val trimmed = raw.trim()

        // "You have purchased 10 lottery tickets for 10,000 GP." / "You purchased 1 ticket for 1,000 GP."
        Regex(
            """(?:You\s+(?:have\s+)?)?purchased\s+([\d,]+)\s+(?:lottery\s+)?tickets?\s+for\s+([\d,]+)\s*GP\.?""",
            RegexOption.IGNORE_CASE,
        ).find(trimmed)?.let { m ->
            return "已成功购买 ${m.groupValues[1]} 张彩票，消耗 ${m.groupValues[2]} GP。"
        }

        // "You have purchased 10 tickets."
        Regex(
            """(?:You\s+(?:have\s+)?)?purchased\s+([\d,]+)\s+(?:lottery\s+)?tickets?\.?""",
            RegexOption.IGNORE_CASE,
        ).find(trimmed)?.let { m ->
            return "已成功购买 ${m.groupValues[1]} 张彩票。"
        }

        val lower = trimmed.lowercase()
        return when {
            lower.contains("insufficient gp") -> "GP 余额不足，无法购买彩票。"
            lower.contains("too many tickets") -> "购买数量超过上限：每期彩票最多只能持有 20,000 张。"
            lower.contains("must buy at least one ticket") -> "最低起购数量为 1 张彩票。"
            lower.contains("no golden tickets") -> "你没有可用的黄金彩票券。"
            lower.contains("already spent a golden lottery ticket") -> "本期已使用过黄金彩票券。"
            lower.contains("already opted out") -> "你已经放弃过本期头奖争夺。"
            lower.contains("cannot opt out without buying") || lower.contains("cannot opt out unless") ->
                "至少购买 1 张彩票后才可选择放弃头奖争夺。"
            lower.contains("will not participate in the drawing for the grand prize") ->
                "你已放弃参与本期彩票的头奖争夺（中头奖时将改为获得对应核心）。"
            lower.contains("lottery is closed") || lower.contains("ticket sale is closed") ->
                "本期彩票售卖已结束。"
            else -> trimmed
                .replace("Equip Winner:", "装备中奖者：", ignoreCase = true)
                .replace("Core Winner:", "核心中奖者：", ignoreCase = true)
                .replace("Winner:", "获奖者：", ignoreCase = true)
                .replace("No longer available", "装备已不存在", ignoreCase = true)
                .replace("TBD", "暂未开奖", ignoreCase = true)
        }
    }

    /** Short countdown for Home screen card: "4小时26分" */
    fun shortDrawTimer(raw: String, language: String): String {
        if (raw.isBlank()) return ""
        val isZh = HvDictionary.isZh(language)
        val hm = Regex("""in\s+(\d+)\s+hours?\s+and\s+(\d+)\s+minutes?""", RegexOption.IGNORE_CASE).find(raw)
        if (hm != null) {
            return if (isZh) "剩余 ${hm.groupValues[1]}小时${hm.groupValues[2]}分" else "${hm.groupValues[1]}h ${hm.groupValues[2]}m left"
        }
        val hOnly = Regex("""in\s+(\d+)\s+hours?""", RegexOption.IGNORE_CASE).find(raw)
        if (hOnly != null) {
            return if (isZh) "剩余 ${hOnly.groupValues[1]}小时" else "${hOnly.groupValues[1]}h left"
        }
        val mOnly = Regex("""in\s+(\d+)\s+minutes?""", RegexOption.IGNORE_CASE).find(raw)
        if (mOnly != null) {
            return if (isZh) "剩余 ${mOnly.groupValues[1]}分钟" else "${mOnly.groupValues[1]}m left"
        }
        return ""
    }
}
