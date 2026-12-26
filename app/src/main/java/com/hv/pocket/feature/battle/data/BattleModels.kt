package com.hv.pocket.feature.battle.data

/**
 * 战斗页面数据模型。来源 https://hentaiverse.org/（进入遭遇战后即战斗界面）。
 *
 * 页面结构（已通过浏览器实测确认）：
 *  - #pane_vitals  玩家 HP/MP/SP（#vrhd/#vrm/#vrs）
 *  - #pane_action  6 个基础动作（attack/skill/items/spirit/defend/focus）
 *  - #pane_quickbar / #quickbar  快捷技能槽（.btqs）
 *  - #pane_skill / #pane_magic  Skillbook（技能 / 法术）
 *  - #pane_log / #textlog  战斗日志
 *  - #mkey_N  敌人（commit_target(N)）
 */

/** 玩家三围（生命/魔力/精力）与斗气/灵动架势状态。 */
data class BattleVitals(
    val hp: String = "",
    val mp: String = "",
    val sp: String = "",
    val hpPercent: Int = 100,
    val mpPercent: Int = 100,
    val spPercent: Int = 100,
    val overchargePercent: Int = 0,
    val overchargeOrbs: Float = 0f,
    val spiritStanceActive: Boolean = false,
    /** 当前等级经验进度（0f..1f，来自战斗页底部 #expbar），未知时为 null。 */
    val expPercent: Float? = null,
)

/** 基础战斗动作（attack/skill/items/spirit/defend/focus）。 */
data class BattleAction(
    val key: String,       // attack / skill / items / spirit / defend / focus
    val iconUrl: String,   // /y/battle/xxx_n.png
)

/**
 * 快捷技能（血条下方，自定义快捷触发）。
 *
 * @param skillId 技能 ID；不可点击的槽位若网页未提供 ID 则为 0
 * @param name    技能英文名（来自 onmouseover set_infopane_spell 首参）
 * @param iconUrl 官方技能图标（/y/a/xxx.png）
 * @param hotkey  快捷键字母（来自 /y/ab/X.png 的 X，可空）
 * @param isFriendly true=对己方释放（set_friendly_skill），false=对敌方（set_hostile_skill）
 * @param isAvailable 当前网页是否允许点击此槽位
 * @param cooldownTurns 剩余冷却回合；无冷却或证据不足时为 null
 */
data class QuickSkill(
    val skillId: Int,
    val name: String,
    val iconUrl: String,
    val hotkey: String = "",
    val isFriendly: Boolean = false,
    val isAvailable: Boolean = true,
    val cooldownTurns: Int? = null,
    val maxCooldownTurns: Int? = null,
    val actionMode: String = "magic",
    /** 在网页 `#quickbar` 中的原始槽位索引（0..15），用于关闭「快捷栏自动缩进」时保留空位。 */
    val slotIndex: Int = -1,
)

/**
 * 战斗物品（须在战斗前装备才能使用）。
 *
 * @param ikey   物品槽位 key（ikey_1 .. ikey_12 为消耗品，ikey_sN 为卷轴）
 * @param name   物品名
 * @param skillId 对应技能 ID（set_friendly_skill('N')）
 * @param isScroll 是否卷轴
 */
data class BattleItem(
    val ikey: String,
    val name: String,
    val skillId: Int,
    val isScroll: Boolean = false,
    val isInfusion: Boolean = false,
    val isAvailable: Boolean = true,
    val cooldownTurns: Int? = null,
) {
    /** 是否为战斗中随机拾取的宝石/特殊消耗品槽位（#ikey_p，不进入背包，立即可用）。 */
    val isBattleGem: Boolean
        get() = ikey.equals("ikey_p", ignoreCase = true) || skillId == 999
}

