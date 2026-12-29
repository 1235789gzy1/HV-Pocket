package com.hv.pocket.core.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hv.pocket.R
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.rotation.rotateDialogWithDevice
import com.hv.pocket.feature.character.data.AffixFacet
import com.hv.pocket.feature.character.data.ArmorMaterial
import com.hv.pocket.feature.character.data.EquipCategoryType
import com.hv.pocket.feature.character.data.EquipFilterFacets
import com.hv.pocket.feature.character.data.EquipFilterState
import com.hv.pocket.feature.character.data.EquipSortOption
import com.hv.pocket.feature.character.data.EquipmentFilterSortEngine
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.QualityFacet
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private const val EQUIP_FILTER_PREFS_NAME = "hv_equip_filter_memory"
private const val FIXED_LEVEL_MIN = 1
private const val FIXED_LEVEL_MAX = 500

private fun serializeEquipFilterState(s: EquipFilterState): String = JSONObject().apply {
    put("sort", s.sort.name)
    put("types", JSONArray(s.selectedTypes.map { it.name }))
    put("materials", JSONArray(s.selectedMaterials.map { it.name }))
    put("qualities", JSONArray(s.selectedQualities.map { it.name }))
    put("prefixes", JSONArray(s.selectedPrefixes.toList()))
    put("suffixes", JSONArray(s.selectedSuffixes.toList()))
    put("keywords", s.nameKeywords)
    if (s.minLevel != null) put("minLevel", s.minLevel)
    if (s.maxLevel != null) put("maxLevel", s.maxLevel)
}.toString()

private fun deserializeEquipFilterState(raw: String?): EquipFilterState {
    if (raw.isNullOrBlank()) return EquipFilterState()
    return runCatching {
        val obj = JSONObject(raw)
        fun readStrings(key: String): Set<String> {
            val arr = obj.optJSONArray(key) ?: return emptySet()
            return buildSet(arr.length()) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        val sort = runCatching { EquipSortOption.valueOf(obj.optString("sort")) }
            .getOrDefault(EquipSortOption.DEFAULT)
        val types = readStrings("types").mapNotNull { runCatching { EquipCategoryType.valueOf(it) }.getOrNull() }.toSet()
        val materials = readStrings("materials").mapNotNull { runCatching { ArmorMaterial.valueOf(it) }.getOrNull() }.toSet()
        val qualities = readStrings("qualities").mapNotNull { runCatching { EquipmentQuality.valueOf(it) }.getOrNull() }.toSet()
        val minLv = if (obj.has("minLevel")) obj.optInt("minLevel").takeIf { it in FIXED_LEVEL_MIN..FIXED_LEVEL_MAX } else null
        val maxLv = if (obj.has("maxLevel")) obj.optInt("maxLevel").takeIf { it in FIXED_LEVEL_MIN..FIXED_LEVEL_MAX } else null
        EquipFilterState(
            sort = sort,
            selectedTypes = types,
            selectedMaterials = materials,
            selectedQualities = qualities,
            selectedPrefixes = readStrings("prefixes"),
            selectedSuffixes = readStrings("suffixes"),
            nameKeywords = obj.optString("keywords", ""),
            minLevel = minLv,
            maxLevel = maxLv,
        )
    }.getOrDefault(EquipFilterState())
}

/**
 * 持久化记忆装备排序/筛选条件（按 [scopeKey] 独立保存，切页与重启 App 后自动恢复）。
 */
@Composable
fun rememberPersistentEquipFilterState(scopeKey: String): MutableState<EquipFilterState> {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences(EQUIP_FILTER_PREFS_NAME, Context.MODE_PRIVATE)
    }
    return remember(scopeKey) {
        val backing = mutableStateOf(deserializeEquipFilterState(prefs.getString("f_$scopeKey", null)))
        object : MutableState<EquipFilterState> {
            override var value: EquipFilterState
                get() = backing.value
                set(newValue) {
                    backing.value = newValue
                    if (!newValue.isModified) {
                        prefs.edit().remove("f_$scopeKey").apply()
                    } else {
                        prefs.edit().putString("f_$scopeKey", serializeEquipFilterState(newValue)).apply()
                    }
                }
            override fun component1(): EquipFilterState = value
            override fun component2(): (EquipFilterState) -> Unit = { value = it }
        }
    }
}

