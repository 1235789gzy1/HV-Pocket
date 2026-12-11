package com.hentaiverse.app.core.hv.i18n

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import com.hentaiverse.app.feature.character.data.EquipmentQuality

/**
 * 角色游戏设置 (?s=Character&ss=se) 专用汉化字典与法术/技能图标映射。
 */
object SettingsDictZh {

    data class ChallengeInfo(
        val titleZh: String,
        val taglineZh: String,
        val detailZh: String,
    )

    private val challengeMap: Map<String, ChallengeInfo> = mapOf(
        "Normal" to ChallengeInfo(
            titleZh = "普通 (Normal)",
            taglineZh = "均衡乐趣",
            detailZh = "标准怪物生命与伤害，1.0 倍经验，适合新手入门或轻松游玩。",
        ),
        "Hard" to ChallengeInfo(
            titleZh = "困难 (Hard)",
            taglineZh = "略有棘手",
            detailZh = "怪物强度提升，2.0 倍经验（25 级解锁）。",
        ),
        "Nightmare" to ChallengeInfo(
            titleZh = "噩梦 (Nightmare)",
            taglineZh = "相当艰难",
            detailZh = "怪物血量与攻击显著提高，3.0 倍经验（50 级解锁）。",
        ),
        "Hell" to ChallengeInfo(
            titleZh = "地狱 (Hell)",
            taglineZh = "更加残酷",
            detailZh = "高强度战斗，5.0 倍经验，掉落与熟练度收益更高（100 级解锁）。",
        ),
        "Nintendo" to ChallengeInfo(
            titleZh = "任天堂 (Nintendo)",
            taglineZh = "复古硬核",
            detailZh = "高难挑战模式，10.0 倍经验，需要成型的装备与技能搭配（150 级解锁）。",
        ),
        "IWBTH" to ChallengeInfo(
            titleZh = "IWBTH",
            taglineZh = "欲成绅士 (I Wanna Be The Hentai)",
            detailZh = "极高难度，15.0 倍经验，怪物伤害极高（200 级解锁）。",
        ),
        "PFUDOR" to ChallengeInfo(
            titleZh = "PFUDOR",
            taglineZh = "微笑面对 (Smiles)",
            detailZh = "最高挑战难度，20.0 倍经验，终局刷图与冲级首选（250 级解锁）。",
        ),
    )

    fun challengeInfo(rawLabel: String, language: String): ChallengeInfo? {
        if (!HvDictionary.isZh(language)) return null
        return challengeMap[rawLabel.trim()]
    }

    /** 紧凑难度简称（用于主页顶栏芯片等空间有限的位置）。 */
    fun challengeShortName(rawLabel: String, language: String): String {
        val trimmed = rawLabel.trim()
        if (!HvDictionary.isZh(language) || trimmed.isEmpty()) return trimmed
        return when (trimmed.lowercase()) {
            "normal" -> "普通"
            "hard" -> "困难"
            "nightmare" -> "噩梦"
            "hell" -> "地狱"
            "nintendo" -> "任天堂"
            "iwbth" -> "IWBTH"
            "pfudor" -> "PFUDOR"
            else -> trimmed
        }
    }

    /** 难度对应的官方经验/收益倍率标签（Normal ×1 ~ PFUDOR ×20）。 */
    fun challengeMultiplier(rawLabel: String): String = when (rawLabel.trim().lowercase()) {
        "normal" -> "×1"
        "hard" -> "×2"
        "nightmare" -> "×3"
        "hell" -> "×5"
        "nintendo" -> "×10"
        "iwbth" -> "×15"
        "pfudor" -> "×20"
        else -> ""
    }

