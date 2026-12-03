package com.hentaiverse.app.feature.bazaar.data

import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

data class MonsterClassStats(
    val str: Int,
    val dex: Int,
    val agi: Int,
    val end: Int,
    val intStat: Int,
    val wis: Int,
    val fire: Int,
    val cold: Int,
    val elec: Int,
    val wind: Int,
    val holy: Int,
    val dark: Int,
    val crsh: Int,
    val slsh: Int,
    val prcg: Int,
)

data class MonsterClassProfile(
    val id: String,
    val slug: String,
    val nameEn: String,
    val nameZh: String,
    val emoji: String,
    val allowedPatks: List<String>,
    val summaryZh: String,
    val descZh: String,
    val descEn: String,
    val baseStats: MonsterClassStats,
)

data class MonsterPatkProfile(
    val code: String,
    val nameEn: String,
    val nameZh: String,
    val descEn: String,
    val descZh: String,
)

data class MonsterCrystalUpgradeDef(
    val query: String,
    val isPrimary: Boolean,
    val shortZh: String,
    val nameEn: String,
    val nameZh: String,
    val crystalEn: String,
    val maxLevel: Int,
    val descZh: String,
    val descEn: String,
)

data class MonsterChaosUpgradeDef(
    val query: String,
    val nameEn: String,
    val nameZh: String,
    val unlockPl: Int,
    val maxLevel: Int,
    val descEn: String,
    val descZh: String,
)

/**
 * Static catalog of HentaiVerse Monster Lab classes (verified against live `?s=Bazaar&ss=ml&create=new`),
 * primary attack types, crystal/chaos upgrades, Chinese introductions (from `Hentaiverse 汉化.user.js`),
 * and exact HV Utils cost/PL formulas.
 */
object MonsterLabCatalog {

    val patkMap: Map<String, MonsterPatkProfile> = listOf(
        MonsterPatkProfile("crsh", "Crushing", "打击", "Blunt crushing melee attacks", "钝器/重击类物理打击攻击"),
        MonsterPatkProfile("slsh", "Slashing", "斩击", "Edged slashing melee attacks", "利刃/利爪类物理斩击攻击"),
        MonsterPatkProfile("prcg", "Piercing", "刺击", "Pointed piercing melee attacks", "穿刺/尖刺类物理刺击攻击"),
        MonsterPatkProfile("fire", "Fire", "火焰", "Fire elemental attacks (Elemental only)", "火焰元素攻击（元素专属）"),
        MonsterPatkProfile("cold", "Cold", "冰霜", "Cold elemental attacks (Elemental only)", "冰霜元素攻击（元素专属）"),
        MonsterPatkProfile("elec", "Elec", "闪电", "Electrical elemental attacks (Elemental only)", "闪电元素攻击（元素专属）"),
        MonsterPatkProfile("wind", "Wind", "疾风", "Wind elemental attacks (Elemental only)", "疾风元素攻击（元素专属）"),
    ).associateBy { it.code }