/**
 * 持久化记忆字符串集合（用于军械库「排除状态」记忆）。
 */
@Composable
fun rememberPersistentStringSet(scopeKey: String): MutableState<Set<String>> {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences(EQUIP_FILTER_PREFS_NAME, Context.MODE_PRIVATE)
    }
    return remember(scopeKey) {
        val initial = prefs.getStringSet("s_$scopeKey", null)?.toSet() ?: emptySet()
        val backing = mutableStateOf(initial)
        object : MutableState<Set<String>> {
            override var value: Set<String>
                get() = backing.value
                set(newValue) {
                    backing.value = newValue
                    if (newValue.isEmpty()) {
                        prefs.edit().remove("s_$scopeKey").apply()
                    } else {
                        prefs.edit().putStringSet("s_$scopeKey", HashSet(newValue)).apply()
                    }
                }
            override fun component1(): Set<String> = value
            override fun component2(): (Set<String>) -> Unit = { value = it }
        }
    }
}

/** Result bundle returned by [rememberFilteredEquipment]. */
data class FilteredEquipmentResult<T>(
    val items: List<T>,
    val facets: EquipFilterFacets,
    val totalCount: Int,
)

/**
 * Memoizes parsing, dynamic facet extraction, filtering, and sorting for any equipment list.
 */
@Composable
fun <T> rememberFilteredEquipment(
    items: List<T>,
    filterState: EquipFilterState,
    language: String,
    nameSelector: (T) -> String,
    qualitySelector: (T) -> EquipmentQuality,
    /** 装备评分（0..1000），用于「按评分」排序；不提供时该项为 0。 */
    ratingSelector: ((T) -> Double)? = null,
    /** 评分数据源版本键（如异步计算更新的 ratingMap），变化时仅重排不重解析词缀。 */
    ratingVersionKey: Any? = null,
    /** 对当前玩家提升估算取值器（用于「按提升」排序）。 */
    upgradeSelector: ((T) -> Double)? = null,
    /** 提升估算数据源版本键（如异步计算更新的 upgradeMap）。 */
    upgradeVersionKey: Any? = null,
    /** 装备等级取值器（用于「等级范围」筛选；不提供时不显示等级筛选）。 */
    levelSelector: ((T) -> Int?)? = null,
): FilteredEquipmentResult<T> {
    val noPrefixLabel = stringResource(R.string.eqa_filter_no_prefix)
    val noSuffixLabel = stringResource(R.string.eqa_filter_no_suffix)
    val affixDisplayMode = LocalEquipAffixDisplayMode.current

    val prepared = remember(items, language, affixDisplayMode) {
        EquipmentFilterSortEngine.prepare(
            items = items,
            language = language,
            nameSelector = nameSelector,
            qualitySelector = qualitySelector,
            affixDisplayMode = affixDisplayMode,
            ratingSelector = ratingSelector ?: { 0.0 },
            upgradeSelector = upgradeSelector ?: { -9999.0 },
            levelSelector = levelSelector ?: { null },
        )
    }
    val facets = remember(prepared, noPrefixLabel, noSuffixLabel) {
        EquipmentFilterSortEngine.extractFacets(prepared, noPrefixLabel, noSuffixLabel)
    }
    val filtered = remember(prepared, filterState, ratingVersionKey, upgradeVersionKey) {
        val needsDynamicRating = ratingSelector != null &&
            (filterState.sort == EquipSortOption.RATING_DESC ||
                filterState.sort == EquipSortOption.RATING_ASC ||
                filterState.sort == EquipSortOption.UPGRADE_DESC ||
                filterState.sort == EquipSortOption.UPGRADE_ASC)
        val needsDynamicUpgrade = upgradeSelector != null &&
            (filterState.sort == EquipSortOption.UPGRADE_DESC || filterState.sort == EquipSortOption.UPGRADE_ASC)
        val entriesForApply = if (needsDynamicRating || needsDynamicUpgrade) {
            prepared.map { entry ->
                entry.copy(
                    ratingScore = if (needsDynamicRating) runCatching { ratingSelector!!(entry.item) }.getOrDefault(0.0) else entry.ratingScore,
                    upgradeScore = if (needsDynamicUpgrade) runCatching { upgradeSelector!!(entry.item) }.getOrDefault(-9999.0) else entry.upgradeScore,
                )
            }
        } else {
            prepared
        }
        EquipmentFilterSortEngine.apply(entriesForApply, filterState)
    }
    return FilteredEquipmentResult(
        items = filtered,
        facets = facets,
        totalCount = items.size,
    )
}

