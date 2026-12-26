package com.hv.pocket.core.hv.i18n

import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.feature.character.data.EquipmentQuality
import java.util.Locale

/** 词缀语义色系分类（用于互不干扰地高亮前缀/后缀）。 */
enum class AffixColorCategory {
    NEUTRAL,
    FIRE,
    COLD,
    ELEC,
    WIND,
    HOLY,
    DARK,
    VOID_ARCANE,
    OFFENSE_PHYSICAL,
    DEFENSE_SHIELD,
    CASTER_MAGIC,
    LEECH_UTILITY,
}

/** 拆解后的装备名称结构，供品质标签 + 词缀分色渲染使用。 */
data class StyledEquipNameParts(
    val quality: EquipmentQuality,
    val qualityLabel: String,
    val prefixText: String,
    val prefixCategory: AffixColorCategory,
    val coreText: String,
    val suffixText: String,
    val suffixCategory: AffixColorCategory,
)

/**
 * 装备特效、来源/持有者文案翻译器 + 词缀结构化分色解析器。
 * 词表对齐 `tools/参考脚本/Hentaiverse 汉化.user.js`。
 */
object EquipmentTextTranslator {

    private val ofRegex = Regex("""\s+of\s+(?:the\s+)?(.+)$""", RegexOption.IGNORE_CASE)
    private val wsRegex = Regex("""\s+""")

    // ── 装备特效 / 攻击类型 / 附魔词表（按长度降序匹配，避免子串截断） ──────
    private val effectReplacements: List<Pair<Regex, String>> = listOf(
        "Overwhelming Strikes on hit" to "压制打击触发率",
        "Coalesced Mana on spell hit" to "魔力合流触发率",
        "Overwhelming Strikes" to "压制打击",
        "Coalesced Mana" to "魔力合流",
        "Penetrated Armor" to "穿甲",
        "Crushing Damage" to "打击伤害",
        "Slashing Damage" to "斩击伤害",
        "Piercing Damage" to "穿刺伤害",
        "Physical Damage" to "物理伤害",
        "Elemental Damage" to "元素伤害",
        "Lightning Damage" to "闪电伤害",
        "Attack Damage" to "物理攻击伤害",
        "Magic Damage" to "魔法伤害",
        "Spell Damage" to "法术伤害",
        "Void Damage" to "虚空伤害",
        "Fire Damage" to "火焰伤害",
        "Cold Damage" to "冰冷伤害",
        "Elec Damage" to "闪电伤害",
        "Wind Damage" to "疾风伤害",
        "Holy Damage" to "神圣伤害",
        "Dark Damage" to "黑暗伤害",
        "Elemental Strike" to "元素打击",
        "Lightning Strike" to "闪电打击",
        "Fire Strike" to "火焰打击",
        "Cold Strike" to "冰冷打击",
        "Elec Strike" to "闪电打击",
        "Wind Strike" to "疾风打击",
        "Holy Strike" to "神圣打击",
        "Dark Strike" to "黑暗打击",
        "Void Strike" to "虚空打击",
        "Siphon Spirit" to "灵力吸取",
        "Siphon Magic" to "魔力吸取",
        "Siphon Health" to "生命吸取",
        "Ether Theft" to "魔力回流",
        "Ether Tap" to "魔力回流",
        "Hollowforged" to "虚空升华",
        "Soulspike" to "魂刺",
        "Soul Fire" to "灵魂之火",
        "Penetrator" to "穿透(反抵抗)",
        "Spellweaver" to "织法(施法速度)",
        "Featherweight" to "轻羽",
        "Ripened Soul" to "成熟的灵魂",
        "Bleeding Wound" to "流血伤口",
        "Spreading Poison" to "蔓延毒素",
        "Searing Skin" to "灼烧",
        "Freezing Limbs" to "冰冻",
        "Turbulent Air" to "乱流",
        "Deep Burns" to "深度灼伤",
        "Lightning-proof" to "闪电抗性",
        "Cold-proof" to "冰霜抗性",
        "Fire-proof" to "火焰抗性",
        "Wind-proof" to "疾风抗性",
        "Holy-proof" to "神圣抗性",
        "Dark-proof" to "黑暗抗性",
        "Counter-Resist" to "反抵抗",
        "Counter-Parry" to "反招架",
        "Mana Conservation" to "魔力消耗降低",
        "Physical Mitigation" to "物理减伤",
        "Magical Mitigation" to "魔法减伤",
        "Damage Mitigation" to "属性减伤",
        "Added effect:" to "附加效果:",
        "on spell hit" to "法术命中时",
        "Lasts for" to "持续",
        "on hit" to "命中时",
        "Siphon" to "虹吸",
        "Butcher" to "屠夫",
        "Archmage" to "大法师",
        "Juggernaut" to "主宰",
        "Capacitor" to "电容",
        "Overlord" to "霸主",
        "Stunned" to "眩晕",
        "Stun" to "眩晕",
        "Slowed" to "减速",
        "Weakened" to "虚弱",
        "Imperiled" to "陷危",
        "Blinded" to "致盲",
        "Silenced" to "沉默",
        "Confused" to "混乱",
        "Asleep" to "睡眠",
        "Frozen" to "冻结",
        "Chilled" to "寒冷",
        "Shocked" to "感电",
        "Paralyzed" to "麻痹",
        "chance" to "几率",
        "turns" to "回合",
        "turn" to "回合",
        "DOT" to "持续伤害比例",
        "Base:" to "基础:",
        "Crushing" to "打击",
        "Slashing" to "斩击",
        "Piercing" to "穿刺",
    ).map { (en, zh) ->
        Regex("""(?<![A-Za-z])${Regex.escape(en)}(?![A-Za-z])""", RegexOption.IGNORE_CASE) to zh
    }

