package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.EquipStatEntry
import com.hv.pocket.feature.character.data.EquipStatGroup
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.AdvisorConfig
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.CharacterBaseline
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.ContentScenario
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.EvaluationMode
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.SlotCandidate
import com.hv.pocket.feature.character.domain.MageDamageCalculator.MageElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadoutAdvisorEngineTest {

    private fun makeCandidate(
        slot: Int,
        id: Long,
        name: String,
        quality: EquipmentQuality,
        category: String,
        levelOrTier: String = "Soulbound (25/25)",
        burden: String = "0",
        interference: String = "0",
        combatStats: List<EquipStatEntry> = emptyList(),
        groups: List<EquipStatGroup> = emptyList(),
        equipped: Boolean = false,
    ): SlotCandidate = SlotCandidate(
        slotId = slot,
        slotName = "Slot $slot",
        equipId = id,
        name = name,
        quality = quality,
        isCurrentlyEquipped = equipped,
        detail = EquipmentDetail(
            equipId = id,
            name = name,
            quality = quality,
            category = category,
            levelOrTier = levelOrTier,
            burden = burden,
            interference = interference,
            combatStats = combatStats,
            statGroups = groups,
        ),
    )

    @Test
    fun mageDualMultiplierBalancesBaseMagicDamageAndEdbByLivePanel() {
        // 玩家裸面板已有很高火伤 EDB (+280%) 但基础魔伤较低 (500)：Destruction（高基础魔伤）应击败只加少量 EDB 的火杖
        val destructionStaff = makeCandidate(
            slot = 1, id = 101L,
            name = "Peerless Fiery Redwood Staff of Destruction",
            quality = EquipmentQuality.PEERLESS, category = "Staff",
            combatStats = listOf(
                EquipStatEntry("Magic Damage", "+900", "Base: 200"),
                EquipStatEntry("Magic Accuracy", "+120", "Base: 200"),
            ),
            groups = listOf(EquipStatGroup("Spell Damage", listOf(EquipStatEntry("Fire", "+40%", null)))),
        )
        val edbOnlyStaff = makeCandidate(
            slot = 1, id = 102L,
            name = "Peerless Fiery Redwood Staff of Surtr",
            quality = EquipmentQuality.PEERLESS, category = "Staff",
            combatStats = listOf(
                EquipStatEntry("Magic Damage", "+420", "Base: 200"),
                EquipStatEntry("Magic Accuracy", "+120", "Base: 200"),
            ),
            groups = listOf(EquipStatGroup("Spell Damage", listOf(EquipStatEntry("Fire", "+85%", null)))),
            equipped = true,
        )
        val clothSlots = (3..7).associateWith { s ->
            listOf(
                makeCandidate(
                    slot = s, id = 200L + s,
                    name = "Peerless Radiant Phase Cap of Surtr",
                    quality = EquipmentQuality.PEERLESS, category = "Cloth Armor",
                    combatStats = listOf(EquipStatEntry("Magic Damage", "+60", "Base: 200")),
                    equipped = true,
                ),
            )
        }
        val candidates = mapOf(1 to listOf(destructionStaff, edbOnlyStaff)) + clothSlots
        val cfg = AdvisorConfig(
            profile = BuildProfile.MAGE_FIRE,
            scenario = ContentScenario.ARENA_DAILY,
            evalMode = EvaluationMode.CURRENT,
            baseline = CharacterBaseline(
                playerLevel = 450,
                baseMagicDamage = 500.0,
                baseElemBonusPct = mapOf(MageElement.FIRE to 280.0),
                baseElementalProf = 820.0,
                baseMagicAccuracy = 1200.0,
            ),
        )

        val out = LoadoutAdvisorEngine.advise(candidates, cfg)
        assertTrue(out.plans.isNotEmpty())
        assertEquals(101L, out.plans.first().slots[1]?.equipId)
        assertTrue("Expected positive DPS gain vs current", out.plans.first().summary.dpsDeltaPct > 0.0)
    }

    @Test
    fun currentModePenalizesUnscaledFixedLowLevelVsSoulboundWhileEndgameModeFavorsPeerlessCeiling() {
        val forgedExquisite = makeCandidate(
            slot = 1, id = 301L,
            name = "Exquisite Ethereal Estoc of Slaughter",
            quality = EquipmentQuality.EXQUISITE, category = "Two-handed Weapon",
            levelOrTier = "Tier 10/10/10",
            combatStats = listOf(
                EquipStatEntry("Attack Damage", "+1450", "Base: 155"),
                EquipStatEntry("Attack Accuracy", "+180", "Base: 155"),
            ),
            equipped = true,
        )
        val rawLowLvPeerless = makeCandidate(
            slot = 1, id = 302L,
            name = "Peerless Ethereal Estoc of Slaughter",
            quality = EquipmentQuality.PEERLESS, category = "Two-handed Weapon",
            levelOrTier = "Level 80",
            combatStats = listOf(
                EquipStatEntry("Attack Damage", "+520", "Base: 200"),
                EquipStatEntry("Attack Accuracy", "+115", "Base: 200"),
            ),
        )
        val armor = (3..7).associateWith { s ->
            listOf(
                makeCandidate(
                    slot = s, id = 400L + s,
                    name = "Legendary Savage Power Armor of Slaughter",
                    quality = EquipmentQuality.LEGENDARY, category = "Heavy Armor",
                    combatStats = listOf(EquipStatEntry("Physical Mitigation", "+8%", "Base: 190")),
                    equipped = true,
                ),
            )
        }
        val candidates = mapOf(1 to listOf(forgedExquisite, rawLowLvPeerless)) + armor
        val baseCfg = AdvisorConfig(
            profile = BuildProfile.MELEE_2H,
            scenario = ContentScenario.ARENA_DAILY,
            baseline = CharacterBaseline(playerLevel = 450, baseAttackDamage = 500.0, baseAttackAccuracy = 300.0),
        )

        val currentOut = LoadoutAdvisorEngine.advise(candidates, baseCfg.copy(evalMode = EvaluationMode.CURRENT))
        assertEquals("Current mode should prefer usable Lv.450 Soulbound weapon over unscaled Lv.80 drop",
            301L, currentOut.plans.first().slots[1]?.equipId)

        val endgameOut = LoadoutAdvisorEngine.advise(candidates, baseCfg.copy(evalMode = EvaluationMode.ENDGAME_BASE))
        assertEquals("Endgame Base mode should project Lv.80 Peerless to Lv.500 max forge and rank it #1",
            302L, endgameOut.plans.first().slots[1]?.equipId)
    }

    @Test
    fun towerScenarioWeightsSurvivalMoreThanGrindfest() {
        assertTrue(ContentScenario.TOWER_IW.survivalWeight > ContentScenario.GRINDFEST.survivalWeight)
        assertTrue(ContentScenario.GRINDFEST.dpsWeight > ContentScenario.TOWER_IW.dpsWeight)
        assertTrue(ContentScenario.RING_OF_BLOOD.survivalWeight > ContentScenario.ARENA_DAILY.survivalWeight)
    }
}
