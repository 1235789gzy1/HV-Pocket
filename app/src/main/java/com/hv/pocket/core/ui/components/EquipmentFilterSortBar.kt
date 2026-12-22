package com.hv.pocket.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hv.pocket.R
import com.hv.pocket.core.ui.rotation.rotateDialogWithDevice
import com.hv.pocket.feature.character.data.AffixFacet
import com.hv.pocket.feature.character.data.ArmorMaterial
import com.hv.pocket.feature.character.data.EquipCategoryType
import com.hv.pocket.feature.character.data.EquipFilterFacets
import com.hv.pocket.feature.character.data.EquipFilterState
import com.hv.pocket.feature.character.data.EquipSortOption
import com.hv.pocket.feature.character.data.EquipmentFilterSortEngine
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.data.MaterialFacet
import com.hv.pocket.feature.character.data.QualityFacet
import com.hv.pocket.feature.character.data.TypeFacet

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
    /** 装备评分（0..100），用于「按评分」排序；不提供时该项为 0。 */
    ratingSelector: ((T) -> Double)? = null,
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
        )
    }
    val facets = remember(prepared, noPrefixLabel, noSuffixLabel) {
        EquipmentFilterSortEngine.extractFacets(prepared, noPrefixLabel, noSuffixLabel)
    }
    val filtered = remember(prepared, filterState) {
        EquipmentFilterSortEngine.apply(prepared, filterState)
    }
    return FilteredEquipmentResult(
        items = filtered,
        facets = facets,
        totalCount = items.size,
    )
}

private enum class ActiveFilterDialog {
    SORT,
    TYPE,
    MATERIAL,
    QUALITY,
    PREFIX,
    SUFFIX,
    KEYWORD,
}

/**
 * Compact horizontal filter & sort bar for equipment lists (quality / prefix / suffix + sort).
 */
