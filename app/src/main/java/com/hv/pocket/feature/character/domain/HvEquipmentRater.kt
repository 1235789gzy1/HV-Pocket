package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.EquipExcellenceRating
import com.hv.pocket.feature.character.data.EquipRatingBreakdown
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.data.StatHighlightTone
import java.util.Locale
import kotlin.math.round

/**
 * HV 2026 装备综合评分引擎（千分制 0–1000，基于 HV_Default_rating_strategy + 06_equipment_stat_usefulness）。
 *
 * 透明 6 维度打分（满分 1000，无虚高顶棚，微调权重使细微 Roll/品质/底材差异清晰可辨）：
 * - 底材契合　　：220 × baseWeight × (0.5 + 0.5 × slotWeight)
 * - 前缀分级　　：140 × prefixTierWeight（缺失按 0.30）
 * - 后缀分级　　：180 × suffixTierWeight（缺失按 0.30）
 * - 品质档位　　：150 × clamp((qWeight - 0.25) / 0.75)
 * - 分项加权Roll：230 × clamp(weightedRollPct / 100.0)（每 1% 核心 Roll = 2.3 分）
 * - 词缀协同　　：+80 / +55 / +40 / -120 / -150 / -250（满配极品恰好 1000 分，避免提前触顶同分）
 *
 * 评级阈值：S+ >= 880 / S >= 780 / A >= 660 / B >= 520 / C >= 360 / D < 360。
 */
object HvEquipmentRater {

    enum class AffixTier(val weight: Double, val zhLabel: String, val enLabel: String) {
        EXCELLENT(1.00, "极佳", "Excellent"),
        GOOD(0.85, "良好", "Good"),
        USELESS(0.45, "偏弱", "Useless"),
        UNRANKED(0.40, "未分级", "Unranked"),
        MISSING(0.30, "无", "None"),
    }

    data class EquipRule(
        val key: String,
        val type: String,
        val name: String,
        val baseWeight: Double,
        val prefixes: Map<String, AffixTier>,
        val suffixes: Map<String, AffixTier>,
        val slots: Map<String, Double> = emptyMap(),
    )

    private val QUALITY_WEIGHTS: Map<String, Double> = mapOf(
        "Ultimate" to 1.0,
        "Peerless" to 0.95,
        "Legendary" to 0.88,
        "Magnificent" to 0.78,
        "Exquisite" to 0.68,
        "Superior" to 0.58,
        "Fine" to 0.58,
        "Average" to 0.48,
        "Fair" to 0.38,
        "Crude" to 0.25,
        "Peerless+" to 0.98,
        "Flimsy" to 0.15,
    )

    /** 词缀协同分值修正（千分制直接分值：满配 BiS 协同 +80，优质协同 +40~+60，异系冲突 -250）。 */
    private val SYNERGIES: Map<String, Double> = mapOf(
        // 同系双元素法杖 BiS (+80)
        "Fiery+Surtr" to 80.0,
        "Arctic+Niflheim" to 80.0,
        "Shocking+Mjolnir" to 80.0,
        "Tempestuous+Freyr" to 80.0,
        "Hallowed+Heimdall" to 80.0,
        "Demonic+Fenrir" to 80.0,
        // 六系法杖双乘区 BiS：元素/神圣/黑暗前缀 + 毁灭(基础魔伤×EDB) (+80)
        "Fiery+Destruction" to 80.0,
        "Arctic+Destruction" to 80.0,
        "Shocking+Destruction" to 80.0,
        "Tempestuous+Destruction" to 80.0,
        "Hallowed+Destruction" to 80.0,
        "Demonic+Destruction" to 80.0,
        // 元素/神圣/黑暗法杖 + 熟练度/专注优质协同 (+50 ~ +55)
        "Fiery+Elementalist" to 55.0,
        "Arctic+Elementalist" to 55.0,
        "Shocking+Elementalist" to 55.0,
        "Tempestuous+Elementalist" to 55.0,
        "Hallowed+Heaven-sent" to 55.0,
        "Demonic+Demon-fiend" to 55.0,
        "Fiery+Focus" to 50.0,
        "Arctic+Focus" to 50.0,
        "Shocking+Focus" to 50.0,
        "Tempestuous+Focus" to 50.0,
        // 物理 / 虚空武器 BiS 协同 (+40 ~ +80)
        "Ethereal+Slaughter" to 80.0,
        "Ethereal+Balance" to 60.0,
        "Ethereal+Battlecaster" to 45.0,
        "Savage+Slaughter" to 80.0,
        "Savage+Balance" to 55.0,
        "Agile+Slaughter" to 40.0,
        "Agile+Balance" to 40.0,
        "Agile+Nimble" to 40.0,
        // 布甲 / 盾牌主流协同 (+45 ~ +60)
        "Radiant+Surtr" to 60.0,
        "Radiant+Niflheim" to 60.0,
        "Radiant+Mjolnir" to 60.0,
        "Radiant+Freyr" to 60.0,
        "Radiant+Heimdall" to 60.0,
        "Radiant+Fenrir" to 60.0,
        "Radiant+Elementalist" to 55.0,
        "Radiant+Heaven-sent" to 55.0,
        "Radiant+Demon-fiend" to 55.0,
        "Mystic+Surtr" to 45.0,
        "Mystic+Niflheim" to 45.0,
        "Mystic+Mjolnir" to 45.0,
        "Mystic+Freyr" to 45.0,
        "Mystic+Heimdall" to 45.0,
        "Mystic+Fenrir" to 45.0,
        "Charged+Surtr" to 45.0,
        "Charged+Niflheim" to 45.0,
        "Charged+Mjolnir" to 45.0,
        "Charged+Freyr" to 45.0,
        "Shielding+Barrier" to 50.0,
        "Reinforced+Barrier" to 50.0,
        // 异系冲突重度扣分 (-250)
        "Shocking+Fenrir" to -250.0,
        "Tempestuous+Fenrir" to -250.0,
        "Fiery+Fenrir" to -250.0,
        "Arctic+Fenrir" to -250.0,
        "Shocking+Heimdall" to -250.0,
        "Tempestuous+Heimdall" to -250.0,
        "Fiery+Heimdall" to -250.0,
        "Arctic+Heimdall" to -250.0,
        "Hallowed+Surtr" to -250.0,
        "Hallowed+Niflheim" to -250.0,
        "Hallowed+Mjolnir" to -250.0,
        "Hallowed+Freyr" to -250.0,
        "Demonic+Surtr" to -250.0,
        "Demonic+Niflheim" to -250.0,
        "Demonic+Mjolnir" to -250.0,
        "Demonic+Freyr" to -250.0,
        "Hallowed+Fenrir" to -250.0,
        "Demonic+Heimdall" to -250.0,
        // 次级错配扣分 (-50 ~ -120)
        "Hallowed+Focus" to -50.0,
        "Demonic+Focus" to -50.0,
        "Charged+Heimdall" to -120.0,
        "Charged+Fenrir" to -120.0,
        "Charged+Heaven-sent" to -100.0,
        "Charged+Demon-fiend" to -100.0,
    )

    private val KNOWN_PREFIXES: List<String> = listOf(
        "Ethereal", "Fiery", "Arctic", "Shocking", "Tempestuous", "Hallowed", "Demonic",
        "Radiant", "Mystic", "Charged", "Frugal", "Savage", "Agile", "Reinforced", "Shielding", "Mithril",
        "Ruby", "Cobalt", "Amber", "Jade", "Zircon", "Onyx",
    )

