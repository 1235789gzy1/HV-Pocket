package com.hentaiverse.app.feature.character.data

import org.jsoup.Jsoup
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Parses currency balances (Credits / Hath / GP) from E-Hentai exchange pages
 * (`https://e-hentai.org/exchange.php?t=hath` & `?t=gp`) and HentaiVerse fallback pages.
 *
 * Fetching from `e-hentai.org/exchange.php` has the major advantage that it works
 * even while the player is locked inside a HentaiVerse battle.
 */
@Singleton
class CurrencyParser @Inject constructor() {

    private val creditsRegexList = listOf(
        Regex("""Available\s*:?\s*([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
        Regex("""Current Funds\s*:?\s*([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
        Regex("""You (?:currently )?have\s+([\d,]+)\s+Credits\b""", RegexOption.IGNORE_CASE),
        Regex("""Account Balance\s*:?\s*([\d,]+)\s*C\b""", RegexOption.IGNORE_CASE),
        Regex("""Credits\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
    )

    private val hathRegexList = listOf(
        Regex("""Available\s*:?\s*([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
        Regex("""Current Funds\s*:?\s*([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
        Regex("""You (?:currently )?have\s+([\d,]+)\s+Hath\b""", RegexOption.IGNORE_CASE),
        Regex("""Hath\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
    )

    private val gpRegexList = listOf(
        Regex("""Available\s*:?\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
        Regex("""Current Funds\s*:?\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
        Regex("""You (?:currently )?have\s+([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
        Regex("""GP\s*:\s*([\d,]+(?:\.\d+)?)\s*(k?GP)\b""", RegexOption.IGNORE_CASE),
        Regex("""GP\s*:\s*([\d,]+)""", RegexOption.IGNORE_CASE),
    )

    fun parseExchangePage(html: String): PartialCurrency {
        if (html.isBlank()) return PartialCurrency()
        val doc = Jsoup.parse(html)
        val text = doc.text()
        if (text.contains("You must be logged in", ignoreCase = true)) {
            return PartialCurrency()
        }
        val networth = doc.selectFirst("#networth")?.text()?.trim()
            ?.let { nw -> Regex("""([\d,]+)""").find(nw)?.groupValues?.getOrNull(1) }

        return PartialCurrency(
            credits = firstMatch(text, creditsRegexList) ?: networth,
            hath = firstMatch(text, hathRegexList),
            gpRaw = parseGpRaw(text),
        )
    }

    private fun parseGpRaw(text: String): Long? {
        for (rx in gpRegexList) {
            val match = rx.find(text) ?: continue
            val numericText = match.groupValues.getOrNull(1)?.replace(",", "")?.trim()
                ?.takeIf { it.isNotBlank() } ?: continue
            val unitText = match.groupValues.getOrNull(2)?.trim().orEmpty()
            val multiplier = if (unitText.equals("kGP", ignoreCase = true)) 1_000L else 1L
            val parsed = if ('.' in numericText) {
                numericText.toDoubleOrNull()?.let { (it * multiplier).roundToLong() }
            } else {
                numericText.toLongOrNull()?.times(multiplier)
            }
            if (parsed != null) return parsed
        }
        return null
    }

    private fun firstMatch(text: String, patterns: List<Regex>): String? {
        patterns.forEach { rx ->
            val found = rx.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    data class PartialCurrency(
        val credits: String? = null,
        val hath: String? = null,
        val gpRaw: Long? = null,
    )

    data class FormattedGp(
        val value: String,
        val unit: GpUnit,
    )

    companion object {
        private const val KGP_THRESHOLD = 1_000L

        /**
         * Auto-scales a raw GP amount: values >= 1,000 GP are shown in whole kGP
         * (matching E-Hentai's exchange unit), while values < 1,000 GP stay in GP.
         */
        fun formatGp(rawGp: Long): FormattedGp {
            val nonNegative = rawGp.coerceAtLeast(0L)
            val formatter = NumberFormat.getIntegerInstance(Locale.US)
            return if (nonNegative >= KGP_THRESHOLD) {
                FormattedGp(
                    value = formatter.format(nonNegative / KGP_THRESHOLD),
                    unit = GpUnit.KGP,
                )
            } else {
                FormattedGp(
                    value = formatter.format(nonNegative),
                    unit = GpUnit.GP,
                )
            }
        }
    }
}
