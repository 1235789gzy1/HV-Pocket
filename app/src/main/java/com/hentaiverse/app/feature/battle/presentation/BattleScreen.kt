package com.hentaiverse.app.feature.battle.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.hentaiverse.app.R
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleLogEntry
import com.hentaiverse.app.feature.battle.data.BattleLogStyler
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattleNameTranslator
import com.hentaiverse.app.feature.battle.data.BattlePage
import com.hentaiverse.app.feature.battle.data.BattleVitals
import com.hentaiverse.app.feature.battle.data.MagicSchool
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.SKILL_NAMES
import com.hentaiverse.app.feature.battle.data.SKILL_SCHOOL
import com.hentaiverse.app.feature.battle.data.Spell
import com.hentaiverse.app.feature.battle.data.fullIconUrl
import com.hentaiverse.app.feature.settings.presentation.SettingsViewModel
import com.hentaiverse.app.navigation.Screen
import kotlinx.coroutines.delay

private val HP_COLOR = Color(0xFF4CAF50)
private val MP_COLOR = Color(0xFF2196F3)
private val SP_COLOR = Color(0xFFF44336)
private val OC_COLOR = Color(0xFFFFB300)
private val ELITE_GOLD = Color(0xFFFFA000)

private enum class BattleLogViewMode {
    HIDDEN,
    COMPACT,
    EXPANDED,
}

/** 顶部玩家状态条：斗气小黄点 + HP/MP/SP 数值 + 进度条 + 实时速率 + 刷新/退出测试按钮。 */
@Composable
private fun PlayerStatusBar(
    vitals: BattleVitals?,
    playerEffects: List<BattleEffect>,
    buffDisplay: String,
    sparkTriggered: Boolean,
    actionsPerSecond: Float,
    isRefreshing: Boolean,
    isDebugTest: Boolean,
    onRefresh: () -> Unit,
    onExitDebug: () -> Unit,
) {
    if (vitals == null) return
    val statusBg = if (sparkTriggered) {
        Color(0xFFC2185B).copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        color = statusBg,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            if (isDebugTest) {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "🛠️ ${stringResource(R.string.battle_debug_banner)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        TextButton(
                            onClick = onExitDebug,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.battle_debug_exit), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OverchargeDotsRow(
                        orbs = vitals.overchargeOrbs,
                        percent = vitals.overchargePercent,
                        spiritActive = vitals.spiritStanceActive,
                    )
                    VitalRow(label = "HP", value = vitals.hp, percent = vitals.hpPercent, color = HP_COLOR)
                    VitalRow(label = "MP", value = vitals.mp, percent = vitals.mpPercent, color = MP_COLOR)
                    VitalRow(label = "SP", value = vitals.sp, percent = vitals.spPercent, color = SP_COLOR)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.battle_action_rate_value, actionsPerSecond),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (actionsPerSecond >= 3f) HP_COLOR else MP_COLOR,
                        )
                        Text(
                            text = stringResource(R.string.battle_action_rate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!isDebugTest) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier.size(32.dp),
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.common_refresh),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            if (playerEffects.isNotEmpty()) {
                PlayerEffectsBar(effects = playerEffects, display = buffDisplay)
            }
        }
    }
}

