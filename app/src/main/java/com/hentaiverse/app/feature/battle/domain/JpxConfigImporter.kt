package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID
import kotlin.math.roundToInt

/** JPX 配置中单个流派（如 OneHanded_General）的摘要信息，用于导入勾选弹窗。 */
data class JpxModeSummary(
    val modeKey: String,
    val displayName: String,
    val supportCount: Int,
    val attackCount: Int,
) {
    val totalCount: Int get() = supportCount + attackCount
}

/** JPX 配置转换结果与兼容报告。 */
data class JpxImportResult(
    val rules: List<BattleRule>,
    val importedModes: List<String>,
    val convertedChildRules: Int,
    val disabledForSafetyCount: Int,
    val skippedEntries: Int,
    val skippedConditionCounts: Map<String, Int>,
    val warnings: List<String>,
) {
    /** 生成适合弹窗展示的中文转换报告。 */
    fun buildSummaryText(): String = buildString {
        append("已转换 ${rules.size} 个流派（共 $convertedChildRules 条子规则）")
        if (importedModes.isNotEmpty()) {
            append("\n流派：${importedModes.joinToString("、")}")
        }
        if (disabledForSafetyCount > 0) {
            append("\n• 有 $disabledForSafetyCount 条规则因原条件全部为 JPX 专属字段，已自动禁用以防误触发（可进入编辑自行补充条件后启用）。")
        }
        if (skippedEntries > 0) {
            append("\n• 已跳过 $skippedEntries 条选怪优先级（target）条目（本应用在动作积木内直接设置选怪目标）。")
        }
        if (skippedConditionCounts.isNotEmpty()) {
            val top = skippedConditionCounts.entries
                .sortedByDescending { it.value }
                .joinToString("、") { (k, v) -> "${describeConditionKey(k)}×$v" }
            append("\n• 以下 JPX 专属条件暂未映射已跳过：$top")
        }
        warnings.forEach { w ->
            append("\n• $w")
        }
    }

    companion object {
        private fun describeConditionKey(key: String): String = when (key) {
            "tTypes" -> "怪物分级(tTypes)"
            "floor" -> "塔层(floor)"
            "battleTypes" -> "战斗类型(battleTypes)"
            "world" -> "世界(world)"
            "tDaysSinceUpdate" -> "图鉴天数(tDaysSinceUpdate)"
            "pActionCounts" -> "动作次数(pActionCounts)"
            "activeBosses" -> "存活Boss数(activeBosses)"
            "defeatedMonsters" -> "已击杀数(defeatedMonsters)"
            else -> key
        }
    }
}

/**
 * JPX 战斗配置文件（`cfgBattle_Persistent.txt` / `cfgBattle_Isekai.txt` 或单流派 JSON）
 * 解析与转换器：将 JPX 的 `supports` + `attacks` 规则转换为本应用的可视化积木规则树。
 */
object JpxConfigImporter {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** 快速判断一段 JSON 文本是否为 JPX 战斗配置文件。 */
    fun isJpxConfig(raw: String): Boolean {
        val root = parseObject(raw) ?: return false
        if (isModeObject(root)) return true
        if ("battleVersion" in root) return true
        return root.values.any { it is JsonObject && isModeObject(it) }
    }

    /** 扫描 JPX 配置中的所有非空流派，供用户勾选导入。 */
    fun inspectModes(raw: String): Result<List<JpxModeSummary>> = runCatching {
        val root = parseObject(raw) ?: error("不是有效的 JSON 对象")
        val modes = extractModeMap(root)
        require(modes.isNotEmpty()) { "未在配置中找到包含规则的 JPX 流派" }
        modes.map { (key, obj) ->
            val rulesArr = obj["rules"] as? JsonArray
            val supports = if (rulesArr != null) {
                rulesArr.count { (it as? JsonObject)?.string("type") in setOf("item", "itemInstant", "itemDuration", "spellSupport", "spellInstant", "spellDuration", "stop") }
            } else {
                (obj["supports"] as? JsonArray)?.size ?: 0
            }
            val attacks = if (rulesArr != null) {
                rulesArr.size - supports
            } else {
                (obj["attacks"] as? JsonArray)?.size ?: 0
            }
            JpxModeSummary(
                modeKey = key,
                displayName = formatModeDisplayName(key),
                supportCount = supports,
                attackCount = attacks,
            )
        }
    }

