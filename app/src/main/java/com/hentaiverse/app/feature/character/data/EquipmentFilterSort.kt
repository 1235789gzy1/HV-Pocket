package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.hv.HvDictionary
import com.hentaiverse.app.core.hv.i18n.AffixColorCategory
import com.hentaiverse.app.core.hv.i18n.EquipAffixDisplayMode
import com.hentaiverse.app.core.hv.i18n.EquipmentTextTranslator
import java.util.Locale

/**
 * 装备大类/派别类型（单手 / 双手 / 法杖 / 盾牌 / 布甲 / 轻甲 / 重甲），用于列表标签与筛选。
 */
enum class EquipCategoryType(
    val zhLabel: String,
    val enLabel: String,
) {
    ONE_HANDED("单手", "1H"),
    TWO_HANDED("双手", "2H"),
    STAFF("法杖", "Staff"),
    SHIELD("盾牌", "Shield"),
    CLOTH("布甲", "Cloth"),
    LIGHT("轻甲", "Light"),
    HEAVY("重甲", "Heavy"),
    OTHER("其他", "Other"),
    ;

    fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel

    companion object {
        private val ONE_HAND_REGEX = Regex("""\b(?:Dagger|Shortsword|Wakizashi|Axe|Club|Rapier)\b""", RegexOption.IGNORE_CASE)
        private val TWO_HAND_REGEX = Regex("""\b(?:Longsword|Scythe|Katana|Great Mace|Mace|Estoc|Battleaxe|Greatsword|Halberd|Swordchucks)\b""", RegexOption.IGNORE_CASE)
        private val STAFF_REGEX = Regex("""\bStaff\b""", RegexOption.IGNORE_CASE)
        private val SHIELD_REGEX = Regex("""\b(?:Buckler|Kite Shield|Tower Shield|Force Shield|Shield)\b""", RegexOption.IGNORE_CASE)
        private val CLOTH_REGEX = Regex("""\b(?:Cotton|Gossamer|Phase|Ironsilk|Silk)\b""", RegexOption.IGNORE_CASE)
        private val LIGHT_REGEX = Regex("""\b(?:Leather|Kevlar|Shade|Drakehide|Dragonhide)\b""", RegexOption.IGNORE_CASE)
        private val HEAVY_REGEX = Regex("""\b(?:Plate|Power|Chainmail|Chain|Reactive)\b""", RegexOption.IGNORE_CASE)

        fun detect(category: String?, rawName: String): EquipCategoryType {
            val cat = category?.trim().orEmpty()
            if (cat.isNotEmpty()) {
                when {
                    cat.contains("One-handed", ignoreCase = true) || cat.contains("1H", ignoreCase = true) -> return ONE_HANDED
                    cat.contains("Two-handed", ignoreCase = true) || cat.contains("2H", ignoreCase = true) -> return TWO_HANDED
                    cat.contains("Staff", ignoreCase = true) -> return STAFF
                    cat.contains("Shield", ignoreCase = true) -> return SHIELD
                    cat.contains("Cloth", ignoreCase = true) -> return CLOTH
                    cat.contains("Light", ignoreCase = true) -> return LIGHT
                    cat.contains("Heavy", ignoreCase = true) -> return HEAVY
                }
            }
            val name = rawName.trim()
            if (name.isEmpty()) return OTHER
            return when {
                STAFF_REGEX.containsMatchIn(name) -> STAFF
                SHIELD_REGEX.containsMatchIn(name) -> SHIELD
                TWO_HAND_REGEX.containsMatchIn(name) -> TWO_HANDED
                ONE_HAND_REGEX.containsMatchIn(name) -> ONE_HANDED
                CLOTH_REGEX.containsMatchIn(name) -> CLOTH
                LIGHT_REGEX.containsMatchIn(name) -> LIGHT
                HEAVY_REGEX.containsMatchIn(name) -> HEAVY
                else -> OTHER
            }
        }
    }
}

/**
 * Sorting options for equipment lists across Armory, Character Equipment Picker,
 * Item World, and MoogleMail.
 */
enum class EquipSortOption {
    DEFAULT,
    QUALITY_DESC,
    QUALITY_ASC,
    PREFIX_ASC,
    SUFFIX_ASC,
    NAME_ASC,
    /** 按装备评分（Base Roll 均值的百分制）从高到低。 */
    RATING_DESC,
    ;

    /** 是否有可比较的排序键（用于 UI 显示当前排序）。 */
    val isNameSort: Boolean get() = this == NAME_ASC
}

/**
 * Filter & sort state for an equipment list.
 * Empty sets mean "no filter applied" (show all) for that dimension.
 */
