package com.hv.pocket.feature.character.presentation

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hv.pocket.core.ui.rotation.rotateDialogWithDevice
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.hv.pocket.R
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.EquipmentTextTranslator
import com.hv.pocket.core.ui.components.EquipmentStyledName
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.feature.character.data.EquipExcellenceRating
import com.hv.pocket.feature.character.data.EquipStatDisplayMode
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentStatScaler
import com.hv.pocket.feature.character.data.ScaledStatDisplay
import com.hv.pocket.feature.character.data.StatHighlightTone
import kotlinx.coroutines.delay

/**
 * 独立装备详情页（支持 App 内跳转及外部 Deep Link `https://hentaiverse.org/equip/{eid}/{key}` 直接唤醒）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentDetailScreen(
    navController: NavController,
    viewModel: EquipmentDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language ?: "en"
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val detail = state.detail
    val equipUrl = remember(state.equipId, state.equipKey, detail) {
        val eid = detail?.equipId ?: state.equipId.takeIf { it > 0L }
        val key = detail?.equipKey?.takeIf { it.isNotBlank() } ?: state.equipKey.takeIf { it.isNotBlank() }
        if (eid != null && key != null) "https://hentaiverse.org/equip/$eid/$key" else null
    }
    var copied by remember(equipUrl) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    val shareChooserTitle = stringResource(R.string.eqa_share_url)

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.eqa_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (equipUrl != null) {
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(equipUrl))
                            copied = true
                        }) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.eqa_copy_url),
                            )
                        }
                        IconButton(onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, detail?.name.orEmpty())
                                putExtra(Intent.EXTRA_TEXT, equipUrl)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
                        }) {
                            Icon(Icons.Outlined.Share, contentDescription = shareChooserTitle)
                        }
                    }
                    if (state.equipId > 0L && state.equipKey.isNotBlank()) {
                        IconButton(onClick = { viewModel.refresh() }, enabled = !state.isLoading) {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.eqa_refresh))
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                state.isLoading && detail == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(R.string.eqa_detail_loading))
                        }
                    }
                }

                detail == null -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (state.errorMessage == "no_key") {
                                    stringResource(R.string.eqa_detail_unavailable)
                                } else {
                                    stringResource(R.string.eqa_load_failed, state.errorMessage.orEmpty())
                                },
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (state.equipId > 0L && state.equipKey.isNotBlank()) {
                                OutlinedButton(onClick = { viewModel.refresh() }) {
                                    Text(stringResource(R.string.common_retry))
                                }
                            }
                        }
                    }
                }

                else -> {
                    EquipmentDetailFullBody(
                        detail = detail,
                        language = language,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun EquipmentDetailFullBody(
    detail: EquipmentDetail,
    language: String,
    modifier: Modifier = Modifier,
) {
    val excellence = remember(detail) { EquipmentStatScaler.computeExcellenceRating(detail) }
    val avgRoll = excellence?.avgRollPercent
    val isZh = HvDictionary.isZh(language)
    val canMaxPotency = remember(detail) { EquipmentStatScaler.canMaxPotency(detail) }
    val canLv500 = remember(detail) { EquipmentStatScaler.canScaleToLevel500(detail) }
    var displayMode by remember(detail.equipId, detail.name) {
        mutableStateOf(EquipStatDisplayMode.RAW)
    }
    LaunchedEffect(canMaxPotency, canLv500) {
        if (displayMode == EquipStatDisplayMode.MAX_POTENCY && !canMaxPotency) {
            displayMode = EquipStatDisplayMode.RAW
        } else if (displayMode == EquipStatDisplayMode.LEVEL_500 && !canLv500) {
            displayMode = EquipStatDisplayMode.RAW
        }
    }

    val formattedLevelOrTier = remember(detail, displayMode, language) {
        EquipmentStatScaler.formatLevelOrTier(detail, displayMode, language)
    }
    val originLines = remember(detail.ownerOrDropInfo, language) {
        detail.ownerOrDropInfo?.let { EquipmentTextTranslator.translateOriginLines(it, language) }.orEmpty()
    }

    val isLandscape = LocalIsLandscape.current

    val overviewBlock: LazyListScope.() -> Unit = {
        // 1. 装备名称（品质徽章 + 等级徽章 + 评分徽章 + 词缀分色）
        item(key = "header_name") {
            EquipmentStyledName(
                rawName = detail.name.ifBlank { stringResource(R.string.eqa_detail_title) },
                quality = detail.quality,
                language = language,
                levelOrTier = formattedLevelOrTier,
                tradeStatus = detail.tradeStatus,
                excellenceRating = excellence,
                nameStyle = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                showEnglishSubtitle = true,
            )
        }

        // 2. HV 2026 装备综合评分卡片（底材 + 前后缀 + 品质 + Roll + 协同透明拆解）
        if (excellence != null) {
            item(key = "excellence_rating") {
                ExcellenceRatingCard(rating = excellence, isZh = isZh)
            }
        }

        // 3. 分类 / 等级 / 交易状态标签
        item(key = "meta_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (detail.category.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        label = { Text(HvDictionary.equipTerm(detail.category, language)) },
                    )
                }
                if (formattedLevelOrTier.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        label = { Text(formattedLevelOrTier) },
                    )
                }
                if (detail.tradeStatus.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        label = { Text(HvDictionary.equipTerm(detail.tradeStatus, language)) },
                    )
                }
            }
        }

        // 4. 属性视图模式切换（原始 / 基础百分比 / 满潜能 / Lv.500）
        if (avgRoll != null || canMaxPotency || canLv500) {
            item(key = "display_modes") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = displayMode == EquipStatDisplayMode.RAW,
                        onClick = { displayMode = EquipStatDisplayMode.RAW },
                        label = { Text(stringResource(R.string.eqa_mode_raw)) },
                    )
                    FilterChip(
                        selected = displayMode == EquipStatDisplayMode.PERCENTAGE,
                        onClick = { displayMode = EquipStatDisplayMode.PERCENTAGE },
                        enabled = avgRoll != null,
                        label = { Text(stringResource(R.string.eqa_mode_percent)) },
                    )
                    FilterChip(
                        selected = displayMode == EquipStatDisplayMode.MAX_POTENCY,
                        onClick = { displayMode = EquipStatDisplayMode.MAX_POTENCY },
                        enabled = canMaxPotency,
                        label = { Text(stringResource(R.string.eqa_mode_max_potency)) },
                    )
                    FilterChip(
                        selected = displayMode == EquipStatDisplayMode.LEVEL_500,
                        onClick = { displayMode = EquipStatDisplayMode.LEVEL_500 },
                        enabled = canLv500,
                        label = { Text(stringResource(R.string.eqa_mode_lv500)) },
                    )
                }
            }
        }

        // 5. 耐久 / 能量 / 负担 / 干扰
        val metaLines = listOfNotNull(detail.condition, detail.energy, detail.burden, detail.interference)
        if (metaLines.isNotEmpty()) {
            item(key = "condition_meta") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        metaLines.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                pair.forEach { entry ->
                                    Text(
                                        text = translateEquipMetaLine(entry, language),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. 装备特效与攻击类型（已完整汉化）
        if (detail.highlights.isNotEmpty()) {
            item(key = "highlights") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.eqa_detail_highlights),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    detail.highlights.forEach { line ->
                        val scaled = EquipmentStatScaler.formatHighlight(line, detail, displayMode)
                        val toneColor = equipToneColor(scaled.tone)
                        val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
                        val localizedPrimary = EquipmentTextTranslator.translateHighlight(scaled.primaryText, language)
                        val localizedSuffix = EquipmentTextTranslator.translateHighlight(scaled.suffixText, language)
                        val localizedNote = scaled.trailingNote?.let {
                            EquipmentTextTranslator.translateHighlight(it, language)
                        }
                        Text(
                            text = buildAnnotatedString {
                                append("• ")
                                if (displayMode == EquipStatDisplayMode.PERCENTAGE && scaled.deltaText == null && scaled.tone != StatHighlightTone.NEUTRAL) {
                                    withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                                        append(localizedPrimary)
                                    }
                                } else {
                                    append(localizedPrimary)
                                }
                                scaled.deltaText?.let { delta ->
                                    withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                                        append(delta)
                                    }
                                }
                                if (localizedSuffix.isNotEmpty()) {
                                    append(localizedSuffix)
                                }
                                localizedNote?.let { note ->
                                    withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Normal)) {
                                        append("  ")
                                        append(note)
                                    }
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    val statsBlock: LazyListScope.() -> Unit = {
        // 7. 战斗属性 (.ex)
        if (detail.combatStats.isNotEmpty()) {
            item(key = "combat_stats") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isLandscape) {
                        HorizontalDivider()
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = stringResource(R.string.eqa_detail_combat),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    detail.combatStats.forEach { stat ->
                        val scaled = EquipmentStatScaler.formatStat(stat, detail, displayMode)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(stat.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            EquipScaledValueText(scaled = scaled, mode = displayMode, language = language)
                        }
                    }
                }
            }
        }

        // 8. 分组属性 (.ep)
        detail.statGroups.forEachIndexed { idx, group ->
            item(key = "stat_group_${idx}_${group.title}") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (idx > 0 || detail.combatStats.isNotEmpty() || !isLandscape) {
                        HorizontalDivider()
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = HvDictionary.equipTerm(group.title, language),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    group.entries.forEach { entry ->
                        val scaled = EquipmentStatScaler.formatStat(
                            entry = entry,
                            detail = detail,
                            mode = displayMode,
                            groupTitle = group.title,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = HvDictionary.equipTerm(entry.label, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            EquipScaledValueText(scaled = scaled, mode = displayMode, language = language)
                        }
                    }
                }
            }
        }
    }

    val originBlock: LazyListScope.() -> Unit = {
        // 9. 装备来源与持有者（支持新版本具体掉落/通关来源 + 完整汉化）
        if (originLines.isNotEmpty()) {
            item(key = "origin_owner") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_origin_owner_title),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        originLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (isLandscape) {
        // 横屏双列装备详情：左列展示装备名称、评分、视图切换、耐久与特效来源，右列展示战斗属性与全部词缀分组
        Row(modifier = modifier) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                overviewBlock()
                originBlock()
                item(key = "left_bottom_space") { Spacer(Modifier.height(12.dp)) }
            }
            androidx.compose.material3.VerticalDivider()
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                statsBlock()
                item(key = "right_bottom_space") { Spacer(Modifier.height(12.dp)) }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            overviewBlock()
            statsBlock()
            originBlock()
            item(key = "bottom_space") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ExcellenceRatingCard(rating: EquipExcellenceRating, isZh: Boolean) {
    val accent = equipToneColor(rating.tone)
    val progress = (rating.scorePercent / 1000.0).toFloat().coerceIn(0f, 1f)
    val bd = rating.breakdown
    val canOpenRadar = bd != null && !bd.isLegacyCollectible
    var showRadarDialog by remember(rating) { mutableStateOf(false) }
    val gradeLabel = if (bd?.isLegacyCollectible == true) {
        if (isZh) "收藏" else "Legacy"
    } else {
        rating.grade
    }
    if (showRadarDialog && bd != null && !bd.isLegacyCollectible) {
        RatingRadarBreakdownDialog(
            rating = rating,
            isZh = isZh,
            onDismiss = { showRadarDialog = false },
        )
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canOpenRadar) Modifier.clickable { showRadarDialog = true } else Modifier),
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent,
                    ) {
                        Text(
                            text = gradeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (isZh) "综合评分 (HV 2026)" else "Overall Rating (HV 2026)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (canOpenRadar) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = accent.copy(alpha = 0.18f),
                                ) {
                                    Text(
                                        text = if (isZh) "维度图 ▸" else "Radar ▸",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        val sub = buildString {
                            if (bd != null) append(bd.ruleKey)
                            val wRoll = rating.weightedRollPercent
                            val roll = rating.avgRollPercent
                            if (wRoll != null) {
                                if (isNotEmpty()) append(" · ")
                                append(
                                    if (isZh) {
                                        "加权Roll ${String.format(java.util.Locale.US, "%.1f%%", wRoll)}"
                                    } else {
                                        "Weighted Roll ${String.format(java.util.Locale.US, "%.1f%%", wRoll)}"
                                    },
                                )
                                if (roll != null && kotlin.math.abs(wRoll - roll) >= 0.2) {
                                    append(
                                        if (isZh) {
                                            " (均 ${String.format(java.util.Locale.US, "%.1f%%", roll)})"
                                        } else {
                                            " (Avg ${String.format(java.util.Locale.US, "%.1f%%", roll)})"
                                        },
                                    )
                                }
                            } else if (roll != null) {
                                if (isNotEmpty()) append(" · ")
                                append(
                                    if (isZh) {
                                        "平均Roll ${String.format(java.util.Locale.US, "%.1f%%", roll)}"
                                    } else {
                                        "Avg Roll ${String.format(java.util.Locale.US, "%.1f%%", roll)}"
                                    },
                                )
                            }
                        }
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Text(
                    text = if (bd?.isLegacyCollectible == true) {
                        if (isZh) "旧版收藏" else "Collectible"
                    } else {
                        "${rating.scorePercent.toInt()}/1000"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (bd?.isLegacyCollectible == true) {
                Text(
                    text = if (isZh) {
                        "该装备属于旧版本收藏词缀/品质，仅作收藏价值参考，不按现版本战力打分。"
                    } else {
                        "Legacy collectible affix/quality; not ranked by current combat meta."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.2f),
                )
                if (bd != null) {
                    val pTierText = bd.prefixTier?.let { if (isZh) it.zhLabel else it.enLabel } ?: "-"
                    val sTierText = bd.suffixTier?.let { if (isZh) it.zhLabel else it.enLabel } ?: "-"
                    val line1 = if (isZh) {
                        "底材 +${bd.baseScore.toInt()}  ·  品质 +${bd.qualityScore.toInt()}  ·  加权Roll +${bd.rollScore.toInt()}"
                    } else {
                        "Base +${bd.baseScore.toInt()}  ·  Quality +${bd.qualityScore.toInt()}  ·  Roll +${bd.rollScore.toInt()}"
                    }
                    val line2 = if (isZh) {
                        "前缀(${bd.prefixLabel ?: "无"}/$pTierText) +${bd.prefixScore.toInt()}  ·  后缀(${bd.suffixLabel ?: "无"}/$sTierText) +${bd.suffixScore.toInt()}"
                    } else {
                        "Prefix(${bd.prefixLabel ?: "None"}/$pTierText) +${bd.prefixScore.toInt()}  ·  Suffix(${bd.suffixLabel ?: "None"}/$sTierText) +${bd.suffixScore.toInt()}"
                    }
                    Text(
                        text = line1,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = line2,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (bd.coreStatHighlights.isNotEmpty()) {
                        val langCode = if (isZh) "zh" else "en"
                        val localizedCore = bd.coreStatHighlights.map { item ->
                            val splitIdx = item.lastIndexOf(' ')
                            if (splitIdx > 0) {
                                val rawLabel = item.substring(0, splitIdx)
                                val tail = item.substring(splitIdx)
                                HvDictionary.equipTerm(rawLabel, langCode) + tail
                            } else {
                                HvDictionary.equipTerm(item, langCode)
                            }
                        }
                        Text(
                            text = (if (isZh) "核心加权：" else "Core Roll: ") + localizedCore.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (bd.synergyHits.isNotEmpty()) {
                        val synColor = if (bd.synergyScore >= 0) {
                            equipToneColor(StatHighlightTone.GOOD)
                        } else {
                            equipToneColor(StatHighlightTone.LOW)
                        }
                        Text(
                            text = (if (isZh) "词缀协同：" else "Synergy: ") + bd.synergyHits.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = synColor,
                        )
                    }
                    val slotNote = if (isZh) bd.slotWeightNoteZh else bd.slotWeightNoteEn
                    if (!slotNote.isNullOrBlank()) {
                        Text(
                            text = (if (isZh) "部位修正：" else "Slot Note: ") + slotNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val upNote = if (isZh) bd.upgradeNoteZh else bd.upgradeNoteEn
                    if (!upNote.isNullOrBlank()) {
                        Text(
                            text = upNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipScaledValueText(
    scaled: ScaledStatDisplay,
    mode: EquipStatDisplayMode,
    language: String,
) {
    val toneColor = equipToneColor(scaled.tone)
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val localizedNote = scaled.trailingNote?.let {
        EquipmentTextTranslator.translateHighlight(it, language)
    }
    Text(
        text = buildAnnotatedString {
            if (mode == EquipStatDisplayMode.PERCENTAGE && scaled.tone != StatHighlightTone.NEUTRAL) {
                withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                    append(scaled.primaryText)
                }
            } else {
                append(scaled.primaryText)
            }
            scaled.deltaText?.let { delta ->
                withStyle(SpanStyle(color = toneColor, fontWeight = FontWeight.Bold)) {
                    append(delta)
                }
            }
            if (scaled.suffixText.isNotEmpty()) {
                append(scaled.suffixText)
            }
            localizedNote?.let { note ->
                withStyle(SpanStyle(color = mutedColor, fontWeight = FontWeight.Normal)) {
                    append("  ")
                    append(note)
                }
            }
        },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
    )
}

private data class RatingAxisPoint(
    val label: String,
    val scoreText: String,
    val ratio: Float, // 0f..1f for radar polygon
    val barColor: Color,
    val detailNote: String,
)

/**
 * 装备综合评分六维雷达图 + 加分/扣分诊断弹窗：
 * 直观拆解底材、前缀、后缀、品质、加权属性 Roll 与词缀协同六个维度，一眼看出是词缀加分还是属性拖后腿。
 */