    /**
     * 将 JPX 配置转换为本应用的 [BattleRule] 列表。
     * @param selectedModeKeys 指定要导入的流派键；为 null 时导入全部非空流派。
     */
    fun convert(
        raw: String,
        selectedModeKeys: Set<String>? = null,
    ): Result<JpxImportResult> = runCatching {
        val root = parseObject(raw) ?: error("不是有效的 JSON 对象")
        val allModes = extractModeMap(root)
        require(allModes.isNotEmpty()) { "未在配置中找到包含规则的 JPX 流派" }

        val targetModes = if (selectedModeKeys == null) {
            allModes
        } else {
            allModes.filterKeys { it in selectedModeKeys }
        }
        require(targetModes.isNotEmpty()) { "请至少选择一个流派进行导入" }

        val skippedConditionCounts = LinkedHashMap<String, Int>()
        val warnings = mutableListOf<String>()
        val rules = mutableListOf<BattleRule>()
        val importedModeNames = mutableListOf<String>()
        var totalChildRules = 0
        var disabledForSafety = 0
        var skippedEntries = 0

        // 检测同一武器是否同时导入了 General 与 Tower，避免非爬塔时冲突
        val selectedPrefixesWithGeneral = targetModes.keys
            .filter { it.endsWith("_General", ignoreCase = true) }
            .map { it.substringBeforeLast("_").lowercase() }
            .toSet()

        for ((modeKey, modeObj) in targetModes) {
            val childRules = mutableListOf<BattleRule>()
            val mergedRules = modeObj["rules"] as? JsonArray
            val supports = if (mergedRules != null) JsonArray(emptyList()) else (modeObj["supports"] as? JsonArray ?: JsonArray(emptyList()))
            val attacks = mergedRules ?: (modeObj["attacks"] as? JsonArray ?: JsonArray(emptyList()))

            for (entry in supports) {
                val obj = entry as? JsonObject ?: continue
                when (val converted = convertEntry(obj, isSupport = true, skippedConditionCounts)) {
                    is EntryConversion.Rule -> {
                        if (converted.disabledForSafety) disabledForSafety++
                        childRules += converted.rule
                    }
                    EntryConversion.SkippedTarget -> skippedEntries++
                    EntryConversion.Ignored -> Unit
                }
            }
            var activeTargetFilter: RuleTargetFilter.PriorityChain? = null
            val pendingTargetTiers = mutableListOf<TargetPriorityTier>()
            var lastWasTarget = false

            for (entry in attacks) {
                val obj = entry as? JsonObject ?: continue
                if (obj.string("type") == "target") {
                    val tier = parseTargetPriorityTier(obj)
                    if (tier != null) {
                        if (!lastWasTarget) pendingTargetTiers.clear()
                        pendingTargetTiers += tier
                        lastWasTarget = true
                        val hasMeaningful = pendingTargetTiers.any {
                            !it.nameQuery.isNullOrBlank() || it.requireElite ||
                                it.requiredEffects.isNotEmpty() || it.ignoredEffects.isNotEmpty() ||
                                it.reverse || it.sortMode != TargetSortMode.TOP_DOWN ||
                                it.minSlot != null || it.maxSlot != null
                        }
                        activeTargetFilter = if (hasMeaningful) {
                            RuleTargetFilter.PriorityChain(pendingTargetTiers.toList())
                        } else {
                            null
                        }
                    } else {
                        skippedEntries++
                    }
                    continue
                }
                lastWasTarget = false
                val isSupportInMerged = mergedRules != null &&
                    obj.string("type") in setOf("item", "itemInstant", "itemDuration", "spellSupport", "spellInstant", "spellDuration", "stop")
                when (val converted = convertEntry(obj, isSupport = isSupportInMerged, skippedConditionCounts, activeTargetFilter)) {
                    is EntryConversion.Rule -> {
                        if (converted.disabledForSafety) disabledForSafety++
                        childRules += converted.rule
                    }
                    EntryConversion.SkippedTarget -> skippedEntries++
                    EntryConversion.Ignored -> Unit
                }
            }

            // 转换 JPX / JPX-PLUS 自定义按键组 kb_* -> 本应用快捷按钮规则 (CUSTOM_BUTTON)
            for ((k, v) in modeObj) {
                if (!k.startsWith("kb_")) continue
                val kbArr = v as? JsonArray ?: continue
                if (kbArr.isEmpty()) continue
                val kbChildren = mutableListOf<BattleRule>()
                var kbTargetFilter: RuleTargetFilter.PriorityChain? = null
                val kbTiers = mutableListOf<TargetPriorityTier>()
                var kbLastTarget = false
                for (entry in kbArr) {
                    val obj = entry as? JsonObject ?: continue
                    if (obj.string("type") == "target") {
                        val tier = parseTargetPriorityTier(obj)
                        if (tier != null) {
                            if (!kbLastTarget) kbTiers.clear()
                            kbTiers += tier
                            kbLastTarget = true
                            kbTargetFilter = RuleTargetFilter.PriorityChain(kbTiers.toList())
                        }
                        continue
                    }
                    kbLastTarget = false
                    when (val converted = convertEntry(obj, isSupport = false, skippedConditionCounts, kbTargetFilter)) {
                        is EntryConversion.Rule -> {
                            if (converted.disabledForSafety) disabledForSafety++
                            kbChildren += converted.rule
                        }
                        else -> Unit
                    }
                }
                if (kbChildren.isNotEmpty()) {
                    val comboLabel = k.removePrefix("kb_").ifBlank { "宏" }
                    rules += BattleRule(
                        id = UUID.randomUUID().toString(),
                        name = "[JPX 快捷键] $comboLabel",
                        enabled = true,
                        triggerKind = RuleTriggerKind.CUSTOM_BUTTON,
                        buttonLabel = comboLabel,
                        logic = ConditionLogic.ALL,
                        conditions = weaponConditionsForMode(modeKey),
                        childRules = kbChildren,
                    )
                    totalChildRules += kbChildren.size
                }
            }

            if (childRules.isEmpty()) continue

            val modePrefix = modeKey.substringBeforeLast("_", missingDelimiterValue = modeKey).lowercase()
            val isTowerWithGeneral = modeKey.endsWith("_Tower", ignoreCase = true) &&
                modePrefix in selectedPrefixesWithGeneral
            if (isTowerWithGeneral) {
                warnings += "「${formatModeDisplayName(modeKey)}」因同时导入了通用流派已默认关闭，爬塔时手动开启即可。"
            }

            val displayName = formatModeDisplayName(modeKey)
            val parentRule = BattleRule(
                id = UUID.randomUUID().toString(),
                name = "[JPX] $displayName",
                enabled = !isTowerWithGeneral,
                logic = ConditionLogic.ALL,
                conditions = weaponConditionsForMode(modeKey),
                childRules = childRules,
            )
            rules += parentRule
            importedModeNames += displayName
            totalChildRules += childRules.size
        }

        require(rules.isNotEmpty()) { "所选流派中没有可转换的规则条目" }

        JpxImportResult(
            rules = rules,
            importedModes = importedModeNames,
            convertedChildRules = totalChildRules,
            disabledForSafetyCount = disabledForSafety,
            skippedEntries = skippedEntries,
            skippedConditionCounts = skippedConditionCounts,
            warnings = warnings,
        )
    }

