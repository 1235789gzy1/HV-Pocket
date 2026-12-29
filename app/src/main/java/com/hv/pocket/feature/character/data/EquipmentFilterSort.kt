package com.hv.pocket.feature.character.data

import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.AffixColorCategory
import com.hv.pocket.core.hv.i18n.EquipAffixDisplayMode
import com.hv.pocket.core.hv.i18n.EquipmentTextTranslator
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
 * 护甲材质细分（布甲：棉布/薄纱/丝绸/铁丝/相位；轻甲：皮革/龙皮/凯夫拉/暗影；重甲：板甲/锁链/动力/反应）。
 */
enum class ArmorMaterial(
    val zhLabel: String,
    val enLabel: String,
    val categoryType: EquipCategoryType,
) {
    COTTON("棉布", "Cotton", EquipCategoryType.CLOTH),
    GOSSAMER("薄纱", "Gossamer", EquipCategoryType.CLOTH),
    SILK("丝绸", "Silk", EquipCategoryType.CLOTH),
    IRONSILK("铁丝", "Ironsilk", EquipCategoryType.CLOTH),
    PHASE("相位", "Phase", EquipCategoryType.CLOTH),
    LEATHER("皮革", "Leather", EquipCategoryType.LIGHT),
    DRAKEHIDE("龙皮", "Drakehide", EquipCategoryType.LIGHT),
    KEVLAR("凯夫拉", "Kevlar", EquipCategoryType.LIGHT),
    SHADE("暗影", "Shade", EquipCategoryType.LIGHT),
    PLATE("板甲", "Plate", EquipCategoryType.HEAVY),
    CHAINMAIL("锁链", "Chainmail", EquipCategoryType.HEAVY),
    POWER("动力", "Power", EquipCategoryType.HEAVY),
    REACTIVE("反应", "Reactive", EquipCategoryType.HEAVY),
    ;

    fun label(isZh: Boolean): String = if (isZh) zhLabel else enLabel

    companion object {
        private val PATTERNS: List<Pair<Regex, ArmorMaterial>> = listOf(
            Regex("""\bIronsilk\b""", RegexOption.IGNORE_CASE) to IRONSILK,
            Regex("""\bPhase\b""", RegexOption.IGNORE_CASE) to PHASE,
            Regex("""\bGossamer\b""", RegexOption.IGNORE_CASE) to GOSSAMER,
            Regex("""\bCotton\b""", RegexOption.IGNORE_CASE) to COTTON,
            Regex("""\bSilk\b""", RegexOption.IGNORE_CASE) to SILK,
            Regex("""\b(?:Drakehide|Dragonhide)\b""", RegexOption.IGNORE_CASE) to DRAKEHIDE,
            Regex("""\bKevlar\b""", RegexOption.IGNORE_CASE) to KEVLAR,
            Regex("""\bShade\b""", RegexOption.IGNORE_CASE) to SHADE,
            Regex("""\bLeather\b""", RegexOption.IGNORE_CASE) to LEATHER,
            Regex("""\bChainmail\b|\bChain\b""", RegexOption.IGNORE_CASE) to CHAINMAIL,
            Regex("""\bReactive\b""", RegexOption.IGNORE_CASE) to REACTIVE,
            Regex("""\bPower\b""", RegexOption.IGNORE_CASE) to POWER,
            Regex("""\bPlate\b""", RegexOption.IGNORE_CASE) to PLATE,
        )

        fun detect(rawName: String, equipType: EquipCategoryType): ArmorMaterial? {
            if (equipType != EquipCategoryType.CLOTH &&
                equipType != EquipCategoryType.LIGHT &&
                equipType != EquipCategoryType.HEAVY
            ) return null
            val name = rawName.trim()
            if (name.isEmpty()) return null
            return PATTERNS.firstOrNull { (regex, _) -> regex.containsMatchIn(name) }?.second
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
    PREFIX_DESC,
    SUFFIX_ASC,
    SUFFIX_DESC,
    NAME_ASC,
    NAME_DESC,
    /** 按装备评分（千分制 0..1000）从高到低。 */
    RATING_DESC,
    /** 按装备评分从低到高。 */
    RATING_ASC,
    /** 按对当前玩家预估提升从高到低（含 +100 级魂绑权重，仅供参考）。 */
    UPGRADE_DESC,
    /** 按对当前玩家预估提升从低到高。 */
    UPGRADE_ASC,
    ;

    /** 是否有可比较的排序键（用于 UI 显示当前排序）。 */
    val isNameSort: Boolean get() = this == NAME_ASC || this == NAME_DESC

    val isDescending: Boolean
        get() = when (this) {
            QUALITY_DESC, PREFIX_DESC, SUFFIX_DESC, NAME_DESC, RATING_DESC, UPGRADE_DESC -> true
            else -> false
        }

    fun toggleDirection(): EquipSortOption = when (this) {
        DEFAULT -> DEFAULT
        QUALITY_DESC -> QUALITY_ASC
        QUALITY_ASC -> QUALITY_DESC
        PREFIX_ASC -> PREFIX_DESC
        PREFIX_DESC -> PREFIX_ASC
        SUFFIX_ASC -> SUFFIX_DESC
        SUFFIX_DESC -> SUFFIX_ASC
        NAME_ASC -> NAME_DESC
        NAME_DESC -> NAME_ASC
        RATING_DESC -> RATING_ASC
        RATING_ASC -> RATING_DESC
        UPGRADE_DESC -> UPGRADE_ASC
        UPGRADE_ASC -> UPGRADE_DESC
    }
}

/**
 * Filter & sort state for an equipment list.
 * Empty sets mean "no filter applied" (show all) for that dimension.
 */
data class EquipFilterState(
    val sort: EquipSortOption = EquipSortOption.DEFAULT,
    val selectedTypes: Set<EquipCategoryType> = emptySet(),
    val selectedMaterials: Set<ArmorMaterial> = emptySet(),
    val selectedQualities: Set<EquipmentQuality> = emptySet(),
    val selectedPrefixes: Set<String> = emptySet(),
    val selectedSuffixes: Set<String> = emptySet(),
    /** 名称关键词（逗号分隔，需全部命中；支持中英文，例如 "相位, 弗瑞尔" 或 "cotton, phase"）。 */
    val nameKeywords: String = "",
    /** 等级范围下限（含，null 表示不限）。 */
    val minLevel: Int? = null,
    /** 等级范围上限（含，null 表示不限）。 */
    val maxLevel: Int? = null,
) {
    /** 拆分后的关键词列表（小写、去重、去空）。 */
    val keywordList: List<String>
        get() = nameKeywords.split(",", "，")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

    val hasLevelFilter: Boolean
        get() = minLevel != null || maxLevel != null

    val hasActiveFilters: Boolean
        get() = selectedTypes.isNotEmpty() ||
            selectedMaterials.isNotEmpty() ||
            selectedQualities.isNotEmpty() ||
            selectedPrefixes.isNotEmpty() ||
            selectedSuffixes.isNotEmpty() ||
            keywordList.isNotEmpty() ||
            hasLevelFilter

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

data class MaterialFacet(
    val material: ArmorMaterial,
    val label: String,
    val categoryLabel: String,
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
    val materials: List<MaterialFacet> = emptyList(),
    val qualities: List<QualityFacet> = emptyList(),
    val prefixes: List<AffixFacet> = emptyList(),
    val suffixes: List<AffixFacet> = emptyList(),
    val minLevel: Int? = null,
    val maxLevel: Int? = null,
)

/**
 * Pre-parsed metadata for a single equipment entry, used for fast filtering & sorting.
 */
data class ParsedEquipEntry<T>(
    val item: T,
    val originalIndex: Int,
    val equipType: EquipCategoryType = EquipCategoryType.OTHER,
    val equipTypeLabel: String = "",
    val armorMaterial: ArmorMaterial? = null,
    val armorMaterialLabel: String = "",
    val quality: EquipmentQuality,
    val qualityLabel: String,
    val prefixKey: String,
    val prefixCategory: AffixColorCategory,
    val suffixKey: String,
    val suffixCategory: AffixColorCategory,
    /** 小写后的原始英文名，用于按名称排序。 */
    val nameLower: String = "",
    /** 小写后的中英文联合检索串（原始英文名 + 译后品质/前缀/底材/后缀 + 材质名），用于关键词筛选。 */
    val searchTextLower: String = "",
    /** 装备评分（0..1000），用于「按评分」排序。 */
    val ratingScore: Double = 0.0,
    /** 对当前玩家的近似提升估算分（用于「按提升」排序）。 */
    val upgradeScore: Double = -9999.0,
    /** 装备等级（null 表示无等级/未加载详情）。 */
    val level: Int? = null,
)

/**
 * Pure filter & sort engine for equipment lists.
 * Reuses [EquipmentTextTranslator.parseStyledParts] so quality, prefix, and suffix
 * recognition matches the UI rendering 100%.
 */
object EquipmentFilterSortEngine {

    private val REGEX_EQUIP_LEVEL = Regex("""Level\s+(\d+)""", RegexOption.IGNORE_CASE)

    /** 从 `EquipmentDetail.levelOrTier` 中提取数字等级（如 `"Level 500"` -> `500`；`"Level Unassigned"` -> `null`）。 */
    fun parseEquipLevel(levelOrTier: String?): Int? =
        levelOrTier?.let { REGEX_EQUIP_LEVEL.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

    /**
     * Pre-parse a list of equipment items into [ParsedEquipEntry] records.
     */
    fun <T> prepare(
        items: List<T>,
        language: String,
        nameSelector: (T) -> String,
        qualitySelector: (T) -> EquipmentQuality,
        affixDisplayMode: EquipAffixDisplayMode = EquipAffixDisplayMode.NAME_AND_EFFECT,
        /** 评分取值器（0..1000），用于「按评分」排序。 */
        ratingSelector: (T) -> Double = { 0.0 },
        /** 对当前玩家提升估算取值器，用于「按提升」排序。 */
        upgradeSelector: (T) -> Double = { -9999.0 },
        /** 装备类型提示（来自详情的 category 字段，可选）。 */
        categorySelector: (T) -> String? = { null },
        /** 装备等级取值器（可选，null 表示无等级或未加载详情）。 */
        levelSelector: (T) -> Int? = { null },
    ): List<ParsedEquipEntry<T>> {
        val isZh = HvDictionary.isZh(language)
        return items.mapIndexed { index, item ->
            val rawName = nameSelector(item)
            val qualityHint = qualitySelector(item)
            val parts = EquipmentTextTranslator.parseStyledParts(rawName, qualityHint, language, affixDisplayMode)
            val prefixKey = parts.prefixText.trim().ifEmpty { EquipFilterState.NO_AFFIX }
            val suffixKey = parts.suffixText.trim().ifEmpty { EquipFilterState.NO_AFFIX }
            val equipType = EquipCategoryType.detect(runCatching { categorySelector(item) }.getOrNull(), rawName)
            val armorMaterial = ArmorMaterial.detect(rawName, equipType)
            val armorMaterialLabel = armorMaterial?.label(isZh).orEmpty()
            val searchText = buildString {
                append(rawName)
                if (parts.qualityLabel.isNotBlank()) { append(' '); append(parts.qualityLabel) }
                if (parts.prefixText.isNotBlank()) { append(' '); append(parts.prefixText) }
                if (parts.coreText.isNotBlank()) { append(' '); append(parts.coreText) }
                if (parts.suffixText.isNotBlank()) { append(' '); append(parts.suffixText) }
                if (armorMaterialLabel.isNotBlank()) { append(' '); append(armorMaterialLabel) }
            }.lowercase(Locale.ROOT)
            ParsedEquipEntry(
                item = item,
                originalIndex = index,
                equipType = equipType,
                equipTypeLabel = equipType.label(isZh),
                armorMaterial = armorMaterial,
                armorMaterialLabel = armorMaterialLabel,
                quality = parts.quality,
                qualityLabel = parts.qualityLabel.ifBlank { parts.quality.label },
                prefixKey = prefixKey,
                prefixCategory = parts.prefixCategory,
                suffixKey = suffixKey,
                suffixCategory = parts.suffixCategory,
                nameLower = rawName.lowercase(Locale.ROOT),
                searchTextLower = searchText,
                ratingScore = runCatching { ratingSelector(item) }.getOrDefault(0.0),
                upgradeScore = runCatching { upgradeSelector(item) }.getOrDefault(-9999.0),
                level = runCatching { levelSelector(item) }.getOrNull(),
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
        val materialMap = linkedMapOf<ArmorMaterial, Triple<String, String, Int>>()
        val qualityMap = linkedMapOf<EquipmentQuality, Pair<String, Int>>()
        val prefixMap = linkedMapOf<String, Pair<AffixColorCategory, Int>>()
        val suffixMap = linkedMapOf<String, Pair<AffixColorCategory, Int>>()

        var minLv: Int? = null
        var maxLv: Int? = null

        for (e in entries) {
            e.level?.let { lv ->
                minLv = if (minLv == null) lv else minOf(minLv!!, lv)
                maxLv = if (maxLv == null) lv else maxOf(maxLv!!, lv)
            }
            if (e.equipType != EquipCategoryType.OTHER) {
                val prevT = typeMap[e.equipType]
                typeMap[e.equipType] = (prevT?.first ?: e.equipTypeLabel.ifBlank { e.equipType.zhLabel }) to ((prevT?.second ?: 0) + 1)
            }
            e.armorMaterial?.let { mat ->
                val prevM = materialMap[mat]
                materialMap[mat] = Triple(
                    prevM?.first ?: e.armorMaterialLabel.ifBlank { mat.zhLabel },
                    prevM?.second ?: e.equipTypeLabel.ifBlank { mat.categoryType.zhLabel },
                    (prevM?.third ?: 0) + 1,
                )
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

        val materials = materialMap.entries
            .map { (m, triple) ->
                MaterialFacet(
                    material = m,
                    label = triple.first,
                    categoryLabel = triple.second,
                    count = triple.third,
                )
            }
            .sortedBy { it.material.ordinal }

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
            materials = materials,
            qualities = qualities,
            prefixes = prefixes,
            suffixes = suffixes,
            minLevel = minLv,
            maxLevel = maxLv,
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
                    (state.selectedMaterials.isEmpty() || (e.armorMaterial != null && e.armorMaterial in state.selectedMaterials)) &&
                    (state.selectedQualities.isEmpty() || e.quality in state.selectedQualities) &&
                    (state.selectedPrefixes.isEmpty() || e.prefixKey in state.selectedPrefixes) &&
                    (state.selectedSuffixes.isEmpty() || e.suffixKey in state.selectedSuffixes) &&
                    (keywords.isEmpty() || keywords.all { (e.searchTextLower.ifEmpty { e.nameLower }).contains(it) }) &&
                    (!state.hasLevelFilter || (
                        e.level != null &&
                            (state.minLevel == null || e.level >= state.minLevel) &&
                            (state.maxLevel == null || e.level <= state.maxLevel)
                        ))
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
            EquipSortOption.PREFIX_DESC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.prefixKey == EquipFilterState.NO_AFFIX }
                    .thenByDescending { it.prefixKey.lowercase(Locale.ROOT) }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.SUFFIX_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.suffixKey == EquipFilterState.NO_AFFIX }
                    .thenBy { it.suffixKey.lowercase(Locale.ROOT) }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.SUFFIX_DESC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.suffixKey == EquipFilterState.NO_AFFIX }
                    .thenByDescending { it.suffixKey.lowercase(Locale.ROOT) }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.NAME_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.nameLower }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.NAME_DESC -> filtered.sortedWith(
                compareByDescending<ParsedEquipEntry<T>> { it.nameLower }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.RATING_DESC -> filtered.sortedWith(
                compareByDescending<ParsedEquipEntry<T>> { it.ratingScore }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.RATING_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.ratingScore }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.UPGRADE_DESC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.upgradeScore <= -900.0 }
                    .thenByDescending { it.upgradeScore }
                    .thenByDescending { it.ratingScore }
                    .thenByDescending { it.quality.grade }
                    .thenBy { it.originalIndex },
            )
            EquipSortOption.UPGRADE_ASC -> filtered.sortedWith(
                compareBy<ParsedEquipEntry<T>> { it.upgradeScore <= -900.0 }
                    .thenBy { it.upgradeScore }
                    .thenByDescending { it.ratingScore }
                    .thenBy { it.originalIndex },
            )
        }

        return sorted.map { it.item }
    }
}
