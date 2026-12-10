package com.hentaiverse.app.feature.character.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterInventoryParserTest {

    private val parser = CharacterSubPagesParser()

    @Test
    fun parseInventory_detectsEquippableItemsAndSlotCategories() {
        val html = """
            <html><body>
              <div id="inv_item">
                <table class="itemlist">
                  <tbody>
                    <tr>
                      <td><div id="item_11195" onclick="itemselector.set_item(11195)">Health Potion</div></td>
                      <td>42</td>
                    </tr>
                    <tr>
                      <td><div id="item_12101" onclick="itemselector.set_item(12101)">Infusion of Flames</div></td>
                      <td>15</td>
                    </tr>
                    <tr>
                      <td><div id="item_13221" onclick="itemselector.set_item(13221)">Scroll of Life</div></td>
                      <td>9</td>
                    </tr>
                    <tr>
                      <td><div id="item_60051">Scrap Cloth</div></td>
                      <td>1,234</td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <div id="item_slots">
                <div class="sa">
                  <div class="fc4">1</div>
                  <div onclick="itemselector.commit_slot(1)"><div id="item_11195">Health Potion</div></div>
                </div>
                <div class="sa">
                  <div class="fc4">2</div>
                  <div onclick="itemselector.commit_slot(2)"><div id="item_0"></div></div>
                </div>
                <div class="sa">
                  <div class="fc4">S1</div>
                  <div onclick="itemselector.commit_slot(101)"><div id="item_13221">Scroll of Life</div></div>
                </div>
                <div class="sa">
                  <div class="fc4">N1</div>
                  <div onclick="itemselector.commit_slot(201)"><div id="item_12101">Infusion of Flames</div></div>
                </div>
              </div>
            </body></html>
        """.trimIndent()

        val page = parser.parseInventory(html)

        assertTrue(page.isLoggedIn)
        assertEquals(4, page.items.size)

        val potion = page.items[0]
        assertEquals("11195", potion.itemId)
        assertEquals(42L, potion.quantity)
        assertEquals(InventoryCategory.RESTORATIVES, potion.category)
        assertTrue(potion.isEquippable)

        val infusion = page.items[1]
        assertEquals(InventoryCategory.INFUSIONS, infusion.category)
        assertTrue(infusion.isEquippable)

        val scroll = page.items[2]
        assertEquals(InventoryCategory.SCROLLS, scroll.category)
        assertTrue(scroll.isEquippable)

        val material = page.items[3]
        assertEquals(1234L, material.quantity)
        assertEquals(InventoryCategory.MATERIALS, material.category)
        assertFalse(material.isEquippable)

        assertEquals(4, page.battleSlots.size)

        val slot1 = page.battleSlots[0]
        assertEquals(1, slot1.slotId)
        assertTrue(slot1.isOccupied)
        assertEquals(InventoryCategory.RESTORATIVES, slot1.acceptedCategory)

        val slot2 = page.battleSlots[1]
        assertEquals(2, slot2.slotId)
        assertFalse(slot2.isOccupied)
        assertEquals("", slot2.itemName)
        assertEquals(InventoryCategory.RESTORATIVES, slot2.acceptedCategory)

        val slotS1 = page.battleSlots[2]
        assertEquals(101, slotS1.slotId)
        assertTrue(slotS1.isOccupied)
        assertEquals(InventoryCategory.SCROLLS, slotS1.acceptedCategory)

        val slotN1 = page.battleSlots[3]
        assertEquals(201, slotN1.slotId)
        assertTrue(slotN1.isOccupied)
        assertEquals(InventoryCategory.INFUSIONS, slotN1.acceptedCategory)
    }
}
