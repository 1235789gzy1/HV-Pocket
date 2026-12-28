package com.hv.pocket.feature.battle.domain

import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.feature.battle.data.BattleEffect
import com.hv.pocket.feature.battle.data.BattleEnemy
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
import com.hv.pocket.feature.battle.data.QuickSkill
import com.hv.pocket.feature.battle.data.Spell
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot
import com.hv.pocket.feature.character.data.WeaponCategory

/**
 * 战斗条件判断引擎（纯逻辑、无 Android 依赖，便于单元测试与后续扩展）。
 */
object BattleRuleEngine {

    /**
     * 各系元素法杖前缀 -> (T1, T2, T3) 对应法术英文名映射。
     */
    private val ELEMENT_SPELLS: Map<String, Triple<String, String, String>> = mapOf(
        "fire" to Triple("Fiery Blast", "Inferno", "Flames of Loki"),
        "cold" to Triple("Freeze", "Blizzard", "Fimbulvetr"),
        "elec" to Triple("Shockblast", "Chained Lightning", "Wrath of Thor"),
        "wind" to Triple("Gale", "Downburst", "Storms of Njord"),
        "holy" to Triple("Smite", "Banishment", "Paradise Lost"),
        "dark" to Triple("Corruption", "Disintegrate", "Ragnarok"),
    )

    private val PREFIX_TO_ELEMENT: Map<String, String> = mapOf(
        "fiery" to "fire", "烈焰" to "fire", "灼热" to "fire", "火" to "fire",
        "arctic" to "cold", "寒冰" to "cold", "极寒" to "cold", "冰" to "cold",
        "shocking" to "elec", "雷鸣" to "elec", "闪电" to "elec", "电" to "elec", "雷" to "elec",
        "tempestuous" to "wind", "疾风" to "wind", "风" to "wind",
        "hallowed" to "holy", "神圣" to "holy", "圣" to "holy",
        "demonic" to "dark", "恶魔" to "dark", "暗" to "dark",
    )

    /** 具体武器/盾牌种类别名表（中文/英文 → 英文词边界正则），用于精确区分如「斧」与「战斧」、「小圆盾」与「力场盾」。 */
    private val WEAPON_SUBTYPE_PATTERNS: Map<String, List<String>> = mapOf(
        "axe" to listOf("axe", "斧", "单手斧"),
        "club" to listOf("club", "棍", "棍棒"),
        "rapier" to listOf("rapier", "西洋剑"),
        "shortsword" to listOf("shortsword", "短剑"),
        "wakizashi" to listOf("wakizashi", "胁差", "肋差"),
        "dagger" to listOf("dagger", "dirk", "匕首"),
        "longsword" to listOf("longsword", "长剑"),
        "katana" to listOf("katana", "太刀"),
        "estoc" to listOf("estoc", "刺剑", "破甲剑"),
        "mace" to listOf("mace", "战锤", "重锤"),
        "scythe" to listOf("scythe", "镰刀", "巨镰"),
        "battleaxe" to listOf("battleaxe", "战斧"),
        "halberd" to listOf("halberd", "长戟"),
        "buckler" to listOf("buckler", "小圆盾", "圆盾"),
        "kite shield" to listOf("kite shield", "kite", "鸢盾"),
        "force shield" to listOf("force shield", "力场盾"),
    )

