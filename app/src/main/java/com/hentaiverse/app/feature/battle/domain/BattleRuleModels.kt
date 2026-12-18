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
    val battleType: BattleType = BattleType.UNKNOWN,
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
}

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

    /** 执行基础动作：attack / spirit / defend / focus */
    @Serializable
    @SerialName("basic_action")
    data class BasicAction(val mode: String) : RuleAction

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

/**
 * 可嵌套的条件判断规则节点：
 * 当 [conditions] 按 [logic] 满足时，优先按顺序评估 [childRules]；
 * 若子规则均未命中可执行动作，则回退执行本节点自己的动作。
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
) {
    /** 实际要执行的动作序列（自动兼容旧的单动作字段）。 */
    val effectiveActions: List<RuleAction>
        get() = if (actions.isNotEmpty()) actions else listOfNotNull(action)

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
