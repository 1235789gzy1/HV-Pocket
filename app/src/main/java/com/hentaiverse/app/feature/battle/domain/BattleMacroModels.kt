package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattlePage
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.MagicSchool
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.RuleSkillCatalogEntry
import com.hentaiverse.app.feature.battle.data.SKILL_SCHOOL
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 快捷宏单步动作（严格限定仅对自身生效：使用物品/卷轴 或 自身治疗/增益魔法，绝不允许敌对攻击魔法）。
 */
@Serializable
sealed interface BattleMacroStep {
    val skipIfBuffActive: String?

    /** 使用战斗物品或卷轴（支持绑定槽位 + 物品名，执行时自动检测槽位变动并安全跳过未携带物品）。 */
    @Serializable
    @SerialName("use_item")
    data class UseItem(
        val itemQuery: String,
        val slotKey: String? = null,
        override val skipIfBuffActive: String? = null,
    ) : BattleMacroStep

    /** 释放仅对自身生效的治疗/增益魔法（剔除一切对怪物的攻击/减益法术）。 */
    @Serializable
    @SerialName("cast_self_magic")
    data class CastSelfMagic(
        val skillQuery: String,
        override val skipIfBuffActive: String? = null,
    ) : BattleMacroStep
}

/** 快捷宏触发方式：顺序触发（点一次执行一步）或同时触发（点一次连续触发全部可用步骤）。 */
@Serializable
enum class MacroTriggerMode {
    /** 顺序触发：每次点击按顺序执行第一个可用且未冷却、未重复挂 Buff 的步骤。 */
    SEQUENTIAL,
    /** 同时触发：点击一次自动连续依次执行所有当前可用步骤（自动跳过冷却中/已生效/未携带步骤）。 */
    BATCH_ALL,
}

/** 快捷宏防误触（二次确认）方式。 */
@Serializable
enum class MacroConfirmMode {
    /** 关闭：单击直接触发。 */
    NONE,
    /** 点击 2 次触发（3 秒内再次点击确认，防误触）。 */
    DOUBLE_TAP,
    /** 长按 3 秒触发（按住蓄力满 3 秒后触发，中途松手取消）。 */
    LONG_PRESS_3S,
}

/** 一条快捷宏栏位按钮配置。 */
@Serializable
data class BattleMacro(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val triggerMode: MacroTriggerMode = MacroTriggerMode.SEQUENTIAL,
    val confirmMode: MacroConfirmMode = MacroConfirmMode.NONE,
    val hapticFeedback: Boolean = true,
    val steps: List<BattleMacroStep> = emptyList(),
)

sealed interface BattleMacroDecision {
    data class UseBattleItem(
        val macroName: String,
        val item: BattleItem,
        val stepIndex: Int,
        val warning: String? = null,
    ) : BattleMacroDecision

    data class CastFriendlySkill(
        val macroName: String,
        val skill: QuickSkill,
        val stepIndex: Int,
    ) : BattleMacroDecision

    data class NothingToDo(
        val macroName: String,
        val message: String,
    ) : BattleMacroDecision
}

/** 供非战斗场景下快捷宏编辑器展示的全量战斗消耗品/卷轴目录。 */
data class MacroItemCatalogEntry(
    val nameEn: String,
    val categoryZh: String,
    val defaultBuffEn: String? = null,
)

/**
 * 快捷宏执行与校验引擎（纯逻辑、无 Android 依赖）。
 */
object BattleMacroEngine {

    /** 逃跑技能 ID（HV 快捷栏：lock_action(this,1,'magic',1001)）。 */
    const val FLEE_SKILL_ID = 1001

    /** 允许在快捷宏中使用的自身治疗/增益魔法 ID 白名单（严格剔除所有攻击/减益魔法）。 */
    val SELF_ONLY_SKILL_IDS: Set<Int> = setOf(
        311, // Cure
        312, // Regen
        313, // Full-Cure
        411, // Protection
        412, // Haste
        413, // Shadow Veil
        421, // Absorb
        422, // Spark of Life
        423, // Spirit Shield
        431, // Heartseeker
        432, // Arcane Focus
    )

