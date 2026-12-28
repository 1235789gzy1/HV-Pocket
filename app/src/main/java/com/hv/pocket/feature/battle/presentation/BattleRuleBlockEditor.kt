package com.hv.pocket.feature.battle.presentation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.hv.pocket.R
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.EquipmentDictZh
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.EquippedBattleItemsCache
import com.hv.pocket.feature.battle.data.RuleSkillCatalogEntry
import com.hv.pocket.feature.battle.domain.BattleMacroEngine
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.battle.domain.BattleRuleEngine
import com.hv.pocket.feature.battle.domain.ButtonGestureMode
import com.hv.pocket.feature.battle.domain.CompareOp
import com.hv.pocket.feature.battle.domain.BattleType
import com.hv.pocket.feature.battle.domain.ConditionLogic
import com.hv.pocket.feature.battle.domain.GuiAlertSeverity
import com.hv.pocket.feature.battle.domain.RuleAction
import com.hv.pocket.feature.battle.domain.RuleAlertSound
import com.hv.pocket.feature.battle.domain.RuleCondition
import com.hv.pocket.feature.battle.domain.RuleTargetFilter
import com.hv.pocket.feature.battle.domain.RuleTriggerKind
import com.hv.pocket.feature.battle.domain.VitalKind
import java.util.UUID

// ── Scratch / Blockly 配色方案 ────────────────────────────────────────────────
private val ControlColors = listOf(
    Color(0xFFE69B00) to Color(0xFFB87800), // Depth 0: 经典控制琥珀黄
    Color(0xFFEC7A1C) to Color(0xFFBC5A0B), // Depth 1: 嵌套橙
    Color(0xFFD95B26) to Color(0xFFA83E13), // Depth 2+: 深嵌套赤橙
)
private val CondEquipColor = Color(0xFF1F9D97)
private val CondTargetColor = Color(0xFF3992E6)
private val CondPlayerColor = Color(0xFF38A860)
private val CondFieldColor = Color(0xFF5C6BC0)

private val ActionSkillColor = Color(0xFF4C97FF)
private val ActionSkillBorder = Color(0xFF2D72D2)
private val ActionItemColor = Color(0xFF9966FF)
private val ActionItemBorder = Color(0xFF723CD9)
private val ActionBasicColor = Color(0xFF4CB854)
private val ActionBasicBorder = Color(0xFF2F8E37)
private val ActionAlertColor = Color(0xFFE85A6A)
private val ActionAlertBorder = Color(0xFFBE3646)

private fun btr(isZh: Boolean, zh: String, en: String): String = if (isZh) zh else en

private fun RuleAlertSound.displayLabel(isZh: Boolean): String = if (isZh) labelZh else when (this) {
    RuleAlertSound.NOTIFICATION -> "Notification"
    RuleAlertSound.ALARM -> "Alarm"
    RuleAlertSound.CLICK -> "Click"
    RuleAlertSound.BEEP -> "Beep"
}

internal data class EffectPresetOption(
    val label: String,
    val iconUrl: String,
    val enLabel: String = label,
)

internal val DEBUFF_PRESETS: List<EffectPresetOption> = listOf(
    EffectPresetOption("陷危", "/y/e/imperil.png", "Imperiled"),
    EffectPresetOption("虚弱", "/y/e/weaken.png", "Weakened"),
    EffectPresetOption("缓慢", "/y/e/slow.png", "Slowed"),
    EffectPresetOption("沉眠", "/y/e/sleep.png", "Asleep"),
    EffectPresetOption("沉默", "/y/e/silence.png", "Silenced"),
    EffectPresetOption("盲目", "/y/e/blind.png", "Blinded"),
    EffectPresetOption("混乱", "/y/e/confuse.png", "Confused"),
    EffectPresetOption("枯竭", "/y/e/drainhp.png", "Drained"),
    EffectPresetOption("固定", "/y/e/magnet.png", "Immobilized"),
    // 武器战技与装备特效
    EffectPresetOption("眩晕", "/y/e/wpn_stun.png", "Stunned"),
    EffectPresetOption("流血", "/y/e/wpn_bleed.png", "Bleeding Wound"),
    EffectPresetOption("破甲", "/y/e/wpn_ap.png", "Penetrated Armor"),
    EffectPresetOption("蔓延毒液", "/y/e/poison.png", "Spreading Poison"),
    EffectPresetOption("魔力合流", "/y/e/coalescemana.png", "Coalesced Mana"),
    EffectPresetOption("生命吸取", "/y/e/drainhp.png", "Vital Theft"),
    EffectPresetOption("魔力吸取", "/y/e/drainmp.png", "Ether Theft"),
    EffectPresetOption("灵力吸取", "/y/e/drainsp.png", "Spirit Theft"),
    // 元素与法术触发特效
    EffectPresetOption("冰封肢体", "/y/e/coldslow.png", "Freezing Limbs"),
    EffectPresetOption("灼烧皮肤", "/y/e/firedot.png", "Searing Skin"),
    EffectPresetOption("湍流空气", "/y/e/windmiss.png", "Turbulent Air"),
    EffectPresetOption("深度灼伤", "/y/e/elecweak.png", "Deep Burns"),
    EffectPresetOption("防御突破", "/y/e/holybreach.png", "Breached Defense"),
    EffectPresetOption("钝化攻击", "/y/e/darknerf.png", "Blunted Attack"),
    EffectPresetOption("燃烧灵魂", "/y/e/soulfire.png", "Burning Soul"),
    EffectPresetOption("成熟灵魂", "/y/e/ripesoul.png", "Ripened Soul"),
)

internal val BUFF_PRESETS: List<EffectPresetOption> = listOf(
    EffectPresetOption("引导", "/y/e/channeling.png", "Channeling"),
    EffectPresetOption("生命火花", "/y/e/sparklife.png", "Spark of Life"),
    EffectPresetOption("细胞活化", "/y/e/regen.png", "Regen"),
    EffectPresetOption("加速", "/y/e/haste.png", "Haste"),
    EffectPresetOption("守护", "/y/e/protection.png", "Protection"),
    EffectPresetOption("影纱", "/y/e/shadowveil.png", "Shadow Veil"),
    EffectPresetOption("吸收结界", "/y/e/absorb.png", "Absorb"),
    EffectPresetOption("灵力盾", "/y/e/spiritshield.png", "Spirit Shield"),
    EffectPresetOption("奥术集中", "/y/e/arcanemeditation.png", "Arcane Focus"),
    EffectPresetOption("觅心者", "/y/e/heartseeker.png", "Heartseeker"),
    EffectPresetOption("海扁（泡泡糖）", "/y/e/kickingass.png", "Kicking Ass"),
    EffectPresetOption("御谜士的祝福", "/y/e/riddlemaster.png", "Riddlemaster's Blessing"),
    EffectPresetOption("生命恢复", "/y/e/healthpot.png", "Regeneration"),
    EffectPresetOption("魔力恢复", "/y/e/manapot.png", "Replenishment"),
    EffectPresetOption("灵力恢复", "/y/e/spiritpot.png", "Refreshment"),
    EffectPresetOption("火焰注入", "/y/e/infusion_fire.png", "Fire Infusion"),
    EffectPresetOption("冰霜缠绕", "/y/e/infusion_cold.png", "Cold Infusion"),
    EffectPresetOption("雷电缠身", "/y/e/infusion_elec.png", "Elec Infusion"),
    EffectPresetOption("暴风环绕", "/y/e/infusion_wind.png", "Wind Infusion"),
    EffectPresetOption("神圣附体", "/y/e/infusion_holy.png", "Holy Infusion"),
    EffectPresetOption("黑暗笼罩", "/y/e/infusion_dark.png", "Dark Infusion"),
    EffectPresetOption("魔力回流", "/y/e/ethertap.png", "Ether Tap"),
)

private val WEAPON_CAT_ZH_TO_EN: Map<String, String> = mapOf(
    "法杖" to "Staff",
    "单手武器" to "1H Weapon",
    "双手武器" to "2H Weapon",
    "盾牌" to "Shield",
    "空手/无" to "None / Unarmed",
    "小圆盾" to "Buckler",
    "鸢盾" to "Kite Shield",
    "力场盾" to "Force Shield",
    "斧" to "Axe",
    "棍" to "Club",
    "西洋剑" to "Rapier",
    "短剑" to "Shortsword",
    "胁差" to "Wakizashi",
    "匕首" to "Dagger",
    "长剑" to "Longsword",
    "太刀" to "Katana",
    "刺剑" to "Estoc",
    "战锤" to "Mace",
    "镰刀" to "Scythe",
    "战斧" to "Battleaxe",
    "长戟" to "Halberd",
)

private fun displayWeaponCategoryLocal(raw: String, isZh: Boolean): String {
    if (isZh) return displayWeaponCategory(raw)
    val trimmed = raw.trim()
    return WEAPON_CAT_ZH_TO_EN[trimmed] ?: trimmed
}

private fun displayEquipAffixLocal(raw: String, isPrefix: Boolean, language: String, isZh: Boolean): String {
    if (isZh) return HvDictionary.equipment(raw, language)
    val trimmed = raw.trim()
    val dict = if (isPrefix) EquipmentDictZh.prefixes else EquipmentDictZh.suffixes
    val matchedEn = dict.entries.firstOrNull { it.value == trimmed }?.key
    if (matchedEn != null) {
        return matchedEn.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }
    return trimmed
}

private fun displayEffectLocalized(raw: String, language: String, isZh: Boolean): String {
    if (isZh) return BattleLogTranslator.displayEffectName(raw, language)
    val trimmed = raw.trim()
    (DEBUFF_PRESETS + BUFF_PRESETS)
        .firstOrNull { it.label.equals(trimmed, ignoreCase = true) }
        ?.let { return it.enLabel }
    return BattleLogTranslator.displayEffectName(trimmed, language)
}

private fun displayVitalKindLocal(kind: VitalKind, isZh: Boolean): String = if (isZh) {
    displayVitalKind(kind)
} else {
    when (kind) {
        VitalKind.HP -> "HP"
        VitalKind.MP -> "MP"
        VitalKind.SP -> "SP"
        VitalKind.OVERCHARGE -> "OC"
    }
}

private fun displayItemCategoryLocal(catKey: String, isZh: Boolean): String = when (catKey) {
    "已携带" -> btr(isZh, "已携带", "Equipped")
    "全部" -> btr(isZh, "全部", "All")
    "宝石" -> btr(isZh, "宝石", "Gems")
    "回复品" -> btr(isZh, "回复品", "Restoratives")
    "魔药" -> btr(isZh, "魔药", "Infusions")
    "卷轴" -> btr(isZh, "卷轴", "Scrolls")
    else -> catKey
}

private fun skillCategoryKey(skill: RuleSkillCatalogEntry): String = when {
    skill.nameEn.equals("T3", ignoreCase = true) ||
        skill.nameEn.equals("T2", ignoreCase = true) ||
        skill.nameEn.equals("T1", ignoreCase = true) -> "元素法术"
    skill.skillId in 111..163 -> "元素法术"
    skill.skillId in 2101..2599 -> "武器战技"
    skill.skillId in 211..233 -> "减益"
    skill.skillId in 311..432 -> "治疗/增益"
    skill.skillId in 1001..1199 -> "特殊"
    else -> "其他"
}

private fun displaySkillCategoryLocal(catKey: String, isZh: Boolean): String = when (catKey) {
    "全部" -> btr(isZh, "全部", "All")
    "元素法术" -> btr(isZh, "元素法术", "Elemental")
    "武器战技" -> btr(isZh, "武器战技", "Weapon")
    "减益" -> btr(isZh, "减益", "Debuffs")
    "治疗/增益" -> btr(isZh, "治疗/增益", "Heal/Buff")
    "特殊" -> btr(isZh, "特殊", "Special")
    "其他" -> btr(isZh, "其他", "Other")
    else -> catKey
}

private fun formatTargetFilterLocal(filter: RuleTargetFilter?, language: String, isZh: Boolean): String = when (filter) {
    null -> ""
    is RuleTargetFilter.ByEffect -> {
        val eff = displayEffectLocalized(filter.effectName, language, isZh)
        if (isZh) {
            val yn = if (filter.negated) "无" else "有"
            "【选${yn}「$eff」怪】"
        } else {
            val yn = if (filter.negated) "without" else "with"
            "[Target $yn $eff]"
        }
    }
    RuleTargetFilter.LowestHp -> btr(isZh, "【选血量最低怪】", "[Lowest HP]")
    RuleTargetFilter.HighestHp -> btr(isZh, "【选血量最高怪】", "[Highest HP]")
    RuleTargetFilter.Elite -> btr(isZh, "【选精英怪】", "[Elite]")
    is RuleTargetFilter.ByPosition -> if (isZh) {
        if (filter.reverse) "【选倒数第${filter.index}怪】" else "【选正序第${filter.index}怪】"
    } else {
        if (filter.reverse) "[Slot #${filter.index} from end]" else "[Slot #${filter.index}]"
    }
    is RuleTargetFilter.PriorityChain -> btr(
        isZh,
        "【优先选怪(${filter.tiers.size}级)】",
        "[Priority (${filter.tiers.size} tiers)]",
    )
}

private fun formatConditionLocal(c: RuleCondition, language: String, isZh: Boolean): String {
    val yn = if (c.negated) btr(isZh, "否", "No") else btr(isZh, "是", "Yes")
    return when (c) {
        is RuleCondition.WeaponCategoryIs -> "${btr(isZh, "主手", "Main")} $yn ${displayWeaponCategoryLocal(c.category, isZh)}"
        is RuleCondition.WeaponPrefixIs -> "${btr(isZh, "主手前缀", "Main Prefix")} $yn ${displayEquipAffixLocal(c.prefix, true, language, isZh)}"
        is RuleCondition.WeaponSuffixIs -> "${btr(isZh, "主手后缀", "Main Suffix")} $yn ${displayEquipAffixLocal(c.suffix, false, language, isZh)}"
        is RuleCondition.OffHandCategoryIs -> "${btr(isZh, "副手", "Offhand")} $yn ${displayWeaponCategoryLocal(c.category, isZh)}"
        is RuleCondition.OffHandPrefixIs -> "${btr(isZh, "副手前缀", "Offhand Prefix")} $yn ${displayEquipAffixLocal(c.prefix, true, language, isZh)}"
        is RuleCondition.OffHandSuffixIs -> "${btr(isZh, "副手后缀", "Offhand Suffix")} $yn ${displayEquipAffixLocal(c.suffix, false, language, isZh)}"
        is RuleCondition.TargetHasEffect -> "${btr(isZh, "怪物", "Target")} $yn ${displayEffectLocalized(c.effectName, language, isZh)}"
        is RuleCondition.TargetHpCompare -> "${btr(isZh, "怪物HP", "Target HP")} ${c.op.symbol} ${c.percent}%"
        is RuleCondition.TargetIsElite -> "${btr(isZh, "怪物", "Target")} $yn ${btr(isZh, "精英", "Elite")}"
        is RuleCondition.PlayerHasEffect -> "${btr(isZh, "自身", "Self")} $yn ${displayEffectLocalized(c.effectName, language, isZh)}"
        is RuleCondition.PlayerVitalCompare -> "${btr(isZh, "自身", "Self ")}${displayVitalKindLocal(c.vital, isZh)} ${c.op.symbol} ${c.percent}%"
        is RuleCondition.PlayerSparkTriggered -> "${btr(isZh, "生命火花", "Spark of Life")} $yn ${btr(isZh, "已触发", "Triggered")}"
        is RuleCondition.EnemyCountCompare -> "${btr(isZh, "存活怪数", "Alive Enemies")} ${c.op.symbol} ${c.count}"
        is RuleCondition.SkillReady -> {
            val isItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                it.nameEn.equals(c.skillQuery, ignoreCase = true) ||
                    HvDictionary.item(it.nameEn, "zh").equals(c.skillQuery, ignoreCase = true)
            }
            val disp = if (isItem) {
                HvDictionary.item(BattleMacroEngine.canonicalizeItemQuery(c.skillQuery), language)
            } else {
                displayEffectLocalized(c.skillQuery, language, isZh)
            }
            "${btr(isZh, "可用", "Ready")} $yn $disp"
        }
        is RuleCondition.AllEnemiesHaveEffect -> {
            val eff = displayEffectLocalized(c.effectName, language, isZh)
            if (c.negated) {
                btr(isZh, "存在怪物缺少 $eff", "Any enemy lacks $eff")
            } else {
                btr(isZh, "所有怪物都有 $eff", "All enemies have $eff")
            }
        }
        is RuleCondition.PlayerEffectDurationCompare ->
            "${btr(isZh, "自身", "Self ")}${displayEffectLocalized(c.effectName, language, isZh)} ${c.op.symbol} ${c.turns}T"
        is RuleCondition.TargetEffectDurationCompare ->
            "${btr(isZh, "怪物", "Target ")}${displayEffectLocalized(c.effectName, language, isZh)} ${c.op.symbol} ${c.turns}T"
        is RuleCondition.PlayerSpiritActive -> "${btr(isZh, "灵动架势", "Spirit Stance")} $yn ${btr(isZh, "已开启", "Active")}"
        is RuleCondition.RoundCompare -> if (isZh) "轮次 ${c.op.symbol} 第${c.round}轮" else "Round ${c.op.symbol} ${c.round}"
        is RuleCondition.TargetNameMatches -> "${btr(isZh, "怪物名称", "Target Name")} $yn ${c.nameQuery}"
        is RuleCondition.BattleTypeIs -> {
            val label = BattleType.fromQuery(c.battleType)?.label(isZh) ?: c.battleType
            "${btr(isZh, "战局", "Battle")} $yn $label"
        }
        is RuleCondition.EliteCountCompare -> "${btr(isZh, "精英数", "Elites")} ${c.op.symbol} ${c.count}"
        is RuleCondition.TowerFloorCompare -> if (isZh) "塔层 ${c.op.symbol} 第${c.floor}层" else "Floor ${c.op.symbol} ${c.floor}"
        is RuleCondition.PlayerLevelCompare -> "${btr(isZh, "等级", "Lv.")} ${c.op.symbol} ${c.level}"
        is RuleCondition.DefeatedCountCompare -> "${btr(isZh, "已击杀", "Defeated")} ${c.op.symbol} ${c.count}"
        is RuleCondition.TargetSlotCompare -> "${btr(isZh, "站位", "Slot")} ${c.op.symbol} #${c.slot}"
        is RuleCondition.RoundLeftCompare -> "${btr(isZh, "剩余轮次", "Rounds Left")} ${c.op.symbol} ${c.rounds}"
        is RuleCondition.RoundTotalCompare -> "${btr(isZh, "总轮次", "Total Rounds")} ${c.op.symbol} ${c.rounds}"
        is RuleCondition.DifficultyIs -> "${btr(isZh, "难度", "Difficulty")} $yn ${c.difficulty}"
        is RuleCondition.Disabled -> btr(isZh, "🚫 禁用", "🚫 Disabled")
    }
}

