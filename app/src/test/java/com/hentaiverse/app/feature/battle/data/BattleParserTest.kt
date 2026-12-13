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
        // spirit_a 图标只代表「斗气已够、可以开启」，并不代表已经进入灵动架势：
        // 这正是「OC 快满时按钮亮起但其实没开」的误判来源，激活状态改由效果/日志判断。
        assertFalse(page.vitals.spiritStanceActive)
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
}