    /** 自身增益魔法对应的默认 Buff 名（用于勾选「已有该 Buff 时跳过」）。 */
    val DEFAULT_BUFF_FOR_SKILL: Map<String, String> = mapOf(
        "regen" to "Regen",
        "protection" to "Protection",
        "haste" to "Hastened",
        "shadow veil" to "Shadow Veil",
        "absorb" to "Absorbing Ward",
        "spark of life" to "Spark of Life",
        "spirit shield" to "Spirit Shield",
        "heartseeker" to "Heartseeker",
        "arcane focus" to "Arcane Focus",
    )

    /** 全量战斗可用物品/卷轴目录（用于非战斗场景编辑快捷宏）。 */
    val ALL_BATTLE_ITEMS: List<MacroItemCatalogEntry> = listOf(
        // 回复品
        MacroItemCatalogEntry("Health Draught", "回复品", defaultBuffEn = "Regeneration"),
        MacroItemCatalogEntry("Mana Draught", "回复品", defaultBuffEn = "Replenishment"),
        MacroItemCatalogEntry("Spirit Draught", "回复品", defaultBuffEn = "Refreshment"),
        MacroItemCatalogEntry("Health Potion", "回复品"),
        MacroItemCatalogEntry("Mana Potion", "回复品"),
        MacroItemCatalogEntry("Spirit Potion", "回复品"),
        MacroItemCatalogEntry("Health Elixir", "回复品"),
        MacroItemCatalogEntry("Mana Elixir", "回复品"),
        MacroItemCatalogEntry("Spirit Elixir", "回复品"),
        MacroItemCatalogEntry("Last Elixir", "回复品"),
        // 魔药 / 强化药剂
        MacroItemCatalogEntry("Infusion of Darkness", "魔药", defaultBuffEn = "Infused Darkness"),
        MacroItemCatalogEntry("Infusion of Divinity", "魔药", defaultBuffEn = "Infused Divinity"),
        MacroItemCatalogEntry("Infusion of Storms", "魔药", defaultBuffEn = "Infused Storms"),
        MacroItemCatalogEntry("Infusion of Lightning", "魔药", defaultBuffEn = "Infused Lightning"),
        MacroItemCatalogEntry("Infusion of Frost", "魔药", defaultBuffEn = "Infused Frost"),
        MacroItemCatalogEntry("Infusion of Flames", "魔药", defaultBuffEn = "Infused Flames"),
        MacroItemCatalogEntry("Infusion of Gaia", "魔药", defaultBuffEn = "Infused Gaia"),
        MacroItemCatalogEntry("Flower Vase", "魔药"),
        MacroItemCatalogEntry("Bubble-Gum", "魔药"),
        // 卷轴（HV 实际 7 种：战斗页 ikey_s1..s6 会出现以下任意组合）
        MacroItemCatalogEntry("Scroll of Swiftness", "卷轴", defaultBuffEn = "Hastened"),
        MacroItemCatalogEntry("Scroll of Protection", "卷轴", defaultBuffEn = "Protection"),
        MacroItemCatalogEntry("Scroll of Shadows", "卷轴", defaultBuffEn = "Shadow Veil"),
        MacroItemCatalogEntry("Scroll of Absorption", "卷轴", defaultBuffEn = "Absorbing Ward"),
        MacroItemCatalogEntry("Scroll of Life", "卷轴", defaultBuffEn = "Spark of Life"),
        MacroItemCatalogEntry("Scroll of the Gods", "卷轴", defaultBuffEn = "Protection"),
        MacroItemCatalogEntry("Scroll of the Avatar", "卷轴"),
        // 战斗随机宝石（ikey_p，击杀怪物后随机掉落出现）
        MacroItemCatalogEntry("Health Gem", "宝石"),
        MacroItemCatalogEntry("Mana Gem", "宝石"),
        MacroItemCatalogEntry("Spirit Gem", "宝石"),
        MacroItemCatalogEntry("Mystic Gem", "宝石"),
    )