    val classes: List<MonsterClassProfile> = listOf(
        MonsterClassProfile(
            id = "1", slug = "arthropod", nameEn = "Arthropod", nameZh = "节肢动物", emoji = "🦂",
            allowedPatks = listOf("crsh", "prcg"),
            summaryZh = "高斩击与火/电/风抗性，弱打击与冰霜",
            descZh = "节肢动物是一种多元无脊椎动物，身体具有分节特性并包裹在坚硬的外骨骼中，包含昆虫、蜘蛛和蝎子等变种。通常使用爪子进行打击攻击，或使用毒刺进行刺击攻击。天然外骨骼提供了极高的斩击抗性与良好的大部分元素抗性，但对打击攻击的抵抗力较为薄弱。",
            descEn = "Arthropods are a diverse phylum of invertebrate animals encased in a hard exoskeleton. Equipped with crushing claws or piercing stingers, their natural armor resists slashing and most elemental attacks, but is vulnerable to crushing weapons.",
            baseStats = MonsterClassStats(80, 50, 70, 100, 40, 40, 25, -25, 25, 25, 0, 0, -25, 25, 0),
        ),
        MonsterClassProfile(
            id = "2", slug = "avion", nameEn = "Avion", nameZh = "飞禽", emoji = "🦅",
            allowedPatks = listOf("prcg", "slsh"),
            summaryZh = "极高敏捷与刺击/闪电抗性，弱火与疾风",
            descZh = "飞禽是有翅膀的温血脊椎动物，双足带利爪且拥有强力的喙，均具备飞行能力。精通用喙进行刺击或用利爪进行斩击，高机动性与敏锐视力使其擅长暴击且难以被刺击武器命中。因羽毛和飞行特性弱火与风，但未接地因而抵抗闪电攻击。",
            descEn = "Avions are winged creatures that specialize in piercing beak or slashing talon attacks. Fast and agile with resistance to piercing and electrical attacks, but weak to fire and wind magicks.",
            baseStats = MonsterClassStats(50, 80, 140, 40, 60, 50, -25, 0, 25, -50, 0, 0, 0, 0, 25),
        ),
        MonsterClassProfile(
            id = "3", slug = "beast", nameEn = "Beast", nameZh = "野兽", emoji = "🐺",
            allowedPatks = listOf("slsh", "prcg"),
            summaryZh = "均衡近战、抗打击/冰/风，略弱火焰",
            descZh = "野兽囊括了广大哺乳动物，形态从老鼠到大象多种多样。通常覆盖毛皮或坚硬表皮，略微弱火但对冰霜和疾风具有抗性，并对打击攻击有较高防御力。擅长用尖牙刺穿或利爪撕碎敌人。",
            descEn = "Beasts cover a wide range of mammals clad in fur or thick hide. Resistant to cold, wind, and crushing attacks, slightly weak to fire; they attack with slashing claws or piercing fangs.",
            baseStats = MonsterClassStats(80, 90, 90, 70, 30, 20, -25, 25, 0, 25, 0, 0, 25, 0, 0),
        ),
        MonsterClassProfile(
            id = "4", slug = "celestial", nameEn = "Celestial", nameZh = "天人", emoji = "😇",
            allowedPatks = listOf("slsh", "crsh"),
            summaryZh = "高智力/敏捷/元素与神圣抗性，极弱黑暗与物理",
            descZh = "天人是来自异位面的超自然神圣存在，外形轻盈且不穿戴盔甲，物理抗性偏低但动作敏捷。对元素魔法与神圣魔法抗性极高，但非常畏惧黑暗魔法。可使用斩击与打击武器，不采用刺击武器。",
            descEn = "Celestials are divine beings from another plane. Unarmored and vulnerable to physical and forbidden dark magicks, they boast high agility and strong elemental and holy resistances, wielding slashing or crushing armaments.",
            baseStats = MonsterClassStats(50, 50, 100, 50, 100, 80, 25, 25, 25, 25, 25, -50, -25, -25, -25),
        ),
        MonsterClassProfile(
            id = "5", slug = "daimon", nameEn = "Daimon", nameZh = "魔灵", emoji = "😈",
            allowedPatks = listOf("slsh", "prcg"),
            summaryZh = "高元素与黑暗抗性，极弱神圣与物理",
            descZh = "魔灵是不纯净的超自然精神体的具象化，不穿戴盔甲因而物理抗性偏弱，但对元素魔法与黑暗魔法具有高抗性，极度畏惧神圣魔法。擅长将身体塑形成利刃与尖刺进行斩击和刺击。",
            descEn = "Daimons are corporeal manifestations of malevolent spirits. Weak to physical and divine holy attacks, they resist elemental and dark magicks, reshaping their bodies into slashing blades or piercing spikes.",
            baseStats = MonsterClassStats(90, 90, 80, 40, 60, 50, 25, 25, 25, 25, -50, 25, -25, -25, -25),
        ),
        MonsterClassProfile(
            id = "6", slug = "dragonkin", nameEn = "Dragonkin", nameZh = "龙类", emoji = "🐉",
            allowedPatks = listOf("prcg", "crsh"),
            summaryZh = "高力量体质与打击/斩击/火电抗性，弱冰与风",
            descZh = "龙类包括巨龙、双足飞龙及其他类似巨型蜥蜴的生物，拥有强健的体魄与鳞甲，擅长刺击与打击攻击。对打击、斩击、火焰与闪电具备良好抗性，但畏惧冰霜与疾风。",
            descEn = "Dragonkin consist of Dragons, Drakes, and similar scaled beasts. High strength and endurance with strong crushing, slashing, fire, and electrical resistance, but vulnerable to cold and wind.",
            baseStats = MonsterClassStats(100, 50, 30, 90, 50, 60, 25, -50, 25, -25, 0, 0, 25, 25, 0),
        ),
        MonsterClassProfile(
            id = "7", slug = "elemental", nameEn = "Elemental", nameZh = "元素", emoji = "✨",
            allowedPatks = listOf("fire", "elec", "wind", "cold"),
            summaryZh = "全魔法抗性 +25%，专属火/电/风/冰攻击，弱打击/刺击",
            descZh = "元素生物是纯粹元素能量凝聚而成的结晶态存在，拥有极高的智慧与全系魔法抗性，物理防御偏弱。是唯一可使用火焰、闪电、疾风或冰霜作为基础攻击类型的种族。",
            descEn = "Elementals are crystalline beings of pure elemental energy. High wisdom and +25% resistance to all magic elements, weak to crushing/piercing; uniquely choose Fire, Elec, Wind, or Cold primary attacks.",
            baseStats = MonsterClassStats(30, 60, 60, 40, 80, 120, 25, 25, 25, 25, 25, 25, -25, 0, -25),
        ),
        MonsterClassProfile(
            id = "8", slug = "giant", nameEn = "Giant", nameZh = "巨人", emoji = "🗿",
            allowedPatks = listOf("crsh"),
            summaryZh = "极高力量与体质，仅限打击攻击，弱刺击/电/风",
            descZh = "巨人庞大、迟缓但拥有惊人的力量与体质，极具侵略性，热衷于用沉重的打击粉碎一切目标（仅可选打击攻击）。抗打击、火与冰，但弱刺击、闪电与疾风。",
            descEn = "Giants are huge and immensely strong creatures that smash everything with crushing attacks only. High strength and endurance, resistant to crushing, fire, and cold, but weak to piercing, elec, and wind.",
            baseStats = MonsterClassStats(100, 80, 30, 120, 20, 10, 25, 25, -25, -25, 0, 0, 25, 0, -25),
        ),
        MonsterClassProfile(
            id = "10", slug = "humanoid", nameEn = "Humanoid", nameZh = "类人", emoji = "🧑",
            allowedPatks = listOf("prcg", "slsh", "crsh"),
            summaryZh = "唯一可选全部三种物理攻击，属性均衡、潜力灵活",
            descZh = "类人生物是各类有智能的双足灵长类生物。虽然没有超自然能力或野兽般的肉体防御，对元素缺乏天然抗性（略弱黑暗），但能灵活运用各式武器与护甲，可自由选择刺击、斩击或打击任意一种近战攻击类型。",
            descEn = "Humanoids are intelligent bipedal primates with balanced attributes and flexible armaments. The only class able to choose any of Piercing, Slashing, or Crushing melee attacks.",
            baseStats = MonsterClassStats(50, 100, 80, 50, 80, 70, 0, 0, 0, 0, 0, -25, 0, 0, 0),
        ),
        MonsterClassProfile(
            id = "12", slug = "mechanoid", nameEn = "Mechanoid", nameZh = "机器人", emoji = "🤖",
            allowedPatks = listOf("prcg", "slsh"),
            summaryZh = "高斩击/刺击/火冰风神圣抗性，极度弱电",
            descZh = "机器人是古代高度发达文明遗留的有生命机械，常在肢体上装配刀刃或尖刺进行斩击与刺击。得益于人造构造，对斩击、刺击、火、冰、风及神圣魔法均有很高抗性，但内部系统极度惧怕闪电攻击。",
            descEn = "Mechanoids are living machines armed with blade or spike attachments (piercing/slashing). Resistant to slashing, piercing, fire, cold, wind, and holy magicks, but highly vulnerable to electrical shocks.",
            baseStats = MonsterClassStats(100, 70, 40, 70, 40, 30, 25, 25, -50, 25, 25, 0, 0, 25, 25),
        ),
        MonsterClassProfile(
            id = "13", slug = "reptilian", nameEn = "Reptilian", nameZh = "爬行动物", emoji = "🦎",
            allowedPatks = listOf("prcg", "slsh"),
            summaryZh = "鳞甲抗打击/斩击/火/电，极弱冰霜",
            descZh = "爬行动物是栖息在水域附近的冷血生物，包含鳄鱼、蛇、龟、蜥蜴及智能两足爬行类。身覆硬鳞或甲壳，擅长刺击与斩击，抗打击、斩击、火与电，但因冷血特性极度畏惧冰霜。",
            descEn = "Reptilians are cold-blooded scaled creatures that attack with piercing or slashing strikes. Resistant to crushing, slashing, fire, and elec, but very vulnerable to cold.",
            baseStats = MonsterClassStats(70, 100, 60, 80, 60, 40, 25, -50, 25, 0, 0, 0, 25, 25, 0),
        ),
        MonsterClassProfile(
            id = "14", slug = "sprite", nameEn = "Sprite", nameZh = "妖精", emoji = "🧚",
            allowedPatks = listOf("prcg", "slsh"),
            summaryZh = "极高灵巧与敏捷，抗全元素与神圣，弱黑暗与打击",
            descZh = "妖精是身材纤小且极富智慧的隐藏族群，手持细剑与短刃擅长刺击与斩击。身形敏捷难以被刺击命中，对各系元素与神圣魔法具备亲和抗性，但物理体质单薄，弱打击与黑暗魔法。",
            descEn = "Sprites are diminutive, highly dexterous and agile beings wielding tiny blades (piercing/slashing). Resistant to piercing, elemental, and holy magicks, but physically weak to crushing and dark magicks.",
            baseStats = MonsterClassStats(30, 120, 120, 20, 70, 60, 25, 25, 25, 25, 25, -50, -25, 0, 25),
        ),
        MonsterClassProfile(
            id = "15", slug = "undead", nameEn = "Undead", nameZh = "不死族", emoji = "💀",
            allowedPatks = listOf("crsh", "slsh"),
            summaryZh = "高力量体质，抗打击/刺击/冰/电/风/暗，极弱火与神圣",
            descZh = "不死族是被诅咒驱动的亡灵残骸，从僵尸骷髅到巫妖吸血鬼不等，使用肢体打击或武器斩击。无需体温且诞生于黑暗，对冰、电、风、暗以及打击/刺击抗性很高，但极度畏惧火焰与神圣魔法。",
            descEn = "Undead are animated necrotic remnants attacking with crushing or slashing blows. Highly resistant to cold, elec, wind, dark, crushing, and piercing, but very vulnerable to fire and holy magicks.",
            baseStats = MonsterClassStats(100, 70, 40, 100, 20, 20, -50, 25, 25, 25, -50, 25, 25, 0, 25),
        ),
    )

