package com.hentaiverse.app.feature.bazaar.data

import com.hentaiverse.app.feature.character.data.EquipmentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmoryModifyAndSoulbindParserTest {

    private val parser = ArmoryParser(EquipmentParser())

    @Test
    fun parseModifyPage_injectsActionUpgradeAndParsesMaterialStockAndItemWorld() {
        val html = """
            <html><body>
            <form id="equipform" method="post">
              <input type="hidden" name="postoken" value="tok_abc">
              <input type="hidden" name="eqids[]" value="309083529">
              <div id="equipmodify_left">
                <div id="charmslots">
                  <div class="eqcharm" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=modify&amp;filter=equipped&amp;eqids[]=309083529&amp;charmslot=1'; return false">
                    <table><tbody><tr><th colspan="2">Featherweight (Greater)</th></tr><tr><td>85%</td><td class="chdmg">Silk Pouch</td></tr></tbody></table>
                  </div>
                </div>
              </div>
              <div id="equipmodify_middle">
                <div id="equpgrade">
                  <p>Upgrade Tier: 1 / 20 / 25</p>
                  <table id="upgrmats"><tbody>
                    <tr><td>100x</td><td>Mid-Grade Metals</td><td>(229)</td></tr>
                    <tr><td>10x</td><td>High-Grade Metals</td><td>(4)</td></tr>
                    <tr><td colspan="3">25,000 Credits</td></tr>
                  </tbody></table>
                  <input type="hidden" name="targetlevel" value="2">
                  <button type="submit" onclick="pop_upgrade(); return false">Upgrade Equipment</button>
                  <button type="submit" onclick="armory_itemworld(this); return false">Challenge Item World</button>
                </div>
                <script>
                  const info_itemworld = {"iwlvl":21,"rounds":25,"diffname":"PFUDOR","monsterlevel":550,"req_worldseeds":3,"has_worldseeds":60};
                  function armory_repair() {}
                </script>
                <div id="eqbaserolls">
                  <table><tbody><tr><td>Attack Damage:</td><td>199</td></tr></tbody></table>
                  <button type="submit" onclick="document.location='https://hentaiverse.org/?s=Bazaar&amp;ss=am&amp;screen=statfuse&amp;upgrade_eqid=309083529'; return false">Fuse Equipment Stats</button>
                </div>
              </div>
              <div id="equipmodify_right"><div id="equipinfo"><div class="showequip"><div><a>Legendary Amber Power Helmet of Slaughter</a></div></div></div></div>
            </form>
            </body></html>
        """.trimIndent()

        val mod = parser.parseModifyPage(html, 309083529L)
        assertTrue(mod.canUpgrade)
        assertEquals("upgrade", mod.upgradeHiddenInputs["action"])
        assertEquals("2", mod.upgradeHiddenInputs["targetlevel"])
        assertEquals("tok_abc", mod.upgradeHiddenInputs["postoken"])
        assertEquals(2, mod.upgradeMatRows.size)
        assertFalse(mod.upgradeMatRows[0].isInsufficient)
        assertEquals(229L, mod.upgradeMatRows[0].stock)
        assertTrue(mod.upgradeMatRows[1].isInsufficient)
        assertEquals(4L, mod.upgradeMatRows[1].stock)
        assertEquals(25_000L, mod.upgradeCredits)
        assertTrue(mod.canRepairOnModify)
        assertTrue(mod.charmSlots.first().isPouchDamaged)
        assertNotNull(mod.itemWorldInfo)
        assertEquals(21, mod.itemWorldInfo!!.iwLevel)
        assertEquals(60, mod.itemWorldInfo!!.hasWorldSeeds)
        assertNotNull(mod.statFuseUrl)
    }

    @Test
    fun parseCharmEditPage_extractsCpCharmsAndPouches() {
        val html = """
            <html><body>
            <form id="equipform" method="post">
              <input type="hidden" name="postoken" value="tok_charm">
              <input type="hidden" name="eqids[]" value="309083529">
              <div id="eqselcharm"><table><tbody>
                <tr><td><label><input name="charmtype" type="radio" data-cp="0" data-name="(none)" value="0" checked="checked"> No Charm</label></td></tr>
                <tr><td><label><input name="charmtype" type="radio" data-cp="20" data-name="Juggernaut (Lesser)" value="21001"> Juggernaut (Lesser)</label></td></tr>
              </tbody></table></div>
              <div id="eqselpouch"><table><tbody>
                <tr><td><label><input name="pouchtype" type="radio" data-cp="0" data-name="Silk Pouch" value="0" checked="checked"> Silk Pouch</label></td></tr>
                <tr data-disabled="1" title="Missing 1x Mithril Charm Pouch"><td><label><input name="pouchtype" type="radio" data-cp="2" data-name="Mithril Pouch" value="2" data-disabled="Missing 1x Mithril Charm Pouch"> Mithril Pouch</label></td></tr>
              </tbody></table></div>
              <script>const max_cp = 56; let exl_cp = 17;</script>
            </form>
            </body></html>
        """.trimIndent()

        val edit = parser.parseCharmEditPage(html, 309083529L, 2)
        assertEquals(56, edit.maxCp)
        assertEquals(17, edit.otherSlotsCp)
        assertEquals(2, edit.charms.size)
        assertEquals(2, edit.pouches.size)
        assertTrue(edit.pouches[1].isDisabled)
        assertEquals("tok_charm", edit.hiddenInputs["postoken"])
    }
}