data class EquipFilterState(
    val sort: EquipSortOption = EquipSortOption.DEFAULT,
    val selectedTypes: Set<EquipCategoryType> = emptySet(),
    val selectedQualities: Set<EquipmentQuality> = emptySet(),
    val selectedPrefixes: Set<String> = emptySet(),
    val selectedSuffixes: Set<String> = emptySet(),
    /** 名称关键词（逗号分隔，需全部命中；例如 "cotton, phase" 找棉布相位甲）。 */
    val nameKeywords: String = "",
) {
    /** 拆分后的关键词列表（小写、去重、去空）。 */
    val keywordList: List<String>
        get() = nameKeywords.split(",", "，")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

    val hasActiveFilters: Boolean
        get() = selectedTypes.isNotEmpty() ||
            selectedQualities.isNotEmpty() ||
            selectedPrefixes.isNotEmpty() ||
            selectedSuffixes.isNotEmpty() ||
            keywordList.isNotEmpty()

    val isModified: Boolean
        get() = hasActiveFilters || sort != EquipSortOption.DEFAULT

    fun reset(): EquipFilterState = EquipFilterState()

    companion object {
        /** Sentinel key representing equipment without a prefix or without a suffix. */
        const val NO_AFFIX = "__NONE__"
    }
}

data class TypeFacet(
    val type: EquipCategoryType,
    val label: String,
    val count: Int,
)

data class QualityFacet(
    val quality: EquipmentQuality,
    val label: String,
    val count: Int,
)

data class AffixFacet(
    val key: String,
    val label: String,
    val category: AffixColorCategory,
    val count: Int,
)

data class EquipFilterFacets(
    val types: List<TypeFacet> = emptyList(),
    val qualities: List<QualityFacet> = emptyList(),
    val prefixes: List<AffixFacet> = emptyList(),
    val suffixes: List<AffixFacet> = emptyList(),
)

/**
 * Pre-parsed metadata for a single equipment entry, used for fast filtering & sorting.
 */
data class ParsedEquipEntry<T>(
    val item: T,
    val originalIndex: Int,
    val equipType: EquipCategoryType = EquipCategoryType.OTHER,
    val equipTypeLabel: String = "",
    val quality: EquipmentQuality,
    val qualityLabel: String,
    val prefixKey: String,
    val prefixCategory: AffixColorCategory,
    val suffixKey: String,
    val suffixCategory: AffixColorCategory,
    /** 小写后的完整名称，用于关键词筛选。 */
    val nameLower: String = "",
    /** 装备评分（0..100），用于「按评分」排序。 */
    val ratingScore: Double = 0.0,
)

/**
 * Pure filter & sort engine for equipment lists.
 * Reuses [EquipmentTextTranslator.parseStyledParts] so quality, prefix, and suffix
 * recognition matches the UI rendering 100%.
 */
object EquipmentFilterSortEngine {

    /**
     * Pre-parse a list of equipment items into [ParsedEquipEntry] records.
     */
    fun <T> prepare(
        items: List<T>,
        language: String,
        nameSelector: (T) -> String,
        qualitySelector: (T) -> EquipmentQuality,
        affixDisplayMode: EquipAffixDisplayMode = EquipAffixDisplayMode.NAME_AND_EFFECT,
        /** 评分取值器（0..100），用于「按评分」排序。 */
        ratingSelector: (T) -> Double = { 0.0 },
        /** 装备类型提示（来自详情的 category 字段，可选）。 */
        categorySelector: (T) -> String? = { null },
    ): List<ParsedEquipEntry<T>> {
        val isZh = HvDictionary.isZh(language)
        return items.mapIndexed { index, item ->
            val rawName = nameSelector(item)
            val qualityHint = qualitySelector(item)
            val parts = EquipmentTextTranslator.parseStyledParts(rawName, qualityHint, language, affixDisplayMode)
            val prefixKey = parts.prefixText.trim().ifEmpty { EquipFilterState.NO_AFFIX }
            val suffixKey = parts.suffixText.trim().ifEmpty { EquipFilterState.NO_AFFIX }
            val equipType = EquipCategoryType.detect(runCatching { categorySelector(item) }.getOrNull(), rawName)
            ParsedEquipEntry(
                item = item,
                originalIndex = index,
                equipType = equipType,
                equipTypeLabel = equipType.label(isZh),
                quality = parts.quality,
                qualityLabel = parts.qualityLabel.ifBlank { parts.quality.label },
                prefixKey = prefixKey,
                prefixCategory = parts.prefixCategory,
                suffixKey = suffixKey,
                suffixCategory = parts.suffixCategory,
                nameLower = rawName.lowercase(Locale.ROOT),
                ratingScore = runCatching { ratingSelector(item) }.getOrDefault(0.0),
            )
        }
    }