    /** 翻译顶栏警告文案（来自 `Hentaiverse 汉化.user.js`）。 */
    fun navbarWarning(raw: String, language: String): String {
        val trimmed = raw.trim()
        if (!HvDictionary.isZh(language) || trimmed.isEmpty()) return trimmed
        return when {
            trimmed.contains("Check equipment", ignoreCase = true) -> "检查装备：当前存在未装备槽位！"
            trimmed.contains("Repair equipment", ignoreCase = true) -> "装备需要修理！"
            trimmed.contains("Repair weapon", ignoreCase = true) -> "武器需要修理！"
            trimmed.contains("Repair armor", ignoreCase = true) -> "护甲需要修理！"
            trimmed.contains("Weapon Damage", ignoreCase = true) -> "武器已损坏！"
            trimmed.contains("Armor Damage", ignoreCase = true) -> "护甲已损坏！"
            trimmed.contains("Check abilities", ignoreCase = true) -> "检查技能：有未装备的技能槽！"
            trimmed.contains("Check attributes", ignoreCase = true) -> "检查属性点分配！"
            trimmed.contains("You Got Mail", ignoreCase = true) -> "你有新邮件！"
            trimmed.contains("riddle accuracy", ignoreCase = true) ||
                trimmed.contains("increased stamina drain", ignoreCase = true) ->
                "由于小马图回答正确率过低，当前体力消耗速率已提高！"
            else -> trimmed
        }
    }

    /** 翻译体力状态提示文案（来自 `Hentaiverse 汉化.user.js`）。 */
    fun staminaCondition(raw: String, language: String): String {
        val trimmed = raw.trim()
        if (!HvDictionary.isZh(language) || trimmed.isEmpty()) return trimmed
        return when {
            trimmed.contains("Great", ignoreCase = true) ->
                "体力充沛：获得额外 100% 经验加成，但体力消耗速度增加 50%。"
            trimmed.contains("Exhausted", ignoreCase = true) ->
                "筋疲力尽：无法从怪物获取经验、掉落与熟练度，请尽快恢复体力！"
            trimmed.contains("Normal", ignoreCase = true) ->
                "体力正常：无额外经验加成或惩罚。"
            trimmed.contains("riddle accuracy", ignoreCase = true) ||
                trimmed.contains("increased stamina drain", ignoreCase = true) ->
                "警告：由于小马图回答正确率过低，你的体力消耗速率已被提高！"
            else -> trimmed
        }
    }

    private val titleNameMap: Map<String, String> = mapOf(
        "Level Default" to "跟随等级默认（最高至领主，更高称号需手动选择）",
        "Newbie" to "新手 (Newbie)",
        "Beginner" to "初学者 (Beginner)",
        "Novice" to "见习者 (Novice)",
        "Apprentice" to "学徒 (Apprentice)",
        "Journeyman" to "熟练工 (Journeyman)",
        "Artisan" to "工匠 (Artisan)",
        "Expert" to "专家 (Expert)",
        "Master" to "大师 (Master)",
        "Champion" to "冠军 (Champion)",
        "Hero" to "英雄 (Hero)",
        "Lord" to "领主 (Lord)",
        "Ascended" to "飞升者 (Ascended)",
        "Destined" to "天命者 (Destined)",
        "Godslayer" to "弑神者 (Godslayer)",
        "Dovahkiin" to "龙裔 (Dovahkiin)",
        "Ponyslayer" to "小马杀手 (Ponyslayer)",
        "Noob" to "菜鸟 (Noob)",
    )

    fun titleName(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        return titleNameMap[raw.trim()] ?: raw
    }

    fun titleEffect(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        val trimmed = raw.trim()
        return when {
            trimmed.equals("See Below", ignoreCase = true) -> "按等级自动切换，最高仅至「领主」为止；飞升者及更高称号需手动选择"
            trimmed.equals("No Bonus", ignoreCase = true) -> "无属性加成"
            trimmed.contains("Dragonborn", ignoreCase = true) -> "龙裔之力（+10% 伤害，+3% 闪避，可使用龙吼 FUS RO DAH）"
            else -> trimmed
                .replace("Damage", "伤害")
                .replace("Evade", "闪避")
                .replace(", ", "，")
        }
    }

