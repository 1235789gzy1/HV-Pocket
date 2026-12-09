package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.components.HvSubTabRow

/** CHARACTER → 游戏设置 (ss=se) — 实时游戏设置读取与保存 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSettingsScreen(navController: NavController) {
    val viewModel: CharacterSettingsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
            HvSubTabRow(characterSubTabs(), 5, { navToCharacter(navController, it) }, scrollable = true)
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

                // Challenge Level
                if (state.page.challengeLevels.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sub_se_challenge_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.challengeLevels.forEachIndexed { idx, opt ->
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
                                        Text(opt.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        if (opt.description.isNotBlank()) {
                                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (opt.extra.isNotBlank()) {
                                        Text(opt.extra, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                                if (idx < state.page.challengeLevels.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // Display Title
                if (state.page.displayTitles.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sub_se_title_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            state.page.displayTitles.forEachIndexed { idx, opt ->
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
                                        Text(opt.label, style = MaterialTheme.typography.bodyMedium)
                                        if (opt.description.isNotBlank()) {
                                            Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (idx < state.page.displayTitles.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // Equipment Sets
                Text(
                    stringResource(R.string.sub_se_eqsets_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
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

                // Vital Bar Style
                if (state.page.vitalStyleOptions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sub_se_vital_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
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
                                    Text(opt.label, modifier = Modifier.padding(start = 8.dp))
                                }
                                if (idx < state.page.vitalStyleOptions.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // Shrine Trophy Upgrades
                if (state.page.trophyUpgradeOptions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sub_se_shrine_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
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
                                    Text(opt.label, modifier = Modifier.padding(start = 8.dp))
                                }
                                if (idx < state.page.trophyUpgradeOptions.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                // Font Engine
                Text(
                    stringResource(R.string.sub_se_font_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Card(Modifier.fillMaxWidth()) {
                    SettingsCheckboxRow(
                        label = stringResource(R.string.sub_se_use_custom_font),
                        checked = state.useCustomFont,
                        onCheckedChange = { viewModel.setUseCustomFont(it) },
                    )
                }

                if (state.page.preservedExtraFieldCount > 0) {
                    Text(
                        stringResource(R.string.sub_se_quickbar_summary, state.page.preservedExtraFieldCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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
