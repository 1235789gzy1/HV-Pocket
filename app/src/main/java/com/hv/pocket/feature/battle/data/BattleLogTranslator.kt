package com.hv.pocket.feature.battle.data

import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.EquipmentNameTranslator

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
        // ── 特殊系统 / 初始化 / 胜利 / 升级 / 熟练度 / 结算 ──────────────────
        Regex("""^Initializing random encounter\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化随机遭遇战（第 $1/$2 轮）…",
        Regex("""^Initializing random encounter\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化随机遭遇战…",
        Regex("""^Initializing arena challenge\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化竞技场挑战（第 $1/$2 轮）…",
        Regex("""^Initializing arena challenge\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化竞技场挑战…",
        Regex("""^Initializing Grindfest\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化压榨界战斗（第 $1/$2 轮）…",
        Regex("""^Initializing Grindfest\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化压榨界战斗…",
        Regex("""^Initializing Item World\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化道具界战斗（第 $1/$2 轮）…",
        Regex("""^Initializing Item World\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化道具界战斗…",
        Regex("""^Initializing Ring of Blood\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化浴血擂台（第 $1/$2 轮）…",
        Regex("""^Initializing Ring of Blood\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化浴血擂台…",
        Regex("""^Initializing The Tower\s*\(Floor\s*(\d+)\)\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化塔楼 第 $1 层（第 $2/$3 轮）…",
        Regex("""^Initializing The Tower\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化塔楼战斗（第 $1/$2 轮）…",
        Regex("""^Initializing The Tower\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化塔楼战斗…",
        Regex("""^Initializing (.+?)\s*\(Round\s*(\d+)\s*/\s*(\d+)\)\s*\.\.\.$""", RegexOption.IGNORE_CASE) to "正在初始化 $1（第 $2/$3 轮）…",
        Regex("""^Spawned Monster\s+([A-Z0-9]+)\s*:\s*MID=(\d+)\s*\((.+?)\)\s+LV=(\d+)\s+HP=(\d+)$""", RegexOption.IGNORE_CASE) to "生成怪物 $1：$3（Lv.$4，HP $5）",
        Regex("""^Spawned Monster\s+([A-Z0-9]+)\s*:\s*(.+)$""", RegexOption.IGNORE_CASE) to "生成怪物 $1：$2",
        Regex("""^You have reached Level\s+(\d+)!?$""", RegexOption.IGNORE_CASE) to "🎉 你升到了 Lv.$1！",
        Regex("""^You are victorious!\s*You gain ([\d,]+) exp\s+Tower floor (\d+) cleared!?$""", RegexOption.IGNORE_CASE) to "你胜利了！获得 $1 经验，已通关塔楼第 $2 层！",
        Regex("""^You are victorious!\s*You gain ([\d,]+) exp\s+You gain ([\d,]+) credits\s+Arena challenge cleared!?$""", RegexOption.IGNORE_CASE) to "你胜利了！获得 $1 经验、$2 Credits，竞技场通关！",
        Regex("""^You are victorious!\s*You gain ([\d,]+) exp\s+(.+)$""", RegexOption.IGNORE_CASE) to "你胜利了！获得 $1 经验（$2）",
        Regex("""^You are victorious!\s*You gain ([\d,]+) exp\.?$""", RegexOption.IGNORE_CASE) to "你胜利了！获得 $1 经验",
        Regex("""^You are victorious!?$""", RegexOption.IGNORE_CASE) to "你胜利了！",
        Regex("""^Arena challenge cleared!?$""", RegexOption.IGNORE_CASE) to "竞技场通关成功！",
        Regex("""^Arena challenge failed\.?$""", RegexOption.IGNORE_CASE) to "竞技场挑战失败",
        Regex("""^Grindfest cleared!?$""", RegexOption.IGNORE_CASE) to "压榨界通关成功！",
        Regex("""^Item world cleared!?$""", RegexOption.IGNORE_CASE) to "道具界通关成功！",
        Regex("""^Tower floor (.+?) cleared!?$""", RegexOption.IGNORE_CASE) to "已通关第 $1 层塔楼",
        Regex("""^You gain no EXP due to exhaustion\.?$""", RegexOption.IGNORE_CASE) to "你已精疲力竭，无法获得经验",
        Regex("""^Insufficient overcharge or spirit for Spirit Stance\.?$""", RegexOption.IGNORE_CASE) to "斗气或灵力不足，无法开启灵动架势。",
        Regex("""^You gain ([\d.,]+) points of (.+?) proficiency\.?$""", RegexOption.IGNORE_CASE) to "获得 $1 点$2熟练度",
        Regex("""^You gain ([\d,]+) EXP!?\.?$""", RegexOption.IGNORE_CASE) to "你获得了 $1 经验",
        Regex("""^You gain ([\d,]+) Credits?!?\.?$""", RegexOption.IGNORE_CASE) to "你获得了 $1 Credits",
        Regex("""^Battle Clear Bonus!\s*\[(.+?)\]\.?$""", RegexOption.IGNORE_CASE) to "通关奖励：[$1]",
        Regex("""^Arena Extra Bonus!\s*You obtained (\d+)x \[(.+?)\]\.?$""", RegexOption.IGNORE_CASE) to "竞技场额外奖励：获得 $1× [$2]",
        Regex("""^(.+?) drop(?:s|ped) \[(.+?)\]\.?$""") to "$1 掉落了 [$2]",
        Regex("""^(.+?) drops a (.+?) power ?up!?$""", RegexOption.IGNORE_CASE) to "$1 掉落了一颗 $2",
        Regex("""^You obtained (\d+)x \[(.+?)\]\.?$""", RegexOption.IGNORE_CASE) to "你获得了 $1× [$2]",
        Regex("""^You obtained \[(.+?)\]\.?$""") to "你获得了 [$1]",
        Regex("""^A traveling salesmoogle gives you \[?([\d,]+) credits?\]? for it\.?$""", RegexOption.IGNORE_CASE) to "自动出售获得了 $1 Credits",
        Regex("""^A traveling salesmoogle gives you \[?([\d,]+) credits?\]? for (.+?)\.?$""", RegexOption.IGNORE_CASE) to "自动出售 $2 获得了 $1 Credits",
        Regex("""^A traveling salesmoogle salvages it into (.+?), plus \[?([\d,]+) Credits?\]? for the remains\.?$""", RegexOption.IGNORE_CASE) to "自动分解获得了 $1，并额外获得 $2 Credits",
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

        // ── 你的攻击 / 副手 / 技能 / 法术命中怪物 ────────────────────────────
        Regex("""^You (\d+x-crit) (.+?), which partially parries, causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你对 $2 发动 $1（被部分招架），造成 $3 点$4伤害",
        Regex("""^You crit (.+?), which partially parries, causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你暴击了 $1（被部分招架），造成 $2 点$3伤害",
        Regex("""^You hit (.+?), which partially parries, causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你击中了 $1（被部分招架），造成 $2 点$3伤害",
        Regex("""^You glance (.+?), which partially parries, causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你擦伤了 $1（被部分招架），造成 $2 点$3伤害",
        Regex("""^You (\d+x-crit) (.+?), causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你对 $2 发动 $1，造成 $3 点$4伤害",
        Regex("""^You crit (.+?), causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你暴击了 $1，造成 $2 点$3伤害",
        Regex("""^You hit (.+?), causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你击中了 $1，造成 $2 点$3伤害",
        Regex("""^You glance (.+?), causing ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你擦伤了 $1，造成 $2 点$3伤害",
        Regex("""^You (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你对 $2 发动 $1，造成 $3 点$4伤害",
        Regex("""^You crit (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你暴击了 $1，造成 $2 点$3伤害",
        Regex("""^You hit (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你击中了 $1，造成 $2 点$3伤害",
        Regex("""^You glance (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你擦伤了 $1，造成 $2 点$3伤害",
        Regex("""^You counter (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你反击了 $1，造成 $2 点$3伤害",
        Regex("""^(.+?)\s+was (\d+x-crit) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 受到 $2，承受 $3 点$4伤害",
        Regex("""^(.+?)\s+was crit for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 被暴击，承受 $2 点$3伤害",
        Regex("""^(.+?)\s+was hit for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 被击中，承受 $2 点$3伤害",
        Regex("""^(.+?)\s+was glanced for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 被擦伤，承受 $2 点$3伤害",
        Regex("""^Your offhand attack (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击对 $2 发动 $1，造成 $3 点$4伤害",
        Regex("""^Your offhand attack crits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击暴击了 $1，造成 $2 点$3伤害",
        Regex("""^Your offhand attack hits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击击中了 $1，造成 $2 点$3伤害",
        Regex("""^Your offhand attack glances (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的副手攻击擦伤了 $1，造成 $2 点$3伤害",
        Regex("""^Your [Ss]pike [Ss]hield hits (.+?) for ([\d,]+) points of (.+?) damage\.?$""") to "你的刺盾反弹了 $1，造成 $2 点$3伤害",
        Regex("""^Your [Ss]pike [Ss]hield hits (.+?) for ([\d,]+) (.+?) damage\.?$""") to "你的刺盾反弹了 $1，造成 $2 点$3伤害",
        Regex("""^Your (.+?) (\d+x-crit)s? (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 对 $3 发动 $2，造成 $4 点$5伤害",
        Regex("""^Your (.+?) crits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 暴击了 $2，造成 $3 点$4伤害",
        Regex("""^Your (.+?) hits (.+?) for ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "你的 $1 击中了 $2，造成 $3 点$4伤害",

        // ── 元素打击 / 虚空打击附加伤害（Fire/Cold/Elec/Wind/Holy/Dark/Void Strike）──
        Regex("""^([A-Za-z]+) Strike crits (.+?), causing ([\d,]+) additional (?:points of )?(.+?) damage\.?$""", RegexOption.IGNORE_CASE) to "$1打击暴击了 $2，造成 $3 点额外$4伤害",
        Regex("""^([A-Za-z]+) Strike hits (.+?), causing ([\d,]+) additional (?:points of )?(.+?) damage\.?$""", RegexOption.IGNORE_CASE) to "$1打击击中了 $2，造成 $3 点额外$4伤害",
        Regex("""^([A-Za-z]+) Strike glances (.+?), causing ([\d,]+) additional (?:points of )?(.+?) damage\.?$""", RegexOption.IGNORE_CASE) to "$1打击擦伤了 $2，造成 $3 点额外$4伤害",
        Regex("""^([A-Za-z]+) Strike hits (.+?), causing ([\d,]+) (?:points of )?(.+?) damage\.?$""", RegexOption.IGNORE_CASE) to "$1打击击中了 $2，造成 $3 点$4伤害",
        Regex("""^([A-Za-z]+) Strike hits (.+?) for ([\d,]+) (?:additional )?(?:points of )?(.+?) damage\.?$""", RegexOption.IGNORE_CASE) to "$1打击击中了 $2，造成 $3 点$4伤害",

        // ── 闪避 / 格挡 / 招架 / 抵抗（敌人对你的防御 & 你对敌人的防御）───────
        Regex("""^(.+?) deftly evades your offhand attack\.?$""") to "$1 灵巧地闪避了你的副手攻击",
        Regex("""^(.+?) evades your offhand attack\.?$""") to "$1 闪避了你的副手攻击",
        Regex("""^(.+?) deftly evades your attack\.?$""") to "$1 灵巧地闪避了你的攻击",
        Regex("""^(.+?) evades your attack\.?$""") to "$1 闪避了你的攻击",
        Regex("""^(.+?) deftly evades your spell\.?$""") to "$1 灵巧地闪避了你的法术",
        Regex("""^(.+?) evades your spell\.?$""") to "$1 闪避了你的法术",
        Regex("""^(.+?) dodges your attack\.?$""") to "$1 闪避了你的攻击",
        Regex("""^(.+?) parries your attack\.?$""") to "$1 招架了你的攻击",
        Regex("""^(.+?) blocks your attack\.?$""") to "$1 格挡了你的攻击",
        Regex("""^(.+?) partially resists the effects of your spell\.?$""") to "$1 部分抵抗了你的法术",
        Regex("""^(.+?) shrugs off the effects of your spell\.?$""") to "$1 完全抵抗了你的法术",
        Regex("""^(.+?) resists your spell\.?$""") to "$1 抵抗了你的法术",
        Regex("""^You partially block and parry the attack from (.+?)\.?$""") to "你部分格挡并招架了来自 $1 的攻击",
        Regex("""^You block and partially parry the attack from (.+?)\.?$""") to "你格挡并部分招架了来自 $1 的攻击",
        Regex("""^You partially block and parry the attack\.?$""") to "你部分格挡并招架了攻击",
        Regex("""^You block and partially parry the attack\.?$""") to "你格挡并部分招架了攻击",
        Regex("""^You block and resist the attack\.?$""") to "你格挡并抵抗了攻击",
        Regex("""^You evade the attack from (.+?)\.?$""") to "你完全闪避了来自 $1 的攻击",
        Regex("""^You block the attack from (.+?)\.?$""") to "你完全格挡了来自 $1 的攻击",
        Regex("""^You parry the attack from (.+?)\.?$""") to "你完全招架了来自 $1 的攻击",
        Regex("""^You evade the attack\.?$""") to "你完全闪避了攻击",
        Regex("""^You block the attack\.?$""") to "你完全格挡了攻击",
        Regex("""^You parry the attack\.?$""") to "你完全招架了攻击",
        Regex("""^You partially parry the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你招架了 $1 的部分攻击，受到 $2 点$3伤害",
        Regex("""^You partially block the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你格挡了 $1 的部分攻击，受到 $2 点$3伤害",
        Regex("""^You resist the attack from (.+?), and take ([\d,]+) (.+?) damage\.?$""") to "你抵抗了 $1 的部分伤害，受到 $2 点$3伤害",

        // ── 敌人攻击 / 施法（含格挡/招架/抵抗分支） / 未命中 ─────────────────
        Regex("""^(.+?) crits you; you partially block and partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 暴击了你（部分格挡+招架），受到 $2 点$3伤害",
        Regex("""^(.+?) hits you; you partially block and partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 击中了你（部分格挡+招架），受到 $2 点$3伤害",
        Regex("""^(.+?) glances you; you partially block and partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 擦伤了你（部分格挡+招架），受到 $2 点$3伤害",
        Regex("""^(.+?) crits you; you partially block the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 暴击了你（部分格挡），受到 $2 点$3伤害",
        Regex("""^(.+?) hits you; you partially block the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 击中了你（部分格挡），受到 $2 点$3伤害",
        Regex("""^(.+?) glances you; you partially block the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 擦伤了你（部分格挡），受到 $2 点$3伤害",
        Regex("""^(.+?) crits you; you partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 暴击了你（部分招架），受到 $2 点$3伤害",
        Regex("""^(.+?) hits you; you partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 击中了你（部分招架），受到 $2 点$3伤害",
        Regex("""^(.+?) glances you; you partially parry the attack, and take ([\d,]+) (?:points of )?(.+?) damage\.?$""") to "$1 擦伤了你（部分招架），受到 $2 点$3伤害",
        Regex("""^(.+?) casts (.+?), which crits! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 暴击了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which hits! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 击中了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which glances! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 擦伤了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which crits! You resist the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 暴击了你（抵抗），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which hits! You resist the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 击中了你（抵抗），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which glances! You resist the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 擦伤了你（抵抗），受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which crits! You take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 暴击了你，受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which hits! You take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 击中了你，受到 $3 点$4伤害",
        Regex("""^(.+?) casts (.+?), which glances! You take ([\d,]+) (.+?) damage\.?$""") to "$1 施放 $2 擦伤了你，受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which crits! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 暴击了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which hits! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 击中了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which glances! You partially block the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 擦伤了你（部分格挡），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which crits! You partially parry the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 暴击了你（部分招架），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which hits! You partially parry the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 击中了你（部分招架），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which glances! You partially parry the attack, and take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 擦伤了你（部分招架），受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which crits! You take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 暴击了你，受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which hits! You take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 击中了你，受到 $3 点$4伤害",
        Regex("""^(.+?) uses (.+?), which glances! You take ([\d,]+) (.+?) damage\.?$""") to "$1 使用 $2 擦伤了你，受到 $3 点$4伤害",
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
        Regex("""^Your spirit shield absorbs ([\d,]+) points? of damage from the attack into ([\d,]+) points? of spirit damage\.?$""", RegexOption.IGNORE_CASE) to "你的灵力盾吸收了 $1 点伤害，转为 $2 点灵力损耗",
        Regex("""^(.+?) absorbs ([\d,]+) damage from the attack into Spirit Shield\.?$""") to "$1 使用灵力盾吸收了 $2 点伤害",
        Regex("""^You are healed for ([\d,]+) Health Points\.?$""") to "你恢复了 $1 点生命",
        Regex("""^Recovered ([\d,]+) points of health\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点生命",
        Regex("""^Recovered ([\d,]+) points of mana\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点魔力",
        Regex("""^Recovered ([\d,]+) points of spirit\.?$""", RegexOption.IGNORE_CASE) to "你恢复了 $1 点灵力",
        Regex("""^(.+?) restores ([\d,]+) points of health\.?$""") to "$1 恢复了 $2 点生命",
        Regex("""^(.+?) restores ([\d,]+) points of (?:mana|magic)\.?$""") to "$1 恢复了 $2 点魔力",
        Regex("""^(.+?) restores ([\d,]+) points of spirit\.?$""") to "$1 恢复了 $2 点灵力",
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
        // 状态效果（含玩家 Buff、药水/魔药状态、怪物 Debuff 与特殊 Boss 状态）
        "Blessing of the RiddleMaster" to "御谜士的祝福",
        "Lamentations of the Future" to "未来的悲叹",
        "Wails of the Present" to "现世的哀嚎",
        "Overwhelming Strikes" to "压制打击",
        "Fury of the Sisters" to "姊妹们的盛怒",
        "Screams of the Past" to "昔日的凄叫",
        "Cloak of the Fallen" to "陨落斗篷",
        "Penetrated Armor" to "破甲",
        "Infused Lightning" to "雷电缠身",
        "Infused Divinity" to "神圣附体",
        "Infused Darkness" to "黑暗笼罩",
        "Infused Gaia" to "大地注入",
        "Breached Defense" to "防御崩溃",
        "Spreading Poison" to "扩散之毒",
        "Magically Snared" to "魔磁网",
        "Sleeper Imprint" to "沉睡烙印",
        "Infused Flames" to "火焰注入",
        "Infused Frost" to "冰霜缠绕",
        "Infused Storm" to "暴风环绕",
        "Coalesced Mana" to "魔力合流",
        "Freezing Limbs" to "冰封肢体",
        "Blunted Attack" to "攻击钝化",
        "Turbulent Air" to "空气湍流",
        "Spirit Stance" to "灵动架势",
        "Spike Shield" to "尖刺护盾",
        "Replenishment" to "魔力饮剂",
        "Regeneration" to "生命饮剂",
        "Refreshment" to "灵力饮剂",
        "Burning Soul" to "焚烧的灵魂",
        "Ripened Soul" to "鲜美的灵魂",
        "Searing Skin" to "焦灼皮肤",
        "Bleeding Wound" to "流血伤口",
        "Spirit Shield" to "灵力盾",
        "Spirit Theft" to "灵力吸窃",
        "Vital Theft" to "生命吸窃",
        "Ether Theft" to "魔力吸窃",
        "Heartseeker" to "觅心者",
        "Kicking Ass" to "海扁",
        "Channeling" to "引导",
        "Deep Burns" to "深层灼伤",
        "Ether Tap" to "魔力回流",
        "Immobilized" to "固定",
        "Caffeinated" to "咖啡因亢奋",
        "Overcharged" to "过载",
        "Exhausted" to "精疲力竭",
        "Energized" to "带劲",
        "Imperiled" to "陷危",
        "Weakened" to "虚弱",
        "Hastened" to "加速",
        "Confused" to "混乱",
        "Silenced" to "沉默",
        "Poisoned" to "中毒",
        "Protected" to "守护",
        "Stunned" to "眩晕",
        "Blinded" to "盲目",
        "Drained" to "枯竭",
        "Enraged" to "狂暴",
        "Burning" to "灼烧",
        "Chilled" to "寒冷",
        "Shocked" to "麻痹",
        "Cursed" to "诅咒",
        "Frozen" to "冰冻",
        "Slowed" to "缓慢",
        "Asleep" to "沉眠",

        // 技能 / 魔法
        "Orbital Friendship Cannon" to "友谊小马炮",
        "Chained Lightning" to "连锁闪电",
        "Storms of Njord" to "尼奥尔德风暴",
        "Flames of Loki" to "邪神之火",
        "Absorbing Ward" to "吸收结界",
        "Paradise Lost" to "失乐园",
        "Wrath of Thor" to "雷神之怒",
        "Merciful Blow" to "最后的慈悲",
        "Concussive Strike" to "震荡打击",
        "Frenzied Blows" to "狂乱百裂斩",
        "Shatter Strike" to "粉碎打击",
        "Skyward Sword" to "天空之剑",
        "Rending Blow" to "撕裂打击",
        "Great Cleave" to "大劈砍",
        "Iris Strike" to "虹膜打击",
        "Shield Bash" to "盾击",
        "Arcane Blow" to "奥术打击",
        "Backstab" to "背刺",
        "Arcane Focus" to "奥术集中",
        "Spark of Life" to "生命火花",
        "Shadow Veil" to "影纱",
        "Vital Strike" to "致命打击",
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
        "FUS RO DAH" to "龙吼",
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
        "Mana Draught" to "魔力饮剂",
        "Spirit Draught" to "灵力饮剂",
        "Health Potion" to "生命药水",
        "Mana Potion" to "魔力药水",
        "Health Elixir" to "生命秘药",
        "Mana Elixir" to "魔力秘药",
        "Spirit Elixir" to "灵力秘药",
        "Last Elixir" to "终极秘药",
        "Spirit Potion" to "灵力药水",
        "Mystic Gem" to "奥术宝石",
        "Health Gem" to "生命宝石",
        "Mana Gem" to "魔力宝石",
        "Spirit Gem" to "灵力宝石",
        "Bubble-Gum" to "泡泡糖",
        "Flower Vase" to "花瓶",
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

        // 熟练度类型
        "one-handed weapon" to "单手武器",
        "two-handed weapon" to "双手武器",
        "dual wielding" to "双持武器",
        "staff" to "法杖",
        "cloth armor" to "布甲",
        "light armor" to "轻甲",
        "heavy armor" to "重甲",
        "elemental magic" to "元素魔法",
        "divine magic" to "神圣魔法",
        "forbidden magic" to "暗黑魔法",
        "deprecating magic" to "减益魔法",
        "supportive magic" to "增益魔法",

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

    fun displayText(
        raw: String,
        language: String,
        knownMonsterNames: Set<String> = emptySet(),
    ): String = if (language == "zh") translate(raw, knownMonsterNames) else raw

    /** 状态标签匹配完整名称（兼容 `(Scroll)` 与 `(x2)` 叠层后缀及大小写），避免误译未知专名。 */
    fun displayEffectName(raw: String, language: String): String {
        if (language != "zh") return raw
        var base = raw.trim()
        var hasScroll = false
        var stackSuffix = ""
        val scrollMatch = Regex("""\s*\(Scroll\)\s*$""", RegexOption.IGNORE_CASE).find(base)
        if (scrollMatch != null) {
            hasScroll = true
            base = base.removeRange(scrollMatch.range).trim()
        }
        val stackMatch = Regex("""\s*\((x\d+)\)\s*$""", RegexOption.IGNORE_CASE).find(base)
        if (stackMatch != null) {
            stackSuffix = " (${stackMatch.groupValues[1].lowercase()})"
            base = base.removeRange(stackMatch.range).trim()
        }
        val translated = exactDictionary.firstOrNull { it.first.equals(base, ignoreCase = true) }?.second
            // 兜底：忽略大小写/空格/连字符/下划线的宽松匹配。
            // HV 的效果名会随来源变化（如 "Ether Tap" / "Ethertap" / "Ether-Tap"），
            // 严格 equals 会让这些合法状态直接漏译显示英文。
            ?: exactDictionary.firstOrNull { looseKey(it.first) == looseKey(base) }?.second
            ?: base
        return buildString {
            append(translated)
            append(stackSuffix)
            if (hasScroll) append(" (卷轴)")
        }
    }

    private fun looseKey(text: String): String =
        text.trim().lowercase().replace(Regex("""[\s\-_.·'’]+"""), "")

    /**
     * Buff/Debuff 效果说明中文翻译：
     * 优先按服务端原文 [rawDescEn] 动态正则翻译，严格保留服务端实时百分比数值（如 10%/20%/25%），
     * 仅当原文缺失或未命中动态模板时才回退到静态词条。
     */
    fun displayEffectDescription(nameEn: String, rawDescEn: String, language: String): String {
        if (language != "zh") return rawDescEn
        val raw = rawDescEn.trim()
        if (raw.isNotEmpty()) {
            for ((regex, replacement) in effectDescRegexZh) {
                if (regex.containsMatchIn(raw)) {
                    return regex.replace(raw, replacement)
                }
            }
        }
        val baseName = nameEn.trim()
            .replace(Regex("""\s*\(Scroll\)\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\(x\d+\)\s*$""", RegexOption.IGNORE_CASE), "")
            .trim()
        val byName = effectDescriptionsZh.entries.firstOrNull { it.key.equals(baseName, ignoreCase = true) }?.value
        if (byName != null) return byName
        if (raw.isEmpty()) return ""
        return effectDescFragmentsZh.fold(raw) { acc, (en, zh) -> acc.replace(en, zh, ignoreCase = true) }
    }

    private val effectDescRegexZh: List<Pair<Regex, String>> = listOf(
        Regex("""You have been blessed by the RiddleMaster\. Your attack and magic damage are temporarily increased by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "你已被御谜士祝福，攻击和魔法伤害暂时提升 $1。",
        Regex("""Places a shield effect on the target, absorbing (\d+%?) of the damage from all attacks\.?""", RegexOption.IGNORE_CASE) to
            "施加护盾效果，吸收所有攻击 $1 的伤害。",
        Regex("""The target has been hastened, increasing its action speed by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "目标已被加速，行动速度提升 $1。",
        Regex("""A veil of shadows surround the target, causing monsters to occasionally whiff, and boosting Evade by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "目标周围笼罩影纱，使怪物攻击偶尔落空，并提升闪避 $1。",
        Regex("""A veil of shadows surround the target, increasing its chance to evade attacks and spells by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "目标被影纱包围，攻击与法术闪避率提升 $1。",
        Regex("""This protective veil activates for powerful blows that damage more than (\d+%?) of your max HP, absorbing the remainder as spirit damage\.?""", RegexOption.IGNORE_CASE) to
            "灵力护盾：单次受到超过最大生命值 $1 的伤害时，超出部分转为灵力值承担。",
        Regex("""You are able to see the flow of life in all living beings, increasing your attack damage and crit multiplier by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "洞察万物生命源流，近战攻击伤害与暴击倍率提升 $1。",
        Regex("""You have reached a high level of attunement with the arcane forces, increasing your magic damage and crit multiplier by (\d+%?)\.?""", RegexOption.IGNORE_CASE) to
            "与奥术力量高度共鸣，魔法伤害与法术暴击倍率提升 $1。",
        Regex("""The target has been slowed by (\d+%?), making it attack less frequently\.?""", RegexOption.IGNORE_CASE) to
            "目标已被减速 $1，行动频率降低。",
        Regex("""Any attack that would normally kill the target leaves it alive with (\d+%?) HP\. The buff is removed when triggered\.?""", RegexOption.IGNORE_CASE) to
            "受到致命攻击时以 $1 生命值存活，触发后效果消失。",
        Regex("""You are channeling the mystic forces of the ever-after\. Your next spell is powered up by (\d+%?), and costs no MP\.?""", RegexOption.IGNORE_CASE) to
            "正在引导神秘力量：下一次施放的法术效果增强 $1 且免除蓝耗。",
    )

    private val effectDescriptionsZh: Map<String, String> = mapOf(
        "Channeling" to "你正引导神秘力量：下一次施放的法术效果增强 50% 且免除蓝耗（或仅消耗 1 点魔力）。",
        "Blessing of the RiddleMaster" to "你已被御谜士祝福，攻击和魔法伤害暂时提升 10%。",
        "Regeneration" to "生命恢复剂正在持续恢复你的生命值。",
        "Replenishment" to "魔力恢复剂正在持续恢复你的魔力值。",
        "Refreshment" to "灵力恢复剂正在持续恢复你的灵力值。",
        "Regen" to "神圣法术效果正在持续恢复你的生命值。",
        "Protection" to "施加护盾效果，吸收所有攻击 25% 的伤害。",
        "Hastened" to "行动速度大幅提升。",
        "Shadow Veil" to "周围笼罩影纱，使怪物攻击偶尔落空并提升回避率。",
        "Spirit Shield" to "灵力护盾：单次受到超过最大生命值阈值的高额伤害时，超出部分转为消耗灵力值承担。",
        "Spark of Life" to "受到致命攻击时保留少量生命存活，触发后效果消失并消耗灵力。",
        "Cloak of the Fallen" to "被生命火花救回后获得的强力护盾，短时间内物理与魔法减伤大幅提升（75%）。",
        "Heartseeker" to "强化近战物理攻击伤害与暴击倍率（25%）。",
        "Arcane Focus" to "强化魔法伤害与法术暴击倍率（25%）。",
        "Absorbing Ward" to "下次命中的魔法攻击将被 100% 吸收并部分转化为魔力值。",
        "Infused Flames" to "你被火焰的力量环绕（火焰法术/抗性强化）。",
        "Infused Frost" to "你周身充满冰霜的力量（冰冷法术/抗性强化）。",
        "Infused Lightning" to "你被雷电的力量围绕（闪电法术/抗性强化）。",
        "Infused Storm" to "你驾驭着暴风的力量（疾风法术/抗性强化）。",
        "Infused Divinity" to "你蒙上了神圣的力量（神圣法术/抗性强化）。",
        "Infused Darkness" to "你被黑暗的力量笼罩（黑暗法术/抗性强化）。",
        "Energized" to "你正在产生额外的斗气和灵力。",
        "Kicking Ass" to "攻击和魔法伤害提升 100%，必定命中且必定暴击。",
        "Sleeper Imprint" to "物理/魔法伤害、命中、暴击与回避/抵抗大幅提升。",
        "Imperiled" to "目标处于陷危状态：物理、魔法及元素减伤大幅降低。",
        "Weakened" to "目标已被虚弱：伤害降低且无法造成暴击。",
        "Slowed" to "目标已被减速：行动速度降低。",
        "Magically Snared" to "目标被魔磁网束缚：大幅削减回避与法术抵抗。",
        "Silenced" to "目标已被沉默：无法释放法术与特殊攻击。",
        "Asleep" to "目标陷入沉眠：无法行动、受击必中且承伤提高，受击会惊醒。",
        "Blinded" to "目标已致盲：大幅降低攻击与法术命中率。",
        "Confused" to "目标陷入混乱：有几率转而攻击友军。",
        "Spreading Poison" to "剧毒蔓延：持续受到毒素伤害并降低回避率。",
        "Immobilized" to "目标已被固定：无法闪避且魔抗降低。",
        "Searing Skin" to "皮肤焦灼：攻击力降低，冰冷抗性降低。",
        "Freezing Limbs" to "肢体冰封：行动迟缓，疾风抗性降低。",
        "Turbulent Air" to "空气湍流：命中率降低，闪电抗性降低。",
        "Deep Burns" to "深层灼伤：回避与抵抗降低，火焰抗性降低。",
        "Breached Defense" to "防御崩溃：承受更多伤害，黑暗抗性降低。",
        "Blunted Attack" to "攻击钝化：造成伤害降低，神圣抗性降低。",
        "Burning Soul" to "焚烧的灵魂：持续受到神圣灼烧伤害。",
        "Ripened Soul" to "鲜美的灵魂：持续受到黑暗腐化伤害。",
        "Vital Theft" to "生命吸窃：持续吸取目标生命值回复自身。",
        "Ether Theft" to "魔力吸窃：持续吸取目标魔力值回复自身。",
        "Spirit Theft" to "灵力吸窃：持续吸取目标灵力值回复自身。",
        "Bleeding Wound" to "流血伤口：持续受到物理流血伤害。",
        "Stunned" to "目标陷入眩晕：短时间内无法行动，且更易受到攻击。",
        "Penetrated Armor" to "破甲状态：目标护甲被击穿，承受的物理伤害提高。",
        "Drained" to "目标处于枯竭状态：持续被吸取魔力或属性。",
        "Frozen" to "目标被冰冻：行动受阻。",
        "Spirit Stance" to "灵动架势已开启：攻击、法术与防御全面强化，但每次行动会持续消耗灵力。",
        "Overwhelming Strikes" to "压制打击：提升命中、物理伤害并降低目标格挡与招架。",
        "Coalesced Mana" to "魔力合流：目标体内聚集了不稳定魔力，释放法术或受击时可能触发额外效果。",
        "Spike Shield" to "尖刺护盾：近战攻击目标时会受到反伤。",
        "Ether Tap" to "魔力回流：持续恢复魔力值。",
        "Infused Gaia" to "你被大地之力环绕（物理与抗性强化）。",
        "Fury of the Sisters" to "世界之树的毁灭激怒了它的守护者，增加了她们的命中。",
        "Lamentations of the Future" to "诗蔻蒂被击倒，消灭了“未来”，其他友军的攻击力被强化了。",
        "Screams of the Past" to "兀儿德被击倒，消灭了“过去”，其他友军的防御力被强化了。",
        "Wails of the Present" to "蓓儿丹娣被击倒，消灭了“现在”，其他友军的攻击速度被强化了。",
    )

    private val effectDescFragmentsZh: List<Pair<String, String>> = listOf(
        "You have been blessed by the RiddleMaster. Your attack and magic damage are temporarily increased by" to "你已被御谜士祝福，你的攻击和魔法伤害暂时提升",
        "Increases Action Speed by" to "行动速度提升",
        "Absorbs all damage taken by" to "吸收所有伤害的",
        "Increases evasion by" to "回避率提升",
    )

    private fun translate(raw: String, knownMonsterNames: Set<String> = emptySet()): String {
        if (raw.isBlank()) return raw
        var s = raw.trim()
        // 先用占位符保护已知怪物名，避免诸如 "Fire Fox" / "Health Potion" 被词典误译为 "火焰 Fox" / "生命药水"
        val protectedNames = mutableListOf<Pair<String, String>>()
        if (knownMonsterNames.isNotEmpty()) {
            val sortedNames = knownMonsterNames
                .asSequence()
                .filter { it.length >= 2 }
                .sortedByDescending { it.length }
            sortedNames.forEachIndexed { idx, mobName ->
                if (s.contains(mobName)) {
                    val token = "\uE000M${idx}\uE001"
                    val replaced = s.replace(mobName, token)
                    if (replaced != s) {
                        s = replaced
                        protectedNames += token to mobName
                    }
                }
            }
        }
        for ((re, rep) in regexRules) {
            s = re.replace(s, rep)
        }
        // 翻译方括号内的掉落物品 / 分解材料 / 装备名（如 [Monster Cuisine]、[Scrap Metal]、[Superior Dagger of Balance]）
        s = BRACKETED_LOOT_REGEX.replace(s) { m ->
            val inner = m.groupValues[1].trim()
            if (inner.isEmpty() || CREDITS_OR_EXP_BRACKET_REGEX.matches(inner)) {
                m.value
            } else {
                val itemZh = HvDictionary.item(inner, "zh")
                val translated = if (itemZh != inner) {
                    itemZh
                } else {
                    EquipmentNameTranslator.translate(inner) ?: inner
                }
                "[$translated]"
            }
        }
        for ((re, zh) in boundaryDictionary) {
            s = re.replace(s, zh)
        }
        for ((token, mobName) in protectedNames) {
            s = s.replace(token, mobName)
        }
        return s
    }

    private val BRACKETED_LOOT_REGEX = Regex("""\[([^\]\uE000\uE001]+)]""")
    private val CREDITS_OR_EXP_BRACKET_REGEX = Regex("""^[\d,]+\s*(?:Credits?|EXP)$""", RegexOption.IGNORE_CASE)
}
