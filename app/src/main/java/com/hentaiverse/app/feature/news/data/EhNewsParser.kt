package com.hentaiverse.app.feature.news.data

import org.jsoup.Jsoup
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedNewsPage(
    val isLoggedIn: Boolean,
    val dawnReward: DawnRewardRecord?,
    val encounterUrl: String?,
    val encounterKey: String?,
)

/**
 * Parses HTML from https://e-hentai.org/news.php.
 *
 * Verified DOM structure from live capture & HV Utils userscript:
 * - #newsinner > #eventpane (injected at top when Dawn of a New Day or Random Encounter triggers)
 * - Dawn of a New Day inside #eventpane:
 *   <p>It is the dawn of a new day!</p>
 *   <p>Reflecting on your journey so far, you find that you are a little wiser.</p>
 *   <p>You gain <strong>0</strong> EXP, <strong>18,200</strong> Credits, <strong>10,000</strong> GP and <strong>21</strong> Hath!</p>
 * - Random Encounter inside #eventpane:
 *   Matches `?s=Battle&ss=ba&encounter=<key>` in #eventpane HTML / onclick / href.
 */
@Singleton
class EhNewsParser @Inject constructor() {

    private val encounterRegex = Regex("""\?s=Battle(?:&amp;|&)ss=ba(?:&amp;|&)encounter=([A-Za-z0-9=_-]+)""")

    fun parse(html: String, nowMillis: Long = System.currentTimeMillis()): ParsedNewsPage {
        val doc = Jsoup.parse(html, "https://e-hentai.org/news.php")

        val hasLoginPrompt = doc.text().contains("You must be logged in", ignoreCase = true)
        val eventPane = doc.selectFirst("#eventpane")

        // 1. Parse "Dawn of a New Day"
        val dawnReward = eventPane?.let { pane ->
            val paneText = pane.text()
            if (paneText.contains("dawn of a new day", ignoreCase = true)) {
                val strongs = pane.select("p").lastOrNull()?.select("strong").orEmpty()
                val exp = strongs.getOrNull(0)?.text()?.trim().orEmpty()
                val credits = strongs.getOrNull(1)?.text()?.trim().orEmpty()
                val gp = strongs.getOrNull(2)?.text()?.trim().orEmpty()
                val hath = strongs.getOrNull(3)?.text()?.trim().orEmpty()
                val rewardLine = pane.select("p").lastOrNull()?.text()?.trim() ?: paneText

                val utcDate = Instant.ofEpochMilli(nowMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
                    .format(DateTimeFormatter.ISO_LOCAL_DATE)

                DawnRewardRecord(
                    utcDate = utcDate,
                    exp = exp,
                    credits = credits,
                    gp = gp,
                    hath = hath,
                    rewardSummary = rewardLine,
                    capturedAtMillis = nowMillis,
                )
            } else null
        }

        // 2. Parse Random Encounter key/URL from #eventpane (via onclick, href, or raw HTML)
        val eventHtml = eventPane?.outerHtml().orEmpty()
        val encounterKey = encounterRegex.find(eventHtml)?.groupValues?.getOrNull(1)
            ?: eventPane?.select("a")?.firstNotNullOfOrNull { a ->
                val target = "${a.attr("onclick")} ${a.attr("href")}"
                encounterRegex.find(target)?.groupValues?.getOrNull(1)
            }

        val encounterUrl = encounterKey?.let {
            "https://hentaiverse.org/?s=Battle&ss=ba&encounter=$it"
        }

        return ParsedNewsPage(
            isLoggedIn = !hasLoginPrompt,
            dawnReward = dawnReward,
            encounterUrl = encounterUrl,
            encounterKey = encounterKey,
        )
    }

    /**
     * Checks whether visiting a cached encounter URL actually entered a HentaiVerse battle.
     * Verified against HV Utils: battle screen renders #battle_top / #battle_main.
     */
    fun isEnteredBattle(html: String, finalUrl: String): Boolean {
        if (html.isBlank()) return false
        val doc = Jsoup.parse(html)
        if (finalUrl.contains("?login=1")) return false
        val hasBattleContainer = doc.selectFirst("#battle_top, #battle_main, #monsterpane, #pane_action, #togpane_log") != null
        val hasBattleUrl = finalUrl.contains("s=Battle", ignoreCase = true) &&
            !doc.text().contains("encounter has expired", ignoreCase = true) &&
            !doc.text().contains("invalid", ignoreCase = true)
        return hasBattleContainer || hasBattleUrl
    }
}