private fun formatActionLocal(a: RuleAction, language: String, isZh: Boolean): String = when (a) {
    is RuleAction.CastSkill -> {
        val t = formatTargetFilterLocal(a.targetFilter, language, isZh)
        val s = displayEffectLocalized(a.skillQuery, language, isZh)
        if (t.isNotBlank()) "${btr(isZh, "释放", "Cast")} $s $t" else "${btr(isZh, "释放", "Cast")} $s"
    }
    is RuleAction.CastSequence -> {
        val t = formatTargetFilterLocal(a.targetFilter, language, isZh)
        val seq = a.skillQueries.joinToString(" → ") { q ->
            val canonical = BattleMacroEngine.canonicalizeItemQuery(q)
            val isItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any { it.nameEn.equals(canonical, ignoreCase = true) }
            if (isItem) HvDictionary.item(canonical, language) else displayEffectLocalized(q, language, isZh)
        }
        if (t.isNotBlank()) "${btr(isZh, "顺序", "Seq")}: $seq $t" else "${btr(isZh, "顺序", "Seq")}: $seq"
    }
    is RuleAction.UseItem -> {
        val canonical = BattleMacroEngine.canonicalizeItemQuery(a.itemQuery)
        val slot = a.slotKey?.takeIf { it.isNotBlank() }?.let { "[${EquippedBattleItemsCache.formatSlotLabel(it)}] " }.orEmpty()
        "${btr(isZh, "使用", "Use")} $slot${HvDictionary.item(canonical, language)}"
    }
    is RuleAction.UseItemsBatch -> {
        val entries = a.itemQueries.joinToString(" + ") { q ->
            val isItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                it.nameEn.equals(q, ignoreCase = true) ||
                    HvDictionary.item(it.nameEn, "zh").equals(q, ignoreCase = true)
            }
            if (isItem) HvDictionary.item(BattleMacroEngine.canonicalizeItemQuery(q), language)
            else BattleLogTranslator.displayEffectName(q, language)
        }
        val targetSuffix = formatTargetFilterLocal(a.targetFilter, language, isZh)
        "${btr(isZh, "同时使用", "Use Together")}: $entries$targetSuffix"
    }
    is RuleAction.BasicAction -> {
        val m = when (a.mode.lowercase()) {
            "attack" -> btr(isZh, "普通攻击", "Attack")
            "spirit_on" -> btr(isZh, "开启灵动架势", "Enable Spirit Stance")
            "spirit_off" -> btr(isZh, "关闭灵动架势", "Disable Spirit Stance")
            "spirit" -> btr(isZh, "切换灵动架势", "Toggle Spirit Stance")
            "defend" -> btr(isZh, "防御", "Defend")
            "focus" -> btr(isZh, "专注", "Focus")
            else -> a.mode
        }
        val t = formatTargetFilterLocal(a.targetFilter, language, isZh)
        if (t.isNotBlank()) "$m $t" else m
    }
    is RuleAction.GuiAlert -> {
        val locTitle = BattleRuleEngine.localizePresetText(a.title, isZh)
        val locMsg = BattleRuleEngine.localizePresetText(a.message, isZh)
        "${btr(isZh, "弹窗", "Alert")}: [$locTitle] $locMsg"
    }
    is RuleAction.GuiToast -> "${btr(isZh, "提示", "Toast")}: ${a.message}"
    is RuleAction.PauseHoldAttack -> btr(isZh, "暂停长按连击", "Pause Hold-Attack")
    is RuleAction.StopAllLoops -> btr(isZh, "停止所有循环", "Stop All Loops")
    is RuleAction.PlaySound -> "🔊 ${RuleAlertSound.fromName(a.sound).displayLabel(isZh)} (${a.volumePercent}%)"
    is RuleAction.Vibrate -> "📳 ${btr(isZh, "振动", "Vibrate")} ${a.durationMs}ms"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalizedEffectPresetStrip(
    options: List<EffectPresetOption>,
    selectedLabel: String,
    isZh: Boolean,
    onPick: (String) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { opt ->
            val selected = selectedLabel.equals(opt.label, ignoreCase = true) ||
                selectedLabel.equals(opt.enLabel, ignoreCase = true)
            val disp = if (isZh) opt.label else opt.enLabel
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.clickable { onPick(opt.label) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (opt.iconUrl.isNotBlank()) {
                        AsyncImage(
                            model = fullHvUrl(opt.iconUrl),
                            contentDescription = disp,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                    Text(
                        text = disp,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun resolveEffectIconUrl(effectQuery: String): String? {
    val q = effectQuery.trim().lowercase()
    if (q.isEmpty()) return null
    val all = DEBUFF_PRESETS + BUFF_PRESETS
    all.firstOrNull {
        it.label.equals(q, ignoreCase = true) || it.enLabel.equals(q, ignoreCase = true)
    }?.let { return it.iconUrl }
    val zh = BattleLogTranslator.displayEffectName(effectQuery, "zh").trim().lowercase()
    all.firstOrNull { it.label.equals(zh, ignoreCase = true) }?.let { return it.iconUrl }
    return when {
        q == "regeneration" || zh == "生命饮剂" || zh == "生命恢复" -> "/y/e/healthpot.png"
        q == "replenishment" || zh == "魔力饮剂" || zh == "法力饮剂" || zh == "魔力恢复" -> "/y/e/manapot.png"
        q == "refreshment" || zh == "灵力饮剂" || zh == "灵力恢复" -> "/y/e/spiritpot.png"
        q.contains("imperil") -> "/y/e/imperil.png"
        q.contains("weaken") -> "/y/a/0333.png"
        q.contains("slow") -> "/y/a/0233.png"
        q.contains("sleep") -> "/y/a/0433.png"
        q.contains("silence") -> "/y/a/0833.png"
        q.contains("blind") -> "/y/a/0933.png"
        q.contains("spark") -> "/y/e/sparklife.png"
        q == "regen" || zh == "细胞活化" || zh == "再生" -> "/y/e/regen.png"
        q.contains("haste") -> "/y/e/haste.png"
        q.contains("shadow") -> "/y/e/shadowveil.png"
        q.contains("channel") -> "/y/e/channeling.png"
        q.contains("protect") -> "/y/e/protection.png"
        else -> null
    }
}

private fun resolveSkillIconUrl(
    skillQuery: String,
    catalog: List<RuleSkillCatalogEntry>,
    language: String,
): String? {
    val q = skillQuery.trim().lowercase()
    if (q.isEmpty()) return null
    return catalog.firstOrNull { entry ->
        val en = entry.nameEn.lowercase()
        val zh = BattleLogTranslator.displayEffectName(entry.nameEn, language).lowercase()
        en == q || zh == q || en.contains(q) || zh.contains(q)
    }?.iconUrl?.takeIf { it.isNotBlank() }
}

private fun fullHvUrl(path: String): String =
    if (path.startsWith("http://") || path.startsWith("https://")) path
    else "https://hentaiverse.org${if (path.startsWith("/")) path else "/$path"}"

// ── 不可变规则树操作辅助函数（支持任意层级嵌套） ───────────────────────────────

private fun updateNodeById(
    root: BattleRule,
    targetId: String,
    transform: (BattleRule) -> BattleRule,
): BattleRule {
    if (root.id == targetId) return transform(root)
    if (root.childRules.isEmpty()) return root
    return root.copy(
        childRules = root.childRules.map { updateNodeById(it, targetId, transform) },
    )
}

private fun removeNodeById(root: BattleRule, targetId: String): BattleRule {
    if (root.childRules.isEmpty()) return root
    return root.copy(
        childRules = root.childRules
            .filterNot { it.id == targetId }
            .map { removeNodeById(it, targetId) },
    )
}

private fun moveChildInParent(root: BattleRule, childId: String, delta: Int): BattleRule {
    val idx = root.childRules.indexOfFirst { it.id == childId }
    if (idx >= 0) {
        val target = (idx + delta).coerceIn(0, root.childRules.lastIndex)
        if (target == idx) return root
        val mutable = root.childRules.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return root.copy(childRules = mutable)
    }
    return root.copy(childRules = root.childRules.map { moveChildInParent(it, childId, delta) })
}

private fun findNodeById(root: BattleRule, targetId: String): BattleRule? {
    if (root.id == targetId) return root
    for (child in root.childRules) {
        findNodeById(child, targetId)?.let { return it }
    }
    return null
}

private sealed interface RuleSwapSelection {
    data class Node(val nodeId: String) : RuleSwapSelection
    data class Condition(val nodeId: String, val index: Int) : RuleSwapSelection
    data class Action(val nodeId: String) : RuleSwapSelection
}

/** 等待二次确认的删除请求：删除积木 / 触发器 / 动作都必须先确认。 */
private sealed interface PendingRuleDelete {
    data class Node(val nodeId: String) : PendingRuleDelete
    data class Condition(val nodeId: String, val index: Int) : PendingRuleDelete
    data class Action(val nodeId: String, val index: Int) : PendingRuleDelete
}

/** 拖动来源：积木层级 / 单个触发器 / 单个执行动作。 */
private sealed interface RuleDragSource {
    data class Node(val nodeId: String) : RuleDragSource
    data class Condition(val nodeId: String, val index: Int) : RuleDragSource
    data class Action(val nodeId: String, val index: Int) : RuleDragSource
}

private fun ruleDragKey(source: RuleDragSource): String = when (source) {
    is RuleDragSource.Node -> "node:${source.nodeId}"
    is RuleDragSource.Condition -> "cond:${source.nodeId}:${source.index}"
    is RuleDragSource.Action -> "act:${source.nodeId}:${source.index}"
}

/** 积木层级落点模式：插到目标上方 / 与目标交换 / 插到目标下方。 */
private enum class NodeDropMode {
    INSERT_BEFORE,
    SWAP,
    INSERT_AFTER,
}

/** 一次拖动结束请求：把 [source] 放到 [targetKey] 所在位置。 */
private data class RuleDropRequest(
    val source: RuleDragSource,
    val targetKey: String,
    val dropMode: NodeDropMode = NodeDropMode.SWAP,
)

/**
 * 规则积木的拖动状态（编辑页单实例）。
 * 所有可拖动块把自己 bounds 按 [ruleDragKey] 登记进来；拖动结束用当前指针屏幕坐标命中目标块，
 * 并支持拖近视口顶部/底部自动平滑滚动与三段式落点（上 30% 插到上方 / 中间 40% 交换 / 下 30% 插到下方）。
 */
private object RuleDragTracker {
    val bounds: MutableMap<String, androidx.compose.ui.geometry.Rect> = mutableMapOf()
    var source by mutableStateOf<RuleDragSource?>(null)
    var offsetX by mutableStateOf(0f)
    var offsetY by mutableStateOf(0f)
    /** 当前手指在屏幕（root）坐标系中的位置，用于边缘自动滚动与落点命中。 */
    var pointerX by mutableStateOf(0f)
    var pointerY by mutableStateOf(0f)
    var targetKey by mutableStateOf<String?>(null)
    var targetDropMode by mutableStateOf(NodeDropMode.SWAP)
    var dropRequest by mutableStateOf<RuleDropRequest?>(null)
    /** 每次拖放结束且实际发生过位移时递增，通知外层自动退出选中态（即使松手放回原位）。 */
    var draggedEndToken by mutableStateOf(0L)

    @Volatile
    private var suppressClickUntil: Long = 0L

    /** 拖动起点的自身原始区域（固定值，避免块自身位移污染命中测试）。 */
    private var startRect: androidx.compose.ui.geometry.Rect? = null
    private var maxDragDistSq: Float = 0f

    fun start(src: RuleDragSource) {
        source = src
        offsetX = 0f
        offsetY = 0f
        targetKey = null
        targetDropMode = NodeDropMode.SWAP
        maxDragDistSq = 0f
        val rect = bounds[ruleDragKey(src)]
        startRect = rect
        if (rect != null) {
            pointerX = rect.left + rect.width / 2f
            pointerY = rect.center.y
        }
    }

    private fun isCompatibleTarget(src: RuleDragSource, targetKey: String): Boolean {
        val targetType = targetKey.substringBefore(':')
        return when (src) {
            is RuleDragSource.Node -> targetType == "node"
            is RuleDragSource.Condition -> targetType == "cond" || targetType == "node"
            is RuleDragSource.Action -> targetType == "act" || targetType == "node"
        }
    }

    private fun updateHitTest(): Boolean {
        val src = source ?: return false
        val selfKey = ruleDragKey(src)
        val pt = Offset(pointerX, pointerY)
        // 指针仍在原位矩形内且尚未滚离原位 -> 放回原位，不触发误交换
        val hit = if (startRect?.contains(pt) == true && maxDragDistSq < 1600f) {
            null
        } else {
            bounds.entries
                .asSequence()
                .filter { (key, rect) ->
                    key != selfKey && isCompatibleTarget(src, key) && rect.contains(pt)
                }
                .minByOrNull { (_, rect) -> rect.width * rect.height }
        }
        val nextTarget = hit?.key
        val nextMode = if (src is RuleDragSource.Node && hit != null) {
            val rect = hit.value
            val ratio = if (rect.height > 1f) ((pt.y - rect.top) / rect.height).coerceIn(0f, 1f) else 0.5f
            when {
                ratio < 0.30f -> NodeDropMode.INSERT_BEFORE
                ratio > 0.70f -> NodeDropMode.INSERT_AFTER
                else -> NodeDropMode.SWAP
            }
        } else {
            NodeDropMode.SWAP
        }
        val changed = (nextTarget != targetKey || nextMode != targetDropMode) && nextTarget != null
        targetKey = nextTarget
        targetDropMode = nextMode
        return changed
    }

    /** 2D 拖动命中测试。 */
    fun drag(deltaX: Float, deltaY: Float): Boolean {
        offsetX += deltaX
        offsetY += deltaY
        pointerX += deltaX
        pointerY += deltaY
        val distSq = offsetX * offsetX + offsetY * offsetY
        if (distSq > maxDragDistSq) maxDragDistSq = distSq
        return updateHitTest()
    }

    /** 自动滚动消费了 scrolledY 像素后，补偿 offsetY 使被拖动块紧跟手指，并重算落点。 */
    fun onAutoScroll(scrolledY: Float) {
        if (source == null || scrolledY == 0f) return
        offsetY += scrolledY
        startRect = startRect?.translate(0f, -scrolledY)
        val distSq = offsetX * offsetX + offsetY * offsetY
        if (distSq > maxDragDistSq) maxDragDistSq = distSq
        updateHitTest()
    }

    fun end() {
        val src = source
        val target = targetKey
        val mode = targetDropMode
        val wasDragged = maxDragDistSq > 256f // 实际拖动超过 16px
        if (src != null && target != null && target != ruleDragKey(src)) {
            dropRequest = RuleDropRequest(src, target, mode)
        }
        if (wasDragged) {
            draggedEndToken += 1L
        }
        // 拖动结束后短暂屏蔽点击：否则抬手会被内层 clickable 当成一次普通点击（例如弹出编辑框）
        suppressClickUntil = System.currentTimeMillis() + 350L
        reset()
    }

    /** 拖动刚结束的瞬间不要响应点击。 */
    fun shouldSuppressClick(): Boolean = System.currentTimeMillis() < suppressClickUntil

    fun reset() {
        source = null
        offsetX = 0f
        offsetY = 0f
        targetKey = null
        targetDropMode = NodeDropMode.SWAP
        startRect = null
        maxDragDistSq = 0f
    }

    fun isDragging(src: RuleDragSource): Boolean = source == src
}

private fun isDescendant(node: BattleRule, targetId: String): Boolean {
    if (node.id == targetId) return true
    return node.childRules.any { isDescendant(it, targetId) }
}

private fun replaceNodeById(root: BattleRule, idA: String, replA: BattleRule, idB: String, replB: BattleRule): BattleRule {
    return when (root.id) {
        idA -> replA
        idB -> replB
        else -> if (root.childRules.isEmpty()) root else root.copy(
            childRules = root.childRules.map { replaceNodeById(it, idA, replA, idB, replB) },
        )
    }
}

/** 若 idA 与 idB 是同一父节点下的兄弟子规则，则执行插入式重排（移除 idA 并插到 idB 位置，其余顺延）。 */
private fun reorderSiblingNodes(node: BattleRule, idA: String, idB: String): BattleRule? {
    val idxA = node.childRules.indexOfFirst { it.id == idA }
    val idxB = node.childRules.indexOfFirst { it.id == idB }
    if (idxA >= 0 && idxB >= 0 && idxA != idxB) {
        val list = node.childRules.toMutableList()
        val moved = list.removeAt(idxA)
        list.add(idxB.coerceIn(0, list.size), moved)
        return node.copy(childRules = list)
    }
    for (i in node.childRules.indices) {
        val updatedChild = reorderSiblingNodes(node.childRules[i], idA, idB)
        if (updatedChild != null) {
            val nextChildren = node.childRules.toMutableList()
            nextChildren[i] = updatedChild
            return node.copy(childRules = nextChildren)
        }
    }
    return null
}

/** 调整两个层级节点顺序：同父节点下走插入式重排（其余顺延）；跨层级或父子关系则互换。 */
private fun swapRuleNodes(root: BattleRule, idA: String, idB: String): BattleRule {
    if (idA == idB) return root
    reorderSiblingNodes(root, idA, idB)?.let { return it }
    val nodeA = findNodeById(root, idA) ?: return root
    val nodeB = findNodeById(root, idB) ?: return root
    return if (isDescendant(nodeA, idB) || isDescendant(nodeB, idA)) {
        val afterA = updateNodeById(root, idA) {
            it.copy(logic = nodeB.logic, conditions = nodeB.conditions)
                .withActions(nodeB.effectiveActions)
        }
        updateNodeById(afterA, idB) {
            it.copy(logic = nodeA.logic, conditions = nodeA.conditions)
                .withActions(nodeA.effectiveActions)
        }
    } else {
        replaceNodeById(root, idA, nodeB, idB, nodeA)
    }
}

/** 调整两个触发器位置：同节点内走插入式重排（其余顺延）；跨层级则互换。 */
private fun swapRuleConditions(
    root: BattleRule,
    nodeAId: String,
    idxA: Int,
    nodeBId: String,
    idxB: Int,
): BattleRule {
    if (nodeAId == nodeBId) {
        if (idxA == idxB) return root
        return updateNodeById(root, nodeAId) { n ->
            if (idxA !in n.conditions.indices || idxB !in n.conditions.indices) return@updateNodeById n
            val list = n.conditions.toMutableList()
            val moved = list.removeAt(idxA)
            list.add(idxB.coerceIn(0, list.size), moved)
            n.copy(conditions = list)
        }
    }
    val condA = findNodeById(root, nodeAId)?.conditions?.getOrNull(idxA) ?: return root
    val condB = findNodeById(root, nodeBId)?.conditions?.getOrNull(idxB) ?: return root
    val step1 = updateNodeById(root, nodeAId) { n ->
        n.copy(conditions = n.conditions.mapIndexed { i, c -> if (i == idxA) condB else c })
    }
    return updateNodeById(step1, nodeBId) { n ->
        n.copy(conditions = n.conditions.mapIndexed { i, c -> if (i == idxB) condA else c })
    }
}

/** 将一个触发器移动到另一个层级节点。 */
private fun moveRuleConditionToNode(
    root: BattleRule,
    fromNodeId: String,
    idx: Int,
    toNodeId: String,
): BattleRule {
    if (fromNodeId == toNodeId) return root
    val cond = findNodeById(root, fromNodeId)?.conditions?.getOrNull(idx) ?: return root
    val removed = updateNodeById(root, fromNodeId) { n ->
        n.copy(conditions = n.conditions.filterIndexed { i, _ -> i != idx })
    }
    return updateNodeById(removed, toNodeId) { n ->
        n.copy(conditions = n.conditions + cond)
    }
}

/** 交换两个层级的操作动作（整组动作一起交换，支持移入空动作层级）。 */
private fun swapRuleActions(root: BattleRule, nodeAId: String, nodeBId: String): BattleRule {
    if (nodeAId == nodeBId) return root
    val actA = findNodeById(root, nodeAId)?.effectiveActions.orEmpty()
    val actB = findNodeById(root, nodeBId)?.effectiveActions.orEmpty()
    val step1 = updateNodeById(root, nodeAId) { it.withActions(actB) }
    return updateNodeById(step1, nodeBId) { it.withActions(actA) }
}

/** 将 [newNode] 插入到 [targetId] 所在父级中的上方或下方。 */
private fun insertChildRelativeToTarget(
    current: BattleRule,
    targetId: String,
    newNode: BattleRule,
    insertBefore: Boolean,
): BattleRule? {
    val idx = current.childRules.indexOfFirst { it.id == targetId }
    if (idx >= 0) {
        val list = current.childRules.toMutableList()
        val insertIdx = if (insertBefore) idx else idx + 1
        list.add(insertIdx.coerceIn(0, list.size), newNode)
        return current.copy(childRules = list)
    }
    for (i in current.childRules.indices) {
        val updated = insertChildRelativeToTarget(current.childRules[i], targetId, newNode, insertBefore)
        if (updated != null) {
            val nextChildren = current.childRules.toMutableList()
            nextChildren[i] = updated
            return current.copy(childRules = nextChildren)
        }
    }
    return null
}

/** 穿插移动：把 [sourceId] 从原位置移出，插到 [targetId] 上方或下方（支持跨层级，自动防循环嵌套）。 */
private fun insertRuleNodeRelative(
    root: BattleRule,
    sourceId: String,
    targetId: String,
    insertBefore: Boolean,
): BattleRule {
    if (sourceId == targetId || sourceId == root.id) return root
    val sourceNode = findNodeById(root, sourceId) ?: return root
    if (isDescendant(sourceNode, targetId)) return root
    val withoutSource = removeNodeById(root, sourceId)
    if (targetId == withoutSource.id) {
        val nextChildren = if (insertBefore) {
            listOf(sourceNode) + withoutSource.childRules
        } else {
            withoutSource.childRules + sourceNode
        }
        return withoutSource.copy(childRules = nextChildren)
    }
    return insertChildRelativeToTarget(withoutSource, targetId, sourceNode, insertBefore) ?: root
}

/** 拖动落点分发：把拖动的块放到命中位置上（层级节点支持穿插上方/下方或交换）。 */
private fun applyRuleDrop(
    root: BattleRule,
    source: RuleDragSource,
    targetKey: String,
    dropMode: NodeDropMode = NodeDropMode.SWAP,
): BattleRule {
    val parts = targetKey.split(":")
    val targetType = parts.getOrNull(0)
    val targetNodeId = parts.getOrNull(1)
    val targetIndex = parts.getOrNull(2)?.toIntOrNull()
    if (targetNodeId.isNullOrBlank()) return root
    return when (source) {
        is RuleDragSource.Node -> {
            if (targetType != "node") return root
            when (dropMode) {
                NodeDropMode.INSERT_BEFORE -> insertRuleNodeRelative(root, source.nodeId, targetNodeId, insertBefore = true)
                NodeDropMode.INSERT_AFTER -> insertRuleNodeRelative(root, source.nodeId, targetNodeId, insertBefore = false)
                NodeDropMode.SWAP -> swapRuleNodes(root, source.nodeId, targetNodeId)
            }
        }
        is RuleDragSource.Condition -> when (targetType) {
            "cond" -> if (targetIndex != null) {
                swapRuleConditions(root, source.nodeId, source.index, targetNodeId, targetIndex)
            } else root
            "node" -> moveRuleConditionToNode(root, source.nodeId, source.index, targetNodeId)
            else -> root
        }
        is RuleDragSource.Action -> when (targetType) {
            "act" -> moveRuleAction(root, source.nodeId, source.index, targetNodeId, targetIndex)
            "node" -> moveRuleAction(root, source.nodeId, source.index, targetNodeId, null)
            else -> root
        }
    }
}

/**
 * 移动单个执行动作：同节点内调整顺序，跨节点则插入到目标节点的动作列表。
 * 多动作按数组顺序执行，所以顺序本身就是优先级。
 */
private fun moveRuleAction(
    root: BattleRule,
    fromNodeId: String,
    fromIndex: Int,
    toNodeId: String,
    toIndex: Int?,
): BattleRule {
    val src = findNodeById(root, fromNodeId) ?: return root
    val action = src.effectiveActions.getOrNull(fromIndex) ?: return root
    if (fromNodeId == toNodeId) {
        if (toIndex == null || toIndex == fromIndex) return root
        val list = src.effectiveActions.toMutableList()
        list.removeAt(fromIndex)
        list.add(toIndex.coerceIn(0, list.size), action)
        return updateNodeById(root, fromNodeId) { it.withActions(list) }
    }
    val removed = updateNodeById(root, fromNodeId) { n ->
        n.withActions(n.effectiveActions.filterIndexed { i, _ -> i != fromIndex })
    }
    return updateNodeById(removed, toNodeId) { n ->
        val list = n.effectiveActions.toMutableList()
        list.add((toIndex ?: list.size).coerceIn(0, list.size), action)
        n.withActions(list)
    }
}

private fun cloneRuleWithFreshIds(rule: BattleRule): BattleRule = rule.copy(
    id = UUID.randomUUID().toString(),
    childRules = rule.childRules.map { cloneRuleWithFreshIds(it) },
)

/**
 * 积木式战斗规则编辑器（Scratch / Blockly 风格）：
 * - 琥珀色 C 型「如果…那么」控制积木，左侧竖脊包裹所有嵌套子规则与动作积木，支持任意多层嵌套；
 * - 彩色胶囊条件积木（装备/怪物状态/自身状态/数值），自带官方 HV 状态图标，轻点「是/否」直接取反；
 * - 蓝色技能动作积木、紫色道具积木、绿色基础动作积木、珊瑚红弹窗积木；
 * - 底部弹出「积木箱」供可视化拼接条件与动作，同时完整保留自定义文本输入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleRuleEditPage(
    existingRule: BattleRule?,
    allRules: List<BattleRule> = emptyList(),
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    onBack: () -> Unit,
    onSave: (BattleRule) -> Unit,
    onExtractStandaloneRule: (BattleRule) -> Unit = {},
    onDeleteMergedSourceRule: (String) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = language.startsWith("zh")
    val isEditing = existingRule != null

    var rootRule by remember(existingRule?.id) {
        mutableStateOf(
            existingRule ?: BattleRule(
                id = UUID.randomUUID().toString(),
                name = "",
                enabled = true,
                logic = ConditionLogic.ALL,
                conditions = emptyList(),
                childRules = emptyList(),
                action = null,
            )
        )
    }

    val haptic = LocalHapticFeedback.current
    var conditionToolboxTargetId by remember { mutableStateOf<String?>(null) }
    /** 正在编辑的条件下标；null 表示新增条件。 */
    var conditionToolboxEditIndex by remember { mutableStateOf<Int?>(null) }
    var actionToolboxTargetId by remember { mutableStateOf<String?>(null) }

    /** 正在编辑的动作下标；null 表示新增动作。 */
    var actionToolboxEditIndex by remember { mutableStateOf<Int?>(null) }

    /** 待确认的删除请求（删除积木/条件/动作都需要二次确认）。 */
    var pendingDelete by remember { mutableStateOf<PendingRuleDelete?>(null) }

    /** 待拆分成为独立规则的子积木节点。 */
    var pendingExtractNode by remember { mutableStateOf<BattleRule?>(null) }

    /** 目标父节点 ID：打开「塞入 / 合并子积木」弹窗（支持剪贴板粘贴或合并现有规则）。 */
    var mergeTargetParentId by remember { mutableStateOf<String?>(null) }

    var swapSelection by remember { mutableStateOf<RuleSwapSelection?>(null) }
    var tapNodePlacementMode by remember { mutableStateOf(NodeDropMode.INSERT_BEFORE) }
    val editorScrollState = rememberScrollState()
    var viewportTopY by remember { mutableStateOf(0f) }
    var viewportBottomY by remember { mutableStateOf(0f) }
    val edgeScrollZonePx = with(androidx.compose.ui.platform.LocalDensity.current) { 84.dp.toPx() }
    var undoStack by remember(existingRule?.id) { mutableStateOf<List<BattleRule>>(emptyList()) }
    var redoStack by remember(existingRule?.id) { mutableStateOf<List<BattleRule>>(emptyList()) }
    var recentlyLandedNodeId by remember { mutableStateOf<String?>(null) }

    fun commitRuleChange(next: BattleRule, highlightNodeId: String? = null) {
        if (next == rootRule) return
        undoStack = (undoStack + rootRule).takeLast(30)
        redoStack = emptyList()
        rootRule = next
        if (highlightNodeId != null) {
            recentlyLandedNodeId = highlightNodeId
        }
    }

    fun undo() {
        val prev = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = (redoStack + rootRule).takeLast(30)
        rootRule = prev
        swapSelection = null
    }

    fun redo() {
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = (undoStack + rootRule).takeLast(30)
        rootRule = next
        swapSelection = null
    }

    LaunchedEffect(recentlyLandedNodeId) {
        if (recentlyLandedNodeId != null) {
            kotlinx.coroutines.delay(900L)
            recentlyLandedNodeId = null
        }
    }

    // 退出或重新进入编辑页时清空全局拖动坐标缓存，防止旧节点残影误命中
    androidx.compose.runtime.DisposableEffect(Unit) {
        RuleDragTracker.bounds.clear()
        RuleDragTracker.reset()
        onDispose {
            RuleDragTracker.bounds.clear()
            RuleDragTracker.reset()
        }
    }

    // 拖动过程靠近视口顶部 / 底部边缘时自动平滑滚动，方便长距离穿插与交换
    LaunchedEffect(RuleDragTracker.source) {
        while (RuleDragTracker.source != null) {
            val top = viewportTopY
            val bottom = viewportBottomY
            if (bottom > top + edgeScrollZonePx) {
                val py = RuleDragTracker.pointerY
                val scrollDelta = when {
                    py < top + edgeScrollZonePx -> {
                        val factor = ((top + edgeScrollZonePx - py) / edgeScrollZonePx).coerceIn(0.15f, 1.5f)
                        -(10f + 22f * factor)
                    }
                    py > bottom - edgeScrollZonePx -> {
                        val factor = ((py - (bottom - edgeScrollZonePx)) / edgeScrollZonePx).coerceIn(0.15f, 1.5f)
                        10f + 22f * factor
                    }
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    val consumed = editorScrollState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        RuleDragTracker.onAutoScroll(consumed)
                    }
                }
            }
            kotlinx.coroutines.delay(16L)
        }
    }

    // 拖动过程命中新目标或切换穿插/交换区时触发一次轻触觉反馈
    LaunchedEffect(RuleDragTracker.targetKey, RuleDragTracker.targetDropMode) {
        if (RuleDragTracker.source != null && RuleDragTracker.targetKey != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // 拖动实际移动后松手（包括放回原位）：自动退出选中态，不卡在“只能交换”状态
    LaunchedEffect(RuleDragTracker.draggedEndToken) {
        if (RuleDragTracker.draggedEndToken > 0L) {
            swapSelection = null
        }
    }

    // 拖动结束：按落点类型把块穿插/交换/移动到目标位置，并记录撤销栈 + 高亮落点
    LaunchedEffect(RuleDragTracker.dropRequest) {
        val request = RuleDragTracker.dropRequest ?: return@LaunchedEffect
        RuleDragTracker.dropRequest = null
        val highlightId = when (val s = request.source) {
            is RuleDragSource.Node -> s.nodeId
            else -> request.targetKey.split(':').getOrNull(1)
        }
        commitRuleChange(
            next = applyRuleDrop(rootRule, request.source, request.targetKey, request.dropMode),
            highlightNodeId = highlightId,
        )
        swapSelection = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = {
                    Text(
                        stringResource(
                            if (isEditing) R.string.battle_rule_edit_title else R.string.battle_rule_create_title,
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = btr(isZh, "撤销", "Undo"))
                    }
                    IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = btr(isZh, "重做", "Redo"))
                    }
                    TextButton(
                        onClick = {
                            onSave(rootRule.copy(name = rootRule.name.trim().ifBlank { btr(isZh, "自定义规则", "Custom Rule") }))
                        },
                    ) {
                        Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onGloballyPositioned { coords ->
                    val rect = coords.boundsInRoot()
                    viewportTopY = rect.top
                    viewportBottomY = rect.bottom
                }
                .verticalScroll(editorScrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = rootRule.name,
                onValueChange = { rootRule = rootRule.copy(name = it) },
                label = { Text(stringResource(R.string.battle_rule_name_label)) },
                placeholder = { Text(btr(isZh, "例如：疾风法杖半自动循环 / 三长效+法师魔药", "e.g., Tempestuous Staff Loop / Buffs + Infusion")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // 触发方式卡片：点击怪物自动评估 vs 战斗快捷按钮手动触发（合并原快捷宏）
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = btr(isZh, "触发方式", "Trigger"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        FilterChip(
                            selected = rootRule.triggerKind == RuleTriggerKind.ENEMY_TAP,
                            onClick = { commitRuleChange(rootRule.copy(triggerKind = RuleTriggerKind.ENEMY_TAP)) },
                            label = { Text(btr(isZh, "点击怪物触发", "Tap Enemy"), style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON,
                            onClick = { commitRuleChange(rootRule.copy(triggerKind = RuleTriggerKind.CUSTOM_BUTTON)) },
                            label = { Text(btr(isZh, "战斗快捷按钮", "Quick Button"), style = MaterialTheme.typography.labelSmall) },
                        )
                    }

                    if (rootRule.triggerKind == RuleTriggerKind.CUSTOM_BUTTON) {
                        OutlinedTextField(
                            value = rootRule.buttonLabel,
                            onValueChange = { rootRule = rootRule.copy(buttonLabel = it) },
                            label = { Text(btr(isZh, "按钮名称（留空则使用规则名称）", "Button Label (uses rule name if blank)")) },
                            placeholder = { Text(btr(isZh, "例如：三长效+法师魔药", "e.g., Triple Draught + Infusion")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = btr(isZh, "触发手势", "Gesture"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilterChip(
                                selected = rootRule.buttonGestureMode == ButtonGestureMode.TAP_COUNT,
                                onClick = { commitRuleChange(rootRule.copy(buttonGestureMode = ButtonGestureMode.TAP_COUNT)) },
                                label = { Text(btr(isZh, "点击 X 次", "Tap X Times"), style = MaterialTheme.typography.labelSmall) },
                            )
                            FilterChip(
                                selected = rootRule.buttonGestureMode == ButtonGestureMode.LONG_PRESS,
                                onClick = { commitRuleChange(rootRule.copy(buttonGestureMode = ButtonGestureMode.LONG_PRESS)) },
                                label = { Text(btr(isZh, "长按 X 秒", "Hold X Sec"), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        if (rootRule.buttonGestureMode == ButtonGestureMode.TAP_COUNT) {
                            var tapText by remember(rootRule.id) { mutableStateOf(rootRule.buttonTapCount.toString()) }
                            OutlinedTextField(
                                value = tapText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(2)
                                    tapText = digits
                                    digits.toIntOrNull()?.coerceIn(1, 20)?.let { parsed ->
                                        rootRule = rootRule.copy(buttonTapCount = parsed)
                                    }
                                },
                                label = { Text(btr(isZh, "点击次数（1=单击触发，≥2 需 3 秒内连点确认）", "Tap Count (1=single tap, ≥2=multi-tap within 3s)")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            var holdText by remember(rootRule.id) { mutableStateOf(rootRule.buttonHoldSeconds.toString()) }
                            OutlinedTextField(
                                value = holdText,
                                onValueChange = { raw ->
                                    val cleaned = buildString {
                                        var dotSeen = false
                                        raw.forEach { ch ->
                                            if (ch.isDigit()) append(ch)
                                            else if (ch == '.' && !dotSeen) {
                                                dotSeen = true
                                                append(ch)
                                            }
                                        }
                                    }.take(4)
                                    holdText = cleaned
                                    cleaned.toFloatOrNull()?.coerceIn(0.3f, 10f)?.let { parsed ->
                                        rootRule = rootRule.copy(buttonHoldSeconds = parsed)
                                    }
                                },
                                label = { Text(btr(isZh, "长按时长（秒，支持小数如 0.8 / 1.5 / 3）", "Hold Duration (seconds, e.g. 0.8 / 1.5 / 3)")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = btr(
                                isZh,
                                "按钮触发时会依次执行：本节点提醒/振动 → 所有命中的子如果分支 → 本节点剩余战斗动作（非常适合「法杖前缀自动补魔药 + 同时喝三长效饮剂」）。",
                                "When pressed, executes in order: this block's alerts/vibration → all matching Sub-If branches → this block's remaining battle actions (great for staff-prefix infusion + draught batch).",
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = btr(
                    isZh,
                    "长按拖动靠近屏幕顶/底部会自动滚动；拖到目标上/下缘可穿插插入，拖到中间交换；也可长按点选后自由滚动再点目标穿插。",
                    "Drag near top/bottom edge to auto-scroll; drop on top/bottom edge to insert before/after, center to swap; or long-press select, scroll freely, and tap target.",
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (RuleDragTracker.source != null) {
                val hasTarget = RuleDragTracker.targetKey != null
                val dropHint = when {
                    !hasTarget -> btr(isZh, "拖动中：移近顶/底部自动滚动，松手放回原位", "Dragging: move near top/bottom to auto-scroll, release to cancel")
                    RuleDragTracker.source is RuleDragSource.Node -> when (RuleDragTracker.targetDropMode) {
                        NodeDropMode.INSERT_BEFORE -> btr(isZh, "↑ 已瞄准上方穿插位：松手插到该积木之前", "↑ Insert Before: release to insert above target")
                        NodeDropMode.INSERT_AFTER -> btr(isZh, "↓ 已瞄准下方穿插位：松手插到该积木之后", "↓ Insert After: release to insert below target")
                        NodeDropMode.SWAP -> btr(isZh, "⇄ 已瞄准目标：松手交换位置", "⇄ Target locked: release to swap")
                    }
                    else -> btr(isZh, "已瞄准目标：松手交换 / 移入位置", "Target locked: release to swap / move")
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasTarget) Color(0xFF004D40) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (hasTarget) Color(0xFF64FFDA) else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = dropHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasTarget) Color(0xFF64FFDA) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            } else {
            swapSelection?.let { sel ->
                val bannerText = when (sel) {
                    is RuleSwapSelection.Node -> btr(
                        isZh,
                        "已选中层级（可自由滚动后点按目标）：",
                        "Block selected (scroll freely & tap target):",
                    )
                    is RuleSwapSelection.Condition -> btr(isZh, "已选中触发器：点按目标交换/移入；再点自身或「取消」放回原位", "Condition selected: tap target to swap/move; tap itself or Cancel to release")
                    is RuleSwapSelection.Action -> btr(isZh, "已选中操作：点按目标交换/移入；再点自身或「取消」放回原位", "Action selected: tap target to swap/move; tap itself or Cancel to release")
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { swapSelection = null },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text(btr(isZh, "取消", "Cancel"), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (sel is RuleSwapSelection.Node) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(
                                    NodeDropMode.INSERT_BEFORE to btr(isZh, "↑ 插到上方", "↑ Insert Above"),
                                    NodeDropMode.INSERT_AFTER to btr(isZh, "↓ 插到下方", "↓ Insert Below"),
                                    NodeDropMode.SWAP to btr(isZh, "⇄ 交换位置", "⇄ Swap"),
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = tapNodePlacementMode == mode,
                                        onClick = { tapNodePlacementMode = mode },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            // 核心积木画布（支持任意多层 C 型积木嵌套 + 长按交换层级/触发器/操作）
            RuleCBlockNode(
                node = rootRule,
                depth = 0,
                isRoot = true,
                canMoveUp = false,
                canMoveDown = false,
                swapSelection = swapSelection,
                recentlyLandedNodeId = recentlyLandedNodeId,
                skillCatalog = skillCatalog,
                language = language,
                onToggleLogic = { nodeId ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            n.copy(logic = if (n.logic == ConditionLogic.ALL) ConditionLogic.ANY else ConditionLogic.ALL)
                        },
                    )
                },
                onToggleRepeatInRound = { nodeId ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            n.copy(repeatInRound = !n.repeatInRound)
                        },
                        highlightNodeId = nodeId,
                    )
                },
                onToggleConditionNegation = { nodeId, condIdx ->
                    commitRuleChange(
                        updateNodeById(rootRule, nodeId) { n ->
                            val updated = n.conditions.mapIndexed { idx, c ->
                                if (idx == condIdx) negateCondition(c) else c
                            }
                            n.copy(conditions = updated)
                        },
                    )
                },
                onRemoveCondition = { nodeId, condIdx ->
                    pendingDelete = PendingRuleDelete.Condition(nodeId, condIdx)
                },
                onOpenConditionToolbox = { nodeId, condIdx ->
                    swapSelection = null
                    conditionToolboxTargetId = nodeId
                    conditionToolboxEditIndex = condIdx
                },
                onAddNestedBlock = { parentId ->
                    swapSelection = null
                    val newChild = BattleRule(
                        id = UUID.randomUUID().toString(),
                        name = "",
                        enabled = true,
                        logic = ConditionLogic.ALL,
                        conditions = emptyList(),
                        childRules = emptyList(),
                        action = null,
                    )
                    commitRuleChange(
                        updateNodeById(rootRule, parentId) { n ->
                            n.copy(childRules = n.childRules + newChild)
                        },
                        highlightNodeId = newChild.id,
                    )
                },
                onInsertNodeAbove = { targetNodeId ->
                    swapSelection = null
                    val newChild = BattleRule(
                        id = UUID.randomUUID().toString(),
                        name = "",
                        enabled = true,
                        logic = ConditionLogic.ALL,
                        conditions = emptyList(),
                        childRules = emptyList(),
                        action = null,
                    )
                    val updated = insertChildRelativeToTarget(rootRule, targetNodeId, newChild, insertBefore = true)
                    if (updated != null) {
                        commitRuleChange(updated, highlightNodeId = newChild.id)
                    }
                },
                onOpenMergeBlock = { parentId ->
                    swapSelection = null
                    mergeTargetParentId = parentId
                },
                onCopyNodeToClipboard = { nodeId ->
                    val node = findNodeById(rootRule, nodeId)
                    if (node != null) {
                        val encoded = com.hv.pocket.feature.battle.data.BattleRuleCodec.encodeRule(node)
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("HV Rule Block", encoded))
                        android.widget.Toast.makeText(
                            context,
                            btr(isZh, "已复制该积木到剪贴板", "Block copied to clipboard"),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onRequestExtractNode = { nodeId ->
                    pendingExtractNode = findNodeById(rootRule, nodeId)
                },
                onOpenActionToolbox = { nodeId, actionIndex ->
                    swapSelection = null
                    actionToolboxTargetId = nodeId
                    actionToolboxEditIndex = actionIndex
                },
                onClearAction = { nodeId, actionIndex ->
                    pendingDelete = PendingRuleDelete.Action(nodeId, actionIndex)
                },
                onMoveNode = { nodeId, delta ->
                    commitRuleChange(moveChildInParent(rootRule, nodeId, delta), highlightNodeId = nodeId)
                },
                onDeleteNode = { nodeId ->
                    pendingDelete = PendingRuleDelete.Node(nodeId)
                },
                onLongPressNode = { nodeId ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    swapSelection = if (swapSelection == RuleSwapSelection.Node(nodeId)) null else RuleSwapSelection.Node(nodeId)
                },
                onTapNodeForSwap = { targetNodeId ->
                    when (val sel = swapSelection) {
                        is RuleSwapSelection.Node -> {
                            if (sel.nodeId != targetNodeId) {
                                val next = when (tapNodePlacementMode) {
                                    NodeDropMode.INSERT_BEFORE -> insertRuleNodeRelative(rootRule, sel.nodeId, targetNodeId, insertBefore = true)
                                    NodeDropMode.INSERT_AFTER -> insertRuleNodeRelative(rootRule, sel.nodeId, targetNodeId, insertBefore = false)
                                    NodeDropMode.SWAP -> swapRuleNodes(rootRule, sel.nodeId, targetNodeId)
                                }
                                commitRuleChange(next, highlightNodeId = sel.nodeId)
                            }
                            swapSelection = null
                        }
                        is RuleSwapSelection.Condition -> {
                            if (sel.nodeId != targetNodeId) {
                                commitRuleChange(moveRuleConditionToNode(rootRule, sel.nodeId, sel.index, targetNodeId), highlightNodeId = targetNodeId)
                            }
                            swapSelection = null
                        }
                        is RuleSwapSelection.Action -> {
                            if (sel.nodeId != targetNodeId) {
                                commitRuleChange(swapRuleActions(rootRule, sel.nodeId, targetNodeId), highlightNodeId = targetNodeId)
                            }
                            swapSelection = null
                        }
                        null -> Unit
                    }
                },
                onLongPressCondition = { nodeId, condIdx ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val next = RuleSwapSelection.Condition(nodeId, condIdx)
                    swapSelection = if (swapSelection == next) null else next
                },
                onTapConditionForSwap = { nodeId, condIdx ->
                    val sel = swapSelection
                    if (sel is RuleSwapSelection.Condition) {
                        if (sel.nodeId != nodeId || sel.index != condIdx) {
                            commitRuleChange(swapRuleConditions(rootRule, sel.nodeId, sel.index, nodeId, condIdx), highlightNodeId = nodeId)
                        }
                        swapSelection = null
                    }
                },
                onLongPressAction = { nodeId ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val next = RuleSwapSelection.Action(nodeId)
                    swapSelection = if (swapSelection == next) null else next
                },
                onTapActionForSwap = { nodeId ->
                    val sel = swapSelection
                    if (sel is RuleSwapSelection.Action) {
                        if (sel.nodeId != nodeId) {
                            commitRuleChange(swapRuleActions(rootRule, sel.nodeId, nodeId), highlightNodeId = nodeId)
                        }
                        swapSelection = null
                    }
                },
            )

            Button(
                onClick = {
                    onSave(rootRule.copy(name = rootRule.name.trim().ifBlank { btr(isZh, "自定义规则", "Custom Rule") }))
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.eqa_confirm), fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // 底部「条件积木箱」（支持点按已有条件积木直接编辑）
    conditionToolboxTargetId?.let { targetId ->
        val targetNode = findNodeById(rootRule, targetId)
        val editingCondIdx = conditionToolboxEditIndex
        ConditionToolboxSheet(
            existingCondition = editingCondIdx?.let { targetNode?.conditions?.getOrNull(it) },
            carriedItems = carriedItems,
            skillCatalog = skillCatalog,
            onDismiss = {
                conditionToolboxTargetId = null
                conditionToolboxEditIndex = null
            },
            onAddCondition = { cond ->
                commitRuleChange(
                    updateNodeById(rootRule, targetId) { n ->
                        val list = n.conditions.toMutableList()
                        val idx = editingCondIdx
                        if (idx != null && idx in list.indices) list[idx] = cond else list += cond
                        n.copy(conditions = list)
                    },
                    highlightNodeId = targetId,
                )
                conditionToolboxTargetId = null
                conditionToolboxEditIndex = null
            },
        )
    }

    // 底部「动作积木箱」（支持一条规则挂多个动作）
    actionToolboxTargetId?.let { targetId ->
        val targetNode = findNodeById(rootRule, targetId)
        val targetActions = targetNode?.effectiveActions.orEmpty()
        val editingIndex = actionToolboxEditIndex
        ActionToolboxSheet(
            existingAction = editingIndex?.let { targetActions.getOrNull(it) },
            carriedItems = carriedItems,
            skillCatalog = skillCatalog,
            language = language,
            onDismiss = {
                actionToolboxTargetId = null
                actionToolboxEditIndex = null
            },
            onConfirmAction = { act ->
                commitRuleChange(
                    updateNodeById(rootRule, targetId) { n ->
                        val list = n.effectiveActions.toMutableList()
                        val idx = editingIndex
                        if (idx != null && idx in list.indices) list[idx] = act else list += act
                        n.withActions(list)
                    },
                    highlightNodeId = targetId,
                )
                actionToolboxTargetId = null
                actionToolboxEditIndex = null
            },
        )
    }

    // 删除前二次确认：积木、触发器、动作都要显式确认，避免误触丢失配置
    pendingDelete?.let { request ->
        val (title, body) = when (request) {
            is PendingRuleDelete.Node ->
                btr(isZh, "删除整块积木", "Delete Block") to btr(
                    isZh,
                    "将删除这个「如果」积木及其内部全部触发器与动作，无法撤销。",
                    "Delete this If block along with all its conditions, nested blocks, and actions?",
                )
            is PendingRuleDelete.Condition ->
                btr(isZh, "删除触发器", "Delete Condition") to btr(
                    isZh,
                    "将删除这个触发器条件，规则的其他部分保持不变。",
                    "Delete this condition? The rest of the rule remains unchanged.",
                )
            is PendingRuleDelete.Action ->
                btr(isZh, "删除执行动作", "Delete Action") to btr(
                    isZh,
                    "将删除这个执行动作，规则的其他部分保持不变。",
                    "Delete this action? The rest of the rule remains unchanged.",
                )
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { Text(body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (request) {
                            is PendingRuleDelete.Node ->
                                commitRuleChange(removeNodeById(rootRule, request.nodeId))
                            is PendingRuleDelete.Condition ->
                                commitRuleChange(
                                    updateNodeById(rootRule, request.nodeId) { n ->
                                        val removed = n.conditions.getOrNull(request.index)
                                        val nextConds = n.conditions.filterIndexed { i, _ -> i != request.index }
                                        val restoredEnabled = if (removed is RuleCondition.Disabled && nextConds.none { it is RuleCondition.Disabled }) {
                                            true
                                        } else {
                                            n.enabled
                                        }
                                        n.copy(conditions = nextConds, enabled = restoredEnabled)
                                    },
                                )
                            is PendingRuleDelete.Action ->
                                commitRuleChange(
                                    updateNodeById(rootRule, request.nodeId) { n ->
                                        n.withActions(n.effectiveActions.filterIndexed { i, _ -> i != request.index })
                                    },
                                )
                        }
                        pendingDelete = null
                    },
                ) {
                    Text(btr(isZh, "删除", "Delete"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(btr(isZh, "取消", "Cancel")) }
            },
        )
    }

    // 拆分为独立顶层规则弹窗
    pendingExtractNode?.let { node ->
        var newName by remember(node.id) {
            mutableStateOf(node.name.ifBlank { btr(isZh, "拆分规则", "Extracted Rule") })
        }
        var removeFromCurrent by remember(node.id) { mutableStateOf(true) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingExtractNode = null },
            title = { Text(btr(isZh, "拆分为独立规则", "Extract as Standalone Rule"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = btr(
                            isZh,
                            "将该子积木拆出为一条独立的顶层规则（可单独开关或改成快捷按钮）：",
                            "Extract this sub-block into a standalone top-level rule (can be toggled or turned into a quick button):",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(btr(isZh, "独立规则名称", "Standalone Rule Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { removeFromCurrent = !removeFromCurrent },
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = removeFromCurrent,
                            onCheckedChange = { removeFromCurrent = it },
                        )
                        Text(btr(isZh, "拆分后从当前大积木中移出", "Remove from current block after extracting"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val standalone = cloneRuleWithFreshIds(node).copy(
                            name = newName.trim().ifBlank { btr(isZh, "拆分规则", "Extracted Rule") },
                            enabled = true,
                        )
                        onExtractStandaloneRule(standalone)
                        if (removeFromCurrent) {
                            commitRuleChange(removeNodeById(rootRule, node.id))
                        }
                        android.widget.Toast.makeText(
                            context,
                            btr(isZh, "已拆分为独立规则「${standalone.name}」", "Extracted as rule \"${standalone.name}\""),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        pendingExtractNode = null
                    },
                ) {
                    Text(btr(isZh, "确认拆分", "Extract"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExtractNode = null }) { Text(btr(isZh, "取消", "Cancel")) }
            },
        )
    }

    // 塞入 / 合并子积木弹窗（支持剪贴板粘贴 + 合并现有规则）
    mergeTargetParentId?.let { parentId ->
        val otherRules = remember(allRules, rootRule.id) {
            allRules.filter { it.id != rootRule.id }
        }
        var deleteSourceAfterMerge by remember(parentId) { mutableStateOf(false) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { mergeTargetParentId = null },
            title = { Text(btr(isZh, "塞入 / 合并子积木", "Insert / Merge Sub-Block"), fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clipText = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            val decoded = com.hv.pocket.feature.battle.data.BattleRuleCodec.decodeImportedRules(clipText)
                            decoded.onSuccess { list ->
                                val fresh = list.map { cloneRuleWithFreshIds(it) }
                                commitRuleChange(
                                    updateNodeById(rootRule, parentId) { n ->
                                        n.copy(childRules = n.childRules + fresh)
                                    },
                                    highlightNodeId = fresh.firstOrNull()?.id,
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    btr(isZh, "已从剪贴板塞入 ${fresh.size} 个子积木", "Inserted ${fresh.size} sub-block(s) from clipboard"),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                                mergeTargetParentId = null
                            }.onFailure {
                                android.widget.Toast.makeText(
                                    context,
                                    btr(isZh, "剪贴板里没有有效的规则积木 JSON", "No valid rule block JSON found in clipboard"),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(btr(isZh, "📋 从剪贴板粘贴子积木", "📋 Paste Sub-Block from Clipboard"), fontWeight = FontWeight.Bold)
                    }

                    if (otherRules.isNotEmpty()) {
                        Text(
                            text = btr(isZh, "或从现有规则列表中挑选塞入：", "Or pick an existing rule to insert:"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { deleteSourceAfterMerge = !deleteSourceAfterMerge },
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = deleteSourceAfterMerge,
                                onCheckedChange = { deleteSourceAfterMerge = it },
                            )
                            Text(btr(isZh, "塞入后删除原顶层规则（移动合并）", "Delete source rule after inserting (move & merge)"), style = MaterialTheme.typography.bodySmall)
                        }
                        otherRules.forEach { src ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val nested = cloneRuleWithFreshIds(src)
                                        commitRuleChange(
                                            updateNodeById(rootRule, parentId) { n ->
                                                n.copy(childRules = n.childRules + nested)
                                            },
                                            highlightNodeId = nested.id,
                                        )
                                        if (deleteSourceAfterMerge) {
                                            onDeleteMergedSourceRule(src.id)
                                        }
                                        val srcName = src.name.ifBlank { btr(isZh, "未命名规则", "Untitled Rule") }
                                        android.widget.Toast.makeText(
                                            context,
                                            btr(isZh, "已将「$srcName」塞入当前积木", "Inserted \"$srcName\" into current block"),
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                        mergeTargetParentId = null
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = src.name.ifBlank { btr(isZh, "未命名规则", "Untitled Rule") },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = btr(isZh, "塞入 →", "Insert →"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mergeTargetParentId = null }) { Text(btr(isZh, "关闭", "Close")) }
            },
        )
    }
}

/** Scratch 风格 C 型控制积木节点（递归渲染嵌套子积木与执行动作积木）。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun RuleCBlockNode(
    node: BattleRule,
    depth: Int,
    isRoot: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    swapSelection: RuleSwapSelection?,
    recentlyLandedNodeId: String?,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    isParentDisabled: Boolean = false,
    onToggleLogic: (String) -> Unit,
    onToggleRepeatInRound: (String) -> Unit,
    onToggleConditionNegation: (String, Int) -> Unit,
    onRemoveCondition: (String, Int) -> Unit,
    onOpenConditionToolbox: (String, Int?) -> Unit,
    onAddNestedBlock: (String) -> Unit,
    onInsertNodeAbove: (String) -> Unit = {},
    onOpenMergeBlock: (String) -> Unit,
    onCopyNodeToClipboard: (String) -> Unit,
    onRequestExtractNode: (String) -> Unit,
    onOpenActionToolbox: (String, Int?) -> Unit,
    onClearAction: (String, Int) -> Unit,
    onMoveNode: (String, Int) -> Unit,
    onDeleteNode: (String) -> Unit,
    onLongPressNode: (String) -> Unit,
    onTapNodeForSwap: (String) -> Unit,
    onLongPressCondition: (String, Int) -> Unit,
    onTapConditionForSwap: (String, Int) -> Unit,
    onLongPressAction: (String) -> Unit,
    onTapActionForSwap: (String) -> Unit,
) {
    val isZh = language.startsWith("zh")
    val isEffectiveDisabled = isParentDisabled || (!isRoot && !node.enabled) || node.conditions.any { it is RuleCondition.Disabled }
    val (blockColor, borderColor) = when {
        isEffectiveDisabled -> Color(0xFF616161) to Color(0xFF424242)
        node.repeatInRound -> Color(0xFF00838F) to Color(0xFF005662)
        else -> ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    }
    val isNodePicked = swapSelection == RuleSwapSelection.Node(node.id)
    val isNodeSwapTarget = swapSelection != null && !isNodePicked

    // 长按拖动：块浮起放大带阴影跟随手指、悬停目标高亮描边 + 穿插指示线，松手即穿插/交换
    val dragActive = RuleDragTracker.isDragging(RuleDragSource.Node(node.id))
    val dragTarget = RuleDragTracker.targetKey == "node:${node.id}"
    val dragDropMode = if (dragTarget && RuleDragTracker.source is RuleDragSource.Node) {
        RuleDragTracker.targetDropMode
    } else {
        NodeDropMode.SWAP
    }
    val showInsertBeforeLine = dragTarget && RuleDragTracker.source is RuleDragSource.Node && dragDropMode == NodeDropMode.INSERT_BEFORE
    val showInsertAfterLine = dragTarget && RuleDragTracker.source is RuleDragSource.Node && dragDropMode == NodeDropMode.INSERT_AFTER
    val anyDragging = RuleDragTracker.source != null

    val isRecentlyLanded = recentlyLandedNodeId == node.id
    val animatedScale by animateFloatAsState(
        targetValue = when {
            dragActive -> 1.03f
            dragTarget -> 1.018f
            isRecentlyLanded -> 1.015f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "node_scale",
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = when {
            dragActive -> 0.94f
            anyDragging && !dragTarget -> 0.78f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "node_alpha",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragActive) 10f else if (dragTarget) 2f else 0f)
            .graphicsLayer {
                if (dragActive) {
                    translationX = RuleDragTracker.offsetX
                    translationY = RuleDragTracker.offsetY
                    shadowElevation = 24f
                }
                scaleX = animatedScale
                scaleY = animatedScale
                alpha = animatedAlpha
            },
    ) {
        if (showInsertBeforeLine) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 3.dp)
                    .height(4.dp)
                    .background(Color(0xFF64FFDA), RoundedCornerShape(2.dp)),
            )
        }
        // 1. C 型积木顶盖（bounds 仅登记顶盖区域，避免父级大框吞掉子积木的落点命中！）
        Surface(
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomEnd = 10.dp,
                bottomStart = 0.dp,
            ),
            color = when {
                dragTarget -> Color(0xFF00897B)
                isRecentlyLanded -> Color(0xFF00796B)
                else -> blockColor
            },
            border = BorderStroke(
                width = when {
                    dragTarget || isRecentlyLanded -> 3.dp
                    dragActive || isNodePicked -> 2.5.dp
                    isNodeSwapTarget -> 1.5.dp
                    else -> 1.dp
                },
                color = when {
                    dragTarget || isRecentlyLanded -> Color(0xFF64FFDA)
                    dragActive || isNodePicked -> Color(0xFFFFF176)
                    isNodeSwapTarget -> Color.White.copy(alpha = 0.9f)
                    else -> borderColor
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned {
                    if (!dragActive) {
                        RuleDragTracker.bounds["node:${node.id}"] = it.boundsInRoot()
                    }
                }
                .pointerInput(node.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            RuleDragTracker.start(RuleDragSource.Node(node.id))
                            onLongPressNode(node.id)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            RuleDragTracker.drag(amount.x, amount.y)
                        },
                        onDragEnd = { RuleDragTracker.end() },
                        onDragCancel = { RuleDragTracker.reset() },
                    )
                }
                .clickable {
                    // 拖动刚结束时抬手不应被当成点击（避免误触发交换/编辑）
                    if (RuleDragTracker.shouldSuppressClick()) return@clickable
                    if (swapSelection != null) onTapNodeForSwap(node.id)
                },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = when {
                                node.repeatInRound -> btr(isZh, "🔁 循环判断(本轮)", "🔁 Loop (Round)")
                                isRoot -> btr(isZh, "如果", "If")
                                else -> btr(isZh, "子如果", "Sub-If")
                            },
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (node.repeatInRound) Color(0xFF64FFDA).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.20f),
                            border = BorderStroke(
                                1.dp,
                                if (node.repeatInRound) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.35f),
                            ),
                            modifier = Modifier.clickable { onToggleRepeatInRound(node.id) },
                        ) {
                            Text(
                                text = if (node.repeatInRound) {
                                    btr(isZh, "换轮即停 · 切单次", "Stops Next Round · Once")
                                } else {
                                    btr(isZh, "🔁 改循环", "🔁 Loop")
                                },
                                color = if (node.repeatInRound) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        if (dragTarget) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF64FFDA),
                            ) {
                                Text(
                                    text = when {
                                        RuleDragTracker.source is RuleDragSource.Node && dragDropMode == NodeDropMode.INSERT_BEFORE ->
                                            if (isRoot) btr(isZh, "↘ 移到最前", "↘ Move to Top") else btr(isZh, "↑ 插到上方", "↑ Insert Above")
                                        RuleDragTracker.source is RuleDragSource.Node && dragDropMode == NodeDropMode.INSERT_AFTER ->
                                            if (isRoot) btr(isZh, "↘ 移到末尾", "↘ Move to End") else btr(isZh, "↓ 插到下方", "↓ Insert Below")
                                        else -> btr(isZh, "⇄ 松手交换", "⇄ Release to Swap")
                                    },
                                    color = Color(0xFF00382E),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                        if (node.conditions.size >= 2) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.22f),
                                modifier = Modifier.clickable { onToggleLogic(node.id) },
                            ) {
                                Text(
                                    text = if (node.logic == ConditionLogic.ALL) {
                                        btr(isZh, "且（全满足）", "AND (All)")
                                    } else {
                                        btr(isZh, "或（任一满足）", "OR (Any)")
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (node.conditions.isEmpty()) {
                            Text(
                                text = btr(isZh, "（始终满足）", "(Always True)"),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                            )
                        }
                    }

                    if (!isRoot) {
                        var moreMenuOpen by remember(node.id) { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.20f),
                                    modifier = Modifier.clickable { moreMenuOpen = true },
                                ) {
                                    Text(
                                        text = btr(isZh, "拆分/复制", "Split/Copy"),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                androidx.compose.material3.DropdownMenu(
                                    expanded = moreMenuOpen,
                                    onDismissRequest = { moreMenuOpen = false },
                                ) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(btr(isZh, "➕ 在上方插入子积木", "➕ Insert Sub-Block Above")) },
                                        onClick = {
                                            moreMenuOpen = false
                                            onInsertNodeAbove(node.id)
                                        },
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(btr(isZh, "📋 复制子积木到剪贴板", "📋 Copy Sub-Block to Clipboard")) },
                                        onClick = {
                                            moreMenuOpen = false
                                            onCopyNodeToClipboard(node.id)
                                        },
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(btr(isZh, "✂ 拆分为独立规则", "✂ Extract as Standalone Rule")) },
                                        onClick = {
                                            moreMenuOpen = false
                                            onRequestExtractNode(node.id)
                                        },
                                    )
                                }
                            }
                            if (canMoveUp) {
                                IconButton(
                                    onClick = { onMoveNode(node.id, -1) },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (canMoveDown) {
                                IconButton(
                                    onClick = { onMoveNode(node.id, 1) },
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(
                                onClick = { onDeleteNode(node.id) },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // 条件积木槽（彩色胶囊 + 图标 + 内联取反 + 添加按钮）
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    node.conditions.forEachIndexed { idx, cond ->
                        // 触发器块：长按拖动可与其他触发器互换，或拖到别的积木顶盖上移入该层级
                        val condSource = RuleDragSource.Condition(node.id, idx)
                        val condKey = ruleDragKey(condSource)
                        val condDragging = RuleDragTracker.isDragging(condSource)
                        val condIsTarget = RuleDragTracker.targetKey == condKey
                        Box(
                            modifier = Modifier
                                .zIndex(if (condDragging) 10f else if (condIsTarget) 2f else 0f)
                                .graphicsLayer {
                                    when {
                                        condDragging -> {
                                            translationX = RuleDragTracker.offsetX
                                            translationY = RuleDragTracker.offsetY
                                            scaleX = 1.08f
                                            scaleY = 1.08f
                                            shadowElevation = 20f
                                            alpha = 0.95f
                                        }
                                        condIsTarget -> {
                                            scaleX = 1.06f
                                            scaleY = 1.06f
                                        }
                                    }
                                }
                                .onGloballyPositioned {
                                    if (!condDragging) {
                                        RuleDragTracker.bounds[condKey] = it.boundsInRoot()
                                    }
                                }
                                .pointerInput(condKey) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            RuleDragTracker.start(condSource)
                                            onLongPressCondition(node.id, idx)
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            RuleDragTracker.drag(amount.x, amount.y)
                                        },
                                        onDragEnd = { RuleDragTracker.end() },
                                        onDragCancel = { RuleDragTracker.reset() },
                                    )
                                },
                        ) {
                        ConditionReporterBlock(
                            condition = cond,
                            isPicked = condIsTarget || swapSelection == RuleSwapSelection.Condition(node.id, idx),
                            isSwapTarget = swapSelection is RuleSwapSelection.Condition &&
                                swapSelection != RuleSwapSelection.Condition(node.id, idx),
                            language = language,
                            onEdit = { onOpenConditionToolbox(node.id, idx) },
                            onToggleNegation = { onToggleConditionNegation(node.id, idx) },
                            onRemove = { onRemoveCondition(node.id, idx) },
                            onLongPress = { onLongPressCondition(node.id, idx) },
                            onTapForSwap = { onTapConditionForSwap(node.id, idx) },
                        )
                        }
                    }
                    // "+ 条件" 凹槽积木按钮
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                        modifier = Modifier.clickable { onOpenConditionToolbox(node.id, null) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(btr(isZh, "条件", "Condition"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. C 型积木凹口：用 drawBehind 绘制左侧竖脊，避免嵌套 IntrinsicSize.Min 与 FlowRow 冲突导致底部积木被压扁
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val spinePx = 12.dp.toPx()
                    drawRect(
                        color = blockColor,
                        topLeft = Offset.Zero,
                        size = Size(spinePx, size.height),
                    )
                    drawRect(
                        color = blockColor.copy(alpha = 0.08f),
                        topLeft = Offset(spinePx, 0f),
                        size = Size((size.width - spinePx).coerceAtLeast(0f), size.height),
                    )
                }
                .padding(start = 20.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)
                .graphicsLayer { alpha = if (isEffectiveDisabled) 0.52f else 1f },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
                // 嵌套的子「如果」积木（按从上到下优先级依次执行）
                node.childRules.forEachIndexed { idx, child ->
                    RuleCBlockNode(
                        node = child,
                        depth = depth + 1,
                        isRoot = false,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < node.childRules.lastIndex,
                        swapSelection = swapSelection,
                        recentlyLandedNodeId = recentlyLandedNodeId,
                        skillCatalog = skillCatalog,
                        language = language,
                        isParentDisabled = isEffectiveDisabled,
                        onToggleLogic = onToggleLogic,
                        onToggleRepeatInRound = onToggleRepeatInRound,
                        onToggleConditionNegation = onToggleConditionNegation,
                        onRemoveCondition = onRemoveCondition,
                        onOpenConditionToolbox = onOpenConditionToolbox,
                        onAddNestedBlock = onAddNestedBlock,
                        onInsertNodeAbove = onInsertNodeAbove,
                        onOpenMergeBlock = onOpenMergeBlock,
                        onCopyNodeToClipboard = onCopyNodeToClipboard,
                        onRequestExtractNode = onRequestExtractNode,
                        onOpenActionToolbox = onOpenActionToolbox,
                        onClearAction = onClearAction,
                        onMoveNode = onMoveNode,
                        onDeleteNode = onDeleteNode,
                        onLongPressNode = onLongPressNode,
                        onTapNodeForSwap = onTapNodeForSwap,
                        onLongPressCondition = onLongPressCondition,
                        onTapConditionForSwap = onTapConditionForSwap,
                        onLongPressAction = onLongPressAction,
                        onTapActionForSwap = onTapActionForSwap,
                    )
                }

                // 执行动作积木：支持一条规则挂多个动作，按顺序串行执行
                node.effectiveActions.forEachIndexed { actionIdx, act ->
                    // 动作块：长按拖动可调整执行顺序，或拖到别的积木/动作上移动位置
                    val actionSource = RuleDragSource.Action(node.id, actionIdx)
                    val actionKey = ruleDragKey(actionSource)
                    val actionDragging = RuleDragTracker.isDragging(actionSource)
                    val actionIsTarget = RuleDragTracker.targetKey == actionKey
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (actionDragging) 10f else if (actionIsTarget) 2f else 0f)
                            .graphicsLayer {
                                when {
                                    actionDragging -> {
                                        translationX = RuleDragTracker.offsetX
                                        translationY = RuleDragTracker.offsetY
                                        scaleX = 1.04f
                                        scaleY = 1.04f
                                        shadowElevation = 20f
                                        alpha = 0.95f
                                    }
                                    actionIsTarget -> {
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                }
                            }
                            .onGloballyPositioned {
                                if (!actionDragging) {
                                    RuleDragTracker.bounds[actionKey] = it.boundsInRoot()
                                }
                            }
                            .pointerInput(actionKey) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        RuleDragTracker.start(actionSource)
                                        onLongPressAction(node.id)
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        RuleDragTracker.drag(amount.x, amount.y)
                                    },
                                    onDragEnd = { RuleDragTracker.end() },
                                    onDragCancel = { RuleDragTracker.reset() },
                                )
                            },
                    ) {
                        ActionStackBlock(
                            action = act,
                            isPicked = actionIsTarget || (actionIdx == 0 && swapSelection == RuleSwapSelection.Action(node.id)),
                            isSwapTarget = actionIdx == 0 && swapSelection is RuleSwapSelection.Action &&
                                swapSelection != RuleSwapSelection.Action(node.id),
                            skillCatalog = skillCatalog,
                            language = language,
                            onEdit = { onOpenActionToolbox(node.id, actionIdx) },
                            onClear = { onClearAction(node.id, actionIdx) },
                            onLongPress = { if (actionIdx == 0) onLongPressAction(node.id) },
                            onTapForSwap = { if (actionIdx == 0) onTapActionForSwap(node.id) },
                        )
                    }
                }

                // 凹口底部快捷拼接按钮（+ 嵌套如果 / 📥 塞入 / + 动作积木）
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (depth < 3) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].first.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].first),
                            modifier = Modifier.clickable { onAddNestedBlock(node.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    tint = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].second,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = btr(isZh, "嵌套如果", "Nested If"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ControlColors[(depth + 1).coerceAtMost(ControlColors.lastIndex)].second,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF00838F).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF00838F)),
                            modifier = Modifier.clickable { onOpenMergeBlock(node.id) },
                        ) {
                            Text(
                                text = btr(isZh, "📥 塞入/合并", "📥 Insert/Merge"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00838F),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ActionSkillColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ActionSkillColor),
                        modifier = Modifier.clickable { onOpenActionToolbox(node.id, null) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = ActionSkillBorder,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (node.effectiveActions.isEmpty()) {
                                    btr(isZh, "添加动作积木", "Add Action")
                                } else {
                                    btr(isZh, "再加一个动作", "Add Another Action")
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ActionSkillBorder,
                            )
                        }
                    }
                }
        }

        // 3. C 型积木底盖
        Surface(
            shape = RoundedCornerShape(
                topStart = 0.dp,
                topEnd = 8.dp,
                bottomStart = 12.dp,
                bottomEnd = 12.dp,
            ),
            color = blockColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {}
        if (showInsertAfterLine) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp)
                    .height(4.dp)
                    .background(Color(0xFF64FFDA), RoundedCornerShape(2.dp)),
            )
        }
    }
}

/** 彩色条件胶囊积木（含官方 HV 状态图标 + 内联点按切换「是/否」+ 长按互换 + 删除）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConditionReporterBlock(
    condition: RuleCondition,
    isPicked: Boolean,
    isSwapTarget: Boolean,
    language: String,
    onEdit: () -> Unit,
    onToggleNegation: () -> Unit,
    onRemove: () -> Unit,
    onLongPress: () -> Unit,
    onTapForSwap: () -> Unit,
) {
    val isZh = language.startsWith("zh")
    val bgColor = when (condition) {
        is RuleCondition.WeaponCategoryIs,
        is RuleCondition.WeaponPrefixIs,
        is RuleCondition.WeaponSuffixIs,
        is RuleCondition.OffHandCategoryIs,
        is RuleCondition.OffHandPrefixIs,
        is RuleCondition.OffHandSuffixIs -> CondEquipColor
        is RuleCondition.TargetHasEffect,
        is RuleCondition.TargetHpCompare,
        is RuleCondition.TargetIsElite,
        is RuleCondition.AllEnemiesHaveEffect,
        is RuleCondition.TargetEffectDurationCompare,
        is RuleCondition.TargetNameMatches -> CondTargetColor
        is RuleCondition.PlayerHasEffect,
        is RuleCondition.PlayerVitalCompare,
        is RuleCondition.PlayerSparkTriggered,
        is RuleCondition.PlayerEffectDurationCompare,
        is RuleCondition.PlayerSpiritActive,
        is RuleCondition.PlayerLevelCompare -> CondPlayerColor
        is RuleCondition.EnemyCountCompare,
        is RuleCondition.EliteCountCompare,
        is RuleCondition.DefeatedCountCompare,
        is RuleCondition.SkillReady,
        is RuleCondition.RoundCompare,
        is RuleCondition.RoundLeftCompare,
        is RuleCondition.RoundTotalCompare,
        is RuleCondition.TowerFloorCompare,
        is RuleCondition.BattleTypeIs,
        is RuleCondition.DifficultyIs -> CondFieldColor
        is RuleCondition.TargetSlotCompare -> CondTargetColor
        is RuleCondition.Disabled -> Color(0xFFD32F2F)
    }
    val iconUrl = when (condition) {
        is RuleCondition.TargetHasEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.PlayerHasEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.AllEnemiesHaveEffect -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.PlayerEffectDurationCompare -> resolveEffectIconUrl(condition.effectName)
        is RuleCondition.TargetEffectDurationCompare -> resolveEffectIconUrl(condition.effectName)
        else -> null
    }
    val (prefixLabel, valueLabel) = when (condition) {
        is RuleCondition.WeaponCategoryIs -> btr(isZh, "主手", "Main") to displayWeaponCategoryLocal(condition.category, isZh)
        is RuleCondition.WeaponPrefixIs -> btr(isZh, "主手前缀", "Main Prefix") to displayEquipAffixLocal(condition.prefix, true, language, isZh)
        is RuleCondition.WeaponSuffixIs -> btr(isZh, "主手后缀", "Main Suffix") to displayEquipAffixLocal(condition.suffix, false, language, isZh)
        is RuleCondition.OffHandCategoryIs -> btr(isZh, "副手", "Offhand") to displayWeaponCategoryLocal(condition.category, isZh)
        is RuleCondition.OffHandPrefixIs -> btr(isZh, "副手前缀", "Offhand Prefix") to displayEquipAffixLocal(condition.prefix, true, language, isZh)
        is RuleCondition.OffHandSuffixIs -> btr(isZh, "副手后缀", "Offhand Suffix") to displayEquipAffixLocal(condition.suffix, false, language, isZh)
        is RuleCondition.TargetHasEffect -> btr(isZh, "怪物状态", "Target Effect") to displayEffectLocalized(condition.effectName, language, isZh)
        is RuleCondition.TargetHpCompare -> "${btr(isZh, "怪物HP", "Target HP")} ${condition.op.symbol}" to "${condition.percent}%"
        is RuleCondition.TargetIsElite -> btr(isZh, "怪物", "Target") to btr(isZh, "精英", "Elite")
        is RuleCondition.PlayerHasEffect -> btr(isZh, "自身状态", "Self Effect") to displayEffectLocalized(condition.effectName, language, isZh)
        is RuleCondition.PlayerVitalCompare -> "${btr(isZh, "自身", "Self ")}${displayVitalKindLocal(condition.vital, isZh)} ${condition.op.symbol}" to "${condition.percent}%"
        is RuleCondition.PlayerSparkTriggered -> btr(isZh, "生命火花", "Spark of Life") to btr(isZh, "已触发", "Triggered")
        is RuleCondition.EnemyCountCompare -> "${btr(isZh, "存活怪数", "Alive Enemies")} ${condition.op.symbol}" to "${condition.count}"
        is RuleCondition.SkillReady -> {
            val isItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                it.nameEn.equals(condition.skillQuery, ignoreCase = true) ||
                    HvDictionary.item(it.nameEn, "zh").equals(condition.skillQuery, ignoreCase = true)
            }
            val disp = if (isItem) {
                HvDictionary.item(BattleMacroEngine.canonicalizeItemQuery(condition.skillQuery), language)
            } else {
                displayEffectLocalized(condition.skillQuery, language, isZh)
            }
            btr(isZh, "可用", "Ready") to disp
        }
        is RuleCondition.AllEnemiesHaveEffect -> {
            val eff = displayEffectLocalized(condition.effectName, language, isZh)
            // 取反 = 存在任意一怪没有该状态（不是「所有怪都没有」）
            if (condition.negated) {
                btr(isZh, "存在怪物缺少", "Any Enemy Lacks") to eff
            } else {
                btr(isZh, "所有怪物都有", "All Enemies Have") to eff
            }
        }
        is RuleCondition.PlayerEffectDurationCompare -> btr(isZh, "自身倒计时", "Self Timer") to "${displayEffectLocalized(condition.effectName, language, isZh)} ${condition.op.symbol} ${condition.turns}T"
        is RuleCondition.TargetEffectDurationCompare -> btr(isZh, "怪物倒计时", "Target Timer") to "${displayEffectLocalized(condition.effectName, language, isZh)} ${condition.op.symbol} ${condition.turns}T"
        is RuleCondition.PlayerSpiritActive -> btr(isZh, "灵动架势", "Spirit Stance") to btr(isZh, "已开启", "Active")
        is RuleCondition.RoundCompare -> "${btr(isZh, "当前轮次", "Round")} ${condition.op.symbol}" to if (isZh) "第${condition.round}轮" else "${condition.round}"
        is RuleCondition.TargetNameMatches -> btr(isZh, "怪物名称", "Target Name") to condition.nameQuery
        is RuleCondition.BattleTypeIs -> {
            val label = BattleType.fromQuery(condition.battleType)?.label(isZh) ?: condition.battleType
            btr(isZh, "战局类型", "Battle Type") to label
        }
        is RuleCondition.EliteCountCompare -> "${btr(isZh, "精英/Boss数", "Elites/Bosses")} ${condition.op.symbol}" to "${condition.count}"
        is RuleCondition.TowerFloorCompare -> "${btr(isZh, "塔楼层数", "Tower Floor")} ${condition.op.symbol}" to if (isZh) "第${condition.floor}层" else "F${condition.floor}"
        is RuleCondition.PlayerLevelCompare -> "${btr(isZh, "角色等级", "Player Level")} ${condition.op.symbol}" to "Lv.${condition.level}"
        is RuleCondition.DefeatedCountCompare -> "${btr(isZh, "已击杀数", "Defeated")} ${condition.op.symbol}" to "${condition.count}"
        is RuleCondition.TargetSlotCompare -> "${btr(isZh, "怪物站位", "Target Slot")} ${condition.op.symbol}" to if (isZh) "${condition.slot}号位" else "#${condition.slot}"
        is RuleCondition.RoundLeftCompare -> "${btr(isZh, "剩余轮次", "Rounds Left")} ${condition.op.symbol}" to "${condition.rounds}"
        is RuleCondition.RoundTotalCompare -> "${btr(isZh, "总轮次", "Total Rounds")} ${condition.op.symbol}" to "${condition.rounds}"
        is RuleCondition.DifficultyIs -> btr(isZh, "挑战难度", "Difficulty") to condition.difficulty
        is RuleCondition.Disabled -> "🚫" to btr(isZh, "禁用", "Disabled")
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isPicked) 2.5.dp else if (isSwapTarget) 1.5.dp else 1.dp,
            color = when {
                isPicked -> Color(0xFFFFF176)
                isSwapTarget -> Color.White
                else -> Color.White.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier.clickable {
            if (RuleDragTracker.shouldSuppressClick()) return@clickable
            if (isSwapTarget) onTapForSwap() else onEdit()
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(prefixLabel, color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            if (condition !is RuleCondition.Disabled) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (condition.negated) Color(0xFFD32F2F) else Color.Black.copy(alpha = 0.25f),
                    modifier = Modifier.clickable(onClick = onToggleNegation),
                ) {
                    Text(
                        text = if (condition.negated) btr(isZh, "否", "No") else btr(isZh, "是", "Yes"),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            if (!iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = fullHvUrl(iconUrl),
                    contentDescription = valueLabel,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
            Text(
                text = valueLabel,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.2f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}

/** Scratch 风格动作堆叠积木（技能=蓝、道具=紫、基础动作=绿、弹窗=红；支持长按互换）。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ActionStackBlock(
    action: RuleAction,
    isPicked: Boolean,
    isSwapTarget: Boolean,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    onLongPress: () -> Unit,
    onTapForSwap: () -> Unit,
) {
    val isZh = language.startsWith("zh")
    val (bgColor, borderColor, headerLabel) = when (action) {
        is RuleAction.CastSkill -> Triple(ActionSkillColor, ActionSkillBorder, btr(isZh, "释放技能", "Cast Skill"))
        is RuleAction.CastSequence -> Triple(ActionSkillColor, ActionSkillBorder, btr(isZh, "顺序使用", "Cast Sequence"))
        is RuleAction.UseItem -> Triple(ActionItemColor, ActionItemBorder, btr(isZh, "使用道具", "Use Item"))
        is RuleAction.UseItemsBatch -> Triple(
            ActionItemColor,
            ActionItemBorder,
            if (action.skipIfBuffActive) {
                btr(
                    isZh,
                    "同时使用（剩余 <${action.refreshBelowTurns}T 可续）",
                    "Use Together (refresh <${action.refreshBelowTurns}T)",
                )
            } else {
                btr(isZh, "同时使用", "Use Together")
            },
        )
        is RuleAction.BasicAction -> Triple(ActionBasicColor, ActionBasicBorder, btr(isZh, "基础动作", "Basic Action"))
        is RuleAction.GuiAlert -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "弹窗提醒", "Popup Alert"))
        is RuleAction.GuiToast -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "轻提示", "Toast"))
        is RuleAction.PauseHoldAttack -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "暂停长按连击", "Pause Hold-Attack"))
        is RuleAction.StopAllLoops -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "停止所有循环", "Stop All Loops"))
        is RuleAction.PlaySound -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "提示音", "Play Sound"))
        is RuleAction.Vibrate -> Triple(ActionAlertColor, ActionAlertBorder, btr(isZh, "振动", "Vibrate"))
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isPicked) 2.5.dp else if (isSwapTarget) 1.5.dp else 1.dp,
            color = when {
                isPicked -> Color(0xFFFFF176)
                isSwapTarget -> Color.White
                else -> borderColor
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                if (RuleDragTracker.shouldSuppressClick()) return@clickable
                if (isSwapTarget) onTapForSwap() else onEdit()
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val targetTag = when (action) {
                    is RuleAction.CastSkill -> formatTargetFilterLocal(action.targetFilter, language, isZh)
                    is RuleAction.CastSequence -> formatTargetFilterLocal(action.targetFilter, language, isZh)
                    is RuleAction.BasicAction -> formatTargetFilterLocal(action.targetFilter, language, isZh)
                    else -> ""
                }
                val thenWord = btr(isZh, "那么", "Then")
                Text(
                    text = if (targetTag.isNotBlank()) "$thenWord · $headerLabel $targetTag" else "$thenWord · $headerLabel",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                when (action) {
                    is RuleAction.CastSkill -> {
                        val icon = resolveSkillIconUrl(action.skillQuery, skillCatalog, language)
                        SkillPillOnBlock(
                            label = BattleLogTranslator.displayEffectName(action.skillQuery, language),
                            iconUrl = icon,
                        )
                    }
                    is RuleAction.CastSequence -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            action.skillQueries.forEachIndexed { idx, q ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val canonicalItem = BattleMacroEngine.canonicalizeItemQuery(q)
                                    val isKnownItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                                        it.nameEn.equals(canonicalItem, ignoreCase = true)
                                    } || canonicalItem in listOf("Energy Drink", "Caffeinated Candy", "Scroll of the Avatar")
                                    SkillPillOnBlock(
                                        label = if (isKnownItem) {
                                            HvDictionary.item(canonicalItem, language)
                                        } else {
                                            BattleLogTranslator.displayEffectName(q, language)
                                        },
                                        iconUrl = if (isKnownItem) null else resolveSkillIconUrl(q, skillCatalog, language),
                                        itemName = canonicalItem.takeIf { isKnownItem },
                                    )
                                    if (idx < action.skillQueries.lastIndex) {
                                        Text("→", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    is RuleAction.UseItem -> {
                        val slotText = action.slotKey?.takeIf { it.isNotBlank() }?.let {
                            "[${btr(isZh, "槽位", "Slot")} ${EquippedBattleItemsCache.formatSlotLabel(it)}] "
                        }.orEmpty()
                        val canonicalItem = BattleMacroEngine.canonicalizeItemQuery(action.itemQuery)
                        SkillPillOnBlock(
                            label = "$slotText${HvDictionary.item(canonicalItem, language)}",
                            iconUrl = null,
                            itemName = canonicalItem,
                        )
                    }
                    is RuleAction.UseItemsBatch -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            action.itemQueries.forEachIndexed { idx, q ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val isKnownItem = BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                                        it.nameEn.equals(q, ignoreCase = true) ||
                                            HvDictionary.item(it.nameEn, "zh").equals(q, ignoreCase = true)
                                    }
                                    val canonicalItem = if (isKnownItem) BattleMacroEngine.canonicalizeItemQuery(q) else null
                                    SkillPillOnBlock(
                                        label = if (canonicalItem != null) {
                                            HvDictionary.item(canonicalItem, language)
                                        } else {
                                            BattleLogTranslator.displayEffectName(q, language)
                                        },
                                        iconUrl = if (isKnownItem) null else resolveSkillIconUrl(q, skillCatalog, language),
                                        itemName = canonicalItem,
                                    )
                                    if (idx < action.itemQueries.lastIndex) {
                                        Text("+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                    is RuleAction.BasicAction -> {
                        val modeLabel = when (action.mode.lowercase()) {
                            "attack" -> btr(isZh, "普通攻击 / 法杖敲击", "Attack / Staff Strike")
                            "spirit_on" -> btr(isZh, "开启灵动架势", "Enable Spirit Stance")
                            "spirit_off" -> btr(isZh, "关闭灵动架势", "Disable Spirit Stance")
                            "spirit" -> btr(isZh, "切换灵动架势", "Toggle Spirit Stance")
                            "defend" -> btr(isZh, "防御", "Defend")
                            "focus" -> btr(isZh, "专注", "Focus")
                            else -> action.mode
                        }
                        Text(modeLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    is RuleAction.GuiAlert -> {
                        val locTitle = BattleRuleEngine.localizePresetText(action.title, isZh)
                        val locMsg = BattleRuleEngine.localizePresetText(action.message, isZh)
                        Text(
                            text = if (isZh) "【$locTitle】$locMsg" else "[$locTitle] $locMsg",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.GuiToast -> {
                        Text(action.message, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    is RuleAction.PauseHoldAttack -> {
                        Text(
                            text = action.message.ifBlank { btr(isZh, "触发后立即中止长按连击模式", "Immediately stops hold-attack mode when triggered") },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.StopAllLoops -> {
                        val locMsg = BattleRuleEngine.localizePresetText(action.message, isZh)
                        Text(
                            text = locMsg.ifBlank { btr(isZh, "触发后立即停止所有本轮循环与长按连击", "Immediately stops all round loops and hold-attack") },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.PlaySound -> {
                        Text(
                            text = "🔊 ${RuleAlertSound.fromName(action.sound).displayLabel(isZh)} · ${btr(isZh, "音量", "Vol")} ${action.volumePercent}%",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    is RuleAction.Vibrate -> {
                        Text(
                            text = "📳 ${btr(isZh, "振动", "Vibrate")} ${action.durationMs}ms · ${btr(isZh, "强度", "Amp")} ${action.amplitude}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(26.dp),
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SkillPillOnBlock(label: String, iconUrl: String?, itemName: String? = null) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.22f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (itemName != null) {
                com.hv.pocket.core.ui.components.HvItemIcon(itemName, Modifier.size(18.dp))
            } else if (!iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = fullHvUrl(iconUrl),
                    contentDescription = label,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 规则列表页的紧凑积木缩略预览（让列表页与积木编辑器视觉风格完全统一）。 */
private fun countRuleTreeNodes(rule: BattleRule): Int =
    1 + rule.childRules.sumOf { countRuleTreeNodes(it) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleBlockMiniPreview(
    rule: BattleRule,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    depth: Int = 0,
    collapsedParent: Boolean = false,
    isParentDisabled: Boolean = false,
) {
    val isZh = language.startsWith("zh")
    val isEffectiveDisabled = isParentDisabled || (depth > 0 && !rule.enabled) || rule.conditions.any { it is RuleCondition.Disabled }
    val totalNodes = remember(rule) { if (depth == 0) countRuleTreeNodes(rule) else 0 }
    val isLargeTree = depth == 0 && (rule.childRules.size > 3 || totalNodes > 5)
    var expanded by remember(rule.id) { mutableStateOf(false) }
    val shouldTruncate = (isLargeTree && !expanded) || collapsedParent
    val maxChildrenToShow = if (depth == 0) 3 else 2
    val visibleChildren = if (shouldTruncate) rule.childRules.take(maxChildrenToShow) else rule.childRules
    val hiddenChildCount = (rule.childRules.size - visibleChildren.size).coerceAtLeast(0)

    val (blockColor, _) = when {
        isEffectiveDisabled -> Color(0xFF616161) to Color(0xFF424242)
        rule.repeatInRound -> Color(0xFF00838F) to Color(0xFF005662)
        else -> ControlColors[depth.coerceAtMost(ControlColors.lastIndex)]
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomEnd = 6.dp, bottomStart = 0.dp),
            color = blockColor.copy(alpha = 0.92f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FlowRow(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = when {
                        rule.repeatInRound -> btr(isZh, "🔁 循环(本轮)", "🔁 Loop (Round)")
                        depth == 0 -> btr(isZh, "如果", "If")
                        else -> btr(isZh, "子如果", "Sub-If")
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (rule.conditions.isEmpty()) {
                    Text(btr(isZh, "始终满足", "Always True"), color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp)
                } else {
                    rule.conditions.forEachIndexed { idx, c ->
                        if (idx > 0) {
                            Text(
                                text = if (rule.logic == ConditionLogic.ALL) btr(isZh, "且", "AND") else btr(isZh, "或", "OR"),
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (c is RuleCondition.Disabled) Color(0xFFD32F2F) else Color.Black.copy(alpha = 0.22f),
                        ) {
                            val icon = when (c) {
                                is RuleCondition.TargetHasEffect -> resolveEffectIconUrl(c.effectName)
                                is RuleCondition.PlayerHasEffect -> resolveEffectIconUrl(c.effectName)
                                else -> null
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (!icon.isNullOrBlank()) {
                                    AsyncImage(
                                        model = fullHvUrl(icon),
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp).clip(RoundedCornerShape(2.dp)),
                                    )
                                }
                                Text(
                                    text = formatConditionLocal(c, language, isZh),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val spinePx = 6.dp.toPx()
                    drawRect(
                        color = blockColor.copy(alpha = 0.92f),
                        topLeft = Offset.Zero,
                        size = Size(spinePx, size.height),
                    )
                    drawRect(
                        color = blockColor.copy(alpha = 0.06f),
                        topLeft = Offset(spinePx, 0f),
                        size = Size((size.width - spinePx).coerceAtLeast(0f), size.height),
                    )
                }
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp)
                .graphicsLayer { alpha = if (isEffectiveDisabled) 0.52f else 1f },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
                visibleChildren.forEach { child ->
                    RuleBlockMiniPreview(
                        rule = child,
                        skillCatalog = skillCatalog,
                        language = language,
                        depth = depth + 1,
                        collapsedParent = shouldTruncate,
                        isParentDisabled = isEffectiveDisabled,
                    )
                }
                if (depth > 0 && hiddenChildCount > 0) {
                    Text(
                        text = btr(
                            isZh,
                            "… 另有 $hiddenChildCount 条子积木（展开顶层查看）",
                            "… $hiddenChildCount more sub-block(s) (expand root to view)",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                if (isLargeTree) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded },
                    ) {
                        Text(
                            text = if (expanded) {
                                btr(
                                    isZh,
                                    "▲ 收起预览（共 ${rule.childRules.size} 条子规则 / $totalNodes 个积木）",
                                    "▲ Collapse (${rule.childRules.size} sub-rules / $totalNodes blocks)",
                                )
                            } else {
                                btr(
                                    isZh,
                                    "▼ 展开全部（已折叠 ${if (hiddenChildCount > 0) "$hiddenChildCount 条子规则 / " else ""}共 $totalNodes 个积木）",
                                    "▼ Expand All (${if (hiddenChildCount > 0) "$hiddenChildCount hidden / " else ""}$totalNodes blocks)",
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                rule.effectiveActions.forEachIndexed { actionIdx, act ->
                    val actBg = when (act) {
                        is RuleAction.CastSkill, is RuleAction.CastSequence -> ActionSkillColor
                        is RuleAction.UseItem, is RuleAction.UseItemsBatch -> ActionItemColor
                        is RuleAction.BasicAction -> ActionBasicColor
                        is RuleAction.GuiAlert, is RuleAction.GuiToast, is RuleAction.PauseHoldAttack, is RuleAction.StopAllLoops -> ActionAlertColor
                        is RuleAction.PlaySound, is RuleAction.Vibrate -> ActionAlertColor
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = actBg.copy(alpha = 0.92f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            // 多动作时标注序号，明确执行顺序
                            text = if (rule.effectiveActions.size > 1) {
                                "${actionIdx + 1}. ${formatActionLocal(act, language, isZh)}"
                            } else {
                                "${btr(isZh, "那么", "Then")} ${formatActionLocal(act, language, isZh)}"
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topEnd = 4.dp))
                .background(blockColor.copy(alpha = 0.92f)),
        )
    }
}

// ── 全屏积木箱：条件积木（5 大分类 + 实时搜索框） ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ConditionToolboxSheet(
    existingCondition: RuleCondition? = null,
    carriedItems: List<CarriedBattleItem> = emptyList(),
    skillCatalog: List<RuleSkillCatalogEntry> = EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG,
    onDismiss: () -> Unit,
    onAddCondition: (RuleCondition) -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = language.startsWith("zh")

    // 内部仍使用 0..8 细分子类型，顶层界面压缩合并为 5 大类：
    // 0=装备(0), 1=状态效果(1), 2=自身(2=资源, 5=灵动架势), 3=怪物(3=血量, 4=存活怪数, 7=名称), 4=战局(6=轮次, 8=战局类型)
    var categoryIdx by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponCategoryIs,
                is RuleCondition.WeaponPrefixIs,
                is RuleCondition.WeaponSuffixIs,
                is RuleCondition.OffHandCategoryIs,
                is RuleCondition.OffHandPrefixIs,
                is RuleCondition.OffHandSuffixIs,
                null -> 0
                is RuleCondition.TargetHasEffect,
                is RuleCondition.PlayerHasEffect,
                is RuleCondition.AllEnemiesHaveEffect,
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.TargetEffectDurationCompare,
                is RuleCondition.PlayerSparkTriggered -> 1
                is RuleCondition.PlayerVitalCompare,
                is RuleCondition.PlayerLevelCompare -> 2
                is RuleCondition.TargetHpCompare -> 3
                is RuleCondition.EnemyCountCompare,
                is RuleCondition.EliteCountCompare,
                is RuleCondition.DefeatedCountCompare -> 4
                is RuleCondition.PlayerSpiritActive,
                is RuleCondition.SkillReady -> 5
                is RuleCondition.RoundCompare,
                is RuleCondition.RoundLeftCompare,
                is RuleCondition.RoundTotalCompare,
                is RuleCondition.TowerFloorCompare -> 6
                is RuleCondition.TargetNameMatches,
                is RuleCondition.TargetIsElite,
                is RuleCondition.TargetSlotCompare -> 7
                is RuleCondition.BattleTypeIs,
                is RuleCondition.DifficultyIs -> 8
                is RuleCondition.Disabled -> 9
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var equipHand by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.OffHandCategoryIs,
                is RuleCondition.OffHandPrefixIs,
                is RuleCondition.OffHandSuffixIs -> 1
                else -> 0
            }
        )
    }
    var equipAttr by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponPrefixIs, is RuleCondition.OffHandPrefixIs -> 1
                is RuleCondition.WeaponSuffixIs, is RuleCondition.OffHandSuffixIs -> 2
                else -> 0
            }
        )
    }
    var effectTarget by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerHasEffect,
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.PlayerSparkTriggered -> 1
                is RuleCondition.AllEnemiesHaveEffect -> 2
                else -> 0
            }
        )
    }
    var effectMode by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare,
                is RuleCondition.TargetEffectDurationCompare -> 1
                else -> 0
            }
        )
    }
    var condNegated by remember(existingCondition) {
        mutableStateOf(existingCondition?.negated ?: false)
    }
    var condValue by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.WeaponCategoryIs -> existingCondition.category
                is RuleCondition.WeaponPrefixIs -> existingCondition.prefix
                is RuleCondition.WeaponSuffixIs -> existingCondition.suffix
                is RuleCondition.OffHandCategoryIs -> existingCondition.category
                is RuleCondition.OffHandPrefixIs -> existingCondition.prefix
                is RuleCondition.OffHandSuffixIs -> existingCondition.suffix
                is RuleCondition.TargetHasEffect -> existingCondition.effectName
                is RuleCondition.PlayerHasEffect -> existingCondition.effectName
                is RuleCondition.AllEnemiesHaveEffect -> existingCondition.effectName
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.effectName
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.effectName
                is RuleCondition.PlayerSparkTriggered -> "生命火花"
                is RuleCondition.PlayerVitalCompare -> existingCondition.percent.toString()
                is RuleCondition.PlayerLevelCompare -> existingCondition.level.toString()
                is RuleCondition.TargetHpCompare -> existingCondition.percent.toString()
                is RuleCondition.EnemyCountCompare -> existingCondition.count.toString()
                is RuleCondition.EliteCountCompare -> existingCondition.count.toString()
                is RuleCondition.DefeatedCountCompare -> existingCondition.count.toString()
                is RuleCondition.PlayerSpiritActive -> ""
                is RuleCondition.RoundCompare -> existingCondition.round.toString()
                is RuleCondition.RoundLeftCompare -> existingCondition.rounds.toString()
                is RuleCondition.RoundTotalCompare -> existingCondition.rounds.toString()
                is RuleCondition.TowerFloorCompare -> existingCondition.floor.toString()
                is RuleCondition.TargetNameMatches -> existingCondition.nameQuery
                is RuleCondition.TargetIsElite -> "Elite"
                is RuleCondition.TargetSlotCompare -> existingCondition.slot.toString()
                is RuleCondition.SkillReady -> existingCondition.skillQuery
                is RuleCondition.BattleTypeIs -> existingCondition.battleType
                is RuleCondition.DifficultyIs -> existingCondition.difficulty
                is RuleCondition.Disabled -> ""
                null -> "法杖"
            }
        )
    }
    var durationOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.op
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.op
                else -> CompareOp.LTE
            }
        )
    }
    var durationTurns by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerEffectDurationCompare -> existingCondition.turns.toString()
                is RuleCondition.TargetEffectDurationCompare -> existingCondition.turns.toString()
                else -> "3"
            }
        )
    }
    var vitalKind by remember(existingCondition) {
        mutableStateOf((existingCondition as? RuleCondition.PlayerVitalCompare)?.vital ?: VitalKind.HP)
    }
    var selfSubMode by remember(existingCondition) {
        mutableIntStateOf(if (existingCondition is RuleCondition.PlayerLevelCompare) 1 else 0)
    }
    var countSubMode by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.EliteCountCompare -> 1
                is RuleCondition.DefeatedCountCompare -> 2
                else -> 0
            },
        )
    }
    var spiritSkillSubMode by remember(existingCondition) {
        mutableIntStateOf(if (existingCondition is RuleCondition.SkillReady) 1 else 0)
    }
    var readySourceTab by remember(existingCondition) {
        val initIsItem = (existingCondition as? RuleCondition.SkillReady)?.skillQuery?.let { q ->
            BattleMacroEngine.ALL_BATTLE_ITEMS.any {
                it.nameEn.equals(q, ignoreCase = true) ||
                    HvDictionary.item(it.nameEn, "zh").equals(q, ignoreCase = true)
            }
        } ?: false
        mutableIntStateOf(if (initIsItem) 1 else 0) // 0 = 技能, 1 = 物品
    }
    var readySkillCategory by remember { mutableStateOf("全部") }
    var readyItemCategory by remember(carriedItems.isNotEmpty()) {
        mutableStateOf(if (carriedItems.isNotEmpty()) "已携带" else "全部")
    }
    val allReadySkills = remember(skillCatalog) {
        val tierMacros = listOf(
            RuleSkillCatalogEntry(-3, "T3", ""),
            RuleSkillCatalogEntry(-2, "T2", ""),
            RuleSkillCatalogEntry(-1, "T1", ""),
        )
        val existingNames = skillCatalog.map { it.nameEn.lowercase() }.toSet()
        tierMacros.filterNot { it.nameEn.lowercase() in existingNames } + skillCatalog
    }
    var roundSubMode by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.RoundLeftCompare -> 1
                is RuleCondition.RoundTotalCompare -> 2
                is RuleCondition.TowerFloorCompare -> 3
                else -> 0
            },
        )
    }
    var targetTraitSubMode by remember(existingCondition) {
        mutableIntStateOf(
            when (existingCondition) {
                is RuleCondition.TargetIsElite -> 1
                is RuleCondition.TargetSlotCompare -> 2
                else -> 0
            },
        )
    }
    var battleMetaSubMode by remember(existingCondition) {
        mutableIntStateOf(if (existingCondition is RuleCondition.DifficultyIs) 1 else 0)
    }
    var vitalOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.PlayerVitalCompare -> existingCondition.op
                is RuleCondition.PlayerLevelCompare -> existingCondition.op
                else -> CompareOp.LT
            },
        )
    }
    var targetHpOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.TargetHpCompare -> existingCondition.op
                is RuleCondition.TargetSlotCompare -> existingCondition.op
                else -> CompareOp.LT
            },
        )
    }
    var enemyCountOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.EnemyCountCompare -> existingCondition.op
                is RuleCondition.EliteCountCompare -> existingCondition.op
                is RuleCondition.DefeatedCountCompare -> existingCondition.op
                else -> CompareOp.GTE
            },
        )
    }
    var roundOp by remember(existingCondition) {
        mutableStateOf(
            when (existingCondition) {
                is RuleCondition.RoundCompare -> existingCondition.op
                is RuleCondition.RoundLeftCompare -> existingCondition.op
                is RuleCondition.RoundTotalCompare -> existingCondition.op
                is RuleCondition.TowerFloorCompare -> existingCondition.op
                else -> CompareOp.GTE
            },
        )
    }

    fun defaultValueForCurrent(): String = when (categoryIdx) {
        0 -> when {
            equipHand == 0 && equipAttr == 0 -> "法杖"
            equipHand == 0 && equipAttr == 1 -> "疾风"
            equipHand == 0 && equipAttr == 2 -> "毁灭"
            equipHand == 1 && equipAttr == 0 -> "盾牌"
            equipHand == 1 && equipAttr == 1 -> "盾化"
            else -> "屠戮"
        }
        1 -> when {
            effectTarget == 1 && effectMode == 0 -> "生命火花"
            effectTarget == 1 && effectMode == 1 -> "细胞活化"
            else -> "陷危"
        }
        2 -> if (selfSubMode == 1) "300" else "30"
        3 -> "50"
        4 -> if (countSubMode == 1) "1" else "2"
        5 -> if (spiritSkillSubMode == 1) "T3" else ""
        6 -> when (roundSubMode) {
            1 -> "0"
            2 -> "25"
            3 -> "40"
            else -> "10"
        }
        7 -> when (targetTraitSubMode) {
            1 -> "Elite"
            2 -> "4"
            else -> "Yggdrasil"
        }
        else -> if (battleMetaSubMode == 1) "PFUDOR" else "遭遇战"
    }

    val prefixPresets = remember {
        val core = listOf("疾风", "灼热", "极寒", "闪电", "神圣", "恶魔", "虚空", "魔光", "神秘", "充能", "盾化", "残暴")
        val extra = EquipmentDictZh.prefixes.values.distinct().filterNot { it in core }.take(18)
        core + extra
    }
    val suffixPresets = remember {
        val core = listOf("毁灭", "专注", "屠戮", "猫头鹰", "狐狸", "元素使", "芬里尔", "弗雷", "雷神", "魔导", "格挡", "屏障")
        val extra = EquipmentDictZh.suffixes.values.distinct().filterNot { it in core }.take(18)
        core + extra
    }

    fun submitCondition() {
        if (categoryIdx == 9) {
            onAddCondition(RuleCondition.Disabled())
            return
        }
        val v = condValue.trim()
        val needsValue = !(categoryIdx == 5 && spiritSkillSubMode == 0) &&
            !(categoryIdx == 7 && targetTraitSubMode == 1)
        if (needsValue && v.isEmpty()) return
        val cond = when (categoryIdx) {
            0 -> when {
                equipHand == 0 && equipAttr == 0 -> RuleCondition.WeaponCategoryIs(v, condNegated)
                equipHand == 0 && equipAttr == 1 -> RuleCondition.WeaponPrefixIs(v, condNegated)
                equipHand == 0 && equipAttr == 2 -> RuleCondition.WeaponSuffixIs(v, condNegated)
                equipHand == 1 && equipAttr == 0 -> RuleCondition.OffHandCategoryIs(v, condNegated)
                equipHand == 1 && equipAttr == 1 -> RuleCondition.OffHandPrefixIs(v, condNegated)
                else -> RuleCondition.OffHandSuffixIs(v, condNegated)
            }
            1 -> when {
                effectTarget == 2 -> RuleCondition.AllEnemiesHaveEffect(v, condNegated)
                effectTarget == 1 && effectMode == 0 -> RuleCondition.PlayerHasEffect(v, condNegated)
                effectTarget == 1 && effectMode == 1 -> RuleCondition.PlayerEffectDurationCompare(v, durationOp, durationTurns.toIntOrNull() ?: 3, condNegated)
                effectMode == 0 -> RuleCondition.TargetHasEffect(v, condNegated)
                else -> RuleCondition.TargetEffectDurationCompare(v, durationOp, durationTurns.toIntOrNull() ?: 3, condNegated)
            }
            2 -> if (selfSubMode == 1) {
                RuleCondition.PlayerLevelCompare(vitalOp, v.toIntOrNull() ?: 300, condNegated)
            } else {
                RuleCondition.PlayerVitalCompare(vitalKind, vitalOp, v.toIntOrNull() ?: 30, condNegated)
            }
            3 -> RuleCondition.TargetHpCompare(targetHpOp, v.toIntOrNull() ?: 50, condNegated)
            4 -> when (countSubMode) {
                1 -> RuleCondition.EliteCountCompare(enemyCountOp, v.toIntOrNull() ?: 1, condNegated)
                2 -> RuleCondition.DefeatedCountCompare(enemyCountOp, v.toIntOrNull() ?: 1, condNegated)
                else -> RuleCondition.EnemyCountCompare(enemyCountOp, v.toIntOrNull() ?: 2, condNegated)
            }
            5 -> if (spiritSkillSubMode == 1) {
                RuleCondition.SkillReady(v, condNegated)
            } else {
                RuleCondition.PlayerSpiritActive(condNegated)
            }
            6 -> when (roundSubMode) {
                1 -> RuleCondition.RoundLeftCompare(roundOp, v.toIntOrNull() ?: 0, condNegated)
                2 -> RuleCondition.RoundTotalCompare(roundOp, v.toIntOrNull() ?: 25, condNegated)
                3 -> RuleCondition.TowerFloorCompare(roundOp, v.toIntOrNull() ?: 40, condNegated)
                else -> RuleCondition.RoundCompare(roundOp, v.toIntOrNull() ?: 10, condNegated)
            }
            7 -> when (targetTraitSubMode) {
                1 -> RuleCondition.TargetIsElite(condNegated)
                2 -> RuleCondition.TargetSlotCompare(targetHpOp, (v.toIntOrNull() ?: 4).coerceIn(1, 10), condNegated)
                else -> RuleCondition.TargetNameMatches(v, condNegated)
            }
            else -> if (battleMetaSubMode == 1) {
                RuleCondition.DifficultyIs(v, condNegated)
            } else {
                RuleCondition.BattleTypeIs(v, condNegated)
            }
        }
        onAddCondition(cond)
    }

    val condGroup = when (categoryIdx) {
        0 -> 0
        1 -> 1
        2, 5 -> 2
        3, 4, 7 -> 3
        9 -> 5
        else -> 4
    }
    val q = searchQuery.trim()
    val quickCategoryMatches = remember(q, prefixPresets, suffixPresets, isZh) {
        if (q.isEmpty()) emptyList()
        else {
            val equipKw = "装备 武器 主手 副手 法杖 盾牌 单手 双手 前缀 后缀 equip weapon main offhand staff shield prefix suffix " +
                prefixPresets.joinToString(" ") + " " + suffixPresets.joinToString(" ")
            val effectKw = "状态 效果 buff debuff 倒计时 回合 effect status timer duration turns " +
                DEBUFF_PRESETS.joinToString(" ") { "${it.label} ${it.enLabel}" } + " " +
                BUFF_PRESETS.joinToString(" ") { "${it.label} ${it.enLabel}" }
            listOf(
                Triple(0, btr(isZh, "装备（主/副手·种类/前缀/后缀）", "Equipment (Main/Offhand · Type/Prefix/Suffix)"), equipKw),
                Triple(1, btr(isZh, "状态效果（怪物/自身/全怪·倒计时）", "Status Effects (Target/Self/All · Timer)"), effectKw),
                Triple(2, btr(isZh, "自身属性（HP/MP/SP/斗气/等级）", "Self Stats (HP/MP/SP/OC/Level)"), "自身 资源 血量 hp mp sp 生命 魔力 灵力 斗气 oc overcharge 等级 level lv self vital"),
                Triple(5, btr(isZh, "自身 · 灵动 / 技能与物品可用", "Self · Spirit Stance / Skill & Item Ready"), "灵动 架势 spirit stance 技能 物品 道具 可用 冷却 cooldown ready item potion draught gem t1 t2 t3"),
                Triple(3, btr(isZh, "怪物 · 血量百分比", "Target · HP %"), "怪物 血量 hp 百分比 target enemy health percent"),
                Triple(4, btr(isZh, "怪物 · 数量统计（存活/精英/已击杀）", "Enemies · Count (Alive/Elites/Defeated)"), "怪物 数量 存活 怪数 精英 boss 击杀 defeated enemy count alive elite"),
                Triple(7, btr(isZh, "怪物 · 特征（名称/精英/站位）", "Target · Traits (Name/Elite/Slot)"), "怪物 名称 名字 name 精英 boss 站位 位置 index slot target yggdrasil"),
                Triple(6, btr(isZh, "战局 · 轮次与塔层", "Battle · Round & Tower Floor"), "轮次 回合 第几轮 剩余 总轮次 塔楼 塔层 round wave floor tower"),
                Triple(8, btr(isZh, "战局 · 类型与难度", "Battle · Type & Difficulty"), "战局 类型 遭遇战 竞技场 浴血擂台 压榨界 塔楼 道具界 难度 battle type difficulty encounter arena ring blood grindfest tower item world normal hard nightmare hell nintendo iwbth pfudor"),
                Triple(9, btr(isZh, "🚫 禁用（跳过本节点及子积木）", "🚫 Disabled (Skip Node & Children)"), "禁用 屏蔽 停用 关闭 注释 disable skip mute off"),
            ).filter { (_, label, kw) ->
                label.contains(q, ignoreCase = true) || kw.contains(q, ignoreCase = true)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .zIndex(30f),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existingCondition != null) {
                                btr(isZh, "编辑条件积木", "Edit Condition")
                            } else {
                                btr(isZh, "添加条件积木", "Add Condition")
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        TextButton(onClick = { submitCondition() }) {
                            Text(
                                if (existingCondition != null) btr(isZh, "保存", "Save") else btr(isZh, "添加", "Add"),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { submitCondition() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (existingCondition != null) {
                                btr(isZh, "保存修改", "Save Changes")
                            } else {
                                btr(isZh, "拼接条件积木", "Add Condition Block")
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 实时搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        btr(
                            isZh,
                            "搜索条件或预设（如：陷危、法杖、HP、轮次、遭遇战）",
                            "Search conditions or presets (e.g. Imperiled, Staff, HP, Round, Arena)",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (quickCategoryMatches.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    quickCategoryMatches.forEach { (targetCatIdx, label, _) ->
                        FilterChip(
                            selected = categoryIdx == targetCatIdx,
                            onClick = {
                                categoryIdx = targetCatIdx
                                condValue = defaultValueForCurrent()
                                if (targetCatIdx == 1 && effectTarget == 2) condNegated = true
                            },
                            label = { Text("→ $label", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 压缩后的 5 大顶层分类 + 独立红色「🚫 禁用」标记块
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    btr(isZh, "装备", "Equipment"),
                    btr(isZh, "状态效果", "Effects"),
                    btr(isZh, "自身", "Self"),
                    btr(isZh, "怪物", "Enemy"),
                    btr(isZh, "战局", "Battle"),
                ).forEachIndexed { gIdx, label ->
                    FilterChip(
                        selected = condGroup == gIdx,
                        onClick = {
                            categoryIdx = when (gIdx) {
                                0 -> 0
                                1 -> 1
                                2 -> if (categoryIdx == 5) 5 else 2
                                3 -> if (categoryIdx in listOf(3, 4, 7)) categoryIdx else 3
                                else -> if (categoryIdx == 8) 8 else 6
                            }
                            condValue = defaultValueForCurrent()
                            if (categoryIdx == 1 && effectTarget == 2) condNegated = true
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
                FilterChip(
                    selected = categoryIdx == 9,
                    onClick = {
                        categoryIdx = 9
                        condNegated = false
                    },
                    label = {
                        Text(
                            btr(isZh, "🚫 禁用", "🚫 Disabled"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (categoryIdx == 9) Color.White else Color(0xFFD32F2F),
                        )
                    },
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFD32F2F),
                        selectedLabelColor = Color.White,
                    ),
                    border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = categoryIdx == 9,
                        borderColor = Color(0xFFD32F2F).copy(alpha = 0.7f),
                        selectedBorderColor = Color(0xFFB71C1C),
                    ),
                )
            }

            if (categoryIdx == 9) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFD32F2F).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFFD32F2F).copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = btr(isZh, "🚫 禁用标记块（固定红色）", "🚫 Disabled Marker (Fixed Red)"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F),
                        )
                        Text(
                            text = btr(
                                isZh,
                                "放入此标记后，当前积木节点及其下方全部子积木均会置灰，并且在「且 / 或」任意逻辑下都直接跳过不执行。点击红块上的 × 删除即可恢复启用。",
                                "When placed on a node, this node and all nested sub-blocks are greyed out and skipped under both AND & OR logic. Tap × on the red block to re-enable.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 自身子维度：属性与等级 / 灵动架势 / 技能可用（直接平铺展示）
            if (condGroup == 2) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = categoryIdx == 2,
                        onClick = {
                            categoryIdx = 2
                            condValue = defaultValueForCurrent()
                        },
                        label = { Text(btr(isZh, "属性 / 等级", "Vitals / Level"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = categoryIdx == 5 && spiritSkillSubMode == 0,
                        onClick = {
                            categoryIdx = 5
                            spiritSkillSubMode = 0
                            condValue = ""
                        },
                        label = { Text(btr(isZh, "灵动架势", "Spirit Stance"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = categoryIdx == 5 && spiritSkillSubMode == 1,
                        onClick = {
                            categoryIdx = 5
                            spiritSkillSubMode = 1
                            if (condValue.isBlank()) condValue = "T3"
                        },
                        label = { Text(btr(isZh, "技能 / 物品可用", "Skill / Item Ready"), style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            // 技能 / 物品可用：来源切换（技能 / 物品）与分类筛选（固定在预设上方，切换不跳动）
            if (categoryIdx == 5 && spiritSkillSubMode == 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = readySourceTab == 0,
                        onClick = { readySourceTab = 0 },
                        label = { Text(btr(isZh, "技能", "Skills"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = readySourceTab == 1,
                        onClick = { readySourceTab = 1 },
                        label = { Text(btr(isZh, "物品", "Items"), style = MaterialTheme.typography.labelSmall) },
                    )
                }
                if (readySourceTab == 0) {
                    val hasOther = remember(allReadySkills) { allReadySkills.any { skillCategoryKey(it) == "其他" } }
                    val skillCats = remember(hasOther) {
                        buildList {
                            add("全部"); add("元素法术"); add("武器战技"); add("减益"); add("治疗/增益"); add("特殊")
                            if (hasOther) add("其他")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        skillCats.forEach { cat ->
                            FilterChip(
                                selected = readySkillCategory == cat,
                                onClick = { readySkillCategory = cat },
                                label = { Text(displaySkillCategoryLocal(cat, isZh), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                } else {
                    val itemCats = remember(carriedItems.isNotEmpty()) {
                        if (carriedItems.isNotEmpty()) listOf("已携带", "全部", "宝石", "回复品", "魔药", "卷轴")
                        else listOf("全部", "宝石", "回复品", "魔药", "卷轴")
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemCats.forEach { cat ->
                            FilterChip(
                                selected = readyItemCategory == cat,
                                onClick = { readyItemCategory = cat },
                                label = { Text(displayItemCategoryLocal(cat, isZh), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            // 怪物子维度：血量% / 数量统计 / 名称与特征
            if (condGroup == 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(btr(isZh, "判定项", "Check"), style = MaterialTheme.typography.labelSmall)
                    listOf(
                        3 to btr(isZh, "血量%", "HP %"),
                        4 to btr(isZh, "数量统计", "Count"),
                        7 to btr(isZh, "名称 / 特征", "Name / Trait"),
                    ).forEach { (idx, lbl) ->
                        FilterChip(
                            selected = categoryIdx == idx,
                            onClick = {
                                categoryIdx = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 战局子维度：轮次与塔层 / 类型与难度
            if (condGroup == 4) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(btr(isZh, "判定项", "Check"), style = MaterialTheme.typography.labelSmall)
                    listOf(
                        6 to btr(isZh, "轮次 / 塔层", "Round / Floor"),
                        8 to btr(isZh, "类型 / 难度", "Type / Diff"),
                    ).forEach { (idx, lbl) ->
                        FilterChip(
                            selected = categoryIdx == idx,
                            onClick = {
                                categoryIdx = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 子维度切换：装备条件（主/副手 + 种类/前缀/后缀）
            if (categoryIdx == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(btr(isZh, "部位", "Slot"), style = MaterialTheme.typography.labelSmall)
                    listOf(btr(isZh, "主手", "Main"), btr(isZh, "副手", "Offhand")).forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = equipHand == i,
                            onClick = {
                                equipHand = i
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(btr(isZh, "属性", "Attr"), style = MaterialTheme.typography.labelSmall)
                    listOf(
                        btr(isZh, "种类", "Type"),
                        btr(isZh, "前缀", "Prefix"),
                        btr(isZh, "后缀", "Suffix"),
                    ).forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = equipAttr == i,
                            onClick = {
                                equipAttr = i
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 子维度切换：状态效果（第一行：目标；第二行：拥有状态 / 剩余回合）
            if (categoryIdx == 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        btr(isZh, "选中怪物", "Target"),
                        btr(isZh, "自身", "Self"),
                        btr(isZh, "所有存活怪", "All Alive Enemies"),
                    ).forEachIndexed { i, lbl ->
                        FilterChip(
                            selected = effectTarget == i,
                            onClick = {
                                effectTarget = i
                                if (i == 2) {
                                    effectMode = 0
                                    condNegated = true
                                }
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (effectTarget != 2) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            btr(isZh, "拥有状态", "Has Effect"),
                            btr(isZh, "剩余回合", "Turns Left"),
                        ).forEachIndexed { i, lbl ->
                            FilterChip(
                                selected = effectMode == i,
                                onClick = {
                                    effectMode = i
                                    condValue = defaultValueForCurrent()
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            // （快捷预设/示例选单已统一移至所有子维度与运算符下方、紧贴输入框上方，避免切换子分类时下方选项跳动）

            if (categoryIdx == 2) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        VitalKind.HP to btr(isZh, "生命", "HP"),
                        VitalKind.MP to btr(isZh, "魔力", "MP"),
                        VitalKind.SP to btr(isZh, "灵力", "SP"),
                        VitalKind.OVERCHARGE to btr(isZh, "斗气", "OC"),
                    ).forEach { (kind, label) ->
                        FilterChip(
                            selected = selfSubMode == 0 && vitalKind == kind,
                            onClick = {
                                selfSubMode = 0
                                vitalKind = kind
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    FilterChip(
                        selected = selfSubMode == 1,
                        onClick = {
                            selfSubMode = 1
                            condValue = "300"
                        },
                        label = { Text(btr(isZh, "角色等级", "Player Level"), style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            if (categoryIdx == 4) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        btr(isZh, "存活怪数", "Alive Enemies"),
                        btr(isZh, "精英/Boss数", "Elites/Bosses"),
                        btr(isZh, "已击杀数", "Defeated"),
                    ).forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = countSubMode == idx,
                            onClick = {
                                countSubMode = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
            // （自身 -> 灵动架势 / 技能可用 已上移至上方自身子维度行直接平铺展示）
            if (categoryIdx == 6) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        btr(isZh, "当前轮次", "Current Round"),
                        btr(isZh, "剩余轮次", "Rounds Left"),
                        btr(isZh, "总轮次", "Total Rounds"),
                        btr(isZh, "塔楼层数", "Tower Floor"),
                    ).forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = roundSubMode == idx,
                            onClick = {
                                roundSubMode = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
            if (categoryIdx == 7) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        btr(isZh, "怪物名称", "Target Name"),
                        btr(isZh, "是否精英/Boss", "Is Elite/Boss"),
                        btr(isZh, "站位序号(1~10)", "Slot Index (1~10)"),
                    ).forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = targetTraitSubMode == idx,
                            onClick = {
                                targetTraitSubMode = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
            if (categoryIdx == 8) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        btr(isZh, "战局类型", "Battle Type"),
                        btr(isZh, "挑战难度", "Difficulty"),
                    ).forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = battleMetaSubMode == idx,
                            onClick = {
                                battleMetaSubMode = idx
                                condValue = defaultValueForCurrent()
                            },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
            if (categoryIdx == 2 || categoryIdx == 3 || categoryIdx == 4 || categoryIdx == 6 || (categoryIdx == 7 && targetTraitSubMode == 2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(btr(isZh, "比较", "Op"), style = MaterialTheme.typography.labelSmall)
                    val currentOp = when (categoryIdx) {
                        2 -> vitalOp
                        3, 7 -> targetHpOp
                        4 -> enemyCountOp
                        else -> roundOp
                    }
                    listOf(CompareOp.LT, CompareOp.LTE, CompareOp.GT, CompareOp.GTE, CompareOp.EQ).forEach { op ->
                        FilterChip(
                            selected = currentOp == op,
                            onClick = {
                                when (categoryIdx) {
                                    2 -> vitalOp = op
                                    3, 7 -> targetHpOp = op
                                    4 -> enemyCountOp = op
                                    else -> roundOp = op
                                }
                            },
                            label = { Text(op.symbol, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 带官方图标的状态选单或品类快捷选单（统一紧跟在所有层级/运算符下方、输入框上方）
            when {
                categoryIdx == 9 -> Unit
                categoryIdx == 5 && spiritSkillSubMode == 1 -> {
                    if (readySourceTab == 0) {
                        val list = remember(allReadySkills, readySkillCategory, q, language, isZh) {
                            val byCat = if (readySkillCategory == "全部") allReadySkills
                            else allReadySkills.filter { skillCategoryKey(it) == readySkillCategory }
                            if (q.isEmpty()) byCat else byCat.filter { s ->
                                s.nameEn.contains(q, ignoreCase = true) ||
                                    BattleLogTranslator.displayEffectName(s.nameEn, language).contains(q, ignoreCase = true)
                            }.ifEmpty { byCat }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            list.forEach { entry ->
                                val disp = BattleLogTranslator.displayEffectName(entry.nameEn, language)
                                FilterChip(
                                    selected = condValue.equals(entry.nameEn, ignoreCase = true) ||
                                        condValue.equals(disp, ignoreCase = true),
                                    onClick = { condValue = entry.nameEn },
                                    label = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            if (entry.iconUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = fullHvUrl(entry.iconUrl),
                                                    contentDescription = disp,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(RoundedCornerShape(3.dp)),
                                                )
                                            }
                                            Text(disp, style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                )
                            }
                        }
                    } else if (readyItemCategory == "已携带") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            carriedItems.forEach { ci ->
                                val disp = HvDictionary.item(ci.itemName, language)
                                FilterChip(
                                    selected = condValue.equals(ci.itemName, ignoreCase = true) ||
                                        condValue.equals(disp, ignoreCase = true),
                                    onClick = { condValue = ci.itemName },
                                    label = { com.hv.pocket.core.ui.components.HvItemLabel(ci.itemName, "[${ci.slotLabel}] $disp", style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    } else {
                        val list = remember(readyItemCategory, q, language, isZh) {
                            val byCat = if (readyItemCategory == "全部") BattleMacroEngine.ALL_BATTLE_ITEMS
                            else BattleMacroEngine.ALL_BATTLE_ITEMS.filter { it.categoryZh == readyItemCategory }
                            if (q.isEmpty()) byCat else byCat.filter { entry ->
                                entry.nameEn.contains(q, ignoreCase = true) ||
                                    HvDictionary.item(entry.nameEn, language).contains(q, ignoreCase = true)
                            }.ifEmpty { byCat }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            list.forEach { entry ->
                                val disp = HvDictionary.item(entry.nameEn, language)
                                val carried = carriedItems.firstOrNull {
                                    it.itemName.equals(entry.nameEn, ignoreCase = true)
                                }
                                val chipLabel = if (carried != null) "[${carried.slotLabel}] $disp" else disp
                                FilterChip(
                                    selected = condValue.equals(entry.nameEn, ignoreCase = true) ||
                                        condValue.equals(disp, ignoreCase = true),
                                    onClick = { condValue = entry.nameEn },
                                    label = { com.hv.pocket.core.ui.components.HvItemLabel(entry.nameEn, chipLabel, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                }
                categoryIdx == 1 && effectTarget != 1 -> {
                    val filteredDebuffs = if (q.isEmpty()) DEBUFF_PRESETS else DEBUFF_PRESETS.filter {
                        it.label.contains(q, true) || it.enLabel.contains(q, true) || it.iconUrl.contains(q, true)
                    }.ifEmpty { DEBUFF_PRESETS }
                    LocalizedEffectPresetStrip(options = filteredDebuffs, selectedLabel = condValue, isZh = isZh, onPick = { condValue = it })
                }
                categoryIdx == 1 && effectTarget == 1 -> {
                    val filteredBuffs = if (q.isEmpty()) BUFF_PRESETS else BUFF_PRESETS.filter {
                        it.label.contains(q, true) || it.enLabel.contains(q, true) || it.iconUrl.contains(q, true)
                    }.ifEmpty { BUFF_PRESETS }
                    LocalizedEffectPresetStrip(options = filteredBuffs, selectedLabel = condValue, isZh = isZh, onPick = { condValue = it })
                }
                else -> {
                    val quickOptions = when (categoryIdx) {
                        0 -> when {
                            equipHand == 0 && equipAttr == 0 -> listOf(
                                "法杖", "单手武器", "双手武器",
                                "斧", "棍", "西洋剑", "短剑", "胁差", "匕首",
                                "长剑", "太刀", "刺剑", "战锤", "镰刀", "战斧", "长戟",
                            )
                            equipHand == 1 && equipAttr == 0 -> listOf(
                                "盾牌", "单手武器", "空手/无",
                                "小圆盾", "鸢盾", "力场盾",
                                "斧", "棍", "西洋剑", "短剑", "胁差", "匕首",
                            )
                            equipAttr == 1 -> prefixPresets
                            else -> suffixPresets
                        }
                        2 -> if (selfSubMode == 1) listOf("100", "225", "300", "310", "500") else listOf("20", "30", "40", "50", "70")
                        3 -> listOf("20", "30", "40", "50", "70")
                        4 -> listOf("0", "1", "2", "3", "4", "6")
                        5 -> if (spiritSkillSubMode == 1) listOf(
                            "T3", "T2", "T1",
                            "Shield Bash", "Vital Strike", "Merciful Blow",
                            "Great Cleave", "Rending Blow", "Shatter Strike",
                            "Iris Strike", "Backstab", "Frenzied Blows",
                            "Skyward Sword", "Concussive Strike",
                            "FUS RO DAH", "Orbital Friendship Cannon",
                        ) else emptyList()
                        6 -> when (roundSubMode) {
                            1 -> listOf("0", "1", "3", "5")
                            2 -> listOf("25", "50", "95", "100", "1000")
                            3 -> listOf("36", "40", "60", "95")
                            else -> listOf("1", "5", "10", "15", "20")
                        }
                        7 -> when (targetTraitSubMode) {
                            1 -> emptyList()
                            2 -> listOf("1", "3", "4", "5", "6", "7")
                            else -> listOf("Yggdrasil", "Konata", "Ryouko")
                        }
                        else -> if (battleMetaSubMode == 1) {
                            listOf("Normal", "Hard", "Nightmare", "Hell", "Nintendo", "IWBTH", "PFUDOR")
                        } else {
                            BattleType.SELECTABLE.map { it.zhLabel }
                        }
                    }
                    fun optionDisplayLabel(opt: String): String = when {
                        categoryIdx == 0 && equipAttr == 0 -> displayWeaponCategoryLocal(opt, isZh)
                        categoryIdx == 0 && equipAttr == 1 -> displayEquipAffixLocal(opt, true, language, isZh)
                        categoryIdx == 0 && equipAttr == 2 -> displayEquipAffixLocal(opt, false, language, isZh)
                        categoryIdx == 5 && spiritSkillSubMode == 1 -> BattleLogTranslator.displayEffectName(opt, language)
                        categoryIdx == 8 && battleMetaSubMode == 0 -> BattleType.fromQuery(opt)?.label(isZh) ?: opt
                        else -> opt
                    }
                    val displayOptions = if (q.isEmpty()) quickOptions else quickOptions.filter {
                        it.contains(q, ignoreCase = true) || optionDisplayLabel(it).contains(q, ignoreCase = true)
                    }.ifEmpty { quickOptions }
                    if (displayOptions.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            displayOptions.forEach { opt ->
                                FilterChip(
                                    selected = condValue.equals(opt, ignoreCase = true),
                                    onClick = { condValue = opt },
                                    label = { Text(optionDisplayLabel(opt), style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                    }
                }
            }

            if (categoryIdx != 9) Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = condNegated,
                    onClick = { condNegated = !condNegated },
                    label = {
                        Text(
                            if (categoryIdx == 5 && spiritSkillSubMode == 0) {
                                if (condNegated) {
                                    btr(isZh, "未开启灵动架势", "Spirit Stance Off")
                                } else {
                                    btr(isZh, "已开启灵动架势", "Spirit Stance On")
                                }
                            } else {
                                if (condNegated) {
                                    btr(isZh, "否（取反）", "No (Negated)")
                                } else {
                                    btr(isZh, "是", "Yes")
                                }
                            },
                        )
                    },
                )
                if (!(categoryIdx == 5 && spiritSkillSubMode == 0) && !(categoryIdx == 7 && targetTraitSubMode == 1)) {
                    OutlinedTextField(
                        value = condValue,
                        onValueChange = { condValue = it },
                        placeholder = { Text(btr(isZh, "点选上方预设或输入自定义字符", "Pick a preset above or type a custom value")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 状态效果 → 剩余回合：置于状态备选与状态名输入框下方，先选状态再填回合数
            if (categoryIdx == 1 && effectTarget != 2 && effectMode == 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(btr(isZh, "剩余回合", "Turns Left"), style = MaterialTheme.typography.labelSmall)
                    listOf(CompareOp.LTE, CompareOp.EQ, CompareOp.LT, CompareOp.GTE).forEach { op ->
                        FilterChip(
                            selected = durationOp == op,
                            onClick = { durationOp = op },
                            label = { Text(op.symbol, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    OutlinedTextField(
                        value = durationTurns,
                        onValueChange = { durationTurns = it.filter { ch -> ch.isDigit() } },
                        singleLine = true,
                        modifier = Modifier.width(68.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

// ── 全屏积木箱：动作积木（4 大分类 + 实时搜索框） ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActionToolboxSheet(
    existingAction: RuleAction?,
    carriedItems: List<CarriedBattleItem>,
    skillCatalog: List<RuleSkillCatalogEntry>,
    language: String,
    onDismiss: () -> Unit,
    onConfirmAction: (RuleAction) -> Unit,
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val isZh = language.startsWith("zh")
    var searchQuery by remember { mutableStateOf("") }
    var actionTypeIdx by remember(existingAction) {
        mutableIntStateOf(
            when (existingAction) {
                is RuleAction.CastSequence, is RuleAction.UseItem -> 0
                is RuleAction.CastSkill -> 1
                is RuleAction.BasicAction -> 2
                is RuleAction.GuiAlert, is RuleAction.GuiToast -> 3
                is RuleAction.PauseHoldAttack -> 4
                is RuleAction.PlaySound -> 5
                is RuleAction.Vibrate -> 6
                is RuleAction.UseItemsBatch -> 7
                is RuleAction.StopAllLoops -> 8
                null -> 0
            }
        )
    }
    var batchSkipIfActive by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.UseItemsBatch)?.skipIfBuffActive ?: true)
    }

    // 提示音 / 振动 的参数
    var soundTypeIdx by remember(existingAction) {
        mutableIntStateOf(RuleAlertSound.fromName((existingAction as? RuleAction.PlaySound)?.sound).ordinal)
    }
    var soundVolume by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.PlaySound)?.volumePercent ?: 80)
    }
    var vibrateDuration by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.Vibrate)?.durationMs ?: 300)
    }
    var vibrateAmplitude by remember(existingAction) {
        mutableIntStateOf((existingAction as? RuleAction.Vibrate)?.amplitude ?: 180)
    }
    var actionParam by remember(existingAction) {
        mutableStateOf(
            when (existingAction) {
                is RuleAction.CastSequence -> existingAction.skillQueries.joinToString(", ")
                is RuleAction.CastSkill -> existingAction.skillQuery
                is RuleAction.UseItem -> existingAction.itemQuery
                is RuleAction.UseItemsBatch -> existingAction.itemQueries.joinToString(", ")
                is RuleAction.BasicAction -> existingAction.mode
                is RuleAction.GuiAlert -> existingAction.message
                is RuleAction.GuiToast -> existingAction.message
                is RuleAction.PauseHoldAttack -> existingAction.message
                is RuleAction.StopAllLoops -> existingAction.message
                is RuleAction.PlaySound -> RuleAlertSound.fromName(existingAction.sound).displayLabel(isZh)
                is RuleAction.Vibrate -> "${existingAction.durationMs}ms"
                null -> ""
            }
        )
    }
    val initialFilter = when (existingAction) {
        is RuleAction.CastSkill -> existingAction.targetFilter
        is RuleAction.CastSequence -> existingAction.targetFilter
        is RuleAction.UseItemsBatch -> existingAction.targetFilter
        is RuleAction.BasicAction -> existingAction.targetFilter
        else -> null
    }
    // 0=默认(当前点击怪), 1=缺少指定状态, 2=拥有指定状态, 3=血量最低, 4=血量最高, 5=精英怪
    var targetFilterMode by remember(existingAction) {
        mutableIntStateOf(
            when (initialFilter) {
                null -> 0
                is RuleTargetFilter.ByEffect -> if (initialFilter.negated) 1 else 2
                RuleTargetFilter.LowestHp -> 3
                RuleTargetFilter.HighestHp -> 4
                RuleTargetFilter.Elite -> 5
                is RuleTargetFilter.ByPosition -> 6
                is RuleTargetFilter.PriorityChain -> 7
            }
        )
    }
    var targetPosIndex by remember(existingAction) {
        mutableStateOf(((initialFilter as? RuleTargetFilter.ByPosition)?.index ?: 2).toString())
    }
    var targetPosReverse by remember(existingAction) {
        mutableStateOf((initialFilter as? RuleTargetFilter.ByPosition)?.reverse ?: false)
    }
    var targetFilterEffect by remember(existingAction) {
        mutableStateOf((initialFilter as? RuleTargetFilter.ByEffect)?.effectName ?: "陷危")
    }
    var selectedItemSlotKey by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.UseItem)?.slotKey)
    }
    var alertTitle by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.GuiAlert)?.title ?: btr(isZh, "战斗提醒", "Battle Alert"))
    }
    var alertSeverity by remember(existingAction) {
        mutableStateOf((existingAction as? RuleAction.GuiAlert)?.severity ?: GuiAlertSeverity.WARNING)
    }
    var seqSourceTab by remember(existingAction) {
        mutableIntStateOf(if (existingAction is RuleAction.UseItem || existingAction is RuleAction.UseItemsBatch) 1 else 0) // 0 = 技能, 1 = 物品
    }
    var skillCategoryFilter by remember { mutableStateOf("全部") }

    fun submitAction() {
        val resolvedFilter: RuleTargetFilter? = when (targetFilterMode) {
            1 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = true) }
            2 -> targetFilterEffect.trim().takeIf { it.isNotEmpty() }?.let { RuleTargetFilter.ByEffect(it, negated = false) }
            3 -> RuleTargetFilter.LowestHp
            4 -> RuleTargetFilter.HighestHp
            5 -> RuleTargetFilter.Elite
            6 -> RuleTargetFilter.ByPosition(
                index = (targetPosIndex.toIntOrNull() ?: 2).coerceAtLeast(1),
                reverse = targetPosReverse,
            )
            7 -> initialFilter
            else -> null
        }
        val built = when (actionTypeIdx) {
            0 -> {
                val list = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                if (list.isEmpty()) return
                if (list.size == 1 && !selectedItemSlotKey.isNullOrBlank()) {
                    RuleAction.UseItem(list.first(), selectedItemSlotKey)
                } else if (list.size == 1 && seqSourceTab == 0) {
                    RuleAction.CastSkill(list.first(), targetFilter = resolvedFilter)
                } else {
                    RuleAction.CastSequence(list, targetFilter = resolvedFilter)
                }
            }
            1 -> {
                val q = actionParam.trim()
                if (q.isEmpty()) return
                RuleAction.CastSkill(q, targetFilter = resolvedFilter)
            }
            2 -> {
                val m = actionParam.trim().ifBlank { "attack" }
                RuleAction.BasicAction(
                    mode = m,
                    targetFilter = if (m.equals("attack", ignoreCase = true)) resolvedFilter else null,
                )
            }
            3 -> RuleAction.GuiAlert(
                title = alertTitle.ifBlank { btr(isZh, "战斗提醒", "Battle Alert") },
                message = actionParam.ifBlank { btr(isZh, "触发提醒条件", "Alert condition triggered") },
                severity = alertSeverity,
            )
            5 -> RuleAction.PlaySound(
                sound = RuleAlertSound.entries[soundTypeIdx.coerceIn(0, RuleAlertSound.entries.lastIndex)].name,
                volumePercent = soundVolume.coerceIn(0, 100),
            )
            6 -> RuleAction.Vibrate(
                durationMs = vibrateDuration.coerceIn(20, 5000),
                amplitude = vibrateAmplitude.coerceIn(1, 255),
            )
            7 -> {
                val list = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                if (list.isEmpty()) return
                RuleAction.UseItemsBatch(
                    itemQueries = list,
                    skipIfBuffActive = batchSkipIfActive,
                    targetFilter = resolvedFilter,
                )
            }
            8 -> RuleAction.StopAllLoops(actionParam.trim())
            else -> RuleAction.PauseHoldAttack(actionParam.trim())
        }
        onConfirmAction(built)
    }

    val aq = searchQuery.trim()
    val allSelectableSkills = remember(skillCatalog) {
        val tierMacros = listOf(
            RuleSkillCatalogEntry(-3, "T3", ""),
            RuleSkillCatalogEntry(-2, "T2", ""),
            RuleSkillCatalogEntry(-1, "T1", ""),
        )
        val existingNames = skillCatalog.map { it.nameEn.lowercase() }.toSet()
        tierMacros.filterNot { it.nameEn.lowercase() in existingNames } + skillCatalog
    }
    val filteredSkills = remember(allSelectableSkills, aq, language, isZh) {
        if (aq.isEmpty()) allSelectableSkills
        else allSelectableSkills.filter { s ->
            s.nameEn.contains(aq, ignoreCase = true) ||
                BattleLogTranslator.displayEffectName(s.nameEn, language).contains(aq, ignoreCase = true) ||
                skillCategoryKey(s).contains(aq, ignoreCase = true) ||
                displaySkillCategoryLocal(skillCategoryKey(s), isZh).contains(aq, ignoreCase = true)
        }
    }
    val actionQuickMatches = remember(aq, isZh) {
        if (aq.isEmpty()) emptyList()
        else listOf(
            Triple(0, btr(isZh, "技能与物品（顺序执行）", "Skills & Items (Sequential)"), "技能 物品 顺序 施法 释放 法术 魔法 skill item cast sequence spell"),
            Triple(7, btr(isZh, "技能与物品（同时使用）", "Skills & Items (Simultaneous)"), "技能 物品 道具 饮剂 药水 魔药 卷轴 同时 批量 skill item potion draught infusion scroll batch simultaneous"),
            Triple(2, btr(isZh, "基础动作（普攻/灵动/防御/专注）", "Basic Action (Attack/Spirit/Defend/Focus)"), "普攻 攻击 灵动 防御 专注 attack spirit defend focus basic"),
            Triple(3, btr(isZh, "弹窗提醒", "Popup Alert"), "弹窗 警告 提醒 alert popup warning"),
            Triple(8, btr(isZh, "停止所有循环", "Stop All Loops"), "停止 循环 stop loop"),
            Triple(4, btr(isZh, "暂停长按连击", "Pause Hold-Attack"), "暂停 长按 连击 pause hold"),
            Triple(5, btr(isZh, "提示音", "Play Sound"), "声音 提示音 音效 sound audio beep"),
            Triple(6, btr(isZh, "振动", "Vibrate"), "振动 震动 vibrate haptic"),
        ).filter { (_, label, kw) ->
            label.contains(aq, ignoreCase = true) || kw.contains(aq, ignoreCase = true)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .zIndex(30f),
        color = MaterialTheme.colorScheme.background,
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (existingAction != null) {
                                btr(isZh, "编辑动作积木", "Edit Action")
                            } else {
                                btr(isZh, "添加动作积木", "Add Action")
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        TextButton(onClick = { submitAction() }) {
                            Text(
                                if (existingAction != null) btr(isZh, "保存", "Save") else btr(isZh, "添加", "Add"),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { submitAction() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (existingAction != null) {
                                btr(isZh, "保存修改", "Save Changes")
                            } else {
                                btr(isZh, "拼接动作积木", "Add Action Block")
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 实时搜索栏
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        btr(
                            isZh,
                            "搜索技能、物品或控制动作（如：烈风、魔药、饮剂、停止、振动）",
                            "Search skills, items, or controls (e.g. Downburst, Infusion, Draught, Stop)",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                singleLine = true,
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            val matchedItems = remember(aq, language, isZh) {
                if (aq.isEmpty()) emptyList()
                else BattleMacroEngine.ALL_BATTLE_ITEMS.filter { entry ->
                    entry.nameEn.contains(aq, ignoreCase = true) ||
                        HvDictionary.item(entry.nameEn, language).contains(aq, ignoreCase = true) ||
                        entry.categoryZh.contains(aq, ignoreCase = true) ||
                        displayItemCategoryLocal(entry.categoryZh, isZh).contains(aq, ignoreCase = true)
                }
            }
            if (matchedItems.isNotEmpty()) {
                Text(
                    text = btr(isZh, "匹配物品（点击直接添加）：", "Matching Items (tap to add):"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    matchedItems.take(12).forEach { entry ->
                        val disp = HvDictionary.item(entry.nameEn, language)
                        val carried = carriedItems.firstOrNull {
                            it.itemName.equals(entry.nameEn, ignoreCase = true)
                        }
                        val chipLabel = if (carried != null) "[${carried.slotLabel}] $disp" else disp
                        FilterChip(
                            selected = actionParam.contains(entry.nameEn, ignoreCase = true),
                            onClick = {
                                if (actionTypeIdx != 0 && actionTypeIdx != 7) {
                                    actionTypeIdx = 0
                                }
                                seqSourceTab = 1
                                val cur = actionParam.trim()
                                if (cur.isEmpty()) {
                                    actionParam = entry.nameEn
                                    selectedItemSlotKey = if (actionTypeIdx == 0) carried?.slotKey else null
                                } else {
                                    actionParam = "$cur, ${entry.nameEn}"
                                    selectedItemSlotKey = null
                                }
                            },
                            label = { com.hv.pocket.core.ui.components.HvItemLabel(entry.nameEn, chipLabel, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            if (aq.isNotEmpty() && filteredSkills.isNotEmpty() && !(actionTypeIdx == 0 && seqSourceTab == 0) && actionTypeIdx != 1) {
                Text(
                    text = btr(isZh, "匹配技能（点击直接添加）：", "Matching Skills (tap to add):"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    filteredSkills.take(12).forEach { entry ->
                        val disp = BattleLogTranslator.displayEffectName(entry.nameEn, language)
                        FilterChip(
                            selected = actionParam.contains(entry.nameEn, ignoreCase = true),
                            onClick = {
                                actionTypeIdx = 0
                                seqSourceTab = 0
                                val cur = actionParam.trim()
                                actionParam = if (cur.isEmpty()) entry.nameEn else "$cur, ${entry.nameEn}"
                                selectedItemSlotKey = null
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (entry.iconUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = fullHvUrl(entry.iconUrl),
                                            contentDescription = disp,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                        )
                                    }
                                    Text(disp, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                        )
                    }
                }
            }

            if (actionQuickMatches.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    actionQuickMatches.forEach { (idx, label, _) ->
                        FilterChip(
                            selected = actionTypeIdx == idx,
                            onClick = { actionTypeIdx = idx },
                            label = { Text("→ $label", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 合并后的 3 大顶层分类：技能与物品（顺序/同时）、基础动作、提醒与控制
            val actionGroup = when (actionTypeIdx) {
                0, 1, 7 -> 0
                2 -> 1
                else -> 2
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    btr(isZh, "技能与物品", "Skills & Items"),
                    btr(isZh, "基础动作", "Basic Actions"),
                    btr(isZh, "提醒与控制", "Alerts & Control"),
                ).forEachIndexed { gIdx, gLabel ->
                    FilterChip(
                        selected = actionGroup == gIdx,
                        onClick = {
                            if (gIdx == 0 && actionGroup == 0) return@FilterChip
                            actionTypeIdx = when (gIdx) {
                                0 -> 0
                                1 -> 2
                                else -> if (actionTypeIdx in listOf(3, 4, 5, 6, 8)) actionTypeIdx else 3
                            }
                            selectedItemSlotKey = null
                            actionParam = when (actionTypeIdx) {
                                0, 7 -> ""
                                2 -> "attack"
                                3 -> btr(isZh, "血量过低，请及时回复！", "HP is critically low, heal now!")
                                8 -> btr(isZh, "已停止所有循环", "Stopped all loops")
                                else -> btr(isZh, "效果即将到期，已暂停长按连击", "Effect expiring soon, paused hold-attack")
                            }
                        },
                        label = { Text(gLabel, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            if (actionGroup == 2) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        3 to btr(isZh, "弹窗提醒", "Popup Alert"),
                        8 to btr(isZh, "停止所有循环", "Stop All Loops"),
                        4 to btr(isZh, "暂停长按", "Pause Hold"),
                        5 to btr(isZh, "提示音", "Play Sound"),
                        6 to btr(isZh, "振动", "Vibrate"),
                    ).forEach { (idx, label) ->
                        FilterChip(
                            selected = actionTypeIdx == idx,
                            onClick = {
                                actionTypeIdx = idx
                                actionParam = when (idx) {
                                    3 -> btr(isZh, "血量过低，请及时回复！", "HP is critically low, heal now!")
                                    8 -> btr(isZh, "已停止所有循环", "Stopped all loops")
                                    else -> btr(isZh, "效果即将到期，已暂停长按连击", "Effect expiring soon, paused hold-attack")
                                }
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // 技能与物品：统一执行方式（顺序 / 同时）+ 技能/物品来源切换（两者内容完全一致）
            if (actionGroup == 0) {
                val isSimultaneous = actionTypeIdx == 7
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !isSimultaneous,
                        onClick = { actionTypeIdx = 0 },
                        label = { Text(btr(isZh, "顺序执行", "Sequential"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = isSimultaneous,
                        onClick = {
                            actionTypeIdx = 7
                            selectedItemSlotKey = null
                        },
                        label = { Text(btr(isZh, "同时使用", "Simultaneous"), style = MaterialTheme.typography.labelSmall) },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = seqSourceTab == 0,
                        onClick = { seqSourceTab = 0 },
                        label = { Text(btr(isZh, "追加技能", "Add Skill"), style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = seqSourceTab == 1,
                        onClick = { seqSourceTab = 1 },
                        label = { Text(btr(isZh, "追加物品", "Add Item"), style = MaterialTheme.typography.labelSmall) },
                    )
                }
                if (isSimultaneous) {
                    FilterChip(
                        selected = batchSkipIfActive,
                        onClick = { batchSkipIfActive = !batchSkipIfActive },
                        label = {
                            Text(
                                if (batchSkipIfActive) {
                                    btr(isZh, "✓ 已有 Buff ≥ 3T 时跳过（< 3T 可续）", "✓ Skip if buff ≥ 3T (refresh < 3T)")
                                } else {
                                    btr(isZh, "不跳过已有 Buff（强制使用）", "Do not skip active buffs (force use)")
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }

            // 统一样式：追加技能（顺序执行 & 同时使用共用分类与图标芯片网格）
            if (((actionTypeIdx == 0 || actionTypeIdx == 7) && seqSourceTab == 0) || actionTypeIdx == 1) {
                val isSimultaneous = actionTypeIdx == 7
                val hasOtherSkill = remember(allSelectableSkills) {
                    allSelectableSkills.any { skillCategoryKey(it) == "其他" }
                }
                val skillCategories = remember(hasOtherSkill) {
                    buildList {
                        add("全部")
                        add("元素法术")
                        add("武器战技")
                        add("减益")
                        add("治疗/增益")
                        add("特殊")
                        if (hasOtherSkill) add("其他")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    skillCategories.forEach { cat ->
                        FilterChip(
                            selected = skillCategoryFilter == cat,
                            onClick = { skillCategoryFilter = cat },
                            label = { Text(displaySkillCategoryLocal(cat, isZh), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                val displayedSkills = remember(filteredSkills, skillCategoryFilter) {
                    if (skillCategoryFilter == "全部") filteredSkills
                    else filteredSkills.filter { skillCategoryKey(it) == skillCategoryFilter }
                }
                val currentTokens = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    displayedSkills.forEach { entry ->
                        val disp = BattleLogTranslator.displayEffectName(entry.nameEn, language)
                        val isPicked = currentTokens.any {
                            it.equals(entry.nameEn, ignoreCase = true) || it.equals(disp, ignoreCase = true)
                        }
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                if (isSimultaneous) {
                                    val next = currentTokens.toMutableList()
                                    if (isPicked) {
                                        next.removeAll { it.equals(entry.nameEn, ignoreCase = true) || it.equals(disp, ignoreCase = true) }
                                    } else {
                                        next += entry.nameEn
                                    }
                                    actionParam = next.joinToString(", ")
                                    selectedItemSlotKey = null
                                } else if (actionTypeIdx == 0) {
                                    val cur = actionParam.trim()
                                    actionParam = if (cur.isEmpty()) entry.nameEn else "$cur, ${entry.nameEn}"
                                    selectedItemSlotKey = null
                                } else {
                                    actionParam = entry.nameEn
                                }
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (entry.iconUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = fullHvUrl(entry.iconUrl),
                                            contentDescription = disp,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                        )
                                    }
                                    Text(disp, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                        )
                    }
                }
            }

            // 统一样式：追加物品（顺序执行 & 同时使用共用分类与已携带槽位选单）
            if ((actionTypeIdx == 0 || actionTypeIdx == 7) && seqSourceTab == 1) {
                val isSimultaneous = actionTypeIdx == 7
                val currentTokens = actionParam.split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }
                fun onPickItem(itemNameEn: String, dispName: String, slotKey: String?) {
                    if (isSimultaneous) {
                        val next = currentTokens.toMutableList()
                        val exists = next.any { it.equals(itemNameEn, ignoreCase = true) || it.equals(dispName, ignoreCase = true) }
                        if (exists) {
                            next.removeAll { it.equals(itemNameEn, ignoreCase = true) || it.equals(dispName, ignoreCase = true) }
                        } else {
                            next += itemNameEn
                        }
                        actionParam = next.joinToString(", ")
                        selectedItemSlotKey = null
                    } else {
                        val cur = actionParam.trim()
                        if (cur.isEmpty()) {
                            actionParam = itemNameEn
                            selectedItemSlotKey = slotKey
                        } else {
                            actionParam = "$cur, $itemNameEn"
                            selectedItemSlotKey = null
                        }
                    }
                }
                var itemCategoryFilter by remember(carriedItems.isNotEmpty()) {
                    mutableStateOf(if (carriedItems.isNotEmpty()) "已携带" else "全部")
                }
                val categories = remember(carriedItems.isNotEmpty()) {
                    if (carriedItems.isNotEmpty()) listOf("已携带", "全部", "宝石", "回复品", "魔药", "卷轴")
                    else listOf("全部", "宝石", "回复品", "魔药", "卷轴")
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = itemCategoryFilter == cat,
                            onClick = { itemCategoryFilter = cat },
                            label = { Text(displayItemCategoryLocal(cat, isZh), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (itemCategoryFilter == "已携带") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        carriedItems.forEach { ci ->
                            val disp = HvDictionary.item(ci.itemName, language)
                            val isSelected = if (isSimultaneous) {
                                currentTokens.any { it.equals(ci.itemName, ignoreCase = true) || it.equals(disp, ignoreCase = true) }
                            } else {
                                selectedItemSlotKey.equals(ci.slotKey, ignoreCase = true) ||
                                    currentTokens.any { it.equals(ci.itemName, ignoreCase = true) || it.equals(disp, ignoreCase = true) }
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onPickItem(ci.itemName, disp, ci.slotKey) },
                                label = { com.hv.pocket.core.ui.components.HvItemLabel(ci.itemName, "[${ci.slotLabel}] $disp", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                } else {
                    val filtered = remember(itemCategoryFilter, aq, language, isZh) {
                        val base = if (itemCategoryFilter == "全部") BattleMacroEngine.ALL_BATTLE_ITEMS
                        else BattleMacroEngine.ALL_BATTLE_ITEMS.filter { it.categoryZh == itemCategoryFilter }
                        if (aq.isEmpty()) base else base.filter { entry ->
                            entry.nameEn.contains(aq, ignoreCase = true) ||
                                HvDictionary.item(entry.nameEn, language).contains(aq, ignoreCase = true) ||
                                entry.categoryZh.contains(aq, ignoreCase = true) ||
                                displayItemCategoryLocal(entry.categoryZh, isZh).contains(aq, ignoreCase = true)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        filtered.forEach { entry ->
                            val disp = HvDictionary.item(entry.nameEn, language)
                            val carried = carriedItems.firstOrNull {
                                it.itemName.equals(entry.nameEn, ignoreCase = true)
                            }
                            val chipLabel = if (carried != null) "[${carried.slotLabel}] $disp" else disp
                            val isSelected = currentTokens.any {
                                it.equals(entry.nameEn, ignoreCase = true) || it.equals(disp, ignoreCase = true)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onPickItem(entry.nameEn, disp, carried?.slotKey) },
                                label = { com.hv.pocket.core.ui.components.HvItemLabel(entry.nameEn, chipLabel, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
                if (!isSimultaneous && !selectedItemSlotKey.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val slotFmt = EquippedBattleItemsCache.formatSlotLabel(selectedItemSlotKey!!)
                        Text(
                            text = btr(isZh, "已绑定槽位：[$slotFmt]", "Bound Slot: [$slotFmt]"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = { selectedItemSlotKey = null },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        ) {
                            Text(btr(isZh, "改为仅按物品名匹配", "Match by Name Only"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (actionTypeIdx == 5) {
                // 提示音：选音色 + 音量
                Text(
                    btr(isZh, "提示音：", "Alert Sound:"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RuleAlertSound.entries.forEach { s ->
                        FilterChip(
                            selected = soundTypeIdx == s.ordinal,
                            onClick = { soundTypeIdx = s.ordinal },
                            label = { Text(s.displayLabel(isZh)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = soundVolume.toString(),
                    onValueChange = { raw ->
                        soundVolume = raw.filter { it.isDigit() }.take(3).toIntOrNull()?.coerceIn(0, 100) ?: 0
                    },
                    label = { Text(btr(isZh, "音量（0-100）", "Volume (0-100)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (actionTypeIdx == 6) {
                // 振动：时长 + 强度
                OutlinedTextField(
                    value = vibrateDuration.toString(),
                    onValueChange = { raw ->
                        vibrateDuration = raw.filter { it.isDigit() }.take(4).toIntOrNull()
                            ?.coerceIn(20, 5000) ?: 100
                    },
                    label = { Text(btr(isZh, "振动时长（毫秒，20-5000）", "Duration (ms, 20-5000)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vibrateAmplitude.toString(),
                    onValueChange = { raw ->
                        vibrateAmplitude = raw.filter { it.isDigit() }.take(3).toIntOrNull()
                            ?.coerceIn(1, 255) ?: 100
                    },
                    label = { Text(btr(isZh, "振动强度（1-255）", "Amplitude (1-255)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (actionTypeIdx == 2) {
                val lowerMode = actionParam.lowercase()
                val isSpiritMode = lowerMode == "spirit" || lowerMode == "spirit_on" || lowerMode == "spirit_off"
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = lowerMode == "attack" || lowerMode.isBlank(),
                        onClick = { actionParam = "attack" },
                        label = { Text(btr(isZh, "普通攻击", "Attack")) },
                    )
                    FilterChip(
                        selected = isSpiritMode,
                        onClick = { if (!isSpiritMode) actionParam = "spirit_on" },
                        label = { Text(btr(isZh, "灵动架势", "Spirit Stance")) },
                    )
                    FilterChip(
                        selected = lowerMode == "defend",
                        onClick = { actionParam = "defend" },
                        label = { Text(btr(isZh, "防御", "Defend")) },
                    )
                    FilterChip(
                        selected = lowerMode == "focus",
                        onClick = { actionParam = "focus" },
                        label = { Text(btr(isZh, "专注", "Focus")) },
                    )
                }
                if (isSpiritMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(btr(isZh, "操作", "Mode"), style = MaterialTheme.typography.labelSmall)
                        listOf(
                            "spirit_on" to btr(isZh, "开启", "Enable"),
                            "spirit_off" to btr(isZh, "关闭", "Disable"),
                            "spirit" to btr(isZh, "切换", "Toggle"),
                        ).forEach { (m, lbl) ->
                            FilterChip(
                                selected = lowerMode == m,
                                onClick = { actionParam = m },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Text(
                        text = when (lowerMode) {
                            "spirit_on" -> btr(isZh, "仅在未开启时开启灵动架势（已开启则自动跳过）", "Enables Spirit Stance only when off (skips if already on)")
                            "spirit_off" -> btr(isZh, "仅在已开启时关闭灵动架势（未开启则自动跳过）", "Disables Spirit Stance only when on (skips if already off)")
                            else -> btr(isZh, "无论当前状态直接切换一次灵动架势", "Toggles Spirit Stance regardless of current state")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (actionTypeIdx == 3) {
                OutlinedTextField(
                    value = alertTitle,
                    onValueChange = { alertTitle = it },
                    label = { Text(btr(isZh, "弹窗标题", "Alert Title")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        GuiAlertSeverity.INFO to btr(isZh, "普通", "Info"),
                        GuiAlertSeverity.WARNING to btr(isZh, "警告", "Warning"),
                        GuiAlertSeverity.CRITICAL to btr(isZh, "严重", "Critical"),
                    ).forEach { (sev, label) ->
                        FilterChip(
                            selected = alertSeverity == sev,
                            onClick = { alertSeverity = sev },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (actionTypeIdx == 0 || actionTypeIdx == 1 || actionTypeIdx == 7 || (actionTypeIdx == 2 && (actionParam.isBlank() || actionParam.equals("attack", ignoreCase = true)))) {
                Text(
                    text = btr(
                        isZh,
                        "目标怪物（可选，不选则作用于当前点击/长按的怪物）：",
                        "Target Enemy (optional; defaults to tapped/held enemy):",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        0 to btr(isZh, "当前怪", "Current"),
                        1 to btr(isZh, "无指定状态", "Lacks Effect"),
                        2 to btr(isZh, "有指定状态", "Has Effect"),
                        3 to btr(isZh, "血量最低", "Lowest HP"),
                        4 to btr(isZh, "血量最高", "Highest HP"),
                        5 to btr(isZh, "精英怪", "Elite"),
                        6 to btr(isZh, "怪物位置", "By Slot"),
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = targetFilterMode == mode,
                            onClick = { targetFilterMode = mode },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (targetFilterMode == 1 || targetFilterMode == 2) {
                    LocalizedEffectPresetStrip(
                        options = DEBUFF_PRESETS,
                        selectedLabel = targetFilterEffect,
                        isZh = isZh,
                        onPick = { targetFilterEffect = it },
                    )
                    OutlinedTextField(
                        value = targetFilterEffect,
                        onValueChange = { targetFilterEffect = it },
                        label = {
                            Text(
                                if (targetFilterMode == 1) {
                                    btr(isZh, "选择缺少该状态的怪物", "Target enemy lacking this effect")
                                } else {
                                    btr(isZh, "选择拥有该状态的怪物", "Target enemy with this effect")
                                },
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (targetFilterMode == 6) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !targetPosReverse,
                            onClick = { targetPosReverse = false },
                            label = { Text(btr(isZh, "正序", "From Top"), style = MaterialTheme.typography.labelSmall) },
                        )
                        FilterChip(
                            selected = targetPosReverse,
                            onClick = { targetPosReverse = true },
                            label = { Text(btr(isZh, "倒序", "From Bottom"), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                    OutlinedTextField(
                        value = targetPosIndex,
                        onValueChange = { raw -> targetPosIndex = raw.filter { it.isDigit() }.take(2) },
                        label = {
                            Text(
                                if (targetPosReverse) {
                                    btr(isZh, "倒数第几只怪（不足自动顺延到第1只）", "N-th from bottom (falls back to 1st)")
                                } else {
                                    btr(isZh, "正数第几只怪（不足自动顺延到最后1只）", "N-th from top (falls back to last)")
                                },
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // （同时使用物品已合并至上方统一物品分类选单）

            if (actionTypeIdx != 2 && actionTypeIdx != 5 && actionTypeIdx != 6) {
                OutlinedTextField(
                    value = actionParam,
                    onValueChange = { newVal ->
                        actionParam = newVal
                        if (actionTypeIdx == 0) {
                            val curSlot = selectedItemSlotKey
                            if (curSlot != null) {
                                val bound = carriedItems.firstOrNull { it.slotKey == curSlot }
                                val boundDisp = bound?.let { HvDictionary.item(it.itemName, language) }
                                if (bound != null && !newVal.equals(boundDisp, ignoreCase = true) && !newVal.equals(bound.itemName, ignoreCase = true)) {
                                    selectedItemSlotKey = null
                                }
                            }
                        }
                    },
                    label = {
                        Text(
                            when (actionTypeIdx) {
                                0 -> btr(isZh, "使用顺序（可单选物品或混排技能与物品，逗号分隔）", "Order (single item or mixed skills/items, comma-separated)")
                                1 -> btr(isZh, "技能名（点选上方图标或输入自定义字符）", "Skill Name (pick above or type custom)")
                                3 -> btr(isZh, "弹窗提醒内容", "Alert Message")
                                7 -> btr(isZh, "同时使用列表（可混排技能与物品，逗号分隔，依次全部执行）", "Use Together (skills & items, comma-separated, runs all)")
                                8 -> btr(isZh, "停止循环提示文案（可选）", "Stop-Loop Toast Message (optional)")
                                else -> btr(isZh, "暂停提示文案（可选）", "Pause Toast Message (optional)")
                            }
                        )
                    },
                    singleLine = actionTypeIdx != 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

private fun negateCondition(c: RuleCondition): RuleCondition = when (c) {
    is RuleCondition.WeaponCategoryIs -> c.copy(negated = !c.negated)
    is RuleCondition.WeaponPrefixIs -> c.copy(negated = !c.negated)
    is RuleCondition.WeaponSuffixIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandCategoryIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandPrefixIs -> c.copy(negated = !c.negated)
    is RuleCondition.OffHandSuffixIs -> c.copy(negated = !c.negated)
    is RuleCondition.TargetHasEffect -> c.copy(negated = !c.negated)
    is RuleCondition.TargetHpCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetIsElite -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerHasEffect -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerVitalCompare -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerSparkTriggered -> c.copy(negated = !c.negated)
    is RuleCondition.EnemyCountCompare -> c.copy(negated = !c.negated)
    is RuleCondition.SkillReady -> c.copy(negated = !c.negated)
    is RuleCondition.AllEnemiesHaveEffect -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerEffectDurationCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetEffectDurationCompare -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerSpiritActive -> c.copy(negated = !c.negated)
    is RuleCondition.RoundCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetNameMatches -> c.copy(negated = !c.negated)
    is RuleCondition.BattleTypeIs -> c.copy(negated = !c.negated)
    is RuleCondition.EliteCountCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TowerFloorCompare -> c.copy(negated = !c.negated)
    is RuleCondition.PlayerLevelCompare -> c.copy(negated = !c.negated)
    is RuleCondition.DefeatedCountCompare -> c.copy(negated = !c.negated)
    is RuleCondition.TargetSlotCompare -> c.copy(negated = !c.negated)
    is RuleCondition.RoundLeftCompare -> c.copy(negated = !c.negated)
    is RuleCondition.RoundTotalCompare -> c.copy(negated = !c.negated)
    is RuleCondition.DifficultyIs -> c.copy(negated = !c.negated)
    is RuleCondition.Disabled -> c
}