    fun filterSelfOnlySkills(catalog: List<RuleSkillCatalogEntry>): List<RuleSkillCatalogEntry> {
        return catalog.filter { entry ->
            entry.skillId in SELF_ONLY_SKILL_IDS ||
                SKILL_SCHOOL[entry.skillId] == MagicSchool.CURATIVE ||
                SKILL_SCHOOL[entry.skillId] == MagicSchool.SUPPORT
        }
    }

    fun defaultBuffForItem(itemQuery: String): String? {
        val q = itemQuery.trim().lowercase()
        return ALL_BATTLE_ITEMS.firstOrNull { entry ->
            entry.nameEn.equals(q, ignoreCase = true) ||
                HvDictionary.item(entry.nameEn, "zh").equals(q, ignoreCase = true)
        }?.defaultBuffEn
    }

    fun defaultBuffForSkill(skillQuery: String): String? {
        val q = skillQuery.trim().lowercase()
        DEFAULT_BUFF_FOR_SKILL[q]?.let { return it }
        return DEFAULT_BUFF_FOR_SKILL.entries.firstOrNull { (en, _) ->
            BattleLogTranslator.displayEffectName(en, "zh").equals(q, ignoreCase = true)
        }?.value
    }

    /** 更新已添加步骤的跳过开关；关闭后保留续药、续增益的执行能力。 */
    fun withBuffSkipping(step: BattleMacroStep, enabled: Boolean): BattleMacroStep {
        val buff = if (enabled) {
            step.skipIfBuffActive?.takeIf { it.isNotBlank() } ?: when (step) {
                is BattleMacroStep.UseItem -> defaultBuffForItem(canonicalizeItemQuery(step.itemQuery))
                is BattleMacroStep.CastSelfMagic -> defaultBuffForSkill(canonicalizeSkillQuery(step.skillQuery))
            }
        } else null
        return when (step) {
            is BattleMacroStep.UseItem -> step.copy(skipIfBuffActive = buff)
            is BattleMacroStep.CastSelfMagic -> step.copy(skipIfBuffActive = buff)
        }
    }