    fun vitalStyleLabel(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        return when (raw.trim().lowercase()) {
            "standard" -> "标准样式（圆点充能条）"
            "utilitarian" -> "实用数值样式（纯数值进度条）"
            else -> raw
        }
    }

    fun trophyUpgradeLabel(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        val trimmed = raw.trim()
        return when {
            trimmed.equals("Use Default", ignoreCase = true) -> "使用默认规则（随等级自动升级）"
            trimmed.equals("Do Not Upgrade", ignoreCase = true) -> "不升级（按原阶位献祭）"
            trimmed.startsWith("Upgrade to Tier ", ignoreCase = true) -> {
                val tier = trimmed.removePrefix("Upgrade to Tier ").trim()
                "升级至 T$tier 奖杯献祭"
            }
            else -> raw
        }
    }

    fun spellLabel(raw: String, language: String): String {
        val trimmed = raw.trim()
        if (!HvDictionary.isZh(language)) return trimmed
        if (trimmed.equals("(Not Assigned)", ignoreCase = true)) return "（未分配）"
        val extra = when (trimmed) {
            "Flee" -> "逃跑"
            "Scan" -> "扫描"
            "Cure" -> "治疗术"
            "Regen" -> "再生"
            "Full-Cure" -> "完全治疗"
            "Protection" -> "守护"
            "Haste" -> "急速"
            "Shadow Veil" -> "影纱"
            "Absorb" -> "吸收"
            "Spark of Life" -> "生命火花"
            "Spirit Shield" -> "灵力盾"
            "Heartseeker" -> "觅心者"
            "Arcane Focus" -> "奥术集中"
            "Fiery Blast" -> "烈焰冲击"
            "Inferno" -> "地狱火"
            "Flames of Loki" -> "洛基之焰"
            "Freeze" -> "冰冻"
            "Blizzard" -> "暴风雪"
            "Fimbulvetr" -> "芬布尔之冬"
            "Shockblast" -> "震荡电击"
            "Chained Lightning" -> "连锁闪电"
            "Wrath of Thor" -> "雷神之怒"
            "Gale" -> "烈风"
            "Downburst" -> "下击暴流"
            "Storms of Njord" -> "尼奥尔德风暴"
            "Smite" -> "惩击"
            "Banishment" -> "放逐"
            "Paradise Lost" -> "失乐园"
            "Corruption" -> "腐蚀"
            "Disintegrate" -> "瓦解"
            "Ragnarok" -> "诸神黄昏"
            "Drain" -> "吸取"
            "Weaken" -> "虚弱"
            "Imperil" -> "危殆"
            "Slow" -> "迟缓"
            "Sleep" -> "催眠"
            "Confuse" -> "混乱"
            "Blind" -> "致盲"
            "Silence" -> "沉默"
            "Immobilize" -> "定身"
            "MagNet" -> "魔磁网"
            "Cloak of the Fallen" -> "堕落披风"
            else -> null
        }
        return extra ?: BattleNameTranslator.displaySkill(trimmed, language)
    }

    fun autocastSlotLabel(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        val num = Regex("""\d+""").find(raw)?.value ?: return raw
        return "自动施法槽 $num"
    }

    fun formatUpkeep(raw: String, language: String): String {
        if (raw.isBlank()) return ""
        if (!HvDictionary.isZh(language)) return raw
        return raw
            .replace("Upkeep:", "维持消耗：", ignoreCase = true)
            .replace("MP/round", "MP/回合", ignoreCase = true)
    }

    // ─── Auto-Sell / Auto-Salvage Equipment Categories & Options ──────────────