    val classesById: Map<String, MonsterClassProfile> = classes.associateBy { it.id }
    val classesBySlug: Map<String, MonsterClassProfile> = classes.associateBy { it.slug.lowercase() }
    val classesByName: Map<String, MonsterClassProfile> = classes.associateBy { it.nameEn.lowercase() }

    fun findClass(idOrName: String): MonsterClassProfile? {
        val key = idOrName.trim()
        return classesById[key]
            ?: classesBySlug[key.lowercase()]
            ?: classesByName[key.lowercase()]
    }

    fun allowedPatksFor(classId: String): List<MonsterPatkProfile> {
        val codes = classesById[classId]?.allowedPatks ?: listOf("prcg", "slsh", "crsh")
        return codes.mapNotNull { patkMap[it] }
    }

    val primaryUpgrades: List<MonsterCrystalUpgradeDef> = listOf(
        MonsterCrystalUpgradeDef("pa_str", true, "力", "Strength", "力量", "Crystal of Vigor", 25, "提升物理伤害与负重能力", "Increases physical attack power"),
        MonsterCrystalUpgradeDef("pa_dex", true, "灵", "Dexterity", "灵巧", "Crystal of Finesse", 25, "提升命中率与暴击表现", "Increases attack accuracy and criticals"),
        MonsterCrystalUpgradeDef("pa_agi", true, "敏", "Agility", "敏捷", "Crystal of Swiftness", 25, "提升闪避与行动速度", "Increases evasion and attack speed"),
        MonsterCrystalUpgradeDef("pa_end", true, "体", "Endurance", "体质", "Crystal of Fortitude", 25, "提升怪物生命值上限", "Increases monster health"),
        MonsterCrystalUpgradeDef("pa_int", true, "智", "Intelligence", "智力", "Crystal of Cunning", 25, "提升魔法伤害与魔力表现", "Increases magical attack power"),
        MonsterCrystalUpgradeDef("pa_wis", true, "慧", "Wisdom", "智慧", "Crystal of Knowledge", 25, "提升魔法命中与魔法抵抗", "Increases magic accuracy and resistance"),
    )

