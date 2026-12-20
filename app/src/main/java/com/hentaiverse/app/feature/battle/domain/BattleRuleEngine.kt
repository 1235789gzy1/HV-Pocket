package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.Spell
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import com.hentaiverse.app.feature.character.data.WeaponCategory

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
        "regeneration" to setOf("regeneration", "生命恢复", "生命饮剂"),
        "replenishment" to setOf("replenishment", "魔力恢复", "魔力饮剂", "法力饮剂"),
        "refreshment" to setOf("refreshment", "灵力恢复", "灵力饮剂"),
        "haste" to setOf("haste", "hastened", "加速"),
        "shadow veil" to setOf("shadow veil", "影纱"),
        "heartseeker" to setOf("heartseeker", "觅心"),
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
        "stunned" to setOf("stunned", "stun", "眩晕", "昏迷"),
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
                val enemy = context.selectedEnemy ?: return false
                hasMatchingEffect(enemy.effects, condition.effectName)
            }
            is RuleCondition.TargetHpCompare -> {
                val enemy = context.selectedEnemy ?: return false
                condition.op.evaluate(enemy.hpPercent, condition.percent)
            }
            is RuleCondition.TargetIsElite -> {
                context.selectedEnemy?.isElite == true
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
                val enemy = context.selectedEnemy ?: return false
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
                val q = condition.nameQuery.trim()
                q.isNotEmpty() && (context.selectedEnemy?.name?.contains(q, ignoreCase = true) == true)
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
                val target = context.selectedEnemy ?: context.allEnemies.firstOrNull { it.hpPercent > 0 }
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
        val readyPredicate: (com.hentaiverse.app.feature.battle.data.BattleItem) -> Boolean = { item ->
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
        return ready.firstOrNull { q -> candidateNames.any { cand -> matchesSkillNameExact(q.name, cand) } }
            ?: ready.firstOrNull { q -> candidateNames.any { cand -> matchesSkillName(q.name, cand) } }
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
        return ready.firstOrNull { s -> candidateNames.any { cand -> matchesSkillNameExact(s.name, cand) } }
            ?: ready.firstOrNull { s -> candidateNames.any { cand -> matchesSkillName(s.name, cand) } }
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
        val category: String,
        val summary: String,
        val triggerKind: RuleTriggerKind,
        val buildRule: () -> BattleRule,
    )

    private fun uid(): String = java.util.UUID.randomUUID().toString()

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
            category = "安全防护",
            summary = "生命值低于 30% 时弹窗警告并暂停长按连击，防止意外暴毙",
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
            title = "JPX 完整保命与续航（SP/HP/MP + 饮剂）",
            category = "安全防护",
            summary = "复刻实战保命线：SP≤90/50/40%、HP宝石+≤40%、MP≤80/40/10% 逐级吃宝石/药水/秘药（耗尽停循环弹窗），非遭遇战自动补三长效饮剂",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "JPX 完整保命与续航",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    childRules = buildJpxSustainChildren(towerMode = false),
                )
            },
        ),

        // ── 流派循环（点击怪物） ────────────────────────────────────────────
        RulePresetTemplate(
            id = "tpl_elemental_mage",
            title = "法杖通用循环（六系法术 + 引导补Buff + 省蓝）",
            category = "流派循环",
            summary = "主手法杖：引导期提前续奥术集中/细胞活化 → 群补陷危 → 按法杖前缀自动放火/冰/电/风/圣/暗 T3→T2→T1，单怪低蓝普攻省蓝",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildJpxStaffRule(
                    ruleName = "法杖通用循环",
                    targetFilter = null,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_melee_basic",
            title = "单手 / 近战通用循环（灵动 + OFC + 陷危 + 战技）",
            category = "流派循环",
            summary = "非法杖：引导期补寻心/细胞活化 → OC≥150%开灵动 → 6怪+OC≥225%放轨道友谊炮 → 补陷危 → 仁慈/致命打击 → 普攻",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                buildJpxMeleeRule(
                    ruleName = "单手 / 近战通用循环",
                    attackTargetFilter = null,
                    requireNonStaff = true,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_melee_tower",
            title = "单手爬塔专用循环（高SP线 + 睡眠/虚弱/沉默控场）",
            category = "流派循环",
            summary = "仅塔楼生效：SP≤60%高保命线 → 睡眠/第10回合虚弱/第15回合沉默/陷危控场 → OC≥150%灵动 → 仁慈/致命打击 → 普攻",
            triggerKind = RuleTriggerKind.ENEMY_TAP,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "单手爬塔专用循环",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.BattleTypeIs("塔楼"),
                        RuleCondition.WeaponCategoryIs("STAFF", negated = true),
                    ),
                    childRules = buildJpxSustainChildren(towerMode = true) +
                        buildJpxBuffChildren(isMage = false) +
                        listOf(
                            BattleRule(
                                id = uid(),
                                name = "控场：补睡眠",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.AllEnemiesHaveEffect("睡眠", negated = true),
                                    RuleCondition.EnemyCountCompare(CompareOp.GTE, 2),
                                ),
                                actions = listOf(
                                    RuleAction.CastSkill(
                                        skillQuery = "Sleep",
                                        targetFilter = RuleTargetFilter.ByEffect("睡眠", negated = true),
                                    ),
                                ),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "第10回合起补虚弱",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.RoundCompare(CompareOp.GTE, 10),
                                    RuleCondition.AllEnemiesHaveEffect("虚弱", negated = true),
                                ),
                                actions = listOf(
                                    RuleAction.CastSkill(
                                        skillQuery = "Weaken",
                                        targetFilter = RuleTargetFilter.ByEffect("虚弱", negated = true),
                                    ),
                                ),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "第15回合起补沉默",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.RoundCompare(CompareOp.GTE, 15),
                                    RuleCondition.AllEnemiesHaveEffect("沉默", negated = true),
                                ),
                                actions = listOf(
                                    RuleAction.CastSkill(
                                        skillQuery = "Silence",
                                        targetFilter = RuleTargetFilter.ByEffect("沉默", negated = true),
                                    ),
                                ),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "补陷危",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.AllEnemiesHaveEffect("陷危", negated = true),
                                ),
                                actions = listOf(
                                    RuleAction.CastSkill(
                                        skillQuery = "Imperil",
                                        targetFilter = RuleTargetFilter.ByEffect("陷危", negated = true),
                                    ),
                                ),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "斗气 ≥ 150% 开启灵动架势",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.PlayerSpiritActive(negated = true),
                                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150),
                                ),
                                actions = listOf(RuleAction.BasicAction("spirit")),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "流血斩杀：仁慈打击",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.TargetHasEffect("流血"),
                                    RuleCondition.TargetHpCompare(CompareOp.LTE, 22),
                                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 112),
                                ),
                                actions = listOf(RuleAction.CastSkill("Merciful Blow")),
                            ),
                            BattleRule(
                                id = uid(),
                                name = "晕眩爆发：致命打击",
                                enabled = true,
                                logic = ConditionLogic.ALL,
                                conditions = listOf(
                                    RuleCondition.TargetHasEffect("晕眩"),
                                    RuleCondition.TargetHpCompare(CompareOp.GTE, 5),
                                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 62),
                                    RuleCondition.PlayerSpiritActive(negated = false),
                                ),
                                actions = listOf(RuleAction.CastSkill("Vital Strike")),
                            ),
                        ),
                    actions = listOf(RuleAction.BasicAction("attack")),
                )
            },
        ),

        // ── 半自动战斗（单轮循环预制件：综合 / 法师 / 战士） ────────────────
        RulePresetTemplate(
            id = "tpl_semiauto_hybrid",
            title = "综合半自动清本轮（法师 + 战士 · JPX实战版）",
            category = "半自动战斗",
            summary = "内置完整 SP/HP/MP 保命与非遭遇战饮剂；法杖自动引导补Buff+陷危+六系法术；近战自动灵动+OFC+陷危+仁慈/致命+普攻",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                buildSemiAutoRoundPreset(
                    ruleName = "综合半自动清本轮（法师+战士）",
                    buttonLabel = "⚡ 半自动",
                    includeMage = true,
                    includeMelee = true,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_semiauto_mage",
            title = "法师半自动清本轮（JPX实战版）",
            category = "半自动战斗",
            summary = "内置完整 SP/HP/MP 保命与非遭遇战饮剂；引导期补奥术集中/细胞活化 → 陷危 → 六系法术打第2怪，单怪低蓝普攻",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                buildSemiAutoRoundPreset(
                    ruleName = "法师半自动清本轮",
                    buttonLabel = "🔮 法师清轮",
                    includeMage = true,
                    includeMelee = false,
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_semiauto_warrior",
            title = "近战战士半自动清本轮（JPX实战版）",
            category = "半自动战斗",
            summary = "内置完整 SP/HP/MP 保命与非遭遇战饮剂；寻心/细胞活化 → OC≥150%灵动 → 6怪OFC → 陷危 → 仁慈/致命打击 → 普攻",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                buildSemiAutoRoundPreset(
                    ruleName = "近战战士半自动清本轮",
                    buttonLabel = "⚔️ 战士清轮",
                    includeMage = false,
                    includeMelee = true,
                )
            },
        ),

        // ── 战斗快捷按钮（合并原快捷宏） ────────────────────────────────────
        RulePresetTemplate(
            id = "tpl_btn_draughts_infusion",
            title = "三长效 + 法师魔药（快捷按钮）",
            category = "战斗快捷按钮",
            summary = "单击触发：振动 → 若主手是法杖按前缀自动补魔药 → 同时喝生命/法力/灵力饮剂（跳过已生效）",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = { buildSmartDraughtsAndInfusionPreset() },
        ),
        RulePresetTemplate(
            id = "tpl_btn_seq_heal",
            title = "紧急顺序治疗（快捷按钮）",
            category = "战斗快捷按钮",
            summary = "单击触发：依次尝试生命药水 → 治疗术 → 完全治疗术 → 生命秘药 → 终极秘药",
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
            category = "战斗快捷按钮",
            summary = "单击触发：同时使用加速、保护、影纱、吸收、生命卷轴（自动跳过已生效 Buff）",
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
            id = "tpl_btn_loop_clear_round",
            title = "单轮循环清怪（示例按钮）",
            category = "战斗快捷按钮",
            summary = "单击启动本轮循环：存活怪数 > 0 时持续普通攻击血量最低怪物，换轮自动停止重置（可自行改成法术循环）",
            triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
            buildRule = {
                BattleRule(
                    id = uid(),
                    name = "单轮循环清怪",
                    enabled = true,
                    triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
                    buttonLabel = "清完本轮",
                    buttonGestureMode = ButtonGestureMode.TAP_COUNT,
                    buttonTapCount = 1,
                    repeatInRound = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.EnemyCountCompare(CompareOp.GT, 0),
                    ),
                    actions = listOf(
                        RuleAction.BasicAction(
                            mode = "attack",
                            targetFilter = RuleTargetFilter.LowestHp,
                        ),
                    ),
                )
            },
        ),
        RulePresetTemplate(
            id = "tpl_btn_burst_hold",
            title = "双大卷轴爆发（长按防误触按钮）",
            category = "战斗快捷按钮",
            summary = "长按 1.5 秒触发防误触：振动 → 同时使用神之卷轴 + 化身卷轴",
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
     * 复刻实战 JPX 配置的 SP / HP / MP 逐级保命与非遭遇战三长效饮剂规则组。
     * @param towerMode 为 true 时采用爬塔保守 SP 线（≤60% 喝药/秘药/停循环），且饮剂不限战局类型。
     */
    private fun buildJpxSustainChildren(towerMode: Boolean): List<BattleRule> {
        val spPotionPct = if (towerMode) 60 else 50
        val spElixirPct = if (towerMode) 60 else 40
        val draughtExtraConds = if (towerMode) emptyList() else listOf(RuleCondition.BattleTypeIs("遭遇战", negated = true))
        return listOf(
            // ── SP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "灵力 ≤ 90% 吃灵力宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 90)),
                actions = listOf(RuleAction.UseItem("Spirit Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "灵力 ≤ ${spPotionPct}% 喝灵力药水",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, spPotionPct)),
                actions = listOf(RuleAction.UseItem("Spirit Potion")),
            ),
            BattleRule(
                id = uid(),
                name = "灵力 ≤ ${spElixirPct}% 喝终极/灵力秘药",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, spElixirPct)),
                actions = listOf(RuleAction.CastSequence(listOf("Last Elixir", "Spirit Elixir"))),
            ),
            BattleRule(
                id = uid(),
                name = "灵力 ≤ ${spElixirPct}% 无药停机警告",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, spElixirPct)),
                actions = listOf(
                    RuleAction.StopAllLoops("灵力过低且无法使用灵力秘药"),
                    RuleAction.GuiAlert(
                        title = "灵力过低警告",
                        message = "SP ≤ ${spElixirPct}% 且无法使用灵力秘药，已停止循环！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── HP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "有生命宝石立即使用",
                enabled = true,
                logic = ConditionLogic.ALL,
                actions = listOf(RuleAction.UseItem("Health Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "生命 ≤ 40% 依次治疗/喝药/秘药",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LTE, 40)),
                actions = listOf(
                    RuleAction.CastSequence(listOf("Cure", "Health Potion", "Full-Cure", "Health Elixir")),
                ),
            ),
            BattleRule(
                id = uid(),
                name = "生命 ≤ 40% 无药停机警告",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LTE, 40)),
                actions = listOf(
                    RuleAction.StopAllLoops("生命过低且无法使用生命秘药"),
                    RuleAction.GuiAlert(
                        title = "生命过低警告",
                        message = "HP ≤ 40% 且无法使用治疗与生命秘药，已停止循环！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── MP 续航与保命 ──
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 80% 吃魔力宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 80)),
                actions = listOf(RuleAction.UseItem("Mana Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 40% 喝魔力药水",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 40)),
                actions = listOf(RuleAction.UseItem("Mana Potion")),
            ),
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 10% 喝魔力秘药",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 10)),
                actions = listOf(RuleAction.UseItem("Mana Elixir")),
            ),
            BattleRule(
                id = uid(),
                name = "魔力 ≤ 10% 无药停机警告",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 10)),
                actions = listOf(
                    RuleAction.StopAllLoops("魔力过低且无法使用魔力秘药"),
                    RuleAction.GuiAlert(
                        title = "魔力过低警告",
                        message = "MP ≤ 10% 且无法使用魔力秘药，已停止循环！",
                        severity = GuiAlertSeverity.CRITICAL,
                    ),
                ),
            ),
            // ── 神秘宝石 & 三长效饮剂 ──
            BattleRule(
                id = uid(),
                name = "无引导时吃神秘宝石",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerHasEffect("引导", negated = true)),
                actions = listOf(RuleAction.UseItem("Mystic Gem")),
            ),
            BattleRule(
                id = uid(),
                name = "补生命饮剂（怪物 ≥ 4）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("生命再生", negated = true),
                    RuleCondition.EnemyCountCompare(CompareOp.GTE, 4),
                ) + draughtExtraConds,
                actions = listOf(RuleAction.UseItem("Health Draught")),
            ),
            BattleRule(
                id = uid(),
                name = "补法力饮剂（MP ≤ 85%）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("魔力回复", negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.LTE, 85),
                ) + draughtExtraConds,
                actions = listOf(RuleAction.UseItem("Mana Draught")),
            ),
            BattleRule(
                id = uid(),
                name = "补灵力饮剂（SP ≤ 90%）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("灵力回复", negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 90),
                ) + draughtExtraConds,
                actions = listOf(RuleAction.UseItem("Spirit Draught")),
            ),
        )
    }

    /** 引导期提前续核心 Buff（≤100T / ≤50T）+ 断档即补。 */
    private fun buildJpxBuffChildren(isMage: Boolean): List<BattleRule> {
        val coreSpell = if (isMage) "Arcane Focus" else "Heartseeker"
        val coreEffectZh = if (isMage) "奥术集中" else "寻心"
        return listOf(
            BattleRule(
                id = uid(),
                name = "引导期续$coreEffectZh（≤100T）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("引导"),
                    RuleCondition.PlayerEffectDurationCompare(coreEffectZh, CompareOp.LTE, 100),
                ),
                actions = listOf(RuleAction.CastSkill(coreSpell)),
            ),
            BattleRule(
                id = uid(),
                name = "引导期续细胞活化（≤50T）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerHasEffect("引导"),
                    RuleCondition.PlayerEffectDurationCompare("细胞活化", CompareOp.LTE, 50),
                ),
                actions = listOf(RuleAction.CastSkill("Regen")),
            ),
            BattleRule(
                id = uid(),
                name = "补$coreEffectZh（断档）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerHasEffect(coreEffectZh, negated = true)),
                actions = listOf(RuleAction.CastSkill(coreSpell)),
            ),
            BattleRule(
                id = uid(),
                name = "补细胞活化（断档）",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(RuleCondition.PlayerHasEffect("细胞活化", negated = true)),
                actions = listOf(RuleAction.CastSkill("Regen")),
            ),
        )
    }

    /** 复刻 JPX `Staff_General`：引导补 Buff + 群补陷危 + 六系法术 T3→T2→T1 + 单怪低蓝普攻省蓝。 */
    private fun buildJpxStaffRule(
        ruleName: String,
        targetFilter: RuleTargetFilter?,
    ): BattleRule {
        fun prefixBranch(name: String, prefix: String, spells: List<String>) = BattleRule(
            id = uid(),
            name = name,
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(RuleCondition.WeaponPrefixIs(prefix)),
            childRules = listOf(
                BattleRule(
                    id = uid(),
                    name = "多怪 (≥2) 释放法术",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(RuleCondition.EnemyCountCompare(CompareOp.GTE, 2)),
                    actions = listOf(RuleAction.CastSequence(spells, targetFilter = targetFilter)),
                ),
                BattleRule(
                    id = uid(),
                    name = "单怪且 MP ≥ 20% 释放法术",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.MP, CompareOp.GTE, 20)),
                    actions = listOf(RuleAction.CastSequence(spells, targetFilter = targetFilter)),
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
        return BattleRule(
            id = uid(),
            name = ruleName,
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(RuleCondition.WeaponCategoryIs("STAFF")),
            childRules = buildJpxBuffChildren(isMage = true) + listOf(
                BattleRule(
                    id = uid(),
                    name = "目标无陷危时补陷危",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.AllEnemiesHaveEffect("陷危", negated = true),
                        RuleCondition.PlayerHasEffect("引导", negated = true),
                    ),
                    actions = listOf(
                        RuleAction.CastSkill(
                            skillQuery = "Imperil",
                            targetFilter = RuleTargetFilter.ByEffect("陷危", negated = true),
                        ),
                    ),
                ),
                prefixBranch("灼热法杖（火系）", "Fiery", listOf("Flames of Loki", "Inferno", "Fiery Blast")),
                prefixBranch("极寒法杖（冰系）", "Arctic", listOf("Fimbulvetr", "Blizzard", "Freeze")),
                prefixBranch("闪电法杖（电系）", "Shocking", listOf("Wrath of Thor", "Chained Lightning", "Shockblast")),
                prefixBranch("疾风法杖（风系）", "Tempestuous", listOf("Storms of Njord", "Downburst", "Gale")),
                prefixBranch("神圣法杖（圣系）", "Hallowed", listOf("Paradise Lost", "Banishment", "Smite")),
                prefixBranch("恶魔法杖（暗系）", "Demonic", listOf("Ragnarok", "Disintegrate", "Corruption")),
            ),
        )
    }

    /** 复刻 JPX `OneHanded_General`：寻心/细胞活化 + OC≥150%灵动 + 6怪OFC + 陷危 + 仁慈/致命打击 + 普攻。 */
    private fun buildJpxMeleeRule(
        ruleName: String,
        attackTargetFilter: RuleTargetFilter?,
        requireNonStaff: Boolean,
    ): BattleRule = BattleRule(
        id = uid(),
        name = ruleName,
        enabled = true,
        logic = ConditionLogic.ALL,
        conditions = if (requireNonStaff) listOf(RuleCondition.WeaponCategoryIs("STAFF", negated = true)) else emptyList(),
        childRules = buildJpxBuffChildren(isMage = false) + listOf(
            BattleRule(
                id = uid(),
                name = "斗气 ≥ 150% 开启灵动架势",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.PlayerSpiritActive(negated = true),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150),
                ),
                actions = listOf(RuleAction.BasicAction("spirit")),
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
                name = "补陷危",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.AllEnemiesHaveEffect("陷危", negated = true),
                ),
                actions = listOf(
                    RuleAction.CastSkill(
                        skillQuery = "Imperil",
                        targetFilter = RuleTargetFilter.ByEffect("陷危", negated = true),
                    ),
                ),
            ),
            BattleRule(
                id = uid(),
                name = "流血斩杀：仁慈打击",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetHasEffect("流血"),
                    RuleCondition.TargetHpCompare(CompareOp.LTE, 22),
                    RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 112),
                ),
                actions = listOf(RuleAction.CastSkill("Merciful Blow", targetFilter = attackTargetFilter)),
            ),
            BattleRule(
                id = uid(),
                name = "晕眩爆发：致命打击",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = listOf(
                    RuleCondition.TargetHasEffect("晕眩"),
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

    /**
     * 半自动单轮循环预制件（基于实战 JPX 配置升级）：
     * - 根节点「循环判断（本轮）」：存活怪数 > 0，换轮或手动操作自动停止；
     * - 内置完整 SP / HP / MP 逐级保命与非遭遇战三长效饮剂；
     * - 主手法杖：引导期补奥术集中/细胞活化 → 群补陷危 → 六系法术打第 2 怪，单怪低蓝普攻；
     * - 非法杖（单手/双手）：引导期补寻心/细胞活化 → OC≥150%灵动 → 6怪OFC → 陷危 → 仁慈/致命打击 → 普攻最低血。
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
            name = "JPX 完整保命与续航",
            enabled = true,
            logic = ConditionLogic.ALL,
            childRules = buildJpxSustainChildren(towerMode = false),
        )
        if (includeMage) {
            children += buildJpxStaffRule(
                ruleName = "法杖通用循环（六系）",
                targetFilter = mageTargetFilter,
            )
        }
        if (includeMelee) {
            children += buildJpxMeleeRule(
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
