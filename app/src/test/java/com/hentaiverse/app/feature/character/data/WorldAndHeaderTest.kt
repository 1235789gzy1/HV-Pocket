package com.hentaiverse.app.feature.character.data

import com.hentaiverse.app.core.hv.i18n.SettingsDictZh
import com.hentaiverse.app.core.network.HvHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldAndHeaderTest {

    @Test
    fun rewriteUrlForWorld_rewritesHvUrlsAndKeepsStaticAndExternalUntouched() {
        assertEquals(
            "https://hentaiverse.org/isekai/?s=Character&ss=ch",
            HvHttpClient.rewriteUrlForWorld("https://hentaiverse.org/?s=Character&ss=ch", isekaiMode = true),
        )
        assertEquals(
            "https://hentaiverse.org/isekai/json",
            HvHttpClient.rewriteUrlForWorld("https://hentaiverse.org/json", isekaiMode = true),
        )
        assertEquals(
            "https://hentaiverse.org/y/a/101.png",
            HvHttpClient.rewriteUrlForWorld("https://hentaiverse.org/y/a/101.png", isekaiMode = true),
        )
        assertEquals(
            "https://e-hentai.org/news.php",
            HvHttpClient.rewriteUrlForWorld("https://e-hentai.org/news.php", isekaiMode = true),
        )
        assertEquals(
            "https://hentaiverse.org/?s=Character&ss=ch",
            HvHttpClient.rewriteUrlForWorld("https://hentaiverse.org/isekai/?s=Character&ss=ch", isekaiMode = false),
        )
    }

    @Test
    fun characterParser_separatesDifficultyAndLevelAndComputesExpProgress() {
        val html = """
            <html><body>
            <div id="navbar">
                <div id="stamina_readout">
                    <div>Stamina: 67</div>
                    <img title="Stamina: Great." src="/y/sticon4.gif"/>
                </div>
                <div id="level_readout"><div>PFUDOR Lv.493</div></div>
                <div id="level_details">
                    <div>
                        <p>7,607,691,046,990 / 7,827,749,064,427</p>
                        <p>Next: 220,058,017,437</p>
                    </div>
                </div>
                <div id="world_readout"><div>Isekai</div></div>
                <div id="world_text"><div><p>Currently playing on Isekai</p><p>2026 Season 2</p></div></div>
            </div>
            </body></html>
        """.trimIndent()

        val page = CharacterParser().parse(html)
        assertEquals("67", page.stamina)
        assertEquals("PFUDOR", page.difficultyName)
        assertEquals(493, page.levelNumber)
        assertEquals("Lv.493", page.levelOnlyText)
        assertEquals(7_607_691_046_990L, page.totalExp)
        assertEquals(7_827_749_064_427L, page.nextLevelTotalExp)
        assertEquals(220_058_017_437L, page.expToNextLevel)
        assertEquals("2026 Season 2", page.worldSeasonText)

        val progress = page.computeLevelProgress()
        assertNotNull(progress)
        assertTrue(progress!!.progressPercent in 0.0..100.0)
        assertEquals(220_058_017_437L, progress.expToNext)
    }

    @Test
    fun settingsDictZh_defaultTitleMentionsLordCap() {
        assertTrue(SettingsDictZh.titleName("Level Default", "zh").contains("领主"))
        assertTrue(SettingsDictZh.titleEffect("See Below", "zh").contains("领主"))
        assertEquals("普通", SettingsDictZh.challengeShortName("Normal", "zh"))
        assertEquals("地狱", SettingsDictZh.challengeShortName("Hell", "zh"))
    }

    @Test
    fun characterParser_parsesNavbarWarningsAndLowRiddleAccuracyDrain() {
        val html = """
            <html><body>
            <div id="navbar">
                <div id="stamina_readout">
                    <div></div>
                    <div title="You have increased stamina drain due to low riddle accuracy">Stamina: 42</div>
                    <img title="Stamina: Normal. You are not receiving any bonuses or penalties." src="/y/sticon3.gif"/>
                </div>
                <div id="stamina_restore">
                    <div>
                        <div>Check equipment</div>
                        <div><form id="recoverform"><input name="recover" value="stamina"/></form></div>
                    </div>
                </div>
                <div id="level_readout"><div>Normal Lv.15</div></div>
                <div id="world_readout"><div>Persistent</div></div>
            </div>
            </body></html>
        """.trimIndent()

        val page = CharacterParser().parse(html)
        assertTrue(page.hasStaminaAbnormal)
        assertTrue(page.staminaDrainWarning.contains("riddle accuracy"))
        assertTrue(page.navbarWarnings.contains("Check equipment"))
        assertTrue(SettingsDictZh.navbarWarning("Check equipment", "zh").contains("检查装备"))
        assertTrue(SettingsDictZh.staminaCondition(page.staminaDrainWarning, "zh").contains("小马图"))
    }
}