    val elementalUpgrades: List<MonsterCrystalUpgradeDef> = listOf(
        MonsterCrystalUpgradeDef("er_fire", false, "火", "Fire", "火焰抗性", "Crystal of Flames", 50, "提升火焰属性减伤", "Increases fire damage mitigation"),
        MonsterCrystalUpgradeDef("er_cold", false, "冰", "Cold", "冰霜抗性", "Crystal of Frost", 50, "提升冰霜属性减伤", "Increases cold damage mitigation"),
        MonsterCrystalUpgradeDef("er_elec", false, "电", "Elec", "闪电抗性", "Crystal of Lightning", 50, "提升闪电属性减伤", "Increases electrical damage mitigation"),
        MonsterCrystalUpgradeDef("er_wind", false, "风", "Wind", "疾风抗性", "Crystal of Tempest", 50, "提升疾风属性减伤", "Increases wind damage mitigation"),
        MonsterCrystalUpgradeDef("er_holy", false, "圣", "Holy", "神圣抗性", "Crystal of Devotion", 50, "提升神圣属性减伤", "Increases holy damage mitigation"),
        MonsterCrystalUpgradeDef("er_dark", false, "暗", "Dark", "黑暗抗性", "Crystal of Corruption", 50, "提升黑暗属性减伤", "Increases dark damage mitigation"),
    )

