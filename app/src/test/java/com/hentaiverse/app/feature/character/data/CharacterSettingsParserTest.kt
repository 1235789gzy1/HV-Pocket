package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.hv.i18n.SettingsDictZh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterSettingsParserTest {

    private val parser = CharacterSubPagesParser()

    @Test
    fun parseSettings_extractsQuickbarAutocastAndAutoSalvage() {
        val html = """
            <html><body>
              <div id="settings_outer">
                <form method="post">
                  <div class="settings_block">
                    <table id="settings_challenge">
                      <tbody>
                        <tr><th>Challenge</th><th>EXP Mod</th></tr>
                        <tr><td>Normal</td><td>X1.0</td><td>Balanced Fun</td><td><input type="radio" name="difflevel" value="1"></td></tr>
                        <tr><td>PFUDOR</td><td>X20.0</td><td>Smiles</td><td><input type="radio" name="difflevel" value="7" checked="checked"></td></tr>
                      </tbody>
                    </table>
                  </div>
                  <div class="settings_block">
                    <div id="settings_quickbar">
                      <table><tbody>
                        <tr>
                          <td>1</td>
                          <td><select name="1"><option value="0">(Not Assigned)</option><option value="311" selected="selected">Cure</option><option value="412">Haste</option></select></td>
                        </tr>
                        <tr>
                          <td>2</td>
                          <td><select name="2"><option value="0" selected="selected">(Not Assigned)</option><option value="1101">FUS RO DAH</option></select></td>
                        </tr>
                      </tbody></table>
                    </div>
                  </div>
                  <div class="settings_block">
                    <table id="settings_autocast"><tbody>
                      <tr>
                        <td>Autocast 1</td>
                        <td><select name="ac_0"><option value="0">(Not Assigned)</option><option value="411" selected="selected">Protection</option><option value="422">Spark of Life</option></select></td>
                      </tr>
                    </tbody></table>
                    <p id="settings_upkeep">Upkeep: <strong>2.56 MP/round</strong></p>
                  </div>
                  <div class="settings_block">
                    <table id="settings_autosalvage"><tbody>
                      <tr>
                        <td>Cotton Armor</td>
                        <td><select name="as_c_10"><option value="0">No Auto-Sell</option><option value="4" selected="selected">Sell Superior</option></select></td>
                        <td><select name="as_s_10"><option value="0">No Auto-Salvage</option><option value="6" selected="selected">Salvage Magnificent</option></select></td>
                      </tr>
                    </tbody></table>
                  </div>
                </form>
              </div>
            </body></html>
        """.trimIndent()

        val page = parser.parseSettings(html)

        assertTrue(page.isLoggedIn)
        assertEquals(2, page.challengeLevels.size)
        assertEquals("7", page.challengeLevels.first { it.selected }.value)

        assertEquals(2, page.quickbarSlots.size)
        assertEquals("1", page.quickbarSlots[0].fieldName)
        assertEquals("311", page.quickbarSlots[0].selectedValue)
        assertEquals(3, page.quickbarSlots[0].options.size)

        assertEquals(1, page.autocastSlots.size)
        assertEquals("ac_0", page.autocastSlots[0].fieldName)
        assertEquals("411", page.autocastSlots[0].selectedValue)
        assertEquals("Upkeep: 2.56 MP/round", page.autocastUpkeep)

        assertEquals(1, page.autoSalvageRows.size)
        val row = page.autoSalvageRows[0]
        assertEquals("Cotton Armor", row.equipName)
        assertEquals("as_c_10", row.sellFieldName)
        assertEquals("4", row.selectedSellValue)
        assertEquals("as_s_10", row.salvageFieldName)
        assertEquals("6", row.selectedSalvageValue)

        // Verify Chinese dictionary & spell icon URL mappings
        assertNotNull(SettingsDictZh.challengeInfo("PFUDOR", "zh"))
        assertEquals("棉质布甲", SettingsDictZh.autoSalvageEquipName("Cotton Armor", "zh"))
        assertEquals("出售 上等 及以下", SettingsDictZh.autoActionOptionLabel("Sell Superior", "zh"))
        assertEquals("分解 史诗 及以下", SettingsDictZh.autoActionOptionLabel("Salvage Magnificent", "zh"))
        assertEquals("https://hentaiverse.org/y/a/0530.png", SettingsDictZh.spellIconUrl("311", "Cure"))
        assertEquals("https://hentaiverse.org/y/a/sfus.png", SettingsDictZh.spellIconUrl("1101", "FUS RO DAH"))
        assertNull(SettingsDictZh.spellIconUrl("0", "(Not Assigned)"))
    }
}
