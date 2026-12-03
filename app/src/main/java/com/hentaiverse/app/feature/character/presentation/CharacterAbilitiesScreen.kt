package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.hentaiverse.app.feature.character.data.AbilityEntry
import com.hentaiverse.app.feature.character.data.AbilitySlotEntry

/** CHARACTER → 技能 (ss=ab) — 实时技能点数、装备槽与升级提交 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterAbilitiesScreen(navController: NavController) {
    val viewModel: CharacterAbilitiesViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var pendingUpgrade by remember { mutableStateOf<AbilityEntry?>(null) }
    var pendingUnlockSlot by remember { mutableStateOf<AbilitySlotEntry?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_character)) },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading && !state.isSubmitting) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            HvSubTabRow(characterSubTabs(), 2, { navToCharacter(navController, it) }, scrollable = true)
            if (state.isLoading || state.isSubmitting) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (!state.page.isLoggedIn) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.sub_not_logged_in), color = MaterialTheme.colorScheme.error)
                }
                return@Column
            }

            state.errorMessage?.let { err ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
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

            state.statusMessage?.let { msg ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            msg,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { viewModel.clearStatus() }) {
                            Text(stringResource(R.string.sub_close))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Points Header Card
                item(key = "points_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(
                                    R.string.sub_ab_points_header,
                                    state.page.abilityPoints?.toString() ?: "—",
                                    state.page.masteryPoints?.toString() ?: "—",
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                stringResource(R.string.abilities_bar_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }

                // Equipped Ability Slots
                if (state.page.slots.isNotEmpty()) {
                    item(key = "slots_header") {
                        Text(
                            stringResource(R.string.sub_ab_equipped_slots, state.page.slots.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(state.page.slots, key = { "slot_${it.slotId}" }) { slot ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${slot.group} · ${stringResource(R.string.sub_ab_slot_prefix, slot.slotId)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        when {
                                            slot.isLocked -> stringResource(R.string.sub_ab_locked)
                                            slot.isEmpty -> stringResource(R.string.sub_inv_slot_empty)
                                            else -> slot.name
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    if (slot.description.isNotBlank()) {
                                        Text(
                                            slot.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (slot.effectText.isNotBlank()) {
                                        Text(
                                            slot.effectText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (slot.isLocked) {
                                    OutlinedButton(
                                        onClick = { pendingUnlockSlot = slot },
                                        enabled = !state.isSubmitting,
                                    ) {
                                        Text(stringResource(R.string.sub_ab_unlock_slot))
                                    }
                                } else if (slot.statusText.isNotBlank()) {
                                    Text(
                                        slot.statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }
                        }
                    }
                }

                // All Abilities grouped
                if (state.page.abilities.isNotEmpty()) {
                    item(key = "abilities_header") {
                        Text(
                            stringResource(R.string.sub_ab_all_abilities, state.page.abilities.size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(state.page.abilities, key = { "ab_${it.id}_${it.name}" }) { ab ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(ab.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    if (ab.description.isNotBlank()) {
                                        Text(
                                            ab.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (ab.effectText.isNotBlank()) {
                                        Text(
                                            ab.effectText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                    if (ab.statusText.isNotBlank()) {
                                        Text(
                                            ab.statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (ab.isMaxed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (ab.canUpgrade) {
                                    Button(
                                        onClick = { pendingUpgrade = ab },
                                        enabled = !state.isSubmitting,
                                    ) {
                                        Text(stringResource(R.string.sub_ab_upgrade))
                                    }
                                } else if (ab.isMaxed) {
                                    Text(
                                        stringResource(R.string.sub_ab_maxed),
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

    pendingUpgrade?.let { ab ->
        AlertDialog(
            onDismissRequest = { pendingUpgrade = null },
            title = { Text(stringResource(R.string.sub_ab_upgrade_confirm_title)) },
            text = { Text(stringResource(R.string.sub_ab_upgrade_confirm_msg, ab.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingUpgrade = null
                        viewModel.upgradeAbility(ab.id)
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUpgrade = null }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }

    pendingUnlockSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { pendingUnlockSlot = null },
            title = { Text(stringResource(R.string.sub_ab_unlock_slot)) },
            text = { Text(stringResource(R.string.sub_ab_unlock_slot_confirm, slot.slotId)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingUnlockSlot = null
                        viewModel.unlockSlot(slot.slotId)
                    },
                ) {
                    Text(stringResource(R.string.sub_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlockSlot = null }) {
                    Text(stringResource(R.string.sub_cancel))
                }
            },
        )
    }
}
