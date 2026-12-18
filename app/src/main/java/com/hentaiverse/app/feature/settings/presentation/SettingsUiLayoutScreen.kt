package com.hentaiverse.app.feature.settings.presentation

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.UiLayoutConfig
import com.hentaiverse.app.core.data.preferences.UiLayoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsUiLayoutViewModel @Inject constructor(
    private val repository: UiLayoutRepository,
) : ViewModel() {
    val config: StateFlow<UiLayoutConfig> = repository.config.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UiLayoutConfig(),
    )

    fun setHomeModuleOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(homeModuleOrder = order) }
    }

    fun setHomeModuleVisible(key: String, visible: Boolean) = viewModelScope.launch {
        repository.updateConfig { cur ->
            val hidden = if (visible) cur.hiddenHomeModules - key else cur.hiddenHomeModules + key
            cur.copy(hiddenHomeModules = hidden)
        }
    }

    fun setCharacterTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(characterTabOrder = order) }
    }

    fun setBazaarTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(bazaarTabOrder = order) }
    }

    fun setBattleTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(battleTabOrder = order) }
    }

    fun setArmoryTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(armoryTabOrder = order) }
    }

    fun setMarketTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(marketTabOrder = order) }
    }

    fun setMailTabOrder(order: List<String>) = viewModelScope.launch {
        repository.updateConfig { it.copy(mailTabOrder = order) }
    }

    fun resetAll() = viewModelScope.launch {
        repository.resetAll()
    }
}

