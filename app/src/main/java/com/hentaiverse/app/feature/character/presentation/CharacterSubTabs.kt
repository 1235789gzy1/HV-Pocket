package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.LocalUiLayoutConfig
import com.hentaiverse.app.core.data.preferences.UiLayoutConfig
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.navigation.Screen

private val CHARACTER_LOGICAL_KEYS = listOf(
    UiLayoutConfig.CHAR_STATS,
    UiLayoutConfig.CHAR_EQUIPMENT,
    UiLayoutConfig.CHAR_ABILITIES,
    UiLayoutConfig.CHAR_TRAINING,
    UiLayoutConfig.CHAR_INVENTORY,
    UiLayoutConfig.CHAR_HATH_PERKS,
    UiLayoutConfig.CHAR_SETTINGS,
)

/**
 * CHARACTER 二级菜单（遵循「设置 → 自定义界面」持久化的排序）。
 * [selectedLogicalIndex] 为各子页固定逻辑索引（0=属性..6=游戏设置），组件内部自动映射显示位置。
 */
@Composable
internal fun CharacterSubTabRow(
    navController: NavController,
    selectedLogicalIndex: Int,
) {
    // 横屏双列模式下，二级标签卡由 NavHost 侧边栏统一展示，不再占用顶部高度
    if (com.hentaiverse.app.core.ui.layout.LocalIsLandscape.current) return
    val layout = LocalUiLayoutConfig.current
    val orderedKeys = layout.normalizedCharacterTabs()
    val currentKey = CHARACTER_LOGICAL_KEYS.getOrElse(selectedLogicalIndex) { UiLayoutConfig.CHAR_STATS }
    val displaySelectedIdx = orderedKeys.indexOf(currentKey).coerceAtLeast(0)
    val labels = orderedKeys.map { key ->
        when (key) {
            UiLayoutConfig.CHAR_STATS -> stringResource(R.string.character_tab_stats)
            UiLayoutConfig.CHAR_EQUIPMENT -> stringResource(R.string.character_tab_equipment)
            UiLayoutConfig.CHAR_ABILITIES -> stringResource(R.string.character_tab_abilities)
            UiLayoutConfig.CHAR_TRAINING -> stringResource(R.string.character_tab_training)
            UiLayoutConfig.CHAR_INVENTORY -> stringResource(R.string.character_tab_inventory)
            UiLayoutConfig.CHAR_HATH_PERKS -> stringResource(R.string.character_tab_hath_perks)
            UiLayoutConfig.CHAR_SETTINGS -> stringResource(R.string.character_tab_settings)
            else -> key
        }
    }
    HvSubTabRow(
        tabs = labels,
        selectedIndex = displaySelectedIdx,
        onTabSelected = { displayIdx ->
            val targetKey = orderedKeys.getOrNull(displayIdx) ?: return@HvSubTabRow
            val logicalIdx = CHARACTER_LOGICAL_KEYS.indexOf(targetKey)
            if (logicalIdx >= 0) navToCharacter(navController, logicalIdx)
        },
        scrollable = true,
    )
}

/** CHARACTER 子页共用副标签（保留兼容） */
@Composable
internal fun characterSubTabs(): List<String> = listOf(
    stringResource(R.string.character_tab_stats), stringResource(R.string.character_tab_equipment),
    stringResource(R.string.character_tab_abilities), stringResource(R.string.character_tab_training),
    stringResource(R.string.character_tab_inventory), stringResource(R.string.character_tab_hath_perks),
    stringResource(R.string.character_tab_settings),
)

internal fun navToCharacter(navController: NavController, index: Int) {
    val route = when (index) {
        0 -> Screen.CharacterStats.route
        1 -> Screen.CharacterEquipment.route
        2 -> Screen.CharacterAbilities.route
        3 -> Screen.CharacterTraining.route
        4 -> Screen.CharacterInventory.route
        5 -> Screen.CharacterHathPerks.route
        6 -> Screen.CharacterSettings.route
        else -> return
    }
    if (navController.currentDestination?.route == route) return
    if (index == 0) {
        if (!navController.popBackStack(Screen.CharacterStats.route, inclusive = false)) {
            navController.navigate(Screen.CharacterStats.route) {
                popUpTo(Screen.CharacterStats.route) { inclusive = false }
                launchSingleTop = true
            }
        }
    } else {
        navController.navigate(route) {
            popUpTo(Screen.CharacterStats.route) { inclusive = false }
            launchSingleTop = true
        }
    }
}