    /** 翻译装备特效行（例如 `+1977 Crushing Damage (Base: 185)`、`Wind Strike (50%)`、`Hollowforged`）。 */
    fun translateHighlight(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        var result = raw
        for ((regex, zh) in effectReplacements) {
            if (regex.containsMatchIn(result)) {
                result = regex.replace(result, zh)
            }
        }
        return result
    }

    // ── 装备来源与持有者翻译 ──────────────────────────────────────────────────
    private val clearBonusRegex = Regex(
        """Rewarded as a Clear Bonus to\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val shrineRewardRegex = Regex(
        """Rewarded from Snowflake'?s Shrine to\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val droppedForRegex = Regex(
        """Dropped by\s+(.+?)\s+for\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val droppedOnRegex = Regex(
        """Dropped by\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val isekaiTransferRegex = Regex(
        """Transferred from Isekai by\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val shopPurchasedRegex = Regex(
        """(?:Purchased|Bought) from (?:the )?Equipment Shop by\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val lotteryWonRegex = Regex(
        """Won in (?:the )?(.+?Lottery) by\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val forgedByRegex = Regex(
        """Forged by\s+(.+?)\s+on\s+(\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE,
    )
    private val currentOwnerRegex = Regex(
        """Current Owner:\s*(.+)""",
        RegexOption.IGNORE_CASE,
    )

    /** 将装备页底部的来源与归属文本（支持多行或合并单行）拆分为本地化行列表。 */
    fun translateOriginLines(raw: String, language: String): List<String> {
        if (raw.isBlank()) return emptyList()
        // 若来源与 Current Owner 被合并在同一行，先拆行
        val normalized = raw
            .replace(Regex("""\s+(?=Current Owner:)""", RegexOption.IGNORE_CASE), "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (!HvDictionary.isZh(language)) return normalized

        return normalized.map { line ->
            clearBonusRegex.find(line)?.let { m ->
                return@map "作为通关奖励授予 ${m.groupValues[1]}（${m.groupValues[2]}）"
            }
            shrineRewardRegex.find(line)?.let { m ->
                return@map "作为雪花祭坛献祭奖励授予 ${m.groupValues[1]}（${m.groupValues[2]}）"
            }
            droppedForRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[1]} 掉落给 ${m.groupValues[2]}（${m.groupValues[3]}）"
            }
            droppedOnRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[1]} 掉落（${m.groupValues[2]}）"
            }
            isekaiTransferRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[1]} 从异世界转移获得（${m.groupValues[2]}）"
            }
            shopPurchasedRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[1]} 购自装备店（${m.groupValues[2]}）"
            }
            lotteryWonRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[2]} 在抽奖中赢得（${m.groupValues[3]}）"
            }
            forgedByRegex.find(line)?.let { m ->
                return@map "由 ${m.groupValues[1]} 锻造（${m.groupValues[2]}）"
            }
            currentOwnerRegex.find(line)?.let { m ->
                return@map "当前持有者：${m.groupValues[1].trim()}"
            }
            line
        }
    }

    // ── 结构化装备名称拆解（品质标签 + 词缀分色） ────────────────────────────
    fun qualityLabel(quality: EquipmentQuality, language: String): String {
        if (quality == EquipmentQuality.UNKNOWN) return ""
        return if (HvDictionary.isZh(language)) {
            EquipmentDictZh.qualities[quality.name.lowercase(Locale.ROOT)] ?: quality.label
        } else {
            quality.label
        }
    }

    fun parseStyledParts(
        rawName: String,
        qualityHint: EquipmentQuality,
        language: String,
        affixDisplayMode: EquipAffixDisplayMode = EquipAffixDisplayMode.NAME_AND_EFFECT,
    ): StyledEquipNameParts {
        val isZh = HvDictionary.isZh(language)
        var trimmed = rawName.trim()
        while (true) {
            val next = trimmed
                .removePrefix("▲").removePrefix("🔺").removePrefix("⚠").removePrefix("⚠️")
                .trimStart()
            if (next == trimmed) break
            trimmed = next
        }
        val resolvedQuality = if (qualityHint != EquipmentQuality.UNKNOWN) qualityHint else EquipmentQuality.fromName(trimmed)

        val qualityLabel = qualityLabel(resolvedQuality, language)

        if (trimmed.isEmpty()) {
            return StyledEquipNameParts(
                quality = resolvedQuality,
                qualityLabel = qualityLabel,
                prefixText = "",
                prefixCategory = AffixColorCategory.NEUTRAL,
                coreText = "",
                suffixText = "",
                suffixCategory = AffixColorCategory.NEUTRAL,
            )
        }

        // 1. Suffix ("of [the] ...")
        var suffixKey = ""
        var suffixText = ""
        var corePart = trimmed
        val ofMatch = ofRegex.find(trimmed)
        if (ofMatch != null) {
            val candidateKey = ofMatch.groupValues[1].trim().lowercase(Locale.ROOT)
            val mapped = EquipmentDictZh.formatSuffix(candidateKey, affixDisplayMode)
            if (mapped != null) {
                suffixKey = candidateKey
                suffixText = if (isZh) mapped else ofMatch.value.trim()
                corePart = trimmed.substring(0, ofMatch.range.first).trim()
            }
        }

        val tokens = corePart.split(wsRegex).filter { it.isNotEmpty() }
        var idx = 0
        if (tokens.isNotEmpty() && EquipmentDictZh.qualities.containsKey(tokens[0].lowercase(Locale.ROOT))) {
            idx = 1
        }

        val prefixRawKeys = mutableListOf<String>()
        val prefixRendered = mutableListOf<String>()
        val coreRendered = mutableListOf<String>()
        val trailingRendered = mutableListOf<String>()

        while (idx < tokens.size) {
            if (idx + 1 < tokens.size) {
                val twoWord = "${tokens[idx].lowercase(Locale.ROOT)} ${tokens[idx + 1].lowercase(Locale.ROOT)}"
                val multiZh = EquipmentDictZh.multiWordTypes[twoWord]
                if (multiZh != null) {
                    coreRendered += if (isZh) multiZh else "${tokens[idx]} ${tokens[idx + 1]}"
                    idx += 2
                    continue
                }
            }
            val rawTok = tokens[idx]
            val lower = rawTok.lowercase(Locale.ROOT)
            when {
                lower.contains('-') -> {
                    val parts = rawTok.split('-', limit = 2)
                    val leftKey = parts[0].lowercase(Locale.ROOT)
                    val rightKey = parts[1].lowercase(Locale.ROOT)
                    val leftZh = EquipmentDictZh.prefixes[leftKey] ?: EquipmentDictZh.materials[leftKey]
                    val rightZh = EquipmentDictZh.legacyModifiers[rightKey]
                    if (leftZh != null && rightZh != null) {
                        prefixRawKeys += leftKey
                        prefixRendered += if (isZh) "$leftZh$rightZh" else rawTok
                    } else if (coreRendered.isEmpty()) {
                        prefixRendered += rawTok
                    } else {
                        trailingRendered += rawTok
                    }
                }
                EquipmentDictZh.materials.containsKey(lower) -> {
                    coreRendered += if (isZh) EquipmentDictZh.materials.getValue(lower) else rawTok
                }
                EquipmentDictZh.singleWordTypes.containsKey(lower) -> {
                    coreRendered += if (isZh) EquipmentDictZh.singleWordTypes.getValue(lower) else rawTok
                }
                EquipmentDictZh.prefixes.containsKey(lower) -> {
                    prefixRawKeys += lower
                    prefixRendered += if (isZh) {
                        EquipmentDictZh.formatPrefix(lower, affixDisplayMode) ?: EquipmentDictZh.prefixes.getValue(lower)
                    } else rawTok
                }
                EquipmentDictZh.legacyModifiers.containsKey(lower) -> {
                    prefixRendered += if (isZh) EquipmentDictZh.legacyModifiers.getValue(lower) else rawTok
                }
                else -> {
                    if (coreRendered.isEmpty()) prefixRendered += rawTok else trailingRendered += rawTok
                }
            }
            idx++
        }

        val coreJoin = if (isZh) {
            (coreRendered.joinToString("") + if (trailingRendered.isNotEmpty()) " ${trailingRendered.joinToString(" ")}" else "").trim()
        } else {
            (coreRendered + trailingRendered).joinToString(" ").trim()
        }

        return StyledEquipNameParts(
            quality = resolvedQuality,
            qualityLabel = qualityLabel,
            prefixText = prefixRendered.joinToString(" ").trim(),
            prefixCategory = classifyPrefix(prefixRawKeys),
            coreText = coreJoin.ifBlank { trimmed },
            suffixText = suffixText,
            suffixCategory = classifySuffix(suffixKey),
        )
    }

    private fun classifyPrefix(keys: List<String>): AffixColorCategory {
        for (k in keys) {
            when (k) {
                "fiery", "ruby" -> return AffixColorCategory.FIRE
                "arctic", "cobalt", "sapphire" -> return AffixColorCategory.COLD
                "shocking", "amber", "zircon" -> return AffixColorCategory.ELEC
                "tempestuous", "emerald", "jade" -> return AffixColorCategory.WIND
                "hallowed", "radiant", "diamond", "gold", "platinum" -> return AffixColorCategory.HOLY
                "demonic", "onyx", "amethyst", "obsidian" -> return AffixColorCategory.DARK
                "ethereal", "astral", "prism", "quintessential", "mystic", "charged" -> return AffixColorCategory.VOID_ARCANE
                "savage", "agile" -> return AffixColorCategory.OFFENSE_PHYSICAL
                "reinforced", "shielding", "mithril", "titanium", "steel", "iron", "bronze", "silver" -> return AffixColorCategory.DEFENSE_SHIELD
                "frugal" -> return AffixColorCategory.CASTER_MAGIC
            }
        }
        return AffixColorCategory.NEUTRAL
    }

    private fun classifySuffix(key: String): AffixColorCategory = when (key) {
        "slaughter", "destruction", "swiftness", "precision", "hulk" -> AffixColorCategory.OFFENSE_PHYSICAL
        "surtr", "fire-eater" -> AffixColorCategory.FIRE
        "niflheim", "frost-born" -> AffixColorCategory.COLD
        "mjolnir", "thunder-child" -> AffixColorCategory.ELEC
        "freyr", "wind-waker" -> AffixColorCategory.WIND
        "heimdall", "heaven-sent", "thrice-blessed", "priestess" -> AffixColorCategory.HOLY
        "fenrir", "demon-fiend", "curse-weaver" -> AffixColorCategory.DARK
        "elementalist", "battlecaster", "arcanist", "focus", "isaac", "friendship", "negation" -> AffixColorCategory.CASTER_MAGIC
        "barrier", "protection", "warding", "stoneskin", "stone-skinned", "deflection", "dampening", "nimble", "fleet", "balance", "shadowdancer", "spirit-ward", "earth-walker" -> AffixColorCategory.DEFENSE_SHIELD
        "vampire", "illithid", "banshee", "ox", "raccoon", "cheetah", "turtle", "fox", "owl" -> AffixColorCategory.LEECH_UTILITY
        else -> AffixColorCategory.NEUTRAL
    }
}