    /**
     * 按顺序评估快捷宏步骤，仅在步骤明确配置跳过条件时跳过已有 Buff。
     * [excludedStepIndices] 用于「同时触发」模式下避免同一步骤重复执行。
     */
    fun evaluate(
        macro: BattleMacro,
        page: BattlePage,
        excludedStepIndices: Set<Int> = emptySet(),
    ): BattleMacroDecision {
        for ((stepIdx, step) in macro.steps.withIndex()) {
            if (stepIdx in excludedStepIndices) continue
            val skipBuff = step.skipIfBuffActive?.trim()?.takeIf { it.isNotEmpty() }
            if (skipBuff != null && hasPlayerBuff(page, skipBuff)) continue

            when (step) {
                is BattleMacroStep.UseItem -> {
                    val ready: (BattleItem) -> Boolean = {
                        it.isAvailable && it.skillId > 0 && (it.cooldownTurns == null || it.cooldownTurns <= 0)
                    }
                    val expectedSlot = step.slotKey?.trim()?.takeIf { it.isNotEmpty() }
                    if (expectedSlot != null) {
                        val atSlot = page.items.firstOrNull { it.ikey.equals(expectedSlot, ignoreCase = true) }
                        if (atSlot != null && matchesItemName(atSlot.name, step.itemQuery)) {
                            if (ready(atSlot)) {
                                return BattleMacroDecision.UseBattleItem(macro.name, atSlot, stepIndex = stepIdx)
                            }
                            continue
                        }
                        val elsewhere = page.items.firstOrNull { ready(it) && matchesItemName(it.name, step.itemQuery) }
                        if (elsewhere != null) {
                            val oldLbl = EquippedBattleItemsCache.formatSlotLabel(expectedSlot)
                            val newLbl = EquippedBattleItemsCache.formatSlotLabel(elsewhere.ikey)
                            return BattleMacroDecision.UseBattleItem(
                                macroName = macro.name,
                                item = elsewhere,
                                stepIndex = stepIdx,
                                warning = "快捷宏「${macro.name}」物品槽位已从 [$oldLbl] 变更为 [$newLbl]，请及时更新",
                            )
                        }
                    } else {
                        val matched = page.items.firstOrNull { ready(it) && matchesItemName(it.name, step.itemQuery) }
                        if (matched != null) {
                            return BattleMacroDecision.UseBattleItem(macro.name, matched, stepIndex = stepIdx)
                        }
                    }
                }

                is BattleMacroStep.CastSelfMagic -> {
                    val quick = page.quickSkills.firstOrNull { q ->
                        q.skillId > 0 &&
                            isSelfOnlySkill(q.skillId, q.isFriendly) &&
                            q.isAvailable &&
                            (q.cooldownTurns == null || q.cooldownTurns <= 0) &&
                            matchesSkillName(q.name, step.skillQuery)
                    }
                    if (quick != null) {
                        return BattleMacroDecision.CastFriendlySkill(
                            macroName = macro.name,
                            skill = quick.copy(isFriendly = true),
                            stepIndex = stepIdx,
                        )
                    }
                    val unavailableQuickIds = page.quickSkills
                        .filter { it.skillId > 0 && (!it.isAvailable || (it.cooldownTurns != null && it.cooldownTurns > 0)) }
                        .map { it.skillId }
                        .toSet()
                    val spell = page.spells.firstOrNull { s ->
                        s.skillId > 0 &&
                            isSelfOnlySkill(s.skillId, s.isFriendly) &&
                            s.isAvailable &&
                            s.skillId !in unavailableQuickIds &&
                            matchesSkillName(s.name, step.skillQuery)
                    }
                    if (spell != null) {
                        return BattleMacroDecision.CastFriendlySkill(
                            macroName = macro.name,
                            skill = QuickSkill(
                                skillId = spell.skillId,
                                name = spell.name,
                                iconUrl = spell.iconUrl,
                                isFriendly = true,
                                isAvailable = true,
                                actionMode = spell.actionMode,
                            ),
                            stepIndex = stepIdx,
                        )
                    }
                }
            }
        }
        return BattleMacroDecision.NothingToDo(
            macroName = macro.name,
            message = "快捷宏「${macro.name}」对应状态已齐或暂无可用物品/法术",
        )
    }

    /** 静态巡检快捷宏内物品与当前携带槽位是否一致（逻辑与战斗规则引擎一致）。 */
    fun inspectMacroItemWarnings(
        macro: BattleMacro,
        carriedItems: List<CarriedBattleItem>,
    ): List<String> {
        if (carriedItems.isEmpty()) return emptyList()
        val warnings = mutableListOf<String>()
        macro.steps.forEach { step ->
            if (step is BattleMacroStep.UseItem && step.itemQuery.isNotBlank()) {
                val canonical = canonicalizeItemQuery(step.itemQuery)
                val displayName = HvDictionary.item(canonical, "zh")
                val expectedSlot = step.slotKey?.trim()?.takeIf { it.isNotEmpty() }
                if (expectedSlot != null) {
                    val atSlot = carriedItems.firstOrNull { it.slotKey.equals(expectedSlot, ignoreCase = true) }
                    if (atSlot == null || !matchesItemName(atSlot.itemName, canonical)) {
                        val moved = carriedItems.firstOrNull { matchesItemName(it.itemName, canonical) }
                        val oldLbl = EquippedBattleItemsCache.formatSlotLabel(expectedSlot)
                        if (moved != null) {
                            warnings += "物品「$displayName」槽位已从 [$oldLbl] 变更为 [${moved.slotLabel}]，建议更新"
                        } else {
                            warnings += "槽位 [$oldLbl] 的物品「$displayName」当前未装备（执行时将自动跳过）"
                        }
                    }
                } else {
                    val carried = carriedItems.any { matchesItemName(it.itemName, canonical) }
                    if (!carried) {
                        warnings += "物品「$displayName」当前未装备（执行时将自动跳过）"
                    }
                }
            }
        }
        return warnings
    }

