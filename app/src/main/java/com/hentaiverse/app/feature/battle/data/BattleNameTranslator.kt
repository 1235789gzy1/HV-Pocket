package com.hentaiverse.app.feature.battle.data

import com.hentaiverse.app.core.hv.HvDictionary

/** 仅翻译显示名称。提交动作、回合计算和统计保持网页原文。 */
object BattleNameTranslator {
    // 术语取自 Hentaiverse 汉化.user.js 的战斗词表，省略 HTML 和阶级装饰。
    private val extraSkills = mapOf(
        "FUS RO DAH" to "龙吼",
        "Orbital Friendship Cannon" to "友谊小马炮",
        "Concussive Strike" to "震荡打击",
        "Skyward Sword" to "天空之剑",
        "Frenzied Blows" to "狂乱百裂斩",
        "Iris Strike" to "虹膜打击",
        "Backstab" to "背刺",
        "Shatter Strike" to "粉碎打击",
        "Rending Blow" to "撕裂打击",
        "Great Cleave" to "大劈砍",
        "Merciful Blow" to "最后的慈悲",
        "Shield Bash" to "盾击",
        "Vital Strike" to "致命打击",
        "Arcane Blow" to "奥术冲击",
        "MagNet" to "魔磁网",
    )

    private val items = listOf(
        "Health Gem" to "生命宝石", "Mana Gem" to "魔力宝石",
        "Spirit Gem" to "灵力宝石", "Mystic Gem" to "神秘宝石",
        "Health Draught" to "生命饮剂", "Health Potion" to "生命药水", "Health Elixir" to "生命秘药",
        "Mana Draught" to "法力饮剂", "Mana Potion" to "法力药水", "Mana Elixir" to "法力秘药",
        "Spirit Draught" to "灵力饮剂", "Spirit Potion" to "灵力药水", "Spirit Elixir" to "灵力秘药",
        "Last Elixir" to "终极秘药", "Energy Drink" to "能量饮料", "Caffeinated Candy" to "咖啡因糖果",
        "Soul Stone" to "灵魂石", "Flower Vase" to "花瓶", "Bubble-Gum" to "泡泡糖",
        "Infusion of Flames" to "火焰魔药", "Infusion of Frost" to "冰冷魔药",
        "Infusion of Lightning" to "闪电魔药", "Infusion of Storms" to "风暴魔药",
        "Infusion of Divinity" to "神圣魔药", "Infusion of Darkness" to "黑暗魔药", "Infusion of Gaia" to "盖亚魔药",
        "Scroll of Swiftness" to "加速卷轴", "Scroll of the Avatar" to "化身卷轴", "Scroll of Shadows" to "幻影卷轴",
        "Scroll of Absorption" to "吸收卷轴", "Scroll of Life" to "生命卷轴", "Scroll of Protection" to "保护卷轴",
        "Scroll of the Gods" to "神之卷轴",
    )

    private val itemNames = items.associate { (name, translated) -> name.lowercase() to translated }
    private val itemNamesWithoutSpaces = items.associate { (name, translated) -> name.lowercase().replace(" ", "") to translated }

    fun displaySkill(raw: String, language: String): String = if (HvDictionary.isZh(language)) {
        extraSkills[raw] ?: BattleLogTranslator.displayEffectName(raw, language)
    } else raw

    fun displayItem(raw: String, language: String): String = if (HvDictionary.isZh(language)) {
        itemNames[raw.lowercase()]
            ?: itemNamesWithoutSpaces[raw.lowercase()]
            ?: HvDictionary.item(raw, language)
    } else raw

    /** Translate a battle loot entry — either a regular item or a dropped equipment piece. */
    fun displayLoot(raw: String, language: String): String {
        if (!HvDictionary.isZh(language)) return raw
        val asItem = displayItem(raw, language)
        if (asItem != raw) return asItem
        return HvDictionary.equipment(raw, language)
    }

    /** 图片字体不记录空格，重建已知英文名称供界面与统计共用。 */
    internal fun restoreBitmapItemName(raw: String): String =
        items.firstOrNull { (name, _) -> name.replace(" ", "").equals(raw, ignoreCase = true) }?.first ?: raw
}
