package com.hentaiverse.app.feature.character.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 训练页解析回归：真实剩余时间必须由服务器进度反推，而不是「总时长」。 */
class CharacterTrainingParserTest {

    private val parser = CharacterSubPagesParser()

    private fun activePage(progressPercent: String? = "0.41"): String {
        val pctSpan = progressPercent?.let { """ Progress: <span id="train_progcnt">$it</span>%""" }.orEmpty()
        return """
            <div id="navbar"><div id="networth">Credits: 12,345,678</div></div>
            <div id="mainpane"><div id="train_outer">
              <div id="train_progress">
                <div>Currently training <strong>Ability Boost</strong>.$pctSpan</div>
                <div><img src="/y/canceltrain.png" onclick="training.cancel_training()"></div>
              </div>
              <table id="train_table"><tbody>
                <tr><th>Training</th><th>Effect</th><th>Credit Cost</th><th>Time</th><th colspan="3">Level</th></tr>
                <tr>
                  <td><div class="fc4 far fcb"><div>Ability Boost</div></div></td>
                  <td><div class="fc2 fal fcb"><div>+1 Ability Point</div></div></td>
                  <td><div class="fc4 fac fcb"><div>167,518</div></div></td>
                  <td><div class="fc4 fac fcb"><div>2 H</div></div></td>
                  <td><div class="fc4 far fcb"><div>300</div></div></td>
                  <td><div class="fc4 fac fcb"><div>/</div></div></td>
                  <td><div class="fc4 far fcb"><div>493</div></div></td>
                  <td><img src="/y/train_d.png"></td>
                </tr>
              </tbody></table>
              <script type="text/javascript">
                var start_time = 1795258040; var total_time = 7202; var end_time = 1795265242;
              </script>
            </div></div>
        """.trimIndent()
    }

    @Test
    fun `active training derives remaining seconds from server progress`() {
        val page = parser.parseTraining(activePage("0.41"))
        assertTrue(page.isLoggedIn)
        val active = page.activeTraining
        assertNotNull(active)
        assertEquals("Ability Boost", active!!.name)
        assertEquals(7202L, active.totalSeconds)
        // 0.41% 已进行 → 剩余 ≈ 7172 秒；绝不能等于总时长 7202
        assertEquals(7172L, active.remainingSeconds)
        assertEquals(0.41f, active.progressPercent, 0.001f)
    }

    @Test
    fun `remaining falls back to zero when progress element is missing`() {
        val page = parser.parseTraining(activePage(progressPercent = null))
        val active = page.activeTraining
        assertNotNull(active)
        // 没有可信进度时返回 0（未知），禁止再退回「总时长」
        assertEquals(0L, active!!.remainingSeconds)
        assertEquals(0f, active.progressPercent, 0.001f)
    }

    @Test
    fun `progress at hundred percent yields zero remaining`() {
        val page = parser.parseTraining(activePage("100"))
        val active = page.activeTraining
        assertNotNull(active)
        assertEquals(0L, active!!.remainingSeconds)
        assertEquals(100f, active.progressPercent, 0.001f)
    }

    @Test
    fun `active page keeps training rows but blocks starting another training`() {
        val page = parser.parseTraining(activePage())
        assertTrue(page.items.isNotEmpty())
        // 训练进行中，页面操作列是 train_d.png（无 start_training onclick）
        assertTrue(page.items.none { it.canTrain })
        assertNull(page.items.first().id)
    }

    @Test
    fun `idle page has no active training and allows starting`() {
        val html = """
            <div id="mainpane"><div id="train_outer">
              <table id="train_table"><tbody>
                <tr><th>Training</th><th>Effect</th><th>Credit Cost</th><th>Time</th><th colspan="3">Level</th></tr>
                <tr>
                  <td><div>Ability Boost</div></td><td><div>+1 Ability Point</div></td>
                  <td><div>167,518</div></td><td><div>2 H</div></td>
                  <td><div>300</div></td><td><div>/</div></td><td><div>493</div></td>
                  <td><img src="/y/train.png" onclick="training.start_training(2)"></td>
                </tr>
              </tbody></table>
            </div></div>
        """.trimIndent()
        val page = parser.parseTraining(html)
        assertNull(page.activeTraining)
        val entry = page.items.firstOrNull()
        assertNotNull(entry)
        assertEquals("2", entry!!.id)
        assertTrue(entry.canTrain)
        assertFalse(entry.isMaxed)
    }
}