    private val autoSalvageEquipMap: Map<String, String> = mapOf(
        "Cotton Armor" to "棉质布甲",
        "Gossamer Armor" to "蛛丝布甲",
        "Ironsilk Armor" to "铁丝布甲",
        "Phase Armor" to "相位布甲",
        "Leather Armor" to "皮革轻甲",
        "Drakehide Armor" to "龙皮轻甲",
        "Kevlar Armor" to "凯夫拉轻甲",
        "Shade Armor" to "暗影轻甲",
        "Chain Armor" to "锁子重甲",
        "Plate Armor" to "板甲重甲",
        "Reactive Armor" to "反应重甲",
        "Power Armor" to "动力重甲",
        "Shortsword" to "短剑",
        "Dagger" to "匕首",
        "Axe" to "斧",
        "Wakizashi" to "胁差",
        "Rapier" to "细剑",
        "Club" to "棍棒",
        "Longsword" to "长剑",
        "Katana" to "太刀",
        "Scythe" to "镰刀",
        "Estoc" to "刺剑",
        "Great Mace" to "重锤",
        "Swordchucks" to "双节剑",
        "Ebony Staff" to "乌木法杖",
        "Redwood Staff" to "红木法杖",
        "Oak Staff" to "橡木法杖",
        "Katalox Staff" to "铁木法杖",
        "Willow Staff" to "柳木法杖",
        "Buckler" to "小圆盾",
        "Kite Shield" to "鸢盾",
        "Tower Shield" to "塔盾",
        "Force Shield" to "力场盾",
    )

    fun autoSalvageEquipName(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        return autoSalvageEquipMap[raw.trim()] ?: HvDictionary.equipment(raw, language)
    }

    /** Extract [EquipmentQuality] from an Auto-Sell / Auto-Salvage option label (e.g. "Sell Legendary"). */
    fun autoActionQuality(raw: String): EquipmentQuality? {
        val trimmed = raw.trim()
        val q = when {
            trimmed.startsWith("Sell ", ignoreCase = true) -> trimmed.removePrefix("Sell ").trim()
            trimmed.startsWith("Salvage ", ignoreCase = true) -> trimmed.removePrefix("Salvage ").trim()
            else -> return null
        }
        return EquipmentQuality.fromName(q).takeIf { it != EquipmentQuality.UNKNOWN }
    }

    fun autoActionOptionLabel(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        val trimmed = raw.trim()
        return when {
            trimmed.equals("No Auto-Sell", ignoreCase = true) -> "不自动出售"
            trimmed.equals("No Auto-Salvage", ignoreCase = true) -> "不自动分解"
            trimmed.startsWith("Sell ", ignoreCase = true) -> {
                val q = trimmed.removePrefix("Sell ").trim()
                val zh = EquipmentDictZh.qualities[q.lowercase()] ?: q
                "出售 $zh 及以下"
            }
            trimmed.startsWith("Salvage ", ignoreCase = true) -> {
                val q = trimmed.removePrefix("Salvage ").trim()
                val zh = EquipmentDictZh.qualities[q.lowercase()] ?: q
                "分解 $zh 及以下"
            }
            else -> raw
        }
    }

    // ─── Official HV Spell / Skill Icon Key Mapping (/y/a/<key>.png) ──────────

