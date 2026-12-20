package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleVitals
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.Spell
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 当前战斗的战局类型（遭遇战 / 竞技场 / 浴血擂台 / 压榨界 / 塔楼 / 道具界），供条件判断引擎按战局区分策略。
 */
@Serializable
enum class BattleType(
    val zhLabel: String,
    val enLabel: String,
) {
    RANDOM_ENCOUNTER("遭遇战", "Random Encounter"),
    ARENA("竞技场", "Arena"),
    RING_OF_BLOOD("浴血擂台", "Ring of Blood"),
    GRINDFEST("压榨界", "Grindfest"),
    TOWER("塔楼", "The Tower"),
    ITEM_WORLD("道具界", "Item World"),
    UNKNOWN("未知", "Unknown"),
    ;

    fun label(isZh: Boolean = true): String = if (isZh) zhLabel else enLabel

    companion object {
        val SELECTABLE: List<BattleType> = listOf(
            RANDOM_ENCOUNTER, ARENA, RING_OF_BLOOD, GRINDFEST, TOWER, ITEM_WORLD,
        )

        fun fromQuery(query: String): BattleType? {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return null
            return when (q) {
                "random_encounter", "random encounter", "encounter", "re", "遭遇战", "遭遇" -> RANDOM_ENCOUNTER
                "arena", "ar", "竞技场" -> ARENA
                "ring_of_blood", "ring of blood", "rob", "rb", "浴血擂台", "擂台" -> RING_OF_BLOOD
                "grindfest", "gf", "gr", "压榨界" -> GRINDFEST
                "tower", "the tower", "to", "塔楼", "爬塔" -> TOWER
                "item_world", "item world", "iw", "道具界" -> ITEM_WORLD
                else -> entries.firstOrNull {
                    it != UNKNOWN && (it.name.equals(q, true) || it.zhLabel == query.trim() || it.enLabel.equals(q, true))
                }
            }
        }

        private val towerFloorRegex = Regex("""\bfloor\s*#?\s*(\d+)\b""", RegexOption.IGNORE_CASE)

        /** 从战斗日志或战局标题提取塔楼当前层数（如 "Initializing The Tower (Floor 42, Round 1 / 25)" -> 42）。 */
        fun detectTowerFloorFromLogs(lines: Iterable<String>): Int? {
            for (raw in lines) {
                val m = towerFloorRegex.find(raw) ?: continue
                val n = m.groupValues[1].toIntOrNull()
                if (n != null && n > 0) return n
            }
            return null
        }

        fun detectFromLogs(lines: Iterable<String>): BattleType? {
            for (raw in lines) {
                val lower = raw.lowercase()
                if (!lower.contains("initializing")) continue
                when {
                    lower.contains("random encounter") -> return RANDOM_ENCOUNTER
                    lower.contains("arena") -> return ARENA
                    lower.contains("ring of blood") -> return RING_OF_BLOOD
                    lower.contains("grindfest") -> return GRINDFEST
                    lower.contains("tower") -> return TOWER
                    lower.contains("item world") -> return ITEM_WORLD
                }
            }
            return null
        }

        fun fromUrl(url: String?): BattleType? {
            val u = url?.lowercase().orEmpty()
            if (u.isBlank()) return null
            return when {
                u.contains("encounter=") -> RANDOM_ENCOUNTER
                u.contains("ss=ar") -> ARENA
                u.contains("ss=rb") -> RING_OF_BLOOD
                u.contains("ss=gr") -> GRINDFEST
                u.contains("ss=to") -> TOWER
                u.contains("ss=iw") -> ITEM_WORLD
                else -> null
            }
        }

        fun fromRoute(route: String?): BattleType? = when (route?.lowercase()) {
            "battle/arena" -> ARENA
            "battle/rob" -> RING_OF_BLOOD
            "battle/grindfest" -> GRINDFEST
            "battle/tower" -> TOWER
            "battle/itemworld" -> ITEM_WORLD
            else -> null
        }
    }
}

/**
 * 战斗条件判断引擎的统一信息接口（可扩展）。
 *
 * 涵盖了当前装备、玩家三围/Buff/火花、选中怪物状态/血量/精英、战场存活数、当前战局类型、可用技能与道具。
 */