/** 角色或敌人身上的状态效果（buff / debuff）。 */
data class BattleEffect(
    val name: String,
    val iconUrl: String = "",   // 官方图标 /y/e/xxx.png
    val durationTurns: Int? = null,
    val stacks: Int? = null,
    val isAutocast: Boolean = false,
    val description: String = "",
) {
    /** 是否为引导（Channeling）减魔耗/强化施法 Buff。 */
    val isChanneling: Boolean
        get() = name.equals("Channeling", ignoreCase = true) ||
            iconUrl.contains("channeling", ignoreCase = true)

    /** 是否为药水/魔药/恢复剂类效果（与技能法术 Buff 分行显示）。 */
    val isPotionEffect: Boolean
        get() {
            val n = name.trim().lowercase()
            val u = iconUrl.trim().lowercase()
            return n == "regeneration" ||
                n == "replenishment" ||
                n == "refreshment" ||
                n.contains("infusion") ||
                n.contains("draught") ||
                n.contains("potion") ||
                n.contains("elixir") ||
                n.contains("restorative") ||
                u.contains("healthpot") ||
                u.contains("manapot") ||
                u.contains("spiritpot") ||
                u.contains("infusion") ||
                u.contains("draught") ||
                u.contains("elixir")
        }
}

/** 敌人。 */
data class BattleEnemy(
    val name: String,
    val hp: String,
    val targetIndex: Int,       // commit_target(N)，N=1..6 对应 A..F
    val effects: List<BattleEffect> = emptyList(),
    val hpPercent: Int = 100,   // 血条百分比（nbargreen width / 120）
    val hpBarPx: Float = 120f,  // 绿条精确像素宽（0..120px，供估算当前血量使用）
    val mpPercent: Int = 0,     // 蓝条百分比（nbarblue）
    val spPercent: Int = 0,     // 红条百分比（nbarred）
    val isElite: Boolean = false,
    val eliteColorHex: String? = null,
    val monsterId: Int? = null,
    val maxHp: Int? = null,
) {
    /** 参照 MB 算法：用绿条宽度比例 × 开局日志中的最大血量估算当前血量（精度约 1/120）。 */
    val estimatedHp: Int?
        get() = maxHp?.takeIf { it > 0 }?.let { max ->
            kotlin.math.round((hpBarPx / 120f) * max).toInt().coerceIn(1, max)
        }
}

/** 战斗日志保留网页原文，用于统计和按当前语言显示。 */
data class BattleLogEntry(val raw: String)

/** Skillbook 里的一个法术（含图标）。 */
data class Spell(
    val skillId: Int,
    val name: String,
    val iconUrl: String = "",       // 官方图标 /y/a/xxx.png（相对路径）
    val school: MagicSchool = MagicSchool.OTHER,
    val isAvailable: Boolean = true,
    val isFriendly: Boolean = false,
    val actionMode: String = "magic",
)

/** 小马验证（Riddlemaster）单个多选选项。 */
data class BattleRiddleOption(
    val value: String,
    val label: String,
    val ponyNameEn: String,
    val fieldName: String = "riddleanswer[]",
)

/** 小马验证（Riddlemaster）页面数据。 */
data class BattleRiddleData(
    val imageUrl: String = "",
    val formAction: String = "https://hentaiverse.org/",
    val answerFieldName: String = "riddleanswer[]",
    val hiddenInputs: Map<String, String> = emptyMap(),
    val submitName: String? = null,
    val submitValue: String? = null,
    val remainingSeconds: Int? = null,
    val options: List<BattleRiddleOption> = emptyList(),
    val isDebugDemo: Boolean = false,
)

/** 完整战斗页面解析结果。 */
data class BattlePage(
    val isInBattle: Boolean,
    /** 本场战斗是否发生在异世界（赛季服），用于界面配色区分两个世界。 */
    val isIsekaiWorld: Boolean = false,
    val battleToken: String = "",   // 战斗会话 token（用于提交动作请求）
    val vitals: BattleVitals = BattleVitals(),
    val playerEffects: List<BattleEffect> = emptyList(),
    val sparkTriggered: Boolean = false,
    val actions: List<BattleAction> = emptyList(),
    val quickSkills: List<QuickSkill> = emptyList(),
    val items: List<BattleItem> = emptyList(),
    val enemies: List<BattleEnemy> = emptyList(),
    /** 本轮血条缩放基准最大血量（优先取非 Boss 怪物的最大 MaxHP，全为精英时回退取全体最大 MaxHP）。 */
    val monsterRefMaxHp: Int? = null,
    val spells: List<Spell> = emptyList(),   // Skillbook 法术列表（含图标）
    val log: List<BattleLogEntry> = emptyList(),
    val riddle: BattleRiddleData? = null,
)

