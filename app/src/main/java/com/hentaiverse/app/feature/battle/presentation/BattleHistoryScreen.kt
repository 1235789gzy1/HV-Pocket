package com.hentaiverse.app.feature.battle.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.hentaiverse.app.R
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.hv.ItemPriceRepository
import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.feature.battle.data.BattleHistoryEntity
import com.hentaiverse.app.feature.battle.data.BattleHistoryRepository
import com.hentaiverse.app.feature.battle.data.BattleHistorySummary
import com.hentaiverse.app.feature.battle.data.BattleSettlement
import com.hentaiverse.app.feature.battle.domain.BattleType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class BattleHistoryRange { ALL, TODAY, DAYS_7 }

enum class BattleHistorySort { TIME, TURNS, DAMAGE, REWARD, SPEED }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BattleHistoryViewModel @Inject constructor(
    private val historyRepo: BattleHistoryRepository,
    private val prefsRepo: AppPreferencesRepository,
    private val itemPriceRepository: ItemPriceRepository,
) : ViewModel() {

    val itemPrices: StateFlow<Map<String, Double>> = itemPriceRepository.snapshot
        .map { it.prices }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val isIsekai: StateFlow<Boolean> = prefsRepo.prefs
        .map { it.isekaiMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val retentionDays: StateFlow<Int> = prefsRepo.prefs
        .map { it.battleLogRetentionDays }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 7)

    val summaries: StateFlow<List<BattleHistorySummary>> = isIsekai
        .flatMapLatest { historyRepo.observeSummaries(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedDetail = MutableStateFlow<BattleHistoryEntity?>(null)
    val selectedDetail: StateFlow<BattleHistoryEntity?> = _selectedDetail.asStateFlow()

    init {
        viewModelScope.launch { historyRepo.pruneExpiredRawLogs() }
    }

    fun setRetentionDays(days: Int) = viewModelScope.launch {
        prefsRepo.setBattleLogRetentionDays(days)
        historyRepo.pruneExpiredRawLogs()
    }

    fun openDetail(id: Long) = viewModelScope.launch {
        _selectedDetail.value = historyRepo.getDetail(id)
    }

    fun closeDetail() {
        _selectedDetail.value = null
    }

    fun deleteRecord(id: Long) = viewModelScope.launch {
        historyRepo.deleteById(id)
        if (_selectedDetail.value?.id == id) _selectedDetail.value = null
    }

    fun clearCurrentWorld() = viewModelScope.launch {
        historyRepo.clearWorld(isIsekai.value)
        _selectedDetail.value = null
    }

    internal fun toBattleSettlement(entity: BattleHistoryEntity): BattleSettlement =
        historyRepo.toBattleSettlement(entity)
}

private data class BattleHistoryAggregate(
    val totalBattles: Int,
    val victories: Int,
    val defeats: Int,
    val survivalRate: Double,
    val totalRounds: Long,
    val totalTurns: Long,
    val totalActions: Long,
    val totalElapsedMs: Long,
    val avgActionsPerSec: Double,
    val peakActionsPerSec: Double,
    val totalDamageDealt: Long,
    val totalDamageTaken: Long,
    val totalSparks: Int,
    val totalRiddles: Int,
    val totalExp: Long,
    val totalCredits: Long,
    val totalDrops: Long,
)

private fun computeAggregate(items: List<BattleHistorySummary>): BattleHistoryAggregate {
    val total = items.size
    val victories = items.count { it.outcome == "Victory" }
    val defeats = items.count { it.outcome == "Defeat" }
    val survival = if (total > 0) ((total - defeats) * 100.0 / total) else 0.0
    val totalRounds = items.sumOf { it.roundsCurrent.coerceAtLeast(1).toLong() }
    val totalTurns = items.sumOf { it.turns.toLong() }
    val totalActions = items.sumOf { it.actions.toLong() }
    val totalElapsedMs = items.sumOf { it.elapsedMillis }
    val avgAps = if (totalElapsedMs >= 500L && totalTurns > 0L) totalTurns / (totalElapsedMs / 1000.0) else 0.0
    val peakAps = items.maxOfOrNull { maxOf(it.peakSpeed, it.actionsPerSec).toDouble() } ?: 0.0
    return BattleHistoryAggregate(
        totalBattles = total,
        victories = victories,
        defeats = defeats,
        survivalRate = survival,
        totalRounds = totalRounds,
        totalTurns = totalTurns,
        totalActions = totalActions,
        totalElapsedMs = totalElapsedMs,
        avgActionsPerSec = avgAps,
        peakActionsPerSec = peakAps,
        totalDamageDealt = items.sumOf { it.damageDealt },
        totalDamageTaken = items.sumOf { it.damageTaken },
        totalSparks = items.sumOf { it.sparks },
        totalRiddles = items.sumOf { it.riddles },
        totalExp = items.sumOf { it.expGained },
        totalCredits = items.sumOf { it.creditsGained },
        totalDrops = items.sumOf { it.totalDropCount },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleHistoryScreen(
    navController: NavController,
    viewModel: BattleHistoryViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val summaries by viewModel.summaries.collectAsStateWithLifecycle()
    val retentionDays by viewModel.retentionDays.collectAsStateWithLifecycle()
    val selectedDetail by viewModel.selectedDetail.collectAsStateWithLifecycle()
    val itemPrices by viewModel.itemPrices.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val isZh = HvDictionary.isZh(language)

    var selectedRange by remember { mutableStateOf(BattleHistoryRange.ALL) }
    var selectedType by remember { mutableStateOf<BattleType?>(null) }
    var selectedSort by remember { mutableStateOf(BattleHistorySort.TIME) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        BattleReportShareHelper.cleanupShareCache(context)
    }

    val filteredAndSorted = remember(summaries, selectedRange, selectedType, selectedSort) {
        val cutoff = when (selectedRange) {
            BattleHistoryRange.ALL -> 0L
            BattleHistoryRange.TODAY -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            BattleHistoryRange.DAYS_7 -> System.currentTimeMillis() - 7L * 24L * 3_600_000L
        }
        val filtered = summaries.filter { item ->
            item.finishedAtMillis >= cutoff &&
                (selectedType == null || item.battleType == selectedType!!.name)
        }
        when (selectedSort) {
            BattleHistorySort.TIME -> filtered.sortedByDescending { it.finishedAtMillis }
            BattleHistorySort.TURNS -> filtered.sortedByDescending { it.turns }
            BattleHistorySort.DAMAGE -> filtered.sortedByDescending { it.damageDealt }
            BattleHistorySort.REWARD -> filtered.sortedByDescending { it.expGained + it.creditsGained }
            BattleHistorySort.SPEED -> filtered.sortedByDescending { it.actionsPerSec }
        }
    }

    val aggregate = remember(filteredAndSorted) { computeAggregate(filteredAndSorted) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.battle_history_clear_title)) },
            text = { Text(stringResource(R.string.battle_history_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearCurrentWorld()
                    },
                ) {
                    Text(stringResource(R.string.battle_history_clear_btn), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    selectedDetail?.let { detail ->
        val settlement = remember(detail.id, detail.settlementJson, detail.logsJson) {
            viewModel.toBattleSettlement(detail)
        }
        BattleSettlementDialog(
            stats = settlement,
            itemPrices = itemPrices,
            onConfirm = { viewModel.closeDetail() },
            onDelete = { viewModel.deleteRecord(detail.id) },
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.battle_history_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (summaries.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = stringResource(R.string.battle_history_clear_btn))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { ip ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 筛选条 + 排序条 + 原始日志保留天数
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            BattleHistoryRange.ALL to stringResource(R.string.battle_history_range_all),
                            BattleHistoryRange.TODAY to stringResource(R.string.battle_history_range_today),
                            BattleHistoryRange.DAYS_7 to stringResource(R.string.battle_history_range_7d),
                        ).forEach { (range, label) ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.battle_history_retention_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf(1, 3, 7, 30).forEach { days ->
                            FilterChip(
                                selected = retentionDays == days,
                                onClick = { viewModel.setRetentionDays(days) },
                                label = {
                                    Text(
                                        stringResource(R.string.battle_history_retention_days, days),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedType == null,
                            onClick = { selectedType = null },
                            label = { Text(stringResource(R.string.battle_history_filter_all), style = MaterialTheme.typography.labelSmall) },
                        )
                        BattleType.SELECTABLE.forEach { bt ->
                            FilterChip(
                                selected = selectedType == bt,
                                onClick = { selectedType = if (selectedType == bt) null else bt },
                                label = { Text(bt.label(isZh), style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            BattleHistorySort.TIME to stringResource(R.string.battle_history_sort_time),
                            BattleHistorySort.TURNS to stringResource(R.string.battle_history_sort_turns),
                            BattleHistorySort.DAMAGE to stringResource(R.string.battle_history_sort_damage),
                            BattleHistorySort.REWARD to stringResource(R.string.battle_history_sort_reward),
                            BattleHistorySort.SPEED to stringResource(R.string.battle_history_sort_speed),
                        ).forEach { (sort, label) ->
                            FilterChip(
                                selected = selectedSort == sort,
                                onClick = { selectedSort = sort },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }

            // 结算级汇总仪表盘
            item(key = "summary") {
                BattleHistorySummaryCard(agg = aggregate)
            }

            if (filteredAndSorted.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = stringResource(R.string.battle_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredAndSorted, key = { it.id }) { record ->
                    BattleHistoryRecordCard(
                        record = record,
                        isZh = isZh,
                        onClick = { viewModel.openDetail(record.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleHistorySummaryCard(agg: BattleHistoryAggregate) {
    val survivalColor = when {
        agg.totalBattles == 0 -> MaterialTheme.colorScheme.onSurface
        agg.survivalRate >= 95.0 -> Color(0xFF43A047)
        agg.survivalRate >= 80.0 -> Color(0xFFFB8C00)
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_battles),
                    value = "${agg.totalBattles}",
                    sub = "${agg.victories}W / ${agg.defeats}L · ${agg.totalRounds}R",
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_survival),
                    value = if (agg.totalBattles > 0) String.format(Locale.US, "%.1f%%", agg.survivalRate) else "-",
                    sub = "${agg.totalTurns}T · ${formatDurationShort(agg.totalElapsedMs)}",
                    valueColor = survivalColor,
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_speed),
                    value = if (agg.avgActionsPerSec > 0) {
                        stringResource(R.string.battle_history_speed_aps, String.format(Locale.US, "%.2f", agg.avgActionsPerSec))
                    } else "-",
                    sub = if (agg.peakActionsPerSec > 0) {
                        stringResource(R.string.battle_history_fastest_aps, String.format(Locale.US, "%.2f", agg.peakActionsPerSec))
                    } else "-",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_exp),
                    value = formatCompactNumber(agg.totalExp),
                    sub = "${stringResource(R.string.battle_history_detail_dealt)} ${formatCompactNumber(agg.totalDamageDealt)}",
                    valueColor = Color(0xFF1E88E5),
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_credits),
                    value = "${formatCompactNumber(agg.totalCredits)} C",
                    sub = "${stringResource(R.string.battle_history_detail_taken)} ${formatCompactNumber(agg.totalDamageTaken)}",
                    valueColor = Color(0xFFFF8F00),
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricTile(
                    label = stringResource(R.string.battle_history_summary_drops),
                    value = formatCompactNumber(agg.totalDrops),
                    sub = "${stringResource(R.string.battle_history_detail_sparks)} ${agg.totalSparks} · ${stringResource(R.string.battle_history_detail_riddles)} ${agg.totalRiddles}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BattleHistoryRecordCard(
    record: BattleHistorySummary,
    isZh: Boolean,
    onClick: () -> Unit,
) {
    val type = remember(record.battleType) { BattleType.fromQuery(record.battleType) ?: BattleType.UNKNOWN }
    val timeText = remember(record.finishedAtMillis) {
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(record.finishedAtMillis))
    }
    val (outcomeLabel, outcomeColor) = when (record.outcome) {
        "Victory" -> stringResource(R.string.battle_history_outcome_victory) to Color(0xFF43A047)
        "Defeat" -> stringResource(R.string.battle_history_outcome_defeat) to MaterialTheme.colorScheme.error
        "Fled" -> stringResource(R.string.battle_history_outcome_fled) to Color(0xFFFB8C00)
        else -> stringResource(R.string.battle_history_outcome_unknown) to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = type.label(isZh),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = outcomeColor.copy(alpha = 0.16f),
                        border = BorderStroke(0.75.dp, outcomeColor.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = outcomeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = outcomeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (record.actionsPerSec > 0f) {
                        Text(
                            text = stringResource(R.string.battle_history_speed_aps, String.format(Locale.US, "%.2f", record.actionsPerSec)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "R ${record.roundsCurrent}/${record.roundsTotal} · ${record.turns}T · ${formatDurationShort(record.elapsedMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (record.damageDealt > 0) {
                    Text(
                        text = "${formatCompactNumber(record.damageDealt)} DMG",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (record.expGained > 0) {
                    Text(
                        text = "+${formatCompactNumber(record.expGained)} EXP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E88E5),
                    )
                }
                if (record.creditsGained > 0) {
                    Text(
                        text = "+${formatCompactNumber(record.creditsGained)} C",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFF8F00),
                    )
                }
            }
        }
    }
}


private fun formatCompactNumber(v: Long): String = when {
    v >= 1_000_000_000L -> String.format(Locale.US, "%.2fB", v / 1_000_000_000.0)
    v >= 1_000_000L -> String.format(Locale.US, "%.2fM", v / 1_000_000.0)
    v >= 10_000L -> String.format(Locale.US, "%.1fK", v / 1_000.0)
    else -> NumberFormat.getIntegerInstance(Locale.US).format(v)
}

private fun formatDurationShort(ms: Long): String {
    if (ms <= 0L) return "0s"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}
