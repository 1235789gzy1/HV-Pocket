package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleVitals
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleRuleAdvancedFeaturesTest {

    @Test
    fun playerEffectDurationCompare_triggersPauseHoldAttackAtThreshold() {
        val rule = BattleRule(
            id = "pause_on_expiring_regen",
            name = "再生剩3回合暂停",
            enabled = true,
            conditions = listOf(
                RuleCondition.PlayerEffectDurationCompare("Regeneration", CompareOp.LTE, 3),
            ),
            action = RuleAction.PauseHoldAttack("再生即将到期"),
        )

        val baseContext = BattleRuleContext(
            equippedWeapon = EquippedWeaponSnapshot(),
            playerVitals = BattleVitals(),
            playerEffects = listOf(BattleEffect(name = "Regeneration", durationTurns = 3)),
            selectedEnemy = BattleEnemy(name = "Goblin A", hp = "100%", targetIndex = 1, hpPercent = 100),
            allEnemies = listOf(BattleEnemy(name = "Goblin A", hp = "100%", targetIndex = 1, hpPercent = 100)),
            quickSkills = emptyList(),
            spells = emptyList(),
            items = emptyList(),
        )

        val hit = BattleRuleEngine.evaluate(listOf(rule), baseContext)
        assertTrue(hit is BattleRuleDecision.PauseHoldAttack)
        assertEquals("再生即将到期", (hit as BattleRuleDecision.PauseHoldAttack).message)

        val safeContext = baseContext.copy(
            playerEffects = listOf(BattleEffect(name = "Regeneration", durationTurns = 10)),
        )
        assertEquals(null, BattleRuleEngine.evaluate(listOf(rule), safeContext))

        val autocastContext = baseContext.copy(
            playerEffects = listOf(BattleEffect(name = "Regeneration", durationTurns = null, isAutocast = true)),
        )
        assertEquals(null, BattleRuleEngine.evaluate(listOf(rule), autocastContext))
    }

    @Test
    fun allEnemiesLackImperil_autoTargetsEnemyWithoutImperilEvenWhenHoldingMonsterA() {
        val imperilSkill = QuickSkill(skillId = 213, name = "Imperil", iconUrl = "", isFriendly = false, isAvailable = true)
        val galeSkill = QuickSkill(skillId = 141, name = "Gale", iconUrl = "", isFriendly = false, isAvailable = true)

        val rule = BattleRule(
            id = "auto_imp_all",
            name = "全怪先挂陷危",
            enabled = true,
            childRules = listOf(
                BattleRule(
                    id = "child_imp",
                    name = "补陷危",
                    conditions = listOf(RuleCondition.AllEnemiesHaveEffect("陷危", negated = true)),
                    action = RuleAction.CastSkill(
                        skillQuery = "陷危",
                        targetFilter = RuleTargetFilter.ByEffect("陷危", negated = true),
                    ),
                ),
            ),
            action = RuleAction.CastSkill("Gale"),
        )

        val monsterA = BattleEnemy(
            name = "Monster A",
            hp = "80%",
            targetIndex = 1,
            hpPercent = 80,
            effects = listOf(BattleEffect(name = "Imperiled", durationTurns = 50)),
        )
        val monsterB = BattleEnemy(
            name = "Monster B",
            hp = "100%",
            targetIndex = 2,
            hpPercent = 100,
            effects = emptyList(),
        )

        // Holding/clicking Monster A while Monster B lacks Imperil -> casts Imperil on Monster B
        val ctx1 = BattleRuleContext(
            equippedWeapon = EquippedWeaponSnapshot(),
            playerVitals = BattleVitals(),
            playerEffects = emptyList(),
            selectedEnemy = monsterA,
            allEnemies = listOf(monsterA, monsterB),
            quickSkills = listOf(imperilSkill, galeSkill),
            spells = emptyList(),
            items = emptyList(),
        )
        val d1 = BattleRuleEngine.evaluate(listOf(rule), ctx1) as BattleRuleDecision.CastQuickSkill
        assertEquals("Imperil", d1.skill.name)
        assertEquals(2, d1.target?.targetIndex)

        // Once both have Imperil -> falls through and casts Gale on Monster A
        val monsterBImperiled = monsterB.copy(effects = listOf(BattleEffect(name = "Imperiled", durationTurns = 60)))
        val ctx2 = ctx1.copy(allEnemies = listOf(monsterA, monsterBImperiled))
        val d2 = BattleRuleEngine.evaluate(listOf(rule), ctx2) as BattleRuleDecision.CastQuickSkill
        assertEquals("Gale", d2.skill.name)
        assertEquals(1, d2.target?.targetIndex)
    }
}