/**
 * Standalone top-bar Quality picker configuration (used by Equipment Shop so its persistent
 * quality filter stays directly accessible on the bar and is not duplicated inside Filter).
 */
data class StandaloneQualityConfig(
    val facets: List<QualityFacet>,
    val selectedQualities: Set<EquipmentQuality>,
    val onChange: (Set<EquipmentQuality>) -> Unit,
)

/** A single exclude-status option merged into the unified Filter dialog (used by Armory). */
data class ExcludeFilterOption(
    val key: String,
    val label: String,
    val count: Int,
    val selected: Boolean,
)

/** Optional exclude-status section embedded in the unified Filter dialog. */
data class ExcludeFilterConfig(
    val title: String,
    val options: List<ExcludeFilterOption>,
    val onToggle: (String) -> Unit,
    val onClear: () -> Unit,
)

private enum class ActiveFilterDialog {
    SORT,
    FILTER_ALL,
    STANDALONE_QUALITY,
    PREFIX,
    SUFFIX,
}

/**
 * Compact horizontal filter & sort bar for equipment lists.
 * Default pages show ONLY 「排序」 + 「筛选」 (merging quality, type, material, prefix, suffix,
 * keywords, and optional exclude-status into one unified Filter dialog).
 * Equipment Shop additionally passes [standaloneQualityConfig] to keep the persistent 「品质」
 * picker directly on the bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquipmentFilterSortBar(
    state: EquipFilterState,
    facets: EquipFilterFacets,
    matchedCount: Int,
    totalCount: Int,
    onStateChange: (EquipFilterState) -> Unit,
    modifier: Modifier = Modifier,
    standaloneQualityConfig: StandaloneQualityConfig? = null,
    excludeFilterConfig: ExcludeFilterConfig? = null,
    showLevelFilter: Boolean = false,
    showUpgradeSort: Boolean = false,
) {
    var activeDialog by remember { mutableStateOf<ActiveFilterDialog?>(null) }
    val isZhSort = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true

    val sortLabel = when (state.sort) {
        EquipSortOption.DEFAULT -> stringResource(R.string.eqa_filter_sort_default_label)
        EquipSortOption.QUALITY_DESC -> "${stringResource(R.string.eqa_filter_quality)} ↓"
        EquipSortOption.QUALITY_ASC -> "${stringResource(R.string.eqa_filter_quality)} ↑"
        EquipSortOption.PREFIX_ASC -> "${stringResource(R.string.eqa_filter_sort_prefix)} ↑"
        EquipSortOption.PREFIX_DESC -> "${stringResource(R.string.eqa_filter_sort_prefix)} ↓"
        EquipSortOption.SUFFIX_ASC -> "${stringResource(R.string.eqa_filter_sort_suffix)} ↑"
        EquipSortOption.SUFFIX_DESC -> "${stringResource(R.string.eqa_filter_sort_suffix)} ↓"
        EquipSortOption.NAME_ASC -> "${stringResource(R.string.eqa_filter_sort_name_label)} ↑"
        EquipSortOption.NAME_DESC -> "${stringResource(R.string.eqa_filter_sort_name_label)} ↓"
        EquipSortOption.RATING_DESC -> "${stringResource(R.string.eqa_filter_sort_rating_label)} ↓"
        EquipSortOption.RATING_ASC -> "${stringResource(R.string.eqa_filter_sort_rating_label)} ↑"
        EquipSortOption.UPGRADE_DESC -> if (isZhSort) "按当前提升 ↓" else "Upgrade ↓"
        EquipSortOption.UPGRADE_ASC -> if (isZhSort) "按当前提升 ↑" else "Upgrade ↑"
    }

    val excludeActiveCount = excludeFilterConfig?.options?.count { it.selected } ?: 0
    val unifiedFilterActiveCount =
        (if (standaloneQualityConfig == null && state.selectedQualities.isNotEmpty()) 1 else 0) +
            (if (state.selectedTypes.isNotEmpty()) 1 else 0) +
            (if (state.selectedMaterials.isNotEmpty()) 1 else 0) +
            (if (state.selectedPrefixes.isNotEmpty()) 1 else 0) +
            (if (state.selectedSuffixes.isNotEmpty()) 1 else 0) +
            (if (state.keywordList.isNotEmpty()) 1 else 0) +
            (if (state.hasLevelFilter) 1 else 0) +
            (if (excludeActiveCount > 0) 1 else 0)

    val filterButtonLabel = if (unifiedFilterActiveCount == 0) {
        stringResource(R.string.eqa_filter_button)
    } else {
        "${stringResource(R.string.eqa_filter_button)} ($unifiedFilterActiveCount)"
    }

    val hasAnyFilterActive = unifiedFilterActiveCount > 0 ||
        (standaloneQualityConfig?.selectedQualities?.isNotEmpty() == true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = state.sort != EquipSortOption.DEFAULT,
            onClick = { activeDialog = ActiveFilterDialog.SORT },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            label = { Text(sortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )

        if (standaloneQualityConfig != null) {
            val sq = standaloneQualityConfig.selectedQualities
            val sqLabel = when (sq.size) {
                0 -> stringResource(R.string.eqa_filter_quality)
                1 -> {
                    val q = sq.first()
                    standaloneQualityConfig.facets.firstOrNull { it.quality == q }?.label ?: q.label
                }
                else -> "${stringResource(R.string.eqa_filter_quality)} (${sq.size})"
            }
            FilterChip(
                selected = sq.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.STANDALONE_QUALITY },
                label = { Text(sqLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        FilterChip(
            selected = unifiedFilterActiveCount > 0,
            onClick = { activeDialog = ActiveFilterDialog.FILTER_ALL },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            label = { Text(filterButtonLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )

        if (hasAnyFilterActive && totalCount > 0) {
            Text(
                text = stringResource(R.string.eqa_filter_count_badge, matchedCount, totalCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, end = 4.dp),
            )
        }
    }

    when (activeDialog) {
        ActiveFilterDialog.SORT -> {
            EquipSortPickerDialog(
                current = state.sort,
                showUpgradeSort = showUpgradeSort,
                onSelect = { onStateChange(state.copy(sort = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.STANDALONE_QUALITY -> {
            standaloneQualityConfig?.let { cfg ->
                QualityMultiPickerDialog(
                    facets = cfg.facets,
                    selected = cfg.selectedQualities,
                    onChange = cfg.onChange,
                    onDismiss = { activeDialog = null },
                )
            }
        }
        ActiveFilterDialog.FILTER_ALL -> {
            UnifiedEquipFilterDialog(
                state = state,
                facets = facets,
                showQualitySection = standaloneQualityConfig == null,
                showLevelFilter = showLevelFilter,
                excludeFilterConfig = excludeFilterConfig,
                onStateChange = onStateChange,
                onOpenPrefixPicker = { activeDialog = ActiveFilterDialog.PREFIX },
                onOpenSuffixPicker = { activeDialog = ActiveFilterDialog.SUFFIX },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.PREFIX -> {
            AffixMultiPickerDialog(
                title = stringResource(R.string.eqa_filter_prefix),
                facets = facets.prefixes,
                selected = state.selectedPrefixes,
                onChange = { onStateChange(state.copy(selectedPrefixes = it)) },
                onDismiss = { activeDialog = ActiveFilterDialog.FILTER_ALL },
            )
        }
        ActiveFilterDialog.SUFFIX -> {
            AffixMultiPickerDialog(
                title = stringResource(R.string.eqa_filter_suffix),
                facets = facets.suffixes,
                selected = state.selectedSuffixes,
                onChange = { onStateChange(state.copy(selectedSuffixes = it)) },
                onDismiss = { activeDialog = ActiveFilterDialog.FILTER_ALL },
            )
        }
        null -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedEquipFilterDialog(
    state: EquipFilterState,
    facets: EquipFilterFacets,
    showQualitySection: Boolean,
    showLevelFilter: Boolean,
    excludeFilterConfig: ExcludeFilterConfig?,
    onStateChange: (EquipFilterState) -> Unit,
    onOpenPrefixPicker: () -> Unit,
    onOpenSuffixPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isLandscape = LocalIsLandscape.current
    val excludeActiveCount = excludeFilterConfig?.options?.count { it.selected } ?: 0
    val hasAnyFilter =
        (showQualitySection && state.selectedQualities.isNotEmpty()) ||
            state.selectedTypes.isNotEmpty() ||
            state.selectedMaterials.isNotEmpty() ||
            state.selectedPrefixes.isNotEmpty() ||
            state.selectedSuffixes.isNotEmpty() ||
            state.nameKeywords.isNotBlank() ||
            state.hasLevelFilter ||
            excludeActiveCount > 0

    val allLabel = stringResource(R.string.eqa_filter_all)
    val noPrefixLabel = stringResource(R.string.eqa_filter_no_prefix)
    val noSuffixLabel = stringResource(R.string.eqa_filter_no_suffix)

    val prefixSummary = when (state.selectedPrefixes.size) {
        0 -> allLabel
        1 -> {
            val key = state.selectedPrefixes.first()
            facets.prefixes.firstOrNull { it.key == key }?.label
                ?: if (key == EquipFilterState.NO_AFFIX) noPrefixLabel else key
        }
        else -> "${state.selectedPrefixes.size}"
    }

    val suffixSummary = when (state.selectedSuffixes.size) {
        0 -> allLabel
        1 -> {
            val key = state.selectedSuffixes.first()
            facets.suffixes.firstOrNull { it.key == key }?.label
                ?: if (key == EquipFilterState.NO_AFFIX) noSuffixLabel else key
        }
        else -> "${state.selectedSuffixes.size}"
    }

    val onResetAll = {
        onStateChange(
            state.copy(
                selectedTypes = emptySet(),
                selectedMaterials = emptySet(),
                selectedQualities = if (showQualitySection) emptySet() else state.selectedQualities,
                selectedPrefixes = emptySet(),
                selectedSuffixes = emptySet(),
                nameKeywords = "",
                minLevel = null,
                maxLevel = null,
            ),
        )
        excludeFilterConfig?.onClear()
        Unit
    }

    val keywordsSection: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = state.nameKeywords,
                onValueChange = { onStateChange(state.copy(nameKeywords = it)) },
                label = { Text(stringResource(R.string.eqa_filter_keyword_title)) },
                placeholder = { Text(stringResource(R.string.eqa_filter_keyword_placeholder)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (state.nameKeywords.isNotEmpty()) {
                    {
                        IconButton(onClick = { onStateChange(state.copy(nameKeywords = "")) }) {
                            Icon(Icons.Outlined.Clear, contentDescription = null)
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.eqa_filter_keyword_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val levelSection: @Composable () -> Unit = {
        if (showLevelFilter) {
            val rangeMin = FIXED_LEVEL_MIN
            val rangeMax = FIXED_LEVEL_MAX
            val effMin = (state.minLevel ?: rangeMin).coerceIn(rangeMin, rangeMax)
            val effMax = (state.maxLevel ?: rangeMax).coerceIn(effMin, rangeMax)
            var minDraft by remember(state.minLevel) {
                mutableStateOf(state.minLevel?.toString().orEmpty())
            }
            var maxDraft by remember(state.maxLevel) {
                mutableStateOf(state.maxLevel?.toString().orEmpty())
            }
            val activeColor = MaterialTheme.colorScheme.primary
            val inactiveColor = MaterialTheme.colorScheme.surfaceVariant
            val thumbBorderColor = MaterialTheme.colorScheme.surface

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.eqa_filter_level_range),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Lv.$effMin - Lv.$effMax",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (state.hasLevelFilter) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (state.hasLevelFilter) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = minDraft,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            minDraft = digits
                            val parsed = digits.toIntOrNull()?.coerceIn(rangeMin, rangeMax)
                            val nextMin = parsed?.takeIf { it > rangeMin }
                            onStateChange(state.copy(minLevel = nextMin))
                        },
                        label = { Text(stringResource(R.string.eqa_filter_level_min)) },
                        placeholder = { Text(rangeMin.toString()) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = maxDraft,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            maxDraft = digits
                            val parsed = digits.toIntOrNull()?.coerceIn(rangeMin, rangeMax)
                            val nextMax = parsed?.takeIf { it < rangeMax }
                            onStateChange(state.copy(maxLevel = nextMax))
                        },
                        label = { Text(stringResource(R.string.eqa_filter_level_max)) },
                        placeholder = { Text(rangeMax.toString()) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                val startFrac = (effMin - rangeMin).toFloat() / (rangeMax - rangeMin).toFloat()
                val endFrac = (effMax - rangeMin).toFloat() / (rangeMax - rangeMin).toFloat()
                RangeSlider(
                    value = effMin.toFloat()..effMax.toFloat(),
                    onValueChange = { range ->
                        val s = range.start.roundToInt().coerceIn(rangeMin, rangeMax)
                        val e = range.endInclusive.roundToInt().coerceIn(s, rangeMax)
                        val nextMin = if (s <= rangeMin) null else s
                        val nextMax = if (e >= rangeMax) null else e
                        minDraft = nextMin?.toString().orEmpty()
                        maxDraft = nextMax?.toString().orEmpty()
                        onStateChange(state.copy(minLevel = nextMin, maxLevel = nextMax))
                    },
                    valueRange = rangeMin.toFloat()..rangeMax.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                    startThumb = {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .shadow(2.dp, CircleShape)
                                .background(activeColor, CircleShape)
                                .border(2.dp, thumbBorderColor, CircleShape),
                        )
                    },
                    endThumb = {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .shadow(2.dp, CircleShape)
                                .background(activeColor, CircleShape)
                                .border(2.dp, thumbBorderColor, CircleShape),
                        )
                    },
                    track = {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                        ) {
                            val cy = size.height / 2f
                            drawLine(
                                color = inactiveColor,
                                start = Offset(0f, cy),
                                end = Offset(size.width, cy),
                                strokeWidth = size.height,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = activeColor,
                                start = Offset(size.width * startFrac, cy),
                                end = Offset(size.width * endFrac, cy),
                                strokeWidth = size.height,
                                cap = StrokeCap.Round,
                            )
                        }
                    },
                )
            }
        }
    }

    val affixSection: @Composable () -> Unit = {
        if (facets.prefixes.isNotEmpty() || state.selectedPrefixes.isNotEmpty() ||
            facets.suffixes.isNotEmpty() || state.selectedSuffixes.isNotEmpty()
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            if (facets.prefixes.isNotEmpty() || state.selectedPrefixes.isNotEmpty()) {
                FilterNavigationRow(
                    label = stringResource(R.string.eqa_filter_prefix),
                    value = prefixSummary,
                    highlighted = state.selectedPrefixes.isNotEmpty(),
                    onClick = onOpenPrefixPicker,
                )
            }
            if (facets.suffixes.isNotEmpty() || state.selectedSuffixes.isNotEmpty()) {
                FilterNavigationRow(
                    label = stringResource(R.string.eqa_filter_suffix),
                    value = suffixSummary,
                    highlighted = state.selectedSuffixes.isNotEmpty(),
                    onClick = onOpenSuffixPicker,
                )
            }
        }
    }

    val chipSections: @Composable () -> Unit = {
        // 排除状态（军械库）
        if (excludeFilterConfig != null && excludeFilterConfig.options.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = excludeFilterConfig.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    excludeFilterConfig.options.forEach { opt ->
                        FilterChip(
                            selected = opt.selected,
                            onClick = { excludeFilterConfig.onToggle(opt.key) },
                            label = {
                                Text(
                                    text = "${opt.label} (${opt.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }
        }

        // 品质（非系统商店页面）
        if (showQualitySection && (facets.qualities.isNotEmpty() || state.selectedQualities.isNotEmpty())) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.eqa_filter_quality),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    facets.qualities.forEach { facet ->
                        val selected = facet.quality in state.selectedQualities
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = state.selectedQualities.toMutableSet()
                                if (!next.add(facet.quality)) next.remove(facet.quality)
                                onStateChange(state.copy(selectedQualities = next))
                            },
                            label = {
                                Text(
                                    text = "${facet.label} (${facet.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) facet.quality.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                        )
                    }
                }
            }
        }

        // 装备类型
        if (facets.types.size > 1 || state.selectedTypes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.eqa_filter_type),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    facets.types.forEach { facet ->
                        val selected = facet.type in state.selectedTypes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = state.selectedTypes.toMutableSet()
                                if (!next.add(facet.type)) next.remove(facet.type)
                                onStateChange(state.copy(selectedTypes = next))
                            },
                            label = {
                                Text(
                                    text = "${facet.label} (${facet.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }
        }

        // 护甲材质
        if (facets.materials.size > 1 || state.selectedMaterials.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.eqa_filter_material),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    facets.materials.forEach { facet ->
                        val selected = facet.material in state.selectedMaterials
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = state.selectedMaterials.toMutableSet()
                                if (!next.add(facet.material)) next.remove(facet.material)
                                onStateChange(state.copy(selectedMaterials = next))
                            },
                            label = {
                                Text(
                                    text = "${facet.label} (${facet.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .rotateDialogWithDevice()
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 780.dp)
                    .fillMaxHeight(0.9f),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.eqa_filter_button),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasAnyFilter) {
                            TextButton(onClick = onResetAll) {
                                Text(stringResource(R.string.eqa_filter_reset))
                            }
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.eqa_filter_done))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            keywordsSection()
                            levelSection()
                            affixSection()
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            chipSections()
                        }
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.rotateDialogWithDevice(),
            title = { Text(stringResource(R.string.eqa_filter_button)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    keywordsSection()
                    levelSection()
                    chipSections()
                    affixSection()
                }
            },
            dismissButton = {
                if (hasAnyFilter) {
                    TextButton(onClick = onResetAll) {
                        Text(stringResource(R.string.eqa_filter_reset))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.eqa_filter_done))
                }
            },
        )
    }
}

@Composable
private fun FilterNavigationRow(
    label: String,
    value: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Empty state shown when the equipment list is non-empty but current filters yield 0 matches.
 */