    /** 旧版中文/别称 -> 标准英文物品名映射（兼容历史本地存档与剪贴板导入）。 */
    private val LEGACY_ITEM_ALIASES_TO_EN: Map<String, String> = mapOf(
        "生命饮剂" to "Health Draught",
        "法力饮剂" to "Mana Draught",
        "魔力饮剂" to "Mana Draught",
        "灵力饮剂" to "Spirit Draught",
        "生命药水" to "Health Potion",
        "法力药水" to "Mana Potion",
        "魔力药水" to "Mana Potion",
        "灵力药水" to "Spirit Potion",
        "生命秘药" to "Health Elixir",
        "法力秘药" to "Mana Elixir",
        "魔力秘药" to "Mana Elixir",
        "灵力秘药" to "Spirit Elixir",
        "终极秘药" to "Last Elixir",
        "加速卷轴" to "Scroll of Swiftness",
        "迅捷卷轴" to "Scroll of Swiftness",
        "保护卷轴" to "Scroll of Protection",
        "守护卷轴" to "Scroll of Protection",
        "影纱卷轴" to "Scroll of Shadows",
        "暗影卷轴" to "Scroll of Shadows",
        "吸收卷轴" to "Scroll of Absorption",
        "生命卷轴" to "Scroll of Life",
        "众神卷轴" to "Scroll of the Gods",
        "神之卷轴" to "Scroll of the Gods",
        "化身卷轴" to "Scroll of the Avatar",
        "圣像卷轴" to "Scroll of the Avatar",
        "阿凡达卷轴" to "Scroll of the Avatar",
    )

    private val LEGACY_SKILL_ALIASES_TO_EN: Map<String, String> = mapOf(
        "治愈术" to "Cure",
        "再生术" to "Regen",
        "细胞活化" to "Regen",
        "完全治疗术" to "Full-Cure",
        "保护" to "Protection",
        "守护" to "Protection",
        "加速" to "Haste",
        "影纱" to "Shadow Veil",
        "吸收" to "Absorb",
        "生命火花" to "Spark of Life",
        "灵力护盾" to "Spirit Shield",
        "灵力盾" to "Spirit Shield",
        "觅心者" to "Heartseeker",
        "奥术集中" to "Arcane Focus",
    )

    fun canonicalizeItemQuery(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        LEGACY_ITEM_ALIASES_TO_EN[trimmed]?.let { return it }
        ALL_BATTLE_ITEMS.firstOrNull {
            it.nameEn.equals(trimmed, ignoreCase = true) ||
                HvDictionary.item(it.nameEn, "zh").equals(trimmed, ignoreCase = true)
        }?.let { return it.nameEn }
        return trimmed
    }

    fun canonicalizeSkillQuery(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        LEGACY_SKILL_ALIASES_TO_EN[trimmed]?.let { return it }
        EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG.firstOrNull {
            it.nameEn.equals(trimmed, ignoreCase = true) ||
                BattleLogTranslator.displayEffectName(it.nameEn, "zh").equals(trimmed, ignoreCase = true)
        }?.let { return it.nameEn }
        return trimmed
    }

    fun canonicalizeMacro(macro: BattleMacro): BattleMacro = macro.copy(
        steps = macro.steps.map { step ->
            when (step) {
                is BattleMacroStep.UseItem -> step.copy(itemQuery = canonicalizeItemQuery(step.itemQuery))
                is BattleMacroStep.CastSelfMagic -> step.copy(skillQuery = canonicalizeSkillQuery(step.skillQuery))
            }
        },
    )

