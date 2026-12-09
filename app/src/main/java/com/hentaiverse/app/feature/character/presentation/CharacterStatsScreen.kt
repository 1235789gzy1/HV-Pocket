package com.hentaiverse.app.feature.character.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.core.ui.theme.HvColors
import com.hentaiverse.app.feature.character.data.AttributeExpCalculator
import com.hentaiverse.app.feature.character.data.CharacterOverviewPage
import com.hentaiverse.app.feature.character.data.CurrencyBalances
import com.hentaiverse.app.feature.character.data.GpUnit
import com.hentaiverse.app.feature.character.data.PersonaOption
import com.hentaiverse.app.feature.character.data.PrimaryAttributeItem
import com.hentaiverse.app.feature.character.data.StatEntry
import com.hentaiverse.app.feature.character.data.StatGroup
import com.hentaiverse.app.feature.news.data.EncounterRecord
import com.hentaiverse.app.feature.news.data.EncounterStatus
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.presentation.DawnRewardCard
import com.hentaiverse.app.feature.news.presentation.EncounterCheckControls
import com.hentaiverse.app.feature.news.presentation.LocalDawnHomeSession
import com.hentaiverse.app.navigation.Screen
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterStatsScreen(
    navController: NavController,
    viewModel: CharacterStatsViewModel = hiltViewModel(),
) {
    val dawnHomeSessionId = LocalDawnHomeSession.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val encounterFeedback by viewModel.encounterFeedback.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val statusText = uiState.statusMessageRes?.let { stringResource(it) }
    LaunchedEffect(statusText) {
        if (statusText != null) {
            snackbarHostState.showSnackbar(statusText)
            viewModel.dismissStatusMessage()
        }
    }

    val tabStats = stringResource(R.string.character_tab_stats)
    val tabEquip = stringResource(R.string.character_tab_equipment)
    val tabAbilities = stringResource(R.string.character_tab_abilities)
    val tabTraining = stringResource(R.string.character_tab_training)
    val tabInventory = stringResource(R.string.character_tab_inventory)
    val tabSettings = stringResource(R.string.character_tab_settings)
    val subTabs = remember(tabStats, tabEquip, tabAbilities, tabTraining, tabInventory, tabSettings) {
        listOf(tabStats, tabEquip, tabAbilities, tabTraining, tabInventory, tabSettings)
    }

    val isPlaceholder = uiState.page == null
    val page = uiState.page ?: CharacterOverviewPage.PLACEHOLDER
    val pendingDeltas = uiState.pendingDeltas
    val hasPendingChanges = remember(pendingDeltas) { pendingDeltas.values.any { it != 0 } }
    var expandedGroups by remember { mutableStateOf(setOf("vitals", "mainhand", "Vitals", "Mainhand Attack")) }

    val onRefreshAll = remember(viewModel) { { viewModel.refreshAll() } }
    val onRefreshCurrencies = remember(viewModel) { { viewModel.fetchCurrencies() } }
    val onSelectPersona = remember(viewModel) { { id: String -> viewModel.switchPersona(id) } }
    val onDecrementAttr = remember(viewModel) { { key: String -> viewModel.adjustAttribute(key, -1) } }
    val onIncrementAttr = remember(viewModel) { { key: String -> viewModel.adjustAttribute(key, +1) } }
    val onSetAttrTarget = remember(viewModel) { { key: String, target: Int -> viewModel.setAttributeTarget(key, target) } }
    val onApplyAttrs = remember(viewModel) { { viewModel.applyAttributes() } }
    val onResetAttrs = remember(viewModel) { { viewModel.resetAttributes() } }
    val onToggleGroup = remember {
        { group: String ->
            expandedGroups = if (group in expandedGroups) expandedGroups - group else expandedGroups + group
        }
    }

    encounterFeedback?.let { messageRes ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissFeedback() },
            title = { Text(stringResource(R.string.encounter_dialog_title)) },
            text = { Text(stringResource(messageRes)) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissFeedback() }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                expandedHeight = 52.dp,
                title = {
                    Column {
                        Text(stringResource(R.string.nav_character))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip("⚡ ${stringResource(R.string.status_stamina)}: ${page.stamina}")
                            StatusChip(page.levelText)
                            val worldLabel = if (page.worldName.equals("Persistent", ignoreCase = true)) {
                                stringResource(R.string.world_persistent)
                            } else {
                                page.worldName
                            }
                            StatusChip("🌍 $worldLabel")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshAll,
                        enabled = !uiState.isLoadingCharacter && !uiState.isSubmittingAction,
                    ) {
                        if (uiState.isLoadingCharacter) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.common_refresh))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {

            HvSubTabRow(
                tabs = subTabs, selectedIndex = 0,
                onTabSelected = { idx -> navToCharacter(navController, idx) },
                scrollable = true,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ══ Dawn of a New Day + Random Encounter Monitor（独立订阅，避免刷新牵连整页重组）══
                item(key = "news_encounter") {
                    NewsAndEncounterSection(
                        viewModel = viewModel,
                        dawnHomeSessionId = dawnHomeSessionId,
                    )
                }

                // ══ Currency Balances (Credits / Hath / GP) ═══════════════════
                item(key = "currencies") {
                    CurrencyBalancesCard(
                        currencies = uiState.currencies,
                        isLoading = uiState.isLoadingCurrencies,
                        onRefresh = onRefreshCurrencies,
                    )
                }

                uiState.errorMessageRes?.let { errRes ->
                    item(key = "error") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(errRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRefreshAll) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }
                    }
                }

                // ══ Persona card（冷启动默认展示 "-"，拉取后原地更新数值）═════
                if (page.personas.isNotEmpty()) {
                    item(key = "persona") {
                        PersonaCard(
                            personas = page.personas,
                            slotsText = page.personaSlotsText,
                            isSubmitting = uiState.isSubmittingAction || isPlaceholder,
                            onSelectPersona = onSelectPersona,
                        )
                    }
                }

                // ══ Primary Attributes + Stat Allocation ══════════════════════
                if (page.attributes.isNotEmpty()) {
                    item(key = "attributes") {
                        PrimaryAttributesCard(
                            attrs = page.attributes,
                            pendingDeltas = pendingDeltas,
                            usableExp = page.usableExp,
                            usableExpText = page.usableExpText,
                            isekaiBonusText = page.isekaiBonusText,
                            hasPendingChanges = hasPendingChanges,
                            isSubmitting = uiState.isSubmittingAction,
                            isPlaceholder = isPlaceholder,
                            onDecrement = onDecrementAttr,
                            onIncrement = onIncrementAttr,
                            onSetTarget = onSetAttrTarget,
                            onApply = onApplyAttrs,
                            onReset = onResetAttrs,
                        )
                    }
                }

                // ══ Proficiency ═══════════════════════════════════════════════
                if (page.equipmentProficiencies.isNotEmpty() || page.magicProficiencies.isNotEmpty()) {
                    item(key = "proficiencies") {
                        ProficiencyCard(
                            equipProficiencies = page.equipmentProficiencies,
                            magicProficiencies = page.magicProficiencies,
                        )
                    }
                }

                // ══ Combat Stats（按分组拆为独立 LazyColumn item，避免滚入时单帧绘制全部 6 组）═
                if (page.combatStatGroups.isNotEmpty()) {
                    item(key = "combat_stats_header", contentType = "section_header") {
                        Text(
                            text = stringResource(R.string.character_combat_stats),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                    items(
                        items = page.combatStatGroups,
                        key = { "combat_group_${it.title}" },
                        contentType = { "combat_group" },
                    ) { group ->
                        CombatStatGroupCard(
                            group = group,
                            isExpanded = group.title in expandedGroups,
                            onToggle = { onToggleGroup(group.title) },
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** 独立收集 newsState / isEnteringEncounter，避免监测刷新触发整页角色属性卡片重组。 */
@Composable
private fun NewsAndEncounterSection(
    viewModel: CharacterStatsViewModel,
    dawnHomeSessionId: String,
) {
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val isEnteringEncounter by viewModel.isEnteringEncounter.collectAsStateWithLifecycle()
    NewsAndEncounterCard(
        newsState = newsState,
        isEnteringEncounter = isEnteringEncounter,
        dawnHomeSessionId = dawnHomeSessionId,
        onDawnSeen = { viewModel.markDawnHomeSeen(it, dawnHomeSessionId) },
        onDawnDismiss = { viewModel.markDawnHomeSeen(it, dawnHomeSessionId, dismiss = true) },
        onCheck = { viewModel.checkNewsNow() },
        onEnterEncounter = { viewModel.enterCachedEncounter() },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Currency Balances Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CurrencyBalancesCard(
    currencies: CurrencyBalances,
    isLoading: Boolean,
    onRefresh: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.currency_balance_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.common_refresh),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp).clickable(onClick = onRefresh),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CurrencyTile(
                    label = stringResource(R.string.currency_credits),
                    value = currencies.credits,
                    accent = "💰",
                    modifier = Modifier.weight(1f),
                )
                CurrencyTile(
                    label = stringResource(R.string.currency_hath),
                    value = currencies.hath,
                    accent = "💎",
                    modifier = Modifier.weight(1f),
                )
                CurrencyTile(
                    label = stringResource(R.string.currency_gp),
                    value = if (currencies.gpUnit == GpUnit.KGP && currencies.gp != "-" && currencies.gp != "—") {
                        "${currencies.gp} k"
                    } else {
                        currencies.gp
                    },
                    accent = "🪙",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CurrencyTile(
    label: String,
    value: String,
    accent: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$accent $label",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Persona Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PersonaCard(
    personas: List<PersonaOption>,
    slotsText: String,
    isSubmitting: Boolean,
    onSelectPersona: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = personas.firstOrNull { it.isSelected } ?: personas.first()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                stringResource(R.string.character_persona),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                    .clickable(enabled = !isSubmitting) { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(selectedOption.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Icon(
                    imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded, enter = expandVertically(), exit = shrinkVertically()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    personas.forEachIndexed { idx, persona ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSubmitting) {
                                    expanded = false
                                    onSelectPersona(persona.id)
                                }
                                .background(
                                    if (persona.isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(persona.name, style = MaterialTheme.typography.bodyMedium)
                            if (persona.isSelected) {
                                Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (idx < personas.lastIndex) HorizontalDivider()
                    }
                }
            }

            if (slotsText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    slotsText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Primary Attributes + Stat Point Allocation
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PrimaryAttributesCard(
    attrs: List<PrimaryAttributeItem>,
    pendingDeltas: Map<String, Int>,
    usableExp: Long?,
    usableExpText: String,
    isekaiBonusText: String,
    hasPendingChanges: Boolean,
    isSubmitting: Boolean,
    isPlaceholder: Boolean = false,
    onDecrement: (String) -> Unit,
    onIncrement: (String) -> Unit,
    onSetTarget: (String, Int) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    var editingAttr by remember { mutableStateOf<PrimaryAttributeItem?>(null) }
    val repeatScope = rememberCoroutineScope()

    val pendingExpCost = remember(attrs, pendingDeltas) {
        attrs.sumOf { AttributeExpCalculator.deltaCost(it.base, pendingDeltas[it.key] ?: 0) }
    }
    val remainingExp = usableExp?.let { it - pendingExpCost }
    val hasEnoughExp = remainingExp == null || remainingExp >= 0L

    editingAttr?.let { targetAttr ->
        val otherCost = remember(attrs, pendingDeltas, targetAttr.key) {
            attrs.filter { it.key != targetAttr.key }
                .sumOf { AttributeExpCalculator.deltaCost(it.base, pendingDeltas[it.key] ?: 0) }
        }
        val currentTarget = (targetAttr.base + (pendingDeltas[targetAttr.key] ?: 0)).coerceAtLeast(1)
        AttributeEditDialog(
            attr = targetAttr,
            nameLabel = localizedAttrName(targetAttr.key, targetAttr.name),
            initialTarget = currentTarget,
            usableExp = usableExp,
            otherPendingCost = otherCost,
            onDismiss = { editingAttr = null },
            onConfirm = { typedTarget ->
                onSetTarget(targetAttr.key, typedTarget)
                editingAttr = null
            },
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.character_primary_attrs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (hasPendingChanges) {
                    Badge(containerColor = MaterialTheme.colorScheme.tertiary) {
                        Text(stringResource(R.string.character_unsaved_changes), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (usableExpText.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.character_usable_exp, usableExpText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasPendingChanges && usableExp != null && remainingExp != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (pendingExpCost >= 0L) {
                            stringResource(R.string.character_exp_cost, AttributeExpCalculator.formatExp(pendingExpCost))
                        } else {
                            stringResource(R.string.character_exp_refund, AttributeExpCalculator.formatExp(-pendingExpCost))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (pendingExpCost <= 0L) HvColors.HpBar else MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = stringResource(R.string.character_exp_remaining, AttributeExpCalculator.formatExp(remainingExp)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasEnoughExp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }

            Text(
                text = stringResource(R.string.character_tap_edit_hint),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.padding(top = 2.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Text(stringResource(R.string.attr_header_name), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.4f))
                Text(stringResource(R.string.attr_header_base), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text(stringResource(R.string.attr_header_shrine), style = MaterialTheme.typography.labelSmall, color = Color(0xFFD32F2F), modifier = Modifier.weight(0.65f), textAlign = TextAlign.End)
                Text(stringResource(R.string.attr_header_equip), style = MaterialTheme.typography.labelSmall, color = Color(0xFF1976D2), modifier = Modifier.weight(0.65f), textAlign = TextAlign.End)
                Spacer(Modifier.weight(1.2f))
            }
            HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))

            attrs.forEachIndexed { idx, attr ->
                val pending = pendingDeltas[attr.key] ?: 0
                val stepCost = if (isPlaceholder) 0L else AttributeExpCalculator.stepCost(attr.base + pending)
                val canIncByExp = remainingExp == null || remainingExp >= stepCost
                AttributeAllocationRow(
                    attr = attr,
                    pending = pending,
                    isPlaceholder = isPlaceholder,
                    repeatScope = repeatScope,
                    nextStepCostText = if (isPlaceholder) {
                        "-"
                    } else if (pending == 0 && attr.nextPointExpCost.isNotBlank()) {
                        attr.nextPointExpCost
                    } else {
                        AttributeExpCalculator.formatExp(stepCost)
                    },
                    canIncrement = !isPlaceholder && !isSubmitting && canIncByExp && (pending < 0 || attr.canIncrement || remainingExp != null),
                    canDecrement = !isPlaceholder && !isSubmitting && (attr.base + pending) > 1,
                    nameLabel = localizedAttrName(attr.key, attr.name),
                    onEditValue = { if (!isPlaceholder) editingAttr = attr },
                    onDecrement = { onDecrement(attr.key) },
                    onIncrement = { onIncrement(attr.key) },
                )
                if (idx < attrs.lastIndex) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (isekaiBonusText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    isekaiBonusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }

            AnimatedVisibility(
                visible = hasPendingChanges,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        enabled = !isSubmitting,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Button(
                        onClick = onApply,
                        enabled = !isSubmitting && hasEnoughExp,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.character_apply))
                    }
                }
            }
        }
    }
}

@Composable
private fun AttributeAllocationRow(
    attr: PrimaryAttributeItem,
    pending: Int,
    isPlaceholder: Boolean = false,
    repeatScope: CoroutineScope,
    nextStepCostText: String,
    canIncrement: Boolean,
    canDecrement: Boolean,
    nameLabel: String,
    onEditValue: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val hasPending = !isPlaceholder && pending != 0
    val displayBase = (attr.base + pending).coerceAtLeast(1)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.4f)) {
            Text(nameLabel, style = MaterialTheme.typography.bodyMedium)
            if (nextStepCostText.isNotBlank()) {
                Text(
                    text = stringResource(R.string.character_next_point_cost, nextStepCostText),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // 加点后汇总基础数值（支持点击直接编辑）
        Box(
            modifier = Modifier.weight(0.9f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (hasPending) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.clickable(enabled = !isPlaceholder, onClick = onEditValue),
            ) {
                Text(
                    text = when {
                        isPlaceholder -> "-"
                        pending > 0 -> "$displayBase (+$pending)"
                        pending < 0 -> "$displayBase ($pending)"
                        else -> "$displayBase"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        isPlaceholder -> MaterialTheme.colorScheme.onSurfaceVariant
                        pending > 0 -> MaterialTheme.colorScheme.tertiary
                        pending < 0 -> HvColors.HpBar
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                )
            }
        }
        // 红色 = 奖杯/神龛献祭加成
        Text(
            text = if (isPlaceholder) "-" else "+${attr.redBonus}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD32F2F),
            modifier = Modifier.weight(0.65f),
            textAlign = TextAlign.End,
        )
        // 蓝色 = 装备加成
        Text(
            text = if (isPlaceholder) "-" else "+${attr.blueBonus}",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF1976D2),
            modifier = Modifier.weight(0.65f),
            textAlign = TextAlign.End,
        )
        Row(
            modifier = Modifier.weight(1.2f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallIconButton(
                icon = Icons.Default.Remove,
                enabled = canDecrement,
                onClick = onDecrement,
                tint = Color(0xFFD32F2F),
                scope = repeatScope,
            )
            Spacer(Modifier.width(4.dp))
            SmallIconButton(
                icon = Icons.Default.Add,
                enabled = canIncrement,
                onClick = onIncrement,
                tint = MaterialTheme.colorScheme.primary,
                scope = repeatScope,
            )
        }
    }
}

@Composable
private fun SmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color,
    scope: CoroutineScope,
    enabled: Boolean = true,
) {
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnClick by rememberUpdatedState(onClick)

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (enabled) 0.14f else 0.05f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        if (!currentEnabled) return@detectTapGestures
                        currentOnClick()
                        val repeatJob = scope.launch {
                            delay(350L)
                            var ticks = 0
                            while (currentEnabled) {
                                currentOnClick()
                                ticks++
                                delay(if (ticks > 12) 45L else 85L)
                            }
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            repeatJob.cancel()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AttributeEditDialog(
    attr: PrimaryAttributeItem,
    nameLabel: String,
    initialTarget: Int,
    usableExp: Long?,
    otherPendingCost: Long,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var inputText by remember(attr.key, initialTarget) { mutableStateOf(initialTarget.toString()) }
    val typedTarget = inputText.toIntOrNull()
    val validNumber = typedTarget != null && typedTarget >= 1
    val totalPendingCost = if (validNumber) {
        otherPendingCost + AttributeExpCalculator.deltaCost(attr.base, typedTarget!! - attr.base)
    } else 0L
    val remaining = usableExp?.let { it - totalPendingCost }
    val withinBudget = remaining == null || remaining >= 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.character_edit_attr_title, nameLabel)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() } },
                    label = { Text(stringResource(R.string.character_edit_attr_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(-10, -1, +1, +10).forEach { step ->
                        OutlinedButton(
                            onClick = {
                                val baseVal = inputText.toIntOrNull() ?: initialTarget
                                inputText = (baseVal + step).coerceAtLeast(1).toString()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Text(if (step > 0) "+$step" else "$step", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (validNumber && usableExp != null && remaining != null) {
                    Text(
                        text = stringResource(R.string.character_exp_remaining, AttributeExpCalculator.formatExp(remaining)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (withinBudget) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    if (!withinBudget) {
                        Text(
                            text = stringResource(R.string.character_insufficient_exp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (validNumber && withinBudget) onConfirm(typedTarget!!) },
                enabled = validNumber && withinBudget,
            ) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Proficiency Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ProficiencyCard(
    equipProficiencies: List<StatEntry>,
    magicProficiencies: List<StatEntry>,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                stringResource(R.string.character_proficiency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.proficiency_equipment),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    equipProficiencies.forEach { entry ->
                        ProficiencyRow(localizedStatLabel(entry.label), entry.value)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.proficiency_magic),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    magicProficiencies.forEach { entry ->
                        ProficiencyRow(localizedStatLabel(entry.label), entry.value)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProficiencyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Combat Stats Card (collapsible groups)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CombatStatGroupCard(
    group: StatGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = localizedGroupTitle(group.title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (isExpanded) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                group.entries.forEach { entry ->
                    val color = when (entry.label.lowercase(Locale.ROOT)) {
                        "base health" -> HvColors.HpBar
                        "base mana" -> HvColors.MpBar
                        "base spirit" -> HvColors.SpBar
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    StatRow(localizedStatLabel(entry.label), entry.value, valueColor = color)
                }
            }
        }
    }
}

@Composable
private fun localizedAttrName(key: String, fallback: String): String = when (key.lowercase(Locale.ROOT)) {
    "str" -> stringResource(R.string.attr_strength)
    "dex" -> stringResource(R.string.attr_dexterity)
    "agi" -> stringResource(R.string.attr_agility)
    "end" -> stringResource(R.string.attr_endurance)
    "int" -> stringResource(R.string.attr_intelligence)
    "wis" -> stringResource(R.string.attr_wisdom)
    else -> fallback
}

@Composable
private fun localizedGroupTitle(title: String): String {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    return when (title.trim().lowercase(Locale.ROOT)) {
        "mainhand attack" -> stringResource(R.string.combat_mainhand)
        "offhand attack" -> stringResource(R.string.combat_offhand)
        "magic attack" -> stringResource(R.string.combat_magic)
        "vitals" -> stringResource(R.string.combat_vitals)
        "avoidance" -> stringResource(R.string.combat_avoidance)
        "compromise" -> stringResource(R.string.combat_compromise)
        "damage mitigation" -> stringResource(R.string.combat_mitigation)
        "specific mitigation" -> stringResource(R.string.combat_specific_mitigation)
        "physical mitigation" -> stringResource(R.string.combat_physical_mitigation)
        "elemental mitigation" -> stringResource(R.string.combat_elemental_mitigation)
        "spell damage", "spell damage bonus", "damage bonus" -> stringResource(R.string.combat_spell_damage)
        "effective primary stats" -> stringResource(R.string.combat_effective_primary)
        "effective proficiency" -> stringResource(R.string.combat_effective_proficiency)
        "stats" -> stringResource(R.string.combat_other_stats)
        else -> {
            val viaEquip = HvDictionary.equipTerm(title, language)
            if (viaEquip != title) viaEquip else HvDictionary.text(title, language)
        }
    }
}

@Composable
private fun localizedStatLabel(label: String): String {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    return when (label.trim().lowercase(Locale.ROOT)) {
        "one-handed" -> stringResource(R.string.armory_type_onehanded)
        "two-handed" -> stringResource(R.string.armory_type_twohanded)
        "dual-wielding" -> stringResource(R.string.proficiency_dual_wield)
        "cloth armor" -> stringResource(R.string.armory_type_cloth)
        "light armor" -> stringResource(R.string.armory_type_light)
        "heavy armor" -> stringResource(R.string.armory_type_heavy)
        "staff" -> stringResource(R.string.proficiency_staff)
        "elemental" -> stringResource(R.string.proficiency_elemental)
        "divine", "holy" -> stringResource(R.string.stat_holy)
        "forbidden" -> stringResource(R.string.proficiency_forbidden)
        "deprecating" -> stringResource(R.string.proficiency_deprecating)
        "supportive" -> stringResource(R.string.proficiency_supportive)
        "crushing damage" -> stringResource(R.string.stat_crushing_damage)
        "slashing damage" -> stringResource(R.string.stat_slashing_damage)
        "piercing damage" -> stringResource(R.string.stat_piercing_damage)
        "fire damage" -> stringResource(R.string.stat_fire_damage)
        "cold damage" -> stringResource(R.string.stat_cold_damage)
        "elec damage" -> stringResource(R.string.stat_elec_damage)
        "wind damage" -> stringResource(R.string.stat_wind_damage)
        "holy damage" -> stringResource(R.string.stat_holy_damage)
        "dark damage" -> stringResource(R.string.stat_dark_damage)
        "void damage" -> stringResource(R.string.stat_void_damage)
        "accuracy" -> stringResource(R.string.stat_accuracy)
        "crit chance" -> stringResource(R.string.stat_crit_chance)
        "crit multiplier" -> stringResource(R.string.stat_crit_multiplier)
        "attack speed bonus" -> stringResource(R.string.stat_attack_speed)
        "coalesced mana on spell hit" -> stringResource(R.string.stat_coalesced_mana)
        "domino strike on hit" -> stringResource(R.string.stat_domino_strike)
        "overwhelming strikes on hit" -> stringResource(R.string.stat_overwhelming_strikes)
        "counter-attack on block/parry" -> stringResource(R.string.stat_counter_attack)
        "damage bonus" -> stringResource(R.string.stat_damage_bonus)
        "spell damage bonus" -> stringResource(R.string.stat_spell_damage_bonus)
        "mana cost modifier" -> stringResource(R.string.stat_mana_cost)
        "cast speed bonus" -> stringResource(R.string.stat_cast_speed)
        "base health" -> stringResource(R.string.stat_base_hp)
        "base mana" -> stringResource(R.string.stat_base_mp)
        "base spirit" -> stringResource(R.string.stat_base_sp)
        "health regen" -> stringResource(R.string.stat_health_regen)
        "mana regen" -> stringResource(R.string.stat_mana_regen)
        "spirit regen" -> stringResource(R.string.stat_spirit_regen)
        "evade" -> stringResource(R.string.stat_evade)
        "block" -> stringResource(R.string.stat_block)
        "parry" -> stringResource(R.string.stat_parry)
        "resist" -> stringResource(R.string.stat_resist)
        "interference" -> stringResource(R.string.stat_interference)
        "burden" -> stringResource(R.string.stat_burden)
        "physical" -> stringResource(R.string.stat_physical)
        "magical" -> stringResource(R.string.stat_magical)
        "fire" -> stringResource(R.string.stat_fire)
        "cold" -> stringResource(R.string.stat_cold)
        "elec" -> stringResource(R.string.stat_elec)
        "wind" -> stringResource(R.string.stat_wind)
        "dark" -> stringResource(R.string.stat_dark)
        "void" -> stringResource(R.string.stat_void)
        "soul" -> stringResource(R.string.stat_soul)
        "spell" -> stringResource(R.string.stat_spell)
        "crushing" -> stringResource(R.string.stat_crushing)
        "slashing" -> stringResource(R.string.stat_slashing)
        "piercing" -> stringResource(R.string.stat_piercing)
        "magic score" -> stringResource(R.string.stat_magic_score)
        "proficiency factor" -> stringResource(R.string.stat_proficiency_factor)
        "mitigation reduction" -> stringResource(R.string.stat_mitigation_reduction)
        "counter-resist" -> stringResource(R.string.stat_counter_resist)
        "counter-parry" -> stringResource(R.string.stat_counter_parry)
        else -> {
            val viaEquip = HvDictionary.equipTerm(label, language)
            if (viaEquip != label) viaEquip else HvDictionary.text(label, language)
        }
    }
}

@Composable
private fun CombatStatGroup(
    id: String,
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
            )
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = isExpanded, enter = expandVertically(), exit = shrinkVertically()) {
            Column(modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) { content() }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = valueColor)
    }
}

@Composable
private fun NewsAndEncounterCard(
    newsState: NewsMonitorState,
    isEnteringEncounter: Boolean,
    dawnHomeSessionId: String,
    onDawnSeen: (String) -> Unit,
    onDawnDismiss: (String) -> Unit,
    onCheck: () -> Unit,
    onEnterEncounter: () -> Unit,
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        newsState.latestDawnReward?.takeIf { it.shouldShowOnHome(dawnHomeSessionId) }?.let { dawn ->
            LaunchedEffect(dawn.utcDate) { onDawnSeen(dawn.utcDate) }
            DawnRewardCard(dawn, onDismiss = { onDawnDismiss(dawn.utcDate) })
        }
        EncounterCheckControls(newsState, onCheck)
        // 2. Random Encounter Card (active or invalidated — preserved until a new URL arrives)
        newsState.currentEncounter?.let { encounter ->
            val isInvalid = encounter.status == EncounterStatus.INVALIDATED
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isInvalid) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isInvalid) Icons.Default.Warning else Icons.Default.FlashOn,
                                contentDescription = null,
                                tint = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = if (isInvalid) {
                                    stringResource(R.string.encounter_invalid_title)
                                } else {
                                    stringResource(R.string.encounter_active_title)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Text(
                            text = timeFormatter.format(Date(encounter.discoveredAtMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }

                    Text(
                        text = stringResource(R.string.encounter_cached_key, encounter.encounterKey),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isInvalid) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                    )

                    if (isInvalid) {
                        Text(
                            text = stringResource(R.string.encounter_unavailable),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }

                    Button(
                        onClick = onEnterEncounter,
                        enabled = !isEnteringEncounter,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isEnteringEncounter) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isInvalid) {
                                stringResource(R.string.encounter_retry_enter)
                            } else {
                                stringResource(R.string.encounter_enter)
                            }
                        )
                    }
                }
            }
        }

    }
}

@Composable
private fun StatusChip(label: String) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