data class BattleRuleContext(
    val equippedWeapon: EquippedWeaponSnapshot = EquippedWeaponSnapshot(),
    val equippedOffHand: EquippedWeaponSnapshot = EquippedWeaponSnapshot(),
    val playerVitals: BattleVitals = BattleVitals(),
    val playerEffects: List<BattleEffect> = emptyList(),
    val sparkTriggered: Boolean = false,
    val selectedEnemy: BattleEnemy? = null,
    val allEnemies: List<BattleEnemy> = emptyList(),
    val quickSkills: List<QuickSkill> = emptyList(),
    val spells: List<Spell> = emptyList(),
    val items: List<BattleItem> = emptyList(),
    val roundNumber: Int = 1,
    val totalRounds: Int? = null,
    val battleType: BattleType = BattleType.UNKNOWN,
    val towerFloor: Int? = null,
    val playerLevel: Int? = null,
    val difficulty: String? = null,
)

@Serializable
enum class ConditionLogic {
    /** 且（全部满足） */
    ALL,
    /** 或（任一满足） */
    ANY,
}

@Serializable
enum class CompareOp(val symbol: String) {
    LT("<"),
    LTE("<="),
    GT(">"),
    GTE(">="),
    EQ("="),
    ;

    fun evaluate(actual: Int, threshold: Int): Boolean = when (this) {
        LT -> actual < threshold
        LTE -> actual <= threshold
        GT -> actual > threshold
        GTE -> actual >= threshold
        EQ -> actual == threshold
    }
}

@Serializable
enum class VitalKind {
    HP,
    MP,
    SP,
    OVERCHARGE,
}

@Serializable
enum class GuiAlertSeverity {
    INFO,
    WARNING,
    CRITICAL,
}

/**
 * 条件条目（支持取反 `negated = true` 表示“否”）。
 */
@Serializable
sealed interface RuleCondition {
    val negated: Boolean