    private fun isSelfOnlySkill(skillId: Int, isFriendlyFlag: Boolean): Boolean {
        // 逃跑虽然按「自身动作」提交，但它不是增益/治疗，不能出现在快捷宏的自身技能候选里
        if (skillId == FLEE_SKILL_ID) return false
        if (skillId in SELF_ONLY_SKILL_IDS) return true
        val school = SKILL_SCHOOL[skillId]
        if (school == MagicSchool.CURATIVE || school == MagicSchool.SUPPORT) return true
        if (school != null) return false
        return isFriendlyFlag
    }

    private fun hasPlayerBuff(page: BattlePage, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return false
        val exactOnly = q == "regen" || q == "再生" || q == "细胞活化"
        return page.playerEffects.any { eff ->
            val en = eff.name.trim().lowercase()
            val zh = BattleLogTranslator.displayEffectName(eff.name, "zh").trim().lowercase()
            if (en == q || zh == q) return@any true
            if (exactOnly) return@any false
            en.contains(q) || zh.contains(q)
        }
    }

    private fun matchesItemName(actualEn: String, query: String): Boolean {
        val canonicalQ = canonicalizeItemQuery(query).trim().lowercase()
        if (canonicalQ.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        // 优先匹配服务端原始英文名，仅在自定义中文输入时才回退中文词典
        if (en == canonicalQ || en.contains(canonicalQ)) return true
        val rawQ = query.trim().lowercase()
        val zh = HvDictionary.item(actualEn, "zh").trim().lowercase()
        return zh == rawQ || zh.contains(rawQ)
    }

    private fun matchesSkillName(actualEn: String, query: String): Boolean {
        val canonicalQ = canonicalizeSkillQuery(query).trim().lowercase()
        if (canonicalQ.isEmpty()) return false
        val en = actualEn.trim().lowercase()
        val rawQ = query.trim().lowercase()
        val zh = BattleLogTranslator.displayEffectName(actualEn, "zh").trim().lowercase()
        // 优先精确匹配服务端原始英文名或中文译名，避免 "Cure" 误命中 "Full-Cure"
        if (en == canonicalQ || zh == rawQ) return true
        if (canonicalQ == "cure" || rawQ == "治愈术") return false
        return en.contains(canonicalQ) || zh.contains(rawQ)
    }

    fun defaultMacros(): List<BattleMacro> = listOf(
        BattleMacro(
            id = "macro_long_draughts",
            name = "三长效饮剂",
            enabled = true,
            triggerMode = MacroTriggerMode.BATCH_ALL,
            steps = listOf(
                BattleMacroStep.UseItem("Health Draught"),
                BattleMacroStep.UseItem("Mana Draught"),
                BattleMacroStep.UseItem("Spirit Draught"),
            ),
        ),
        BattleMacro(
            id = "macro_seq_heal",
            name = "顺序治疗",
            enabled = true,
            triggerMode = MacroTriggerMode.SEQUENTIAL,
            steps = listOf(
                BattleMacroStep.CastSelfMagic("Cure"),
                BattleMacroStep.CastSelfMagic("Full-Cure"),
                BattleMacroStep.UseItem("Health Potion"),
                BattleMacroStep.UseItem("Health Elixir"),
                BattleMacroStep.UseItem("Last Elixir"),
            ),
        ),
        BattleMacro(
            id = "macro_scrolls",
            name = "补齐卷轴",
            enabled = true,
            triggerMode = MacroTriggerMode.BATCH_ALL,
            steps = listOf(
                BattleMacroStep.UseItem("Scroll of Swiftness", skipIfBuffActive = "Hastened"),
                BattleMacroStep.UseItem("Scroll of Protection", skipIfBuffActive = "Protection"),
                BattleMacroStep.UseItem("Scroll of Shadows", skipIfBuffActive = "Shadow Veil"),
                BattleMacroStep.UseItem("Scroll of Absorption", skipIfBuffActive = "Absorbing Ward"),
                BattleMacroStep.UseItem("Scroll of Life", skipIfBuffActive = "Spark of Life"),
            ),
        ),
    )
}
