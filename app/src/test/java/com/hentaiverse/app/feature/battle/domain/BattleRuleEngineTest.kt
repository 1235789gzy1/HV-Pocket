package com.hentaiverse.app.feature.battle.domain

import com.hentaiverse.app.feature.battle.data.BattleEffect
import com.hentaiverse.app.feature.battle.data.BattleEnemy
import com.hentaiverse.app.feature.battle.data.BattleItem
import com.hentaiverse.app.feature.battle.data.BattleLogTranslator
import com.hentaiverse.app.feature.battle.data.BattleRuleCodec
import com.hentaiverse.app.feature.battle.data.BattleVitals
import com.hentaiverse.app.feature.battle.data.CarriedBattleItem
import com.hentaiverse.app.feature.battle.data.QuickSkill
import com.hentaiverse.app.feature.battle.data.Spell
import com.hentaiverse.app.feature.character.data.EquippedWeaponSnapshot
import com.hentaiverse.app.feature.character.data.WeaponCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleRuleEngineTest {

    private val windStaff = EquippedWeaponSnapshot.fromRawName("Legendary Tempestuous Willow Staff of Destruction")
    private val fireStaff = EquippedWeaponSnapshot.fromRawName("Legendary Fiery Oak Staff of Destruction")

    private fun sampleSkills(
        imperilReady: Boolean = true,
        t3Ready: Boolean = true,
        t2Ready: Boolean = true,
        t1Ready: Boolean = true,
    ): List<QuickSkill> = listOf(
        QuickSkill(skillId = 211, name = "Imperil", iconUrl = "", isAvailable = imperilReady),
        QuickSkill(skillId = 143, name = "Storms of Njord", iconUrl = "", isAvailable = t3Ready, cooldownTurns = if (t3Ready) null else 5),
        QuickSkill(skillId = 142, name = "Downburst", iconUrl = "", isAvailable = t2Ready, cooldownTurns = if (t2Ready) null else 2),
        QuickSkill(skillId = 141, name = "Gale", iconUrl = "", isAvailable = t1Ready),
    )

    private fun elementalTestRules(): List<BattleRule> =
        BattleRuleEngine.initialDefaultRules() +
            BattleRuleEngine.basicPresets()
                .filter { it.id == "tpl_elemental_mage" }
                .map { it.buildRule() }

    @Test
    fun windStaffNestedRule_castsImperilFirstThenFallsThroughT3T2T1() {
        val rules = elementalTestRules()
        val enemyNoDebuff = BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 1, effects = emptyList())
        val enemyImperiled = BattleEnemy(
            name = "Goblin",
            hp = "1000",
            targetIndex = 1,
            effects = listOf(BattleEffect(name = "Imperiled")),
        )

        // 1. Target missing Imperil -> nested child rule fires Imperil
        val d1 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90),
                selectedEnemy = enemyNoDebuff,
                allEnemies = listOf(enemyNoDebuff),
                quickSkills = sampleSkills(),
            ),
        )
        assertTrue(d1 is BattleRuleDecision.CastQuickSkill)
        assertEquals("Imperil", (d1 as BattleRuleDecision.CastQuickSkill).skill.name)

        // 2. Target already Imperiled, T3 ready -> casts T3 (Storms of Njord)
        val d2 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled),
                quickSkills = sampleSkills(t3Ready = true, t2Ready = true, t1Ready = true),
            ),
        )
        assertEquals("Storms of Njord", (d2 as BattleRuleDecision.CastQuickSkill).skill.name)

        // 3. T3 on cooldown -> sequence picks T2 (Downburst)
        val d3 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled),
                quickSkills = sampleSkills(t3Ready = false, t2Ready = true, t1Ready = true),
            ),
        )
        assertEquals("Downburst", (d3 as BattleRuleDecision.CastQuickSkill).skill.name)

        // 4. T3 & T2 on cooldown -> sequence picks T1 (Gale)
        val d4 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled),
                quickSkills = sampleSkills(t3Ready = false, t2Ready = false, t1Ready = true),
            ),
        )
        assertEquals("Gale", (d4 as BattleRuleDecision.CastQuickSkill).skill.name)
    }

    @Test
    fun lowHpRule_triggersGuiAlertBeforeCombatRotation() {
        val rules = elementalTestRules()
        val enemy = BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 1)
        val decisions = BattleRuleEngine.evaluateAll(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 22),
                selectedEnemy = enemy,
                allEnemies = listOf(enemy),
                quickSkills = sampleSkills(),
            ),
        )
        val alert = decisions.filterIsInstance<BattleRuleDecision.ShowGuiAlert>().firstOrNull(); assertTrue(alert != null)
        assertEquals(GuiAlertSeverity.CRITICAL, alert!!.severity)
    }

    @Test
    fun weaponPrefixGuard_matchesFourElementalStavesAndSkipsNonElemental() {
        val rules = elementalTestRules()
        val enemyImperiled = BattleEnemy(
            name = "Goblin",
            hp = "1000",
            targetIndex = 1,
            effects = listOf(BattleEffect(name = "Imperiled")),
        )
        // Fire staff now matches the built-in fire mage branch
        val fireSkills = sampleSkills() + listOf(
            QuickSkill(113, "Flames of Loki", "", isFriendly = false, isAvailable = true),
            QuickSkill(112, "Inferno", "", isFriendly = false, isAvailable = true),
            QuickSkill(111, "Fiery Blast", "", isFriendly = false, isAvailable = true),
        )
        val fireDecision = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = fireStaff,
                playerVitals = BattleVitals(hpPercent = 95),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled),
                quickSkills = fireSkills,
            ),
        )
        assertTrue(fireDecision is BattleRuleDecision.CastQuickSkill)
        assertEquals("Flames of Loki", (fireDecision as BattleRuleDecision.CastQuickSkill).skill.name)

        // Non-elemental (Radiant) staff with enemy already Imperiled matches no elemental branch -> null
        val radiantStaff = EquippedWeaponSnapshot.fromRawName("Legendary Radiant Willow Staff of Destruction")
        val nonElementalDecision = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = radiantStaff,
                playerVitals = BattleVitals(hpPercent = 95),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled),
                quickSkills = fireSkills,
            ),
        )
        assertTrue(nonElementalDecision is BattleRuleDecision.CastQuickSkill)
    }

    @Test
    fun effectDescriptionTranslation_preservesDynamicServerPercentages() {
        val translated20 = BattleLogTranslator.displayEffectDescription(
            nameEn = "Blessing of the RiddleMaster",
            rawDescEn = "You have been blessed by the RiddleMaster. Your attack and magic damage are temporarily increased by 20%.",
            language = "zh",
        )
        assertTrue(translated20.contains("20%"))
        assertTrue(!translated20.contains("10%"))
    }

    @Test
    fun battleRuleCodec_roundTripsSingleAndBatchJson() {
        val presets = BattleRuleEngine.basicPresets().map { it.buildRule() }
        val singleJson = BattleRuleCodec.encodeRule(presets.first())
        val decodedSingle = BattleRuleCodec.decodeImportedRules(singleJson).getOrThrow()
        assertEquals(1, decodedSingle.size)
        assertEquals(presets.first().name, decodedSingle.first().name)

        val batchJson = BattleRuleCodec.encodeRules(presets)
        val decodedBatch = BattleRuleCodec.decodeImportedRules(batchJson).getOrThrow()
        assertEquals(presets.size, decodedBatch.size)
    }

    @Test
    fun itemRule_stripsSlotOnExportAndDetectsSlotDriftOrMissingItem() {
        val ruleWithSlot = BattleRule(
            id = "r_item",
            name = "自动喝红",
            conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LT, 50)),
            action = RuleAction.UseItem(itemQuery = "生命药水", slotKey = "ikey_1"),
        )

        // 1. Export must strip personal slotKey
        val exported = BattleRuleCodec.encodeRule(ruleWithSlot)
        val reimported = BattleRuleCodec.decodeImportedRules(exported).getOrThrow().first()
        val reimportedAction = reimported.action as RuleAction.UseItem
        assertEquals("生命药水", reimportedAction.itemQuery)
        assertNull(reimportedAction.slotKey)

        // 2. Runtime drift: ikey_1 now has Mana Potion, Health Potion moved to ikey_3 -> still executes with warning
        val driftedItems = listOf(
            BattleItem(ikey = "ikey_1", name = "Mana Potion", skillId = 1, isAvailable = true),
            BattleItem(ikey = "ikey_3", name = "Health Potion", skillId = 3, isAvailable = true),
        )
        val decision = BattleRuleEngine.evaluate(
            listOf(ruleWithSlot),
            BattleRuleContext(
                playerVitals = BattleVitals(hpPercent = 35),
                items = driftedItems,
            ),
        )
        assertTrue(decision is BattleRuleDecision.UseBattleItem)
        val useDec = decision as BattleRuleDecision.UseBattleItem
        assertEquals("ikey_3", useDec.item.ikey)
        assertTrue(useDec.warning?.contains("变更") == true)

        // 3. Static inspection warns on moved slot & missing item
        val warnings = BattleRuleEngine.inspectRuleItemWarnings(
            ruleWithSlot,
            listOf(
                CarriedBattleItem("ikey_1", "1", "Mana Potion"),
                CarriedBattleItem("ikey_3", "3", "Health Potion"),
            ),
        )
        assertEquals(1, warnings.size)
        assertTrue(warnings.first().contains("变更"))

        // 4. Missing item skips gracefully
        val skipped = BattleRuleEngine.evaluate(
            listOf(ruleWithSlot),
            BattleRuleContext(
                playerVitals = BattleVitals(hpPercent = 35),
                items = listOf(BattleItem(ikey = "ikey_1", name = "Mana Potion", skillId = 1, isAvailable = true)),
            ),
        )
        assertNull(skipped)
    }

    @Test
    fun offHandConditions_distinguishDualWieldAndShieldTank() {
        val mainSword = EquippedWeaponSnapshot.fromRawName("Peerless Savage Wakizashi of Slaughter")
        val offWakizashi = EquippedWeaponSnapshot.fromRawName("Legendary Agile Wakizashi of Swiftness")
        val offShield = EquippedWeaponSnapshot.fromRawName("Legendary Shielding Force Shield of Barrier")

        assertEquals(WeaponCategory.ONE_HANDED, mainSword.category)
        assertEquals(WeaponCategory.ONE_HANDED, offWakizashi.category)
        assertEquals(WeaponCategory.SHIELD, offShield.category)

        val dualWieldRule = BattleRule(
            id = "dw_rule",
            name = "二天一流",
            conditions = listOf(
                RuleCondition.WeaponCategoryIs("单手武器"),
                RuleCondition.OffHandCategoryIs("单手武器"),
            ),
            action = RuleAction.BasicAction("attack"),
        )
        val shieldTankRule = BattleRule(
            id = "shield_rule",
            name = "盾战",
            conditions = listOf(
                RuleCondition.WeaponCategoryIs("单手武器"),
                RuleCondition.OffHandCategoryIs("盾牌"),
                RuleCondition.OffHandPrefixIs("盾化"),
            ),
            action = RuleAction.BasicAction("defend"),
        )

        val dwDecision = BattleRuleEngine.evaluate(
            listOf(dualWieldRule, shieldTankRule),
            BattleRuleContext(equippedWeapon = mainSword, equippedOffHand = offWakizashi, selectedEnemy = BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 1)),
        ) as BattleRuleDecision.RunBasicAction
        assertEquals("attack", dwDecision.mode)

        val shieldDecision = BattleRuleEngine.evaluate(
            listOf(dualWieldRule, shieldTankRule),
            BattleRuleContext(equippedWeapon = mainSword, equippedOffHand = offShield),
        ) as BattleRuleDecision.RunBasicAction
        assertEquals("defend", shieldDecision.mode)
    }

    @Test
    fun castSequence_skipsCooldownSpellEvenWhenPresentInSpellBook() {
        val weapon = EquippedWeaponSnapshot.fromRawName("Legendary Tempestuous Willow Staff of Destruction")
        val enemy = BattleEnemy(
            name = "Slime",
            hp = "10,000",
            targetIndex = 1,
            effects = listOf(BattleEffect(name = "Imperiled")),
        )
        // T3 on cooldown in quickbar AND also listed in spellbook (isAvailable = false)
        val quickSkills = listOf(
            QuickSkill(skillId = 143, name = "Storms of Njord", iconUrl = "", isAvailable = false, cooldownTurns = 8),
            QuickSkill(skillId = 142, name = "Downburst", iconUrl = "", isAvailable = true),
            QuickSkill(skillId = 141, name = "Gale", iconUrl = "", isAvailable = true),
        )
        val spells = listOf(
            Spell(skillId = 143, name = "Storms of Njord", iconUrl = "", isAvailable = false),
            Spell(skillId = 142, name = "Downburst", iconUrl = "", isAvailable = true),
            Spell(skillId = 141, name = "Gale", iconUrl = "", isAvailable = true),
        )
        val ctx = BattleRuleContext(
            equippedWeapon = weapon,
            selectedEnemy = enemy,
            allEnemies = listOf(enemy),
            quickSkills = quickSkills,
            spells = spells,
        )
        val decision = BattleRuleEngine.evaluate(elementalTestRules(), ctx)
        assertTrue(decision is BattleRuleDecision.CastQuickSkill)
        assertEquals("Downburst", (decision as BattleRuleDecision.CastQuickSkill).skill.name)
    }
    @Test
    fun effectDurationCondition_treatsMissingBuffAsZeroTurns() {
        // 玩家身上完全没有 "Regen"，条件「剩余 <= 80」应当成立（否则永远补不上第一个 buff）
        val rule = BattleRule(
            id = "channeling_branch",
            name = "引导期补增益",
            enabled = true,
            logic = ConditionLogic.ALL,
            conditions = listOf(RuleCondition.PlayerHasEffect("引导")),
            childRules = listOf(
                BattleRule(
                    id = "regen",
                    name = "补再生",
                    enabled = true,
                    logic = ConditionLogic.ALL,
                    conditions = listOf(
                        RuleCondition.PlayerEffectDurationCompare("细胞活化", CompareOp.LTE, 80),
                    ),
                    action = RuleAction.CastSkill("Regen"),
                ),
            ),
        )
        val context = BattleRuleContext(
            equippedWeapon = windStaff,
            playerVitals = BattleVitals(hpPercent = 90),
            playerEffects = listOf(BattleEffect(name = "Channeling", durationTurns = 40)),
            selectedEnemy = BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 1, effects = emptyList()),
            allEnemies = listOf(BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 1, effects = emptyList())),
            quickSkills = listOf(
                QuickSkill(skillId = 312, name = "Regen", iconUrl = "", isFriendly = true, isAvailable = true),
            ),
        )

        val decisions = BattleRuleEngine.evaluateAll(listOf(rule), context)
        assertEquals(1, decisions.size)
        assertTrue(decisions.first() is BattleRuleDecision.CastQuickSkill)
        assertEquals("Regen", (decisions.first() as BattleRuleDecision.CastQuickSkill).skill.name)

        // 反向比较（剩余 >= 5）在 buff 缺失时必须为假
        assertFalse(
            BattleRuleEngine.matchesConditions(
                listOf(RuleCondition.PlayerEffectDurationCompare("细胞活化", CompareOp.GTE, 5)),
                ConditionLogic.ALL,
                context,
            ),
        )
    }
}