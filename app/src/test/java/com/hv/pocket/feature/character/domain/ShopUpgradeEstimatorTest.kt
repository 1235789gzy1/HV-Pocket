package com.hv.pocket.feature.character.domain

import com.hv.pocket.feature.character.data.EquipStatEntry
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.BuildProfile
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.CharacterBaseline
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.ContentScenario
import com.hv.pocket.feature.character.domain.LoadoutAdvisorEngine.SlotCandidate
import com.hv.pocket.feature.character.domain.ShopUpgradeEstimator.LevelAccessTier
import com.hv.pocket.feature.character.domain.ShopUpgradeEstimator.PlayerUpgradeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopUpgradeEstimatorTest {

    @Test
    fun levelAccessibilityFollowsSoulboundPlus100ProgressiveCurve() {
        val (t0, p0) = ShopUpgradeEstimator.computeLevelAccessibility(0)
        val (t20, p20) = ShopUpgradeEstimator.computeLevelAccessibility(20)
        val (t80, p80) = ShopUpgradeEstimator.computeLevelAccessibility(80)
        val (t100, p100) = ShopUpgradeEstimator.computeLevelAccessibility(100)
        val (t150, p150) = ShopUpgradeEstimator.computeLevelAccessibility(150)

        assertEquals(LevelAccessTier.DIRECT, t0)
        assertEquals(0.0, p0, 0.01)

        assertEquals(LevelAccessTier.SOULBOUND_REQUIRED, t20)
        assertEquals(LevelAccessTier.SOULBOUND_REQUIRED, t80)
        assertEquals(LevelAccessTier.SOULBOUND_REQUIRED, t100)
        assertTrue("Higher excess within +100 should have steeper penalty", p20 < p80 && p80 < p100)

        assertEquals(LevelAccessTier.OVER_SOULBOUND_CAP, t150)
        assertTrue("Exceeding +100 Soulbound cap should incur heavy penalty", p150 > p100 + 8.0)
    }

    @Test
    fun highLevelGodRollCanOvercomeSoulboundPenaltyWhileWrongBuildSinks() {
        val currentWeapon = SlotCandidate(
            slotId = 1, slotName = "Main Hand", equipId = 1L,
            name = "Superior Estoc of Balance", quality = EquipmentQuality.SUPERIOR,
            isCurrentlyEquipped = true,
            detail = EquipmentDetail(
                equipId = 1L, name = "Superior Estoc of Balance",
                quality = EquipmentQuality.SUPERIOR, category = "Two-handed Weapon",
                levelOrTier = "Level 220",
                combatStats = listOf(
                    EquipStatEntry("Attack Damage", "+650", "Base: 105"),
                    EquipStatEntry("Attack Accuracy", "+90", "Base: 105"),
                ),
            ),
        )
        val armor = (3..7).associateWith { s ->
            SlotCandidate(
                slotId = s, slotName = "Slot $s", equipId = 10L + s,
                name = "Exquisite Power Armor of Slaughter", quality = EquipmentQuality.EXQUISITE,
                isCurrentlyEquipped = true,
                detail = EquipmentDetail(
                    equipId = 10L + s, name = "Exquisite Power Armor of Slaughter",
                    quality = EquipmentQuality.EXQUISITE, category = "Heavy Armor",
                    levelOrTier = "Level 220",
                    combatStats = listOf(EquipStatEntry("Physical Mitigation", "+5%", "Base: 140")),
                ),
            )
        }
        val ctx = PlayerUpgradeContext(
            playerLevel = 250,
            isIsekai = false,
            profile = BuildProfile.MELEE_2H,
            scenario = ContentScenario.ARENA_DAILY,
            baseline = CharacterBaseline(playerLevel = 250, baseAttackDamage = 400.0, baseAttackAccuracy = 200.0),
            equippedBySlot = mapOf(1 to currentWeapon) + armor,
        )

        // +70 级极品无双大剑（可魂绑跨级穿，属性远超当前）
        val godPlus70 = ShopUpgradeEstimator.estimate(
            equipId = 100L,
            name = "Peerless Ethereal Estoc of Slaughter",
            quality = EquipmentQuality.PEERLESS,
            detail = EquipmentDetail(
                equipId = 100L, name = "Peerless Ethereal Estoc of Slaughter",
                quality = EquipmentQuality.PEERLESS, category = "Two-handed Weapon",
                levelOrTier = "Level 320",
                combatStats = listOf(
                    EquipStatEntry("Attack Damage", "+1500", "Base: 200"),
                    EquipStatEntry("Attack Accuracy", "+210", "Base: 200"),
                ),
            ),
            ctx = ctx,
        )!!

        // 可直穿但略逊一筹的同级装备
        val mediocreDirect = ShopUpgradeEstimator.estimate(
            equipId = 101L,
            name = "Exquisite Estoc of Balance",
            quality = EquipmentQuality.EXQUISITE,
            detail = EquipmentDetail(
                equipId = 101L, name = "Exquisite Estoc of Balance",
                quality = EquipmentQuality.EXQUISITE, category = "Two-handed Weapon",
                levelOrTier = "Level 240",
                combatStats = listOf(
                    EquipStatEntry("Attack Damage", "+780", "Base: 135"),
                    EquipStatEntry("Attack Accuracy", "+105", "Base: 135"),
                ),
            ),
            ctx = ctx,
        )!!

        // 不兼容流派（物理 2H 遇到布甲）
        val wrongBuild = ShopUpgradeEstimator.estimate(
            equipId = 102L,
            name = "Peerless Radiant Phase Robe of Surtr",
            quality = EquipmentQuality.PEERLESS,
            detail = EquipmentDetail(
                equipId = 102L, name = "Peerless Radiant Phase Robe of Surtr",
                quality = EquipmentQuality.PEERLESS, category = "Cloth Armor",
                levelOrTier = "Level 240",
            ),
            ctx = ctx,
        )!!

        assertEquals(LevelAccessTier.SOULBOUND_REQUIRED, godPlus70.accessTier)
        assertEquals(70, godPlus70.levelExcess)
        assertTrue("Exceptional +70 Lv Peerless (${godPlus70.sortScore}) should still beat mediocre direct upgrade (${mediocreDirect.sortScore})",
            godPlus70.sortScore > mediocreDirect.sortScore)
        assertFalse(wrongBuild.isCompatible)
        assertTrue(wrongBuild.sortScore < -900.0)
    }
}
