package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.HvSpellCatalog
import com.hentaiverse.app.core.hv.HvSpellInfo
import com.hentaiverse.app.core.hv.i18n.SettingsDictZh
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.SettingsSelectOption
import com.hentaiverse.app.feature.character.data.SettingsSelectSlot

private enum class SpellPickerTarget { QUICKBAR, AUTOCAST }

private data class ActiveSpellPicker(
    val target: SpellPickerTarget,
    val slot: SettingsSelectSlot,
    val currentValue: String,
)

private data class ActiveAutoActionPicker(
    val title: String,
    val currentValue: String,
    val options: List<SettingsSelectOption>,
    val onSelect: (String) -> Unit,
)

/** CHARACTER → 游戏设置 (ss=se) — 全中文化 + 难度/条目说明 + 快捷栏图标选择 + 自动施法 + 自动出售/分解 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSettingsScreen(navController: NavController) {
    val viewModel: CharacterSettingsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "en"

    var spellPicker by remember { mutableStateOf<ActiveSpellPicker?>(null) }
    var inspectingSpellInfo by remember { mutableStateOf<Triple<String, String, HvSpellInfo?>?>(null) }
    var autoActionPicker by remember { mutableStateOf<ActiveAutoActionPicker?>(null) }
    var autoSalvageExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.nav_character)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSaving) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            if (state.page.isLoggedIn && !state.isLoading) {
                Surface(tonalElevation = 3.dp) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Button(
                            onClick = { viewModel.saveSettings() },
                            enabled = !state.isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.sub_se_save))
                        }
                    }
                }
            }
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            CharacterSubTabRow(navController, selectedLogicalIndex = 6)
            if (state.isLoading || state.isSaving) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.errorMessage?.let { err ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                stringResource(R.string.sub_network_error, err),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.refresh() }) {
                                Text(stringResource(R.string.sub_retry))
                            }
                        }
                    }
                }

                if (state.savedSuccess) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(
                            state.page.serverMessage ?: stringResource(R.string.sub_se_saved),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // 1. Challenge Level (游戏难度)
                if (state.page.challengeLevels.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_challenge_title),
                        description = stringResource(R.string.sub_se_challenge_desc),
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.challengeLevels.forEachIndexed { idx, opt ->
                                val info = SettingsDictZh.challengeInfo(opt.label, language)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectChallenge(opt.value) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.selectedChallenge == opt.value,
                                        onClick = { viewModel.selectChallenge(opt.value) },
                                    )
                                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                        Text(
                                            text = info?.titleZh ?: opt.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        val descText = if (info != null) {
                                            "${info.taglineZh} · ${info.detailZh}"
                                        } else {
                                            opt.description
                                        }
                                        if (descText.isNotBlank()) {
                                            Text(
                                                text = descText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (opt.extra.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                        ) {
                                            Text(
                                                text = opt.extra,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (idx < state.page.challengeLevels.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 2. Display Title (显示称号)
                if (state.page.displayTitles.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_title_section),
                        description = stringResource(R.string.sub_se_title_desc),
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.displayTitles.forEachIndexed { idx, opt ->
                                val titleText = SettingsDictZh.titleName(opt.label, language)
                                val effectText = SettingsDictZh.titleEffect(opt.description, language)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectTitle(opt.value) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.selectedTitle == opt.value,
                                        onClick = { viewModel.selectTitle(opt.value) },
                                    )
                                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                        Text(titleText, style = MaterialTheme.typography.bodyMedium)
                                        if (effectText.isNotBlank()) {
                                            Text(
                                                effectText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                if (idx < state.page.displayTitles.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 3. Equipment Sets (装备套装独立配置)
                SettingsSectionHeader(
                    title = stringResource(R.string.sub_se_eqsets_title),
                    description = stringResource(R.string.sub_se_eqsets_desc),
                )
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        SettingsCheckboxRow(
                            label = stringResource(R.string.char_settings_set_abilities),
                            checked = state.eqsAbility,
                            onCheckedChange = { viewModel.setEqsAbility(it) },
                        )
                        HorizontalDivider()
                        SettingsCheckboxRow(
                            label = stringResource(R.string.char_settings_set_battle_items),
                            checked = state.eqsItem,
                            onCheckedChange = { viewModel.setEqsItem(it) },
                        )
                        HorizontalDivider()
                        SettingsCheckboxRow(
                            label = stringResource(R.string.char_settings_set_skillbar),
                            checked = state.eqsSkillbar,
                            onCheckedChange = { viewModel.setEqsSkillbar(it) },
                        )
                    }
                }

                // 4. Vital Bar Style (状态栏样式)
                if (state.page.vitalStyleOptions.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_vital_title),
                        description = stringResource(R.string.sub_se_vital_desc),
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.vitalStyleOptions.forEachIndexed { idx, opt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectVitalStyle(opt.value) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.selectedVitalStyle == opt.value,
                                        onClick = { viewModel.selectVitalStyle(opt.value) },
                                    )
                                    Text(
                                        SettingsDictZh.vitalStyleLabel(opt.label, language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                                if (idx < state.page.vitalStyleOptions.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 5. Shrine Trophy Upgrades (雪花祭坛奖杯升级)
                if (state.page.trophyUpgradeOptions.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_shrine_title),
                        description = stringResource(R.string.sub_se_shrine_desc),
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.trophyUpgradeOptions.forEachIndexed { idx, opt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectTrophyUpgrade(opt.value) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.selectedTrophyUpgrade == opt.value,
                                        onClick = { viewModel.selectTrophyUpgrade(opt.value) },
                                    )
                                    Text(
                                        SettingsDictZh.trophyUpgradeLabel(opt.label, language),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                                if (idx < state.page.trophyUpgradeOptions.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 6. Quickbar Slots (战斗快捷栏设定 — 带技能图标)
                if (state.page.quickbarSlots.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_quickbar_title),
                        description = stringResource(R.string.sub_se_quickbar_desc),
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.quickbarSlots.forEachIndexed { idx, slot ->
                                val selectedId = state.quickbarSelections[slot.fieldName] ?: slot.selectedValue
                                val selectedOpt = slot.options.firstOrNull { it.value == selectedId }
                                val rawName = selectedOpt?.label ?: "(Not Assigned)"
                                val translated = SettingsDictZh.spellLabel(rawName, language)
                                val iconBmp = state.spellIcons[selectedId]

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            spellPicker = ActiveSpellPicker(
                                                target = SpellPickerTarget.QUICKBAR,
                                                slot = slot,
                                                currentValue = selectedId,
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.width(34.dp),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = slot.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                    SpellIconBox(
                                        bitmap = iconBmp,
                                        isAssigned = selectedId != "0" && selectedId.isNotBlank(),
                                        size = 28.dp,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (selectedId == "0" || selectedId.isBlank()) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (selectedId != "0" && translated != rawName) {
                                            Text(
                                                text = rawName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (idx < state.page.quickbarSlots.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 7. Auto-Cast Slots (自动施法设定 — 带技能图标与 MP 维持消耗)
                if (state.page.autocastSlots.isNotEmpty()) {
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_autocast_title),
                        description = stringResource(R.string.sub_se_autocast_desc),
                    )
                    if (state.page.autocastUpkeep.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = SettingsDictZh.formatUpkeep(state.page.autocastUpkeep, language),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.autocastSlots.forEachIndexed { idx, slot ->
                                val selectedId = state.autocastSelections[slot.fieldName] ?: slot.selectedValue
                                val selectedOpt = slot.options.firstOrNull { it.value == selectedId }
                                val rawName = selectedOpt?.label ?: "(Not Assigned)"
                                val translated = SettingsDictZh.spellLabel(rawName, language)
                                val iconBmp = state.spellIcons[selectedId]

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            spellPicker = ActiveSpellPicker(
                                                target = SpellPickerTarget.AUTOCAST,
                                                slot = slot,
                                                currentValue = selectedId,
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = SettingsDictZh.autocastSlotLabel(slot.label, language),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(82.dp),
                                    )
                                    SpellIconBox(
                                        bitmap = iconBmp,
                                        isAssigned = selectedId != "0" && selectedId.isNotBlank(),
                                        size = 28.dp,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (selectedId == "0" || selectedId.isBlank()) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (selectedId != "0" && translated != rawName) {
                                            Text(
                                                text = rawName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (idx < state.page.autocastSlots.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // 8. Auto-Sell / Auto-Salvage (自动出售 / 自动分解)
                if (state.page.autoSalvageRows.isNotEmpty()) {
                    val sampleRow = state.page.autoSalvageRows.first()
                    SettingsSectionHeader(
                        title = stringResource(R.string.sub_se_autosalvage_title),
                        description = stringResource(R.string.sub_se_autosalvage_desc),
                    )
                    // Batch quick-configure buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val batchSellTitle = stringResource(R.string.sub_se_autosalvage_batch_sell)
                        val batchSalvageTitle = stringResource(R.string.sub_se_autosalvage_batch_salvage)
                        OutlinedButton(
                            onClick = {
                                autoActionPicker = ActiveAutoActionPicker(
                                    title = batchSellTitle,
                                    currentValue = "",
                                    options = sampleRow.sellOptions,
                                    onSelect = { viewModel.batchSetAutoSell(it) },
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(batchSellTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                autoActionPicker = ActiveAutoActionPicker(
                                    title = batchSalvageTitle,
                                    currentValue = "",
                                    options = sampleRow.salvageOptions,
                                    onSelect = { viewModel.batchSetAutoSalvage(it) },
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(batchSalvageTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            val visibleRows = if (autoSalvageExpanded) {
                                state.page.autoSalvageRows
                            } else {
                                state.page.autoSalvageRows.take(6)
                            }
                            visibleRows.forEachIndexed { idx, row ->
                                val equipLabel = SettingsDictZh.autoSalvageEquipName(row.equipName, language)
                                val sellVal = state.autoSellSelections[row.sellFieldName] ?: row.selectedSellValue
                                val salvageVal = state.autoSalvageSelections[row.salvageFieldName] ?: row.selectedSalvageValue
                                val sellOptLabel = row.sellOptions.firstOrNull { it.value == sellVal }?.label.orEmpty()
                                val salvageOptLabel = row.salvageOptions.firstOrNull { it.value == salvageVal }?.label.orEmpty()
                                val sellTitle = "$equipLabel · ${stringResource(R.string.sub_se_autosalvage_sell)}"
                                val salvageTitle = "$equipLabel · ${stringResource(R.string.sub_se_autosalvage_salvage)}"

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = equipLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        if (equipLabel != row.equipName) {
                                            Text(
                                                text = row.equipName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AutoActionChip(
                                            label = SettingsDictZh.autoActionOptionLabel(sellOptLabel, language),
                                            qualityColor = SettingsDictZh.autoActionQuality(sellOptLabel)?.color,
                                            isActive = sellVal != "0" && sellVal.isNotBlank(),
                                            onClick = {
                                                autoActionPicker = ActiveAutoActionPicker(
                                                    title = sellTitle,
                                                    currentValue = sellVal,
                                                    options = row.sellOptions,
                                                    onSelect = { viewModel.selectAutoSell(row.sellFieldName, it) },
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        AutoActionChip(
                                            label = SettingsDictZh.autoActionOptionLabel(salvageOptLabel, language),
                                            qualityColor = SettingsDictZh.autoActionQuality(salvageOptLabel)?.color,
                                            isActive = salvageVal != "0" && salvageVal.isNotBlank(),
                                            onClick = {
                                                autoActionPicker = ActiveAutoActionPicker(
                                                    title = salvageTitle,
                                                    currentValue = salvageVal,
                                                    options = row.salvageOptions,
                                                    onSelect = { viewModel.selectAutoSalvage(row.salvageFieldName, it) },
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                if (idx < visibleRows.lastIndex) HorizontalDivider()
                            }

                            if (state.page.autoSalvageRows.size > 6) {
                                HorizontalDivider()
                                TextButton(
                                    onClick = { autoSalvageExpanded = !autoSalvageExpanded },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = if (autoSalvageExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (autoSalvageExpanded) {
                                            stringResource(R.string.sub_se_autosalvage_collapse)
                                        } else {
                                            stringResource(R.string.sub_se_autosalvage_expand, state.page.autoSalvageRows.size)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Spell Picker Dialog with Skill Icons (for Quickbar & Autocast)
    spellPicker?.let { picker ->
        var query by remember(picker) { mutableStateOf("") }
        val filteredOptions = remember(picker.slot.options, query, language) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) picker.slot.options
            else picker.slot.options.filter { opt ->
                opt.label.lowercase().contains(q) ||
                    SettingsDictZh.spellLabel(opt.label, language).lowercase().contains(q)
            }
        }
        val dialogTitle = when (picker.target) {
            SpellPickerTarget.QUICKBAR -> stringResource(R.string.sub_se_quickbar_pick_title, picker.slot.label)
            SpellPickerTarget.AUTOCAST -> stringResource(
                R.string.sub_se_autocast_pick_title,
                SettingsDictZh.autocastSlotLabel(picker.slot.label, language),
            )
        }

        AlertDialog(
            onDismissRequest = { spellPicker = null },
            title = { Text(dialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (picker.slot.options.size > 8) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.sub_se_spell_search_hint)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = if (query.isNotEmpty()) {
                                {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = null)
                                    }
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(filteredOptions, key = { it.value }) { opt ->
                            val translated = SettingsDictZh.spellLabel(opt.label, language)
                            val isSelected = opt.value == picker.currentValue
                            val iconBmp = state.spellIcons[opt.value]
                            val spellInfo = if (opt.value != "0" && opt.value.isNotBlank()) {
                                HvSpellCatalog.find(opt.value.toIntOrNull(), opt.label)
                            } else null
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (picker.target) {
                                            SpellPickerTarget.QUICKBAR ->
                                                viewModel.selectQuickbarSpell(picker.slot.fieldName, opt.value)
                                            SpellPickerTarget.AUTOCAST ->
                                                viewModel.selectAutocastSpell(picker.slot.fieldName, opt.value)
                                        }
                                        spellPicker = null
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SpellIconBox(
                                    bitmap = iconBmp,
                                    isAssigned = opt.value != "0" && opt.value.isNotBlank(),
                                    size = 32.dp,
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = translated,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                        if (opt.value != "0" && translated != opt.label && HvDictionary.isZh(language)) {
                                            Text(
                                                text = opt.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    spellInfo?.summary(language)?.let { summary ->
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (spellInfo != null) {
                                    IconButton(
                                        onClick = { inspectingSpellInfo = Triple(translated, opt.label, spellInfo) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { spellPicker = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    inspectingSpellInfo?.let { (displayName, rawName, info) ->
        val isZh = HvDictionary.isZh(language)
        AlertDialog(
            onDismissRequest = { inspectingSpellInfo = null },
            title = {
                Column {
                    Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (isZh && displayName != rawName) {
                        Text(rawName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (info != null) {
                        Text(
                            text = buildString {
                                append(info.category(language))
                                append(" · ")
                                append(info.target(language))
                                info.cooldownTurns?.takeIf { it > 0 }?.let {
                                    append(if (isZh) " · 冷却 $it 回合" else " · CD ${it}t")
                                }
                                info.overchargeCost?.takeIf { it > 0 }?.let {
                                    append(if (isZh) " · 耗 $it 斗气" else " · $it OC")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = info.detail(language),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingSpellInfo = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    // Auto-Sell / Auto-Salvage Picker Dialog
    autoActionPicker?.let { picker ->
        AlertDialog(
            onDismissRequest = { autoActionPicker = null },
            title = { Text(picker.title) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(picker.options, key = { it.value }) { opt ->
                        val label = SettingsDictZh.autoActionOptionLabel(opt.label, language)
                        val qualityColor = SettingsDictZh.autoActionQuality(opt.label)?.color
                        val isSelected = opt.value == picker.currentValue
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    picker.onSelect(opt.value)
                                    autoActionPicker = null
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected || qualityColor != null) FontWeight.SemiBold else FontWeight.Normal,
                                color = qualityColor ?: MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = qualityColor ?: MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { autoActionPicker = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    description: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (description.isNotBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpellIconBox(
    bitmap: ImageBitmap?,
    isAssigned: Boolean,
    size: Dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (isAssigned) {
            Icon(
                imageVector = Icons.Default.AutoFixHigh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

@Composable
private fun AutoActionChip(
    label: String,
    qualityColor: Color?,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
            isActive && qualityColor != null -> qualityColor.copy(alpha = 0.16f)
            isActive -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isActive && qualityColor != null) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isActive && qualityColor != null -> qualityColor
                    isActive -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isActive && qualityColor != null) qualityColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
}
