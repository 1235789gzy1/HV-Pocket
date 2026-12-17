package com.hentaiverse.app.feature.character.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.layout.adaptiveItems
import com.hentaiverse.app.core.ui.components.HvSubTabRow
import com.hentaiverse.app.feature.character.data.HathPerkItem
import com.hentaiverse.app.feature.character.data.HathPerkScope
import com.hentaiverse.app.feature.character.data.HathPerksDictZh
import com.hentaiverse.app.navigation.Screen

private enum class PerkScopeFilter { ALL, HENTAIVERSE, GALLERY }
private enum class PerkOwnedFilter { ALL, OBTAINED, UNOBTAINED }

private val PERK_OWNED_BG = Color(0xFF1B5E20).copy(alpha = 0.25f)
private val PERK_OWNED_FG = Color(0xFF69F0AE)

/**
 * CHARACTER → Hath 能力 (`https://e-hentai.org/hathperks.php`)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun CharacterHathPerksScreen(
    navController: NavController,
    viewModel: HathPerksViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.language ?: "zh"
    val isLandscape = LocalIsLandscape.current
    val isZh = language.startsWith("zh", ignoreCase = true)

    var scopeFilter by rememberSaveable { mutableStateOf(PerkScopeFilter.HENTAIVERSE) }
    var ownedFilter by rememberSaveable { mutableStateOf(PerkOwnedFilter.ALL) }
    var introExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingPurchase by remember { mutableStateOf<HathPerkItem?>(null) }

    val page = state.page
    val filteredPerks = remember(page?.perks, scopeFilter, ownedFilter) {
        page?.perks.orEmpty().filter { perk ->
            val scopeOk = when (scopeFilter) {
                PerkScopeFilter.ALL -> true
                PerkScopeFilter.HENTAIVERSE -> perk.scope == HathPerkScope.HENTAIVERSE
                PerkScopeFilter.GALLERY -> perk.scope == HathPerkScope.GALLERY
            }
            val ownedOk = when (ownedFilter) {
                PerkOwnedFilter.ALL -> true
                PerkOwnedFilter.OBTAINED -> perk.isObtained
                PerkOwnedFilter.UNOBTAINED -> !perk.isObtained
            }
            scopeOk && ownedOk
        }
    }

    Scaffold { ip ->
        Column(Modifier.fillMaxSize().padding(ip)) {
            if (state.isLoading || state.isPurchasing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            if (page == null) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_character)) },
                    actions = {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !state.isLoading && !state.isPurchasing,
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                CharacterSubTabRow(navController, selectedLogicalIndex = 5)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.isLoading) {
                        CircularProgressIndicator()
                    } else {
                        OutlinedButton(onClick = { viewModel.refresh() }) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }
                return@Column
            }

            if (!page.isLoggedIn) {
                TopAppBar(
                    expandedHeight = 44.dp,
                    title = { Text(stringResource(R.string.nav_character)) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                CharacterSubTabRow(navController, selectedLogicalIndex = 5)
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.sub_not_logged_in),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                return@Column
            }

            val totalCount = page.perks.size
            val obtainedCount = page.perks.count { it.isObtained }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 0. 顶栏与二级标签随列表自然滚出，仅保留下方筛选栏吸顶
                item(key = "top_chrome") {
                    Column(Modifier.fillMaxWidth()) {
                        TopAppBar(
                            expandedHeight = 44.dp,
                            title = { Text(stringResource(R.string.nav_character)) },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.refresh() },
                                    enabled = !state.isLoading && !state.isPurchasing,
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sub_refresh))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                        )
                        CharacterSubTabRow(navController, selectedLogicalIndex = 5)
                        state.errorMessage?.let { err ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.refresh() }) {
                                        Text(stringResource(R.string.common_retry))
                                    }
                                }
                            }
                        }
                        state.statusMessage?.let { msg ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = HathPerksDictZh.translateServerMessage(msg, language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { viewModel.dismissStatus() }) {
                                        Text(stringResource(R.string.common_close))
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. Hath 余额 & 说明卡片
                item(key = "header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = if (isZh) "当前拥有 Hath" else "Available Hath",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${state.effectiveHathDisplay} Hath",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (isZh) "已解锁 $obtainedCount / $totalCount" else "Obtained $obtainedCount / $totalCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PERK_OWNED_FG,
                                    )
                                    TextButton(
                                        onClick = { navController.navigate(Screen.BazaarCurrencyExchange.route) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            text = if (isZh) "货币交易 (Credits ↔ Hath) ↗" else "Hath Exchange ↗",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isZh) "关于 Hath 能力" else "About Hath Perks",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                IconButton(
                                    onClick = { introExpanded = !introExpanded },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        imageVector = if (introExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (introExpanded) {
                                Text(
                                    text = if (isZh) {
                                        "通过运行 Hentai@Home 客户端，您会随着时间的推移获得特殊的奖励积分，即 Hath。这是给予捐献带宽和计算机资源，帮助网站保持自由与快速的人的奖励，可以在本页面兑换 Hath 能力，以提升 E-Hentai 和 HentaiVerse 体验。\n\n" +
                                            "如果您无法运行 H@H，可以在货币交易页面使用 Credits 交换 Hath。\n\n" +
                                            "虽然用于 HentaiVerse 的 Hath Perks 不能通过其他方法获取，但关于图库的大部分 Hath Perks 还可以通过捐赠获取。如果您已经使用 Hath 购买，在达成符合条件的捐赠后将获得退款。"
                                    } else {
                                        "By running the Hentai@Home client, you will over time gain special bonus points known as Hath, which can be exchanged here for Hath Perks granting beneficial effects on E-Hentai Galleries and in the HentaiVerse."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // 2. 分类与状态筛选（吸顶常驻）
                stickyHeader(key = "filters") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = scopeFilter == PerkScopeFilter.HENTAIVERSE,
                                    onClick = { scopeFilter = PerkScopeFilter.HENTAIVERSE },
                                    label = { Text(if (isZh) "HV 游戏能力" else "HentaiVerse") },
                                )
                                FilterChip(
                                    selected = scopeFilter == PerkScopeFilter.GALLERY,
                                    onClick = { scopeFilter = PerkScopeFilter.GALLERY },
                                    label = { Text(if (isZh) "E-H 图库能力" else "Galleries") },
                                )
                                FilterChip(
                                    selected = scopeFilter == PerkScopeFilter.ALL,
                                    onClick = { scopeFilter = PerkScopeFilter.ALL },
                                    label = { Text(if (isZh) "全部" else "All") },
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = ownedFilter == PerkOwnedFilter.ALL,
                                    onClick = { ownedFilter = PerkOwnedFilter.ALL },
                                    label = { Text(if (isZh) "全部状态" else "All Status") },
                                )
                                FilterChip(
                                    selected = ownedFilter == PerkOwnedFilter.OBTAINED,
                                    onClick = { ownedFilter = PerkOwnedFilter.OBTAINED },
                                    label = { Text(if (isZh) "已获得" else "Obtained") },
                                )
                                FilterChip(
                                    selected = ownedFilter == PerkOwnedFilter.UNOBTAINED,
                                    onClick = { ownedFilter = PerkOwnedFilter.UNOBTAINED },
                                    label = { Text(if (isZh) "未获得" else "Available") },
                                )
                            }
                        }
                    }
                }

                // 3. 能力列表
                if (filteredPerks.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isZh) "当前筛选下暂无 Hath 能力" else "No Hath Perks match this filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    adaptiveItems(filteredPerks, isLandscape = isLandscape, key = { it.id }) { perk ->
                        HathPerkRowCard(
                            perk = perk,
                            language = language,
                            availableHath = state.effectiveHathNumeric,
                            isPurchasing = state.isPurchasing,
                            onRequestPurchase = { pendingPurchase = perk },
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    pendingPurchase?.let { perk ->
        val displayName = HathPerksDictZh.translateName(perk.nameEn, language)
        val costLabel = perk.costText.ifBlank { perk.costHath?.let { "$it Hath" }.orEmpty() }
        AlertDialog(
            onDismissRequest = { pendingPurchase = null },
            title = { Text(if (isZh) "确认购买 Hath 能力" else "Confirm Purchase") },
            text = {
                Text(
                    if (isZh) {
                        "确认花费 $costLabel 购买「$displayName」？"
                    } else {
                        "Purchase \"$displayName\" for $costLabel?"
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPurchase = null
                        viewModel.purchasePerk(perk)
                    },
                ) {
                    Text(if (isZh) "购买" else "Purchase")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPurchase = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun HathPerkRowCard(
    perk: HathPerkItem,
    language: String,
    availableHath: Long?,
    isPurchasing: Boolean,
    onRequestPurchase: () -> Unit,
) {
    val isZh = language.startsWith("zh", ignoreCase = true)
    val displayName = HathPerksDictZh.translateName(perk.nameEn, language)
    val displayDesc = HathPerksDictZh.translateDescription(perk.nameEn, perk.descriptionEn, language)
    val donationHint = HathPerksDictZh.translateDonationHint(perk.donationHintEn, language)
    val canAfford = perk.costHath == null || availableHath == null || availableHath >= perk.costHath

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (perk.isObtained) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (displayName != perk.nameEn) {
                        Text(
                            text = perk.nameEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (perk.isObtained) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PERK_OWNED_BG,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PERK_OWNED_FG,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isZh) "已获得" else "Obtained",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PERK_OWNED_FG,
                            )
                        }
                    }
                } else if (perk.purchaseForm != null) {
                    Button(
                        onClick = onRequestPurchase,
                        enabled = !isPurchasing && canAfford,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        val btnText = if (perk.costText.isNotBlank()) {
                            if (isZh) "购买 (${perk.costText})" else "Purchase (${perk.costText})"
                        } else {
                            if (isZh) "购买" else "Purchase"
                        }
                        Text(btnText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                } else if (perk.costText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = perk.costText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (displayDesc.isNotBlank()) {
                Text(
                    text = displayDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!donationHint.isNullOrBlank()) {
                Text(
                    text = donationHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}
