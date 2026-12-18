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
        "infused storm" to setOf("infused storm", "infusion of storms", "暴风环绕"),
        "infused divinity" to setOf("infused divinity", "infusion of divinity", "神圣附体"),
        "infused darkness" to setOf("infused darkness", "infusion of darkness", "黑暗笼罩"),
        // 装备触发效果：中英两种常见译名都要能命中规则条件
        "ether tap" to setOf("ether tap", "ethertap", "魔力回流", "以太汲取"),
        "bleeding wound" to setOf("bleeding wound", "bleeding", "流血", "流血伤口"),
        "stunned" to setOf("stunned", "stun", "眩晕", "昏迷"),
        "penetrated armor" to setOf("penetrated armor", "破甲"),
        "drained" to setOf("drained", "drain", "枯竭"),
        "coalesced mana" to setOf("coalesced mana", "魔力合流"),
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
                    resolveSpellBook(condition.skillQuery, context) != null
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
            name = "法师默认触发器",
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(
                RuleCondition.WeaponCategoryIs("STAFF"),
            ),
            childRules = listOf(
                BattleRule(
                    id = "preset_mage_channeling_buffs",
                    name = "引导期补增益",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.PlayerHasEffect("引导"),
                    ),
                    childRules = listOf(
                        BattleRule(
                            id = "preset_mage_arcane_focus",
                            name = "补奥术集中",
                            enabled = true,
                            logic = ConditionLogic.ALL,
                            conditions = listOf(
                                RuleCondition.PlayerEffectDurationCompare("奥术集中", CompareOp.LTE, 40),
                            ),
                            action = RuleAction.CastSkill("Arcane Focus"),
                        ),
                        BattleRule(
                            id = "preset_mage_regen",
                            name = "补再生",
                            enabled = true,
                            logic = ConditionLogic.ALL,
                            conditions = listOf(
                                RuleCondition.PlayerEffectDurationCompare("细胞活化", CompareOp.LTE, 30),
                            ),
                            action = RuleAction.CastSkill("Regen"),
                        ),
                    ),
                    action = null,
                ),
                BattleRule(
                    id = "preset_mage_imperil",
                    name = "目标无陷危时补陷危",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.AllEnemiesHaveEffect("陷危", negated = true),
                        RuleCondition.PlayerHasEffect("引导", negated = true),
                    ),
                    action = RuleAction.CastSkill(
                        skillQuery = "Imperil",
                        targetFilter = RuleTargetFilter.ByEffect("陷危", negated = true),
                    ),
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
            ),
            action = null,
        ),
    )
}
