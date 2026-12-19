package com.hentaiverse.app.feature.battle.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleParserTest {

    private val parser = BattleParser()

    @Test
    fun `parses overcharge dots spirit stance elite monsters and skillbook 3rd-arg icons`() {
        val html = """
            <html><body>
              <div id="pane_vitals">
                <div id="vcp">
                  <div>
                    <div class="vc"></div><div class="vc"></div><div class="vc"></div>
                    <div class="vc"></div><div class="vc vcr"></div>
                  </div>
                </div>
                <div id="vrhd">11172</div>
                <div id="vrm">5891</div>
                <div id="vbs"><img src="/y/s/bar_red.png" style="width:144px"></div>
              </div>
              <div id="pane_action">
                <img id="ckey_spirit" src="/y/battle/spirit_a.png" onclick="battle.lock_action(this,0,'spirit')">
              </div>
              <div id="quickbar">
                <div class="btqs" onclick="battle.set_hostile_skill('magic', 213)" onmouseover="battle.set_infopane_spell('Imperil', 'Weakens monster defense.', 'imperil', 10, 0, 0)">
                  <img class="btqi" src="/y/a/imperil.png"><img class="btqb" src="/y/ab/b.png">
                </div>
                <div class="btqs" onclick="battle.set_hostile_skill('magic', 142)" onmouseover="battle.set_infopane_spell('Downburst', 'Wind spell.', 'downburst', 12, 0, 0)">
                  <img class="btqi" src="/y/a/downburst.png"><img class="btqb" src="/y/ab/1.png">
                </div>
              </div>
              <div id="table_magic">
                <div class="bts">
                  <div id="213" class="btsd" onmouseover="battle.set_infopane_spell('Imperil', 'Weakens monster defense.', 'imperil', 10, 0, 0)">
                    <div>Imperil</div>
                  </div>
                </div>
              </div>
              <div id="mkey_1" class="btm1" onclick="battle.commit_target(1)">
                <div class="btm2" style="background:#FFD54F"><div>500</div></div>
                <div class="btm3"><div class="fc2"><div>Timepiece Phase II</div></div></div>
                <div class="btm4"><img alt="health" style="width:120px"></div>
              </div>
              <div id="mkey_2" class="btm1" onclick="battle.commit_target(2)">
                <div class="btm2"><div>500</div></div>
                <div class="btm3"><div class="fc2"><div>Slime</div></div></div>
                <div class="btm4"><img alt="health" style="width:60px"></div>
              </div>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html)
        assertTrue(page.isInBattle)
        // HV 官方图标：spirit_a.png = 灵动架势已开启（Active），spirit_s.png / spirit_n.png = 未开启
        assertTrue(page.vitals.spiritStanceActive)
        assertEquals(4.5f, page.vitals.overchargeOrbs, 0.01f)
        assertEquals(112, page.vitals.overchargePercent)

        assertEquals(1, page.spells.size)
        assertEquals("/y/a/imperil.png", page.spells.single().iconUrl)

        assertEquals(2, page.quickSkills.size)
        assertEquals("", page.quickSkills[0].hotkey)
        assertEquals("1", page.quickSkills[1].hotkey)

        assertEquals(2, page.enemies.size)
        assertTrue(page.enemies[0].isElite)
        assertEquals("#FFD54F", page.enemies[0].eliteColorHex)
        assertFalse(page.enemies[1].isElite)
    }

    @Test
    fun `parses orange overcharge bar and inactive spirit icon`() {
        val html = """
            <html><body>
              <div id="pane_vitals">
                <img src="/y/s/bar_orange.png" style="width:207px">
                <div id="vrhd">1000</div>
              </div>
              <div id="pane_action">
                <img id="ckey_spirit" src="/y/battle/spirit_n.png" onclick="battle.lock_action(this,0,'spirit')">
              </div>
            </body></html>
        """.trimIndent()
        val page = parser.parse(html)
        assertFalse(page.vitals.spiritStanceActive)
        assertEquals(5.0f, page.vitals.overchargeOrbs, 0.05f)
        assertEquals(125, page.vitals.overchargePercent)
    }

    @Test
    fun `parses player buffs with duration detects spark triggered and skill action mode`() {
        val html = """
            <html><body>
              <div id="pane_vitals">
                <div id="vrhd">250</div>
                <img src="/y/s/bar_green.png" style="width:20px">
              </div>
              <div id="pane_effects">
                <img src="/y/e/regen.png" onmouseover="battle.set_infopane_effect('Regen', 'Heals every turn', 12)">
                <img src="/y/e/fallenshield.png" onmouseover="battle.set_infopane_effect('Spark Triggered', 'Spark consumed', 5)">
              </div>
              <div id="quickbar">
                <div class="btqs" onclick="battle.lock_action(this,1,'skill',2301); battle.set_hostile_skill(2301)"
                     onmouseover="battle.set_infopane_spell('Skyward Sword','Slash','skyward',0,2,5)">
                  <img class="btqi" src="/y/a/skyward.png">
                </div>
                <div class="btqs" onclick="battle.lock_action(this,1,'magic','412'); battle.set_friendly_skill('412')"
                     onmouseover="battle.set_infopane_spell('Full-Cure','Heal','fullcure',10,0,8)">
                  <img class="btqi" src="/y/a/fullcure.png">
                </div>
              </div>
              <table id="textlog"><tr><td>Your Spark of Life restores you from the brink of defeat.</td></tr></table>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html)
        assertTrue(page.sparkTriggered)
        assertEquals(2, page.playerEffects.size)
        assertEquals("Regen", page.playerEffects[0].name)
        assertEquals(12, page.playerEffects[0].durationTurns)
        assertEquals("/y/e/fallenshield.png", page.playerEffects[1].iconUrl)

        assertEquals(2, page.quickSkills.size)
        assertTrue(page.quickSkills[0].isAvailable)
        assertEquals(2301, page.quickSkills[0].skillId)
        assertEquals("skill", page.quickSkills[0].actionMode)
        assertTrue(page.quickSkills[1].isAvailable)
        assertEquals(412, page.quickSkills[1].skillId)
        assertEquals("magic", page.quickSkills[1].actionMode)
        assertTrue(page.quickSkills[1].isFriendly)
    }

    @Test
    fun parse_riddlemasterForm_extractsImageHiddenInputsAndOptions() {
        val html = """
            <html><body>
              <div id="riddlemaster">
                <div id="riddleimage"><img src="/riddlemaster" /></div>
                <div id="riddlemid">
                  <form id="riddleform" name="riddleform" action="https://alt.hentaiverse.org/?s=Battle&amp;ss=ar" method="post">
                    <div id="riddler1">
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="ts" onchange="check_submit_button()"><span></span> Twilight Sparkle</label></div>
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="ra" onchange="check_submit_button()"><span></span> Rarity</label></div>
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="fs" onchange="check_submit_button()"><span></span> Fluttershy</label></div>
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="rd" onchange="check_submit_button()"><span></span> Rainbow Dash</label></div>
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="pp" onchange="check_submit_button()"><span></span> Pinkie Pie</label></div>
                      <div><label class="lc"><input type="checkbox" name="riddleanswer[]" value="aj" onchange="check_submit_button()"><span></span> Applejack</label></div>
                    </div>
                    <div id="riddler2">
                      <div><input type="submit" id="riddlesubmit" name="riddlesubmit" value="Submit Answer"></div>
                    </div>
                  </form>
                </div>
              </div>
              <script type="text/javascript">
                var end_time = 1795258970;
                var time_skew = 1795258940 - Math.floor(Date.now() / 1000);
              </script>
            </body></html>
        """.trimIndent()

        val page = parser.parse(html, "https://alt.hentaiverse.org/?s=Battle&ss=ar")
        val riddle = page.riddle
        assertTrue(riddle != null)
        assertEquals("https://alt.hentaiverse.org/riddlemaster", riddle!!.imageUrl)
        assertEquals("https://alt.hentaiverse.org/?s=Battle&ss=ar", riddle.formAction)
        assertEquals("riddleanswer[]", riddle.answerFieldName)
        assertEquals("riddlesubmit", riddle.submitName)
        assertEquals("Submit Answer", riddle.submitValue)
        assertEquals(30, riddle.remainingSeconds)
        assertEquals(6, riddle.options.size)
        assertEquals("ts", riddle.options[0].value)
        assertEquals("riddleanswer[]", riddle.options[0].fieldName)
        assertEquals("Twilight Sparkle", riddle.options[0].ponyNameEn)
        assertEquals("rd", riddle.options[3].value)
        assertEquals("Rainbow Dash", riddle.options[3].ponyNameEn)
        assertEquals("aj", riddle.options[5].value)
        assertEquals("Applejack", riddle.options[5].ponyNameEn)
    }

    @Test
    fun `spirit stance active state follows effect and toggle log`() {
        val withEffect = parser.parse(
            """
            <html><body>
              <div id="pane_vitals"><div id="vrhd">1000</div></div>
              <div id="pane_effects">
                <img src="/y/e/spiritstance.png" onmouseover="battle.set_infopane_effect('Spirit Stance','You are in a spirit stance.','permanent')">
              </div>
              <div id="textlog"><table><tr><td>Spirit Stance Engaged.</td></tr></table></div>
            </body></html>
            """.trimIndent(),
        )
        assertTrue(withEffect.vitals.spiritStanceActive)

        val engagedByLog = parser.parse(
            """
            <html><body>
              <div id="pane_vitals"><div id="vrhd">1000</div></div>
              <div id="textlog"><table><tr><td>Spirit Stance Engaged.</td></tr></table></div>
            </body></html>
            """.trimIndent(),
        )
        assertTrue(engagedByLog.vitals.spiritStanceActive)

        val disabledByLog = parser.parse(
            """
            <html><body>
              <div id="pane_vitals"><div id="vrhd">1000</div></div>
              <div id="textlog"><table><tr><td>Spirit Stance Disabled.</td></tr></table></div>
            </body></html>
            """.trimIndent(),
        )
        assertFalse(disabledByLog.vitals.spiritStanceActive)
    }

    @Test
    fun `parses monster max hp from spawn log estimates current hp and skips elite for ref max hp`() {
        val page = parser.parse(
            """
            <html><body>
              <div id="pane_vitals"><div id="vrhd">1000</div></div>
              <div id="pane_monster">
                <div id="mkey_1" onclick="battle.commit_target(1)">
                  <div class="btm2" style="background:#FFA000"><div>A</div></div>
                  <div class="btm3"><div>Konata</div></div>
                  <div class="btm4"><img alt="health" style="width:120px"></div>
                </div>
                <div id="mkey_2" onclick="battle.commit_target(2)">
                  <div class="btm2"><div>B</div></div>
                  <div class="btm3"><div>Runick Fountain</div></div>
                  <div class="btm4"><img alt="health" style="width:60px"></div>
                </div>
                <div id="mkey_3" onclick="battle.commit_target(3)">
                  <div class="btm2"><div>C</div></div>
                  <div class="btm3"><div>Adorable Scream</div></div>
                  <div class="btm4"><img alt="health" style="width:120px"></div>
                </div>
              </div>
              <table id="textlog">
                <tr><td class="tl">Spawned Monster C: MID=149463 (Adorable Scream) LV=405 HP=155100</td></tr>
                <tr><td class="tl">Spawned Monster B: MID=6214 (Runick Fountain) LV=405 HP=100000</td></tr>
                <tr><td class="tl">Spawned Monster A: MID=70699 (Konata) LV=405 HP=500000</td></tr>
              </table>
            </body></html>
            """.trimIndent(),
        )

        assertEquals(3, page.enemies.size)
        // 跳过精英怪 A (500,000)，取普通怪最大 HP (155,100) 作为缩放基准
        assertEquals(155_100, page.monsterRefMaxHp)

        val boss = page.enemies[0]
        assertTrue(boss.isElite)
        assertEquals(500_000, boss.maxHp)
        assertEquals(500_000, boss.estimatedHp)

        val mobB = page.enemies[1]
        assertEquals(6214, mobB.monsterId)
        assertEquals(100_000, mobB.maxHp)
        assertEquals(50_000, mobB.estimatedHp)

        val mobC = page.enemies[2]
        assertEquals(155_100, mobC.maxHp)
        assertEquals(155_100, mobC.estimatedHp)
    }

    @Test
    fun `parses exp bar and translates and styles real tower battle logs`() {
        val page = parser.parse(
            """
            <html><body>
              <div id="pane_vitals"><div id="vrhd">1000</div></div>
              <div id="expholder"><img id="expbar" src="bar_blue.png" style="width:617px"></div>
              <div id="textlog"><table><tr><td>You have reached Level 72!</td></tr></table></div>
            </body></html>
            """.trimIndent(),
        )
        assertEquals(0.5f, page.vitals.expPercent!!, 0.01f)

        val mobs = setOf("Fire Fox", "Health Potion", "Undead 0001", "Fierydad")
        assertEquals(
            "你对 Undead 0001 发动 2x-crit，造成 1512 点打击伤害",
            BattleLogTranslator.displayText("You 2x-crit Undead 0001, causing 1512 points of Crushing damage.", "zh", mobs),
        )
        assertEquals(
            "Fierydad 击中了你（部分格挡+招架），受到 12 点火焰伤害",
            BattleLogTranslator.displayText("Fierydad hits you; you partially block and partially parry the attack, and take 12 points of Fire damage.", "zh", mobs),
        )
        assertEquals(
            "你击中了 Health Potion，造成 910 点打击伤害",
            BattleLogTranslator.displayText("You hit Health Potion, causing 910 points of Crushing damage.", "zh", mobs),
        )
        assertEquals(
            "你暴击了 Fire Fox，造成 1033 点打击伤害",
            BattleLogTranslator.displayText("You crit Fire Fox, causing 1033 points of Crushing damage.", "zh", mobs),
        )
        assertEquals(
            "🎉 你升到了 Lv.72！",
            BattleLogTranslator.displayText("You have reached Level 72!", "zh", mobs),
        )
        assertEquals(
            "获得 0.084 点增益魔法熟练度",
            BattleLogTranslator.displayText("You gain 0.084 points of supportive magic proficiency.", "zh", mobs),
        )

        // 友谊小马炮在中文和英文模式下均应产生逐字彩虹 SpanStyle
        val zhPony = BattleLogStyler.buildAnnotatedLog(
            raw = "You cast Orbital Friendship Cannon.",
            displayText = BattleLogTranslator.displayText("You cast Orbital Friendship Cannon.", "zh"),
            isDark = true,
        )
        assertTrue(zhPony.spanStyles.size >= 6)
        val enPony = BattleLogStyler.buildAnnotatedLog(
            raw = "You cast Orbital Friendship Cannon.",
            displayText = "You cast Orbital Friendship Cannon.",
            isDark = true,
        )
        assertTrue(enPony.spanStyles.size >= 10)
    }
}
