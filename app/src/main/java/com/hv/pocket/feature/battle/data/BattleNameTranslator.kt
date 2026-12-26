package com.hv.pocket.feature.battle.data

import com.hv.pocket.core.hv.HvDictionary

/**
 * 战斗界面专用显示名称翻译器（仅用于展示；提交动作、回合计算与统计保持网页原文）。
 * 物品名统一委托给 [HvDictionary]（[com.hv.pocket.core.hv.i18n.ItemDictZh]），消除重复维护。
 */
object BattleNameTranslator {
    // 武器技与特殊技能名（补充 BattleLogTranslator 中的法术/Buff 表）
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

    fun displaySkill(raw: String, language: String): String = if (HvDictionary.isZh(language)) {
        extraSkills[raw] ?: BattleLogTranslator.displayEffectName(raw, language)
    } else raw

    fun displayItem(raw: String, language: String): String = HvDictionary.item(raw, language)

    /** Translate a battle loot entry — either a regular item (with trophy tier if applicable) or a dropped equipment piece. */
    fun displayLoot(raw: String, language: String): String {
        val tier = HvDictionary.trophyTier(raw)
        if (!HvDictionary.isZh(language)) {
            return if (tier != null) "$raw [T$tier]" else raw
        }
        val asItem = displayItem(raw, language)
        if (asItem != raw) {
            return if (tier != null) "$asItem [T$tier]" else asItem
        }
        return HvDictionary.equipment(raw, language)
    }

    /** 图片字体不记录空格，重建已知英文名称供界面与统计共用。 */
    internal fun restoreBitmapItemName(raw: String): String =
        HvDictionary.restoreCanonicalItemName(raw)
}