    private sealed interface EntryConversion {
        data class Rule(val rule: BattleRule, val disabledForSafety: Boolean) : EntryConversion
        data object SkippedTarget : EntryConversion
        data object Ignored : EntryConversion
    }

    private fun convertEntry(
        obj: JsonObject,
        isSupport: Boolean,
        skippedConditionCounts: MutableMap<String, Int>,
        defaultTargetFilter: RuleTargetFilter? = null,
    ): EntryConversion {
        val rawType = obj.string("type") ?: return EntryConversion.Ignored
        val type = when (rawType) {
            "spellInstant", "spellDuration" -> "spellSupport"
            "itemInstant", "itemDuration" -> "item"
            else -> rawType
        }
        val explicitlyDisabled = (obj["disabled"] as? JsonPrimitive)?.booleanOrNull == true
        val name = obj.string("name").orEmpty()
        val rawConditions = (obj["conditions"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            .orEmpty()

        if (type == "target") {
            return EntryConversion.SkippedTarget
        }

        val convertedConditions = mutableListOf<RuleCondition>()
        var hadUnsupportedCondition = false
        var hadRecognizedNoOpCondition = false

        // smartDebuff 的 tIgnoredEffects 需要映射到「存在怪物缺少状态 + 自动锁定该怪」
        var smartDebuffEffect: String? = null
        if (type == "smartDebuff") {
            smartDebuffEffect = extractFirstEffectFromIgnored(rawConditions) ?: name.takeIf { it.isNotBlank() }
            if (!smartDebuffEffect.isNullOrBlank()) {
                convertedConditions += RuleCondition.AllEnemiesHaveEffect(
                    effectName = smartDebuffEffect,
                    negated = true,
                )
            }
        }

        for (condObj in rawConditions) {
            val key = condObj.string("key") ?: continue
            if (type == "smartDebuff" && key == "tIgnoredEffects") {
                // 已通过 AllEnemiesHaveEffect + RuleTargetFilter.ByEffect 表达
                hadRecognizedNoOpCondition = true
                continue
            }
            when (val res = convertCondition(key, condObj["value"])) {
                is ConditionConversion.Mapped -> convertedConditions += res.conditions
                ConditionConversion.NoOp -> hadRecognizedNoOpCondition = true
                ConditionConversion.Unsupported -> {
                    hadUnsupportedCondition = true
                    skippedConditionCounts[key] = (skippedConditionCounts[key] ?: 0) + 1
                }
            }
        }

        val actions: List<RuleAction>
        val label: String

        when (type) {
            "item" -> {
                if (name.isBlank()) return EntryConversion.Ignored
                actions = listOf(RuleAction.UseItem(itemQuery = name))
                label = "道具 · ${HvDictionary.item(name, "zh")}"
            }
            "spellSupport", "spellDamage", "spellDebuff", "spell", "skill" -> {
                if (name.isBlank()) return EntryConversion.Ignored
                val useTarget = if (type == "spellSupport") null else defaultTargetFilter
                actions = listOf(RuleAction.CastSkill(skillQuery = name, targetFilter = useTarget))
                val prefix = when (type) {
                    "spellSupport" -> "辅助"
                    "spellDamage" -> "法术"
                    "spellDebuff" -> "减益"
                    "skill" -> "技能"
                    else -> "施法"
                }
                label = "$prefix · ${BattleLogTranslator.displayEffectName(name, "zh")}"
            }
            "smartDebuff" -> {
                if (name.isBlank()) return EntryConversion.Ignored
                val filterEffect = smartDebuffEffect ?: name
                actions = listOf(
                    RuleAction.CastSkill(
                        skillQuery = name,
                        targetFilter = RuleTargetFilter.ByEffect(filterEffect, negated = true),
                    ),
                )
                label = "智能减益 · ${BattleLogTranslator.displayEffectName(name, "zh")}"
            }
            "toggle" -> {
                when {
                    name.equals("Spirit", ignoreCase = true) -> {
                        val wantOn = (obj["toggled"] as? JsonPrimitive)?.booleanOrNull ?: true
                        // 开启灵动架势前先确认当前未开启，避免反复开关
                        convertedConditions.add(0, RuleCondition.PlayerSpiritActive(negated = wantOn))
                        actions = listOf(RuleAction.BasicAction("spirit"))
                        label = if (wantOn) "开启灵动架势" else "关闭灵动架势"
                    }
                    name.equals("Defend", ignoreCase = true) -> {
                        actions = listOf(RuleAction.BasicAction("defend"))
                        label = "防御"
                    }
                    name.equals("Focus", ignoreCase = true) -> {
                        actions = listOf(RuleAction.BasicAction("focus"))
                        label = "专注"
                    }
                    else -> return EntryConversion.Ignored
                }
            }
            "stop" -> {
                val msg = obj.string("customMessage").orEmpty().ifBlank { "触发 JPX 暂停条件" }
                actions = listOf(
                    RuleAction.StopAllLoops(message = msg),
                    RuleAction.GuiAlert(
                        title = "JPX 规则暂停",
                        message = msg,
                        severity = GuiAlertSeverity.WARNING,
                    ),
                )
                label = "暂停提醒 · $msg"
            }
            "normalAttack" -> {
                actions = listOf(RuleAction.BasicAction("attack", targetFilter = defaultTargetFilter))
                label = "普通攻击"
            }
            else -> return EntryConversion.Ignored
        }

        // 安全防呆：若原条目带有条件，但全部条件均因不支持被跳过，则默认禁用，避免无条件循环触发（如 Scan）
        val disabledForSafety = rawConditions.isNotEmpty() &&
            convertedConditions.isEmpty() &&
            hadUnsupportedCondition &&
            !hadRecognizedNoOpCondition

        val isRuleDisabled = disabledForSafety || explicitlyDisabled
        val finalConditions = if (isRuleDisabled) {
            listOf(RuleCondition.Disabled()) + convertedConditions
        } else {
            convertedConditions
        }

        val rule = BattleRule(
            id = UUID.randomUUID().toString(),
            name = if (isSupport) "[辅助] $label" else label,
            enabled = !isRuleDisabled,
            logic = ConditionLogic.ALL,
            conditions = finalConditions,
        ).withActions(actions)

        return EntryConversion.Rule(rule = rule, disabledForSafety = disabledForSafety)
    }

    private sealed interface ConditionConversion {
        data class Mapped(val conditions: List<RuleCondition>) : ConditionConversion
        data object NoOp : ConditionConversion
        data object Unsupported : ConditionConversion
    }

    private fun convertCondition(key: String, value: JsonElement?): ConditionConversion {
        return when (key) {
            "pHP" -> convertRatioRange(value) { op, pct ->
                RuleCondition.PlayerVitalCompare(VitalKind.HP, op, pct)
            }
            "pMP" -> convertRatioRange(value) { op, pct ->
                RuleCondition.PlayerVitalCompare(VitalKind.MP, op, pct)
            }
            "pSP" -> convertRatioRange(value) { op, pct ->
                RuleCondition.PlayerVitalCompare(VitalKind.SP, op, pct)
            }
            "pOC" -> convertOverchargeRange(value)
            "tHP" -> convertRatioRange(value) { op, pct ->
                RuleCondition.TargetHpCompare(op, pct)
            }
            "pEffects" -> convertEffectCondition(value, isPlayer = true, isIgnored = false)
            "pIgnoredEffects" -> convertEffectCondition(value, isPlayer = true, isIgnored = true)
            "tEffects" -> convertEffectCondition(value, isPlayer = false, isIgnored = false)
            "tIgnoredEffects" -> convertEffectCondition(value, isPlayer = false, isIgnored = true)
            "pSpiritStatus" -> {
                val active = (value as? JsonPrimitive)?.booleanOrNull ?: return ConditionConversion.Unsupported
                ConditionConversion.Mapped(listOf(RuleCondition.PlayerSpiritActive(negated = !active)))
            }
            "monsters", "activeMonsters" -> convertIntRange(value, minTrivial = 1, maxTrivial = 10) { op, n ->
                RuleCondition.EnemyCountCompare(op, n)
            }
            "roundCurrent" -> convertIntRange(value, minTrivial = 1, maxTrivial = 9000) { op, n ->
                RuleCondition.RoundCompare(op, n)
            }
            "roundLeft" -> convertIntRange(value, minTrivial = -1, maxTrivial = 9000) { op, n ->
                RuleCondition.RoundLeftCompare(op, n)
            }
            "roundTotal" -> convertIntRange(value, minTrivial = 0, maxTrivial = 9000) { op, n ->
                RuleCondition.RoundTotalCompare(op, n)
            }
            "floor" -> convertIntRange(value, minTrivial = 0, maxTrivial = 9000) { op, n ->
                RuleCondition.TowerFloorCompare(op, n)
            }
            "pLevel" -> convertIntRange(value, minTrivial = 0, maxTrivial = 9000) { op, n ->
                RuleCondition.PlayerLevelCompare(op, n)
            }
            "defeatedMonsters" -> convertIntRange(value, minTrivial = -1, maxTrivial = 10) { op, n ->
                RuleCondition.DefeatedCountCompare(op, n)
            }
            "tIndex" -> convertIntRange(value, minTrivial = 0, maxTrivial = 10) { op, n ->
                RuleCondition.TargetSlotCompare(op, n)
            }
            "pActionCooldown" -> convertActionCooldown(value)
            "difficulty" -> convertDifficulty(value)
            "activeBosses" -> convertIntRange(value, minTrivial = -1, maxTrivial = 10) { op, n ->
                RuleCondition.EliteCountCompare(op, n)
            }
            "battleTypes" -> convertBattleTypes(value)
            "tTypes" -> convertTargetTypes(value)
            "tName" -> convertTargetName(value)
            else -> ConditionConversion.Unsupported
        }
    }

    private fun convertRatioRange(
        value: JsonElement?,
        factory: (CompareOp, Int) -> RuleCondition,
    ): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        if (arr.size < 2) return ConditionConversion.Unsupported
        val minVal = (arr[0] as? JsonPrimitive)?.doubleOrNull ?: return ConditionConversion.Unsupported
        val maxVal = (arr[1] as? JsonPrimitive)?.doubleOrNull ?: return ConditionConversion.Unsupported
        val minPct = (minVal * 100.0).roundToInt().coerceIn(0, 100)
        val maxPct = (maxVal * 100.0).roundToInt().coerceIn(0, 100)
        val out = mutableListOf<RuleCondition>()
        if (minPct > 0) out += factory(CompareOp.GTE, minPct)
        if (maxPct < 100) out += factory(CompareOp.LTE, maxPct)
        return if (out.isEmpty()) ConditionConversion.NoOp else ConditionConversion.Mapped(out)
    }

    private fun convertOverchargeRange(value: JsonElement?): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        if (arr.size < 2) return ConditionConversion.Unsupported
        val minOrbs = (arr[0] as? JsonPrimitive)?.doubleOrNull ?: return ConditionConversion.Unsupported
        val maxOrbs = (arr[1] as? JsonPrimitive)?.doubleOrNull ?: return ConditionConversion.Unsupported
        val minPct = (minOrbs * 25.0).roundToInt().coerceIn(0, 250)
        val maxPct = (maxOrbs * 25.0).roundToInt().coerceIn(0, 250)
        val out = mutableListOf<RuleCondition>()
        if (minPct > 0) out += RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, minPct)
        if (maxPct < 250) out += RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.LTE, maxPct)
        return if (out.isEmpty()) ConditionConversion.NoOp else ConditionConversion.Mapped(out)
    }

    private fun convertIntRange(
        value: JsonElement?,
        minTrivial: Int,
        maxTrivial: Int,
        factory: (CompareOp, Int) -> RuleCondition,
    ): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        if (arr.size < 2) return ConditionConversion.Unsupported
        val minVal = (arr[0] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val maxVal = (arr[1] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val out = mutableListOf<RuleCondition>()
        if (minVal > minTrivial) out += factory(CompareOp.GTE, minVal)
        if (maxVal < maxTrivial) out += factory(CompareOp.LTE, maxVal)
        return if (out.isEmpty()) ConditionConversion.NoOp else ConditionConversion.Mapped(out)
    }

    private fun convertEffectCondition(
        value: JsonElement?,
        isPlayer: Boolean,
        isIgnored: Boolean,
    ): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        if (arr.size < 3) return ConditionConversion.Unsupported
        val minTurns = (arr[0] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val maxTurns = (arr[1] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val effectNames = arr.drop(2)
            .mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
            .filter { it.isNotEmpty() }
        if (effectNames.isEmpty()) return ConditionConversion.Unsupported

        val out = mutableListOf<RuleCondition>()
        for (eff in effectNames) {
            if (isIgnored) {
                // pIgnoredEffects / tIgnoredEffects: 期望没有该状态（或剩余回合低于下限）；兼容 JPX-PLUS 常用上限 999 / 1000
                if (minTurns <= 1 && maxTurns >= 999) {
                    out += if (isPlayer) {
                        RuleCondition.PlayerHasEffect(eff, negated = true)
                    } else {
                        RuleCondition.TargetHasEffect(eff, negated = true)
                    }
                } else {
                    out += if (isPlayer) {
                        RuleCondition.PlayerEffectDurationCompare(eff, CompareOp.LT, minTurns.coerceAtLeast(1))
                    } else {
                        RuleCondition.TargetEffectDurationCompare(eff, CompareOp.LT, minTurns.coerceAtLeast(1))
                    }
                }
            } else {
                when {
                    minTurns <= 0 && maxTurns == 0 -> {
                        // [-1, 0, "Regen"] 表示没有该状态
                        out += if (isPlayer) {
                            RuleCondition.PlayerHasEffect(eff, negated = true)
                        } else {
                            RuleCondition.TargetHasEffect(eff, negated = true)
                        }
                    }
                    minTurns <= 1 && maxTurns >= 999 -> {
                        // [0, 999, "Channeling"] / [0, 1000, "Channeling"] / [0, 9999, ...] 表示拥有该状态
                        out += if (isPlayer) {
                            RuleCondition.PlayerHasEffect(eff, negated = false)
                        } else {
                            RuleCondition.TargetHasEffect(eff, negated = false)
                        }
                    }
                    minTurns <= 0 && maxTurns > 0 -> {
                        // [-1, 50, "Regen"] 表示缺失或剩余 <= 50 回合
                        out += if (isPlayer) {
                            RuleCondition.PlayerEffectDurationCompare(eff, CompareOp.LTE, maxTurns)
                        } else {
                            RuleCondition.TargetEffectDurationCompare(eff, CompareOp.LTE, maxTurns)
                        }
                    }
                    else -> {
                        if (minTurns > 0) {
                            out += if (isPlayer) {
                                RuleCondition.PlayerEffectDurationCompare(eff, CompareOp.GTE, minTurns)
                            } else {
                                RuleCondition.TargetEffectDurationCompare(eff, CompareOp.GTE, minTurns)
                            }
                        }
                        if (maxTurns < 9000) {
                            out += if (isPlayer) {
                                RuleCondition.PlayerEffectDurationCompare(eff, CompareOp.LTE, maxTurns)
                            } else {
                                RuleCondition.TargetEffectDurationCompare(eff, CompareOp.LTE, maxTurns)
                            }
                        }
                    }
                }
            }
        }
        return if (out.isEmpty()) ConditionConversion.NoOp else ConditionConversion.Mapped(out)
    }

    private fun convertTargetName(value: JsonElement?): ConditionConversion {
        return when (value) {
            is JsonPrimitive -> {
                val q = value.content.trim()
                if (q.isEmpty()) ConditionConversion.Unsupported
                else ConditionConversion.Mapped(listOf(RuleCondition.TargetNameMatches(q)))
            }
            is JsonArray -> {
                val names = value.mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
                    .filter { it.isNotEmpty() }
                if (names.isEmpty()) ConditionConversion.Unsupported
                else ConditionConversion.Mapped(listOf(RuleCondition.TargetNameMatches(names.joinToString("|"))))
            }
            else -> ConditionConversion.Unsupported
        }
    }

    private fun extractFirstEffectFromIgnored(conditions: List<JsonObject>): String? {
        val ignored = conditions.firstOrNull { it.string("key") == "tIgnoredEffects" } ?: return null
        val arr = ignored["value"] as? JsonArray ?: return null
        if (arr.size < 3) return null
        return (arr[2] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
    }

    private val jpxBattleTypeMap = mapOf(
        "encounter" to "遭遇战",
        "arena" to "竞技场",
        "colosseum" to "浴血擂台",
        "battle1000" to "压榨界",
        "grindfest" to "压榨界",
        "tower" to "塔楼",
        "item" to "道具界",
        "itemworld" to "道具界",
    )

    private val allStandardBattleTypes = listOf("遭遇战", "竞技场", "浴血擂台", "压榨界", "塔楼", "道具界")

    private val jpxEliteTargetTypes = setOf(
        "rare", "legendary", "ultimate", "boss", "elite",
        "arena300", "arena400", "arena500",
    )

    private fun convertBattleTypes(value: JsonElement?): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        val mapped = arr.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.lowercase() }
            .mapNotNull { jpxBattleTypeMap[it] }
            .distinct()
        if (mapped.isEmpty()) return ConditionConversion.Unsupported
        if (mapped.size >= allStandardBattleTypes.size) return ConditionConversion.NoOp
        if (mapped.size == 1) {
            return ConditionConversion.Mapped(listOf(RuleCondition.BattleTypeIs(mapped.first(), negated = false)))
        }
        val excluded = allStandardBattleTypes.filterNot { it in mapped }
        return if (excluded.isEmpty()) {
            ConditionConversion.NoOp
        } else {
            ConditionConversion.Mapped(excluded.map { RuleCondition.BattleTypeIs(it, negated = true) })
        }
    }

    private fun convertTargetTypes(value: JsonElement?): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        val types = arr.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.lowercase() }
            .filter { it.isNotEmpty() }
        if (types.isEmpty()) return ConditionConversion.Unsupported
        val hasElite = types.any { it in jpxEliteTargetTypes }
        val hasNormal = types.any { it == "normal" || it == "common" }
        return when {
            hasElite && !hasNormal -> ConditionConversion.Mapped(listOf(RuleCondition.TargetIsElite(negated = false)))
            hasNormal && !hasElite -> ConditionConversion.Mapped(listOf(RuleCondition.TargetIsElite(negated = true)))
            else -> ConditionConversion.NoOp
        }
    }

    private val allDifficulties = listOf("Normal", "Hard", "Nightmare", "Hell", "Nintendo", "IWBTH", "PFUDOR")

    private fun convertActionCooldown(value: JsonElement?): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        if (arr.size < 3) return ConditionConversion.Unsupported
        val minCd = (arr[0] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val maxCd = (arr[1] as? JsonPrimitive)?.intOrNull ?: return ConditionConversion.Unsupported
        val skillNames = arr.drop(2).mapNotNull { (it as? JsonPrimitive)?.content?.trim() }.filter { it.isNotEmpty() }
        if (skillNames.isEmpty()) return ConditionConversion.Unsupported
        return when {
            minCd <= 0 && maxCd == 0 -> ConditionConversion.Mapped(skillNames.map { RuleCondition.SkillReady(it, negated = false) })
            minCd >= 1 -> ConditionConversion.Mapped(skillNames.map { RuleCondition.SkillReady(it, negated = true) })
            else -> ConditionConversion.NoOp
        }
    }

    private fun convertDifficulty(value: JsonElement?): ConditionConversion {
        val arr = value as? JsonArray ?: return ConditionConversion.Unsupported
        val diffs = arr.mapNotNull { (it as? JsonPrimitive)?.content?.trim() }.filter { it.isNotEmpty() }.distinct()
        if (diffs.isEmpty()) return ConditionConversion.Unsupported
        if (diffs.size == 1) return ConditionConversion.Mapped(listOf(RuleCondition.DifficultyIs(diffs.first(), negated = false)))
        val lowerSet = diffs.map { it.lowercase() }.toSet()
        val excluded = allDifficulties.filterNot { it.lowercase() in lowerSet }
        return if (excluded.isEmpty()) {
            ConditionConversion.NoOp
        } else {
            ConditionConversion.Mapped(excluded.map { RuleCondition.DifficultyIs(it, negated = true) })
        }
    }

    /** 将 JPX `type = "target"` 选怪优先级条目转为 [TargetPriorityTier]；纯 HVDB 扫描选怪返回 null 跳过。 */
    private fun parseTargetPriorityTier(obj: JsonObject): TargetPriorityTier? {
        val rawConditions = (obj["conditions"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            .orEmpty()
        // HVDB 扫描器专用选怪（tDaysSinceUpdate），不参与常规战斗选怪
        if (rawConditions.any { it.string("key") == "tDaysSinceUpdate" }) return null

        val pr = obj.string("priorityRule").orEmpty()
        val sortMode = when {
            pr.equals("Bottom Up", ignoreCase = true) -> TargetSortMode.BOTTOM_UP
            pr.equals("Current HP Low to High", ignoreCase = true) -> TargetSortMode.HP_LOW_TO_HIGH
            pr.equals("Current HP High to Low", ignoreCase = true) -> TargetSortMode.HP_HIGH_TO_LOW
            pr.equals("Current HP Percent Low to High", ignoreCase = true) -> TargetSortMode.HP_PCT_LOW_TO_HIGH
            pr.equals("Current HP Percent High to Low", ignoreCase = true) -> TargetSortMode.HP_PCT_HIGH_TO_LOW
            pr.contains("bottom", ignoreCase = true) -> TargetSortMode.BOTTOM_UP
            else -> TargetSortMode.TOP_DOWN
        }
        val reverse = sortMode == TargetSortMode.BOTTOM_UP
        var nameQuery: String? = null
        var requireElite = false
        val requiredEffects = mutableListOf<String>()
        val ignoredEffects = mutableListOf<String>()
        var minSlot: Int? = null
        var maxSlot: Int? = null

        for (cond in rawConditions) {
            val key = cond.string("key") ?: continue
            val v = cond["value"]
            when (key) {
                "tName" -> {
                    nameQuery = when (v) {
                        is JsonPrimitive -> v.content.trim().takeIf { it.isNotEmpty() }
                        is JsonArray -> (v.firstOrNull() as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
                        else -> null
                    }
                }
                "tTypes" -> {
                    val arr = v as? JsonArray
                    val types = arr?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.lowercase() }.orEmpty()
                    if (types.any { it in jpxEliteTargetTypes } && types.none { it == "normal" || it == "common" }) {
                        requireElite = true
                    }
                }
                "tEffects" -> {
                    val arr = v as? JsonArray
                    if (arr != null && arr.size >= 3) {
                        arr.drop(2).mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
                            .filter { it.isNotEmpty() }
                            .forEach { requiredEffects += it }
                    }
                }
                "tIgnoredEffects" -> {
                    val arr = v as? JsonArray
                    if (arr != null && arr.size >= 3) {
                        arr.drop(2).mapNotNull { (it as? JsonPrimitive)?.content?.trim() }
                            .filter { it.isNotEmpty() }
                            .forEach { ignoredEffects += it }
                    }
                }
                "tIndex" -> {
                    val arr = v as? JsonArray
                    if (arr != null && arr.size >= 2) {
                        val lo = (arr[0] as? JsonPrimitive)?.intOrNull
                        val hi = (arr[1] as? JsonPrimitive)?.intOrNull
                        if (lo != null && lo > 1) minSlot = lo
                        if (hi != null && hi < 10) maxSlot = hi
                    }
                }
            }
        }
        return TargetPriorityTier(
            nameQuery = nameQuery,
            requireElite = requireElite,
            requiredEffects = requiredEffects,
            ignoredEffects = ignoredEffects,
            reverse = reverse,
            sortMode = sortMode,
            minSlot = minSlot,
            maxSlot = maxSlot,
        )
    }

    private fun weaponConditionsForMode(modeKey: String): List<RuleCondition> {
        val lower = modeKey.lowercase()
        val base = when {
            lower.startsWith("onehanded") || lower.startsWith("1h_") ->
                listOf(RuleCondition.WeaponCategoryIs("单手武器"))
            lower.startsWith("twohanded") || lower.startsWith("2h_") ->
                listOf(RuleCondition.WeaponCategoryIs("双手武器"))
            lower.startsWith("dualwielding") || lower.startsWith("dw_") ||
                lower.startsWith("nitenichiryu") || lower.startsWith("ni_") ->
                listOf(
                    RuleCondition.WeaponCategoryIs("单手武器"),
                    RuleCondition.OffHandCategoryIs("单手武器"),
                )
            lower.startsWith("staff") ->
                listOf(RuleCondition.WeaponCategoryIs("法杖"))
            lower.startsWith("unarmed") ->
                listOf(RuleCondition.WeaponCategoryIs("空手/无"))
            else -> emptyList()
        }
        val modeBattleType = when {
            lower.endsWith("_tower") -> "塔楼"
            lower.endsWith("_battle1000") || lower.endsWith("_grindfest") -> "压榨界"
            lower.endsWith("_arena") -> "竞技场"
            lower.endsWith("_encounter") -> "遭遇战"
            lower.endsWith("_colosseum") -> "浴血擂台"
            lower.endsWith("_item") -> "道具界"
            else -> null
        }
        return if (modeBattleType != null) {
            base + RuleCondition.BattleTypeIs(modeBattleType)
        } else {
            base
        }
    }

    private fun formatModeDisplayName(modeKey: String): String {
        if (modeKey == "SingleMode") return "单流派配置"
        val lower = modeKey.lowercase()
        val styleZh = when {
            lower.startsWith("onehanded") -> "单手物理"
            lower.startsWith("1h_mage") -> "单手法师"
            lower.startsWith("twohanded") -> "双手物理"
            lower.startsWith("2h_mage") -> "双手法师"
            lower.startsWith("dualwielding") -> "双持物理"
            lower.startsWith("dw_mage") -> "双持法师"
            lower.startsWith("nitenichiryu") -> "二天一流"
            lower.startsWith("ni_mage") -> "二天法师"
            lower.startsWith("staff") -> "法杖"
            lower.startsWith("unarmed") -> "空手"
            else -> modeKey.substringBeforeLast("_")
        }
        val contextZh = when {
            lower.endsWith("_general") -> "通用"
            lower.endsWith("_tower") -> "爬塔"
            lower.endsWith("_arena") -> "竞技场"
            lower.endsWith("_battle1000") || lower.endsWith("_grindfest") -> "压榨界"
            lower.endsWith("_encounter") -> "遭遇战"
            lower.endsWith("_colosseum") -> "浴血擂台"
            lower.endsWith("_item") -> "道具界"
            else -> modeKey.substringAfterLast("_", missingDelimiterValue = "")
        }
        return if (contextZh.isNotBlank() && contextZh != styleZh) {
            "$styleZh · $contextZh"
        } else {
            styleZh
        }
    }

    private fun parseObject(raw: String): JsonObject? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
    }

    private fun isModeObject(obj: JsonObject): Boolean {
        if (obj["rules"] is JsonArray) return true
        val hasSupports = obj["supports"] is JsonArray
        val hasAttacks = obj["attacks"] is JsonArray
        if (hasSupports && hasAttacks) return true
        return obj.entries.any { (k, v) -> k.startsWith("kb_") && v is JsonArray }
    }

    private fun modeEntryCount(obj: JsonObject): Int {
        val r = (obj["rules"] as? JsonArray)?.size ?: 0
        val s = (obj["supports"] as? JsonArray)?.size ?: 0
        val a = (obj["attacks"] as? JsonArray)?.size ?: 0
        val kb = obj.entries.sumOf { (k, v) -> if (k.startsWith("kb_")) (v as? JsonArray)?.size ?: 0 else 0 }
        return r + s + a + kb
    }

    private fun extractModeMap(root: JsonObject): LinkedHashMap<String, JsonObject> {
        val out = LinkedHashMap<String, JsonObject>()
        if (isModeObject(root)) {
            if (modeEntryCount(root) > 0) out["SingleMode"] = root
            return out
        }
        for ((k, v) in root) {
            val obj = v as? JsonObject ?: continue
            if (!isModeObject(obj)) continue
            if (modeEntryCount(obj) > 0) out[k] = obj
        }
        return out
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it != "null" }
}
