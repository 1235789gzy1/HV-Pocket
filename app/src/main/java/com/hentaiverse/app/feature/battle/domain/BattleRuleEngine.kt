package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.Spell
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
        "regen" to setOf("regen", "regeneration", "再生"),
        "haste" to setOf("haste", "hastened", "加速"),
        "shadow veil" to setOf("shadow veil", "影纱"),
        "heartseeker" to setOf("heartseeker", "觅心"),
        "channeling" to setOf("channeling", "引导"),
        "protection" to setOf("protection", "保护"),
        "spirit shield" to setOf("spirit shield", "灵力护盾"),
        // 装备触发效果：中英两种常见译名都要能命中规则条件
        "ether tap" to setOf("ether tap", "ethertap", "魔力回流", "以太汲取"),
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
            if (!rule.enabled) continue
            val decisions = evaluateRuleAll(rule, context)
            if (decisions.isNotEmpty()) return decisions
        }
        return emptyList()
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
        return rule.effectiveActions.mapNotNull { action -> resolveAction(rule.name, action, context) }
    }

    internal fun matchesConditions(
        conditions: List<RuleCondition>,
        logic: ConditionLogic,
        context: BattleRuleContext,
    ): Boolean {
        if (conditions.isEmpty()) return true
        return when (logic) {
            ConditionLogic.ALL -> conditions.all { evaluateCondition(it, context) }
            ConditionLogic.ANY -> conditions.any { evaluateCondition(it, context) }
        }
    }

    internal fun evaluateCondition(condition: RuleCondition, context: BattleRuleContext): Boolean {
        val raw = when (condition) {
            is RuleCondition.WeaponCategoryIs -> {
                val expected = WeaponCategory.fromQuery(condition.category)
                expected != null && context.equippedWeapon.category == expected
            }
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
            is RuleCondition.OffHandCategoryIs -> {
                val expected = WeaponCategory.fromQuery(condition.category)
                expected != null && context.equippedOffHand.category == expected
            }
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
            is RuleCondition.EnemyCountCompare -> condition.op.evaluate(context.allEnemies.size, condition.count)
            is RuleCondition.SkillReady -> resolveSkillReady(condition.skillQuery, context) != null
            is RuleCondition.AllEnemiesHaveEffect -> {
                val alive = context.allEnemies.filter { it.hpPercent > 0 }
                alive.isNotEmpty() && alive.all { hasMatchingEffect(it.effects, condition.effectName) }
            }
            is RuleCondition.PlayerEffectDurationCompare -> {
                val eff = findMatchingEffect(context.playerEffects, condition.effectName)
                val dur = eff?.durationTurns
                dur != null && condition.op.evaluate(dur, condition.turns)
            }
            is RuleCondition.TargetEffectDurationCompare -> {
                val enemy = context.selectedEnemy ?: return false
                val eff = findMatchingEffect(enemy.effects, condition.effectName)
                val dur = eff?.durationTurns
                dur != null && condition.op.evaluate(dur, condition.turns)
            }
        }
        return if (condition.negated) !raw else raw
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
        is RuleAction.BasicAction -> {
            BattleRuleDecision.RunBasicAction(
                ruleName = ruleName,
                mode = action.mode,
                target = context.selectedEnemy ?: context.allEnemies.firstOrNull(),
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
        return context.quickSkills.firstOrNull { q ->
            q.skillId > 0 &&
                q.isAvailable &&
                (q.cooldownTurns == null || q.cooldownTurns <= 0) &&
                candidateNames.any { cand -> matchesSkillName(q.name, cand) }
        }
    }

    private fun resolveSpellBook(skillQuery: String, context: BattleRuleContext): Spell? {
        val candidateNames = expandSkillQuery(skillQuery, context)
        val unavailableQuickIds = context.quickSkills
            .filter { it.skillId > 0 && (!it.isAvailable || (it.cooldownTurns != null && it.cooldownTurns > 0)) }
            .map { it.skillId }
            .toSet()
        return context.spells.firstOrNull { spell ->
            spell.skillId > 0 &&
                spell.isAvailable &&
                spell.skillId !in unavailableQuickIds &&
                candidateNames.any { cand -> matchesSkillName(spell.name, cand) }
        }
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
        val aliasGroup = EFFECT_ALIASES.values.firstOrNull { q in it }
        return effects.firstOrNull { eff ->
            val en = eff.name.trim().lowercase()
            val zh = BattleLogTranslator.displayEffectName(eff.name, "zh").trim().lowercase()
            if (en == q || zh == q || en.contains(q) || zh.contains(q)) return@firstOrNull true
            if (aliasGroup != null && (en in aliasGroup || zh in aliasGroup)) return@firstOrNull true
            false
        }
    }

    private fun hasMatchingEffect(effects: List<BattleEffect>, query: String): Boolean =
        findMatchingEffect(effects, query) != null

    private fun matchesSkillName(actualEn: String, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        val zh = BattleLogTranslator.displayEffectName(actualEn, "zh").trim().lowercase()
        return en == q || zh == q || en.contains(q) || zh.contains(q)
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

    /** 开箱即用的默认预设规则（低血量弹窗 + 四系元素法师通用循环：主手法杖 -> 补陷危 -> 按前缀顺序放 T3→T2→T1）。 */
    fun defaultPresets(): List<BattleRule> = listOf(
        BattleRule(
            id = "preset_low_hp_alert",
            name = "低血量弹窗提醒 (HP < 30%)",
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(
                RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LT, 30),
            ),
            action = RuleAction.GuiAlert(
                title = "血量过低警告",
                message = "当前生命值低于 30%，请及时使用回复道具或治疗法术！",
                severity = GuiAlertSeverity.CRITICAL,
            ),
        ),
        BattleRule(
            id = "preset_elemental_mage_rotation",
            name = "四系元素法师：先陷危再按前缀 T3→T2→T1",
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(
                RuleCondition.WeaponCategoryIs("STAFF"),
            ),
            childRules = listOf(
                BattleRule(
                    id = "preset_mage_imperil",
                    name = "目标无陷危时补陷危",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.TargetHasEffect("Imperiled", negated = true),
                    ),
                    action = RuleAction.CastSkill("Imperil"),
                ),
                BattleRule(
                    id = "preset_mage_wind",
                    name = "疾风法杖（风系）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.WeaponPrefixIs("Tempestuous"),
                    ),
                    action = RuleAction.CastSequence(listOf("Storms of Njord", "Downburst", "Gale")),
                ),
                BattleRule(
                    id = "preset_mage_fire",
                    name = "灼热法杖（火系）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.WeaponPrefixIs("Fiery"),
                    ),
                    action = RuleAction.CastSequence(listOf("Flames of Loki", "Inferno", "Fiery Blast")),
                ),
                BattleRule(
                    id = "preset_mage_cold",
                    name = "极寒法杖（冰系）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.WeaponPrefixIs("Arctic"),
                    ),
                    action = RuleAction.CastSequence(listOf("Fimbulvetr", "Blizzard", "Freeze")),
                ),
                BattleRule(
                    id = "preset_mage_elec",
                    name = "闪电法杖（电系）",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.WeaponPrefixIs("Shocking"),
                    ),
                    action = RuleAction.CastSequence(listOf("Wrath of Thor", "Chained Lightning", "Shockblast")),
                ),
            ),
            action = null,
        ),
    )
}
