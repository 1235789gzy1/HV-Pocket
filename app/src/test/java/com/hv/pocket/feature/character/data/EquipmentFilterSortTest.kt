package com.hv.pocket.feature.character.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentFilterSortTest {

    private data class DummyEquip(
        val id: Long,
        val name: String,
        val quality: EquipmentQuality = EquipmentQuality.fromName(name),
    )

    private val sampleItems = listOf(
        DummyEquip(1L, "Peerless Fiery Oak Staff of Destruction"),
        DummyEquip(2L, "Exquisite Redwood Staff of Destruction"),
        DummyEquip(3L, "Legendary Tempestuous Redwood Staff of Freyr"),
        DummyEquip(4L, "Superior Cotton Robe"),
        DummyEquip(5L, "Magnificent Savage Katana of Slaughter"),
    )

    @Test
    fun extractFacets_groupsQualitiesPrefixesAndSuffixesInChinese() {
        val prepared = EquipmentFilterSortEngine.prepare(
            items = sampleItems,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
        )
        val facets = EquipmentFilterSortEngine.extractFacets(
            entries = prepared,
            noPrefixLabel = "无前缀",
            noSuffixLabel = "无后缀",
        )

        // Qualities ordered from highest to lowest
        assertEquals(
            listOf(
                EquipmentQuality.PEERLESS,
                EquipmentQuality.LEGENDARY,
                EquipmentQuality.MAGNIFICENT,
                EquipmentQuality.EXQUISITE,
                EquipmentQuality.SUPERIOR,
            ),
            facets.qualities.map { it.quality },
        )
        assertEquals("无双", facets.qualities.first().label)

        // Prefixes: 3 distinct prefixes + "无前缀" at the end with count 2
        val noPrefixFacet = facets.prefixes.last()
        assertEquals(EquipFilterState.NO_AFFIX, noPrefixFacet.key)
        assertEquals("无前缀", noPrefixFacet.label)
        assertEquals(2, noPrefixFacet.count)

        // Suffixes: "毁灭(法伤+)" has count 2 (first), "无后缀" is last with count 1
        assertEquals("毁灭(法伤+)", facets.suffixes.first().label)
        assertEquals(2, facets.suffixes.first().count)
        assertEquals(EquipFilterState.NO_AFFIX, facets.suffixes.last().key)
        assertEquals(1, facets.suffixes.last().count)
    }

    @Test
    fun apply_filtersByQualityPrefixAndSuffix() {
        val prepared = EquipmentFilterSortEngine.prepare(
            items = sampleItems,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
        )

        // Filter by multi-quality
        val byQuality = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(selectedQualities = setOf(EquipmentQuality.PEERLESS, EquipmentQuality.LEGENDARY)),
        )
        assertEquals(listOf(1L, 3L), byQuality.map { it.id })

        // Filter by suffix "毁灭(法伤+)"
        val bySuffix = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(selectedSuffixes = setOf("毁灭(法伤+)")),
        )
        assertEquals(listOf(1L, 2L), bySuffix.map { it.id })

        // Combined: suffix "毁灭(法伤+)" AND no prefix
        val combined = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(
                selectedPrefixes = setOf(EquipFilterState.NO_AFFIX),
                selectedSuffixes = setOf("毁灭(法伤+)"),
            ),
        )
        assertEquals(listOf(2L), combined.map { it.id })
    }

    @Test
    fun prepare_respectsEquipAffixDisplayModes() {
        val item = listOf(DummyEquip(10L, "Legendary Tempestuous Redwood Staff of the Elementalist"))

        val both = EquipmentFilterSortEngine.prepare(
            items = item,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
            affixDisplayMode = com.hv.pocket.core.hv.i18n.EquipAffixDisplayMode.NAME_AND_EFFECT,
        ).first()
        assertEquals("疾风(风法伤+)", both.prefixKey)
        assertEquals("元素使(元素熟练+)", both.suffixKey)

        val nameOnly = EquipmentFilterSortEngine.prepare(
            items = item,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
            affixDisplayMode = com.hv.pocket.core.hv.i18n.EquipAffixDisplayMode.NAME,
        ).first()
        assertEquals("疾风", nameOnly.prefixKey)
        assertEquals("元素使", nameOnly.suffixKey)

        val effectOnly = EquipmentFilterSortEngine.prepare(
            items = item,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
            affixDisplayMode = com.hv.pocket.core.hv.i18n.EquipAffixDisplayMode.EFFECT,
        ).first()
        assertEquals("风法伤+", effectOnly.prefixKey)
        assertEquals("元素熟练+", effectOnly.suffixKey)
    }

    @Test
    fun apply_sortsByQualityAndAffix() {
        val prepared = EquipmentFilterSortEngine.prepare(
            items = sampleItems,
            language = "en",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
        )

        val qualityDesc = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(sort = EquipSortOption.QUALITY_DESC),
        )
        assertEquals(listOf(1L, 3L, 5L, 2L, 4L), qualityDesc.map { it.id })

        val qualityAsc = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(sort = EquipSortOption.QUALITY_ASC),
        )
        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), qualityAsc.map { it.id })

        // Prefix sort: Fiery (1) < Savage (5) < Tempestuous (3), then no-prefix items (2, 4) by quality desc
        val prefixAsc = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(sort = EquipSortOption.PREFIX_ASC),
        )
        assertEquals(listOf(1L, 5L, 3L, 2L, 4L), prefixAsc.map { it.id })

        // Suffix sort: of Destruction (1, 2) < of Freyr (3) < of Slaughter (5), then no-suffix (4)
        val suffixAsc = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(sort = EquipSortOption.SUFFIX_ASC),
        )
        assertEquals(listOf(1L, 2L, 3L, 5L, 4L), suffixAsc.map { it.id })
        assertTrue(suffixAsc.last().id == 4L)
    }

    @Test
    fun armorMaterialFilterAndChineseKeywordSearchWork() {
        val armorItems = listOf(
            DummyEquip(1, "Legendary Radiant Phase Cap of Freyr", EquipmentQuality.LEGENDARY),
            DummyEquip(2, "Peerless Radiant Cotton Robe of Heimdall", EquipmentQuality.PEERLESS),
            DummyEquip(3, "Magnificent Shielding Gossamer Shoes of the Fox", EquipmentQuality.MAGNIFICENT),
            DummyEquip(4, "Exquisite Zircon Drakehide Breastplate of Protection", EquipmentQuality.EXQUISITE),
            DummyEquip(5, "Legendary Reinforced Power Helmet of Protection", EquipmentQuality.LEGENDARY),
            DummyEquip(6, "Legendary Fiery Oak Staff of Destruction", EquipmentQuality.LEGENDARY),
        )
        val prepared = EquipmentFilterSortEngine.prepare(
            items = armorItems,
            language = "zh",
            nameSelector = { it.name },
            qualitySelector = { it.quality },
        )
        val facets = EquipmentFilterSortEngine.extractFacets(prepared, "无前缀", "无后缀")

        // Weapons should not produce an armor material; all 5 armor materials should be detected
        assertEquals(
            setOf(
                ArmorMaterial.COTTON,
                ArmorMaterial.GOSSAMER,
                ArmorMaterial.PHASE,
                ArmorMaterial.DRAKEHIDE,
                ArmorMaterial.POWER,
            ),
            facets.materials.map { it.material }.toSet(),
        )

        // Filter by Phase material
        val phaseOnly = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(selectedMaterials = setOf(ArmorMaterial.PHASE)),
        )
        assertEquals(listOf(1L), phaseOnly.map { it.id })

        // Filter by Cotton + Phase
        val clothPair = EquipmentFilterSortEngine.apply(
            prepared,
            EquipFilterState(selectedMaterials = setOf(ArmorMaterial.COTTON, ArmorMaterial.PHASE)),
        )
        assertEquals(listOf(1L, 2L), clothPair.map { it.id })

        // Chinese keyword search ("相位", "棉布", "相位, 弗瑞尔") and English ("phase")
        assertEquals(
            listOf(1L),
            EquipmentFilterSortEngine.apply(prepared, EquipFilterState(nameKeywords = "相位")).map { it.id },
        )
        assertEquals(
            listOf(1L),
            EquipmentFilterSortEngine.apply(prepared, EquipFilterState(nameKeywords = "相位, 弗瑞尔")).map { it.id },
        )
        assertEquals(
            listOf(2L),
            EquipmentFilterSortEngine.apply(prepared, EquipFilterState(nameKeywords = "棉布")).map { it.id },
        )
        assertEquals(
            listOf(1L),
            EquipmentFilterSortEngine.apply(prepared, EquipFilterState(nameKeywords = "phase")).map { it.id },
        )
    }
}