    private val LEGACY_PREFIXES: Set<String> = setOf(
        "astral", "quintessential", "bronze", "iron", "steel", "silver", "gold",
        "platinum", "titanium", "obsidian", "prism", "emerald", "sapphire", "diamond", "amethyst",
    )

    private val LEGACY_SUFFIXES: Set<String> = setOf("priestess")

    private val RULES: Map<String, EquipRule> = mapOf(
        "One-handed Weapon:Rapier" to EquipRule(
            key = "One-handed Weapon:Rapier", type = "One-handed Weapon", name = "Rapier", baseWeight = 0.65,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Battlecaster" to AffixTier.GOOD, "Swiftness" to AffixTier.USELESS, "Nimble" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS),
        ),
        "One-handed Weapon:Club" to EquipRule(
            key = "One-handed Weapon:Club", type = "One-handed Weapon", name = "Club", baseWeight = 0.35,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Balance" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.EXCELLENT, "Battlecaster" to AffixTier.USELESS, "Swiftness" to AffixTier.USELESS, "Nimble" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS),
        ),
        "One-handed Weapon:Axe" to EquipRule(
            key = "One-handed Weapon:Axe", type = "One-handed Weapon", name = "Axe", baseWeight = 0.25,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Battlecaster" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Ox" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS),
        ),
        "One-handed Weapon:Shortsword" to EquipRule(
            key = "One-handed Weapon:Shortsword", type = "One-handed Weapon", name = "Shortsword", baseWeight = 0.85,
            prefixes = mapOf("Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Swiftness" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Ox" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS),
        ),
        "One-handed Weapon:Wakizashi" to EquipRule(
            key = "One-handed Weapon:Wakizashi", type = "One-handed Weapon", name = "Wakizashi", baseWeight = 1.0,
            prefixes = mapOf("Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Nimble" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.GOOD, "Balance" to AffixTier.GOOD, "Swiftness" to AffixTier.GOOD, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS),
        ),
        "One-handed Weapon:Dagger" to EquipRule(
            key = "One-handed Weapon:Dagger", type = "One-handed Weapon", name = "Dagger", baseWeight = 0.9,
            prefixes = mapOf("Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Ethereal" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Nimble" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.USELESS, "Balance" to AffixTier.USELESS, "Swiftness" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Estoc" to EquipRule(
            key = "Two-handed Weapon:Estoc", type = "Two-handed Weapon", name = "Estoc", baseWeight = 0.65,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Battlecaster" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Ox" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Mace" to EquipRule(
            key = "Two-handed Weapon:Mace", type = "Two-handed Weapon", name = "Mace", baseWeight = 0.9,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Balance" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.GOOD, "Battlecaster" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Ox" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Scythe" to EquipRule(
            key = "Two-handed Weapon:Scythe", type = "Two-handed Weapon", name = "Scythe", baseWeight = 0.35,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Battlecaster" to AffixTier.USELESS, "Ox" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Longsword" to EquipRule(
            key = "Two-handed Weapon:Longsword", type = "Two-handed Weapon", name = "Longsword", baseWeight = 0.35,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Battlecaster" to AffixTier.USELESS, "Vampire" to AffixTier.USELESS, "Illithid" to AffixTier.USELESS, "Banshee" to AffixTier.USELESS, "Ox" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Katana" to EquipRule(
            key = "Two-handed Weapon:Katana", type = "Two-handed Weapon", name = "Katana", baseWeight = 1.0,
            prefixes = mapOf("Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.EXCELLENT, "Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Battlecaster" to AffixTier.EXCELLENT, "Balance" to AffixTier.GOOD, "Ox" to AffixTier.USELESS),
        ),
        "Two-handed Weapon:Swordchucks" to EquipRule(
            key = "Two-handed Weapon:Swordchucks", type = "Two-handed Weapon", name = "Swordchucks", baseWeight = 0.25,
            prefixes = mapOf("Ethereal" to AffixTier.EXCELLENT, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD),
            suffixes = mapOf("Slaughter" to AffixTier.EXCELLENT, "Ox" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS),
        ),
        "Staff:Oak Staff" to EquipRule(
            key = "Staff:Oak Staff", type = "Staff", name = "Oak Staff", baseWeight = 0.95,
            prefixes = mapOf("Hallowed" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.USELESS, "Demonic" to AffixTier.USELESS, "Tempestuous" to AffixTier.USELESS, "Shocking" to AffixTier.USELESS),
            suffixes = mapOf("Destruction" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Heimdall" to AffixTier.GOOD, "Earth-walker" to AffixTier.USELESS, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Staff:Willow Staff" to EquipRule(
            key = "Staff:Willow Staff", type = "Staff", name = "Willow Staff", baseWeight = 0.95,
            prefixes = mapOf("Demonic" to AffixTier.EXCELLENT, "Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.USELESS, "Hallowed" to AffixTier.USELESS, "Arctic" to AffixTier.USELESS, "Fiery" to AffixTier.USELESS),
            suffixes = mapOf("Destruction" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Fenrir" to AffixTier.GOOD, "Curse-weaver" to AffixTier.USELESS, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Staff:Katalox Staff" to EquipRule(
            key = "Staff:Katalox Staff", type = "Staff", name = "Katalox Staff", baseWeight = 0.95,
            prefixes = mapOf("Hallowed" to AffixTier.EXCELLENT, "Demonic" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.USELESS, "Tempestuous" to AffixTier.USELESS, "Shocking" to AffixTier.USELESS, "Arctic" to AffixTier.USELESS, "Fiery" to AffixTier.USELESS),
            suffixes = mapOf("Destruction" to AffixTier.EXCELLENT, "Heimdall" to AffixTier.GOOD, "Fenrir" to AffixTier.GOOD, "Focus" to AffixTier.GOOD, "Heaven-sent" to AffixTier.GOOD, "Demon-fiend" to AffixTier.GOOD, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Staff:Redwood Staff" to EquipRule(
            key = "Staff:Redwood Staff", type = "Staff", name = "Redwood Staff", baseWeight = 1.0,
            prefixes = mapOf("Tempestuous" to AffixTier.EXCELLENT, "Shocking" to AffixTier.EXCELLENT, "Arctic" to AffixTier.EXCELLENT, "Fiery" to AffixTier.EXCELLENT, "Ethereal" to AffixTier.USELESS, "Hallowed" to AffixTier.USELESS, "Demonic" to AffixTier.USELESS),
            suffixes = mapOf("Destruction" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Freyr" to AffixTier.GOOD, "Mjolnir" to AffixTier.GOOD, "Niflheim" to AffixTier.GOOD, "Surtr" to AffixTier.GOOD, "Elementalist" to AffixTier.GOOD, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Staff:Ebony Staff" to EquipRule(
            key = "Staff:Ebony Staff", type = "Staff", name = "Ebony Staff", baseWeight = 0.35,
            prefixes = mapOf("Hallowed" to AffixTier.GOOD, "Demonic" to AffixTier.GOOD, "Tempestuous" to AffixTier.GOOD, "Shocking" to AffixTier.GOOD, "Arctic" to AffixTier.GOOD, "Fiery" to AffixTier.GOOD, "Ethereal" to AffixTier.USELESS),
            suffixes = mapOf("Destruction" to AffixTier.EXCELLENT, "Focus" to AffixTier.EXCELLENT, "Heimdall" to AffixTier.GOOD, "Fenrir" to AffixTier.GOOD, "Freyr" to AffixTier.GOOD, "Mjolnir" to AffixTier.GOOD, "Niflheim" to AffixTier.GOOD, "Surtr" to AffixTier.GOOD, "Elementalist" to AffixTier.GOOD, "Heaven-sent" to AffixTier.GOOD, "Demon-fiend" to AffixTier.GOOD, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Shield:Force Shield" to EquipRule(
            key = "Shield:Force Shield", type = "Shield", name = "Force Shield", baseWeight = 0.35,
            prefixes = mapOf("Ruby" to AffixTier.GOOD, "Cobalt" to AffixTier.GOOD, "Amber" to AffixTier.GOOD, "Jade" to AffixTier.GOOD, "Zircon" to AffixTier.GOOD, "Onyx" to AffixTier.GOOD),
            suffixes = mapOf("Protection" to AffixTier.EXCELLENT, "Dampening" to AffixTier.GOOD, "Deflection" to AffixTier.GOOD, "Stoneskin" to AffixTier.GOOD, "Warding" to AffixTier.USELESS, "Turtle" to AffixTier.USELESS),
        ),
        "Shield:Tower Shield" to EquipRule(
            key = "Shield:Tower Shield", type = "Shield", name = "Tower Shield", baseWeight = 1.0,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Mithril" to AffixTier.GOOD),
            suffixes = mapOf("Barrier" to AffixTier.EXCELLENT, "Protection" to AffixTier.GOOD, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Turtle" to AffixTier.USELESS),
        ),
        "Shield:Kite Shield" to EquipRule(
            key = "Shield:Kite Shield", type = "Shield", name = "Kite Shield", baseWeight = 0.95,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Mithril" to AffixTier.GOOD, "Agile" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Barrier" to AffixTier.EXCELLENT, "Protection" to AffixTier.GOOD, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Turtle" to AffixTier.USELESS),
        ),
        "Shield:Buckler" to EquipRule(
            key = "Shield:Buckler", type = "Shield", name = "Buckler", baseWeight = 0.4,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Agile" to AffixTier.GOOD, "Mithril" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Barrier" to AffixTier.EXCELLENT, "Nimble" to AffixTier.GOOD, "Protection" to AffixTier.USELESS, "Fleet" to AffixTier.USELESS, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Turtle" to AffixTier.USELESS),
        ),
        "Cloth Armor:Phase" to EquipRule(
            key = "Cloth Armor:Phase", type = "Cloth Armor", name = "Phase", baseWeight = 1.0,
            prefixes = mapOf("Radiant" to AffixTier.EXCELLENT, "Charged" to AffixTier.EXCELLENT, "Mystic" to AffixTier.EXCELLENT, "Frugal" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Heimdall" to AffixTier.EXCELLENT, "Fenrir" to AffixTier.EXCELLENT, "Freyr" to AffixTier.EXCELLENT, "Mjolnir" to AffixTier.EXCELLENT, "Niflheim" to AffixTier.EXCELLENT, "Surtr" to AffixTier.EXCELLENT, "Elementalist" to AffixTier.EXCELLENT, "Heaven-sent" to AffixTier.EXCELLENT, "Demon-fiend" to AffixTier.EXCELLENT, "Earth-walker" to AffixTier.USELESS, "Curse-weaver" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Cloth Armor:Cotton" to EquipRule(
            key = "Cloth Armor:Cotton", type = "Cloth Armor", name = "Cotton", baseWeight = 0.9,
            prefixes = mapOf("Charged" to AffixTier.EXCELLENT, "Frugal" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Elementalist" to AffixTier.EXCELLENT, "Heaven-sent" to AffixTier.EXCELLENT, "Demon-fiend" to AffixTier.EXCELLENT, "Earth-walker" to AffixTier.USELESS, "Curse-weaver" to AffixTier.USELESS, "Protection" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
        ),
        "Cloth Armor:Gossamer" to EquipRule(
            key = "Cloth Armor:Gossamer", type = "Cloth Armor", name = "Gossamer", baseWeight = 0.6,
            prefixes = mapOf("Ruby" to AffixTier.GOOD, "Cobalt" to AffixTier.GOOD, "Amber" to AffixTier.GOOD, "Jade" to AffixTier.GOOD, "Zircon" to AffixTier.GOOD, "Onyx" to AffixTier.GOOD),
            suffixes = mapOf("Elementalist" to AffixTier.EXCELLENT, "Heaven-sent" to AffixTier.GOOD, "Demon-fiend" to AffixTier.GOOD, "Curse-weaver" to AffixTier.USELESS, "Earth-walker" to AffixTier.USELESS, "Fox" to AffixTier.USELESS, "Owl" to AffixTier.USELESS),
        ),
        "Cloth Armor:Ironsilk" to EquipRule(
            key = "Cloth Armor:Ironsilk", type = "Cloth Armor", name = "Ironsilk", baseWeight = 0.3,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Ruby" to AffixTier.GOOD, "Cobalt" to AffixTier.GOOD, "Amber" to AffixTier.GOOD, "Jade" to AffixTier.GOOD, "Zircon" to AffixTier.GOOD),
            suffixes = mapOf("Protection" to AffixTier.EXCELLENT, "Fleet" to AffixTier.GOOD, "Warding" to AffixTier.USELESS, "Raccoon" to AffixTier.USELESS, "Cheetah" to AffixTier.USELESS),
        ),
        "Light Armor:Shade" to EquipRule(
            key = "Light Armor:Shade", type = "Light Armor", name = "Shade", baseWeight = 0.85,
            prefixes = mapOf("Savage" to AffixTier.EXCELLENT, "Agile" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Shadowdancer" to AffixTier.EXCELLENT, "Arcanist" to AffixTier.EXCELLENT, "Fleet" to AffixTier.GOOD, "Negation" to AffixTier.USELESS),
            slots = mapOf("Body" to 0.8, "Legs" to 0.8, "Feet" to 0.8),
        ),
        "Light Armor:Drakehide" to EquipRule(
            key = "Light Armor:Drakehide", type = "Light Armor", name = "Drakehide", baseWeight = 0.8,
            prefixes = mapOf("Ruby" to AffixTier.GOOD, "Cobalt" to AffixTier.GOOD, "Amber" to AffixTier.GOOD, "Jade" to AffixTier.GOOD, "Zircon" to AffixTier.GOOD, "Onyx" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Protection" to AffixTier.USELESS, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Negation" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
            slots = mapOf("Body" to 0.75, "Legs" to 0.75, "Feet" to 0.75),
        ),
        "Light Armor:Kevlar" to EquipRule(
            key = "Light Armor:Kevlar", type = "Light Armor", name = "Kevlar", baseWeight = 0.95,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Ruby" to AffixTier.GOOD, "Cobalt" to AffixTier.GOOD, "Amber" to AffixTier.GOOD, "Jade" to AffixTier.GOOD, "Zircon" to AffixTier.GOOD, "Onyx" to AffixTier.GOOD),
            suffixes = mapOf("Battlecaster" to AffixTier.EXCELLENT, "Protection" to AffixTier.USELESS, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Negation" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
            slots = mapOf("Body" to 0.8, "Legs" to 0.8, "Feet" to 0.8),
        ),
        "Light Armor:Leather" to EquipRule(
            key = "Light Armor:Leather", type = "Light Armor", name = "Leather", baseWeight = 0.3,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Agile" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Protection" to AffixTier.GOOD, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Negation" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
        ),
        "Heavy Armor:Power" to EquipRule(
            key = "Heavy Armor:Power", type = "Heavy Armor", name = "Power", baseWeight = 1.0,
            prefixes = mapOf("Savage" to AffixTier.EXCELLENT, "Mithril" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Balance" to AffixTier.EXCELLENT, "Slaughter" to AffixTier.EXCELLENT, "Protection" to AffixTier.GOOD, "Warding" to AffixTier.USELESS),
        ),
        "Heavy Armor:Reactive" to EquipRule(
            key = "Heavy Armor:Reactive", type = "Heavy Armor", name = "Reactive", baseWeight = 0.95,
            prefixes = mapOf("Mithril" to AffixTier.EXCELLENT, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Barrier" to AffixTier.EXCELLENT, "Protection" to AffixTier.GOOD, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
        ),
        "Heavy Armor:Chain" to EquipRule(
            key = "Heavy Armor:Chain", type = "Heavy Armor", name = "Chain", baseWeight = 0.3,
            prefixes = mapOf("Reinforced" to AffixTier.EXCELLENT, "Mithril" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Protection" to AffixTier.EXCELLENT, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
        ),
        "Heavy Armor:Plate" to EquipRule(
            key = "Heavy Armor:Plate", type = "Heavy Armor", name = "Plate", baseWeight = 0.35,
            prefixes = mapOf("Shielding" to AffixTier.EXCELLENT, "Mithril" to AffixTier.GOOD, "Ruby" to AffixTier.USELESS, "Cobalt" to AffixTier.USELESS, "Amber" to AffixTier.USELESS, "Jade" to AffixTier.USELESS, "Zircon" to AffixTier.USELESS, "Onyx" to AffixTier.USELESS),
            suffixes = mapOf("Protection" to AffixTier.GOOD, "Dampening" to AffixTier.USELESS, "Deflection" to AffixTier.USELESS, "Stoneskin" to AffixTier.USELESS, "Warding" to AffixTier.USELESS, "Fire-eater" to AffixTier.USELESS, "Frost-born" to AffixTier.USELESS, "Thunder-child" to AffixTier.USELESS, "Wind-waker" to AffixTier.USELESS, "Thrice-blessed" to AffixTier.USELESS, "Spirit-ward" to AffixTier.USELESS),
        ),
    )

    private val PREFIX_MAP_LOWER: Map<String, String> = KNOWN_PREFIXES.associateBy { it.lowercase(Locale.US) }

    private val QUALITY_TOKENS: Map<String, String> = mapOf(
        "ultimate" to "Ultimate",
        "peerless+" to "Peerless+",
        "peerless" to "Peerless",
        "legendary" to "Legendary",
        "magnificent" to "Magnificent",
        "exquisite" to "Exquisite",
        "superior" to "Superior",
        "fine" to "Fine",
        "average" to "Average",
        "fair" to "Fair",
        "crude" to "Crude",
        "flimsy" to "Flimsy",
    )

    private val SUFFIX_NORMALIZE: Map<String, String> = mapOf(
        "heaven-sent" to "Heaven-sent",
        "demon-fiend" to "Demon-fiend",
        "earth-walker" to "Earth-walker",
        "curse-weaver" to "Curse-weaver",
        "fire-eater" to "Fire-eater",
        "frost-born" to "Frost-born",
        "thunder-child" to "Thunder-child",
        "wind-waker" to "Wind-waker",
        "thrice-blessed" to "Thrice-blessed",
        "spirit-ward" to "Spirit-ward",
        "bansheee" to "Banshee",
    )

    fun rate(detail: EquipmentDetail): EquipExcellenceRating? {
        val rawName = detail.name.trim()
            .replace(Regex("""^[▲🔺⚠\s]+"""), "")
            .trim()
        if (rawName.isBlank()) return null

        val avgRoll = EquipmentStatScaler.computeAverageRollPercent(detail)
        val evaluatedStats = countEvaluatedStats(detail)

        val parsed = parseItemName(rawName, detail.quality, detail.category)
        val rule = parsed.ruleKey?.let { RULES[it] }

        // 旧版收藏物（Astral / Quintessential / Priestess / Flimsy / 旧材质等级前缀）单独标示
        if (parsed.isLegacyCollectible) {
            val rollVal = avgRoll ?: 50.0
            return EquipExcellenceRating(
                scorePercent = round(rollVal * 10.0),
                grade = "收藏",
                evaluatedStats = evaluatedStats,
                tone = StatHighlightTone.MID,
                avgRollPercent = avgRoll,
                breakdown = EquipRatingBreakdown(
                    ruleKey = rule?.key ?: detail.category.ifBlank { "Legacy" },
                    baseScore = 0.0,
                    prefixScore = 0.0,
                    suffixScore = 0.0,
                    qualityScore = 0.0,
                    rollScore = 0.0,
                    phaseScore = 0.0,
                    synergyScore = 0.0,
                    prefixLabel = parsed.prefix,
                    prefixTier = null,
                    suffixLabel = parsed.suffix,
                    suffixTier = null,
                    synergyHits = emptyList(),
                    isLegacyCollectible = true,
                ),
            )
        }

        // 若无法匹配到 33 条规则（极端罕见），退回保守评分
        if (rule == null) {
            val fallbackRoll = avgRoll ?: return null
            val fallbackScore = round(fallbackRoll * 7.5)
            val fallbackGrade = when {
                fallbackScore >= 660.0 -> "A"
                fallbackScore >= 520.0 -> "B"
                fallbackScore >= 360.0 -> "C"
                else -> "D"
            }
            return EquipExcellenceRating(
                scorePercent = fallbackScore,
                grade = fallbackGrade,
                evaluatedStats = evaluatedStats,
                tone = EquipmentStatScaler.averageRollTone(fallbackRoll),
                avgRollPercent = avgRoll,
                breakdown = null,
            )
        }

        val (slotWeight, slotNoteZh, slotNoteEn) = resolveSmartSlotWeight(rule, parsed)
        val qWeight = QUALITY_WEIGHTS[parsed.qualityKey] ?: 0.58
        val qualityFit = ((qWeight - 0.25) / 0.75).coerceIn(0.0, 1.0)

        val pTier = when {
            parsed.prefix == null -> AffixTier.MISSING
            else -> rule.prefixes[parsed.prefix] ?: AffixTier.UNRANKED
        }
        val sTier = when {
            parsed.suffix == null -> AffixTier.MISSING
            else -> rule.suffixes[parsed.suffix] ?: AffixTier.UNRANKED
        }

        var synergyPoints = 0.0
        val synergyHits = mutableListOf<String>()
        if (parsed.prefix != null && parsed.suffix != null) {
            val key = "${parsed.prefix}+${parsed.suffix}"
            val pts = SYNERGIES[key]
            if (pts != null) {
                synergyPoints += pts
                val intPts = round(pts).toInt()
                val sign = if (intPts >= 0) "+" else ""
                synergyHits += "$key ($sign$intPts)"
            }
        }

        val weightedRollResult = computeWeightedRoll(detail, rule, parsed)
        val weightedRoll = weightedRollResult?.weightedPercent
        val rawEffectiveRoll = (weightedRoll ?: avgRoll ?: 50.0).coerceAtLeast(0.0)
        // 支持属性融合后的 Peerless+（Base > 200 即 Roll > 100%）：超出 100% 部分最多额外 +20 分
        val baseRollScore = 230.0 * (rawEffectiveRoll.coerceAtMost(100.0) / 100.0)
        val fusionOverflowScore = if (rawEffectiveRoll > 100.0) {
            ((rawEffectiveRoll - 100.0) * 0.4).coerceAtMost(20.0)
        } else {
            0.0
        }

        val baseScore = 220.0 * rule.baseWeight.coerceIn(0.0, 1.0) * (0.5 + 0.5 * slotWeight)
        val prefixScore = 140.0 * pTier.weight
        val suffixScore = 180.0 * sTier.weight
        val qualityScore = 150.0 * qualityFit
        val rollScore = baseRollScore + fusionOverflowScore
        val phaseScore = 0.0
        val synergyScore = synergyPoints

        val (upgradeNoteZh, upgradeNoteEn) = buildUpgradeStatusNote(detail, parsed.qualityKey, rawEffectiveRoll)

        val total = (baseScore + prefixScore + suffixScore + qualityScore + rollScore + phaseScore + synergyScore)
            .coerceIn(0.0, 1000.0)
        val roundedTotal = round(total)

        val grade = when {
            roundedTotal >= 880.0 -> "S+"
            roundedTotal >= 780.0 -> "S"
            roundedTotal >= 660.0 -> "A"
            roundedTotal >= 520.0 -> "B"
            roundedTotal >= 360.0 -> "C"
            else -> "D"
        }
        val tone = when (grade) {
            "S+", "S" -> StatHighlightTone.GOOD
            "A", "B" -> StatHighlightTone.MID
            else -> StatHighlightTone.LOW
        }

        return EquipExcellenceRating(
            scorePercent = roundedTotal,
            grade = grade,
            evaluatedStats = evaluatedStats,
            tone = tone,
            avgRollPercent = avgRoll,
            weightedRollPercent = weightedRoll,
            breakdown = EquipRatingBreakdown(
                ruleKey = rule.key,
                baseScore = round(baseScore),
                prefixScore = round(prefixScore),
                suffixScore = round(suffixScore),
                qualityScore = round(qualityScore),
                rollScore = round(rollScore),
                phaseScore = 0.0,
                synergyScore = round(synergyScore),
                prefixLabel = parsed.prefix,
                prefixTier = pTier,
                suffixLabel = parsed.suffix,
                suffixTier = sTier,
                synergyHits = synergyHits,
                isLegacyCollectible = false,
                weightedRollPercent = weightedRoll,
                coreStatHighlights = weightedRollResult?.coreHighlights.orEmpty(),
                slotWeightNoteZh = slotNoteZh,
                slotWeightNoteEn = slotNoteEn,
                upgradeNoteZh = upgradeNoteZh,
                upgradeNoteEn = upgradeNoteEn,
            ),
        )
    }

    private data class ParsedItem(
        val qualityKey: String,
        val prefix: String?,
        val suffix: String?,
        val ruleKey: String?,
        val slot: String,
        val isLegacyCollectible: Boolean,
    )

    private fun parseItemName(
        rawName: String,
        qualityEnum: EquipmentQuality,
        categoryHint: String,
    ): ParsedItem {
        val cleaned = rawName.replace(Regex("\\s+"), " ").trim()
        var isLegacy = false

        val ofIdx = cleaned.indexOf(" of ", ignoreCase = true)
        val corePart = if (ofIdx > 0) cleaned.substring(0, ofIdx).trim() else cleaned
        val rawSuffix = if (ofIdx > 0) {
            cleaned.substring(ofIdx + 4).trim().removePrefix("the ").removePrefix("The ").trim()
        } else null
        val suffix = rawSuffix?.let { s ->
            val low = s.lowercase(Locale.US)
            if (low in LEGACY_SUFFIXES) isLegacy = true
            SUFFIX_NORMALIZE[low] ?: s.replaceFirstChar { it.uppercaseChar() }
        }

        val words = corePart.split(" ").filter { it.isNotBlank() }.toMutableList()
        var qualityKey = when (qualityEnum) {
            EquipmentQuality.PEERLESS -> "Peerless"
            EquipmentQuality.LEGENDARY -> "Legendary"
            EquipmentQuality.MAGNIFICENT -> "Magnificent"
            EquipmentQuality.EXQUISITE -> "Exquisite"
            EquipmentQuality.SUPERIOR -> "Superior"
            EquipmentQuality.FINE -> "Fine"
            EquipmentQuality.AVERAGE -> "Average"
            EquipmentQuality.FAIR -> "Fair"
            EquipmentQuality.CRUDE -> "Crude"
            EquipmentQuality.FLIMSY -> "Flimsy"
            EquipmentQuality.UNKNOWN -> "Superior"
        }
        if (words.isNotEmpty()) {
            val firstLow = words.first().lowercase(Locale.US)
            val matchedQ = QUALITY_TOKENS[firstLow]
            if (matchedQ != null) {
                qualityKey = matchedQ
                if (firstLow == "flimsy") isLegacy = true
                words.removeAt(0)
            }
        }

        var prefix: String? = null
        if (words.size >= 2) {
            val pLow = words.first().lowercase(Locale.US)
            if (pLow in LEGACY_PREFIXES) {
                isLegacy = true
                prefix = words.removeAt(0)
            } else {
                val canonical = PREFIX_MAP_LOWER[pLow]
                if (canonical != null) {
                    prefix = canonical
                    words.removeAt(0)
                }
            }
        }

        val baseStr = words.joinToString(" ")
        val baseLow = baseStr.lowercase(Locale.US)
        val slot = detectSlot(baseLow)
        val ruleKey = detectRuleKey(baseLow, categoryHint.lowercase(Locale.US))

        return ParsedItem(
            qualityKey = qualityKey,
            prefix = prefix,
            suffix = suffix,
            ruleKey = ruleKey,
            slot = slot,
            isLegacyCollectible = isLegacy,
        )
    }

    private fun detectSlot(baseLow: String): String = when {
        baseLow.contains("cap") || baseLow.contains("helm") || baseLow.contains("coif") -> "Head"
        baseLow.contains("robe") || baseLow.contains("breastplate") || baseLow.contains("cuirass") ||
            baseLow.contains("armor") || baseLow.contains("tunic") -> "Body"
        baseLow.contains("glove") || baseLow.contains("gauntlet") || baseLow.contains("bracer") ||
            baseLow.contains("mitt") -> "Hands"
        baseLow.contains("pant") || baseLow.contains("legging") || baseLow.contains("greave") ||
            baseLow.contains("trouser") -> "Legs"
        baseLow.contains("shoe") || baseLow.contains("boot") || baseLow.contains("sabaton") ||
            baseLow.contains("slipper") -> "Feet"
        else -> "Head"
    }

    private fun detectRuleKey(baseLow: String, catLow: String): String? = when {
        baseLow.contains("redwood") -> "Staff:Redwood Staff"
        baseLow.contains("katalox") -> "Staff:Katalox Staff"
        baseLow.contains("willow") -> "Staff:Willow Staff"
        baseLow.contains("ebony") -> "Staff:Ebony Staff"
        baseLow.contains("oak") -> "Staff:Oak Staff"
        baseLow.contains("tower shield") -> "Shield:Tower Shield"
        baseLow.contains("kite shield") -> "Shield:Kite Shield"
        baseLow.contains("force shield") -> "Shield:Force Shield"
        baseLow.contains("buckler") -> "Shield:Buckler"
        baseLow.contains("phase") -> "Cloth Armor:Phase"
        baseLow.contains("cotton") -> "Cloth Armor:Cotton"
        baseLow.contains("gossamer") -> "Cloth Armor:Gossamer"
        baseLow.contains("ironsilk") || baseLow.contains("silk") -> "Cloth Armor:Ironsilk"
        baseLow.contains("shade") -> "Light Armor:Shade"
        baseLow.contains("drakehide") -> "Light Armor:Drakehide"
        baseLow.contains("kevlar") -> "Light Armor:Kevlar"
        baseLow.contains("leather") -> "Light Armor:Leather"
        baseLow.contains("power") -> "Heavy Armor:Power"
        baseLow.contains("reactive") -> "Heavy Armor:Reactive"
        baseLow.contains("chainmail") || baseLow.contains("chain") -> "Heavy Armor:Chain"
        baseLow.contains("plate") && !baseLow.contains("breastplate") -> "Heavy Armor:Plate"
        baseLow.contains("wakizashi") -> "One-handed Weapon:Wakizashi"
        baseLow.contains("shortsword") -> "One-handed Weapon:Shortsword"
        baseLow.contains("dagger") -> "One-handed Weapon:Dagger"
        baseLow.contains("rapier") -> "One-handed Weapon:Rapier"
        baseLow.contains("club") -> "One-handed Weapon:Club"
        baseLow.contains("axe") -> "One-handed Weapon:Axe"
        baseLow.contains("katana") -> "Two-handed Weapon:Katana"
        baseLow.contains("estoc") -> "Two-handed Weapon:Estoc"
        baseLow.contains("mace") -> "Two-handed Weapon:Mace"
        baseLow.contains("scythe") -> "Two-handed Weapon:Scythe"
        baseLow.contains("longsword") -> "Two-handed Weapon:Longsword"
        baseLow.contains("swordchucks") -> "Two-handed Weapon:Swordchucks"
        catLow.contains("staff") -> "Staff:Redwood Staff"
        else -> null
    }

    private fun countEvaluatedStats(detail: EquipmentDetail): Int {
        var count = 0
        detail.highlights.forEach { if (EquipmentStatScaler.parseBaseRoll(it) != null) count++ }
        detail.combatStats.forEach { if (EquipmentStatScaler.parseBaseRoll(it.baseRoll) != null) count++ }
        detail.statGroups.forEach { g -> g.entries.forEach { if (EquipmentStatScaler.parseBaseRoll(it.baseRoll) != null) count++ } }
        return count
    }

    // ─── 分项属性加权 Roll 引擎（基于 06_equipment_stat_usefulness.csv 0–5 权重矩阵） ───

    private data class WeightedRollResult(
        val weightedPercent: Double,
        val coreHighlights: List<String>,
    )

    private data class WeightedStatSample(
        val label: String,
        val percent: Double,
        val weight: Double,
    )

    private val PREFIX_TO_ELEM: Map<String, String> = mapOf(
        "Fiery" to "fire",
        "Arctic" to "cold",
        "Shocking" to "elec",
        "Tempestuous" to "wind",
        "Hallowed" to "holy",
        "Demonic" to "dark",
    )

    private val SUFFIX_TO_ELEM: Map<String, String> = mapOf(
        "Surtr" to "fire",
        "Niflheim" to "cold",
        "Mjolnir" to "elec",
        "Freyr" to "wind",
        "Heimdall" to "holy",
        "Fenrir" to "dark",
    )

    private fun computeWeightedRoll(
        detail: EquipmentDetail,
        rule: EquipRule,
        parsed: ParsedItem,
    ): WeightedRollResult? {
        val config = EquipmentStatScaler.qualityConfig(detail) ?: return null
        val matchedElements = resolveItemElements(rule, parsed)
        val samples = mutableListOf<WeightedStatSample>()

        fun addSample(label: String, groupTitle: String?, base: Double) {
            val pct = EquipmentStatScaler.computeStatPercent(base, config)
            val w = statWeightForEquip(
                rawLabel = label,
                rawGroupTitle = groupTitle,
                rule = rule,
                parsed = parsed,
                matchedElements = matchedElements,
            )
            if (w > 0.0) {
                samples += WeightedStatSample(label = label, percent = pct, weight = w)
            }
        }

        detail.highlights.forEach { line ->
            val base = EquipmentStatScaler.parseBaseRoll(line) ?: return@forEach
            val label = line.substringBefore(":").trim().ifBlank { line.substringBefore("(").trim() }
            addSample(label, "Highlight", base)
        }
        detail.combatStats.forEach { entry ->
            val base = EquipmentStatScaler.parseBaseRoll(entry.baseRoll) ?: return@forEach
            addSample(entry.label, null, base)
        }
        detail.statGroups.forEach { group ->
            group.entries.forEach { entry ->
                val base = EquipmentStatScaler.parseBaseRoll(entry.baseRoll) ?: return@forEach
                addSample(entry.label, group.title, base)
            }
        }

        if (samples.isEmpty()) return null
        val weightSum = samples.sumOf { it.weight }
        if (weightSum <= 0.0) return null
        val weightedPct = round1(samples.sumOf { it.percent * it.weight } / weightSum)

        val coreHighlights = samples
            .sortedWith(compareByDescending<WeightedStatSample> { it.weight }.thenByDescending { it.percent })
            .take(3)
            .map { s ->
                val wLabel = if (s.weight == s.weight.toInt().toDouble()) {
                    "×${s.weight.toInt()}"
                } else {
                    String.format(Locale.US, "×%.1f", s.weight)
                }
                "${s.label} ${String.format(Locale.US, "%.0f%%", s.percent)}($wLabel)"
            }

        return WeightedRollResult(
            weightedPercent = weightedPct,
            coreHighlights = coreHighlights,
        )
    }

    /** 推断装备对应的有效元素集合（前缀/后缀优先；无元素词缀时按法杖木材天然元素兜底）。 */
    private fun resolveItemElements(rule: EquipRule, parsed: ParsedItem): Set<String> {
        val elems = linkedSetOf<String>()
        parsed.prefix?.let { PREFIX_TO_ELEM[it] }?.let { elems += it }
        parsed.suffix?.let { SUFFIX_TO_ELEM[it] }?.let { elems += it }
        if (elems.isNotEmpty()) return elems
        if (rule.type == "Staff") {
            return when (rule.name) {
                "Redwood Staff" -> setOf("fire", "cold", "elec", "wind")
                "Oak Staff" -> setOf("holy", "fire", "cold")
                "Willow Staff" -> setOf("dark", "elec", "wind")
                "Katalox Staff" -> setOf("holy", "dark")
                else -> setOf("fire", "cold", "elec", "wind", "holy", "dark")
            }
        }
        return emptySet()
    }

    /**
     * 按 06_equipment_stat_usefulness.csv（0–5 刻度）为单条带 Base Roll 的装备属性赋权。
     * 返回 0.0 表示该属性对当前装备定位无关或错元素（不计入加权均值）。
     */
    private fun statWeightForEquip(
        rawLabel: String,
        rawGroupTitle: String?,
        rule: EquipRule,
        parsed: ParsedItem,
        matchedElements: Set<String>,
    ): Double {
        val label = rawLabel.trim().lowercase(Locale.US)
        val group = rawGroupTitle?.trim()?.lowercase(Locale.US).orEmpty()

        // 0.91 已移除独立暴击率，旧装备若残留 Crit Chance 不再给高权
        if (label.contains("crit chance") || label == "attack critical" || label == "magic critical") {
            return 0.0
        }

        val isSpellDamageGroup = group.contains("spell damage") || group.contains("法伤")
        val isProfGroup = group.contains("proficiency") || group.contains("熟练")
        val isPrimaryGroup = group.contains("primary") || group.contains("主属性")
        val isMitGroup = group.contains("mitigation") || group.contains("抗性") || group.contains("减伤")
        val isProcOrStrike = group.contains("proc") || group.contains("highlight") ||
            label.contains("strike") || label.contains("bleed") || label.contains("stun") ||
            label.contains("penetrat") || label.contains("siphon") || label.contains("ether tap")

        val isMage1HWeapon = rule.type == "One-handed Weapon" &&
            (parsed.suffix == "Battlecaster" || parsed.suffix == "Focus")
        val isMageShield = rule.type == "Shield" && parsed.suffix == "Battlecaster"
        val isMageLightArmor = rule.type == "Light Armor" &&
            (parsed.suffix == "Arcanist" || parsed.suffix == "Battlecaster")

        fun elemMatches(lbl: String): Boolean {
            val e = when {
                lbl.contains("fire") -> "fire"
                lbl.contains("cold") -> "cold"
                lbl.contains("elec") -> "elec"
                lbl.contains("wind") -> "wind"
                lbl.contains("holy") -> "holy"
                lbl.contains("dark") -> "dark"
                else -> null
            } ?: return true
            return matchedElements.isEmpty() || e in matchedElements
        }

        return when {
            rule.type == "Staff" -> when {
                label.contains("magic damage") -> 5.0
                isSpellDamageGroup -> if (elemMatches(label)) 5.0 else 0.0
                label.contains("magic accuracy") -> 5.0
                isProfGroup -> when {
                    label.contains("elemental") -> if (matchedElements.isEmpty() || matchedElements.any { it in setOf("fire", "cold", "elec", "wind") }) 5.0 else 0.0
                    label.contains("divine") -> if (matchedElements.isEmpty() || "holy" in matchedElements) 5.0 else 0.0
                    label.contains("forbidden") -> if (matchedElements.isEmpty() || "dark" in matchedElements) 5.0 else 0.0
                    label.contains("deprecat") || label.contains("support") -> 3.0
                    else -> 2.0
                }
                label.contains("magic crit") -> 4.0
                label.contains("cast speed") -> 4.0
                label.contains("counter-resist") -> 3.0
                label.contains("mana conservation") -> 3.0
                label.contains("ether tap") -> 2.0
                isPrimaryGroup -> when {
                    label.contains("int") || label.contains("wis") || label.contains("end") || label.contains("agi") -> 4.0
                    else -> 0.5
                }
                else -> 0.0
            }

            isMage1HWeapon -> when {
                label.contains("magic accuracy") || label.contains("mana conservation") ||
                    label.contains("cast speed") || label.contains("magic damage") -> 5.0
                isSpellDamageGroup -> if (elemMatches(label)) 5.0 else 0.0
                isProfGroup -> if (label.contains("elemental") || label.contains("divine") || label.contains("forbidden")) 5.0 else 2.0
                label.contains("magic crit") -> 4.0
                label.contains("counter-resist") || label.contains("resist") || label.contains("magical mitigation") -> 3.0
                label.contains("parry") || label.contains("ether tap") -> 2.0
                isPrimaryGroup -> when {
                    label.contains("int") || label.contains("wis") || label.contains("end") || label.contains("agi") -> 4.0
                    label.contains("dex") -> 2.0
                    else -> 1.0
                }
                else -> 0.5
            }

            rule.type == "One-handed Weapon" || rule.type == "Two-handed Weapon" -> when {
                label.contains("attack damage") || (label.contains("damage") && !label.contains("magic") && !label.contains("crit") && !label.contains("mitigation")) -> 5.0
                label.contains("attack accuracy") -> 5.0
                label.contains("attack crit") -> 4.5
                label.contains("attack speed") -> when (rule.name) {
                    "Wakizashi", "Dagger" -> 5.0
                    "Katana", "Estoc", "Mace", "Scythe", "Longsword", "Swordchucks" -> 4.5
                    else -> 3.5
                }
                label.contains("parry") -> if (rule.name == "Wakizashi" || rule.name == "Dagger") 5.0 else 4.0
                label.contains("block") -> if (rule.type == "Two-handed Weapon") 2.0 else 0.0
                isProcOrStrike -> when {
                    label.contains("strike") -> 1.5
                    label.contains("ether tap") -> 1.0
                    else -> if (rule.type == "Two-handed Weapon") 5.0 else 4.5
                }
                isPrimaryGroup -> when {
                    label.contains("str") || label.contains("dex") || label.contains("end") || label.contains("agi") -> 4.0
                    label.contains("wis") -> 2.0
                    label.contains("int") -> 1.0
                    else -> 2.0
                }
                label.contains("physical mitigation") || label.contains("magical mitigation") || label.contains("evade") || label.contains("resist") -> 3.0
                else -> 0.0
            }

            rule.type == "Cloth Armor" -> when {
                isSpellDamageGroup -> if (elemMatches(label)) 5.0 else 0.0
                isProfGroup -> if (label.contains("elemental") || label.contains("divine") || label.contains("forbidden")) 5.0 else 3.0
                label.contains("magic accuracy") -> 5.0
                label.contains("magic damage") || label.contains("cast speed") || label.contains("magic crit") -> 4.0
                label.contains("evade") || label.contains("magical mitigation") || label.contains("resist") -> 4.0
                label.contains("mana conservation") || label.contains("physical mitigation") || label.contains("counter-resist") -> 3.0
                isMitGroup -> 3.0
                isPrimaryGroup -> when {
                    label.contains("int") || label.contains("wis") || label.contains("end") || label.contains("agi") -> 4.0
                    else -> 1.0
                }
                else -> 0.0
            }

            isMageLightArmor -> when {
                label.contains("magic accuracy") || label.contains("mana conservation") ||
                    label.contains("cast speed") || label.contains("magic damage") -> 5.0
                isSpellDamageGroup -> if (elemMatches(label)) 5.0 else 0.0
                label.contains("evade") || label.contains("magical mitigation") -> 4.0
                label.contains("physical mitigation") || label.contains("resist") || isMitGroup -> 3.5
                isPrimaryGroup -> when {
                    label.contains("int") || label.contains("wis") || label.contains("end") || label.contains("agi") -> 4.0
                    else -> 1.5
                }
                else -> 1.0
            }

            rule.type == "Light Armor" -> when {
                label.contains("attack speed") || label.contains("attack accuracy") || label.contains("attack damage") -> 4.5
                label.contains("attack crit") || label.contains("evade") -> 4.0
                label.contains("physical mitigation") || label.contains("magical mitigation") || label.contains("parry") || label.contains("resist") -> 3.5
                isMitGroup -> if (label.contains("crush") || label.contains("slash") || label.contains("pierc")) 3.0 else 2.0
                isPrimaryGroup -> when {
                    label.contains("str") || label.contains("dex") || label.contains("end") || label.contains("agi") -> 4.0
                    label.contains("wis") -> 2.0
                    else -> 1.0
                }
                else -> 0.0
            }

            rule.type == "Heavy Armor" -> when {
                label.contains("physical mitigation") || label.contains("block") -> 5.0
                label.contains("attack damage") || label.contains("attack accuracy") || label.contains("attack crit") -> 4.0
                label.contains("magical mitigation") || label.contains("parry") -> 4.0
                label.contains("resist") || label.contains("evade") -> 3.0
                isMitGroup -> if (label.contains("crush") || label.contains("slash") || label.contains("pierc")) 3.5 else 2.0
                isPrimaryGroup -> when {
                    label.contains("str") || label.contains("dex") || label.contains("end") || label.contains("agi") -> 4.0
                    label.contains("wis") -> 2.0
                    else -> 1.0
                }
                else -> 0.0
            }

            isMageShield -> when {
                label.contains("magic accuracy") || label.contains("mana conservation") || label.contains("cast speed") -> 5.0
                label.contains("block") -> 4.0
                label.contains("physical mitigation") || label.contains("magical mitigation") || label.contains("resist") -> 3.0
                isMitGroup -> 2.5
                isPrimaryGroup -> if (label.contains("int") || label.contains("wis") || label.contains("end") || label.contains("agi")) 4.0 else 1.0
                else -> 1.0
            }

            rule.type == "Shield" -> when {
                label.contains("block") -> 5.0
                label.contains("physical mitigation") -> 4.0
                label.contains("magical mitigation") || label.contains("resist") -> 3.0
                isMitGroup -> if (label.contains("crush") || label.contains("slash") || label.contains("pierc")) 3.5 else 2.0
                isPrimaryGroup -> if (label.contains("str") || label.contains("dex") || label.contains("end") || label.contains("agi")) 4.0 else 1.5
                else -> 0.5
            }

            else -> 1.0
        }
    }

    /**
     * 0.91 部位物理修正（对照 06_数值有用程度_玩家与装备.md 第 3.1 / 3.2 / 3.5 节）：
     * - 熟练度布甲：头/手/鞋机会成本更低（1.0），身/腿放弃大额 EDB/PAB（0.88）
     * - 暗影·秘法(Arcanist)：脚(×0.6)/腿(×1.0)远优于头(×4.0)/手(×2.4)
     * - 物理暗影：腿/身零负重收益最高（1.0）
     * - 重甲：头/手/脚低负重（1.0），身/腿稍高负重（0.96）
     */
    private fun resolveSmartSlotWeight(rule: EquipRule, parsed: ParsedItem): Triple<Double, String?, String?> {
        val slot = parsed.slot
        val suffix = parsed.suffix
        val isProfSuffix = suffix == "Elementalist" || suffix == "Heaven-sent" || suffix == "Demon-fiend"
        return when {
            rule.type == "Cloth Armor" && isProfSuffix -> when (slot) {
                "Body", "Legs" -> Triple(
                    0.88,
                    "熟练度占身/腿位（放弃高额 EDB/主属性预算，略降权）",
                    "Proficiency on Body/Legs (higher EDB/PAB opportunity cost)",
                )
                else -> Triple(
                    1.0,
                    "熟练度占头/手/鞋位（推荐低机会成本槽位）",
                    "Proficiency on Cap/Gloves/Shoes (ideal low-cost slot)",
                )
            }
            rule.key == "Light Armor:Shade" && suffix == "Arcanist" -> when (slot) {
                "Feet" -> Triple(1.0, "秘法脚位（干涉系数 ×0.6，最优混搭位）", "Arcanist Feet (0.6× interference, best mix slot)")
                "Legs" -> Triple(0.95, "秘法腿位（干涉系数 ×1.0，次优混搭位）", "Arcanist Legs (1.0× interference)")
                "Body" -> Triple(0.85, "秘法身位（干涉系数 ×2.0）", "Arcanist Body (2.0× interference)")
                "Hands" -> Triple(0.78, "秘法手位（干涉系数 ×2.4，干涉偏高）", "Arcanist Hands (2.4× interference)")
                else -> Triple(0.72, "秘法头位（干涉系数 ×4.0，干涉最高）", "Arcanist Head (4.0× highest interference)")
            }
            rule.key == "Light Armor:Shade" -> when (slot) {
                "Body", "Legs" -> Triple(1.0, "暗影身/腿（零负重替代重甲最高收益位）", "Shade Body/Legs (max 0-burden savings)")
                else -> Triple(0.92, null, null)
            }
            rule.type == "Heavy Armor" -> when (slot) {
                "Body", "Legs" -> Triple(0.96, null, null)
                else -> Triple(1.0, null, null)
            }
            else -> Triple(rule.slots[slot] ?: 1.0, null, null)
        }
    }

    /**
     * 独立展示养成/强化轴状态（不与固有胚子分混淆，防止误把已强化过渡装当神胚、或把未魂绑无双当低分）。
     */
    private fun buildUpgradeStatusNote(
        detail: EquipmentDetail,
        qualityKey: String,
        effectiveRoll: Double,
    ): Pair<String?, String?> {
        val tier = EquipmentStatScaler.parseTierInfo(detail)
        val isUnassigned = EquipmentStatScaler.isUnassignedLevel(detail)
        return when {
            tier.isSoulbound -> {
                val totalForge = (tier.tierUp + tier.tierIw).coerceAtLeast(0)
                val maxCap = (tier.tierMax * 2).coerceAtLeast(totalForge)
                val fusionTagZh = if (effectiveRoll > 100.0) " · 属性融合无双+" else ""
                val fusionTagEn = if (effectiveRoll > 100.0) " · Stat-Fused Peerless+" else ""
                "养成轴：魂绑随等级缩放 · 已强化 $totalForge/$maxCap (+${totalForge}%基础/+${totalForge * 2}%伤害/+$totalForge 护符点)$fusionTagZh" to
                    "Growth: Soulbound scales w/ Lv · Forged $totalForge/$maxCap (+${totalForge}% base/+${totalForge * 2}% dmg/+$totalForge CP)$fusionTagEn"
            }
            isUnassigned -> {
                val fuseHintZh = if (qualityKey == "Legendary" && effectiveRoll >= 85.0) " · 可作高Roll融合材料" else ""
                val fuseHintEn = if (qualityKey == "Legendary" && effectiveRoll >= 85.0) " · Strong Stat Fusion fodder" else ""
                "养成轴：未定级（装备后自动按当前等级缩放）$fuseHintZh" to
                    "Growth: Unassigned Lv (scales on equip)$fuseHintEn"
            }
            tier.level != null -> {
                val fuseHintZh = if (qualityKey == "Legendary" && effectiveRoll >= 85.0) " · 高Roll传奇可融合" else ""
                val fuseHintEn = if (qualityKey == "Legendary" && effectiveRoll >= 85.0) " · High-Roll Fusion candidate" else ""
                "养成轴：定级 Lv.${tier.level}（高于此等级不缩放，需魂绑解锁随级缩放与护符）$fuseHintZh" to
                    "Growth: Fixed Lv.${tier.level} (no scaling above Lv.${tier.level} until Soulbound)$fuseHintEn"
            }
            else -> null to null
        }
    }

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
}
