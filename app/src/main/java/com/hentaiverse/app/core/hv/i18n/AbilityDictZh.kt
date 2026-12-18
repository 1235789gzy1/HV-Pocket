package com.hentaiverse.app.core.hv.i18n

import com.hentaiverse.app.core.hv.HvDictionary
import java.util.Locale

/** 技能元数据（分类、中文名、各级解锁等级要求、各级技能点消耗）。 */
data class AbilityMeta(
    val nameEn: String,
    val nameZh: String,
    val categoryEn: String,
    val unlockLevels: List<Int>,
    val apCosts: List<Int>,
)

/**
 * 角色技能（?s=Character&ss=ab）中文词库与完整升级消耗表。
 * 数据源自 `Hentaiverse 汉化.user.js` 与 `HV Utils 汉化.user.js`。
 */
object AbilityDictZh {

    val categoryNamesZh: Map<String, String> = mapOf(
        "general" to "常规",
        "onehanded" to "单手武器",
        "one-handed" to "单手武器",
        "twohanded" to "双手武器",
        "two-handed" to "双手武器",
        "dualwield" to "双持武器",
        "dual-wielding" to "双持武器",
        "niten" to "二天一流",
        "niten ichiryuu" to "二天一流",
        "staff" to "法杖",
        "cloth" to "布甲",
        "cloth armor" to "布甲",
        "light" to "轻甲",
        "light armor" to "轻甲",
        "heavy" to "重甲",
        "heavy armor" to "重甲",
        "deprecating1" to "减益魔法 1",
        "deprecating 1" to "减益魔法 1",
        "deprecating2" to "减益魔法 2",
        "deprecating 2" to "减益魔法 2",
        "supportive1" to "增益魔法 1",
        "supportive 1" to "增益魔法 1",
        "supportive2" to "增益魔法 2",
        "supportive 2" to "增益魔法 2",
        "elemental" to "元素魔法",
        "forbidden" to "黑暗魔法",
        "divine" to "神圣魔法",
        "major" to "红槽·主技能",
        "supportive" to "绿槽·辅助技能",
        "blue" to "蓝槽·特殊技能",
        "purple" to "紫槽·精通技能",
        "utility" to "通用技能槽",
        "ability" to "技能槽",
    )

    /** HV 官方 16 个技能分类 slug -> 英文标准名（顺序与 #ability_treelist 完全一致）。 */
    val orderedCategorySlugs: List<Pair<String, String>> = listOf(
        "general" to "General",
        "onehanded" to "One-handed",
        "twohanded" to "Two-handed",
        "dualwield" to "Dual-wielding",
        "niten" to "Niten Ichiryuu",
        "staff" to "Staff",
        "cloth" to "Cloth Armor",
        "light" to "Light Armor",
        "heavy" to "Heavy Armor",
        "deprecating1" to "Deprecating 1",
        "deprecating2" to "Deprecating 2",
        "supportive1" to "Supportive 1",
        "supportive2" to "Supportive 2",
        "elemental" to "Elemental",
        "forbidden" to "Forbidden",
        "divine" to "Divine",
    )

    val orderedCategories: List<String> = orderedCategorySlugs.map { it.second }