    /** 当前装备类型 是/否（如 STAFF / 法杖、ONE_HANDED / 单手、TWO_HANDED / 双手） */
    @Serializable
    @SerialName("weapon_category")
    data class WeaponCategoryIs(
        val category: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 当前装备前缀 是/否（支持中文如“疾风”或英文如“Tempestuous”） */
    @Serializable
    @SerialName("weapon_prefix")
    data class WeaponPrefixIs(
        val prefix: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 当前装备后缀 是/否（支持中文如“毁灭”或英文如“Destruction”） */
    @Serializable
    @SerialName("weapon_suffix")
    data class WeaponSuffixIs(
        val suffix: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 副手装备类型 是/否（如 SHIELD / 盾牌、ONE_HANDED / 单手武器（二天一流双持）、EMPTY / 空手/无） */
    @Serializable
    @SerialName("offhand_category")
    data class OffHandCategoryIs(
        val category: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 副手装备前缀 是/否（如“盾化”、“残暴”或英文前缀） */
    @Serializable
    @SerialName("offhand_prefix")
    data class OffHandPrefixIs(
        val prefix: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 副手装备后缀 是/否（如“屠戮”、“格挡”或英文后缀） */
    @Serializable
    @SerialName("offhand_suffix")
    data class OffHandSuffixIs(
        val suffix: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物 是/否 拥有指定状态（支持中文如“陷危”或英文如“Imperiled”/“Imperil”） */
    @Serializable
    @SerialName("target_effect")
    data class TargetHasEffect(
        val effectName: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物血量百分比比较 */
    @Serializable
    @SerialName("target_hp")
    data class TargetHpCompare(
        val op: CompareOp,
        val percent: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物是否精英/Boss */
    @Serializable
    @SerialName("target_elite")
    data class TargetIsElite(
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 自身 是/否 拥有指定状态（如“再生”、“加速”、“生命火花”） */
    @Serializable
    @SerialName("player_effect")
    data class PlayerHasEffect(
        val effectName: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 自身三围/斗气百分比比较（如 HP < 30%） */
    @Serializable
    @SerialName("player_vital")
    data class PlayerVitalCompare(
        val vital: VitalKind,
        val op: CompareOp,
        val percent: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 生命火花是否已触发 */
    @Serializable
    @SerialName("player_spark")
    data class PlayerSparkTriggered(
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 存活怪物数量比较 */
    @Serializable
    @SerialName("enemy_count")
    data class EnemyCountCompare(
        val op: CompareOp,
        val count: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 指定技能/法术当前是否可用且未在冷却（支持 T3/T2/T1 别名） */
    @Serializable
    @SerialName("skill_ready")
    data class SkillReady(
        val skillQuery: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 场上所有存活怪物 是/否 都拥有指定状态（例如：所有怪物 否 陷危 = 场上至少有一只怪还没挂陷危） */
    @Serializable
    @SerialName("all_enemies_effect")
    data class AllEnemiesHaveEffect(
        val effectName: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 自身指定效果的倒计时剩余回合数比较（如 生命饮剂 剩余 <= 3 回合；仅在该效果激活且有倒计时时判定） */
    @Serializable
    @SerialName("player_effect_duration")
    data class PlayerEffectDurationCompare(
        val effectName: String,
        val op: CompareOp,
        val turns: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物指定效果的倒计时剩余回合数比较（如 陷危 剩余 <= 3 回合） */
    @Serializable
    @SerialName("target_effect_duration")
    data class TargetEffectDurationCompare(
        val effectName: String,
        val op: CompareOp,
        val turns: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 自身灵动架势是否已开启（negated = true 表示未开启） */
    @Serializable
    @SerialName("player_spirit_active")
    data class PlayerSpiritActive(
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 当前战斗轮次比较（如 第 >= 10 轮） */
    @Serializable
    @SerialName("round_compare")
    data class RoundCompare(
        val op: CompareOp,
        val round: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物名称包含指定关键字（不区分大小写，如 Yggdrasil） */
    @Serializable
    @SerialName("target_name")
    data class TargetNameMatches(
        val nameQuery: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 当前战斗战局类型 是/否（如 遭遇战 / 竞技场 / 浴血擂台 / 压榨界 / 塔楼 / 道具界） */
    @Serializable
    @SerialName("battle_type")
    data class BattleTypeIs(
        val battleType: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 场上存活精英/Boss 怪物数量比较（对应 JPX `activeBosses`） */
    @Serializable
    @SerialName("elite_count")
    data class EliteCountCompare(
        val op: CompareOp,
        val count: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 塔楼当前层数比较（对应 JPX `floor`，仅在塔楼模式下有效） */
    @Serializable
    @SerialName("tower_floor")
    data class TowerFloorCompare(
        val op: CompareOp,
        val floor: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 角色当前等级比较（对应 JPX `pLevel`） */
    @Serializable
    @SerialName("player_level")
    data class PlayerLevelCompare(
        val op: CompareOp,
        val level: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 本轮已击杀怪物数量比较（对应 JPX `defeatedMonsters`） */
    @Serializable
    @SerialName("defeated_count")
    data class DefeatedCountCompare(
        val op: CompareOp,
        val count: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 选中怪物固定站位序号比较（1..10 对应 A..J，对应 JPX `tIndex`） */
    @Serializable
    @SerialName("target_slot")
    data class TargetSlotCompare(
        val op: CompareOp,
        val slot: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 剩余轮次比较（`totalRounds - roundNumber`，对应 JPX `roundLeft`） */
    @Serializable
    @SerialName("round_left")
    data class RoundLeftCompare(
        val op: CompareOp,
        val rounds: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 战斗总轮次比较（对应 JPX `roundTotal`） */
    @Serializable
    @SerialName("round_total")
    data class RoundTotalCompare(
        val op: CompareOp,
        val rounds: Int,
        override val negated: Boolean = false,
    ) : RuleCondition

    /** 当前游戏挑战难度 是/否（如 Normal / Hard / Nightmare / Hell / Nintendo / IWBTH / PFUDOR，对应 JPX `difficulty`） */
    @Serializable
    @SerialName("difficulty_is")
    data class DifficultyIs(
        val difficulty: String,
        override val negated: Boolean = false,
    ) : RuleCondition

    /**
     * 禁用标记块：只要某个节点的条件列表中包含该标记（无论且/或逻辑），
     * 该节点及其所有子积木均视为禁用状态（引擎直接跳过不执行，UI 固定红色并置灰节点）。
     */
    @Serializable
    @SerialName("disabled")
    data class Disabled(
        override val negated: Boolean = false,
    ) : RuleCondition
}

/**
 * 动作目标怪物选择器（可选）：为空时默认作用于当前点击/选中的怪物；
 * 指定后自动从场上存活怪物中锁定第一个满足条件的目标（例如：选择没有「陷危」的怪物）。
 */
@Serializable
sealed interface RuleTargetFilter {
    @Serializable
    @SerialName("effect")
    data class ByEffect(
        val effectName: String,
        val negated: Boolean = true,
    ) : RuleTargetFilter

    @Serializable
    @SerialName("lowest_hp")
    data object LowestHp : RuleTargetFilter

    @Serializable
    @SerialName("highest_hp")
    data object HighestHp : RuleTargetFilter

    @Serializable
    @SerialName("elite")
    data object Elite : RuleTargetFilter

    /**
     * 按存活怪物列表位置选择（1-based）：
     * - [reverse] = false（正序）：选第 [index] 只，超出存活数时自动顺延到最后一只；
     * - [reverse] = true（倒序）：选倒数第 [index] 只，超出存活数时自动顺延到第一只。
     */
    @Serializable
    @SerialName("position")
    data class ByPosition(
        val index: Int = 2,
        val reverse: Boolean = false,
    ) : RuleTargetFilter

    /**
     * 有序选怪优先级链（对应 JPX 多条 `target` 规则）：
     * 按顺序遍历每一级，返回第一只满足该级全部条件的存活怪；若全部未命中则回退当前选中怪或首只存活怪。
     */
    @Serializable
    @SerialName("priority_chain")
    data class PriorityChain(
        val tiers: List<TargetPriorityTier>,
    ) : RuleTargetFilter
}

@Serializable
enum class TargetSortMode {
    TOP_DOWN,
    BOTTOM_UP,
    HP_LOW_TO_HIGH,
    HP_HIGH_TO_LOW,
    HP_PCT_LOW_TO_HIGH,
    HP_PCT_HIGH_TO_LOW,
}

@Serializable
data class TargetPriorityTier(
    val nameQuery: String? = null,
    val requireElite: Boolean = false,
    val requiredEffects: List<String> = emptyList(),
    val ignoredEffects: List<String> = emptyList(),
    val reverse: Boolean = false,
    val sortMode: TargetSortMode = TargetSortMode.TOP_DOWN,
    val minSlot: Int? = null,
    val maxSlot: Int? = null,
)

/**
 * 规则触发后执行的动作（涵盖战斗释放与预留 GUI 交互接口）。
 */
@Serializable
sealed interface RuleAction {
    /** 释放单个技能/法术（支持中文名如“陷危”、英文名如“Imperil”或“T3/T2/T1”；可选 [targetFilter] 指定特定目标怪物） */
    @Serializable
    @SerialName("cast_skill")
    data class CastSkill(
        val skillQuery: String,
        val targetFilter: RuleTargetFilter? = null,
    ) : RuleAction

    /** 顺序使用多个技能或物品（如 `{T3, T2, T1}`）：自动选取第一个可用且未冷却的条目执行；可选 [targetFilter] 指定特定目标怪物 */
    @Serializable
    @SerialName("cast_sequence")
    data class CastSequence(
        val skillQueries: List<String>,
        val targetFilter: RuleTargetFilter? = null,
    ) : RuleAction

    /**
     * 使用指定战斗物品（支持中英文名，如“生命药水”/“Health Draught”）。
     * [slotKey] 可选（如 `ikey_1`、`ikey_s2`），本地记录用于检测槽位变动提醒；
     * 导出分享时自动剔除 [slotKey]，导入时仅凭 [itemQuery] 也能正常匹配执行。
     */
    @Serializable
    @SerialName("use_item")
    data class UseItem(
        val itemQuery: String,
        val slotKey: String? = null,
    ) : RuleAction

    /**
     * 同时连续使用多个战斗物品（如「生命饮剂、法力饮剂、灵力饮剂」）。
     * 当 [skipIfBuffActive] 为 true 时，若对应长效 Buff 已在玩家身上生效且剩余回合数 ≥ [refreshBelowTurns]（或为永久效果），则自动跳过；
     * 剩余回合数 < [refreshBelowTurns]（默认 < 3 回合）或未生效时允许使用/提前续杯。
     */
    @Serializable
    @SerialName("use_items_batch")
    data class UseItemsBatch(
        val itemQueries: List<String>,
        val skipIfBuffActive: Boolean = true,
        val refreshBelowTurns: Int = 3,
        val targetFilter: RuleTargetFilter? = null,
    ) : RuleAction

    /** 执行基础动作：attack / spirit / defend / focus（普通攻击可选 [targetFilter] 指定目标怪物） */
    @Serializable
    @SerialName("basic_action")
    data class BasicAction(
        val mode: String,
        val targetFilter: RuleTargetFilter? = null,
    ) : RuleAction

    /** 预留 GUI 接口：弹出提醒对话框（例如血量过低时弹窗警告并暂停自动操作） */
    @Serializable
    @SerialName("gui_alert")
    data class GuiAlert(
        val title: String,
        val message: String,
        val severity: GuiAlertSeverity = GuiAlertSeverity.WARNING,
    ) : RuleAction

    /** 预留 GUI 接口：轻量提示条 */
    @Serializable
    @SerialName("gui_toast")
    data class GuiToast(val message: String) : RuleAction

    /** 暂停当前长按连击模式（并可选给出提示，方便玩家手动补 Buff / 吃药 / 调整策略） */
    @Serializable
    @SerialName("pause_hold")
    data class PauseHoldAttack(val message: String = "") : RuleAction

    /** 立即停止所有正在运行的「循环判断（本轮）」与长按连击（不消耗回合）。 */
    @Serializable
    @SerialName("stop_all_loops")
    data class StopAllLoops(val message: String = "") : RuleAction

    /** 播放系统提示音（不消耗回合，仅本机提醒）。 */
    @Serializable
    @SerialName("play_sound")
    data class PlaySound(
        /** 提示音类型：[RuleAlertSound] 名称，见 [RuleAlertSound.entries]。 */
        val sound: String = RuleAlertSound.NOTIFICATION.name,
        /** 音量 0..100（按系统媒体音量的百分比缩放）。 */
        val volumePercent: Int = 80,
    ) : RuleAction

    /** 触发系统振动（不消耗回合，仅本机提醒）。 */
    @Serializable
    @SerialName("vibrate")
    data class Vibrate(
        /** 振动时长（毫秒）。 */
        val durationMs: Int = 300,
        /** 振动强度 1..255（Android amplitude），部分设备不支持时会被忽略。 */
        val amplitude: Int = 180,
    ) : RuleAction
}

/** 规则可用的提示音类型（用系统 ToneGenerator，无需打包音频资源）。 */
enum class RuleAlertSound(val labelZh: String) {
    NOTIFICATION("通知"),
    ALARM("警报"),
    CLICK("点击"),
    BEEP("蜂鸣"),
    ;

    companion object {
        fun fromName(raw: String?): RuleAlertSound =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOTIFICATION
    }
}

/** 规则触发方式：点击怪物自动评估 vs 战斗快捷按钮手动触发。 */
@Serializable
enum class RuleTriggerKind {
    /** 点击/长按怪物时按优先级自动判断触发（默认，兼容历史规则）。 */
    ENEMY_TAP,
    /** 在战斗页快捷宏栏生成自定义按钮，按设定手势触发整棵条件树。 */
    CUSTOM_BUTTON,
}

/** 自定义按钮防误触/触发手势。 */
@Serializable
enum class ButtonGestureMode {
    /** 点击 X 次触发（1 次为单击直接触发，>1 次需在 3 秒内连点确认）。 */
    TAP_COUNT,
    /** 长按 X 秒触发（按住蓄力满后触发，中途松手取消）。 */
    LONG_PRESS,
}

/**
 * 可嵌套的条件判断规则节点：
 * 当 [conditions] 按 [logic] 满足时，优先按顺序评估 [childRules]；
 * 若子规则均未命中可执行动作，则回退执行本节点自己的动作。
 *
 * 当 [triggerKind] 为 [RuleTriggerKind.CUSTOM_BUTTON] 时，该规则会在战斗快捷栏显示为独立按钮，
 * 按 [buttonGestureMode] 手势触发并依次执行命中的子规则与本节点动作。
 *
 * 动作执行支持「多条」：
 * - [actions] 是新的多动作列表，按数组顺序依次执行；
 * - [action] 是历史单动作字段，仅用于兼容旧存档（新数据写入 [actions]）。
 * 读取时统一通过 [effectiveActions] 取值，避免两套字段各写一份。
 */
@Serializable
data class BattleRule(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val logic: ConditionLogic = ConditionLogic.ALL,
    val conditions: List<RuleCondition> = emptyList(),
    val childRules: List<BattleRule> = emptyList(),
    val action: RuleAction? = null,
    val actions: List<RuleAction> = emptyList(),
    val triggerKind: RuleTriggerKind = RuleTriggerKind.ENEMY_TAP,
    val buttonLabel: String = "",
    /** 自定义快捷按钮背景色（十六进制如 "#00838F"，留空则使用默认主题色）。 */
    val buttonColorHex: String = "",
    val buttonGestureMode: ButtonGestureMode = ButtonGestureMode.TAP_COUNT,
    val buttonTapCount: Int = 1,
    val buttonHoldSeconds: Float = 1.5f,
    /** 自定义快捷按钮在 2D 网格中的固定行（0-based，null 表示自动填充空位）。 */
    val buttonGridRow: Int? = null,
    /** 自定义快捷按钮在 2D 网格中的固定列（0-based，null 表示自动填充空位）。 */
    val buttonGridCol: Int? = null,
    /** 自定义快捷按钮占用行数（默认 1，可拉伸如 2x3）。 */
    val buttonRowSpan: Int = 1,
    /** 自定义快捷按钮占用列数（默认 1，可拉伸如 2x3）。 */
    val buttonColSpan: Int = 1,
    /** 为 true 时成为「循环判断（本轮）」积木：每回合重判条件并重复执行，换轮或条件不满足时自动停止重置。 */
    val repeatInRound: Boolean = false,
) {
    /** 实际要执行的动作序列（自动兼容旧的单动作字段）。 */
    val effectiveActions: List<RuleAction>
        get() = if (actions.isNotEmpty()) actions else listOfNotNull(action)

    /** 战斗快捷按钮显示名称（留空则回退规则名称）。 */
    val effectiveButtonLabel: String
        get() = buttonLabel.trim().ifBlank { name.trim().ifBlank { "快捷按钮" } }

    /** 写入动作时同时维护旧字段，保证回退旧版本也能读到第一个动作。 */
    fun withActions(newActions: List<RuleAction>): BattleRule = copy(
        actions = newActions,
        action = newActions.firstOrNull(),
    )
}

/**
 * 规则引擎求值输出：清晰区分“战斗执行指令”和“GUI 提醒指令”。
 */
sealed interface BattleRuleDecision {
    data class CastQuickSkill(
        val ruleName: String,
        val skill: QuickSkill,
        val target: BattleEnemy?,
    ) : BattleRuleDecision

    data class CastSpellBook(
        val ruleName: String,
        val spell: Spell,
        val target: BattleEnemy?,
    ) : BattleRuleDecision

    data class UseBattleItem(
        val ruleName: String,
        val item: BattleItem,
        val warning: String? = null,
    ) : BattleRuleDecision

    data class RunBasicAction(
        val ruleName: String,
        val mode: String,
        val target: BattleEnemy?,
    ) : BattleRuleDecision

    data class ShowGuiAlert(
        val ruleName: String,
        val title: String,
        val message: String,
        val severity: GuiAlertSeverity,
    ) : BattleRuleDecision

    data class ShowGuiToast(
        val ruleName: String,
        val message: String,
    ) : BattleRuleDecision

    data class PauseHoldAttack(
        val ruleName: String,
        val message: String,
    ) : BattleRuleDecision

    /** 立即停止所有正在运行的本轮循环与长按连击。 */
    data class StopAllLoops(
        val ruleName: String,
        val message: String,
    ) : BattleRuleDecision

    /** 播放提示音（本机提醒，不占回合）。 */
    data class PlaySound(
        val ruleName: String,
        val sound: RuleAlertSound,
        val volumePercent: Int,
    ) : BattleRuleDecision

    /** 触发振动（本机提醒，不占回合）。 */
    data class Vibrate(
        val ruleName: String,
        val durationMs: Int,
        val amplitude: Int,
    ) : BattleRuleDecision
}

/** 2D 网格布局中已定位的快捷按钮（0-based 行列 + 跨行/跨列数）。 */
data class PlacedShortcutButton(
    val rule: BattleRule,
    val row: Int,
    val col: Int,
    val rowSpan: Int,
    val colSpan: Int,
)

/** 快捷按钮 2D 自由网格排版引擎（预览编辑器与战斗页实时渲染共用）。 */
object ShortcutGridLayout {

    data class LayoutResult(
        val columns: Int,
        val rows: Int,
        val placements: List<PlacedShortcutButton>,
    )

    fun resolve(
        rules: List<BattleRule>,
        columnsSetting: Int,
        rowsSetting: Int,
    ): LayoutResult {
        val cols = if (columnsSetting <= 0) {
            rules.size.coerceIn(1, 4)
        } else {
            columnsSetting.coerceIn(1, 5)
        }
        val fixedRows = rowsSetting.takeIf { it > 0 }?.coerceIn(1, 6)
        val occupied = HashSet<Pair<Int, Int>>()
        val placed = mutableListOf<PlacedShortcutButton>()
        val deferred = mutableListOf<BattleRule>()

        fun isAreaFree(r: Int, c: Int, rSpan: Int, cSpan: Int): Boolean {
            if (r < 0 || c < 0 || c + cSpan > cols) return false
            if (fixedRows != null && r + rSpan > fixedRows) return false
            for (dr in 0 until rSpan) {
                for (dc in 0 until cSpan) {
                    if ((r + dr) to (c + dc) in occupied) return false
                }
            }
            return true
        }

        fun markArea(r: Int, c: Int, rSpan: Int, cSpan: Int) {
            for (dr in 0 until rSpan) {
                for (dc in 0 until cSpan) {
                    occupied += (r + dr) to (c + dc)
                }
            }
        }

        for (rule in rules) {
            val gr = rule.buttonGridRow
            val gc = rule.buttonGridCol
            if (gr == null || gc == null) {
                deferred += rule
                continue
            }
            val cSpan = rule.buttonColSpan.coerceIn(1, cols)
            val rSpan = rule.buttonRowSpan.coerceIn(1, fixedRows ?: 6)
            val clampedC = gc.coerceIn(0, (cols - cSpan).coerceAtLeast(0))
            val clampedR = if (fixedRows != null) {
                gr.coerceIn(0, (fixedRows - rSpan).coerceAtLeast(0))
            } else {
                gr.coerceAtLeast(0)
            }
            if (isAreaFree(clampedR, clampedC, rSpan, cSpan)) {
                markArea(clampedR, clampedC, rSpan, cSpan)
                placed += PlacedShortcutButton(rule, clampedR, clampedC, rSpan, cSpan)
            } else {
                deferred += rule
            }
        }

        for (rule in deferred) {
            val cSpan = rule.buttonColSpan.coerceIn(1, cols)
            val rSpan = rule.buttonRowSpan.coerceIn(1, fixedRows ?: 6)
            var found = false
            val maxSearchRows = fixedRows ?: 32
            outer@ for (r in 0 until maxSearchRows) {
                if (fixedRows != null && r + rSpan > fixedRows) break
                for (c in 0..(cols - cSpan)) {
                    if (isAreaFree(r, c, rSpan, cSpan)) {
                        markArea(r, c, rSpan, cSpan)
                        placed += PlacedShortcutButton(rule, r, c, rSpan, cSpan)
                        found = true
                        break@outer
                    }
                }
            }
            if (!found) {
                val fallbackRow = (placed.maxOfOrNull { it.row + it.rowSpan } ?: 0)
                if (fixedRows == null || fallbackRow < fixedRows) {
                    markArea(fallbackRow, 0, 1, 1)
                    placed += PlacedShortcutButton(rule, fallbackRow, 0, 1, 1)
                }
            }
        }

        val usedRows = placed.maxOfOrNull { it.row + it.rowSpan } ?: 1
        val finalRows = maxOf(fixedRows ?: 1, usedRows)
        return LayoutResult(columns = cols, rows = finalRows, placements = placed)
    }

    fun canPlace(
        placements: List<PlacedShortcutButton>,
        ignoreRuleId: String,
        targetRow: Int,
        targetCol: Int,
        rowSpan: Int,
        colSpan: Int,
        columns: Int,
        maxRows: Int,
    ): Boolean {
        if (targetRow < 0 || targetCol < 0 || rowSpan < 1 || colSpan < 1) return false
        if (targetCol + colSpan > columns || targetRow + rowSpan > maxRows) return false
        val rEnd = targetRow + rowSpan
        val cEnd = targetCol + colSpan
        for (p in placements) {
            if (p.rule.id == ignoreRuleId) continue
            val overlapR = targetRow < (p.row + p.rowSpan) && rEnd > p.row
            val overlapC = targetCol < (p.col + p.colSpan) && cEnd > p.col
            if (overlapR && overlapC) return false
        }
        return true
    }

    /**
     * 移动或调整 [targetRuleId] 的大小到 ([newRow], [newCol], [newRowSpan]×[newColSpan])，
     * 并自动将重叠的周围按钮互换或挤压到最近的空闲网格位置；返回需要批量保存的变更规则列表。
     */
    fun placeWithAutoPush(
        placements: List<PlacedShortcutButton>,
        targetRuleId: String,
        newRow: Int,
        newCol: Int,
        newRowSpan: Int,
        newColSpan: Int,
        columns: Int,
        maxRows: Int,
        allowExpandRows: Boolean,
    ): List<BattleRule> {
        val target = placements.firstOrNull { it.rule.id == targetRuleId } ?: return emptyList()
        val effectiveMaxRows = if (allowExpandRows) maxOf(maxRows, newRow + newRowSpan, 12) else maxRows.coerceAtLeast(1)
        val cSpan = newColSpan.coerceIn(1, columns.coerceAtLeast(1))
        val rSpan = newRowSpan.coerceIn(1, effectiveMaxRows)
        val tCol = newCol.coerceIn(0, (columns - cSpan).coerceAtLeast(0))
        val tRow = newRow.coerceIn(0, (effectiveMaxRows - rSpan).coerceAtLeast(0))

        val occupied = HashSet<Pair<Int, Int>>()
        fun isFree(r: Int, c: Int, rs: Int, cs: Int): Boolean {
            if (r < 0 || c < 0 || c + cs > columns || r + rs > effectiveMaxRows) return false
            for (dr in 0 until rs) {
                for (dc in 0 until cs) {
                    if ((r + dr) to (c + dc) in occupied) return false
                }
            }
            return true
        }
        fun mark(r: Int, c: Int, rs: Int, cs: Int) {
            for (dr in 0 until rs) {
                for (dc in 0 until cs) {
                    occupied += (r + dr) to (c + dc)
                }
            }
        }

        // 1. 先固定目标按钮
        mark(tRow, tCol, rSpan, cSpan)
        val resultMap = linkedMapOf<String, BattleRule>()
        resultMap[target.rule.id] = target.rule.copy(
            buttonGridRow = tRow,
            buttonGridCol = tCol,
            buttonRowSpan = rSpan,
            buttonColSpan = cSpan,
        )

        // 2. 保留未重叠的其他按钮原位，收集被挤压的重叠按钮
        val displaced = mutableListOf<PlacedShortcutButton>()
        for (p in placements) {
            if (p.rule.id == targetRuleId) continue
            val overlapR = tRow < (p.row + p.rowSpan) && (tRow + rSpan) > p.row
            val overlapC = tCol < (p.col + p.colSpan) && (tCol + cSpan) > p.col
            if (!overlapR || !overlapC) {
                if (isFree(p.row, p.col, p.rowSpan, p.colSpan)) {
                    mark(p.row, p.col, p.rowSpan, p.colSpan)
                    resultMap[p.rule.id] = p.rule.copy(
                        buttonGridRow = p.row,
                        buttonGridCol = p.col,
                        buttonRowSpan = p.rowSpan,
                        buttonColSpan = p.colSpan,
                    )
                    continue
                }
            }
            displaced += p
        }

        // 3. 被挤压的按钮：优先尝试互换到目标按钮原位置，否则按曼哈顿距离找最近空位（放不下时再缩到 1x1）
        for (p in displaced) {
            var placedRow = -1
            var placedCol = -1
            var placedRs = p.rowSpan.coerceIn(1, effectiveMaxRows)
            var placedCs = p.colSpan.coerceIn(1, columns)

            if (isFree(target.row, target.col, placedRs, placedCs)) {
                placedRow = target.row
                placedCol = target.col
            } else {
                fun findNearest(rs: Int, cs: Int): Pair<Int, Int>? {
                    val candidates = mutableListOf<Pair<Int, Int>>()
                    for (r in 0..(effectiveMaxRows - rs)) {
                        for (c in 0..(columns - cs)) {
                            if (isFree(r, c, rs, cs)) candidates += r to c
                        }
                    }
                    return candidates.minByOrNull { (r, c) ->
                        kotlin.math.abs(r - p.row) + kotlin.math.abs(c - p.col)
                    }
                }
                val nearest = findNearest(placedRs, placedCs)
                if (nearest != null) {
                    placedRow = nearest.first
                    placedCol = nearest.second
                } else {
                    val nearest1x1 = findNearest(1, 1)
                    if (nearest1x1 != null) {
                        placedRow = nearest1x1.first
                        placedCol = nearest1x1.second
                        placedRs = 1
                        placedCs = 1
                    }
                }
            }

            if (placedRow >= 0 && placedCol >= 0) {
                mark(placedRow, placedCol, placedRs, placedCs)
                resultMap[p.rule.id] = p.rule.copy(
                    buttonGridRow = placedRow,
                    buttonGridCol = placedCol,
                    buttonRowSpan = placedRs,
                    buttonColSpan = placedCs,
                )
            }
        }
        return resultMap.values.toList()
    }
}
