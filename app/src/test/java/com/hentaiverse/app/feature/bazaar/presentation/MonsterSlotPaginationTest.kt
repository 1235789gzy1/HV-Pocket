package com.hentaiverse.app.feature.bazaar.presentation

import com.hentaiverse.app.feature.bazaar.data.MonsterLabParser
import org.junit.Assert.assertEquals
import org.junit.Test

class MonsterSlotPaginationTest {
    @Test
    fun `刷新后最后一页继续显示一百二十九以后的真实槽位`() {
        val parser = MonsterLabParser()
        fun slots(upTo: Int) = parser.parse(buildString {
            append("""<div id="slot_pane">""")
            for (slot in 1..upTo) {
                append("""<div class="msl"><div>$slot</div><div>Monster $slot</div><div>Lvl 500</div><div>Beast</div><div></div><div></div></div>""")
            }
            append("</div>")
        }).monsters

        val oldPage = paginateMonsterSlots(slots(128), 6, MonsterDisplayMode.PAGINATED_20)
        assertEquals((121..128).toList(), oldPage.slots.map { it.slot })

        val updated = slots(142)
        val updatedPage = paginateMonsterSlots(updated, oldPage.currentPage, MonsterDisplayMode.PAGINATED_20)
        assertEquals(8, updatedPage.totalPages)
        assertEquals((121..140).toList(), updatedPage.slots.map { it.slot })
        assertEquals(listOf(141, 142), paginateMonsterSlots(updated, 7, MonsterDisplayMode.PAGINATED_20).slots.map { it.slot })
        assertEquals(updated, paginateMonsterSlots(updated, 0, MonsterDisplayMode.ALL).slots)
    }
}
