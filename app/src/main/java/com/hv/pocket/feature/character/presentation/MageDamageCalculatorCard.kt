package com.hv.pocket.feature.character.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.feature.character.data.CharacterEquipmentPage
import com.hv.pocket.feature.character.data.CharacterOverviewPage
import com.hv.pocket.feature.character.domain.MageDamageCalculator
import com.hv.pocket.feature.character.domain.MageDamageCalculator.CalcInput
import com.hv.pocket.feature.character.domain.MageDamageCalculator.DdTier
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MonsterClass
import java.text.NumberFormat
import java.util.Locale

/**
 * 装备页内嵌「法师伤害计算 & 法师面板数据」卡片（参考 HVU 社区计算器布局，横屏双栏 / 竖屏上下分组）。
 */
@Composable
internal fun MageDamageCalculatorCard(
    equipPage: CharacterEquipmentPage,
    overviewPage: CharacterOverviewPage?,
    isZh: Boolean,
    modifier: Modifier = Modifier,
) {
    val isLandscape = LocalIsLandscape.current
    val snapshot = remember(equipPage, overviewPage) {
        MageDamageCalculator.extractSnapshot(equipPage, overviewPage)
    }
    val defaultMonsterLv = remember(overviewPage?.levelNumber) {
        (overviewPage?.levelNumber ?: 450).coerceIn(1, 500)
    }

    var monsterClass by remember { mutableStateOf(MonsterClass.ARTHROPOD) }
    var monsterLvText by remember(defaultMonsterLv) { mutableStateOf(defaultMonsterLv.toString()) }
    var element by remember { mutableStateOf(MageElement.AUTO) }
    var ddTier by remember { mutableStateOf(DdTier.DD5) }
    var towerFloorText by remember { mutableStateOf("0") }
    var imperiled by remember { mutableStateOf(true) }
    var isCrit by remember { mutableStateOf(false) }

    val input = CalcInput(
        monsterClass = monsterClass,
        monsterLevel = monsterLvText.toIntOrNull()?.coerceIn(1, 9999) ?: defaultMonsterLv,
        element = element,
        ddTier = ddTier,
        towerFloor = towerFloorText.toIntOrNull()?.coerceIn(0, 999) ?: 0,
        imperiled = imperiled,
        isCrit = isCrit,
    )
    val result = remember(snapshot, input, equipPage) {
        MageDamageCalculator.calculate(snapshot, input, equipPage)
    }
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val inputsAndDamageBlock: @Composable (Modifier) -> Unit = { mod ->
        Card(
            modifier = mod,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isZh) "伤害计算" else "Damage Calculator",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )

                // 参数输入区：2 列紧凑排布
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactDropdownSelector(
                        label = if (isZh) "怪物种类" else "Monster",
                        selectedText = monsterClass.label(isZh),
                        options = MonsterClass.entries.map { it to it.label(isZh) },
                        onSelect = { monsterClass = it },
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = monsterLvText,
                        onValueChange = { monsterLvText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text(if (isZh) "怪物等级" else "Monster Lv") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactDropdownSelector(
                        label = if (isZh) "主元素" else "Element",
                        selectedText = element.label(isZh),
                        options = MageElement.entries.map { it to it.label(isZh) },
                        onSelect = { element = it },
                        modifier = Modifier.weight(1f),
                    )
                    CompactDropdownSelector(
                        label = "DD",
                        selectedText = ddTier.label,
                        options = DdTier.entries.map { it to it.label },
                        onSelect = { ddTier = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = towerFloorText,
                        onValueChange = { towerFloorText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = {
                            val floorVal = input.towerFloor
                            val bonusSuffix = if (floorVal > 0) {
                                " (+${String.format(Locale.US, "%.1f%%", floorVal * 0.1)})"
                            } else ""
                            Text((if (isZh) "塔楼层数" else "Tower Floor") + bonusSuffix)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { imperiled = !imperiled },
                    ) {
                        Checkbox(checked = imperiled, onCheckedChange = { imperiled = it })
                        Text("IMP", style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isCrit = !isCrit },
                    ) {
                        Checkbox(checked = isCrit, onCheckedChange = { isCrit = it })
                        Text(if (isZh) "暴击" else "Crit", style = MaterialTheme.typography.labelMedium)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // 计算结果表
                CalcStatRow(
                    label = if (isZh) "元素 / PF" else "Element / PF",
                    value = "${result.resolvedElement.label(isZh)} / ${String.format(Locale.US, "%.3f", result.proficiencyFactor)}",
                )
                CalcStatRow(
                    label = if (isZh) "魔法 / 元素缓伤" else "Magic / Elem Mit",
                    value = "${String.format(Locale.US, "%.1f%%", result.effectiveMagicMitPct)} / ${String.format(Locale.US, "%.1f%%", result.effectiveElemMitPct)}",
                )
                CalcStatRow(
                    label = if (isZh) "怪物抵抗值" else "Monster Resist",
                    value = String.format(Locale.US, "%.1f", result.monsterResist),
                )
                CalcStatRow(
                    label = if (isZh) "抵抗倍率 / 概率" else "Resist Mult / Rate",
                    value = "${String.format(Locale.US, "%.3f", result.resistMultiplier)} / ${String.format(Locale.US, "%.1f%%", result.resistChancePct)}",
                )
                CalcStatRow(
                    label = if (isZh) "怪物血量" else "Est. Monster HP",
                    value = nf.format(result.monsterHp),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                CalcStatRow(
                    label = if (isZh) "T1 伤害 / 秒杀率" else "T1 Dmg / 1-Shot",
                    value = "${nf.format(result.t1.damage)} / ${String.format(Locale.US, "%.2f%%", result.t1.oneShotChancePct)}",
                    highlight = true,
                )
                CalcStatRow(
                    label = if (isZh) "T2 伤害 / 秒杀率" else "T2 Dmg / 1-Shot",
                    value = "${nf.format(result.t2.damage)} / ${String.format(Locale.US, "%.2f%%", result.t2.oneShotChancePct)}",
                    highlight = true,
                )
                CalcStatRow(
                    label = if (isZh) "T3 伤害 / 秒杀率" else "T3 Dmg / 1-Shot",
                    value = "${nf.format(result.t3.damage)} / ${String.format(Locale.US, "%.2f%%", result.t3.oneShotChancePct)}",
                    highlight = true,
                )
            }
        }
    }

    val magePanelBlock: @Composable (Modifier) -> Unit = { mod ->
        Card(
            modifier = mod,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isZh) "法师面板数据" else "Mage Panel Stats",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )

                CalcStatRow(
                    label = if (isZh) "${result.resolvedElement.label(true)} 法师综合分" else "${result.resolvedElement.label(false)} Mage Score",
                    value = nf.format(result.mageScore),
                    highlight = true,
                )
                CalcStatRow(
                    label = if (isZh) "降低元素缓伤" else "Elem Mit Reduction",
                    value = String.format(Locale.US, "%.2f%%", result.elemMitReductionPct),
                )
                CalcStatRow(
                    label = if (isZh) "反抵抗" else "Counter-Resist",
                    value = String.format(Locale.US, "%.2f%%", result.counterResistPct),
                )
                CalcStatRow(
                    label = if (isZh) "减益命中率" else "Debuff Hit Rate",
                    value = String.format(Locale.US, "%.2f%%", result.debuffHitRatePct),
                )
                CalcStatRow(
                    label = if (isZh) "治疗术加成" else "Cure Bonus",
                    value = String.format(Locale.US, "%.2f%%", result.cureBonusPct),
                )
                CalcStatRow(
                    label = if (isZh) "穿抗所需 MACC" else "Required MACC",
                    value = String.format(Locale.US, "%.2f", result.requiredMacc),
                )
                CalcStatRow(
                    label = if (isZh) "当前 MACC" else "Current MACC",
                    value = String.format(Locale.US, "%.2f", result.playerMacc),
                )

                Spacer(Modifier.height(2.dp))
                val passColor = if (result.maccPassed) Color(0xFF2E7D32) else Color(0xFFD84315)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = passColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, passColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val gap = (result.requiredMacc - result.playerMacc).coerceAtLeast(0.0)
                    Text(
                        text = if (result.maccPassed) {
                            if (isZh) "✓ 你过关！" else "✓ MACC Passed!"
                        } else {
                            if (isZh) {
                                "穿抗未达标（差 ${String.format(Locale.US, "%.1f", gap)} MACC）"
                            } else {
                                "Short by ${String.format(Locale.US, "%.1f", gap)} MACC"
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = passColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            inputsAndDamageBlock(Modifier.weight(1.35f))
            magePanelBlock(Modifier.weight(1f))
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            inputsAndDamageBlock(Modifier.fillMaxWidth())
            magePanelBlock(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun <T> CompactDropdownSelector(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = selectedText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CalcStatRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