    private fun matchesWeaponCategoryOrType(snapshot: EquippedWeaponSnapshot, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        // 1. 先匹配大类别（法杖 / 单手武器 / 双手武器 / 盾牌 / 空手/无）
        WeaponCategory.fromQuery(q)?.let { expected ->
            return snapshot.category == expected
        }
        if (snapshot.rawName.isBlank()) return false
        // 2. 精确匹配具体武器/盾牌种类（使用英文词边界，避免 "axe" 误命中 "battleaxe"）
        val lowerQ = q.lowercase()
        val canonicalEn = WEAPON_SUBTYPE_PATTERNS.entries.firstOrNull { (key, aliases) ->
            lowerQ == key || lowerQ in aliases
        }?.key
        if (canonicalEn != null) {
            return Regex("""\b${Regex.escape(canonicalEn)}\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(snapshot.rawName)
        }
        // 3. 自定义字符回退子串匹配
        return snapshot.rawName.contains(q, ignoreCase = true)
    }

    /** 常见施法名与状态名的同义词归并（如 Imperil <-> Imperiled / 陷危）。 */
    private val EFFECT_ALIASES: Map<String, Set<String>> = mapOf(
        "imperil" to setOf("imperil", "imperiled", "陷危"),
        "weaken" to setOf("weaken", "weakened", "虚弱"),
        "slow" to setOf("slow", "slowed", "缓慢"),
        "sleep" to setOf("sleep", "asleep", "睡眠", "沉睡"),
        "silence" to setOf("silence", "silenced", "沉默"),
        "blind" to setOf("blind", "blinded", "致盲"),
        "snare" to setOf("magically snared", "snared", "法术束缚"),
        "spark" to setOf("spark of life", "生命火花"),
        "regen" to setOf("regen", "再生", "细胞活化"),
        "regeneration" to setOf("regeneration", "生命恢复", "生命饮剂", "生命再生"),
        "replenishment" to setOf("replenishment", "魔力恢复", "魔力饮剂", "法力饮剂", "魔力回复", "法力回复"),
        "refreshment" to setOf("refreshment", "灵力恢复", "灵力饮剂", "灵力回复"),
        "haste" to setOf("haste", "hastened", "加速"),
        "shadow veil" to setOf("shadow veil", "影纱"),
        "heartseeker" to setOf("heartseeker", "觅心", "觅心者", "寻心"),
        "arcane focus" to setOf("arcane focus", "奥术集中"),
        "channeling" to setOf("channeling", "引导"),
        "protection" to setOf("protection", "保护", "守护"),
        "spirit shield" to setOf("spirit shield", "灵力护盾", "灵力盾"),
        "absorbing ward" to setOf("absorbing ward", "absorb", "吸收结界", "吸收"),
        "kicking ass" to setOf("kicking ass", "bubble-gum", "海扁", "泡泡糖", "海扁（泡泡糖）"),
        "infused flames" to setOf("infused flames", "infusion of flames", "火焰注入"),
        "infused frost" to setOf("infused frost", "infusion of frost", "冰霜缠绕"),
        "infused lightning" to setOf("infused lightning", "infusion of lightning", "雷电缠身"),
        "infused storm" to setOf("infused storm", "infused storms", "infusion of storms", "暴风环绕"),
        "infused divinity" to setOf("infused divinity", "infusion of divinity", "神圣附体"),
        "infused darkness" to setOf("infused darkness", "infusion of darkness", "黑暗笼罩"),
        "infused gaia" to setOf("infused gaia", "infusion of gaia", "大地附体"),
        // 装备触发效果：中英两种常见译名都要能命中规则条件
        "ether tap" to setOf("ether tap", "ethertap", "魔力回流", "以太汲取"),
        "bleeding wound" to setOf("bleeding wound", "bleeding", "流血", "流血伤口"),
        "stunned" to setOf("stunned", "stun", "眩晕", "晕眩", "昏迷"),
        "penetrated armor" to setOf("penetrated armor", "破甲"),
        "drained" to setOf("drained", "drain", "枯竭"),
        "coalesced mana" to setOf("coalesced mana", "魔力合流", "凝聚魔力"),
        "spreading poison" to setOf("spreading poison", "poison", "蔓延毒液", "中毒", "毒液"),
        "vital theft" to setOf("vital theft", "生命吸取", "生命窃取"),
        "ether theft" to setOf("ether theft", "魔力吸取", "以太窃取"),
        "spirit theft" to setOf("spirit theft", "灵力吸取", "灵力窃取"),
        "searing skin" to setOf("searing skin", "灼烧皮肤"),
        "freezing limbs" to setOf("freezing limbs", "冰封肢体"),
        "turbulent air" to setOf("turbulent air", "湍流空气"),
        "deep burns" to setOf("deep burns", "深度灼伤"),
        "breached defense" to setOf("breached defense", "防御突破"),
        "blunted attack" to setOf("blunted attack", "钝化攻击"),
        "burning soul" to setOf("burning soul", "燃烧灵魂"),
        "ripened soul" to setOf("ripened soul", "成熟灵魂"),
    )

    /**
     * 按优先级评估规则列表，返回第一个命中的可执行决策；若无规则命中则返回 null。
     */
    fun evaluate(rules: List<BattleRule>, context: BattleRuleContext): BattleRuleDecision? =
        evaluateAll(rules, context).firstOrNull()

    /**
     * 按优先级评估规则列表，返回**第一条命中规则的全部动作**（按配置顺序）。
     *
     * 一条规则可以挂多个动作（例如「先补陷危，再放 T3」），执行层会按返回顺序串行提交。
     */
    fun evaluateAll(rules: List<BattleRule>, context: BattleRuleContext): List<BattleRuleDecision> {
        for (rule in rules) {
            if (!rule.enabled || rule.triggerKind != RuleTriggerKind.ENEMY_TAP) continue
            val decisions = evaluateRuleAll(rule, context)
            if (decisions.isNotEmpty()) return decisions
        }
        return emptyList()
    }

    /** 快捷按钮规则执行计划：先执行一次性动作，再对命中的「循环判断（本轮）」节点逐回合重判执行。 */
    data class ButtonRulePlan(
        val immediateDecisions: List<BattleRuleDecision>,
        val loopNodes: List<BattleRule>,
    )

    /**
     * 评估「战斗快捷按钮」触发的条件规则：
     * - 若节点开启了 [BattleRule.repeatInRound]，将其加入 [ButtonRulePlan.loopNodes]，由执行层每回合拉取最新战场状态后重判；
     * - 其余普通节点按顺序收集反馈 → 命中子规则 → 本节点战斗动作，作为一次性动作执行。
     */
    fun planButtonRule(rule: BattleRule, context: BattleRuleContext): ButtonRulePlan {
        if (!rule.enabled) return ButtonRulePlan(emptyList(), emptyList())
        if (!matchesConditions(rule.conditions, rule.logic, context)) {
            return ButtonRulePlan(emptyList(), emptyList())
        }
        if (rule.repeatInRound) {
            return ButtonRulePlan(immediateDecisions = emptyList(), loopNodes = listOf(rule))
        }
        val out = mutableListOf<BattleRuleDecision>()
        val loops = mutableListOf<BattleRule>()
        collectButtonPlan(rule, rule.effectiveButtonLabel, context, out, loops)
        return ButtonRulePlan(immediateDecisions = out, loopNodes = loops)
    }

    /** 兼容单次求值入口（仅返回立即执行的决策列表）。 */
    fun evaluateButtonRule(rule: BattleRule, context: BattleRuleContext): List<BattleRuleDecision> =
        planButtonRule(rule, context).immediateDecisions

    /**
     * 对单个「循环判断（本轮）」积木节点执行**当前这一回合**的求值：
     * 若本节点条件不再满足（例如存活怪数不再 > 0），返回空列表，执行层即停止循环。
     */
    fun evaluateLoopNodeTurn(loopNode: BattleRule, context: BattleRuleContext): List<BattleRuleDecision> {
        if (!loopNode.enabled) return emptyList()
        if (!matchesConditions(loopNode.conditions, loopNode.logic, context)) return emptyList()
        return evaluateRuleAll(loopNode, context)
    }

    /**
     * 点击怪物触发的增强评估：除返回本回合决策外，若命中的规则或子规则开启了 [BattleRule.repeatInRound]，
     * 一并返回该循环节点，供执行层在本轮内继续重判循环。
     */
    fun evaluateTapWithLoop(rules: List<BattleRule>, context: BattleRuleContext): Pair<List<BattleRuleDecision>, BattleRule?> {
        for (rule in rules) {
            if (!rule.enabled || rule.triggerKind != RuleTriggerKind.ENEMY_TAP) continue
            val hit = evaluateRuleWithLoop(rule, context)
            if (hit != null) return hit
        }
        return emptyList<BattleRuleDecision>() to null
    }

    private fun evaluateRuleWithLoop(
        rule: BattleRule,
        context: BattleRuleContext,
    ): Pair<List<BattleRuleDecision>, BattleRule?>? {
        if (!matchesConditions(rule.conditions, rule.logic, context)) return null
        for (child in rule.childRules) {
            if (!child.enabled) continue
            val childHit = evaluateRuleWithLoop(child, context)
            if (childHit != null) {
                val loopNode = childHit.second ?: if (rule.repeatInRound) rule else null
                return childHit.first to loopNode
            }
        }
        val selfDecisions = rule.effectiveActions.flatMap { action -> resolveActionList(rule.name, action, context) }
        if (selfDecisions.isEmpty()) return null
        return selfDecisions to if (rule.repeatInRound) rule else null
    }

    private fun collectButtonPlan(
        node: BattleRule,
        rootName: String,
        context: BattleRuleContext,
        out: MutableList<BattleRuleDecision>,
        loops: MutableList<BattleRule>,
    ) {
        if (!node.enabled) return
        if (!matchesConditions(node.conditions, node.logic, context)) return
        if (node.repeatInRound) {
            loops += node
            return
        }
        val label = node.name.ifBlank { rootName }

        val feedbackActions = node.effectiveActions.filter { isNonCombatFeedback(it) }
        val combatActions = node.effectiveActions.filterNot { isNonCombatFeedback(it) }

        feedbackActions.forEach { act -> out += resolveActionList(label, act, context) }
        for (child in node.childRules) {
            collectButtonPlan(child, rootName, context, out, loops)
        }
        combatActions.forEach { act -> out += resolveActionList(label, act, context) }
    }

    private fun isNonCombatFeedback(action: RuleAction): Boolean = when (action) {
        is RuleAction.Vibrate,
        is RuleAction.PlaySound,
        is RuleAction.GuiToast,
        is RuleAction.GuiAlert,
        is RuleAction.PauseHoldAttack,
        is RuleAction.StopAllLoops -> true
        else -> false
    }

    private fun evaluateRuleAll(rule: BattleRule, context: BattleRuleContext): List<BattleRuleDecision> {
        if (!matchesConditions(rule.conditions, rule.logic, context)) return emptyList()

        // 1. 优先递归评估子规则（例如：装备是疾风法杖 -> 若怪无陷危先放陷危）
        for (child in rule.childRules) {
            if (!child.enabled) continue
            val childDecisions = evaluateRuleAll(child, context)
            if (childDecisions.isNotEmpty()) return childDecisions
        }

        // 2. 子规则均未触发，则按顺序执行本规则的全部动作（无法执行的跳过）
        return rule.effectiveActions.flatMap { action -> resolveActionList(rule.name, action, context) }
    }

    internal fun matchesConditions(
        conditions: List<RuleCondition>,
        logic: ConditionLogic,
        context: BattleRuleContext,
    ): Boolean {
        if (conditions.any { it is RuleCondition.Disabled }) return false
        if (conditions.isEmpty()) return true
        return when (logic) {
            ConditionLogic.ALL -> conditions.all { evaluateCondition(it, context) }
            ConditionLogic.ANY -> conditions.any { evaluateCondition(it, context) }
        }
    }

    private fun effectiveTarget(context: BattleRuleContext): BattleEnemy? =
        context.selectedEnemy?.takeIf { it.hpPercent > 0 }
            ?: context.allEnemies.firstOrNull { it.hpPercent > 0 }

    internal fun evaluateCondition(condition: RuleCondition, context: BattleRuleContext): Boolean {
        val raw = when (condition) {
            is RuleCondition.WeaponCategoryIs ->
                matchesWeaponCategoryOrType(context.equippedWeapon, condition.category)
            is RuleCondition.WeaponPrefixIs -> {
                val q = condition.prefix.trim()
                q.isNotEmpty() && (
                    context.equippedWeapon.prefixEn.equals(q, ignoreCase = true) ||
                        context.equippedWeapon.prefixZh.equals(q, ignoreCase = true) ||
                        context.equippedWeapon.rawName.contains(q, ignoreCase = true)
                    )
            }
            is RuleCondition.WeaponSuffixIs -> {
                val q = condition.suffix.trim()
                q.isNotEmpty() && (
                    context.equippedWeapon.suffixEn.equals(q, ignoreCase = true) ||
                        context.equippedWeapon.suffixZh.equals(q, ignoreCase = true) ||
                        context.equippedWeapon.rawName.contains(q, ignoreCase = true)
                    )
            }
            is RuleCondition.OffHandCategoryIs ->
                matchesWeaponCategoryOrType(context.equippedOffHand, condition.category)
            is RuleCondition.OffHandPrefixIs -> {
                val q = condition.prefix.trim()
                q.isNotEmpty() && (
                    context.equippedOffHand.prefixEn.equals(q, ignoreCase = true) ||
                        context.equippedOffHand.prefixZh.equals(q, ignoreCase = true) ||
                        context.equippedOffHand.rawName.contains(q, ignoreCase = true)
                    )
            }
            is RuleCondition.OffHandSuffixIs -> {
                val q = condition.suffix.trim()
                q.isNotEmpty() && (
                    context.equippedOffHand.suffixEn.equals(q, ignoreCase = true) ||
                        context.equippedOffHand.suffixZh.equals(q, ignoreCase = true) ||
                        context.equippedOffHand.rawName.contains(q, ignoreCase = true)
                    )
            }
            is RuleCondition.TargetHasEffect -> {
                val enemy = effectiveTarget(context) ?: return false
                hasMatchingEffect(enemy.effects, condition.effectName)
            }
            is RuleCondition.TargetHpCompare -> {
                val enemy = effectiveTarget(context) ?: return false
                condition.op.evaluate(enemy.hpPercent, condition.percent)
            }
            is RuleCondition.TargetIsElite -> {
                effectiveTarget(context)?.isElite == true
            }
            is RuleCondition.PlayerHasEffect -> {
                hasMatchingEffect(context.playerEffects, condition.effectName)
            }
            is RuleCondition.PlayerVitalCompare -> {
                val actual = when (condition.vital) {
                    VitalKind.HP -> context.playerVitals.hpPercent
                    VitalKind.MP -> context.playerVitals.mpPercent
                    VitalKind.SP -> context.playerVitals.spPercent
                    VitalKind.OVERCHARGE -> context.playerVitals.overchargePercent
                }
                condition.op.evaluate(actual, condition.percent)
            }
            is RuleCondition.PlayerSparkTriggered -> context.sparkTriggered
            is RuleCondition.EnemyCountCompare -> condition.op.evaluate(
                context.allEnemies.count { it.hpPercent > 0 },
                condition.count,
            )
            is RuleCondition.SkillReady ->
                resolveSkillReady(condition.skillQuery, context) != null ||
                    resolveSpellBook(condition.skillQuery, context) != null ||
                    resolveSingleItem("", condition.skillQuery, slotKey = null, context = context) != null
            is RuleCondition.AllEnemiesHaveEffect -> {
                val alive = context.allEnemies.filter { it.hpPercent > 0 }
                alive.isNotEmpty() && alive.all { hasMatchingEffect(it.effects, condition.effectName) }
            }
            is RuleCondition.PlayerEffectDurationCompare -> {
                // 三种情况要区分开：
                // 1) 身上完全没有该 buff → 视为剩余 0 回合（「剩余 ≤ N」成立，否则永远补不上第一个 buff）
                // 2) 有该 buff 但没有回合数（autocast / 永久）→ 无法比较，恒为假
                // 3) 正常回合数 → 按比较符判断
                val eff = findMatchingEffect(context.playerEffects, condition.effectName)
                when {
                    eff == null -> condition.op.evaluate(0, condition.turns)
                    eff.durationTurns == null -> false
                    else -> condition.op.evaluate(eff.durationTurns, condition.turns)
                }
            }
            is RuleCondition.TargetEffectDurationCompare -> {
                val enemy = effectiveTarget(context) ?: return false
                val eff = findMatchingEffect(enemy.effects, condition.effectName)
                when {
                    eff == null -> condition.op.evaluate(0, condition.turns)
                    eff.durationTurns == null -> false
                    else -> condition.op.evaluate(eff.durationTurns, condition.turns)
                }
            }
            is RuleCondition.PlayerSpiritActive -> context.playerVitals.spiritStanceActive
            is RuleCondition.RoundCompare -> condition.op.evaluate(context.roundNumber, condition.round)
            is RuleCondition.TargetNameMatches -> {
                val enemyName = effectiveTarget(context)?.name ?: return false
                val tokens = condition.nameQuery.split("|", ",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                tokens.isNotEmpty() && tokens.any { token -> enemyName.contains(token, ignoreCase = true) }
            }
            is RuleCondition.BattleTypeIs -> {
                val expected = BattleType.fromQuery(condition.battleType)
                expected != null && context.battleType == expected
            }
            is RuleCondition.EliteCountCompare -> {
                val eliteAlive = context.allEnemies.count { it.hpPercent > 0 && it.isElite }
                condition.op.evaluate(eliteAlive, condition.count)
            }
            is RuleCondition.TowerFloorCompare -> {
                val floor = context.towerFloor
                floor != null && condition.op.evaluate(floor, condition.floor)
            }
            is RuleCondition.PlayerLevelCompare -> {
                val lv = context.playerLevel
                lv != null && condition.op.evaluate(lv, condition.level)
            }
            is RuleCondition.DefeatedCountCompare -> {
                val defeated = context.allEnemies.count { it.hpPercent <= 0 }
                condition.op.evaluate(defeated, condition.count)
            }
            is RuleCondition.TargetSlotCompare -> {
                val target = effectiveTarget(context)
                target != null && condition.op.evaluate(target.targetIndex, condition.slot)
            }
            is RuleCondition.RoundLeftCompare -> {
                val total = context.totalRounds
                total != null && condition.op.evaluate((total - context.roundNumber).coerceAtLeast(0), condition.rounds)
            }
            is RuleCondition.RoundTotalCompare -> {
                val total = context.totalRounds
                total != null && condition.op.evaluate(total, condition.rounds)
            }
            is RuleCondition.DifficultyIs -> {
                val cur = context.difficulty?.trim().orEmpty()
                cur.isNotEmpty() && cur.equals(condition.difficulty.trim(), ignoreCase = true)
            }
            is RuleCondition.Disabled -> return false
        }
        return if (condition.negated) !raw else raw
    }

    private fun resolveActionList(
        ruleName: String,
        action: RuleAction,
        context: BattleRuleContext,
    ): List<BattleRuleDecision> {
        return when (action) {
            is RuleAction.UseItemsBatch -> {
                val threshold = action.refreshBelowTurns.coerceAtLeast(0)
                action.itemQueries.mapNotNull { q ->
                    if (action.skipIfBuffActive) {
                        val buffName = BattleMacroEngine.defaultBuffForItem(q) ?: defaultBuffForSkill(q)
                        if (buffName != null) {
                            val activeEff = findMatchingEffect(context.playerEffects, buffName)
                            if (activeEff != null) {
                                val turnsLeft = activeEff.durationTurns
                                if (turnsLeft == null || turnsLeft >= threshold) {
                                    return@mapNotNull null
                                }
                            }
                        }
                    }
                    resolveSingleItem(ruleName, q, slotKey = null, context = context)
                        ?: resolveSingleCast(ruleName, q, context, action.targetFilter)
                }
            }
            else -> listOfNotNull(resolveAction(ruleName, action, context))
        }
    }

    private fun defaultBuffForSkill(query: String): String? {
        val q = query.trim().lowercase()
        return when {
            q == "protection" || q == "守护" -> "Protection"
            q == "haste" || q == "hastened" || q == "加速" -> "Hastened"
            q == "shadow veil" || q == "影纱" -> "Shadow Veil"
            q == "absorb" || q == "absorbing ward" || q == "吸收" || q == "吸收结界" -> "Absorbing Ward"
            q == "spark of life" || q == "生命火花" -> "Spark of Life"
            q == "spirit shield" || q == "灵力盾" -> "Spirit Shield"
            q == "heartseeker" || q == "觅心者" -> "Heartseeker"
            q == "arcane focus" || q == "奥术集中" -> "Arcane Focus"
            q == "regen" || q == "细胞活化" || q == "再生" -> "Regen"
            else -> null
        }
    }

    private fun resolveAction(
        ruleName: String,
        action: RuleAction,
        context: BattleRuleContext,
    ): BattleRuleDecision? {
        return when (action) {
        is RuleAction.CastSkill -> resolveSingleCast(ruleName, action.skillQuery, context, action.targetFilter)
        is RuleAction.CastSequence -> {
            action.skillQueries.firstNotNullOfOrNull { q ->
                resolveSingleCast(ruleName, q, context, action.targetFilter)
                    ?: resolveSingleItem(ruleName, q, slotKey = null, context = context)
            }
        }
        is RuleAction.UseItem -> resolveSingleItem(ruleName, action.itemQuery, action.slotKey, context)
        is RuleAction.UseItemsBatch -> resolveActionList(ruleName, action, context).firstOrNull()
        is RuleAction.BasicAction -> {
            val lowerMode = action.mode.lowercase()
            if (lowerMode == "spirit_on") {
                if (context.playerVitals.spiritStanceActive) return null
                return BattleRuleDecision.RunBasicAction(
                    ruleName = ruleName,
                    mode = "spirit",
                    target = context.selectedEnemy ?: context.allEnemies.firstOrNull(),
                )
            }
            if (lowerMode == "spirit_off") {
                if (!context.playerVitals.spiritStanceActive) return null
                return BattleRuleDecision.RunBasicAction(
                    ruleName = ruleName,
                    mode = "spirit",
                    target = context.selectedEnemy ?: context.allEnemies.firstOrNull(),
                )
            }
            val target = if (lowerMode == "attack") {
                resolveTarget(action.targetFilter, context)
            } else {
                context.selectedEnemy ?: context.allEnemies.firstOrNull()
            }
            if (lowerMode == "attack" && target == null) return null
            BattleRuleDecision.RunBasicAction(
                ruleName = ruleName,
                mode = action.mode,
                target = target,
            )
        }
        is RuleAction.GuiAlert -> BattleRuleDecision.ShowGuiAlert(
            ruleName = ruleName,
            title = action.title,
            message = action.message,
            severity = action.severity,
        )
        is RuleAction.GuiToast -> BattleRuleDecision.ShowGuiToast(
            ruleName = ruleName,
            message = action.message,
        )
        is RuleAction.PauseHoldAttack -> BattleRuleDecision.PauseHoldAttack(
            ruleName = ruleName,
            message = action.message,
        )
        is RuleAction.StopAllLoops -> BattleRuleDecision.StopAllLoops(
            ruleName = ruleName,
            message = action.message,
        )
        is RuleAction.PlaySound -> BattleRuleDecision.PlaySound(
            ruleName = ruleName,
            sound = RuleAlertSound.fromName(action.sound),
            volumePercent = action.volumePercent.coerceIn(0, 100),
        )
        is RuleAction.Vibrate -> BattleRuleDecision.Vibrate(
            ruleName = ruleName,
            durationMs = action.durationMs.coerceIn(20, 5000),
            amplitude = action.amplitude.coerceIn(1, 255),
        )
        }
    }

    private fun resolveSingleItem(
        ruleName: String,
        itemQuery: String,
        slotKey: String?,
        context: BattleRuleContext,
    ): BattleRuleDecision? {
        val readyPredicate: (com.hv.pocket.feature.battle.data.BattleItem) -> Boolean = { item ->
            item.isAvailable && item.skillId > 0 && (item.cooldownTurns == null || item.cooldownTurns <= 0)
        }
        val expectedSlot = slotKey?.trim()?.takeIf { it.isNotEmpty() }
        if (expectedSlot != null) {
            val atSlot = context.items.firstOrNull { it.ikey.equals(expectedSlot, ignoreCase = true) }
            if (atSlot != null && matchesItemName(atSlot.name, itemQuery)) {
                return if (readyPredicate(atSlot)) {
                    BattleRuleDecision.UseBattleItem(ruleName = ruleName, item = atSlot)
                } else null
            }
            val elsewhere = context.items.firstOrNull {
                readyPredicate(it) && matchesItemName(it.name, itemQuery)
            } ?: return null
            val oldLbl = EquippedBattleItemsCache.formatSlotLabel(expectedSlot)
            val newLbl = EquippedBattleItemsCache.formatSlotLabel(elsewhere.ikey)
            return BattleRuleDecision.UseBattleItem(
                ruleName = ruleName,
                item = elsewhere,
                warning = "规则「$ruleName」物品槽位已从 [$oldLbl] 变更为 [$newLbl]，请及时更新规则",
            )
        }
        val matched = context.items.firstOrNull {
            readyPredicate(it) && matchesItemName(it.name, itemQuery)
        } ?: return null
        return BattleRuleDecision.UseBattleItem(ruleName = ruleName, item = matched)
    }

    private fun resolveTarget(
        targetFilter: RuleTargetFilter?,
        context: BattleRuleContext,
    ): BattleEnemy? {
        if (targetFilter == null) {
            return context.selectedEnemy ?: context.allEnemies.firstOrNull()
        }
        val alive = context.allEnemies.filter { it.hpPercent > 0 }
        if (alive.isEmpty()) return null
        return when (targetFilter) {
            is RuleTargetFilter.ByEffect -> alive.firstOrNull { enemy ->
                val has = hasMatchingEffect(enemy.effects, targetFilter.effectName)
                if (targetFilter.negated) !has else has
            }
            RuleTargetFilter.LowestHp -> alive.minByOrNull { it.hpPercent }
            RuleTargetFilter.HighestHp -> alive.maxByOrNull { it.hpPercent }
            RuleTargetFilter.Elite -> alive.firstOrNull { it.isElite }
            is RuleTargetFilter.ByPosition -> {
                val n = targetFilter.index.coerceAtLeast(1)
                if (!targetFilter.reverse) {
                    alive[(n - 1).coerceAtMost(alive.lastIndex)]
                } else {
                    alive[(alive.size - n).coerceAtLeast(0)]
                }
            }
            is RuleTargetFilter.PriorityChain -> {
                for (tier in targetFilter.tiers) {
                    val effectiveSort = if (tier.sortMode == TargetSortMode.TOP_DOWN && tier.reverse) {
                        TargetSortMode.BOTTOM_UP
                    } else {
                        tier.sortMode
                    }
                    val ordered = when (effectiveSort) {
                        TargetSortMode.TOP_DOWN -> alive
                        TargetSortMode.BOTTOM_UP -> alive.asReversed()
                        TargetSortMode.HP_LOW_TO_HIGH -> alive.sortedBy { it.estimatedHp ?: it.hpPercent }
                        TargetSortMode.HP_HIGH_TO_LOW -> alive.sortedByDescending { it.estimatedHp ?: it.hpPercent }
                        TargetSortMode.HP_PCT_LOW_TO_HIGH -> alive.sortedBy { it.hpPercent }
                        TargetSortMode.HP_PCT_HIGH_TO_LOW -> alive.sortedByDescending { it.hpPercent }
                    }
                    val match = ordered.firstOrNull { enemy ->
                        val nameOk = tier.nameQuery.isNullOrBlank() ||
                            enemy.name.contains(tier.nameQuery, ignoreCase = true)
                        val eliteOk = !tier.requireElite || enemy.isElite
                        val reqOk = tier.requiredEffects.all { eff -> hasMatchingEffect(enemy.effects, eff) }
                        val ignOk = tier.ignoredEffects.none { eff -> hasMatchingEffect(enemy.effects, eff) }
                        val minSlotOk = tier.minSlot == null || enemy.targetIndex >= tier.minSlot
                        val maxSlotOk = tier.maxSlot == null || enemy.targetIndex <= tier.maxSlot
                        nameOk && eliteOk && reqOk && ignOk && minSlotOk && maxSlotOk
                    }
                    if (match != null) return match
                }
                context.selectedEnemy ?: alive.firstOrNull()
            }
        }
    }

    private fun resolveSingleCast(
        ruleName: String,
        skillQuery: String,
        context: BattleRuleContext,
        targetFilter: RuleTargetFilter? = null,
    ): BattleRuleDecision? {
        val target = resolveTarget(targetFilter, context)
        val quick = resolveSkillReady(skillQuery, context)
        if (quick != null) {
            if (!quick.isFriendly && targetFilter != null && target == null) return null
            return BattleRuleDecision.CastQuickSkill(
                ruleName = ruleName,
                skill = quick,
                target = if (quick.isFriendly) null else target,
            )
        }
        val spell = resolveSpellBook(skillQuery, context)
        if (spell != null) {
            if (!spell.isFriendly && targetFilter != null && target == null) return null
            return BattleRuleDecision.CastSpellBook(
                ruleName = ruleName,
                spell = spell,
                target = if (spell.isFriendly) null else target,
            )
        }
        return null
    }

    private fun resolveSkillReady(skillQuery: String, context: BattleRuleContext): QuickSkill? {
        val candidateNames = expandSkillQuery(skillQuery, context)
        val ready = context.quickSkills.filter { q ->
            q.skillId > 0 && q.isAvailable && (q.cooldownTurns == null || q.cooldownTurns <= 0)
        }
        for (cand in candidateNames) {
            ready.firstOrNull { matchesSkillNameExact(it.name, cand) }?.let { return it }
        }
        for (cand in candidateNames) {
            ready.firstOrNull { matchesSkillName(it.name, cand) }?.let { return it }
        }
        return null
    }

    private fun resolveSpellBook(skillQuery: String, context: BattleRuleContext): Spell? {
        val candidateNames = expandSkillQuery(skillQuery, context)
        val unavailableQuickIds = context.quickSkills
            .filter { it.skillId > 0 && (!it.isAvailable || (it.cooldownTurns != null && it.cooldownTurns > 0)) }
            .map { it.skillId }
            .toSet()
        val ready = context.spells.filter { spell ->
            spell.skillId > 0 && spell.isAvailable && spell.skillId !in unavailableQuickIds
        }
        for (cand in candidateNames) {
            ready.firstOrNull { matchesSkillNameExact(it.name, cand) }?.let { return it }
        }
        for (cand in candidateNames) {
            ready.firstOrNull { matchesSkillName(it.name, cand) }?.let { return it }
        }
        return null
    }

    /**
     * 展开技能别名：将 `T1` / `T2` / `T3` 根据当前法杖前缀映射为对应元素的法术名，
     * 若未识别法杖前缀则回退匹配任意元素同阶法术。
     */
    internal fun expandSkillQuery(query: String, context: BattleRuleContext): List<String> {
        val trimmed = query.trim()
        val upper = trimmed.uppercase()
        if (upper == "T1" || upper == "T2" || upper == "T3") {
            val elem = inferWeaponElement(context)
            val ordered = mutableListOf<String>()
            if (elem != null) {
                ELEMENT_SPELLS[elem]?.let { (t1, t2, t3) ->
                    ordered += when (upper) {
                        "T1" -> t1
                        "T2" -> t2
                        else -> t3
                    }
                }
            }
            // Fallback: all elements' matching tier
            ELEMENT_SPELLS.values.forEach { (t1, t2, t3) ->
                val name = when (upper) {
                    "T1" -> t1
                    "T2" -> t2
                    else -> t3
                }
                if (name !in ordered) ordered += name
            }
            return ordered
        }
        return listOf(trimmed)
    }

    private fun inferWeaponElement(context: BattleRuleContext): String? {
        val w = context.equippedWeapon
        PREFIX_TO_ELEMENT[w.prefixEn.lowercase()]?.let { return it }
        PREFIX_TO_ELEMENT[w.prefixZh.lowercase()]?.let { return it }
        val lowerName = w.rawName.lowercase()
        return PREFIX_TO_ELEMENT.entries.firstOrNull { (k, _) -> lowerName.contains(k) }?.value
    }

    private fun findMatchingEffect(effects: List<BattleEffect>, query: String): BattleEffect? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        // 「枯竭 / Drain / Drained」默认匹配三种实际枯竭状态（生命吸取 / 魔力吸取 / 灵力吸取），
        // 同时保持单独查询某一种吸取状态时互不串扰
        if (q == "drained" || q == "drain" || q == "枯竭") {
            val drainGroup = setOf(
                "drained", "vital theft", "ether theft", "spirit theft",
                "枯竭", "生命吸取", "魔力吸取", "灵力吸取", "生命窃取", "以太窃取", "灵力窃取",
            )
            return effects.firstOrNull { eff ->
                val en = eff.name.trim().lowercase()
                val zh = BattleLogTranslator.displayEffectName(eff.name, "zh").trim().lowercase()
                en in drainGroup || zh in drainGroup
            }
        }
        val aliasGroup = EFFECT_ALIASES.values.firstOrNull { q in it }
        // 1. 优先精确匹配 / 同义词组匹配（避免 "Regen" 误命中 "Regeneration"）
        effects.firstOrNull { eff ->
            val en = eff.name.trim().lowercase()
            val zh = BattleLogTranslator.displayEffectName(eff.name, "zh").trim().lowercase()
            en == q || zh == q || (aliasGroup != null && (en in aliasGroup || zh in aliasGroup))
        }?.let { return it }
        // 2. 仅对未收录的自定义查询回退子串匹配
        if (aliasGroup != null) return null
        return effects.firstOrNull { eff ->
            val en = eff.name.trim().lowercase()
            val zh = BattleLogTranslator.displayEffectName(eff.name, "zh").trim().lowercase()
            en.contains(q) || zh.contains(q)
        }
    }

    private fun hasMatchingEffect(effects: List<BattleEffect>, query: String): Boolean =
        findMatchingEffect(effects, query) != null

    private fun matchesSkillNameExact(actualEn: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        val zh = BattleLogTranslator.displayEffectName(actualEn, "zh").trim().lowercase()
        return en == q || zh == q
    }

    private fun matchesSkillName(actualEn: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        val zh = BattleLogTranslator.displayEffectName(actualEn, "zh").trim().lowercase()
        if (en == q || zh == q) return true
        // 避免 "Cure" 误命中 "Full-Cure"
        if (q == "cure" || q == "治愈术") return false
        return en.contains(q) || zh.contains(q)
    }

    private fun matchesItemName(actualEn: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        val zh = HvDictionary.item(actualEn, "zh").trim().lowercase()
        return en == q || zh == q || en.contains(q) || zh.contains(q)
    }

    /**
     * 静态巡检规则中引用的战斗物品与当前携带槽位是否一致（用于规则列表页预警提示）。
     * 若尚未同步过任何携带物品（列表为空），不误报。
     */
    fun inspectRuleItemWarnings(
        rule: BattleRule,
        carriedItems: List<CarriedBattleItem>,
    ): List<String> {
        if (carriedItems.isEmpty()) return emptyList()
        val warnings = mutableListOf<String>()
        fun walk(node: BattleRule) {
            // 一条规则可能有多个动作，逐个检查其中的物品引用
            node.effectiveActions.forEach { act ->
            if (act is RuleAction.UseItem && act.itemQuery.isNotBlank()) {
                val expectedSlot = act.slotKey?.trim()?.takeIf { it.isNotEmpty() }
                if (expectedSlot != null) {
                    val atSlot = carriedItems.firstOrNull { it.slotKey.equals(expectedSlot, ignoreCase = true) }
                    if (atSlot == null || !matchesItemName(atSlot.itemName, act.itemQuery)) {
                        val moved = carriedItems.firstOrNull { matchesItemName(it.itemName, act.itemQuery) }
                        val oldLbl = EquippedBattleItemsCache.formatSlotLabel(expectedSlot)
                        if (moved != null) {
                            warnings += "物品「${act.itemQuery}」槽位已从 [$oldLbl] 变更为 [${moved.slotLabel}]，建议更新规则"
                        } else {
                            warnings += "槽位 [$oldLbl] 的物品「${act.itemQuery}」当前未装备（执行时将自动跳过）"
                        }
                    }
                } else {
                    val carried = carriedItems.any { matchesItemName(it.itemName, act.itemQuery) }
                    if (!carried) {
                        warnings += "物品「${act.itemQuery}」当前未装备（执行时将自动跳过）"
                    }
                }
            }
            }
            node.childRules.forEach { walk(it) }
        }
        walk(rule)
        return warnings
    }

    /** 检查某条规则（含子规则）是否依赖主手或副手装备条件。 */
    fun usesWeaponCondition(rule: BattleRule): Boolean {
        val selfUses = rule.conditions.any {
            it is RuleCondition.WeaponCategoryIs ||
                it is RuleCondition.WeaponPrefixIs ||
                it is RuleCondition.WeaponSuffixIs ||
                it is RuleCondition.OffHandCategoryIs ||
                it is RuleCondition.OffHandPrefixIs ||
                it is RuleCondition.OffHandSuffixIs
        }
        return selfUses || rule.childRules.any { usesWeaponCondition(it) }
    }

    /** 基础预设模板条目（按需添加到规则列表，每次构造自动分配全新 UUID）。 */
    data class RulePresetTemplate(
        val id: String,
        val title: String,
        val titleEn: String = title,
        val category: String,
        val summary: String,
        val summaryEn: String = summary,
        val triggerKind: RuleTriggerKind,
        val buildRule: () -> BattleRule,
    ) {
        fun displayTitle(isZh: Boolean): String = if (isZh) title else titleEn
        fun displaySummary(isZh: Boolean): String = if (isZh) summary else summaryEn
    }

    private fun uid(): String = java.util.UUID.randomUUID().toString()

    /**
     * 将内置预设中的弹窗标题、正文与停止循环提示按当前界面语言本地化（兼容已保存的老预设）。
     * 用户自定义文本原样保留。
     */
    fun localizePresetText(text: String, isZh: Boolean): String {
        if (isZh || text.isBlank()) return text
        return PRESET_ALERT_TEXT_ZH_TO_EN[text.trim()] ?: text
    }

    private val PRESET_ALERT_TEXT_ZH_TO_EN: Map<String, String> = mapOf(
        "血量过低警告" to "Low HP Warning",
        "生命过低警告" to "Low HP Warning",
        "灵力过低警告" to "Low SP Warning",
        "魔力过低警告" to "Low MP Warning",
        "JPX 规则暂停" to "JPX Rule Paused",
        "HP < 30% 已停止所有循环" to "HP < 30%: all loops stopped",
        "当前生命值低于 30%，请及时使用回复道具或治疗法术！" to "HP is below 30%. Please use a healing item or spell!",
        "灵力 ≤ 35% 且无可用灵力药水" to "SP ≤ 35% with no Spirit Potion available",
        "SP ≤ 35% 且无可用灵力药水，已暂停循环（未自动消耗秘药）！" to "SP ≤ 35% and no Spirit Potion available. Loops paused (Elixirs not auto-consumed).",
        "生命 ≤ 40% 且无法通过治疗或药水回复" to "HP ≤ 40% with no heal or Health Potion available",
        "HP ≤ 40% 且无可用治疗与生命药水，已暂停循环（未自动消耗秘药）！" to "HP ≤ 40% and no heal or Health Potion available. Loops paused (Elixirs not auto-consumed).",
        "魔力 ≤ 10% 且无可用法力药水" to "MP ≤ 10% with no Mana Potion available",
        "MP ≤ 10% 且无可用法力药水，已暂停循环（未自动消耗秘药）！" to "MP ≤ 10% and no Mana Potion available. Loops paused (Elixirs not auto-consumed).",
        // 兼容旧版内置预设已落盘的文案
        "灵力过低且无法使用灵力秘药" to "Low SP and no Spirit Elixir available",
        "生命过低且无法使用生命秘药" to "Low HP and no Health Elixir available",
        "魔力过低且无法使用魔力秘药" to "Low MP and no Mana Elixir available",
        "SP ≤ 40% 且无法使用灵力秘药，已停止循环！" to "SP ≤ 40% and no Spirit Elixir available. Loops stopped!",
        "SP ≤ 60% 且无法使用灵力秘药，已停止循环！" to "SP ≤ 60% and no Spirit Elixir available. Loops stopped!",
        "HP ≤ 40% 且无法使用治疗与生命秘药，已停止循环！" to "HP ≤ 40% and no heal or Health Elixir available. Loops stopped!",
        "MP ≤ 10% 且无法使用魔力秘药，已停止循环！" to "MP ≤ 10% and no Mana Elixir available. Loops stopped!",
    )

    /**
     * 首次安装默认自带的唯一保底规则：低血量弹窗提醒 (HP < 30%) + 暂停长按连击。
     * 其余流派循环与快捷按钮均由用户按需从「基础预设」中添加。
     */
    fun initialDefaultRules(): List<BattleRule> = listOf(
        BattleRule(
            id = "preset_low_hp_alert",
            name = "低血量弹窗提醒 (HP < 30%)",
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(
                RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LT, 30),
            ),
            actions = listOf(
                RuleAction.StopAllLoops("HP < 30% 已停止所有循环"),
                RuleAction.GuiAlert(
                    title = "血量过低警告",
                    message = "当前生命值低于 30%，请及时使用回复道具或治疗法术！",
                    severity = GuiAlertSeverity.CRITICAL,
                ),
            ),
        ),
    )

    /**
     * 供用户按需自由添加的「基础预设」模板库。
     * 涵盖：安全防护、各流派半自动循环、以及合并后的战斗快捷按钮模板。
     */
    fun basicPresets(): List<RulePresetTemplate> = listOf(
        // ── 安全防护（点击怪物） ────────────────────────────────────────────
        RulePresetTemplate(
            id = "tpl_low_hp_alert",
            title = "低血量弹窗提醒 (HP < 30%)",
            titleEn = "Low HP Warning Alert (HP < 30%)",
            category = "安全防护",
            summary = "兜底提醒：生命值低于 30% 时弹窗并停止循环（建议放在「通用安全续航」下方）",
            summaryEn = "Last-resort warning: stops loops & alerts below 30% HP (place below Auto Sustain).",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "低血量弹窗提醒 (HP < 30%)",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LT, 30),
                    ),
                    actions = listOf(
                        RuleAction.StopAllLoops("HP < 30% 已停止所有循环"),
                        RuleAction.GuiAlert(
                            title = "血量过低警告",
                            message = "当前生命值低于 30%，请及时使用回复道具或治疗法术！",
                            severity = GuiAlertSeverity.CRITICAL,
                        ),
                    ),
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_low_hp_auto_heal",
            title = "通用安全续航（宝石 + 药水 + 三饮剂，不烧秘药）",
            titleEn = "Safe General Sustain (Gems + Potions + Draughts, No Elixirs)",
            category = "安全防护",
            summary = "仅用宝石、药水与治疗术维持 HP/MP/SP（耗尽自动停循环弹窗，绝不乱烧秘药）；非遭遇战自动补三长效饮剂",
            summaryEn = "Recovers HP/MP/SP via gems, potions & Cure only (stops with alert if depleted, never burns Elixirs), plus auto draughts outside encounters.",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "通用安全续航",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    childRules = buildSafeSustainChildren(),
                )
            },
        ),

        // ── 流派循环（点击怪物） ────────────────────────────────────────────
        RulePresetTemplate(
            id = "tpl_elemental_mage",
            title = "法杖通用循环（引导永续 + 精英陷危 + 智能 T3/T2/T1）",
            titleEn = "Staff Mage Rotation (Channeling Buffs + Elite Imperil + Smart T3/T2/T1)",
            category = "流派循环",
            summary = "主手法杖：按需吃神秘宝石续奥术集中/细胞活化 → 仅对精英补陷危 → 引导期或多怪放 T3→T2→T1，单怪优先 T1/低蓝普攻省蓝",
            summaryEn = "Staff main-hand: uses Mystic Gem only to extend Arcane Focus/Regen, Imperils elites only, casts T3→T2→T1 on Channeling/packs, and saves MP on single mobs.",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildStaffRotationRule(
                    ruleName = "法杖通用循环",
                    targetFilter = null,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_melee_basic",
            title = "单手 / 盾牌通用循环（灵动 + OFC + 精英陷危 + 战技）",
            titleEn = "1H / Shield Rotation (Spirit + OFC + Elite Imperil + Skills)",
            category = "流派循环",
            summary = "非法杖通用：引导续觅心者/细胞活化 → OC≥150%开灵动 → 6怪放轨道友谊炮 → 仅对精英补陷危 → 流血仁慈/眩晕致命打击 → 普攻",
            summaryEn = "Non-staff melee: extends Heartseeker/Regen on Channeling, enables Spirit Stance at OC≥150%, casts OFC on 6+ mobs, Imperils elites, uses finishers, then attacks.",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildMeleeRotationRule(
                    ruleName = "单手 / 盾牌通用循环",
                    attackTargetFilter = null,
                    requireNonStaff = true,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_two_handed_basic",
            title = "双手 / 开荒物理循环（1–310 通用）",
            titleEn = "2H / Leveling Melee Rotation (Lv.1–310 General)",
            category = "流派循环",
            summary = "双手武器（大锤/大剑/战斧等）：维护觅心者与细胞活化 → OC≥150%开灵动 → 6怪放轨道友谊炮 → 精英补陷危 → 普攻",
            summaryEn = "Two-handed weapons: maintains Heartseeker & Regen, enables Spirit Stance at OC≥150%, casts OFC on 6+ mobs, Imperils elites, then attacks.",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildTwoHandedRotationRule(
                    ruleName = "双手 / 开荒物理循环",
                    attackTargetFilter = null,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_niten_bleed",
            title = "物理二天循环（常驻灵动 + 最高血量平 A）",
            titleEn = "Dual-Wield Niten Rotation (Spirit Stance + Highest-HP Attack)",
            category = "流派循环",
            summary = "主副手皆为单手武器：维护觅心者与细胞活化 → 常驻灵动 → 精英补陷危 → 普攻优先锁定最高血量目标吃满流血伤害",
            summaryEn = "Dual 1H weapons: maintains Heartseeker & Regen, keeps Spirit Stance up, Imperils elites, and attacks the highest-HP target for bleed ticks.",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildNitenRotationRule(ruleName = "物理二天循环")
            },
        ),

        // ── 半自动战斗（单轮循环预制件：自动识别法杖 / 近战） ────────────────
        RulePresetTemplate(
            id = "tpl_semiauto_hybrid",
            title = "一键半自动清本轮（自动识别法杖 / 近战）",
            titleEn = "Semi-Auto Clear Round (Auto Staff / Melee)",
            category = "半自动战斗",
            summary = "内置通用安全续航（不烧秘药）；自动按主手切换法杖或近战循环，换轮或手动操作自动停止",
            summaryEn = "Built-in safe sustain (no Elixirs); auto-detects Staff vs Melee rotation and stops automatically on round change.",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                buildSemiAutoRoundPreset(
                    ruleName = "一键半自动清本轮",
                    buttonLabel = "⚡ 半自动",
                    includeMage = true,
                    includeMelee = true,
                )
            },
        ),

        // ── 战斗快捷按钮 ────────────────────────────────────────────────────
        RulePresetTemplate(
            id = "tpl_btn_draughts_infusion",
            title = "三长效 + 法师魔药（快捷按钮）",
            titleEn = "3 Draughts + Auto Staff Infusion (Shortcut)",
            category = "战斗快捷按钮",
            summary = "单击触发：振动 → 若主手是法杖按前缀自动补魔药 → 同时喝生命/法力/灵力饮剂（跳过已生效）",
            summaryEn = "Single tap: vibrate → auto-match elemental infusion if holding a staff → use Health/Mana/Spirit Draughts (skip active buffs).",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = { buildSmartDraughtsAndInfusionPreset() },
        ),
        RulePresetTemplate(
            id = "tpl_btn_seq_heal",
            title = "紧急顺序治疗（快捷按钮）",
            titleEn = "Emergency Sequential Heal (Shortcut)",
            category = "战斗快捷按钮",
            summary = "单击触发：依次尝试生命药水 → 治疗术 → 完全治疗术 → 生命秘药 → 终极秘药",
            summaryEn = "Single tap: falls through Health Potion → Cure → Full-Cure → Health Elixir → Last Elixir.",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "紧急顺序治疗",
                    enabled = true,
                    triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
                    buttonLabel = "顺序治疗",
                    buttonGestureMode = ButtonGestureMode.TAP_COUNT,
                    buttonTapCount = 1,
                    actions = listOf(
                        RuleAction.CastSequence(
                            listOf("Health Potion", "Cure", "Full-Cure", "Health Elixir", "Last Elixir"),
                        ),
                    ),
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_btn_scrolls_batch",
            title = "一键补齐常用卷轴（快捷按钮）",
            titleEn = "All Common Scrolls Batch (Shortcut)",
            category = "战斗快捷按钮",
            summary = "单击触发：同时使用加速、保护、影纱、吸收、生命卷轴（自动跳过已生效 Buff）",
            summaryEn = "Single tap: uses Swiftness, Protection, Shadows, Absorption & Life Scrolls together (skips active buffs ≥ 3T).",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "一键补齐常用卷轴",
                    enabled = true,
                    triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
                    buttonLabel = "补齐卷轴",
                    buttonGestureMode = ButtonGestureMode.TAP_COUNT,
                    buttonTapCount = 1,
                    actions = listOf(
                        RuleAction.UseItemsBatch(
                            itemQueries = listOf(
                                "Scroll of Swiftness",
                                "Scroll of Protection",
                                "Scroll of Shadows",
                                "Scroll of Absorption",
                                "Scroll of Life",
                            ),
                            skipIfBuffActive = true,
                        ),
                    ),
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_btn_burst_hold",
            title = "双大卷轴爆发（长按防误触按钮）",
            titleEn = "Gods + Avatar Burst (Long-Press Guard)",
            category = "战斗快捷按钮",
            summary = "长按 1.5 秒触发防误触：振动 → 同时使用神之卷轴 + 化身卷轴",
            summaryEn = "Hold 1.5s to prevent misclicks: vibrate → use Scroll of the Gods + Scroll of the Avatar together.",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "双大卷轴爆发",
                    enabled = true,
                    triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
                    buttonLabel = "神+化身",
                    buttonGestureMode = ButtonGestureMode.LONG_PRESS,
                    buttonHoldSeconds = 1.5f,
                    actions = listOf(
                        RuleAction.Vibrate(durationMs = 150, amplitude = 200),
                        RuleAction.UseItemsBatch(
                            itemQueries = listOf("Scroll of the Gods", "Scroll of the Avatar"),
                            skipIfBuffActive = false,
                        ),
                    ),
                )
            },
        ),
    )

    /**
     * 通用安全续航规则组（仅消耗宝石 / 药水 / 治疗术 / 三长效饮剂，绝不自动烧秘药）。
     * 所有状态判断均使用标准英文状态名，确保中英文界面 100% 精准匹配。
     */
    private fun buildSafeSustainChildren(): List<BattleRule> {
        val nonEncounter = listOf(RuleCondition.BattleTypeIs("遭遇战", negated = true))
        return listOf(
            // ── SP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "灵力 ≤ 85% 吃灵力宝石（日常）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 85),
                    RuleCondition.BattleTypeIs("塔楼", negated = true),
                    RuleCondition.BattleTypeIs("压榨界", negated = true),
                    RuleCondition.BattleTypeIs("道具界", negated = true),
                ),
                actions = listOf(RuleAction.UseItem("Spirit Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "灵力 ≤ 50% 喝灵力药水",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 50)),
                actions = listOf(RuleAction.UseItem("Spirit Potion")),
            ),
            BattleRule(
                id = uid(),
                name = "灵力 ≤ 35% 停循环提醒",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 35)),
                actions = listOf(
                    RuleAction.StopAllLoops("灵力 ≤ 35% 且无可用灵力药水"),
                    RuleAction.GuiAlert(
                        title = "灵力过低警告",
                        message = "SP ≤ 35% 且无可用灵力药水，已暂停循环（未自动消耗秘药）！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── HP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "生命 ≤ 75% 吃生命宝石（非塔楼）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LTE, 75),
                    RuleCondition.BattleTypeIs("塔楼", negated = true),
                ),
                actions = listOf(RuleAction.UseItem("Health Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "生命 ≤ 40% 依次吃宝石/治疗/喝红",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LTE, 40)),
                actions = listOf(
                    RuleAction.CastSequence(listOf("Health Gem", "Cure", "Health Potion", "Full-Cure")),
                ),
            ),
            BattleRule(
                id = uid(),
                name = "生命 ≤ 40% 无药停机警告",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LTE, 40)),
                actions = listOf(
                    RuleAction.StopAllLoops("生命 ≤ 40% 且无法通过治疗或药水回复"),
                    RuleAction.GuiAlert(
                        title = "生命过低警告",
                        message = "HP ≤ 40% 且无可用治疗与生命药水，已暂停循环（未自动消耗秘药）！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── MP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 70% 吃魔力宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 70)),
                actions = listOf(RuleAction.UseItem("Mana Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 25% 喝法力药水",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 25)),
                actions = listOf(RuleAction.UseItem("Mana Potion")),
            ),
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 10% 停循环提醒",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 10)),
                actions = listOf(
                    RuleAction.StopAllLoops("魔力 ≤ 10% 且无可用法力药水"),
                    RuleAction.GuiAlert(
                        title = "魔力过低警告",
                        message = "MP ≤ 10% 且无可用法力药水，已暂停循环（未自动消耗秘药）！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── 非遭遇战三长效饮剂（使用标准英文状态名，绝不重复喝） ──
            BattleRule(
                id = uid(),
                name = "补生命饮剂（非遭遇战）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Regeneration", negated = true),
                ) + nonEncounter,
                actions = listOf(RuleAction.UseItem("Health Draught")),
            ),
            BattleRule(
                id = uid(),
                name = "补法力饮剂（MP ≤ 90%，非遭遇战）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Replenishment", negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 90),
                ) + nonEncounter,
                actions = listOf(RuleAction.UseItem("Mana Draught")),
            ),
            BattleRule(
                id = uid(),
                name = "补灵力饮剂（SP ≤ 85%，非遭遇战）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Refreshment", negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 85),
                ) + nonEncounter,
                actions = listOf(RuleAction.UseItem("Spirit Draught")),
            ),
        )
    }

    /**
     * 引导期按需吃神秘宝石 + 延长核心永续 Buff（Arcane Focus / Heartseeker + Regen）+ 断档即补。
     * 仅在怪少（≤ 3）且核心 Buff 低于阈值时吃神秘宝石，避免满场怪时白白浪费引导。
     */
    private fun buildChannelingBuffChildren(isMage: Boolean): List<BattleRule> {
        val coreSpell = if (isMage) "Arcane Focus" else "Heartseeker"
        val coreLabelZh = if (isMage) "奥术集中" else "觅心者"
        return listOf(
            BattleRule(
                id = uid(),
                name = "怪≤3 且 $coreLabelZh ≤ 150T 吃神秘宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Channeling", negated = true),
                    RuleCondition.EnemyCountCompare(CompareOp.LTE, 3),
                    RuleCondition.PlayerEffectDurationCompare(coreSpell, CompareOp.LTE, 150),
                ),
                actions = listOf(RuleAction.UseItem("Mystic Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "怪≤3 且细胞活化 ≤ 100T 吃神秘宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Channeling", negated = true),
                    RuleCondition.EnemyCountCompare(CompareOp.LTE, 3),
                    RuleCondition.PlayerEffectDurationCompare("Regen", CompareOp.LTE, 100),
                ),
                actions = listOf(RuleAction.UseItem("Mystic Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "引导期续$coreLabelZh（≤150T）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Channeling"),
                    RuleCondition.PlayerEffectDurationCompare(coreSpell, CompareOp.LTE, 150),
                ),
                actions = listOf(RuleAction.CastSkill(coreSpell)),
            ),
            BattleRule(
                id = uid(),
                name = "引导期续细胞活化（≤100T）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("Channeling"),
                    RuleCondition.PlayerEffectDurationCompare("Regen", CompareOp.LTE, 100),
                ),
                actions = listOf(RuleAction.CastSkill("Regen")),
            ),
            BattleRule(
                id = uid(),
                name = "补$coreLabelZh（断档）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerHasEffect(coreSpell, negated = true)),
                actions = listOf(RuleAction.CastSkill(coreSpell)),
            ),
            BattleRule(
                id = uid(),
                name = "补细胞活化（断档）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerHasEffect("Regen", negated = true)),
                actions = listOf(RuleAction.CastSkill("Regen")),
            ),
        )
    }

    /** 法杖通用循环：引导续 Buff → 仅对精英补陷危 → 引导/多怪放 T3→T2→T1 → 单怪 T1/低蓝普攻省蓝。 */
    private fun buildStaffRotationRule(
        ruleName: String,
        targetFilter: RuleTargetFilter?,
    ): BattleRule {
        return BattleRule(
            id = uid(),
            name = ruleName,
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(RuleCondition.WeaponCategoryIs("STAFF")),
            childRules = buildChannelingBuffChildren(isMage = true) + listOf(
                BattleRule(
                    id = uid(),
                    name = "精英目标无陷危时补陷危",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.TargetIsElite(),
                        RuleCondition.TargetHasEffect("Imperiled", negated = true),
                        RuleCondition.PlayerHasEffect("Channeling", negated = true),
                    ),
                    actions = listOf(
                        RuleAction.CastSkill(
                            skillQuery = "Imperil",
                            targetFilter = null,
                        ),
                    ),
                ),
                BattleRule(
                    id = uid(),
                    name = "引导期优先放高阶法术（T3→T2→T1）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(RuleCondition.PlayerHasEffect("Channeling")),
                    actions = listOf(
                        RuleAction.CastSequence(
                            skillQueries = listOf("T3", "T2", "T1"),
                            targetFilter = targetFilter,
                        ),
                    ),
                ),
                BattleRule(
                    id = uid(),
                    name = "多怪 (≥2) 释放对应元素法术（T3→T2→T1）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(RuleCondition.EnemyCountCompare(CompareOp.GTE, 2)),
                    actions = listOf(
                        RuleAction.CastSequence(
                            skillQueries = listOf("T3", "T2", "T1"),
                            targetFilter = targetFilter,
                        ),
                    ),
                ),
                BattleRule(
                    id = uid(),
                    name = "单怪且 MP ≥ 20% 优先 T1 省蓝输出",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.EnemyCountCompare(CompareOp.LTE, 1),
                        RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.GTE, 20),
                    ),
                    actions = listOf(
                        RuleAction.CastSequence(
                            skillQueries = listOf("T1", "T2", "T3"),
                            targetFilter = targetFilter,
                        ),
                    ),
                ),
                BattleRule(
                    id = uid(),
                    name = "单怪低蓝普攻省蓝",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.EnemyCountCompare(CompareOp.LTE, 1),
                        RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LT, 20),
                    ),
                    actions = listOf(RuleAction.BasicAction("attack", targetFilter = targetFilter)),
                ),
            ),
        )
    }

    /** 单手 / 盾牌通用循环：觅心者/细胞活化 + OC≥150%灵动 + 6怪OFC + 精英陷危 + 仁慈/致命打击 + 普攻。 */
    private fun buildMeleeRotationRule(
        ruleName: String,
        attackTargetFilter: RuleTargetFilter?,
        requireNonStaff: Boolean,
    ): BattleRule = BattleRule(
        id = uid(),
        name = ruleName,
        enabled = true,
        logic = ConditionLogic.ALL,
        conditions = if (requireNonStaff) listOf(RuleCondition.WeaponCategoryIs("STAFF", negated = true)) else emptyList(),
        childRules = buildChannelingBuffChildren(isMage = false) + listOf(
            BattleRule(
                id = uid(),
                name = "斗气 ≥ 150% 开启灵动架势",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerSpiritActive(negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150),
                ),
                actions = listOf(RuleAction.BasicAction("spirit_on")),
            ),
            BattleRule(
                id = uid(),
                name = "6怪 + 斗气≥225% + 灵动：轨道友谊炮",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.EnemyCountCompare(CompareOp.GTE, 6),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 225),
                    RuleCondition.PlayerSpiritActive(negated = false),
                ),
                actions = listOf(RuleAction.CastSkill("Orbital Friendship Cannon", targetFilter = attackTargetFilter)),
            ),
            BattleRule(
                id = uid(),
                name = "精英目标无陷危时补陷危",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetIsElite(),
                    RuleCondition.TargetHasEffect("Imperiled", negated = true),
                ),
                actions = listOf(
                    RuleAction.CastSkill(
                        skillQuery = "Imperil",
                        targetFilter = null,
                    ),
                ),
            ),
            BattleRule(
                id = uid(),
                name = "流血斩杀：仁慈打击",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetHasEffect("Bleeding Wound"),
                    RuleCondition.TargetHpCompare(CompareOp.LTE, 22),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 112),
                ),
                actions = listOf(RuleAction.CastSkill("Merciful Blow", targetFilter = attackTargetFilter)),
            ),
            BattleRule(
                id = uid(),
                name = "眩晕爆发：致命打击",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetHasEffect("Stunned"),
                    RuleCondition.TargetHpCompare(CompareOp.GTE, 5),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 62),
                ),
                actions = listOf(RuleAction.CastSkill("Vital Strike", targetFilter = attackTargetFilter)),
            ),
        ),
        actions = listOf(
            RuleAction.BasicAction(
                mode = "attack",
                targetFilter = attackTargetFilter,
            ),
        ),
    )

    /** 双手 / 开荒物理循环（1–310 大锤/双手武器通用）。 */
    private fun buildTwoHandedRotationRule(
        ruleName: String,
        attackTargetFilter: RuleTargetFilter?,
    ): BattleRule = BattleRule(
        id = uid(),
        name = ruleName,
        enabled = true,
        logic = ConditionLogic.ALL,
        conditions = listOf(RuleCondition.WeaponCategoryIs("TWO_HANDED")),
        childRules = buildChannelingBuffChildren(isMage = false) + listOf(
            BattleRule(
                id = uid(),
                name = "斗气 ≥ 150% 开启灵动架势",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerSpiritActive(negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150),
                ),
                actions = listOf(RuleAction.BasicAction("spirit_on")),
            ),
            BattleRule(
                id = uid(),
                name = "6怪 + 斗气≥225% + 灵动：轨道友谊炮",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.EnemyCountCompare(CompareOp.GTE, 6),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 225),
                    RuleCondition.PlayerSpiritActive(negated = false),
                ),
                actions = listOf(RuleAction.CastSkill("Orbital Friendship Cannon", targetFilter = attackTargetFilter)),
            ),
            BattleRule(
                id = uid(),
                name = "精英目标无陷危时补陷危",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetIsElite(),
                    RuleCondition.TargetHasEffect("Imperiled", negated = true),
                ),
                actions = listOf(RuleAction.CastSkill("Imperil", targetFilter = null)),
            ),
        ),
        actions = listOf(
            RuleAction.BasicAction(
                mode = "attack",
                targetFilter = attackTargetFilter,
            ),
        ),
    )

    /** 物理二天循环（主副手单手武器：常驻灵动 + 精英补陷危 + 锁定最高血量目标平 A 吃满流血）。 */
    private fun buildNitenRotationRule(ruleName: String): BattleRule = BattleRule(
        id = uid(),
        name = ruleName,
        enabled = true,
        logic = ConditionLogic.ALL,
        conditions = listOf(
            RuleCondition.WeaponCategoryIs("ONE_HANDED"),
            RuleCondition.OffHandCategoryIs("ONE_HANDED"),
        ),
        childRules = buildChannelingBuffChildren(isMage = false) + listOf(
            BattleRule(
                id = uid(),
                name = "斗气 ≥ 150% 常驻灵动架势",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerSpiritActive(negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150),
                ),
                actions = listOf(RuleAction.BasicAction("spirit_on")),
            ),
            BattleRule(
                id = uid(),
                name = "精英目标无陷危时补陷危",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetIsElite(),
                    RuleCondition.TargetHasEffect("Imperiled", negated = true),
                ),
                actions = listOf(RuleAction.CastSkill("Imperil", targetFilter = null)),
            ),
        ),
        actions = listOf(
            RuleAction.BasicAction(
                mode = "attack",
                targetFilter = RuleTargetFilter.HighestHp,
            ),
        ),
    )

    /**
     * 半自动单轮循环预制件：
     * - 根节点「循环判断（本轮）」：存活怪数 > 0，换轮或手动操作自动停止；
     * - 内置通用安全续航（宝石/药水/治疗/三饮剂，绝不烧秘药）；
     * - 主手法杖：引导续奥术集中/细胞活化 → 精英补陷危 → 多怪 T3→T2→T1 / 单怪 T1 省蓝；
     * - 非法杖（单手/双手）：引导续觅心者/细胞活化 → OC≥150%灵动 → 6怪OFC → 精英陷危 → 仁慈/致命打击 → 普攻最低血。
     */
    private fun buildSemiAutoRoundPreset(
        ruleName: String,
        buttonLabel: String,
        includeMage: Boolean,
        includeMelee: Boolean,
    ): BattleRule {
        val mageTargetFilter = RuleTargetFilter.ByPosition(index = 2, reverse = false)
        val children = mutableListOf<BattleRule>()
        children += BattleRule(
            id = uid(),
            name = "通用安全续航（不烧秘药）",
            enabled = true,
            logic = ConditionLogic.ALL,
            childRules = buildSafeSustainChildren(),
        )
        if (includeMage) {
            children += buildStaffRotationRule(
                ruleName = "法杖通用循环（六系）",
                targetFilter = mageTargetFilter,
            )
        }
        if (includeMelee) {
            children += buildMeleeRotationRule(
                ruleName = "近战物理通用循环",
                attackTargetFilter = RuleTargetFilter.LowestHp,
                requireNonStaff = includeMage,
            )
        }
        return BattleRule(
            id = uid(),
            name = ruleName,
            enabled = true,
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buttonLabel = buttonLabel,
            buttonGestureMode = ButtonGestureMode.TAP_COUNT,
            buttonTapCount = 1,
            repeatInRound = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(
                RuleCondition.EnemyCountCompare(CompareOp.GT, 0),
            ),
            childRules = children,
        )
    }

    /**
     * 快捷按钮模板：三长效饮剂 + 按法杖元素前缀自动补对应魔药。
     * 完整展示「振动 → 若主手是法杖则按前缀补对应魔药 → 同时使用生命/法力/灵力饮剂」的按钮条件树。
     */
    fun buildSmartDraughtsAndInfusionPreset(): BattleRule {
        val infusionBranches = listOf(
            Triple("疾风", "Tempestuous", "Infusion of Storms"),
            Triple("灼热", "Fiery", "Infusion of Flames"),
            Triple("极寒", "Arctic", "Infusion of Frost"),
            Triple("闪电", "Shocking", "Infusion of Lightning"),
            Triple("神圣", "Hallowed", "Infusion of Divinity"),
            Triple("恶魔", "Demonic", "Infusion of Darkness"),
        ).map { (zhPrefix, enPrefix, infusionItem) ->
            BattleRule(
                id = uid(),
                name = "${zhPrefix}法杖补魔药",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.WeaponPrefixIs(enPrefix)),
                actions = listOf(
                    RuleAction.UseItemsBatch(
                        itemQueries = listOf(infusionItem),
                        skipIfBuffActive = true,
                    ),
                ),
            )
        }
        return BattleRule(
            id = uid(),
            name = "三长效 + 法师魔药",
            enabled = true,
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buttonLabel = "三长效+魔药",
            buttonGestureMode = ButtonGestureMode.TAP_COUNT,
            buttonTapCount = 1,
            buttonHoldSeconds = 1.5f,
            logic = ConditionLogic.ALL,
            conditions = emptyList(),
            childRules = listOf(
                BattleRule(
                    id = uid(),
                    name = "法杖自动补对应魔药",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(RuleCondition.WeaponCategoryIs("法杖")),
                    childRules = infusionBranches,
                ),
            ),
            actions = listOf(
                RuleAction.Vibrate(durationMs = 120, amplitude = 160),
                RuleAction.UseItemsBatch(
                    itemQueries = listOf("Health Draught", "Mana Draught", "Spirit Draught"),
                    skipIfBuffActive = true,
                ),
            ),
        )
    }
}
