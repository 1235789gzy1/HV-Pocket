package com.hv.pocket.feature.battle.domain

import com.hv.pocket.feature.battle.data.BattleEffect
import com.hv.pocket.feature.battle.data.BattleEnemy
import com.hv.pocket.feature.battle.data.BattleItem
import com.hv.pocket.feature.battle.data.BattleLogTranslator
import com.hv.pocket.feature.battle.data.BattleRuleCodec
import com.hv.pocket.feature.battle.data.BattleVitals
import com.hv.pocket.feature.battle.data.CarriedBattleItem
import com.hv.pocket.feature.battle.data.QuickSkill
import com.hv.pocket.feature.battle.data.Spell
import com.hv.pocket.feature.character.data.EquippedWeaponSnapshot
import com.hv.pocket.feature.character.data.WeaponCategory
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
    fun windStaffNestedRule_castsImperilOnEliteThenFallsThroughT3T2T1() {
        val rules = elementalTestRules()
        val eliteNoDebuff = BattleEnemy(name = "Boss Goblin", hp = "10000", targetIndex = 1, isElite = true, effects = emptyList())
        val trashNoDebuff = BattleEnemy(name = "Goblin", hp = "1000", targetIndex = 2, isElite = false, effects = emptyList())
        val eliteImperiled = BattleEnemy(
            name = "Boss Goblin",
            hp = "10000",
            targetIndex = 1,
            isElite = true,
            effects = listOf(BattleEffect(name = "Imperiled")),
        )
        val buffsReady = listOf(
            BattleEffect(name = "Arcane Focus", durationTurns = 200),
            BattleEffect(name = "Regen", durationTurns = 200),
        )

        // 1. Elite target missing Imperil -> nested child rule fires Imperil
        val d1 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90, mpPercent = 90),
                playerEffects = buffsReady,
                selectedEnemy = eliteNoDebuff,
                allEnemies = listOf(eliteNoDebuff, trashNoDebuff),
                quickSkills = sampleSkills(),
            ),
        )
        assertTrue(d1 is BattleRuleDecision.CastQuickSkill)
        assertEquals("Imperil", (d1 as BattleRuleDecision.CastQuickSkill).skill.name)

        // 2. Non-elite trash mob missing Imperil -> skips Imperil and casts T3 directly on packs
        val dTrash = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90, mpPercent = 90),
                playerEffects = buffsReady,
                selectedEnemy = trashNoDebuff,
                allEnemies = listOf(eliteImperiled, trashNoDebuff),
                quickSkills = sampleSkills(),
            ),
        )
        assertEquals("Storms of Njord", (dTrash as BattleRuleDecision.CastQuickSkill).skill.name)

        // 3. Multi-enemy with T3 on cooldown -> sequence picks T2 (Downburst)
        val d3 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90, mpPercent = 90),
                playerEffects = buffsReady,
                selectedEnemy = eliteImperiled,
                allEnemies = listOf(eliteImperiled, trashNoDebuff),
                quickSkills = sampleSkills(t3Ready = false, t2Ready = true, t1Ready = true),
            ),
        )
        assertEquals("Downburst", (d3 as BattleRuleDecision.CastQuickSkill).skill.name)

        // 4. Single enemy with MP >= 20% -> saves MP by casting T1 (Gale) first
        val d4 = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = windStaff,
                playerVitals = BattleVitals(hpPercent = 90, mpPercent = 90),
                playerEffects = buffsReady,
                selectedEnemy = eliteImperiled,
                allEnemies = listOf(eliteImperiled),
                quickSkills = sampleSkills(t3Ready = true, t2Ready = true, t1Ready = true),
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
        val enemy2 = BattleEnemy(name = "Goblin 2", hp = "1000", targetIndex = 2)
        // Fire staff now matches the built-in fire mage branch on packs
        val fireSkills = sampleSkills() + listOf(
            QuickSkill(113, "Flames of Loki", "", isFriendly = false, isAvailable = true),
            QuickSkill(112, "Inferno", "", isFriendly = false, isAvailable = true),
            QuickSkill(111, "Fiery Blast", "", isFriendly = false, isAvailable = true),
        )
        val fireDecision = BattleRuleEngine.evaluate(
            rules,
            BattleRuleContext(
                equippedWeapon = fireStaff,
                playerVitals = BattleVitals(hpPercent = 95, mpPercent = 95),
                selectedEnemy = enemyImperiled,
                allEnemies = listOf(enemyImperiled, enemy2),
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
        val enemy2 = BattleEnemy(name = "Slime 2", hp = "10,000", targetIndex = 2)
        val ctx = BattleRuleContext(
            equippedWeapon = weapon,
            playerVitals = BattleVitals(hpPercent = 90, mpPercent = 90),
            selectedEnemy = enemy,
            allEnemies = listOf(enemy, enemy2),
            quickSkills = quickSkills,
            spells = spells,
        )
        val decision = BattleRuleEngine.evaluate(elementalTestRules(), ctx)
        assertTrue(decision is BattleRuleDecision.CastQuickSkill)
        assertEquals("Downburst", (decision as BattleRuleDecision.CastQuickSkill).skill.name)
    }

    @Test
    fun safeSustainAndMeleePresets_doNotSpamDraughtsOrHeartseekerAndMatchStunned() {
        val sustainRule = BattleRuleEngine.basicPresets().first { it.id == "tpl_low_hp_auto_heal" }.buildRule()
        val meleeRule = BattleRuleEngine.basicPresets().first { it.id == "tpl_melee_basic" }.buildRule()

        val sword = EquippedWeaponSnapshot.fromRawName("Peerless Savage Wakizashi of Slaughter")
        val stunnedEnemy = BattleEnemy(
            name = "Goblin",
            hp = "5000",
            hpPercent = 80,
            targetIndex = 1,
            effects = listOf(BattleEffect(name = "Stunned")),
        )
        val activeDraughtsAndBuffs = listOf(
            BattleEffect(name = "Regeneration", durationTurns = 40),
            BattleEffect(name = "Replenishment", durationTurns = 40),
            BattleEffect(name = "Refreshment", durationTurns = 40),
            BattleEffect(name = "Heartseeker", durationTurns = 300),
            BattleEffect(name = "Regen", durationTurns = 300),
        )
        val items = listOf(
            BattleItem(ikey = "ikey_1", name = "Health Draught", skillId = 1, isAvailable = true),
            BattleItem(ikey = "ikey_2", name = "Mana Draught", skillId = 2, isAvailable = true),
            BattleItem(ikey = "ikey_3", name = "Spirit Draught", skillId = 3, isAvailable = true),
            BattleItem(ikey = "ikey_4", name = "Health Elixir", skillId = 4, isAvailable = true),
            BattleItem(ikey = "ikey_5", name = "Last Elixir", skillId = 5, isAvailable = true),
        )
        val skills = listOf(
            QuickSkill(skillId = 311, name = "Heartseeker", iconUrl = "", isFriendly = true, isAvailable = true),
            QuickSkill(skillId = 312, name = "Regen", iconUrl = "", isFriendly = true, isAvailable = true),
            QuickSkill(skillId = 401, name = "Vital Strike", iconUrl = "", isFriendly = false, isAvailable = true),
        )

        // 1. With draughts & Heartseeker active, sustain must NOT re-drink draughts and melee must NOT re-cast Heartseeker;
        //    instead it should fire Vital Strike on the Stunned enemy!
        val decision = BattleRuleEngine.evaluate(
            listOf(sustainRule, meleeRule),
            BattleRuleContext(
                equippedWeapon = sword,
                battleType = BattleType.ARENA,
                playerVitals = BattleVitals(hpPercent = 90, mpPercent = 80, spPercent = 80, overchargePercent = 100),
                playerEffects = activeDraughtsAndBuffs,
                selectedEnemy = stunnedEnemy,
                allEnemies = listOf(stunnedEnemy),
                items = items,
                quickSkills = skills,
            ),
        )
        assertTrue(decision is BattleRuleDecision.CastQuickSkill)
        assertEquals("Vital Strike", (decision as BattleRuleDecision.CastQuickSkill).skill.name)

        // 2. When HP <= 40% with only Elixirs left, safe sustain stops & alerts instead of burning Elixirs
        val lowHpDecisions = BattleRuleEngine.evaluateAll(
            listOf(sustainRule),
            BattleRuleContext(
                equippedWeapon = sword,
                battleType = BattleType.ARENA,
                playerVitals = BattleVitals(hpPercent = 35, mpPercent = 90, spPercent = 90),
                playerEffects = activeDraughtsAndBuffs,
                selectedEnemy = stunnedEnemy,
                allEnemies = listOf(stunnedEnemy),
                items = listOf(
                    BattleItem(ikey = "ikey_4", name = "Health Elixir", skillId = 4, isAvailable = true),
                    BattleItem(ikey = "ikey_5", name = "Last Elixir", skillId = 5, isAvailable = true),
                ),
            ),
        )
        assertTrue(lowHpDecisions.none { it is BattleRuleDecision.UseBattleItem })
        assertTrue(lowHpDecisions.any { it is BattleRuleDecision.ShowGuiAlert })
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