/**
 * 设置 → 自定义界面：
 * - 首页模块排序与开关（顶部状态栏固定不可关闭）
 * - 二级菜单排序（角色 / 市场 / 战斗子标签；底栏一级菜单固定不动）
 * - 三级菜单排序（军械库 / 交易市场 / 莫古力邮局子标签）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsUiLayoutScreen(
    navController: NavController,
    viewModel: SettingsUiLayoutViewModel = hiltViewModel(),
) {
    val savedConfig by viewModel.config.collectAsStateWithLifecycle()
    val isIsekai = com.hentaiverse.app.core.data.preferences.LocalIsIsekai.current
    val config = (if (savedConfig.isIsekaiLayout == isIsekai) savedConfig else UiLayoutConfig())
        .forWorld(isIsekai)
    var activeTab by remember { mutableIntStateOf(0) } // 0=首页模块, 1=二级菜单, 2=三级菜单
    var showResetConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 48.dp,
                title = {
                    Text(
                        stringResource(
                            if (isIsekai) R.string.ui_layout_title_isekai
                            else R.string.ui_layout_title_persistent,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { showResetConfirm = true }) {
                        Icon(Icons.Default.RestartAlt, contentDescription = stringResource(R.string.ui_layout_reset_desc))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text(stringResource(R.string.ui_layout_tab_home)) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text(stringResource(R.string.ui_layout_tab_sub)) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text(stringResource(R.string.ui_layout_tab_third)) },
                    modifier = Modifier.weight(1f),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (activeTab) {
                    0 -> {
                        item(key = "home_hint") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_layout_home_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        item(key = "home_modules_card") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_tab_home),
                                items = config.availableHomeModules(isIsekai),
                                labelProvider = { homeModuleLabel(it) },
                                onReorder = { viewModel.setHomeModuleOrder(it) },
                                visibilityChecker = { it !in config.hiddenHomeModules },
                                onToggleVisibility = { k, v -> viewModel.setHomeModuleVisible(k, v) },
                            )
                        }
                    }

                    1 -> {
                        item(key = "l2_hint") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_layout_sub_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        item(key = "char_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_sub_character),
                                items = config.normalizedCharacterTabs(),
                                labelProvider = { characterTabLabel(it) },
                                onReorder = { viewModel.setCharacterTabOrder(it) },
                            )
                        }
                        item(key = "bazaar_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_sub_bazaar),
                                items = config.normalizedBazaarTabs(),
                                labelProvider = { bazaarTabLabel(it) },
                                onReorder = { viewModel.setBazaarTabOrder(it) },
                            )
                        }
                        item(key = "battle_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_sub_battle),
                                items = config.normalizedBattleTabs(),
                                labelProvider = { battleTabLabel(it) },
                                onReorder = { viewModel.setBattleTabOrder(it) },
                            )
                        }
                    }

                    2 -> {
                        item(key = "l3_hint") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_layout_third_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        item(key = "armory_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_third_armory),
                                items = config.normalizedArmoryTabs(),
                                labelProvider = { armoryTabLabel(it) },
                                onReorder = { viewModel.setArmoryTabOrder(it) },
                            )
                        }
                        item(key = "market_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_third_market),
                                items = config.normalizedMarketTabs(),
                                labelProvider = { marketTabLabel(it) },
                                onReorder = { viewModel.setMarketTabOrder(it) },
                            )
                        }
                        item(key = "mail_tabs") {
                            ReorderableSectionCard(
                                title = stringResource(R.string.ui_layout_third_mail),
                                items = config.normalizedMailTabs(),
                                labelProvider = { mailTabLabel(it) },
                                onReorder = { viewModel.setMailTabOrder(it) },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.ui_layout_reset_dialog_title)) },
            text = { Text(stringResource(R.string.ui_layout_reset_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetAll()
                    },
                ) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun ReorderableSectionCard(
    title: String,
    items: List<String>,
    labelProvider: @Composable (String) -> String,
    onReorder: (List<String>) -> Unit,
    visibilityChecker: ((String) -> Boolean)? = null,
    onToggleVisibility: ((String, Boolean) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 48.dp.toPx() }
    val isIsekai = com.hentaiverse.app.core.data.preferences.LocalIsIsekai.current
    var localOrder by remember(isIsekai) { mutableStateOf(items) }
    var draggingKey by remember(isIsekai) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(isIsekai) { mutableFloatStateOf(0f) }

    LaunchedEffect(items) {
        if (draggingKey == null) {
            localOrder = items
        }
    }

    val latestOnReorder by rememberUpdatedState(onReorder)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            localOrder.forEachIndexed { idx, itemKey ->
                key(itemKey) {
                    val isDragging = draggingKey == itemKey
                    val label = labelProvider(itemKey)
                    val isVisible = visibilityChecker?.invoke(itemKey) ?: true

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDragging) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        tonalElevation = if (isDragging) 4.dp else 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                            .pointerInput(itemKey) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingKey = itemKey
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val curIdx = localOrder.indexOf(itemKey)
                                        if (curIdx >= 0) {
                                            if (dragOffsetY > rowHeightPx * 0.65f && curIdx < localOrder.lastIndex) {
                                                val next = localOrder.toMutableList()
                                                next.removeAt(curIdx)
                                                next.add(curIdx + 1, itemKey)
                                                localOrder = next
                                                dragOffsetY -= rowHeightPx
                                            } else if (dragOffsetY < -rowHeightPx * 0.65f && curIdx > 0) {
                                                val next = localOrder.toMutableList()
                                                next.removeAt(curIdx)
                                                next.add(curIdx - 1, itemKey)
                                                localOrder = next
                                                dragOffsetY += rowHeightPx
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        val finalOrder = localOrder
                                        draggingKey = null
                                        dragOffsetY = 0f
                                        latestOnReorder(finalOrder)
                                    },
                                    onDragCancel = {
                                        draggingKey = null
                                        dragOffsetY = 0f
                                        localOrder = items
                                    },
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragHandle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val next = localOrder.toMutableList()
                                        next.removeAt(idx)
                                        next.add(idx - 1, itemKey)
                                        localOrder = next
                                        onReorder(next)
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (idx < localOrder.lastIndex) {
                                        val next = localOrder.toMutableList()
                                        next.removeAt(idx)
                                        next.add(idx + 1, itemKey)
                                        localOrder = next
                                        onReorder(next)
                                    }
                                },
                                enabled = idx < localOrder.lastIndex,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            if (onToggleVisibility != null) {
                                Switch(
                                    checked = isVisible,
                                    onCheckedChange = { onToggleVisibility(itemKey, it) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun homeModuleLabel(key: String): String = when (key) {
    UiLayoutConfig.HOME_NEWS_ENCOUNTER -> stringResource(R.string.ui_layout_mod_news)
    UiLayoutConfig.HOME_CURRENCIES -> stringResource(R.string.ui_layout_mod_currencies)
    UiLayoutConfig.HOME_LOTTERIES -> stringResource(R.string.ui_layout_mod_lotteries)
    UiLayoutConfig.HOME_PERSONA -> stringResource(R.string.ui_layout_mod_persona)
    UiLayoutConfig.HOME_ATTRIBUTES -> stringResource(R.string.ui_layout_mod_attributes)
    UiLayoutConfig.HOME_PROFICIENCIES -> stringResource(R.string.ui_layout_mod_proficiencies)
    UiLayoutConfig.HOME_COMBAT_STATS -> stringResource(R.string.ui_layout_mod_combat_stats)
    else -> key
}

@Composable
private fun characterTabLabel(key: String): String = when (key) {
    UiLayoutConfig.CHAR_STATS -> stringResource(R.string.character_tab_stats)
    UiLayoutConfig.CHAR_EQUIPMENT -> stringResource(R.string.character_tab_equipment)
    UiLayoutConfig.CHAR_ABILITIES -> stringResource(R.string.character_tab_abilities)
    UiLayoutConfig.CHAR_TRAINING -> stringResource(R.string.character_tab_training)
    UiLayoutConfig.CHAR_INVENTORY -> stringResource(R.string.character_tab_inventory)
    UiLayoutConfig.CHAR_HATH_PERKS -> stringResource(R.string.character_tab_hath_perks)
    UiLayoutConfig.CHAR_SETTINGS -> stringResource(R.string.character_tab_settings)
    else -> key
}

@Composable
private fun bazaarTabLabel(key: String): String = when (key) {
    UiLayoutConfig.BAZAAR_MONSTER_LAB -> stringResource(R.string.bazaar_tab_monsterlab)
    UiLayoutConfig.BAZAAR_ITEM_SHOP -> stringResource(R.string.bazaar_tab_itemshop)
    UiLayoutConfig.BAZAAR_SHRINE -> stringResource(R.string.bazaar_tab_shrine)
    UiLayoutConfig.BAZAAR_MARKET -> stringResource(R.string.bazaar_tab_market)
    UiLayoutConfig.BAZAAR_ARMORY -> stringResource(R.string.bazaar_tab_armory)
    UiLayoutConfig.BAZAAR_MAIL -> stringResource(R.string.bazaar_tab_mail)
    UiLayoutConfig.BAZAAR_LOTTERY -> stringResource(R.string.bazaar_tab_lottery)
    UiLayoutConfig.BAZAAR_EXCHANGE -> stringResource(R.string.bazaar_tab_exchange)
    else -> key
}

@Composable
private fun battleTabLabel(key: String): String = when (key) {
    UiLayoutConfig.BATTLE_ARENA -> stringResource(R.string.battle_tab_arena)
    UiLayoutConfig.BATTLE_TOWER -> stringResource(R.string.battle_tab_tower)
    UiLayoutConfig.BATTLE_ROB -> stringResource(R.string.battle_tab_rob)
    UiLayoutConfig.BATTLE_GRINDFEST -> stringResource(R.string.battle_tab_grindfest)
    UiLayoutConfig.BATTLE_ITEM_WORLD -> stringResource(R.string.battle_tab_itemworld)
    else -> key
}

@Composable
private fun armoryTabLabel(key: String): String = when (key) {
    "organize" -> stringResource(R.string.armory_organize)
    "modify" -> stringResource(R.string.armory_modify)
    "repair" -> stringResource(R.string.armory_repair)
    "soulbind" -> stringResource(R.string.armory_soulbind)
    "purchase" -> stringResource(R.string.armory_purchase)
    "sell" -> stringResource(R.string.armory_sell)
    "salvage" -> stringResource(R.string.armory_salvage)
    else -> key
}

@Composable
private fun marketTabLabel(key: String): String = when (key) {
    "browse" -> stringResource(R.string.market_browse)
    "buy_orders" -> stringResource(R.string.market_buy_orders)
    "sell_orders" -> stringResource(R.string.market_sell_orders)
    "account_log" -> stringResource(R.string.market_account_log)
    "trade_log" -> stringResource(R.string.market_trade_log)
    else -> key
}

@Composable
private fun mailTabLabel(key: String): String = when (key) {
    "inbox" -> stringResource(R.string.mail_inbox)
    "write" -> stringResource(R.string.mail_write)
    "read" -> stringResource(R.string.mail_read)
    "sent" -> stringResource(R.string.mail_sent)
    else -> key
}