    private val spellIconKeyById: Map<String, String> = mapOf(
        // Elemental
        "111" to "0130",      // Fiery Blast
        "112" to "0132",      // Inferno
        "113" to "m1130",     // Flames of Loki
        "121" to "0730",      // Freeze
        "122" to "0732",      // Blizzard
        "123" to "m1231",     // Fimbulvetr
        "131" to "0330",      // Shockblast
        "132" to "0832",      // Chained Lightning
        "133" to "m1330",     // Wrath of Thor
        "141" to "0430",      // Gale
        "142" to "0930",      // Downburst
        "143" to "m1431",     // Storms of Njord
        // Divine & Forbidden
        "151" to "1130",      // Smite
        "152" to "1132",      // Banishment
        "153" to "m1740",     // Paradise Lost
        "161" to "1230",      // Corruption
        "162" to "1330",      // Disintegrate
        "163" to "1332",      // Ragnarok
        // Deprecating
        "211" to "0133",      // Drain
        "212" to "0333",      // Weaken
        "213" to "m_imperil", // Imperil
        "221" to "0233",      // Slow
        "222" to "0433",      // Sleep
        "223" to "0733",      // Confuse
        "231" to "0933",      // Blind
        "232" to "0833",      // Silence
        "233" to "m2082",     // Immobilize
        "241" to "m_magnet",  // MagNet
        // Supportive
        "311" to "0530",      // Cure
        "312" to "1030",      // Regen
        "313" to "0530",      // Full-Cure
        "411" to "0532",      // Protection
        "412" to "0533",      // Haste
        "413" to "0633",      // Shadow Veil
        "421" to "1033",      // Absorb
        "422" to "1133",      // Spark of Life
        "423" to "m4040",     // Spirit Shield
        "431" to "m4021",     // Heartseeker
        "432" to "m4020",     // Arcane Focus
        // Special / Innate
        "1001" to "sflee",    // Flee
        "1011" to "sscan",    // Scan
        "1101" to "sfus",     // FUS RO DAH
        "1111" to "sofc",     // Orbital Friendship Cannon
        // Weapon Skills
        "2101" to "sbash",       // Shield Bash
        "2102" to "svital",      // Vital Strike
        "2103" to "smerciful",   // Merciful Blow
        "2201" to "siris",       // Iris Strike
        "2202" to "sbackstab",   // Backstab
        "2203" to "sfrenzied",   // Frenzied Blows
        "2301" to "scleave",     // Great Cleave
        "2302" to "srending",    // Rending Blow
        "2303" to "sshatter",    // Shatter Strike
        "2401" to "sskyward",    // Skyward Sword
        "2402" to "sconcussive", // Concussive Strike (alt)
        "2501" to "sconcussive", // Concussive Strike
    )

    private val spellIconKeyByName: Map<String, String> = mapOf(
        "fiery blast" to "0130",
        "inferno" to "0132",
        "flames of loki" to "m1130",
        "freeze" to "0730",
        "blizzard" to "0732",
        "fimbulvetr" to "m1231",
        "shockblast" to "0330",
        "chained lightning" to "0832",
        "wrath of thor" to "m1330",
        "gale" to "0430",
        "downburst" to "0930",
        "storms of njord" to "m1431",
        "smite" to "1130",
        "banishment" to "1132",
        "paradise lost" to "m1740",
        "corruption" to "1230",
        "disintegrate" to "1330",
        "ragnarok" to "1332",
        "drain" to "0133",
        "weaken" to "0333",
        "imperil" to "m_imperil",
        "slow" to "0233",
        "sleep" to "0433",
        "confuse" to "0733",
        "blind" to "0933",
        "silence" to "0833",
        "immobilize" to "m2082",
        "cure" to "0530",
        "regen" to "1030",
        "full-cure" to "0530",
        "protection" to "0532",
        "haste" to "0533",
        "shadow veil" to "0633",
        "absorb" to "1033",
        "spark of life" to "1133",
        "spirit shield" to "m4040",
        "heartseeker" to "m4021",
        "arcane focus" to "m4020",
        "flee" to "sflee",
        "scan" to "sscan",
        "fus ro dah" to "sfus",
        "orbital friendship cannon" to "sofc",
        "shield bash" to "sbash",
        "vital strike" to "svital",
        "merciful blow" to "smerciful",
        "iris strike" to "siris",
        "backstab" to "sbackstab",
        "frenzied blows" to "sfrenzied",
        "great cleave" to "scleave",
        "rending blow" to "srending",
        "shatter strike" to "sshatter",
        "skyward sword" to "sskyward",
        "concussive strike" to "sconcussive",
    )

    fun spellIconUrl(spellId: String, spellName: String = ""): String? {
        if (spellId == "0" || spellId.isBlank()) return null
        val key = spellIconKeyById[spellId.trim()]
            ?: spellIconKeyByName[spellName.trim().lowercase()]
            ?: return null
        return "https://hentaiverse.org/y/a/$key.png"
    }
}
