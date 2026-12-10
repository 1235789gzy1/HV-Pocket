package com.hentaiverse.app.core.hv.i18n

/**
 * 角色训练（?s=Character&ss=tr）中文字典。
 * 来源：Hentaiverse 汉化.user.js。
 */
object TrainingDictZh {

    private val nameMap: Map<String, String> = mapOf(
        "Adept Learner" to "善学者",
        "Assimilator" to "同化者",
        "Ability Boost" to "能力提升",
        "Manifest Destiny" to "天命昭彰",
        "Scavenger" to "拾荒者",
        "Luck of the Draw" to "抽签运",
        "Quartermaster" to "军需官",
        "Archaeologist" to "考古学家",
        "Metabolism" to "新陈代谢",
        "Inspiration" to "鼓舞",
        "Scholar of War" to "兵法家",
        "Tincture" to "酊剂",
        "Pack Rat" to "囤积者",
        "Dissociation" to "解离症",
        "Set Collector" to "套装收集者",
    )

    private val effectMap: Map<String, String> = mapOf(
        "EXP Bonus" to "经验值加成",
        "Proficiency Experience" to "熟练度获取比例",
        "Ability Point" to "技能点",
        "Mastery Point" to "精通点",
        "Improved Monster Hunger Drain" to "降低怪物饥饿速度",
        "Improved Monster Morale Drain" to "降低怪物士气下降速度",
        "Base Loot Drop Chance" to "基础物品掉落率",
        "Base Rare Equipment Chance" to "基础稀有装备掉落率",
        "Base Equipment Drop Chance" to "基础装备掉落率",
        "Base Artifact Drop Chance" to "基础圣遗物掉落率",
        "Battle Scroll Slots" to "战斗卷轴栏位",
        "Battle Infusion Slots" to "战斗魔药栏位",
        "Battle Inventory Slots" to "战斗携带品栏位",
        "Persona Slot" to "角色槽位",
        "Equipment Set" to "装备套装栏",
    )

    private val nameLowerMap: Map<String, String> = nameMap.entries.associate { (k, v) -> k.lowercase() to v }

    fun displayName(nameEn: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return nameEn
        val trimmed = nameEn.trim()
        return nameMap[trimmed] ?: nameLowerMap[trimmed.lowercase()] ?: trimmed
    }

    fun displayEffect(effectEn: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return effectEn
        var out = effectEn.trim()
        effectMap.forEach { (en, zh) ->
            if (out.contains(en, ignoreCase = true)) {
                out = out.replace(en, zh, ignoreCase = true)
            }
        }
        return out
    }

    fun displayDuration(durationEn: String, language: String): String {
        if (!language.startsWith("zh", ignoreCase = true)) return durationEn
        val trimmed = durationEn.trim()
        if (trimmed == "0 H" || trimmed.equals("0h", ignoreCase = true)) return "10 秒"
        val hours = Regex("""^(\d+)\s*H$""", RegexOption.IGNORE_CASE).find(trimmed)?.groupValues?.getOrNull(1)
        if (hours != null) return "$hours 小时"
        return trimmed
    }

    fun translateServerMessage(msg: String?, language: String): String? {
        if (msg.isNullOrBlank()) return msg
        if (!language.startsWith("zh", ignoreCase = true)) return msg
        var out: String = msg
        val levelUp = Regex("""You have gained another level in ([A-Za-z ]+?)!?$""", RegexOption.IGNORE_CASE)
        out = levelUp.replace(out) { m ->
            val skill = displayName(m.groupValues[1].trim(), language)
            "你的训练「$skill」提升了一级！"
        }
        val replacements = listOf(
            "You have increased your EXP bonus by 1%!" to "你的经验值加成增加了 1%！",
            "You now get proficiency gains 10% more often!" to "你的熟练度获取比例提升了 10%！",
            "You have received an additional Ability Point!" to "你获得了 1 点额外技能点！",
            "You have received an additional Mastery Point!" to "你获得了 1 点额外精通点！",
            "You now have a higher chance of finding items!" to "你现在有更高的几率获得物品掉落！",
            "You feel a little luckier!" to "你感觉自己更加幸运了一点！",
            "Equipment will now drop a little more often!" to "你的装备掉落率现在小幅提升！",
            "You now have a slightly larger chance of uncovering lost artifacts!" to "你发现圣遗物的几率现在小幅提升！",
            "Your battle scroll slots have been increased!" to "你的战斗卷轴栏位增加了 1 格！",
            "Your battle infusion slots have been increased!" to "你的战斗魔药栏位增加了 1 格！",
            "Your battle inventory space has been increased!" to "你的战斗携带品栏位增加了 1 格！",
            "You can now use an additional equipment set!" to "你现在可以多配置一套装备套装！",
        )
        replacements.forEach { (en, zh) ->
            out = out.replace(en, zh, ignoreCase = true)
        }
        return out
    }
}
