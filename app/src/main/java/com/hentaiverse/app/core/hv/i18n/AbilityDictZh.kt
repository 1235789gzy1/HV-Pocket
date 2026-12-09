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

    fun findMeta(nameEn: String): AbilityMeta? = byNameLower[nameEn.trim().lowercase(Locale.ROOT)]

    fun displayName(nameEn: String, language: String): String {
        if (!HvDictionary.isZh(language) || nameEn.isBlank()) return nameEn
        return findMeta(nameEn)?.nameZh ?: nameEn
    }

    fun displayCategory(categoryEn: String, language: String): String {
        if (!HvDictionary.isZh(language) || categoryEn.isBlank()) return categoryEn
        return categoryNamesZh[categoryEn.trim().lowercase(Locale.ROOT)] ?: categoryEn
    }

    private val phraseReplacements: List<Pair<Regex, String>> = listOf(
        "Increases your maximum HP. This adds 10% to your total HP per tier." to "增加你的最大 HP，每级提升 10% 总生命值。",
        "Increases your maximum MP. This adds 10% to your total MP per tier." to "增加你的最大 MP，每级提升 10% 总魔力值。",
        "Increases your maximum SP. This adds 10% to your total SP per tier." to "增加你的最大 SP，每级提升 10% 总灵力值。",
        "Click or drag an unlocked ability to fill slot." to "点击或装备一个已解锁技能到此槽位。",
        "Direct Player Stat Modification" to "直接修正角色属性",
        "Ability is already slotted" to "技能已装备",
        "No slot available that fits the given ability" to "没有合适的空槽位适合该技能",
        "The slot does not fit the given ability" to "所选技能不能装备在该槽位上",
        "Insufficient ability points" to "技能点不足",
        "Insufficient mastery points" to "精通点不足",
        "Ability cannot be increased further" to "技能已满级",
        "Level requirements not met" to "未达到该技能要求的等级",
        "Current Tier" to "当前等级",
        "Next Tier" to "下一等级",
        "Not Acquired" to "未获得",
        "At Maximum" to "已满级",
        "Unlock Cost:" to "解锁消耗:",
        "Mastery Points" to "精通点",
        "Mastery Point" to "精通点",
        "Ability Points" to "技能点",
        "Maximum Health" to "最大生命",
        "Maximum Magic" to "最大魔力",
        "Maximum Spirit" to "最大灵力",
        "Requires" to "需要",
        "Level" to "等级",
        "Cost:" to "消耗:",
        "Maxed" to "已满级",
    ).map { (en, zh) ->
        Regex(Regex.escape(en), RegexOption.IGNORE_CASE) to zh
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
