package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleRuleCodec
import com.hentaiverse.app.feature.battle.data.BattleVitals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class JpxConfigImporterTest {

    @Test
    fun `native battle rule json is not detected as jpx`() {
        val nativeRule = BattleRule(
            id = "r1",
            name = "Test",
            conditions = listOf(RuleCondition.PlayerSpiritActive()),
        ).withActions(listOf(RuleAction.BasicAction("attack")))
        val encoded = BattleRuleCodec.encodeRule(nativeRule)
        assertFalse(JpxConfigImporter.isJpxConfig(encoded))
    }

    @Test
    fun `converts single mode jpx json with new conditions and actions`() {
        val sample = """
            {
              "supports": [
                {"type":"item","name":"Spirit Gem","conditions":[{"key":"pSP","value":[0,0.9]}]},
                {"type":"spellSupport","name":"Regen","conditions":[{"key":"pEffects","value":[0,9999,"Channeling"]},{"key":"pEffects","value":[-1,50,"Regen"]}]},
                {"type":"toggle","name":"Spirit","toggled":true,"conditions":[{"key":"pOC","value":[6,10]}]},
                {"type":"stop","customMessage":"Can't use Health Elixir","conditions":[{"key":"pHP","value":[0,0.4]}]}
              ],
              "attacks": [
                {"type":"smartDebuff","name":"Imperil","conditions":[{"key":"tIgnoredEffects","value":[1,9999,"Imperiled"]}]},
                {"type":"skill","name":"Scan","conditions":[{"key":"pActionCounts","value":[0,0,"Scan"]}]},
                {"type":"skill","name":"Orbital Friendship Cannon","conditions":[{"key":"activeMonsters","value":[6,10]},{"key":"pOC","value":[9,10]},{"key":"pSpiritStatus","value":true}]},
                {"type":"skill","name":"Vital Strike","conditions":[{"key":"tName","value":"Yggdrasil"},{"key":"roundCurrent","value":[10,9999]}]},
                {"type":"normalAttack"}
              ]
            }
        """.trimIndent()

        assertTrue(JpxConfigImporter.isJpxConfig(sample))
        val modes = JpxConfigImporter.inspectModes(sample).getOrThrow()
        assertEquals(1, modes.size)
        assertEquals("SingleMode", modes[0].modeKey)

        val result = JpxConfigImporter.convert(sample).getOrThrow()
        assertEquals(1, result.rules.size)
        val children = result.rules[0].childRules
        assertEquals(9, children.size)

        // Spirit Gem: pSP <= 90%
        val spiritGem = children[0]
        assertTrue(spiritGem.conditions.contains(RuleCondition.PlayerVitalCompare(VitalKind.SP, CompareOp.LTE, 90)))
        assertEquals(RuleAction.UseItem("Spirit Gem"), spiritGem.effectiveActions.first())

        // Regen with Channeling + remaining <= 50
        val regen = children[1]
        assertTrue(regen.conditions.contains(RuleCondition.PlayerHasEffect("Channeling", negated = false)))
        assertTrue(regen.conditions.contains(RuleCondition.PlayerEffectDurationCompare("Regen", CompareOp.LTE, 50)))

        // Toggle Spirit: auto-adds PlayerSpiritActive(negated = true) + OC >= 150%
        val spiritToggle = children[2]
        assertTrue(spiritToggle.conditions.contains(RuleCondition.PlayerSpiritActive(negated = true)))
        assertTrue(spiritToggle.conditions.contains(RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 150)))
        assertEquals(RuleAction.BasicAction("spirit"), spiritToggle.effectiveActions.first())

        // Stop -> StopAllLoops + GuiAlert
        val stopRule = children[3]
        assertEquals(2, stopRule.effectiveActions.size)
        assertTrue(stopRule.effectiveActions[0] is RuleAction.StopAllLoops)
        assertTrue(stopRule.effectiveActions[1] is RuleAction.GuiAlert)

        // smartDebuff Imperil -> AllEnemiesHaveEffect(negated=true) + ByEffect targetFilter
        val imperil = children[4]
        assertTrue(imperil.conditions.contains(RuleCondition.AllEnemiesHaveEffect("Imperiled", negated = true)))
        val imperilAction = imperil.effectiveActions.first() as RuleAction.CastSkill
        assertEquals(RuleTargetFilter.ByEffect("Imperiled", negated = true), imperilAction.targetFilter)

        // Scan (only unsupported pActionCounts) -> auto-disabled for safety
        val scan = children[5]
        assertFalse(scan.enabled)
        assertEquals(1, result.disabledForSafetyCount)

        // OFC: monsters >= 6, OC >= 225%, Spirit active
        val ofc = children[6]
        assertTrue(ofc.conditions.contains(RuleCondition.EnemyCountCompare(CompareOp.GTE, 6)))
        assertTrue(ofc.conditions.contains(RuleCondition.PlayerVitalCompare(VitalKind.OVERCHARGE, CompareOp.GTE, 225)))
        assertTrue(ofc.conditions.contains(RuleCondition.PlayerSpiritActive(negated = false)))

        // Vital Strike: targetName Yggdrasil + round >= 10
        val vs = children[7]
        assertTrue(vs.conditions.contains(RuleCondition.TargetNameMatches("Yggdrasil")))
        assertTrue(vs.conditions.contains(RuleCondition.RoundCompare(CompareOp.GTE, 10)))

        // Round-trip through BattleRuleCodec
        val encoded = BattleRuleCodec.encodeRules(result.rules)
        val decoded = BattleRuleCodec.decodeImportedRules(encoded).getOrThrow()
        assertEquals(result.rules.size, decoded.size)
        assertEquals(children.size, decoded[0].childRules.size)
    }

    @Test
    fun `parses real cfgBattle_Persistent file if present`() {
        val candidates = listOf(
            File("tools/cfgBattle_Persistent.txt"),
            File("../tools/cfgBattle_Persistent.txt"),
        )
        val file = candidates.firstOrNull { it.exists() } ?: return
        val raw = file.readText(Charsets.UTF_8)

        assertTrue(JpxConfigImporter.isJpxConfig(raw))
        val modes = JpxConfigImporter.inspectModes(raw).getOrThrow()
        assertEquals(listOf("OneHanded_General", "OneHanded_Tower", "Staff_General"), modes.map { it.modeKey })

        val result = JpxConfigImporter.convert(raw).getOrThrow()
        assertEquals(3, result.rules.size)

        val oneHandedGeneral = result.rules[0]
        val oneHandedTower = result.rules[1]
        val staffGeneral = result.rules[2]

        assertTrue(oneHandedGeneral.enabled)
        assertFalse(oneHandedTower.enabled) // auto-disabled because OneHanded_General is also imported
        assertTrue(staffGeneral.enabled)

        assertTrue(oneHandedGeneral.conditions.contains(RuleCondition.WeaponCategoryIs("单手武器")))
        assertTrue(oneHandedTower.conditions.contains(RuleCondition.BattleTypeIs("塔楼")))
        assertTrue(staffGeneral.conditions.contains(RuleCondition.WeaponCategoryIs("法杖")))
        assertFalse(result.skippedConditionCounts.containsKey("battleTypes"))
        assertFalse(result.skippedConditionCounts.containsKey("tTypes"))
        assertFalse(result.skippedConditionCounts.containsKey("activeBosses"))
        assertFalse(result.skippedConditionCounts.containsKey("floor"))
        assertTrue(
            staffGeneral.childRules.any { r ->
                r.effectiveActions.any { a ->
                    (a as? RuleAction.CastSkill)?.targetFilter is RuleTargetFilter.PriorityChain
                }
            },
        )
        assertNotNull(result.buildSummaryText())
    }

    @Test
    fun `rule engine evaluates spirit round and target name conditions`() {
        val enemy = BattleEnemy(
            targetIndex = 1,
            name = "Yggdrasil the World Tree",
            hp = "800 / 1000",
            hpPercent = 80,
        )
        val ctx = BattleRuleContext(
            playerVitals = BattleVitals(spiritStanceActive = true),
            selectedEnemy = enemy,
            allEnemies = listOf(enemy),
            roundNumber = 12,
        )

        assertTrue(BattleRuleEngine.evaluateCondition(RuleCondition.PlayerSpiritActive(negated = false), ctx))
        assertFalse(BattleRuleEngine.evaluateCondition(RuleCondition.PlayerSpiritActive(negated = true), ctx))

        assertTrue(BattleRuleEngine.evaluateCondition(RuleCondition.RoundCompare(CompareOp.GTE, 10), ctx))
        assertFalse(BattleRuleEngine.evaluateCondition(RuleCondition.RoundCompare(CompareOp.LT, 10), ctx))

        assertTrue(BattleRuleEngine.evaluateCondition(RuleCondition.TargetNameMatches("yggdrasil"), ctx))
        assertFalse(BattleRuleEngine.evaluateCondition(RuleCondition.TargetNameMatches("konata"), ctx))
        assertTrue(BattleRuleEngine.evaluateCondition(RuleCondition.TargetNameMatches("konata", negated = true), ctx))
    }
}