@Composable
fun EquipFilterEmptyState(
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.eqa_filter_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = onReset) {
            Text(stringResource(R.string.eqa_filter_reset))
        }
    }
}

private data class SortDimensionItem(
    val title: String,
    val hint: String? = null,
    val defaultOption: EquipSortOption,
    val matches: (EquipSortOption) -> Boolean,
    val canToggleDirection: Boolean = true,
)

@Composable
private fun EquipSortPickerDialog(
    current: EquipSortOption,
    showUpgradeSort: Boolean = false,
    onSelect: (EquipSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val isLandscape = LocalIsLandscape.current
    val isZh = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language?.startsWith("zh", ignoreCase = true) == true
    val baseDimensions = listOf(
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_sort_default),
            hint = stringResource(R.string.eqa_filter_sort_default_hint),
            defaultOption = EquipSortOption.DEFAULT,
            matches = { it == EquipSortOption.DEFAULT },
            canToggleDirection = false,
        ),
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_quality),
            defaultOption = EquipSortOption.QUALITY_DESC,
            matches = { it == EquipSortOption.QUALITY_DESC || it == EquipSortOption.QUALITY_ASC },
        ),
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_sort_prefix),
            defaultOption = EquipSortOption.PREFIX_ASC,
            matches = { it == EquipSortOption.PREFIX_ASC || it == EquipSortOption.PREFIX_DESC },
        ),
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_sort_suffix),
            defaultOption = EquipSortOption.SUFFIX_ASC,
            matches = { it == EquipSortOption.SUFFIX_ASC || it == EquipSortOption.SUFFIX_DESC },
        ),
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_sort_name_label),
            hint = stringResource(R.string.eqa_filter_sort_name_hint),
            defaultOption = EquipSortOption.NAME_ASC,
            matches = { it == EquipSortOption.NAME_ASC || it == EquipSortOption.NAME_DESC },
        ),
        SortDimensionItem(
            title = stringResource(R.string.eqa_filter_sort_rating_label),
            hint = stringResource(R.string.eqa_filter_sort_rating_hint),
            defaultOption = EquipSortOption.RATING_DESC,
            matches = { it == EquipSortOption.RATING_DESC || it == EquipSortOption.RATING_ASC },
        ),
    )
    val dimensions = if (showUpgradeSort) {
        baseDimensions + SortDimensionItem(
            title = if (isZh) "按对当前提升（实验性）" else "By Upgrade Impact (Exp)",
            hint = if (isZh) "近似估算单件替换提升（含 +100 级魂绑权重，不准确不绝对）" else "Approx single-slot swap estimate (+100 Lv SB weight, not exact)",
            defaultOption = EquipSortOption.UPGRADE_DESC,
            matches = { it == EquipSortOption.UPGRADE_DESC || it == EquipSortOption.UPGRADE_ASC },
        )
    } else {
        baseDimensions
    }

    val sortRow: @Composable (SortDimensionItem, Modifier) -> Unit = { dim, rowMod ->
        val isSelected = dim.matches(current)
        val onTap = {
            if (isSelected && dim.canToggleDirection) {
                onSelect(current.toggleDirection())
            } else {
                onSelect(dim.defaultOption)
            }
        }
        Row(
            modifier = rowMod
                .clickable(onClick = onTap)
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = isSelected,
                onClick = onTap,
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dim.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!dim.hint.isNullOrBlank()) {
                    Text(
                        text = dim.hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isSelected && dim.canToggleDirection) {
                Spacer(Modifier.width(4.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = if (current.isDescending) {
                            stringResource(R.string.eqa_filter_sort_desc)
                        } else {
                            stringResource(R.string.eqa_filter_sort_asc)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }

    if (isLandscape) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .rotateDialogWithDevice()
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 660.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.eqa_filter_sort),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.eqa_filter_sort_toggle_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.eqa_filter_done))
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Column(
                        modifier = Modifier
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        dimensions.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                sortRow(pair[0], Modifier.weight(1f))
                                if (pair.size > 1) {
                                    sortRow(pair[1], Modifier.weight(1f))
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.rotateDialogWithDevice(),
            title = { Text(stringResource(R.string.eqa_filter_sort)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.eqa_filter_sort_toggle_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    dimensions.forEach { dim ->
                        sortRow(dim, Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_filter_done)) }
            },
        )
    }
}

@Composable
private fun QualityMultiPickerDialog(
    facets: List<QualityFacet>,
    selected: Set<EquipmentQuality>,
    onChange: (Set<EquipmentQuality>) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.eqa_filter_quality)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
            ) {
                items(facets, key = { it.quality.name }) { facet ->
                    val isChecked = facet.quality in selected
                    val qColor = facet.quality.color
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = selected.toMutableSet()
                                if (!next.add(facet.quality)) next.remove(facet.quality)
                                onChange(next)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                val next = selected.toMutableSet()
                                if (checked) next.add(facet.quality) else next.remove(facet.quality)
                                onChange(next)
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = qColor.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, qColor.copy(alpha = 0.55f)),
                        ) {
                            Text(
                                text = facet.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = qColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "(${facet.count})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        },
        dismissButton = {
            if (selected.isNotEmpty()) {
                TextButton(onClick = { onChange(emptySet()) }) {
                    Text(stringResource(R.string.eqa_filter_clear))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.eqa_filter_done))
            }
        },
    )
}

@Composable
private fun AffixMultiPickerDialog(
    title: String,
    facets: List<AffixFacet>,
    selected: Set<String>,
    onChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val visibleFacets = remember(facets, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) facets
        else facets.filter { it.label.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (facets.size > 6) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.eqa_filter_search_affix)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Clear, contentDescription = null)
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(visibleFacets, key = { it.key }) { facet ->
                        val isChecked = facet.key in selected
                        val color = if (facet.key == EquipFilterState.NO_AFFIX) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            affixColorFor(facet.category)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = selected.toMutableSet()
                                    if (!next.add(facet.key)) next.remove(facet.key)
                                    onChange(next)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    val next = selected.toMutableSet()
                                    if (checked) next.add(facet.key) else next.remove(facet.key)
                                    onChange(next)
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = facet.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = color,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "(${facet.count})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    }
                }
            }
        },
        dismissButton = {
            if (selected.isNotEmpty()) {
                TextButton(onClick = { onChange(emptySet()) }) {
                    Text(stringResource(R.string.eqa_filter_clear))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.eqa_filter_done))
            }
        },
    )
}