/** 玩家自身状态栏（#pane_effects）：横向可滚动，展示图标、名称与剩余回合数。 */
@Composable
private fun PlayerEffectsBar(
    effects: List<BattleEffect>,
    display: String,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        effects.forEach { effect ->
            val name = remember(effect.name, language) {
                BattleLogTranslator.displayEffectName(effect.name, language)
            }
            val isChanneling = effect.iconUrl.contains("channeling", ignoreCase = true) ||
                effect.name.equals("Channeling", ignoreCase = true)
            val isFallenShield = effect.iconUrl.contains("fallenshield", ignoreCase = true)
            val isExpiring = !isChanneling && effect.durationTurns != null && effect.durationTurns in 1..2
            val bgColor = when {
                isFallenShield -> Color(0xFFD81B60).copy(alpha = 0.22f)
                isChanneling -> Color(0xFF00ACC1).copy(alpha = 0.22f)
                isExpiring -> Color(0xFFE65100).copy(alpha = 0.20f)
                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            }
            val borderColor = when {
                isFallenShield -> Color(0xFFD81B60)
                isChanneling -> Color(0xFF00ACC1)
                isExpiring -> Color(0xFFE65100)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
            val durSuffix = buildString {
                effect.durationTurns?.let { append("${it}T") }
                if (effect.stacks != null && effect.stacks > 1) {
                    if (isNotEmpty()) append(" ")
                    append("×${effect.stacks}")
                }
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = bgColor,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (display != "text") {
                        EffectIcon(effect.iconUrl, name)
                    }
                    if (display == "text" || display == "both") {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    if (durSuffix.isNotBlank()) {
                        Text(
                            text = durSuffix,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isFallenShield -> Color(0xFFD81B60)
                                isExpiring -> Color(0xFFE65100)
                                isChanneling -> Color(0xFF00838F)
                                else -> MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 血条上方的斗气小黄点（共 10 颗 = 250%，4 颗 / 100% 起可开启灵动架势）。 */
@Composable
private fun OverchargeDotsRow(
    orbs: Float,
    percent: Int,
    spiritActive: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "OC",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = OC_COLOR,
            modifier = Modifier.width(22.dp),
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (idx in 0 until 10) {
                val fillFraction = (orbs - idx).coerceIn(0f, 1f)
                val dotColor = when {
                    fillFraction >= 0.99f -> OC_COLOR
                    fillFraction > 0.05f -> OC_COLOR.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                }
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .background(dotColor, CircleShape)
                )
            }
            if (spiritActive) {
                Spacer(Modifier.width(4.dp))
                Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.22f)) {
                    Text(
                        text = stringResource(R.string.battle_action_spirit_on),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = OC_COLOR,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            } else if (percent >= 100) {
                Spacer(Modifier.width(4.dp))
                Surface(shape = RoundedCornerShape(4.dp), color = OC_COLOR.copy(alpha = 0.16f)) {
                    Text(
                        text = stringResource(R.string.battle_oc_ready),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = OC_COLOR,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = OC_COLOR,
            modifier = Modifier.width(58.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun VitalRow(label: String, value: String, percent: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.width(22.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .background(color.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(4.dp)),
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.width(58.dp),
            textAlign = TextAlign.End,
        )
    }
}

/**
 * 战斗页面（强制锁定）。以战斗为核心：
 *  - 敌人最优先（可滚动，血条/蓝条/红条 + 状态效果，效果显示方式可在设置中配置）
 *  - 快捷技能两行图标，选中后点击敌人释放
 *  - 技能 / 物品作为独立子面板
 *  - 实际战斗动作通过 POST /json 提交
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleScreen(
    navController: NavController,
    isDebugTest: Boolean = false,
    viewModel: BattleViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val itemPriceSnapshot by viewModel.itemPriceSnapshot.collectAsStateWithLifecycle()
    val prefs by settingsViewModel.prefs.collectAsStateWithLifecycle()
    val buffDisplay = prefs.battleBuffDisplay

    var selectedSkill by remember { mutableStateOf<QuickSkill?>(null) }
    var selectedAction by remember { mutableStateOf<String?>(null) }
    var showSkillPanel by remember { mutableStateOf(false) }
    var showItemPanel by remember { mutableStateOf(false) }
    var logMode by rememberSaveable { mutableStateOf(BattleLogViewMode.COMPACT) }

    BackHandler(enabled = !isDebugTest) { /* 真实战斗中不可退出 */ }

    LaunchedEffect(uiState.isFinished, isDebugTest) {
        if (!isDebugTest && uiState.isFinished) {
            navController.navigate(Screen.MainGraph.route) {
                popUpTo(Screen.Battle.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(isDebugTest) {
        if (isDebugTest) {
            viewModel.startDebugTestMode()
        } else {
            while (true) {
                viewModel.fetchBattle()
                delay(BattleViewModel.BATTLE_POLL_INTERVAL_MS)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                PlayerStatusBar(
                    vitals = uiState.page?.vitals,
                    playerEffects = uiState.page?.playerEffects.orEmpty(),
                    buffDisplay = buffDisplay,
                    sparkTriggered = uiState.page?.sparkTriggered == true,
                    actionsPerSecond = uiState.actionsPerSecond,
                    isRefreshing = uiState.isLoading,
                    isDebugTest = isDebugTest,
                    onRefresh = { viewModel.fetchBattle() },
                    onExitDebug = { navController.popBackStack() },
                )
            },
        ) { innerPadding ->
            val page = uiState.page
            when {
                uiState.isLoading && page == null -> {
                    Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                page == null -> {
                    Box(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(uiState.message?.localizedText() ?: stringResource(R.string.common_loading), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { viewModel.fetchBattle() }) { Text(stringResource(R.string.common_retry)) }
                        }
                    }
                }

                else -> {
                    BattleLayout(
                        page = page,
                        log = uiState.log,
                        logMode = logMode,
                        onLogModeChange = { logMode = it },
                        buffDisplay = buffDisplay,
                        selectedAction = selectedAction,
                        selectedSkill = selectedSkill,
                        modifier = Modifier.padding(innerPadding),
                        onEnemyClick = { enemy ->
                            val skill = selectedSkill
                            when {
                                skill != null -> {
                                    if (page.quickSkills.none { it.skillId == skill.skillId && !it.isAvailable }) {
                                        viewModel.castSkill(skill, enemy)
                                    }
                                    selectedSkill = null
                                }
                                selectedAction == "attack" -> {
                                    viewModel.attack(enemy)
                                    selectedAction = null
                                }
                            }
                        },
                        onSkillSelect = { skill ->
                            if (selectedSkill?.skillId == skill.skillId && skill.isFriendly) {
                                viewModel.castSkill(skill, null)
                                selectedSkill = null
                            } else {
                                selectedSkill = if (selectedSkill?.skillId == skill.skillId) null else skill
                            }
                            selectedAction = null
                            showSkillPanel = false
                        },
                        onCastFriendlySelf = {
                            val skill = selectedSkill
                            if (skill != null && skill.isFriendly) {
                                viewModel.castSkill(skill, null)
                                selectedSkill = null
                            }
                        },
                        onAction = { action ->
                            selectedSkill = null
                            when (action) {
                                "attack" -> selectedAction = if (selectedAction == "attack") null else "attack"
                                "skill" -> showSkillPanel = true
                                "items" -> showItemPanel = true
                                else -> viewModel.doAction(action)
                            }
                        },
                    )
                }
            }
        }

        if (uiState.settlement == null && !uiState.canAdvanceRound && !uiState.isRiddle && showSkillPanel) {
            val quickIconById = uiState.page?.quickSkills.orEmpty()
                .filter { it.skillId > 0 && it.iconUrl.isNotBlank() }
                .associate { it.skillId to it.iconUrl }
            SkillbookPanel(
                spells = uiState.page?.spells.orEmpty(),
                quickIconById = quickIconById,
                onDismiss = { showSkillPanel = false },
                onSelect = { skillId, name, iconUrl, school ->
                    selectedSkill = QuickSkill(
                        skillId = skillId,
                        name = name,
                        iconUrl = iconUrl,
                        isFriendly = school == MagicSchool.CURATIVE || school == MagicSchool.SUPPORT,
                    )
                    selectedAction = null
                    showSkillPanel = false
                },
            )
        }

        if (uiState.settlement == null && !uiState.canAdvanceRound && !uiState.isRiddle && showItemPanel) {
            ItemPanel(
                items = uiState.page?.items.orEmpty(),
                onDismiss = { showItemPanel = false },
                onUse = { item ->
                    viewModel.useItem(item)
                    showItemPanel = false
                },
            )
        }

        when {
            uiState.isFinished -> Unit
            uiState.settlement != null -> BattleSettlementDialog(
                stats = uiState.settlement ?: return@Box,
                itemPrices = itemPriceSnapshot.prices,
                onConfirm = viewModel::confirmSettlement,
            )
            uiState.canAdvanceRound -> {
                LaunchedEffect(uiState.canAdvanceRound) {
                    selectedSkill = null
                    selectedAction = null
                    showSkillPanel = false
                    showItemPanel = false
                    viewModel.advanceRound()
                }
            }
            uiState.showSparkAlert && uiState.page != null -> {
                val curPage = uiState.page!!
                val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
                // 优先级从低到高：生命药水 -> 生命秘药 -> 终极秘药（按携带情况与冷却状态筛选）
                val healItemPriority = listOf("Health Potion", "Health Elixir", "Last Elixir")
                val carriedHealItems = healItemPriority.mapNotNull { targetName ->
                    curPage.items.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
                }
                val bestHealSkill = listOf(313, 311).firstNotNullOfOrNull { id ->
                    curPage.quickSkills.firstOrNull { it.skillId == id && it.isAvailable }
                        ?: curPage.spells.firstOrNull { it.skillId == id }?.let { sp ->
                            QuickSkill(skillId = sp.skillId, name = sp.name, iconUrl = sp.iconUrl, isFriendly = true, isAvailable = true)
                        }
                }
                AlertDialog(
                    onDismissRequest = { /* 强制弹窗：不可点击外部或返回键误关 */ },
                    properties = DialogProperties(
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                    ),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    title = {
                        Text(
                            text = stringResource(R.string.battle_spark_alert_title),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.battle_spark_alert_body,
                                    curPage.vitals.hp.ifBlank { "—" },
                                    curPage.vitals.hpPercent,
                                ),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (carriedHealItems.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.battle_spark_heal_options_hint),
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                carriedHealItems.forEach { healItem ->
                                    val canUse = healItem.isAvailable && (healItem.cooldownTurns == null || healItem.cooldownTurns <= 0)
                                    val itemDisplayName = BattleNameTranslator.displayItem(healItem.name, language)
                                    val itemDesc = HvDictionary.itemDescription(healItem.name, language)
                                    val cdSuffix = healItem.cooldownTurns?.takeIf { it > 0 }?.let {
                                        " (${stringResource(R.string.battle_item_cooldown_short, it)})"
                                    }.orEmpty()
                                    Button(
                                        onClick = {
                                            viewModel.dismissSparkAlert()
                                            viewModel.useItem(healItem)
                                        },
                                        enabled = canUse,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.battle_spark_use_item, itemDisplayName) + cdSuffix,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            if (itemDesc != null) {
                                                Text(
                                                    text = itemDesc,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (canUse) {
                                                        MaterialTheme.colorScheme.onError.copy(alpha = 0.9f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.battle_spark_no_heal_items),
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (bestHealSkill != null) {
                                Button(
                                    onClick = {
                                        viewModel.dismissSparkAlert()
                                        viewModel.castSkill(bestHealSkill, null)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.battle_spark_cast_heal,
                                            BattleNameTranslator.displaySkill(bestHealSkill.name, language),
                                        ),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = viewModel::dismissSparkAlert) {
                            Text(
                                stringResource(R.string.battle_spark_dismiss),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    },
                )
            }
            uiState.isRiddle -> AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.settlement_riddle)) },
                text = { Text(stringResource(R.string.settlement_riddle_prompt)) },
                confirmButton = {
                    TextButton(onClick = viewModel::refreshAfterRiddle, enabled = !uiState.isLoading) {
                        Text(stringResource(R.string.common_refresh))
                    }
                },
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 主布局
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BattleLayout(
    page: BattlePage,
    log: List<BattleLogEntry>,
    logMode: BattleLogViewMode,
    onLogModeChange: (BattleLogViewMode) -> Unit,
    buffDisplay: String,
    selectedAction: String?,
    selectedSkill: QuickSkill?,
    onEnemyClick: (BattleEnemy) -> Unit,
    onSkillSelect: (QuickSkill) -> Unit,
    onCastFriendlySelf: () -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val aiming = selectedSkill != null || selectedAction == "attack"

    Column(modifier.fillMaxSize()) {
        if (logMode != BattleLogViewMode.EXPANDED) {
            EnemiesSection(
                page = page,
                buffDisplay = buffDisplay,
                aiming = aiming,
                showFriendlySelfAction = selectedSkill?.isFriendly == true,
                onCastFriendlySelf = onCastFriendlySelf,
                onEnemyClick = onEnemyClick,
                modifier = Modifier.weight(1f),
            )
        } else {
            // 展开日志时保留极简敌人计数条，方便随时切回战斗视野
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.battle_enemies_header, page.enemies.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { onLogModeChange(BattleLogViewMode.COMPACT) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.battle_log_compact), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        BattleLogSection(
            log = log,
            logMode = logMode,
            onLogModeChange = onLogModeChange,
            modifier = when (logMode) {
                BattleLogViewMode.HIDDEN -> Modifier.fillMaxWidth()
                BattleLogViewMode.COMPACT -> Modifier.fillMaxWidth().height(124.dp)
                BattleLogViewMode.EXPANDED -> Modifier.fillMaxWidth().weight(1f)
            },
        )

        HorizontalDivider()

        QuickSkillBar(
            skills = page.quickSkills,
            selectedSkillId = selectedSkill?.skillId,
            onSkillSelect = onSkillSelect,
        )

        ActionBar(
            selectedAction = selectedAction,
            isSkillSelected = selectedSkill != null,
            spiritStanceActive = page.vitals.spiritStanceActive,
            overchargeReady = page.vitals.overchargePercent >= 100,
            onAction = onAction,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 敌人区（核心，可滚动）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EnemiesSection(
    page: BattlePage,
    buffDisplay: String,
    aiming: Boolean,
    showFriendlySelfAction: Boolean,
    onCastFriendlySelf: () -> Unit,
    onEnemyClick: (BattleEnemy) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.battle_enemies_header, page.enemies.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showFriendlySelfAction) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable(onClick = onCastFriendlySelf),
                ) {
                    Text(
                        text = stringResource(R.string.battle_cast_self),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(page.enemies, key = { it.targetIndex }) { enemy ->
                EnemyCard(
                    enemy = enemy,
                    buffDisplay = buffDisplay,
                    clickable = aiming,
                    onClick = { onEnemyClick(enemy) },
                )
            }
        }
    }
}

@Composable
private fun EnemyCard(
    enemy: BattleEnemy,
    buffDisplay: String,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val eliteAccent = parseEliteColor(enemy.eliteColorHex) ?: ELITE_GOLD
    val cardBg = if (enemy.isElite) {
        eliteAccent.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        clickable -> MaterialTheme.colorScheme.primary
        enemy.isElite -> eliteAccent
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        tonalElevation = if (clickable) 3.dp else if (enemy.isElite) 2.dp else 1.dp,
        border = BorderStroke(if (clickable || enemy.isElite) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val slotLetter = ('A' + (enemy.targetIndex - 1).coerceIn(0, 25))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            clickable -> MaterialTheme.colorScheme.primary
                            enemy.isElite -> eliteAccent
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = slotLetter.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                clickable -> MaterialTheme.colorScheme.onPrimary
                                enemy.isElite -> Color.Black
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        enemy.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (enemy.isElite) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = eliteAccent.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, eliteAccent),
                        ) {
                            Text(
                                text = "★ ${stringResource(R.string.battle_elite_badge)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = eliteAccent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text("HP ${enemy.hp}", style = MaterialTheme.typography.labelMedium, color = HP_COLOR, fontWeight = FontWeight.Bold)
            }

            EnemyBar(enemy.hpPercent, HP_COLOR)
            EnemyBar(enemy.mpPercent, MP_COLOR)
            EnemyBar(enemy.spPercent, SP_COLOR)

            if (enemy.effects.isNotEmpty()) {
                EnemyEffects(enemy.effects, buffDisplay)
            }
        }
    }
}

private fun parseEliteColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnemyEffects(effects: List<BattleEffect>, display: String) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        effects.forEach { effect ->
            val name = remember(effect.name, language) {
                BattleLogTranslator.displayEffectName(effect.name, language)
            }
            when (display) {
                "text" -> EffectTextTag(name)
                "both" -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        EffectIcon(effect.iconUrl, name)
                        EffectTextTag(name)
                    }
                }
                else -> EffectIcon(effect.iconUrl, name)
            }
        }
    }
}

@Composable
private fun EffectIcon(iconUrl: String, name: String) {
    Box(
        modifier = Modifier.size(20.dp).background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl.isNotBlank()) {
            AsyncImage(
                model = fullIconUrl(iconUrl),
                contentDescription = name,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(name.take(1), fontSize = 10.sp, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun EffectTextTag(name: String) {
    Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun EnemyBar(value: Int, color: Color) {
    Box(
        modifier = Modifier.fillMaxWidth().height(6.dp).background(color.copy(alpha = 0.18f), RoundedCornerShape(3.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color, RoundedCornerShape(3.dp))
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 战斗日志（可隐藏 / 精简 / 展开 + 彩色动作 Emoji）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BattleLogSection(
    log: List<BattleLogEntry>,
    logMode: BattleLogViewMode,
    onLogModeChange: (BattleLogViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Surface(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "📜 ${stringResource(R.string.battle_log_title)} (${log.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LogModePill(
                        label = stringResource(R.string.battle_log_hide),
                        selected = logMode == BattleLogViewMode.HIDDEN,
                        onClick = { onLogModeChange(BattleLogViewMode.HIDDEN) },
                    )
                    LogModePill(
                        label = stringResource(R.string.battle_log_compact),
                        selected = logMode == BattleLogViewMode.COMPACT,
                        onClick = { onLogModeChange(BattleLogViewMode.COMPACT) },
                    )
                    LogModePill(
                        label = stringResource(R.string.battle_log_expand),
                        selected = logMode == BattleLogViewMode.EXPANDED,
                        onClick = { onLogModeChange(BattleLogViewMode.EXPANDED) },
                    )
                }
            }

            if (logMode != BattleLogViewMode.HIDDEN) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp), thickness = 0.5.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(log.asReversed()) { entry ->
                        val text = remember(entry.raw, language) {
                            BattleLogTranslator.displayText(entry.raw, language)
                        }
                        val styled = remember(entry.raw) {
                            BattleLogStyler.style(entry.raw)
                        }
                        val accentColor = if (isDark) styled.accentColorDark else styled.accentColorLight
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = styled.emoji,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (styled.isBold) FontWeight.SemiBold else FontWeight.Normal,
                                color = accentColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 快捷技能（最多 16 槽：紧凑两行等宽网格，适合快节奏单指点按）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun QuickSkillBar(
    skills: List<QuickSkill>,
    selectedSkillId: Int?,
    onSkillSelect: (QuickSkill) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (skills.isEmpty()) {
            Text(
                stringResource(R.string.battle_quick_skills_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(4.dp),
            )
            return
        }

        val visibleSkills = skills.take(16)
        val rows = if (visibleSkills.size <= 8) {
            listOf(visibleSkills)
        } else {
            val splitAt = (visibleSkills.size + 1) / 2
            listOf(visibleSkills.take(splitAt), visibleSkills.drop(splitAt))
        }
        val columns = rows.maxOf { it.size }.coerceAtLeast(1)

        rows.forEach { rowSkills ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rowSkills.forEach { skill ->
                    QuickSkillCell(
                        skill = skill,
                        selected = skill.isAvailable && skill.skillId == selectedSkillId,
                        language = language,
                        onClick = { onSkillSelect(skill) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat((columns - rowSkills.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickSkillCell(
    skill: QuickSkill,
    selected: Boolean,
    language: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = BattleNameTranslator.displaySkill(skill.name, language)
    val cooldown = skill.cooldownTurns
    val cooldownLabel = cooldown?.let { pluralStringResource(R.plurals.battle_cooldown_turns, it, it) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .clickable(enabled = skill.isAvailable, onClick = onClick)
            .semantics { if (cooldownLabel != null) stateDescription = cooldownLabel },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(30.dp).background(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    RoundedCornerShape(6.dp),
                ),
                contentAlignment = Alignment.Center,
            ) {
                val iconAlpha = if (skill.isAvailable) 1f else 0.42f
                if (skill.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = fullIconUrl(skill.iconUrl),
                        contentDescription = label,
                        modifier = Modifier.size(30.dp).alpha(iconAlpha),
                    )
                } else {
                    Text(
                        label.take(2),
                        modifier = Modifier.alpha(iconAlpha),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (skill.hotkey.isNotBlank()) {
                    Text(
                        text = skill.hotkey.uppercase(),
                        modifier = Modifier.align(Alignment.TopStart)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 2.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp,
                    )
                }
                if (cooldown != null && cooldown > 0) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cooldown.toString(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 底部动作栏
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ActionBar(
    selectedAction: String?,
    isSkillSelected: Boolean,
    spiritStanceActive: Boolean,
    overchargeReady: Boolean,
    onAction: (String) -> Unit,
) {
    val actions = listOf(
        "attack" to R.string.battle_action_attack,
        "skill" to R.string.battle_action_skill,
        "items" to R.string.battle_action_items,
        "spirit" to R.string.battle_action_spirit,
        "defend" to R.string.battle_action_defend,
        "focus" to R.string.battle_action_focus,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        actions.forEach { (key, labelId) ->
            val isSpirit = key == "spirit"
            val active = (key == selectedAction) || (key == "skill" && isSkillSelected) || (isSpirit && spiritStanceActive)
            val bgColor = when {
                isSpirit && spiritStanceActive -> OC_COLOR.copy(alpha = 0.28f)
                isSpirit && overchargeReady -> OC_COLOR.copy(alpha = 0.12f)
                active -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val border = when {
                isSpirit && spiritStanceActive -> BorderStroke(1.5.dp, OC_COLOR)
                isSpirit && overchargeReady -> BorderStroke(1.dp, OC_COLOR.copy(alpha = 0.7f))
                active -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                else -> null
            }
            val textColor = when {
                isSpirit && spiritStanceActive -> OC_COLOR
                active -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val labelText = if (isSpirit && spiritStanceActive) {
                stringResource(R.string.battle_action_spirit_on)
            } else {
                stringResource(labelId)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = bgColor,
                border = border,
                modifier = Modifier.weight(if (isSpirit) 1.35f else 1f).padding(horizontal = 2.dp).clickable { onAction(key) },
            ) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(
                        labelText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 技能面板（Skillbook）
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SkillbookPanel(
    spells: List<Spell>,
    quickIconById: Map<Int, String>,
    onDismiss: () -> Unit,
    onSelect: (skillId: Int, name: String, iconUrl: String, school: MagicSchool) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.battle_skillbook_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
            HorizontalDivider()

            // 优先用战斗页解析的法术（含图标），并用快捷栏图标补全
            val source = if (spells.isNotEmpty()) {
                spells.map { sp ->
                    if (sp.iconUrl.isBlank()) sp.copy(iconUrl = quickIconById[sp.skillId].orEmpty()) else sp
                }
            } else {
                SKILL_NAMES.map { (id, name) ->
                    Spell(
                        skillId = id,
                        name = name,
                        iconUrl = quickIconById[id].orEmpty(),
                        school = SKILL_SCHOOL[id] ?: MagicSchool.OTHER,
                    )
                }
            }

            val groups = listOf(
                R.string.battle_school_damage to MagicSchool.DAMAGE,
                R.string.battle_school_debuff to MagicSchool.DEBUFF,
                R.string.battle_school_curative to MagicSchool.CURATIVE,
                R.string.battle_school_support to MagicSchool.SUPPORT,
                R.string.battle_school_other to MagicSchool.OTHER,
            )

            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                groups.forEach { (labelId, school) ->
                    val groupSpells = source.filter { it.school == school }
                    if (groupSpells.isNotEmpty()) {
                        item {
                            Text(stringResource(labelId), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        }
                        items(groupSpells) { spell ->
                            val label = BattleNameTranslator.displaySkill(spell.name, language)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                    .clickable { onSelect(spell.skillId, spell.name, spell.iconUrl, spell.school) },
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                        if (spell.iconUrl.isNotBlank()) {
                                            AsyncImage(model = fullIconUrl(spell.iconUrl), contentDescription = label, modifier = Modifier.size(28.dp))
                                        } else {
                                            Text(label.take(1), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                                    Text("#${spell.skillId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 物品面板
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ItemPanel(
    items: List<BattleItem>,
    onDismiss: () -> Unit,
    onUse: (BattleItem) -> Unit,
) {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.battle_action_items), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
            }
            HorizontalDivider()

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.battle_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(items) { item ->
                        val label = BattleNameTranslator.displayItem(item.name, language)
                        val desc = HvDictionary.itemDescription(item.name, language)
                        val cd = item.cooldownTurns?.takeIf { it > 0 }
                        val enabled = item.isAvailable
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clickable(enabled = enabled) { onUse(item) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
                                        .alpha(if (enabled) 1f else 0.45f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(label.take(1), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Column(
                                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (desc != null) {
                                        Text(
                                            desc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (cd != null) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.battle_item_cooldown_short, cd),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    } else if (!enabled) {
                                        Text(
                                            text = "CD",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    if (item.isScroll) {
                                        Text(
                                            stringResource(R.string.battle_item_scroll),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
