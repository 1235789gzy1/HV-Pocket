package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleMacroCodec
import com.hentaiverse.app.feature.battle.data.BattlePage
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.EquippedBattleItemsCache
import com.hentaiverse.app.feature.battle.data.QuickSkill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleMacroEngineTest {

    @Test
    fun selfOnlyFilter_excludesAllOffensiveAndDeprecatingSpells() {
        val filtered = BattleMacroEngine.filterSelfOnlySkills(EquippedBattleItemsCache.DEFAULT_SKILL_CATALOG)
        val names = filtered.map { it.nameEn }.toSet()

        assertTrue("Cure" in names)
        assertTrue("Full-Cure" in names)
        assertTrue("Haste" in names)
        assertTrue("Spark of Life" in names)

        assertFalse("Imperil" in names)
        assertFalse("Storms of Njord" in names)
        assertFalse("Downburst" in names)
        assertFalse("Gale" in names)
        assertFalse("Fiery Blast" in names)
        assertFalse("FUS RO DAH" in names)
    }

    @Test
    fun evaluate_skipsActiveBuff_detectsSlotDrift_andRejectsHostileMagic() {
        val macro = BattleMacro(
            id = "m1",
            name = "测试宏",
            steps = listOf(
                BattleMacroStep.UseItem("Health Draught", slotKey = "ikey_1", skipIfBuffActive = "Regeneration"),
                BattleMacroStep.UseItem("Mana Draught", slotKey = "ikey_2", skipIfBuffActive = "Replenishment"),
                BattleMacroStep.CastSelfMagic("Storms of Njord"), // hostile -> must be ignored
                BattleMacroStep.CastSelfMagic("Full-Cure"),
            ),
        )

        // Export strips slotKey
        val exported = BattleMacroCodec.encodeMacro(macro)
        val imported = BattleMacroCodec.decodeImportedMacros(exported).getOrThrow().first()
        assertNull((imported.steps[0] as BattleMacroStep.UseItem).slotKey)

        // Regeneration already active -> skips Health Draught; Mana Draught moved from ikey_2 to ikey_4 -> executes with drift warning
        val page = BattlePage(
            isInBattle = true,
            playerEffects = listOf(BattleEffect(name = "Regeneration")),
            items = listOf(
                BattleItem(ikey = "ikey_1", name = "Health Draught", skillId = 1, isAvailable = true),
                BattleItem(ikey = "ikey_4", name = "Mana Draught", skillId = 4, isAvailable = true),
            ),
            quickSkills = listOf(
                QuickSkill(skillId = 143, name = "Storms of Njord", iconUrl = "", isFriendly = false, isAvailable = true),
                QuickSkill(skillId = 313, name = "Full-Cure", iconUrl = "", isFriendly = true, isAvailable = true),
            ),
        )
        val decision = BattleMacroEngine.evaluate(macro, page)
        assertTrue(decision is BattleMacroDecision.UseBattleItem)
        val itemDec = decision as BattleMacroDecision.UseBattleItem
        assertEquals("ikey_4", itemDec.item.ikey)
        assertTrue(itemDec.warning?.contains("变更") == true)

        // When both draughts are active -> skips hostile Storms of Njord and casts Full-Cure
        val page2 = page.copy(
            playerEffects = listOf(
                BattleEffect(name = "Regeneration"),
                BattleEffect(name = "Replenishment"),
            ),
        )
        val decision2 = BattleMacroEngine.evaluate(macro, page2)
        assertTrue(decision2 is BattleMacroDecision.CastFriendlySkill)
        assertEquals("Full-Cure", (decision2 as BattleMacroDecision.CastFriendlySkill).skill.name)

        // Static warning check
        val warnings = BattleMacroEngine.inspectMacroItemWarnings(
            macro,
            listOf(
                CarriedBattleItem("ikey_1", "1", "Health Draught"),
                CarriedBattleItem("ikey_4", "4", "Mana Draught"),
            ),
        )
        assertEquals(1, warnings.size)
        assertTrue(warnings.first().contains("变更"))
    }

    @Test
    fun disabledBuffSkipping_refreshesActiveDraughts_afterPersistenceRoundTrip() {
        for (mode in MacroTriggerMode.entries) {
            val original = BattleMacroEngine.defaultMacros().first { it.id == "macro_long_draughts" }
            assertTrue(original.steps.all { it.skipIfBuffActive == null })
            val macro = original.copy(triggerMode = mode)
            val restored = BattleMacroCodec.decodeImportedMacros(
                BattleMacroCodec.encodeForLocalStorage(listOf(macro)),
            ).getOrThrow().single().let { BattleMacroEngine.canonicalizeMacro(it) }
            assertTrue(restored.steps.all { it.skipIfBuffActive == null })
            val page = BattlePage(
                isInBattle = true,
                playerEffects = listOf("Regeneration", "Replenishment", "Refreshment").map {
                    BattleEffect(name = it, durationTurns = 2)
                },
                items = listOf("Health Draught", "Mana Draught", "Spirit Draught").mapIndexed { idx, name ->
                    BattleItem(ikey = "ikey_${idx + 1}", name = name, skillId = idx + 1, isAvailable = true)
                },
            )
            val executed = mutableSetOf<Int>()
            repeat(3) { idx ->
                val decision = BattleMacroEngine.evaluate(restored, page, executed) as BattleMacroDecision.UseBattleItem
                assertEquals(idx, decision.stepIndex)
                executed += decision.stepIndex
            }
            val skipping = restored.copy(steps = restored.steps.map { BattleMacroEngine.withBuffSkipping(it, true) })
            assertTrue(BattleMacroEngine.evaluate(skipping, page) is BattleMacroDecision.NothingToDo)
            val coolingDown = page.copy(items = page.items.map { it.copy(cooldownTurns = 5) })
            assertTrue(BattleMacroEngine.evaluate(restored, coolingDown) is BattleMacroDecision.NothingToDo)
        }
    }

    @Test
    fun disabledBuffSkipping_refreshesSelfMagic_withActiveBuff() {
        val step = BattleMacroEngine.withBuffSkipping(
            BattleMacroStep.CastSelfMagic("Haste", skipIfBuffActive = "Hastened"), false,
        )
        val macro = BattleMacro(id = "refresh", name = "续增益", steps = listOf(step))
        val page = BattlePage(
            isInBattle = true,
            playerEffects = listOf(BattleEffect(name = "Hastened", durationTurns = 1)),
            quickSkills = listOf(QuickSkill(skillId = 412, name = "Haste", iconUrl = "", isFriendly = true)),
        )
        assertTrue(BattleMacroEngine.evaluate(macro, page) is BattleMacroDecision.CastFriendlySkill)
        val skipping = macro.copy(steps = listOf(BattleMacroEngine.withBuffSkipping(step, true)))
        assertTrue(BattleMacroEngine.evaluate(skipping, page) is BattleMacroDecision.NothingToDo)
    }

    @Test
    fun sequentialSkipsItemOnCooldown_andBatchExcludesExecutedSteps() {
        val healMacro = BattleMacro(
            id = "m_heal",
            name = "顺序治疗",
            triggerMode = MacroTriggerMode.SEQUENTIAL,
            steps = listOf(
                BattleMacroStep.UseItem("Health Potion"),
                BattleMacroStep.UseItem("Health Elixir"),
                BattleMacroStep.CastSelfMagic("Full-Cure"),
            ),
        )
        // Health Potion is on 28-action cooldown -> must skip to Health Elixir
        val page = BattlePage(
            isInBattle = true,
            items = listOf(
                BattleItem(ikey = "ikey_1", name = "Health Potion", skillId = 1, isAvailable = true, cooldownTurns = 28),
                BattleItem(ikey = "ikey_2", name = "Health Elixir", skillId = 2, isAvailable = true, cooldownTurns = null),
            ),
            quickSkills = listOf(
                QuickSkill(skillId = 313, name = "Full-Cure", iconUrl = "", isFriendly = true, isAvailable = true),
            ),
        )
        val first = BattleMacroEngine.evaluate(healMacro, page) as BattleMacroDecision.UseBattleItem
        assertEquals("Health Elixir", first.item.name)
        assertEquals(1, first.stepIndex)

        // Batch mode with step 1 already executed -> advances to step 2 (Full-Cure)
        val next = BattleMacroEngine.evaluate(healMacro, page, excludedStepIndices = setOf(first.stepIndex))
        assertTrue(next is BattleMacroDecision.CastFriendlySkill)
        assertEquals("Full-Cure", (next as BattleMacroDecision.CastFriendlySkill).skill.name)
    }
}