@Composable
private fun RatingRadarBreakdownDialog(
    rating: EquipExcellenceRating,
    isZh: Boolean,
    onDismiss: () -> Unit,
) {
    val bd = rating.breakdown ?: return
    val accent = equipToneColor(rating.tone)
    val isLandscape = LocalIsLandscape.current

    val goodColor = equipToneColor(StatHighlightTone.GOOD)
    val midColor = Color(0xFF42A5F5)
    val warnColor = Color(0xFFFFB300)
    val badColor = equipToneColor(StatHighlightTone.LOW)

    fun colorForRatio(r: Float): Color = when {
        r >= 0.80f -> goodColor
        r >= 0.55f -> midColor
        r >= 0.35f -> warnColor
        else -> badColor
    }

    val baseRatio = (bd.baseScore / 220.0).toFloat().coerceIn(0f, 1f)
    val prefixRatio = (bd.prefixScore / 140.0).toFloat().coerceIn(0f, 1f)
    val suffixRatio = (bd.suffixScore / 180.0).toFloat().coerceIn(0f, 1f)
    val qualityRatio = (bd.qualityScore / 150.0).toFloat().coerceIn(0f, 1f)
    val rollRatio = (bd.rollScore / 230.0).toFloat().coerceIn(0f, 1f)
    // 协同分 (-250..+80)：0 分映射到 0.50（中性基准线），正协同 0.50..1.0，负冲突 0.05..0.50
    val synRatio = when {
        bd.synergyScore >= 0.0 -> (0.50 + 0.50 * (bd.synergyScore / 80.0).coerceIn(0.0, 1.0)).toFloat()
        else -> (0.50 - 0.45 * ((-bd.synergyScore) / 250.0).coerceIn(0.0, 1.0)).toFloat()
    }
    val synColor = when {
        bd.synergyScore > 0.0 -> goodColor
        bd.synergyScore < 0.0 -> badColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val pTier = bd.prefixTier?.let { if (isZh) it.zhLabel else it.enLabel } ?: "-"
    val sTier = bd.suffixTier?.let { if (isZh) it.zhLabel else it.enLabel } ?: "-"
    val wRollStr = rating.weightedRollPercent?.let { String.format(java.util.Locale.US, "%.1f%%", it) } ?: "-"
    val synScoreInt = bd.synergyScore.toInt()
    val synSign = if (synScoreInt > 0) "+" else ""

    val hasSynergy = bd.synergyScore != 0.0
    // 顶点按顺时针自 12 点起排布：
    // 6 维时：12点=底材，2点=前缀，4点=后缀，6点(最下)=协同，8点=品质，10点=属性Roll（左右对称平衡）
    // 5 维时：底材 / 前缀 / 后缀 / 品质 / 属性Roll
    val axes = buildList {
        add(
            RatingAxisPoint(
                label = if (isZh) "底材" else "Base",
                scoreText = "${bd.baseScore.toInt()}/220",
                ratio = baseRatio,
                barColor = colorForRatio(baseRatio),
                detailNote = bd.ruleKey,
            ),
        )
        add(
            RatingAxisPoint(
                label = if (isZh) "前缀" else "Prefix",
                scoreText = "${bd.prefixScore.toInt()}/140",
                ratio = prefixRatio,
                barColor = colorForRatio(prefixRatio),
                detailNote = "${bd.prefixLabel ?: (if (isZh) "无" else "None")} ($pTier)",
            ),
        )
        add(
            RatingAxisPoint(
                label = if (isZh) "后缀" else "Suffix",
                scoreText = "${bd.suffixScore.toInt()}/180",
                ratio = suffixRatio,
                barColor = colorForRatio(suffixRatio),
                detailNote = "${bd.suffixLabel ?: (if (isZh) "无" else "None")} ($sTier)",
            ),
        )
        if (hasSynergy) {
            add(
                RatingAxisPoint(
                    label = if (isZh) "协同" else "Synergy",
                    scoreText = "$synSign$synScoreInt",
                    ratio = synRatio,
                    barColor = synColor,
                    detailNote = bd.synergyHits.joinToString(", "),
                ),
            )
        }
        add(
            RatingAxisPoint(
                label = if (isZh) "品质" else "Quality",
                scoreText = "${bd.qualityScore.toInt()}/150",
                ratio = qualityRatio,
                barColor = colorForRatio(qualityRatio),
                detailNote = "${(qualityRatio * 100).toInt()}%",
            ),
        )
        add(
            RatingAxisPoint(
                label = if (isZh) "属性Roll" else "Roll",
                scoreText = "${bd.rollScore.toInt()}/230",
                ratio = rollRatio,
                barColor = colorForRatio(rollRatio),
                detailNote = if (isZh) "加权 $wRollStr" else "Weighted $wRollStr",
            ),
        )
    }

    // 自动提炼「主要加分项」与「主要短板/扣分项」
    val nonSynAxes = axes.filter { it.label != (if (isZh) "协同" else "Synergy") }
    val bestAxis = nonSynAxes.maxByOrNull { it.ratio }
    val worstAxis = nonSynAxes.minByOrNull { it.ratio }
    val diagnosisText = buildString {
        if (bd.synergyScore > 0) {
            append(if (isZh) "✅ 词缀协同加分(+$synScoreInt)" else "✅ Affix synergy (+$synScoreInt)")
        } else if (bestAxis != null && bestAxis.ratio >= 0.78f) {
            append(if (isZh) "✅ 强项：${bestAxis.label} (${bestAxis.scoreText})" else "✅ Strength: ${bestAxis.label} (${bestAxis.scoreText})")
        }
        if (bd.synergyScore < 0) {
            if (isNotEmpty()) append(" · ")
            append(if (isZh) "⚠️ 词缀冲突扣分($synScoreInt)" else "⚠️ Affix conflict ($synScoreInt)")
        } else if (worstAxis != null && worstAxis.ratio < 0.60f) {
            if (isNotEmpty()) append(" · ")
            append(if (isZh) "⚠️ 短板：${worstAxis.label} (${worstAxis.scoreText})" else "⚠️ Drag: ${worstAxis.label} (${worstAxis.scoreText})")
        }
        if (isEmpty()) {
            append(if (isZh) "各维度表现均衡" else "Balanced across all dimensions")
        }
    }

    val radarChartContent: @Composable () -> Unit = {
        val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        val labelColor = MaterialTheme.colorScheme.onSurface.toArgb()
        val subLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = (minOf(size.width, size.height) * 0.34f).coerceAtLeast(48f)
                val n = axes.size
                val startAngle = -Math.PI / 2.0

                fun vertex(i: Int, frac: Float): Offset {
                    val angle = startAngle + 2.0 * Math.PI * i / n
                    return Offset(
                        x = cx + (radius * frac * kotlin.math.cos(angle)).toFloat(),
                        y = cy + (radius * frac * kotlin.math.sin(angle)).toFloat(),
                    )
                }

                // 3 层正六边形参考网格（33% / 66% / 100%）
                listOf(0.33f, 0.66f, 1.0f).forEach { ring ->
                    val ringPath = Path()
                    for (i in 0 until n) {
                        val pt = vertex(i, ring)
                        if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                    }
                    ringPath.close()
                    drawPath(ringPath, color = gridColor, style = Stroke(width = 1.dp.toPx()))
                }
                // 6 条径向轴线
                for (i in 0 until n) {
                    drawLine(
                        color = gridColor,
                        start = Offset(cx, cy),
                        end = vertex(i, 1.0f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                // 数据多边形填充与描边
                val polyPath = Path()
                for (i in 0 until n) {
                    val pt = vertex(i, axes[i].ratio.coerceIn(0.08f, 1.0f))
                    if (i == 0) polyPath.moveTo(pt.x, pt.y) else polyPath.lineTo(pt.x, pt.y)
                }
                polyPath.close()
                drawPath(polyPath, color = accent.copy(alpha = 0.24f))
                drawPath(polyPath, color = accent, style = Stroke(width = 2.2.dp.toPx()))

                // 各顶点高亮点（按强弱/扣分着色）
                for (i in 0 until n) {
                    val pt = vertex(i, axes[i].ratio.coerceIn(0.08f, 1.0f))
                    drawCircle(color = axes[i].barColor, radius = 4.5.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = 1.8.dp.toPx(), center = pt)
                }

                // 顶点标签 + 得分
                val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = labelColor
                    textSize = 11.5f * density
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val scorePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = subLabelColor
                    textSize = 9.5f * density
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                for (i in 0 until n) {
                    val angle = startAngle + 2.0 * Math.PI * i / n
                    val cosA = kotlin.math.cos(angle).toFloat()
                    val sinA = kotlin.math.sin(angle).toFloat()
                    val labelDist = radius + 24.dp.toPx()
                    val lx = cx + labelDist * cosA
                    val ly = cy + labelDist * sinA
                    drawContext.canvas.nativeCanvas.drawText(axes[i].label, lx, ly - 1.dp.toPx(), titlePaint)
                    drawContext.canvas.nativeCanvas.drawText(axes[i].scoreText, lx, ly + 11.dp.toPx(), scorePaint)
                }
            }
        }
    }

    val breakdownBarsContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = diagnosisText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            axes.forEach { axis ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = axis.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = axis.detailNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = axis.scoreText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = axis.barColor,
                            softWrap = false,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { axis.ratio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = axis.barColor,
                        trackColor = axis.barColor.copy(alpha = 0.16f),
                    )
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.90f else 0.94f)
                .padding(vertical = 16.dp)
                .rotateDialogWithDevice(),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = accent) {
                            Text(
                                text = rating.grade,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = if (isZh) "评分维度分析" else "Rating Radar Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "${rating.scorePercent.toInt()}/1000",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    )
                }

                HorizontalDivider()

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { radarChartContent() }
                        Box(modifier = Modifier.weight(1.15f)) { breakdownBarsContent() }
                    }
                } else {
                    radarChartContent()
                    breakdownBarsContent()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(if (isZh) "关闭" else "Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun equipToneColor(tone: StatHighlightTone): Color = when (tone) {
    StatHighlightTone.GOOD -> Color(0xFF2E7D32)
    StatHighlightTone.MID -> Color(0xFFEF6C00)
    StatHighlightTone.LOW -> Color(0xFFC62828)
    StatHighlightTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
}

private fun translateEquipMetaLine(raw: String, language: String): String {
    val colon = raw.indexOf(':')
    if (colon <= 0) return HvDictionary.equipTerm(raw, language)
    val key = raw.substring(0, colon).trim()
    val value = raw.substring(colon + 1).trim()
    return "${HvDictionary.equipTerm(key, language)}: ${HvDictionary.equipTerm(value, language)}"
}
