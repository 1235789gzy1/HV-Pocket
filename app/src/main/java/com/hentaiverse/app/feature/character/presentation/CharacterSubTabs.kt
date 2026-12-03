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
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.navigation.Screen

/** CHARACTER 子页共用副标签 */
@Composable
internal fun characterSubTabs(): List<String> = listOf(
    stringResource(R.string.character_tab_stats), stringResource(R.string.character_tab_equipment),
    stringResource(R.string.character_tab_abilities), stringResource(R.string.character_tab_training),
    stringResource(R.string.character_tab_inventory), stringResource(R.string.character_tab_settings),
)

internal fun navToCharacter(navController: NavController, index: Int) {
    when (index) {
        0 -> navController.navigate(Screen.CharacterStats.route)
        1 -> navController.navigate(Screen.CharacterEquipment.route)
        2 -> navController.navigate(Screen.CharacterAbilities.route)
        3 -> navController.navigate(Screen.CharacterTraining.route)
        4 -> navController.navigate(Screen.CharacterInventory.route)
        5 -> navController.navigate(Screen.CharacterSettings.route)
    }
}
