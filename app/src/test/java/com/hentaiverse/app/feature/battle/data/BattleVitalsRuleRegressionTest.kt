package com.hentaiverse.app.feature.battle.data

import com.hentaiverse.app.feature.battle.domain.*
import org.junit.Assert.*
import org.junit.Test

/** 从真实血条布局解析到规则动作的完整回归，防止仅用手工百分比掩盖解析错误。 */
class BattleVitalsRuleRegressionTest {
    private val parser = BattleParser()

    @Test
    fun doubleBars_lowHealthTriggersItemRule() {
        val page = parser.parse("""
            <div id="pane_vitals">
              <div id="dvbh"><div><img src="/y/battle/bar_dgreen.png" style="width:124px"></div></div>
              <div id="dvbm"><div><img src="/y/battle/bar_blue.png" style="width:207px"></div></div>
              <div id="dvbs"><div><img src="/y/battle/bar_red.png" style="width:414px"></div></div>
              <div id="dvrhd">3000</div>
            </div>
        """.trimIndent())
        assertEquals(29, page.vitals.hpPercent)
        assertEquals(50, page.vitals.mpPercent)
        assertEquals(100, page.vitals.spPercent)
        val rule = BattleRule(
            id = "low_hp", name = "低血量恢复",
            conditions = listOf(RuleCondition.PlayerVitalCompare(VitalKind.HP, CompareOp.LT, 50)),
            action = RuleAction.UseItem("Health Potion"),
        )
        val decision = BattleRuleEngine.evaluate(listOf(rule), BattleRuleContext(
            playerVitals = page.vitals,
            items = listOf(BattleItem(ikey = "ikey_1", name = "Health Potion", skillId = 1, isAvailable = true)),
        ))
        assertTrue(decision is BattleRuleDecision.UseBattleItem)
    }

    @Test
    fun standardBars_keepFixedMaximumBelowHalfHealth() {
        val page = parser.parse("""
            <div id="pane_vitals">
              <div id="vbh"><img src="/y/battle/bar_dgreen.png" style="width:248px"></div>
              <div id="vbm"><img src="/y/battle/bar_blue.png" style="width:207px"></div>
              <div id="vbs"><img src="/y/battle/bar_red.png" style="width:0px"></div>
            </div>
        """.trimIndent())
        assertEquals(50, page.vitals.hpPercent)
        assertEquals(100, page.vitals.mpPercent)
        assertEquals(0, page.vitals.spPercent)
    }
}