    val catalog: List<AbilityMeta> = listOf(
        // 常规
        AbilityMeta("HP Tank", "生命值增幅", "General", listOf(0, 25, 50, 75, 100, 120, 150, 200, 250, 300), listOf(1, 2, 3, 3, 4, 4, 4, 5, 5, 5)),
        AbilityMeta("MP Tank", "魔力值增幅", "General", listOf(0, 30, 60, 90, 120, 160, 210, 260, 310, 350), listOf(1, 2, 3, 3, 4, 4, 4, 5, 5, 5)),
        AbilityMeta("SP Tank", "灵力值增幅", "General", listOf(0, 40, 80, 120, 170, 220, 270, 330, 390, 450), listOf(1, 2, 3, 3, 4, 4, 4, 5, 5, 5)),
        AbilityMeta("Better Health Pots", "生命药水效果加成", "General", listOf(0, 100, 200, 300, 400), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Better Mana Pots", "魔力药水效果加成", "General", listOf(0, 80, 140, 220, 380), listOf(2, 3, 5, 7, 9)),
        AbilityMeta("Better Spirit Pots", "灵力药水效果加成", "General", listOf(0, 90, 160, 240, 400), listOf(2, 3, 5, 7, 9)),
        // 单手
        AbilityMeta("1H Damage", "单手流伤害加成", "One-handed", listOf(0, 100, 200), listOf(2, 3, 5)),
        AbilityMeta("1H Accuracy", "单手流命中值加成", "One-handed", listOf(50, 150), listOf(1, 2)),
        AbilityMeta("1H Block", "单手流格挡值加成", "One-handed", listOf(250), listOf(3)),
        // 双手
        AbilityMeta("2H Damage", "双手流伤害加成", "Two-handed", listOf(0, 100, 200), listOf(2, 3, 5)),
        AbilityMeta("2H Accuracy", "双手流命中值加成", "Two-handed", listOf(50, 150), listOf(1, 2)),
        AbilityMeta("2H Parry", "双手流招架值加成", "Two-handed", listOf(50, 200), listOf(2, 3)),
        // 双持
        AbilityMeta("DW Damage", "双持流伤害加成", "Dual-wielding", listOf(0, 100, 200), listOf(2, 3, 5)),
        AbilityMeta("DW Accuracy", "双持流命中值加成", "Dual-wielding", listOf(50, 150), listOf(1, 2)),
        AbilityMeta("DW Crit", "双持流暴击伤害加成", "Dual-wielding", listOf(250), listOf(3)),
        // 法杖
        AbilityMeta("Staff Spell Damage", "法杖流魔法伤害加成", "Staff", listOf(0, 100, 200), listOf(2, 3, 5)),
        AbilityMeta("Staff Accuracy", "法杖流全域命中值加成", "Staff", listOf(50, 150, 300), listOf(1, 2, 3)),
        AbilityMeta("Staff Damage", "法杖流攻击伤害加成", "Staff", listOf(0), listOf(3)),
        // 布甲
        AbilityMeta("Cloth Spellacc", "布甲套法术命中值加成", "Cloth Armor", listOf(0, 120, 240), listOf(2, 3, 5)),
        AbilityMeta("Cloth Spellcrit", "布甲套法术暴击加成", "Cloth Armor", listOf(0, 40, 90, 130, 190), listOf(1, 2, 3, 5, 7)),
        AbilityMeta("Cloth Castspeed", "布甲套施法速度加成", "Cloth Armor", listOf(150, 250), listOf(2, 5)),
        AbilityMeta("Cloth MP", "布甲套魔力值加成", "Cloth Armor", listOf(0, 60, 110, 170, 230, 290, 350), listOf(1, 2, 3, 3, 4, 4, 5)),
        // 轻甲
        AbilityMeta("Light Acc", "轻甲套命中值加成", "Light Armor", listOf(0), listOf(3)),
        AbilityMeta("Light Crit", "轻甲套暴击伤害加成", "Light Armor", listOf(0, 40, 90, 130, 190), listOf(1, 2, 3, 5, 7)),
        AbilityMeta("Light Speed", "轻甲套攻速加成", "Light Armor", listOf(150, 250), listOf(2, 5)),
        AbilityMeta("Light HP/MP", "轻甲套生命/魔力值加成", "Light Armor", listOf(0, 60, 110, 170, 230, 290, 350), listOf(1, 2, 3, 3, 4, 4, 5)),
        // 重甲
        AbilityMeta("Heavy Crush", "重甲套打击减伤加成", "Heavy Armor", listOf(0, 75, 150), listOf(3, 5, 7)),
        AbilityMeta("Heavy Prcg", "重甲套刺击减伤加成", "Heavy Armor", listOf(0, 75, 150), listOf(3, 5, 7)),
        AbilityMeta("Heavy Slsh", "重甲套斩击减伤加成", "Heavy Armor", listOf(0, 75, 150), listOf(3, 5, 7)),
        AbilityMeta("Heavy HP", "重甲套生命值加成", "Heavy Armor", listOf(0, 60, 110, 170, 230, 290, 350), listOf(1, 2, 3, 3, 4, 4, 5)),
        // 减益 1
        AbilityMeta("Better Weaken", "强力虚弱", "Deprecating 1", listOf(70, 100, 130, 190, 250), listOf(1, 2, 3, 5, 7)),
        AbilityMeta("Faster Weaken", "快速虚弱", "Deprecating 1", listOf(80, 165, 250), listOf(3, 5, 7)),
        AbilityMeta("Better Imperil", "强力陷危", "Deprecating 1", listOf(130, 175, 230, 285, 330), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Faster Imperil", "快速陷危", "Deprecating 1", listOf(140, 225, 310), listOf(3, 5, 7)),
        AbilityMeta("Better Blind", "强力致盲", "Deprecating 1", listOf(110, 130, 160, 190, 220), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Faster Blind", "快速致盲", "Deprecating 1", listOf(120, 215, 275), listOf(1, 2, 3)),
        AbilityMeta("Mind Control", "精神控制", "Deprecating 1", listOf(80, 130, 170), listOf(1, 3, 5)),
        // 减益 2
        AbilityMeta("Better Silence", "强力沉默", "Deprecating 2", listOf(120, 170, 215), listOf(3, 5, 7)),
        AbilityMeta("Better MagNet", "强力魔磁网", "Deprecating 2", listOf(120, 170, 215), listOf(3, 5, 7)),
        AbilityMeta("Better Immobilize", "强力固定术", "Deprecating 2", listOf(250, 295, 340, 370, 400), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Better Slow", "强力缓慢", "Deprecating 2", listOf(30, 50, 75, 105, 135), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Better Drain", "强力枯竭", "Deprecating 2", listOf(20, 50, 90), listOf(2, 3, 5)),
        AbilityMeta("Faster Drain", "快速枯竭", "Deprecating 2", listOf(30, 70, 110, 150, 200), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Ether Theft", "魔力窃取", "Deprecating 2", listOf(150), listOf(5)),
        AbilityMeta("Spirit Theft", "灵力窃取", "Deprecating 2", listOf(150), listOf(5)),
        // 增益 1
        AbilityMeta("Better Haste", "强力急速", "Supportive 1", listOf(60, 75, 90, 110, 130), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Better Shadow Veil", "强力影纱", "Supportive 1", listOf(90, 105, 120, 135, 155), listOf(1, 2, 3, 5, 7)),
        AbilityMeta("Better Absorb", "强力吸收", "Supportive 1", listOf(40, 60, 80), listOf(1, 2, 3)),
        AbilityMeta("Stronger Spirit", "强力灵能力", "Supportive 1", listOf(200, 220, 240, 265, 285), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Better Heartseeker", "强力觅心者", "Supportive 1", listOf(140, 185, 225, 265, 305, 345, 385), listOf(1, 2, 3, 4, 5, 6, 7)),
        AbilityMeta("Better Arcane Focus", "强力奥术集中", "Supportive 1", listOf(175, 205, 245, 285, 325, 365, 405), listOf(1, 2, 3, 4, 5, 6, 7)),
        AbilityMeta("Better Regen", "强力细胞活化", "Supportive 1", listOf(50, 70, 95, 145, 195, 245, 295, 375, 445, 500), listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)),
        AbilityMeta("Better Cure", "强力治疗", "Supportive 1", listOf(0, 35, 65), listOf(2, 3, 5)),
        // 增益 2
        AbilityMeta("Better Spark", "强力生命火花", "Supportive 2", listOf(100, 125, 150), listOf(2, 3, 5)),
        AbilityMeta("Better Protection", "强力守护", "Supportive 2", listOf(40, 55, 75, 95, 120), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Flame Spike Shield", "烈焰刺盾", "Supportive 2", listOf(10, 65, 140, 220, 300), listOf(3, 1, 2, 3, 4)),
        AbilityMeta("Frost Spike Shield", "冰霜刺盾", "Supportive 2", listOf(10, 65, 140, 220, 300), listOf(3, 1, 2, 3, 4)),
        AbilityMeta("Shock Spike Shield", "闪电刺盾", "Supportive 2", listOf(10, 65, 140, 220, 300), listOf(3, 1, 2, 3, 4)),
        AbilityMeta("Storm Spike Shield", "风暴刺盾", "Supportive 2", listOf(10, 65, 140, 220, 300), listOf(3, 1, 2, 3, 4)),
        // 元素
        AbilityMeta("Conflagration", "火灾", "Elemental", listOf(50, 100, 150, 200, 250, 300, 400), listOf(3, 4, 5, 6, 8, 10, 12)),
        AbilityMeta("Cryomancy", "冰灾", "Elemental", listOf(50, 100, 150, 200, 250, 300, 400), listOf(3, 4, 5, 6, 8, 10, 12)),
        AbilityMeta("Havoc", "雷灾", "Elemental", listOf(50, 100, 150, 200, 250, 300, 400), listOf(3, 4, 5, 6, 8, 10, 12)),
        AbilityMeta("Tempest", "风灾", "Elemental", listOf(50, 100, 150, 200, 250, 300, 400), listOf(3, 4, 5, 6, 8, 10, 12)),
        AbilityMeta("Sorcery", "巫术", "Elemental", listOf(70, 140, 210, 280, 350), listOf(1, 2, 3, 4, 5)),
        AbilityMeta("Elementalism", "自然崇拜者", "Elemental", listOf(85, 170, 255, 340, 425), listOf(2, 3, 5, 7, 9)),
        AbilityMeta("Archmage", "大法师", "Elemental", listOf(90, 180, 270, 360, 450), listOf(5, 7, 9, 12, 15)),
        // 黑暗
        AbilityMeta("Better Corruption", "强力腐败", "Forbidden", listOf(75, 150), listOf(3, 5)),
        AbilityMeta("Better Disintegrate", "强力瓦解", "Forbidden", listOf(175, 250), listOf(5, 7)),
        AbilityMeta("Better Ragnarok", "强力诸神黄昏", "Forbidden", listOf(250, 325, 400), listOf(7, 9, 12)),
        AbilityMeta("Ripened Soul", "成熟的灵魂", "Forbidden", listOf(150, 300, 450), listOf(7, 10, 15)),
        AbilityMeta("Dark Imperil", "黑暗陷危", "Forbidden", listOf(175, 225, 275, 325, 375), listOf(2, 3, 5, 7, 9)),
        // 神圣
        AbilityMeta("Better Smite", "强力惩戒", "Divine", listOf(75, 150), listOf(3, 5)),
        AbilityMeta("Better Banish", "强力放逐", "Divine", listOf(175, 250), listOf(5, 7)),
        AbilityMeta("Better Paradise", "强力失乐园", "Divine", listOf(250, 325, 400), listOf(7, 9, 12)),
        AbilityMeta("Soul Fire", "焚烧的灵魂", "Divine", listOf(150, 300, 450), listOf(7, 10, 15)),
        AbilityMeta("Holy Imperil", "神圣陷危", "Divine", listOf(175, 225, 275, 325, 375), listOf(2, 3, 5, 7, 9)),
    )

    private val byNameLower: Map<String, AbilityMeta> by lazy {
        catalog.associateBy { it.nameEn.lowercase(Locale.ROOT) }
    }

    /** 额外技能名映射（含二天一流及别名）。 */
    private val extraAbilityNamesZh: Map<String, String> = mapOf(
        "niten damage" to "二天一流伤害加成",
        "niten accuracy" to "二天一流命中值加成",
        "niten parry" to "二天一流招架值加成",
        "niten block" to "二天一流格挡值加成",
        "niten mastery" to "二天一流精通",
        "niten offense" to "二天一流攻势加成",
        "niten defense" to "二天一流守势加成",
    )

    fun findMeta(nameEn: String): AbilityMeta? = byNameLower[nameEn.trim().lowercase(Locale.ROOT)]

    fun displayName(nameEn: String, language: String): String {
        if (!HvDictionary.isZh(language) || nameEn.isBlank()) return nameEn
        val lower = nameEn.trim().lowercase(Locale.ROOT)
        return byNameLower[lower]?.nameZh
            ?: extraAbilityNamesZh[lower]
            ?: translateText(nameEn, language)
    }

    fun displayCategory(categoryEn: String, language: String): String {
        if (!HvDictionary.isZh(language) || categoryEn.isBlank()) return categoryEn
        return categoryNamesZh[categoryEn.trim().lowercase(Locale.ROOT)] ?: categoryEn
    }

    /**
     * 完整技能说明、效果文本与提示文案词表，源自 `tools/参考脚本/Hentaiverse 汉化.user.js`。
     * 自动按英文键长度降序匹配，避免短词截断长句。
     */
    private val phraseReplacements: List<Pair<Regex, String>> by lazy {
        val exactPhrases = listOf(
            // ── 常规与槽位提示 ──
            "This will reset ALL mastery and ability point assignments. This time it is free. Proceed?" to "这将重置所有已分配的技能点与精通点，本次重置免费，确定继续吗？",
            "Reseting this ability is free this time. Proceed?" to "本次重置该技能免费，确定继续吗？",
            "Resetting this ability is free this time. Proceed?" to "本次重置该技能免费，确定继续吗？",
            "Protection Augment Ability Slot - Click or drag an unlocked ability to fill slot." to "守护强化技能槽 - 点击或装备已解锁技能到此槽位。",
            "Drain Augment Ability Slot - Click or drag an unlocked ability to fill slot." to "枯竭强化技能槽 - 点击或装备已解锁技能到此槽位。",
            "Supportive Ability Slot - Click or drag an unlocked ability to fill slot." to "辅助技能槽 - 点击或装备已解锁技能到此槽位。",
            "Major Ability Slot - Click or drag an unlocked ability to fill slot." to "主要技能槽 - 点击或装备已解锁技能到此槽位。",
            "Click or drag an unlocked ability to fill slot." to "点击或装备一个已解锁技能到此槽位。",
            "Protection Augment Ability Slot" to "“守护”技能强化槽",
            "Drain Augment Ability Slot" to "“枯竭”技能强化槽",
            "Supportive Ability Slot" to "辅助技能槽",
            "Major Ability Slot" to "主要技能槽",
            "No slot available that fits the given ability" to "没有合适的空槽位适合该技能",
            "The slot does not fit the given ability" to "所选技能不能装备在该槽位上",
            "Ability cannot be increased further" to "技能已满级",
            "That slot is already unlocked" to "所指定槽位已解锁",
            "Insufficient mastery points" to "精通点不足",
            "Insufficient ability points" to "技能点不足",
            "Ability is already slotted" to "技能已装备",
            "Level requirements not met" to "未达到解锁该技能要求的等级",
            "No such ability" to "你没有获得该技能",
            "No such slot" to "所指定槽位不存在",

            // ── 常规页技能说明 ──
            "Increases your maximum HP. This adds 10% to your total HP per tier." to "增加你的最大 HP，每级增加 10% 总生命值。",
            "Increases your maximum MP. This adds 10% to your total MP per tier." to "增加你的最大 MP，每级增加 10% 总魔力值。",
            "Increases your maximum SP. This adds 10% to your total SP per tier." to "增加你的最大 SP，每级增加 10% 总灵力值。",
            "Increases your maximum HP and MP" to "增加你的最大 HP 和 MP",
            "Increases your maximum HP" to "增加你的最大 HP",
            "Direct Player Stat Modification" to "直接修正角色属性",
            "Improves the overall potency of common health restoratives." to "增强常规生命回复药剂的整体药效。",
            "Improves the overall potency of common mana restoratives." to "增强常规魔力回复药剂的整体药效。",
            "Improves the overall potency of common spirit restoratives." to "增强常规灵力回复药剂的整体药效。",
            "Improves the overall potency of common" to "增强常规",
            "health restoratives." to "生命回复药剂的药效。",
            "mana restoratives." to "魔力回复药剂的药效。",
            "spirit restoratives." to "灵力回复药剂的药效。",
            "Items Modified" to "道具性能变化",
            "Effect Over Time" to "持续效果",
            "When Used" to "使用时",
            "Instantly restores " to "立即恢复 ",
            "Restores " to "每回合恢复 ",
            " per tick" to " / 回合",
            "of Base Health" to "基础生命",
            "of Base Magic" to "基础魔力",
            "of Base Spirit" to "基础灵力",
            "Maximum Health" to "最大生命",
            "Maximum Magic" to "最大魔力",
            "Maximum Spirit" to "最大灵力",
            "Health Potion" to "生命药水",
            "Health Draught" to "生命饮剂",
            "Mana Potion" to "魔力药水",
            "Mana Draught" to "魔力饮剂",
            "Spirit Potion" to "灵力药水",
            "Spirit Draught" to "灵力饮剂",

            // ── 武器与护甲技能说明 ──
            "Proficiency-based Stat Modification" to "基于熟练度的属性加成",
            "For every ten points of" to "每 10 点",
            "Proficiency, adds" to "熟练度，增加",
            "scaling with your proficiency." to "加成量随你的熟练度提升。",
            "Increases your attack and magic accuracy" to "增加你的攻击和法术命中值，",
            "Increases your spell critical chance" to "增加你的法术暴击率，",
            "Increases your spell critical damage" to "增加你的法术暴击伤害，",
            "Increases your attack crit damage" to "增加你的攻击暴击伤害，",
            "Increases your spell casting speed" to "增加你的施法速度，",
            "Increases your accuracy and damage" to "增加你的攻击命中值和攻击伤害倍率，",
            "Increases your crushing mitigation" to "增加你的打击减伤，",
            "Increases your piercing mitigation" to "增加你的刺击减伤，",
            "Increases your slashing mitigation" to "增加你的斩击减伤，",
            "Increases your critical chance" to "增加你的攻击暴击率，",
            "Increases your critical damage" to "增加你的攻击暴击伤害，",
            "Increases your attack accuracy" to "增加你的攻击命中值，",
            "Increases your parry and block" to "增加你的格挡值与招架值，",
            "Increases your spell accuracy" to "增加你的法术命中值，",
            "Increases your spell damage" to "增加你的魔法伤害，",
            "Increases your attack speed" to "增加你的攻击速度，",
            "Increases your accuracy" to "增加你的攻击命中值，",
            "Increases your damage" to "增加你的攻击伤害，",
            "Increases your block" to "增加你的格挡值，",
            "Increases your parry" to "增加你的招架值，",
            " when using only " to "当你穿戴全套",
            " when using mostly " to "当你穿戴至少三件",
            " when using the " to "当你使用",
            "cloth armor, " to "布甲时，",
            "light armor, " to "轻甲时，",
            "heavy armor, " to "重甲时，",
            "fighting style, " to "战斗风格时，",
            "fighting style" to "战斗风格时",
            "Attack Critical Multiplier" to "攻击暴击伤害",
            "Spell Critical Multiplier" to "法术暴击伤害",
            "Attack Damage Multiplier" to "攻击伤害倍率",
            "Attack Critical Damage" to "攻击暴击伤害",
            "Spell Critical Damage" to "魔法暴击伤害",
            "Attack Crit Multiplier" to "攻击暴击伤害",
            "Spell Crit Multiplier" to "魔法暴击伤害",
            "Attack Base Damage" to "基础攻击伤害",
            "Magic Base Damage" to "基础魔法伤害",
            "Magic Cast Speed" to "施法速度",
            "Attack Accuracy" to "攻击命中值",
            "Magic Accuracy" to "魔法命中值",
            "Crit Multiplier" to "暴击伤害",
            "Crushing Mitigation" to "打击减伤",
            "Piercing Mitigation" to "刺击减伤",
            "Slashing Mitigation" to "斩击减伤",
            "Physical Mitigation" to "物理减伤",
            "Magical Mitigation" to "魔法减伤",
            "Attack Speed" to "攻击速度",
            "Block Chance" to "格挡值",
            "Parry Chance" to "招架值",
            "Spells Modified" to "受影响法术",
            "Effects Modified" to "受影响效果",

            // ── 减益魔法技能说明 ──
            "Decreases the casttime and cooldown of weaken. Higher levels also increase the number of targets affected per cast." to "缩短“虚弱”的施放时间和冷却时间，高等级还会增加每次施放影响的目标数。",
            "Decreases the casttime and cooldown of weaken. Higher levels also increase the number of targets affected per cast" to "缩短“虚弱”的施放时间和冷却时间，高等级还会增加每次施放影响的目标数。",
            "Increases the duration and damage decrease granted by Weaken." to "增加“虚弱”法术的持续时间和伤害弱化效果。",
            "Increases the duration and damage decrease granted by Weaken" to "增加“虚弱”法术的持续时间和伤害弱化效果。",
            "Increases the duration and defensive penalties caused by Imperil." to "增加“陷危”的持续时间和降防效果。",
            "Decreases the casttime and cooldown of Imperil. Higher levels also increase the number of targets affected per cast." to "缩短“陷危”的施放时间和冷却时间，高等级还会增加每次施放影响的目标数。",
            "Increase the duration and hit penalty caused by the Blind spell." to "增加“致盲”的持续时间和命中值降低效果。",
            "Decreases the cooldown and casttime on the Blind spell. Higher levels also increase the number of targets affected per cast." to "缩短“致盲”法术的冷却时间和施放时间，高等级还会增加每次施放影响的目标数。",
            "Increase the duration and decrease the chance that Sleep and Confuse will break upon taking damage. Higher levels also increase the number of targets affected per cast." to "增加“沉眠”和“混乱”的持续时间并降低受击解除概率，高等级还会增加每次施放影响的目标数。",
            "Increase the duration and decrease the cooldown of the Silence spell. Higher levels also increase the number of targets affected per cast." to "增加“沉默”法术的持续时间并缩短冷却时间，高等级还会增加每次施放影响的目标数。",
            "Increase the duration of the MagNet spell, and add a slowing effect. Higher levels increase the number of targets affected per cast, and reduces the cooldown of the spell." to "增加“魔磁网”法术的持续时间并附加减速效果，高等级增加目标数并缩短冷却时间。",
            "Increase the duration of the Immobilize spell, and add a slowing effect. Higher levels increase the number of targets affected per cast, and reduces the cooldown of the spell." to "增加“固定术”的持续时间并附加减速效果，高等级增加目标数并缩短冷却时间。",
            "Increase the duration and power of the Slow spell. Higher levels also increase the number of targets affected per cast." to "增加“缓慢”法术的持续时间与效果，高等级还会增加每次施放影响的目标数。",
            "Increases the amount of health drained by the Drain spell." to "增加“枯竭”法术的生命汲取量。",
            "Decreases the cooldown and cast time on the Drain spell." to "缩短“枯竭”的冷却时间并加快施放速度。",
            "Augment the Drain spell with the ability to inflict Ether Theft on any target afflicted with Soul Fire." to "强化“枯竭”法术，可对带有“焚烧的灵魂”效果的目标施加魔力窃取。",
            "Augment the Drain spell with the ability to inflict Spirit Theft on any target afflicted with Ripened Soul." to "强化“枯竭”法术，可对带有“成熟的灵魂”效果的目标施加灵力窃取。",
            "Increases Confuse Break Resistance to" to "混乱脱离抗性提高至",
            "Increases Sleep Break Resistance to" to "沉眠脱离抗性提高至",
            "Increases Damage Decrease to " to "伤害弱化效果提高至 ",
            "Added special effect: Ether Theft" to "附加特殊效果：魔力窃取",
            "Added special effect: Spirit Theft" to "附加特殊效果：灵力窃取",
            "Changes max affected targets to" to "最大影响目标数改为",
            "Changes effect duration to" to "效果持续时间改为",
            "Changes base mana cost to" to "基础魔力消耗改为",
            "Changes base damage to" to "基础伤害改为",
            "Changes cooldown to" to "冷却时间改为",
            "Changes cast time to" to "施法时间改为",
            "Action Speed Modification" to "行动速度修正",
            "Natural Resist Modifier" to "抵抗修正",
            "Multiplies HP Drain by " to "生命汲取倍率 ×",

            // ── 增益魔法技能说明 ──
            "Increases the action speed-up granted by the Haste spell." to "增加“急速”法术提供的行动速度加成。",
            "Increases the evade bonus granted by the Shadow Veil spell." to "增加“影纱”法术提供的回避加成与完全闪避触发率。",
            "Increases the chance that Absorb will successfully nullify a hostile spell." to "增加“吸收”法术成功抵消敌方法术的概率。",
            "Decreases the amount of damage required to make Spirit Shield kick in, as well as how much spirit is consumed when it does." to "降低触发“灵力盾”所需的伤害门槛，并减少触发时的灵力消耗。",
            "Heartseeker will further increase the damage of any critical melee hits." to "“觅心者”法术将进一步提高你的近战暴击伤害。",
            "Arcane Focus will additionally increase the damage of any critical spell hits." to "“奥术集中”法术现在也会提高你的法术暴击伤害。",
            "Increase the power and duration of the Regen spell." to "增加“细胞活化”法术的回复效果与持续回合数。",
            "Increase the healing power and decrease the cooldown of the Cure spell." to "提高“治疗术”的治疗效果并缩短冷却时间。",
            "Increase the duration and decrease the mana cost of the Spark of Life spell." to "延长“生命火花”的持续回合数并降低魔力消耗。",
            "Increases the mitigation bonuses granted by the Protect spell." to "增加“守护”法术提供的减伤加成。",
            "Augments your Protection spell by adding fire elemental spikes. Additional levels increase your fire elemental resistance while the spell is active." to "强化“守护”法术，附加火焰刺盾；后续等级提高持续期间的火焰抗性。",
            "Augments your Protection spell by adding cold elemental spikes. Additional levels increase your cold elemental resistance while the spell is active." to "强化“守护”法术，附加冰霜刺盾；后续等级提高持续期间的冰冷抗性。",
            "Augments your Protection spell by adding elec elemental spikes. Additional levels increase your elec elemental resistance while the spell is active." to "强化“守护”法术，附加闪电刺盾；后续等级提高持续期间的闪电抗性。",
            "Augments your Protection spell by adding wind elemental spikes. Additional levels increase your wind elemental resistance while the spell is active." to "强化“守护”法术，附加风暴刺盾；后续等级提高持续期间的疾风抗性。",
            "Increases Absorption Chance to" to "吸收触发率提高至",
            "Reduces Damage Threshold to " to "伤害门槛降低至 ",
            "Base Health Regen per tick" to "基础生命回复/回合",
            "Base Mana Regen per tick" to "基础魔力回复/回合",
            "Base Spirit Regen per tick" to "基础灵力回复/回合",
            "Shadow Veil Trigger Chance" to "影纱触发率",
            "Natural Evade Modifier" to "基础闪避率修正",
            "Flame Spikes" to "烈焰刺盾（降敌伤害/抵抗/冰抗）",
            "Frost Spikes" to "冰霜刺盾（降敌攻速/风抗）",
            "Shock Spikes" to "闪电刺盾（降敌回避/抵抗/火抗）",
            "Storm Spikes" to "风暴刺盾（降敌命中/电抗）",
            "Fire/Cold/Elec" to "火焰/冰霜/闪电",
            "Fire Mitigation" to "火焰抗性",
            "Cold Mitigation" to "冰霜抗性",
            "Elec Mitigation" to "闪电抗性",
            "Wind Mitigation" to "疾风抗性",
            "Dark Mitigation" to "黑暗抗性",
            "Holy Mitigation" to "神圣抗性",
            "Additional Effect" to "额外效果",

            // ── 元素 / 黑暗 / 神圣魔法技能说明 ──
            "Increases the maximum number of targets hit by fire elemental spells." to "增加火系元素法术的最大命中目标数。",
            "Increases the maximum number of targets hit by cold elemental spells." to "增加冰系元素法术的最大命中目标数。",
            "Increases the maximum number of targets hit by lightning elemental spells." to "增加雷系元素法术的最大命中目标数。",
            "Increases the maximum number of targets hit by wind elemental spells." to "增加风系元素法术的最大命中目标数。",
            "Increases the maximum number of targets hit by" to "增加最大命中目标数：",
            "fire elemental spells." to "火系元素法术。",
            "cold elemental spells." to "冰系元素法术。",
            "lightning elemental spells." to "雷系元素法术。",
            "wind elemental spells." to "风系元素法术。",
            "Increases damage and decreases cast time of all first-tier elemental spells." to "提高所有一阶元素法术的伤害并缩短施放时间。",
            "Increases damage, and decreases cast time and cooldown of all second-tier elemental spells." to "提高所有二阶元素法术的伤害，并缩短施放时间与冷却时间。",
            "Increases damage, and decreases cast time and cooldown of all third-tier elemental spells." to "提高所有三阶元素法术的伤害，并缩短施放时间与冷却时间。",
            "Decreases cooldown and increases the maximum number of targets hit by the Corruption spell." to "缩短“腐败”法术的冷却时间并增加最大命中目标数。",
            "Decreases cooldown and increases the maximum number of targets hit by the Disintegrate spell." to "缩短“瓦解”法术的冷却时间并增加最大命中目标数。",
            "Decreases cooldown and increases the maximum number of targets hit by the Ragnarok spell." to "缩短“诸神黄昏”法术的冷却时间并增加最大命中目标数。",
            "Augments your forbidden spells with the Ripened Soul proc, which damages the target over time and enables certain follow-up attacks. Higher levels increase the chance of the proc occurring." to "强化黑暗法术，附加“成熟的灵魂”持续伤害效果并触发后续追击；高等级提高触发几率。",
            "Added effect: Ripened Soul" to "附加效果：成熟的灵魂",
            "Imperil additionally reduces specific mitigation against Dark." to "使“陷危”法术额外降低目标的黑暗抗性。",
            "Decreases cooldown and increases the maximum number of targets hit by the Smite holy spell." to "缩短“惩戒”法术的冷却时间并增加最大命中目标数。",
            "Decreases cooldown and increases the maximum number of targets hit by the Banishment holy spell." to "缩短“放逐”法术的冷却时间并增加最大命中目标数。",
            "Decreases cooldown and increases the maximum number of targets hit by the Paradise Lost holy spell." to "缩短“失乐园”法术的冷却时间并增加最大命中目标数。",
            "Augments your divine spells with the Soul Fire proc, which damages the target over time and enables certain follow-up attacks. Higher levels increase the chance of the proc occurring." to "强化神圣法术，附加“焚烧的灵魂”持续伤害效果并触发后续追击；高等级提高触发几率。",
            "Added effect: Soul Fire" to "附加效果：焚烧的灵魂",
            "Imperil additionally reduces specific mitigation against Holy." to "使“陷危”法术额外降低目标的神圣抗性。",

            // ── 受影响法术组合与法术名 ──
            "Flames of Loki, Fimbulvetr, Wrath of Thor, Storms of Njord" to "邪神之火(Ⅲ)、芬布尔之冬(Ⅲ)、雷神之怒(Ⅲ)、尼奥尔德风暴(Ⅲ)",
            "Inferno, Blizzard, Chained Lightning, Downburst" to "地狱火(Ⅱ)、暴风雪(Ⅱ)、连锁闪电(Ⅱ)、下击暴流(Ⅱ)",
            "Fiery Blast, Freeze, Shockblast, Gale" to "炎爆术(Ⅰ)、冰冻(Ⅰ)、电能爆破(Ⅰ)、烈风(Ⅰ)",
            "Sleep, Confuse" to "沉睡、混乱",
            "Spark of Life" to "生命火花",
            "Spirit Shield" to "灵力盾",
            "Absorbing Ward" to "吸收结界",
            "Arcane Focus" to "奥术集中",
            "Shadow Veil" to "影纱",
            "Paradise Lost" to "失乐园",
            "Magically Snared" to "魔磁网",
            "Spreading Poison" to "扩散之毒",
            "Vital Theft" to "生命吸窃",
            "Ether Theft" to "魔力吸窃",
            "Spirit Theft" to "灵力吸窃",
            "Burning Soul" to "焚烧的灵魂",
            "Ripened Soul" to "成熟的灵魂",
            "Soul Fire" to "灵魂之火",

            // ── 流派、护甲、熟练度与通用短语 ──
            "Niten Ichiryuu" to "二天一流",
            "Niten Ichiryu" to "二天一流",
            "Dual-Wielding" to "双持",
            "One-Handed" to "单手",
            "Two-Handed" to "双手",
            "Cloth Armor" to "布甲",
            "Light Armor" to "轻甲",
            "Heavy Armor" to "重甲",
            "Elemental mage" to "元素法师",
            "Mastery Points" to "精通点",
            "Mastery Point" to "精通点",
            "Ability Points" to "技能点",
            "Current Tier" to "当前等级",
            "Next Tier" to "下一等级",
            "Not Acquired" to "未获得",
            "At Maximum" to "已满级",
            "Unlock Cost:" to "解锁消耗:",
            "Chance)" to "几率)",
            " turns" to " 回合",
            " turn" to " 回合",
            "Cost:" to "消耗:",
            " and " to "和",
            " or " to "或",
        ).sortedByDescending { it.first.length }

        val wordBoundaryPhrases = listOf(
            "Replenishment" to "魔力饮剂",
            "Regeneration" to "生命饮剂",
            "Disintegrate" to "瓦解",
            "Refreshment" to "灵力饮剂",
            "Heartseeker" to "觅心者",
            "Deprecating" to "减益魔法",
            "Banishment" to "放逐",
            "Corruption" to "腐败",
            "Immobilized" to "固定",
            "Immobilize" to "固定术",
            "Protection" to "守护",
            "Supportive" to "增益魔法",
            "Elemental" to "元素魔法",
            "Forbidden" to "黑暗魔法",
            "Abilities" to "技能",
            "Imperiled" to "陷危",
            "Weakened" to "虚弱",
            "Hastened" to "加速",
            "Silenced" to "沉默",
            "Confused" to "混乱",
            "Ragnarok" to "诸神黄昏",
            "Followup" to "追加",
            "Requires" to "需要",
            "Blinded" to "致盲",
            "Silence" to "沉默",
            "Imperil" to "陷危",
            "Protect" to "守护",
            "Slowed" to "缓慢",
            "Asleep" to "沉眠",
            "Weaken" to "虚弱",
            "MagNet" to "魔磁网",
            "Absorb" to "吸收",
            "Weapon" to "武器",
            "Divine" to "神圣魔法",
            "Smite" to "惩戒",
            "Blind" to "致盲",
            "Drain" to "枯竭",
            "Haste" to "急速",
            "Regen" to "细胞活化",
            "Sleep" to "沉眠",
            "Confuse" to "混乱",
            "Staff" to "法杖",
            "Niten" to "二天一流",
            "Maxed" to "已满级",
            "Level" to "等级",
            "Evade" to "闪避率",
            "Slow" to "缓慢",
            "Cure" to "治疗术",
            "max" to "已满",
            "AP" to "技能点",
        ).sortedByDescending { it.first.length }

        exactPhrases.map { (en, zh) ->
            Regex(Regex.escape(en), RegexOption.IGNORE_CASE) to zh
        } + wordBoundaryPhrases.map { (en, zh) ->
            Regex("""(?<![A-Za-z])${Regex.escape(en)}(?![A-Za-z])""", RegexOption.IGNORE_CASE) to zh
        }
    }

    fun translateText(raw: String, language: String): String {
        if (!HvDictionary.isZh(language) || raw.isBlank()) return raw
        var res = raw
        for ((regex, zh) in phraseReplacements) {
            if (regex.containsMatchIn(res)) {
                res = regex.replace(res, zh)
            }
        }
        return res
    }
}