/** 把相对图标路径（/y/a/xxx.png）拼成完整 URL。 */
fun fullIconUrl(rel: String): String =
    if (rel.startsWith("http")) rel else "https://hentaiverse.org$rel"

/**
 * 技能 ID → 英文名映射（用于 Skillbook 与快捷技能 fallback）。
 * 来源：战斗页 #pane_magic / #pane_skill 的 btsd 元素（id=技能ID，text=技能名）。
 */
val SKILL_NAMES: Map<Int, String> = mapOf(
    // 特殊
    1001 to "Flee",
    1011 to "Scan",
    1101 to "FUS RO DAH",
    1111 to "Orbital Friendship Cannon",
    // 火
    111 to "Fiery Blast", 112 to "Inferno", 113 to "Flames of Loki",
    // 冰
    121 to "Freeze", 122 to "Blizzard", 123 to "Fimbulvetr",
    // 电
    131 to "Shockblast", 132 to "Chained Lightning", 133 to "Wrath of Thor",
    // 风
    141 to "Gale", 142 to "Downburst", 143 to "Storms of Njord",
    // 神圣
    151 to "Smite", 152 to "Banishment", 153 to "Paradise Lost",
    // 黑暗
    161 to "Corruption", 162 to "Disintegrate", 163 to "Ragnarok",
    // 减益/诅咒
    211 to "Drain", 212 to "Weaken", 213 to "Imperil",
    221 to "Slow", 222 to "Sleep", 223 to "Confuse",
    231 to "Blind", 232 to "Silence", 233 to "Immobilize",
    // 治疗
    312 to "Regen", 313 to "Full-Cure",
    // 辅助/增益
    411 to "Protection", 412 to "Haste", 413 to "Shadow Veil",
    421 to "Absorb", 422 to "Spark of Life", 423 to "Spirit Shield",
    431 to "Heartseeker", 432 to "Arcane Focus",
)

/** 魔法分类（用于 Skillbook 分组展示）。 */
enum class MagicSchool { DAMAGE, DEBUFF, CURATIVE, SUPPORT, OTHER }

/** 技能 ID → 魔法分类。 */
val SKILL_SCHOOL: Map<Int, MagicSchool> = mapOf(
    111 to MagicSchool.DAMAGE, 112 to MagicSchool.DAMAGE, 113 to MagicSchool.DAMAGE,
    121 to MagicSchool.DAMAGE, 122 to MagicSchool.DAMAGE, 123 to MagicSchool.DAMAGE,
    131 to MagicSchool.DAMAGE, 132 to MagicSchool.DAMAGE, 133 to MagicSchool.DAMAGE,
    141 to MagicSchool.DAMAGE, 142 to MagicSchool.DAMAGE, 143 to MagicSchool.DAMAGE,
    151 to MagicSchool.DAMAGE, 152 to MagicSchool.DAMAGE, 153 to MagicSchool.DAMAGE,
    161 to MagicSchool.DAMAGE, 162 to MagicSchool.DAMAGE, 163 to MagicSchool.DAMAGE,
    1101 to MagicSchool.DAMAGE, 1111 to MagicSchool.DAMAGE,
    211 to MagicSchool.DEBUFF, 212 to MagicSchool.DEBUFF, 213 to MagicSchool.DEBUFF,
    221 to MagicSchool.DEBUFF, 222 to MagicSchool.DEBUFF, 223 to MagicSchool.DEBUFF,
    231 to MagicSchool.DEBUFF, 232 to MagicSchool.DEBUFF, 233 to MagicSchool.DEBUFF,
    312 to MagicSchool.CURATIVE, 313 to MagicSchool.CURATIVE,
    411 to MagicSchool.SUPPORT, 412 to MagicSchool.SUPPORT, 413 to MagicSchool.SUPPORT,
    421 to MagicSchool.SUPPORT, 422 to MagicSchool.SUPPORT, 423 to MagicSchool.SUPPORT,
    431 to MagicSchool.SUPPORT, 432 to MagicSchool.SUPPORT,
)