    val allCrystalUpgrades: List<MonsterCrystalUpgradeDef> = primaryUpgrades + elementalUpgrades
    val crystalUpgradeByQuery: Map<String, MonsterCrystalUpgradeDef> = allCrystalUpgrades.associateBy { it.query }

    val chaosUpgrades: List<MonsterChaosUpgradeDef> = listOf(
        MonsterChaosUpgradeDef("affect", "Scavenging", "寻宝", 0, 20, "Increases the gift factor by 2.5%", "每级增加送礼概率倍率 2.5%"),
        MonsterChaosUpgradeDef("health", "Fortitude", "坚毅", 5, 20, "Increases monster health by 5%", "每级增加怪物生命值 5%"),
        MonsterChaosUpgradeDef("damage", "Brutality", "野蛮", 10, 20, "Increases monster damage by 2.5%", "每级增加怪物伤害 2.5%"),
        MonsterChaosUpgradeDef("accur", "Accuracy", "准确", 15, 20, "Increases monster accuracy by 5%", "每级增加怪物命中值 5%"),
        MonsterChaosUpgradeDef("cevbl", "Precision", "精密", 20, 20, "Reduces target evade/block by 1%", "每级降低目标有效闪避/格挡 1%"),
        MonsterChaosUpgradeDef("cpare", "Overpower", "压制", 25, 20, "Reduces target parry/resist by 1%", "每级降低目标有效招架/抵抗 1%"),
        MonsterChaosUpgradeDef("parry", "Interception", "拦截", 30, 20, "Increases monster parry by 0.5%", "每级增加怪物招架值 0.5%"),
        MonsterChaosUpgradeDef("resist", "Dissipation", "弥散", 35, 20, "Increases monster resist by 0.5%", "每级增加怪物抵抗值 0.5%"),
        MonsterChaosUpgradeDef("evade", "Evasion", "闪避", 40, 20, "Increases monster evade by 0.5%", "每级增加怪物回避值 0.5%"),
        MonsterChaosUpgradeDef("phymit", "Armor", "防御", 45, 20, "Increases monster physical mitigation by 1%", "每级增加怪物物理减伤 1%"),
        MonsterChaosUpgradeDef("magmit", "Ward", "护佑", 50, 20, "Increases monster magical mitigation by 1%", "每级增加怪物魔法减伤 1%"),
        MonsterChaosUpgradeDef("atkspd", "Dexterity", "灵巧", 55, 20, "Increases monster attack speed by 2.5%", "每级增加怪物攻击速度 2.5%"),
    )

    val chaosUpgradeByQuery: Map<String, MonsterChaosUpgradeDef> = chaosUpgrades.associateBy { it.query }
    val chaosUpgradeByNameEn: Map<String, MonsterChaosUpgradeDef> = chaosUpgrades.associateBy { it.nameEn.lowercase() }
}