    /**
     * Build dynamic facet lists (qualities, prefixes, suffixes) from the prepared entries.
     */
    fun <T> extractFacets(
        entries: List<ParsedEquipEntry<T>>,
        noPrefixLabel: String,
        noSuffixLabel: String,
    ): EquipFilterFacets {
        if (entries.isEmpty()) return EquipFilterFacets()

        val typeMap = linkedMapOf<EquipCategoryType, Pair<String, Int>>()
        val qualityMap = linkedMapOf<EquipmentQuality, Pair<String, Int>>()
        val prefixMap = linkedMapOf<String, Pair<AffixColorCategory, Int>>()
        val suffixMap = linkedMapOf<String, Pair<AffixColorCategory, Int>>()

        for (e in entries) {
            if (e.equipType != EquipCategoryType.OTHER) {
                val prevT = typeMap[e.equipType]
                typeMap[e.equipType] = (prevT?.first ?: e.equipTypeLabel.ifBlank { e.equipType.zhLabel }) to ((prevT?.second ?: 0) + 1)
            }
            if (e.quality != EquipmentQuality.UNKNOWN) {
                val prev = qualityMap[e.quality]
                qualityMap[e.quality] = (prev?.first ?: e.qualityLabel) to ((prev?.second ?: 0) + 1)
            }
            val prevP = prefixMap[e.prefixKey]
            prefixMap[e.prefixKey] = (prevP?.first ?: e.prefixCategory) to ((prevP?.second ?: 0) + 1)

            val prevS = suffixMap[e.suffixKey]
            suffixMap[e.suffixKey] = (prevS?.first ?: e.suffixCategory) to ((prevS?.second ?: 0) + 1)
        }

        val types = typeMap.entries
            .map { (t, pair) -> TypeFacet(type = t, label = pair.first, count = pair.second) }
            .sortedBy { it.type.ordinal }

        val qualities = qualityMap.entries
            .map { (q, pair) -> QualityFacet(quality = q, label = pair.first, count = pair.second) }
            .sortedWith(compareByDescending<QualityFacet> { it.quality.grade }.thenByDescending { it.quality.ordinal })

        val prefixes = prefixMap.entries
            .map { (key, pair) ->
                AffixFacet(
                    key = key,
                    label = if (key == EquipFilterState.NO_AFFIX) noPrefixLabel else key,
                    category = pair.first,
                    count = pair.second,
                )
            }
            .sortedWith(
                compareBy<AffixFacet> { it.key == EquipFilterState.NO_AFFIX }
                    .thenByDescending { it.count }
                    .thenBy { it.label.lowercase(Locale.ROOT) },
            )

        val suffixes = suffixMap.entries
            .map { (key, pair) ->
                AffixFacet(
                    key = key,
                    label = if (key == EquipFilterState.NO_AFFIX) noSuffixLabel else key,
                    category = pair.first,
                    count = pair.second,
                )
            }
            .sortedWith(
                compareBy<AffixFacet> { it.key == EquipFilterState.NO_AFFIX }
                    .thenByDescending { it.count }
                    .thenBy { it.label.lowercase(Locale.ROOT) },
            )

        return EquipFilterFacets(
            types = types,
            qualities = qualities,
            prefixes = prefixes,
            suffixes = suffixes,
        )
    }

    /**
     * Apply filters and sorting to [entries] and return the resulting items.
     */
    fun <T> apply(
        entries: List<ParsedEquipEntry<T>>,
        state: EquipFilterState,
    ): List<T> {
        if (entries.isEmpty()) return emptyList()

        val filtered = if (!state.hasActiveFilters) {
            entries
        } else {
            val keywords = state.keywordList
            entries.filter { e ->
                (state.selectedTypes.isEmpty() || e.equipType in state.selectedTypes) &&
                    (state.selectedQualities.isEmpty() || e.quality in state.selectedQualities) &&
                    (state.selectedPrefixes.isEmpty() || e.prefixKey in state.selectedPrefixes) &&
                    (state.selectedSuffixes.isEmpty() || e.suffixKey in state.selectedSuffixes) &&
                    (keywords.isEmpty() || keywords.all { e.nameLower.contains(it) })
            }
        }

        val sorted = when (state.sort) {
            EquipSortOption.DEFAULT -> filtered
            EquipSortOption.QUALITY_DESC -> filtered.sortedWith(
                compareByDescending<ParsedEquipEntry<T>> { it.quality.grade }
                    .thenByDescending { it.quality.ordinal }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.QUALITY_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.quality.grade }
                    .thenBy { it.quality.ordinal }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.PREFIX_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.prefixKey == EquipFilterState.NO_AFFIX }
                    .thenBy { it.prefixKey.lowercase(Locale.ROOT) }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.SUFFIX_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.suffixKey == EquipFilterState.NO_AFFIX }
                    .thenBy { it.suffixKey.lowercase(Locale.ROOT) }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.NAME_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.nameLower }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.RATING_DESC -> filtered.sortedWith(
                compareByDescending<ParsedEquipEntry<T>> { it.ratingScore }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
        }

        return sorted.map { it.item }
    }
}
