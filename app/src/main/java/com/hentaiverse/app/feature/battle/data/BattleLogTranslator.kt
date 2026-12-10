package com.hentaiverse.app.feature.battle.data

/**
 * 战斗日志汉化器（仅在中文模式下应用）。
 *
 * 设计要点：
 * 1) 完整句子正则按「最具体 → 一般」排列，避免短模式（如 `hit ... for`）抢先截断 `You hit ...`；
 * 2) 短英文词使用单词边界 `\b` 替换，防止误伤专有名词或普通单词子串；
 * 3) 当 `language != "zh"` 时直接返回原始英文日志。
 */
object BattleLogTranslator {

    private val regexRules: List<Pair<Regex, String>> = listOf(
        // ── 特殊系统 / 初始化 / 胜利 / 结算 ────────────────────────────────
        Regex("""^Initializing random encounter\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化随机遭遇战…",
        Regex("""^Initializing arena challenge\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化竞技场挑战…",
        Regex("""^Initializing Grindfest\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化压榨界战斗…",
        Regex("""^Initializing Item World\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化道具界战斗…",
        Regex("""^Initializing Ring of Blood\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化浴血擂台…",
        Regex("""^Initializing The Tower\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化塔楼战斗…",
        Regex("""^Spawned Monster\s+(\d+)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE) to "生成怪物 #$1: $2",
        Regex("""^You are victorious!?$""", RegexOption.IGNORE_CASE) to "你胜利了！",
        Regex("""^Arena challenge cleared!?$""", RegexOption.IGNORE_CASE) to "竞技场通关成功！",
        Regex("""^Arena challenge failed\.?$""", RegexOption.IGNORE_CASE) to "竞技场挑战失败",
        Regex("""^Grindfest cleared!?$""", RegexOption.IGNORE_CASE) to "压榨界通关成功！",
        Regex("""^Item world cleared!?$""", RegexOption.IGNORE_CASE) to "道具界通关成功！",
        Regex("""^Tower floor (.+?) cleared!?$""", RegexOption.IGNORE_CASE) to "已通关第 $1 层塔楼",
        Regex("""^You gain no EXP due to exhaustion\.?$""", RegexOption.IGNORE_CASE) to "你已精疲力竭，无法获得经验",
        Regex("""^You gain ([\d,]+) EXP\.?$""", RegexOption.IGNORE_CASE) to "你获得了 $1 经验",
        Regex("""^You gain ([\d,]+) Credits?\.?$""", RegexOption.IGNORE_CASE) to "你获得了 $1 Credits",
        Regex("""^(.+?) drops \[(.+?)\]\.?$""") to "$1 掉落了 [$2]",
        Regex("""^(.+?) drops a (.+?) power ?up!?$""", RegexOption.IGNORE_CASE) to "$1 掉落了一颗 $2",
        Regex("""^You obtained \[(.+?)\]\.?$""") to "你获得了 [$1]",
        Regex("""^A traveling salesmoogle gives you ([\d,]+) credits? for (.+?)\.?$""", RegexOption.IGNORE_CASE) to "自动出售 $2 获得了 $1 Credits",
        Regex("""^A traveling salesmoogle salvages (.+?) into (.+?)\.?$""", RegexOption.IGNORE_CASE) to "自动分解 $1 获得了 $2",
        Regex("""^The potential of [Yy]our equipment has grown!?$""") to "装备潜能等级提升了！",
        Regex("""^The equipment's potential has increased by (\d+) points?!?$""") to "装备潜能经验提升了 $1 点！",
        Regex("""^Unlocked innate potential\.?$""", RegexOption.IGNORE_CASE) to "已解锁装备内在潜能",

        // ── 谜语大师（Riddlemaster） ─────────────────────────────────────────
        Regex("""^The Riddlemaster listens to your answer, tries to keep a pensive face, then breaks into a wide grin\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，努力保持沉思的表情，然后咧嘴大笑。",
        Regex("""^The Riddlemaster listens to your answer and winks at you\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，向你眨眼。",
        Regex("""^The Riddlemaster listens to your answer and cackles hysterically\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，歇斯底里地笑了起来。",
        Regex("""^The Riddlemaster listens to your answer and grins mischievously\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，顽皮地笑了起来。",
        Regex("""^The Riddlemaster listens to your answer and shows no reaction whatsoever\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，没有任何反应。",
        Regex("""^The Riddlemaster listens to your answer and snorts ambiguously\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，含糊地哼了一声。",
        Regex("""^The Riddlemaster listens to your answer and starts humming a jaunty tune\.?$""", RegexOption.IGNORE_CASE) to "御谜士听了你的回答，开始哼起欢快的曲调。",

        // ── 灵动架势 / 冷却 / 资源不足 ──────────────────────────────────────
        Regex("""^Spirit Stance Engaged\.?$""", RegexOption.IGNORE_CASE) to "灵动架势已开启",
        Regex("""^Spirit Stance Exhausted\.?$""", RegexOption.IGNORE_CASE) to "灵动架势无法维持",
        Regex("""^Spirit Stance Disabled\.?$""", RegexOption.IGNORE_CASE) to "灵动架势已关闭",
        Regex("""^Insufficient overcharge or spirit for Spirit Stance\.?$""", RegexOption.IGNORE_CASE) to "灵力或斗气不足，无法开启灵动架势",
        Regex("""^Insufficient overcharge to use (.+?)\.?$""", RegexOption.IGNORE_CASE) to "斗气不足，无法使用 $1",
        Regex("""^Cooldown expired for (.+?)\.?$""", RegexOption.IGNORE_CASE) to "$1 已冷却完毕",
        Regex("""^Cooldown is still pending for (.+?)\.?$""", RegexOption.IGNORE_CASE) to "$1 仍在冷却中",

        // ── 你的攻击 / 副手 / 法术命中怪物 ───────────────────────────────────
        Regex("""^You (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你对 $2 发动 $1，造成 $3 点$4伤害",
        Regex("""^You crit (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你暴击了 $1，造成 $2 点$3伤害",
        Regex("""^You hit (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你击中了 $1，造成 $2 点$3伤害",
        Regex("""^You glance (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你擦伤了 $1，造成 $2 点$3伤害",
        Regex("""^You counter (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你反击了 $1，造成 $2 点$3伤害",
        Regex("""^Your offhand attack (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击对 $2 发动 $1，造成 $3 点$4伤害",
        Regex("""^Your offhand attack crits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击暴击了 $1，造成 $2 点$3伤害",
        Regex("""^Your offhand attack hits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击击中了 $1，造成 $2 点$3伤害",
        Regex("""^Your offhand attack glances (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击擦伤了 $1，造成 $2 点$3伤害",
        Regex("""^Your [Ss]pike [Ss]hield hits (.+?) for ([\d,]+) points of (.+?) damage\.?$""") to "你的刺盾反弹了 $1，造成 $2 点$3伤害",
        Regex("""^Your [Ss]pike [Ss]hield hits (.+?) for ([\d,]+) (.+?) damage\.?$""") to "你的刺盾反弹了 $1，造成 $2 点$3伤害",
        Regex("""^Your (.+?) (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 对 $3 发动 $2，造成 $4 点$5伤害",
        Regex("""^Your (.+?) crits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 暴击了 $2，造成 $3 点$4伤害",
        Regex("""^Your (.+?) hits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 击中了 $2，造成 $3 点$4伤害",

        // ── 闪避 / 格挡 / 招架 / 抵抗（敌人对你的防御 & 你对敌人的防御）───────
        Regex("""^(.+?) deftly evades your offhand attack\.?$""") to "$1 灵巧地闪避了你的副手攻击",
        Regex("""^(.+?) evades your offhand attack\.?$""") to "$1 闪避了你的副手攻击",
        Regex("""^(.+?) deftly evades your attack\.?$""") to "$1 灵巧地闪避了你的攻击",
        Regex("""^(.+?) evades your attack\.?$""") to "$1 闪避了你的攻击",
        Regex("""^(.+?) deftly evades your spell\.?$""") to "$1 灵巧地闪避了你的法术",
        Regex("""^(.+?) evades your spell\.?$""") to "$1 闪避了你的法术",
        Regex("""^(.+?) parries your attack\.?$""") to "$1 招架了你的攻击",
        Regex("""^(.+?) blocks your attack\.?$""") to "$1 格挡了你的攻击",
        Regex("""^(.+?) partially resists the effects of your spell\.?$""") to "$1 部分抵抗了你的法术",
        Regex("""^(.+?) shrugs off the effects of your spell\.?$""") to "$1 完全抵抗了你的法术",
        Regex("""^(.+?) resists your spell\.?$""") to "$1 抵抗了你的法术",
        Regex("""^You evade the attack from (.+?)\.?$""") to "你完全闪避了来自 $1 的攻击",
        Regex("""^You block the attack from (.+?)\.?$""") to "你完全格挡了来自 $1 的攻击",
        Regex("""^You parry the attack from (.+?)\.?$""") to "你完全招架了来自 $1 的攻击",
        Regex("""^You partially parry the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你招架了 $1 的部分攻击，受到 $2 点$3伤害",
        Regex("""^You partially block the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你格挡了 $1 的部分攻击，受到 $2 点$3伤害",
        Regex("""^You resist the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你抵抗了 $1 的部分伤害，受到 $2 点$3伤害",

        // ── 敌人攻击 / 施法 / 未命中 ──────────────────────────────────────────
        Regex("""^(.+?) crits you, causing ([\d,]+) points of (.+?) damage\.?$""") to "$1 暴击了你，造成 $2 点$3伤害",
        Regex("""^(.+?) hits you, causing ([\d,]+) points of (.+?) damage\.?$""") to "$1 击中了你，造成 $2 点$3伤害",
        Regex("""^(.+?) glances you, causing ([\d,]+) points of (.+?) damage\.?$""") to "$1 擦伤了你，造成 $2 点$3伤害",
        Regex("""^(.+?) crits you for ([\d,]+) (.+?) damage\.?$""") to "$1 暴击了你，造成 $2 点$3伤害",
        Regex("""^(.+?) hits you for ([\d,]+) (.+?) damage\.?$""") to "$1 击中了你，造成 $2 点$3伤害",
        Regex("""^(.+?) glances you for ([\d,]+) (.+?) damage\.?$""") to "$1 擦伤了你，造成 $2 点$3伤害",
        Regex("""^(.+?) casts (.+?), but misses the attack\.?$""") to "$1 施放了 $2，但没有命中",
        Regex("""^(.+?) uses (.+?), but misses the attack\.?$""") to "$1 使用了 $2，但没有命中",
        Regex("""^(.+?) misses the attack against you\.?$""") to "$1 对你的攻击未命中",
        Regex("""^You miss the attack against (.+?)\.?$""") to "你对 $1 的攻击未命中",
        Regex("""^(.+?) casts (.+?) on you\.?$""") to "$1 对你施放了 $2",
        Regex("""^(.+?) casts (.+?)\.?$""") to "$1 施放了 $2",
        Regex("""^(.+?) uses (.+?) in the general direction of a shadow, missing you completely\.?$""") to "$1 的 $2 只掠过了你的阴影",
        Regex("""^(.+?) vigorously whiffs at a shadow, missing you completely\.?$""") to "$1 的攻击只掠过了你的阴影",
        Regex("""^(.+?) uses (.+?)\.?$""") to "$1 使用了 $2",
        Regex("""^You are crit for ([\d,]+) (.+?) damage\.?$""") to "你被暴击，受到 $1 点$2伤害",
        Regex("""^You are hit for ([\d,]+) (.+?) damage\.?$""") to "你被击中，受到 $1 点$2伤害",
        Regex("""^You cast (.+?)\.?$""") to "你施放了 $1",
        Regex("""^You use (.+?)\.?$""") to "你使用了 $1",

        // ── 持续伤害 (DoT) / 吸收 / 治疗 / 吸取 ──────────────────────────────
        Regex("""^Bleeding Wound hits (.+?) for ([\d,]+) damage\.?$""") to "$1 受到 $2 点流血伤害",
        Regex("""^Spreading Poison hits (.+?) for ([\d,]+) damage\.?$""") to "$1 受到 $2 点中毒伤害",
        Regex("""^Deep Burns hits (.+?) for ([\d,]+) damage\.?$""") to "$1 受到 $2 点灼烧伤害",
        Regex("""^(.+?) absorbs ([\d,]+) damage from the attack into Spirit Shield\.?$""") to "$1 使用灵力盾吸收了 $2 点伤害",
        Regex("""^You are healed for ([\d,]+) Health Points\.?$""") to "你恢复了 $1 点生命",
        Regex("""^Recovered ([\d,]+) points of health\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点生命",
        Regex("""^Recovered ([\d,]+) points of mana\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点魔力",
        Regex("""^Recovered ([\d,]+) points of spirit\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点灵力",
        Regex("""^(.+?) restores ([\d,]+) points of health\.?$""") to "$1 恢复了 $2 点生命",
        Regex("""^You drain ([\d,]+) points of health from (.+?)\.?$""") to "你从 $2 身上吸取了 $1 点生命",
        Regex("""^You drain ([\d,]+) points of mana from (.+?)\.?$""") to "你从 $2 身上吸取了 $1 点魔力",
        Regex("""^You drain ([\d,]+) points of spirit from (.+?)\.?$""") to "你从 $2 身上吸取了 $1 点灵力",

        // ── 状态效果获得 / 失效 / 驱散 ───────────────────────────────────────
        Regex("""^(.+?) gains? the effect (.+?)\.?$""") to "$1 获得了状态 $2",
        Regex("""^The effect (.+?) on (.+?) has worn off\.?$""") to "$2 身上的状态 $1 已失效",
        Regex("""^The effect (.+?) has worn off\.?$""") to "状态 $1 已失效",
        Regex("""^The effect (.+?) on (.+?) has expired\.?$""") to "$2 身上的状态 $1 已过期",
        Regex("""^The effect (.+?) has expired\.?$""") to "状态 $1 已过期",
        Regex("""^The effect (.+?) was dispelled\.?$""") to "状态 $1 已被驱散",
        Regex("""^(.+?) has been defeated\.?$""") to "$1 已被击败",

        // ── 通用片段兜底（必须在完整句子之后） ───────────────────────────────
        Regex("""counter (.+?) for ([\d,]+)""") to "反击 $1 造成 $2",
        Regex("""healing (.+?) for ([\d,]+) points of health""") to "治疗 $1 $2 点生命",
        Regex("""for ([\d,]+) (.+?) damage""") to "造成 $1 点$2伤害",
        Regex("""for ([\d,]+) damage""") to "造成 $1 点伤害",
    )

    // 完整词/词组字典（按长词在前排列，对纯英文词使用边界匹配以避免损坏单词内部）
    private val exactDictionary: List<Pair<String, String>> = listOf(
        // 状态效果
        "Overwhelming Strikes" to "压制打击",
        "Breached Defense" to "防御崩溃",
        "Spreading Poison" to "扩散之毒",
        "Magically Snared" to "魔磁网",
        "Coalesced Mana" to "魔力合流",
        "Freezing Limbs" to "冰封肢体",
        "Blunted Attack" to "攻击钝化",
        "Turbulent Air" to "空气湍流",
        "Searing Skin" to "焦灼皮肤",
        "Bleeding Wound" to "流血伤口",
        "Spirit Shield" to "灵力盾",
        "Deep Burns" to "深层灼伤",
        "Ether Tap" to "魔力回流",
        "Immobilized" to "固定",
        "Imperiled" to "陷危",
        "Weakened" to "虚弱",
        "Confused" to "混乱",
        "Silenced" to "沉默",
        "Blinded" to "盲目",
        "Slowed" to "缓慢",
        "Asleep" to "沉眠",

        // 技能 / 魔法
        "Orbital Friendship Cannon" to "友情轨道炮",
        "Chained Lightning" to "连锁闪电",
        "Storms of Njord" to "尼奥尔德风暴",
        "Flames of Loki" to "邪神之火",
        "Absorbing Ward" to "吸收结界",
        "Paradise Lost" to "失乐园",
        "Wrath of Thor" to "雷神之怒",
        "Merciful Blow" to "仁慈一击",
        "Concussive Strike" to "震荡打击",
        "Arcane Focus" to "奥术集中",
        "Spark of Life" to "生命火花",
        "Shadow Veil" to "影纱",
        "Vital Strike" to "要害打击",
        "Fiery Blast" to "炎爆术",
        "Disintegrate" to "瓦解",
        "Shockblast" to "电能爆破",
        "Fimbulvetr" to "芬布尔之冬",
        "Downburst" to "下击暴流",
        "Banishment" to "放逐",
        "Corruption" to "腐化",
        "Protection" to "守护",
        "Immobilize" to "固定",
        "Full-Cure" to "完全治疗术",
        "FUS RO DAH" to "不卸之力",
        "Ragnarok" to "诸神黄昏",
        "Inferno" to "地狱火",
        "Blizzard" to "暴风雪",
        "Confuse" to "混乱",
        "Silence" to "沉默",
        "Imperil" to "陷危",
        "Weaken" to "虚弱",
        "Freeze" to "冰冻",
        "Absorb" to "吸收",
        "Smite" to "惩戒",
        "Blind" to "致盲",
        "Sleep" to "沉眠",
        "Drain" to "枯竭",
        "Regen" to "细胞活化",
        "Haste" to "急速",
        "Slow" to "缓慢",
        "Gale" to "烈风",
        "Cure" to "治疗术",
        "Scan" to "扫描",
        "Flee" to "逃跑",

        // 消耗品 / 宝石
        "Infusion of Divinity" to "神圣魔药",
        "Infusion of Darkness" to "黑暗魔药",
        "Infusion of Lightning" to "闪电魔药",
        "Infusion of Storms" to "风暴魔药",
        "Infusion of Flames" to "火焰魔药",
        "Infusion of Frost" to "冰冷魔药",
        "Infusion of Gaia" to "盖亚魔药",
        "Scroll of Absorption" to "吸收卷轴",
        "Scroll of Protection" to "保护卷轴",
        "Scroll of Swiftness" to "加速卷轴",
        "Scroll of the Avatar" to "化身卷轴",
        "Scroll of Shadows" to "幻影卷轴",
        "Scroll of the Gods" to "神之卷轴",
        "Scroll of Life" to "生命卷轴",
        "Caffeinated Candy" to "咖啡因糖果",
        "Health Draught" to "生命饮剂",
        "Spirit Draught" to "灵力饮剂",
        "Health Potion" to "生命药水",
        "Health Elixir" to "生命秘药",
        "Spirit Potion" to "灵力药水",
        "Spirit Elixir" to "灵力秘药",
        "Mana Draught" to "法力饮剂",
        "Energy Drink" to "能量饮料",
        "Mana Potion" to "法力药水",
        "Mana Elixir" to "法力秘药",
        "Last Elixir" to "终极秘药",
        "Flower Vase" to "花瓶",
        "Bubble-Gum" to "泡泡糖",
        "Soul Stone" to "灵魂石",
        "Health Gem" to "生命宝石",
        "Spirit Gem" to "灵力宝石",
        "Mystic Gem" to "神秘宝石",
        "Mana Gem" to "魔力宝石",

        // 动作与伤害类型
        "Health Points" to "生命",
        "Magic Points" to "魔力",
        "Channeling" to "引导",
        "Defending" to "防御",
        "Focusing" to "集中",
        "Fleeing" to "逃跑",
        "Crushing" to "打击",
        "Slashing" to "斩击",
        "Piercing" to "刺击",
        "crushing" to "打击",
        "slashing" to "斩击",
        "piercing" to "刺击",
        "Fire" to "火焰",
        "Cold" to "冰冷",
        "Elec" to "闪电",
        "Wind" to "疾风",
        "Holy" to "神圣",
        "Dark" to "黑暗",
        "Void" to "虚空",
        "fire" to "火焰",
        "cold" to "冰冷",
        "elec" to "闪电",
        "wind" to "疾风",
        "holy" to "神圣",
        "dark" to "黑暗",
        "void" to "虚空",
    )

    private val boundaryDictionary: List<Pair<Regex, String>> = exactDictionary.map { (en, zh) ->
        Regex("""(?<![A-Za-z0-9-])${Regex.escape(en)}(?![A-Za-z0-9-])""") to zh
    }

    fun displayText(raw: String, language: String): String =
        if (language == "zh") translate(raw) else raw

    /** 状态标签只匹配完整名称，避免误译未知状态或专名的一部分。 */
    fun displayEffectName(raw: String, language: String): String =
        if (language == "zh") exactDictionary.firstOrNull { it.first == raw }?.second ?: raw else raw

    private fun translate(raw: String): String {
        if (raw.isBlank()) return raw
        var s = raw.trim()
        for ((re, rep) in regexRules) {
            s = re.replace(s, rep)
        }
        for ((re, zh) in boundaryDictionary) {
            s = re.replace(s, zh)
        }
        return s
    }
}