@Composable
fun EquipmentFilterSortBar(
    state: EquipFilterState,
    facets: EquipFilterFacets,
    matchedCount: Int,
    totalCount: Int,
    onStateChange: (EquipFilterState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeDialog by remember { mutableStateOf<ActiveFilterDialog?>(null) }

    val sortLabel = when (state.sort) {
        EquipSortOption.DEFAULT -> stringResource(R.string.eqa_filter_sort_default_label)
        EquipSortOption.QUALITY_DESC -> stringResource(R.string.eqa_filter_sort_quality_desc)
        EquipSortOption.QUALITY_ASC -> stringResource(R.string.eqa_filter_sort_quality_asc)
        EquipSortOption.PREFIX_ASC -> stringResource(R.string.eqa_filter_sort_prefix)
        EquipSortOption.SUFFIX_ASC -> stringResource(R.string.eqa_filter_sort_suffix)
        EquipSortOption.NAME_ASC -> stringResource(R.string.eqa_filter_sort_name)
        EquipSortOption.RATING_DESC -> stringResource(R.string.eqa_filter_sort_rating)
    }

    val qualityLabel = when (state.selectedQualities.size) {
        0 -> stringResource(R.string.eqa_filter_quality)
        1 -> {
            val q = state.selectedQualities.first()
            facets.qualities.firstOrNull { it.quality == q }?.label ?: q.label
        }
        else -> "${stringResource(R.string.eqa_filter_quality)} (${state.selectedQualities.size})"
    }

    val prefixLabel = when (state.selectedPrefixes.size) {
        0 -> stringResource(R.string.eqa_filter_prefix)
        1 -> {
            val key = state.selectedPrefixes.first()
            facets.prefixes.firstOrNull { it.key == key }?.label
                ?: if (key == EquipFilterState.NO_AFFIX) stringResource(R.string.eqa_filter_no_prefix) else key
        }
        else -> "${stringResource(R.string.eqa_filter_prefix)} (${state.selectedPrefixes.size})"
    }

    val typeLabel = when (state.selectedTypes.size) {
        0 -> stringResource(R.string.eqa_filter_type)
        1 -> {
            val t = state.selectedTypes.first()
            facets.types.firstOrNull { it.type == t }?.label ?: t.zhLabel
        }
        else -> "${stringResource(R.string.eqa_filter_type)} (${state.selectedTypes.size})"
    }

    val materialLabel = when (state.selectedMaterials.size) {
        0 -> stringResource(R.string.eqa_filter_material)
        1 -> {
            val m = state.selectedMaterials.first()
            facets.materials.firstOrNull { it.material == m }?.label ?: m.zhLabel
        }
        else -> "${stringResource(R.string.eqa_filter_material)} (${state.selectedMaterials.size})"
    }

    val suffixLabel = when (state.selectedSuffixes.size) {
        0 -> stringResource(R.string.eqa_filter_suffix)
        1 -> {
            val key = state.selectedSuffixes.first()
            facets.suffixes.firstOrNull { it.key == key }?.label
                ?: if (key == EquipFilterState.NO_AFFIX) stringResource(R.string.eqa_filter_no_suffix) else key
        }
        else -> "${stringResource(R.string.eqa_filter_suffix)} (${state.selectedSuffixes.size})"
    }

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

        if (facets.types.size > 1 || state.selectedTypes.isNotEmpty()) {
            FilterChip(
                selected = state.selectedTypes.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.TYPE },
                label = { Text(typeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        if (facets.materials.size > 1 || state.selectedMaterials.isNotEmpty()) {
            FilterChip(
                selected = state.selectedMaterials.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.MATERIAL },
                label = { Text(materialLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        if (facets.qualities.isNotEmpty() || state.selectedQualities.isNotEmpty()) {
            FilterChip(
                selected = state.selectedQualities.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.QUALITY },
                label = { Text(qualityLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        if (facets.prefixes.isNotEmpty() || state.selectedPrefixes.isNotEmpty()) {
            FilterChip(
                selected = state.selectedPrefixes.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.PREFIX },
                label = { Text(prefixLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        if (facets.suffixes.isNotEmpty() || state.selectedSuffixes.isNotEmpty()) {
            FilterChip(
                selected = state.selectedSuffixes.isNotEmpty(),
                onClick = { activeDialog = ActiveFilterDialog.SUFFIX },
                label = { Text(suffixLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }

        if (state.isModified) {
            FilterChip(
                selected = false,
                onClick = { onStateChange(state.reset()) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                },
                label = { Text(stringResource(R.string.eqa_filter_reset)) },
            )
        }

        // 名称关键词：例如 "cotton, phase" 同时命中棉布 + 相位
        FilterChip(
            selected = state.keywordList.isNotEmpty(),
            onClick = { activeDialog = ActiveFilterDialog.KEYWORD },
            label = {
                Text(
                    text = if (state.keywordList.isEmpty()) {
                        stringResource(R.string.eqa_filter_keyword)
                    } else {
                        stringResource(R.string.eqa_filter_keyword_active, state.keywordList.joinToString(" + "))
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        if (state.hasActiveFilters && totalCount > 0) {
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
                onSelect = {
                    onStateChange(state.copy(sort = it))
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.TYPE -> {
            TypeMultiPickerDialog(
                facets = facets.types,
                selected = state.selectedTypes,
                onChange = { onStateChange(state.copy(selectedTypes = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.MATERIAL -> {
            MaterialMultiPickerDialog(
                facets = facets.materials,
                selected = state.selectedMaterials,
                onChange = { onStateChange(state.copy(selectedMaterials = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.QUALITY -> {
            QualityMultiPickerDialog(
                facets = facets.qualities,
                selected = state.selectedQualities,
                onChange = { onStateChange(state.copy(selectedQualities = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.PREFIX -> {
            AffixMultiPickerDialog(
                title = stringResource(R.string.eqa_filter_prefix),
                facets = facets.prefixes,
                selected = state.selectedPrefixes,
                onChange = { onStateChange(state.copy(selectedPrefixes = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.SUFFIX -> {
            AffixMultiPickerDialog(
                title = stringResource(R.string.eqa_filter_suffix),
                facets = facets.suffixes,
                selected = state.selectedSuffixes,
                onChange = { onStateChange(state.copy(selectedSuffixes = it)) },
                onDismiss = { activeDialog = null },
            )
        }
        ActiveFilterDialog.KEYWORD -> {
            var draft by remember(state.nameKeywords) { mutableStateOf(state.nameKeywords) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                modifier = Modifier.rotateDialogWithDevice(),
                title = { Text(stringResource(R.string.eqa_filter_keyword_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            label = { Text(stringResource(R.string.eqa_filter_keyword_label)) },
                            placeholder = { Text(stringResource(R.string.eqa_filter_keyword_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            stringResource(R.string.eqa_filter_keyword_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onStateChange(state.copy(nameKeywords = draft))
                            activeDialog = null
                        },
                    ) { Text(stringResource(R.string.eqa_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) { Text(stringResource(R.string.eqa_cancel)) }
                },
            )
        }
        null -> Unit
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

@Composable
private fun EquipSortPickerDialog(
    current: EquipSortOption,
    onSelect: (EquipSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf(
        EquipSortOption.DEFAULT to stringResource(R.string.eqa_filter_sort_default_option),
        EquipSortOption.QUALITY_DESC to stringResource(R.string.eqa_filter_sort_quality_desc),
        EquipSortOption.QUALITY_ASC to stringResource(R.string.eqa_filter_sort_quality_asc),
        EquipSortOption.PREFIX_ASC to stringResource(R.string.eqa_filter_sort_prefix),
        EquipSortOption.SUFFIX_ASC to stringResource(R.string.eqa_filter_sort_suffix),
        EquipSortOption.NAME_ASC to stringResource(R.string.eqa_filter_sort_name_option),
        EquipSortOption.RATING_DESC to stringResource(R.string.eqa_filter_sort_rating_option),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.eqa_filter_sort)) },
        text = {
            Column {
                options.forEach { (option, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = option == current,
                            onClick = { onSelect(option) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (option == current) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_filter_done)) }
        },
    )
}

@Composable
private fun TypeMultiPickerDialog(
    facets: List<TypeFacet>,
    selected: Set<EquipCategoryType>,
    onChange: (Set<EquipCategoryType>) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.eqa_filter_type)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
            ) {
                items(facets, key = { it.type.name }) { facet ->
                    val isChecked = facet.type in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = selected.toMutableSet()
                                if (!next.add(facet.type)) next.remove(facet.type)
                                onChange(next)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                val next = selected.toMutableSet()
                                if (checked) next.add(facet.type) else next.remove(facet.type)
                                onChange(next)
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = facet.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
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
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_filter_done)) }
        },
    )
}

@Composable
private fun MaterialMultiPickerDialog(
    facets: List<MaterialFacet>,
    selected: Set<ArmorMaterial>,
    onChange: (Set<ArmorMaterial>) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.rotateDialogWithDevice(),
        title = { Text(stringResource(R.string.eqa_filter_material)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
            ) {
                items(facets, key = { it.material.name }) { facet ->
                    val isChecked = facet.material in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = selected.toMutableSet()
                                if (!next.add(facet.material)) next.remove(facet.material)
                                onChange(next)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                val next = selected.toMutableSet()
                                if (checked) next.add(facet.material) else next.remove(facet.material)
                                onChange(next)
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        ) {
                            Text(
                                text = facet.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = facet.categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.eqa_filter_done)) }
        },
    )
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