/**
 * Exact HV Utils crystal/token cost & Power Level calculation utilities, plus batch rename templating.
 */
object MonsterUpgradeCalculator {
    private val paPlCum = DoubleArray(26)
    private val paCrystalCum = LongArray(26)
    private val erPlCum = IntArray(51)
    private val erCrystalCum = LongArray(51)

    init {
        for (i in 0 until 25) {
            paPlCum[i + 1] = paPlCum[i] + (3.0 + i * 0.5)
            paCrystalCum[i + 1] = paCrystalCum[i] + (50.0 * 1.555079154.pow(i)).roundToInt().toLong()
        }
        for (i in 0 until 50) {
            erPlCum[i + 1] = erPlCum[i] + floor(1.0 + i * 0.1).toInt()
            erCrystalCum[i + 1] = erCrystalCum[i] + (10.0 * 1.26485522.pow(i)).roundToInt().toLong()
        }
    }

    fun paCrystalCost(from: Int, to: Int): Long {
        val f = from.coerceIn(0, 25)
        val t = to.coerceIn(f, 25)
        return paCrystalCum[t] - paCrystalCum[f]
    }

    fun erCrystalCost(from: Int, to: Int): Long {
        val f = from.coerceIn(0, 50)
        val t = to.coerceIn(f, 50)
        return erCrystalCum[t] - erCrystalCum[f]
    }

    fun chaosTokenCost(from: Int, to: Int): Long {
        val f = from.coerceIn(0, 20).toLong()
        val t = to.coerceIn(f.toInt(), 20).toLong()
        return (f + 1L + t) * (t - f) / 2L
    }

    fun computePl(paLevels: Map<String, Int>, erLevels: Map<String, Int>): Int {
        val paSum = MonsterLabCatalog.primaryUpgrades.sumOf { paPlCum[(paLevels[it.query] ?: 0).coerceIn(0, 25)] }
        val erSum = MonsterLabCatalog.elementalUpgrades.sumOf { erPlCum[(erLevels[it.query] ?: 0).coerceIn(0, 50)] }
        return (paSum + erSum).roundToInt()
    }

    /**
     * Suggests a low-cost target allocation that reaches at least PL 25 (required to name & activate).
     * 6x PA level 1 (= 18 PL, 300 crystals) + 6x ER level 2 (= 12 PL, ~138 crystals) -> PL 30.
     * Or 6x PA level 1 + 6x ER level 1 (= 24 PL) + 1x ER level 2 (= 25 PL, ~373 crystals total).
     */
    fun activationPresetPaTargets(): Map<String, Int> =
        MonsterLabCatalog.primaryUpgrades.associate { it.query to 1 }

    fun activationPresetErTargets(): Map<String, Int> =
        MonsterLabCatalog.elementalUpgrades.mapIndexed { idx, def ->
            def.query to if (idx == 0) 2 else 1
        }.toMap()

    /**
     * Formats a sequential rename template supporting placeholders:
     * - `{n}`: seqIndex (e.g. 1, 2, 12)
     * - `{0n}`: 2-digit zero-padded seqIndex (e.g. 01, 02, 12)
     * - `{00n}`: 3-digit zero-padded seqIndex (e.g. 001, 002, 012)
     * - `{slot}`: slot number
     * - `{class}`: monster class name
     * If no placeholder is present, appends the sequential index automatically.
     */
    fun formatRenameTemplate(
        template: String,
        seqIndex: Int,
        slot: Int,
        monsterClass: String,
    ): String {
        val trimmed = template.trim()
        if (trimmed.isBlank()) return "Monster $seqIndex"
        val hasPlaceholder = trimmed.contains("{n}") ||
            trimmed.contains("{0n}") ||
            trimmed.contains("{00n}") ||
            trimmed.contains("{slot}") ||
            trimmed.contains("{class}")
        if (!hasPlaceholder) {
            return "$trimmed$seqIndex"
        }
        return trimmed
            .replace("{00n}", seqIndex.toString().padStart(3, '0'))
            .replace("{0n}", seqIndex.toString().padStart(2, '0'))
            .replace("{n}", seqIndex.toString())
            .replace("{slot}", slot.toString())
            .replace("{class}", monsterClass)
    }
}
