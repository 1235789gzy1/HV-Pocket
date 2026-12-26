package com.hv.pocket.feature.bazaar.data

import android.content.Context
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.HvDictionary
import com.hv.pocket.core.hv.i18n.LotteryDictZh
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.notification.HvNotificationManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import timber.log.Timber
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 武器/防具彩票 UTC 开奖时间计算工具：
 *  - 武器彩票（ss=lt）：每日 UTC 00:00 开奖
 *  - 防具彩票（ss=la）：每日 UTC 12:00 开奖（与武器彩票相差 12 小时）
 *  - 停售窗口：开奖前 10 分钟
 */
object LotterySchedule {
    private const val CLOSE_WINDOW_MS = 10 * 60 * 1000L

    /** 计算下一次开奖的 Unix 毫秒时间戳。 */
    fun nextDrawEpochMs(isWeapon: Boolean, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, if (isWeapon) 0 else 12)
        }
        if (cal.timeInMillis <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun remainingMs(isWeapon: Boolean, nowMs: Long = System.currentTimeMillis()): Long =
        (nextDrawEpochMs(isWeapon, nowMs) - nowMs).coerceAtLeast(0L)

    fun isInSalesClosedWindow(remainingMs: Long): Boolean = remainingMs <= CLOSE_WINDOW_MS

    fun formatCountdown(remainingMs: Long): String {
        val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}

sealed interface LotteryOutcome {
    data object NotDrawnYet : LotteryOutcome
    data class GrandPrizeEquip(val equipName: String) : LotteryOutcome
    data class GrandPrizeCore(val equipName: String) : LotteryOutcome
    data class ConsolationPrize(val rankEn: String, val rewardEn: String) : LotteryOutcome
    data object NotWon : LotteryOutcome
}

data class TrackedLotteryBet(
    val isWeapon: Boolean,
    val lotteryId: Int,
    val headerTitle: String,
    val grandPrizeName: String,
    val ticketsHeld: Long,
    val drawAtEpochMs: Long,
    val notified: Boolean = false,
)

/**
 * 纯函数：根据已开奖彩票页与当前玩家用户名判定中奖结果。
 */
fun evaluateLotteryOutcome(page: BazaarLotteryPage, playerUsername: String): LotteryOutcome {
    if (!page.isDrawn) return LotteryOutcome.NotDrawnYet
    val user = playerUsername.trim()
    if (user.isEmpty()) return LotteryOutcome.NotWon
    if (page.equipWinner?.trim().equals(user, ignoreCase = true)) {
        return LotteryOutcome.GrandPrizeEquip(page.grandPrizeName)
    }
    if (page.coreWinner?.trim().equals(user, ignoreCase = true)) {
        return LotteryOutcome.GrandPrizeCore(page.grandPrizeName)
    }
    for ((rank, winner) in page.secondaryWinners) {
        if (winner.trim().equals(user, ignoreCase = true)) {
            val reward = page.secondaryPrizes.firstOrNull { it.first.equals(rank, ignoreCase = true) }?.second.orEmpty()
            return LotteryOutcome.ConsolationPrize(rankEn = rank, rewardEn = reward)
        }
    }
    return LotteryOutcome.NotWon
}

/**
 * 持久化记录玩家已下注的当期彩票，并在开奖后拉取该期结果页推送中奖/安慰奖/未中奖通知。
 */
@Singleton
class LotteryBetTracker @Inject constructor(
    @ApplicationContext context: Context,
    private val httpClient: HvHttpClient,
    private val parser: BazaarSubPagesParser,
    private val notificationManager: HvNotificationManager,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun recordBetIfHolding(page: BazaarLotteryPage, nowMs: Long = System.currentTimeMillis()) {
        val lotteryId = page.lotteryId ?: return
        if (page.isDrawn || page.ticketsHeld <= 0L) return

        val list = loadBetsInternal().toMutableList()
        val idx = list.indexOfFirst { it.isWeapon == page.isWeapon && it.lotteryId == lotteryId }
        val drawAt = if (idx >= 0) {
            list[idx].drawAtEpochMs
        } else {
            LotterySchedule.nextDrawEpochMs(page.isWeapon, nowMs)
        }
        val updated = TrackedLotteryBet(
            isWeapon = page.isWeapon,
            lotteryId = lotteryId,
            headerTitle = page.headerTitle,
            grandPrizeName = page.grandPrizeName,
            ticketsHeld = page.ticketsHeld,
            drawAtEpochMs = drawAt,
            notified = idx >= 0 && list[idx].notified,
        )
        if (idx >= 0) list[idx] = updated else list.add(updated)

        // 仅保留最近 14 条记录
        val trimmed = list.sortedByDescending { it.drawAtEpochMs }.take(14)
        saveBetsInternal(trimmed)
    }

    @Synchronized
    fun getTrackedBets(): List<TrackedLotteryBet> = loadBetsInternal()

    @Synchronized
    fun hasPendingDue(nowMs: Long = System.currentTimeMillis()): Boolean =
        loadBetsInternal().any { !it.notified && nowMs >= it.drawAtEpochMs + DRAW_GRACE_MS }

    @Volatile
    private var lastCheckAttemptMs: Long = 0L

    /**
     * 检查所有已到开奖时间且尚未推送通知的下注记录，拉取对应历史期数并推送开奖结果。
     * 彩票仅存在于主世界，无论当前处于主世界还是异世界均强制走 [HvHttpClient.getPersistent]。
     */
    suspend fun checkPendingResults(nowMs: Long = System.currentTimeMillis(), force: Boolean = false) = withContext(Dispatchers.IO) {
        val pending = loadBetsInternal().filter { !it.notified && nowMs >= it.drawAtEpochMs + DRAW_GRACE_MS }
        if (pending.isEmpty()) return@withContext
        if (!force && nowMs - lastCheckAttemptMs < MIN_RETRY_INTERVAL_MS) return@withContext
        if (!httpClient.cookieJar.hasValidSession()) return@withContext
        lastCheckAttemptMs = nowMs

        val username = resolvePlayerUsername()
        if (username.isNullOrBlank()) {
            Timber.w("LotteryBetTracker: unable to resolve player username yet")
            return@withContext
        }

        for (bet in pending) {
            val ss = if (bet.isWeapon) "lt" else "la"
            val url = "https://hentaiverse.org/?s=Bazaar&ss=$ss&lottery=${bet.lotteryId}"
            val res = httpClient.getPersistent(url)
            if (!res.isSuccess) continue

            val page = parser.parseLottery(res.body, isWeapon = bet.isWeapon)
            if (!page.isLoggedIn || !page.isDrawn) continue

            val outcome = evaluateLotteryOutcome(page, username)
            if (outcome is LotteryOutcome.NotDrawnYet) continue

            markNotified(bet.isWeapon, bet.lotteryId)
            notifyOutcome(bet, outcome)
        }
    }

    private suspend fun notifyOutcome(bet: TrackedLotteryBet, outcome: LotteryOutcome) {
        notificationManager.notifyLotteryResult(
            isWeapon = bet.isWeapon,
            lotteryId = bet.lotteryId,
            outcome = outcome,
            fallbackPrizeName = bet.grandPrizeName,
        )
    }

    private suspend fun resolvePlayerUsername(): String? {
        val appPrefs = runCatching { preferencesRepository.prefs.first() }.getOrNull()
        val fromProfile = appPrefs?.accountForumUsername?.trim()?.takeIf { it.isNotBlank() }
            ?: appPrefs?.accountInferredUsername?.trim()?.takeIf { it.isNotBlank() }
        if (!fromProfile.isNullOrBlank()) {
            if (prefs.getString(KEY_PLAYER_USERNAME, null) != fromProfile) {
                prefs.edit().putString(KEY_PLAYER_USERNAME, fromProfile).apply()
            }
            return fromProfile
        }

        val cached = prefs.getString(KEY_PLAYER_USERNAME, null)?.trim()
        if (!cached.isNullOrBlank()) return cached

        val memberId = httpClient.cookieJar
            .loadForRequest("https://hentaiverse.org/".toHttpUrl())
            .firstOrNull { it.name == "ipb_member_id" }
            ?.value
            ?.takeIf { it.all(Char::isDigit) && it.isNotBlank() }
            ?: return null

        val profileRes = httpClient.get("https://forums.e-hentai.org/index.php?showuser=$memberId")
        if (!profileRes.isSuccess) return null
        val title = Jsoup.parse(profileRes.body).title().trim()
        // Forum profile title format: "<Username> - Viewing Profile - E-Hentai Forums"
        val parsedName = title.substringBefore(" - ").trim()
            .takeIf { it.isNotBlank() && !it.contains("E-Hentai", ignoreCase = true) }
            ?: return null

        prefs.edit().putString(KEY_PLAYER_USERNAME, parsedName).apply()
        return parsedName
    }

    @Synchronized
    private fun markNotified(isWeapon: Boolean, lotteryId: Int) {
        val updated = loadBetsInternal().map { bet ->
            if (bet.isWeapon == isWeapon && bet.lotteryId == lotteryId) bet.copy(notified = true) else bet
        }
        saveBetsInternal(updated)
    }

    private fun loadBetsInternal(): List<TrackedLotteryBet> {
        val raw = prefs.getString(KEY_BETS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TrackedLotteryBet(
                            isWeapon = o.optBoolean("isWeapon", true),
                            lotteryId = o.optInt("lotteryId", 0),
                            headerTitle = o.optString("headerTitle", ""),
                            grandPrizeName = o.optString("grandPrizeName", ""),
                            ticketsHeld = o.optLong("ticketsHeld", 0L),
                            drawAtEpochMs = o.optLong("drawAtEpochMs", 0L),
                            notified = o.optBoolean("notified", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveBetsInternal(bets: List<TrackedLotteryBet>) {
        val arr = JSONArray()
        bets.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("isWeapon", b.isWeapon)
                    put("lotteryId", b.lotteryId)
                    put("headerTitle", b.headerTitle)
                    put("grandPrizeName", b.grandPrizeName)
                    put("ticketsHeld", b.ticketsHeld)
                    put("drawAtEpochMs", b.drawAtEpochMs)
                    put("notified", b.notified)
                },
            )
        }
        prefs.edit().putString(KEY_BETS_JSON, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "hv_lottery_bets"
        private const val KEY_BETS_JSON = "tracked_bets_v1"
        private const val KEY_PLAYER_USERNAME = "player_username_v1"
        private const val DRAW_GRACE_MS = 60_000L
        private const val MIN_RETRY_INTERVAL_MS = 3 * 60_000L

        /** 格式化中奖结果通知正文（供 HvNotificationManager 与单元测试复用）。 */
        fun formatOutcomeText(
            isWeapon: Boolean,
            outcome: LotteryOutcome,
            fallbackPrizeName: String,
            language: String,
        ): String {
            val isZh = HvDictionary.isZh(language)
            val kind = if (isWeapon) (if (isZh) "武器彩票" else "Weapon Lottery")
            else (if (isZh) "防具彩票" else "Armor Lottery")

            return when (outcome) {
                is LotteryOutcome.GrandPrizeEquip -> {
                    val eqName = HvDictionary.equipment(outcome.equipName.ifBlank { fallbackPrizeName }, language)
                    if (isZh) "🎉 恭喜！$kind 中头奖：$eqName"
                    else "🎉 Congrats! Won $kind Grand Prize: $eqName"
                }
                is LotteryOutcome.GrandPrizeCore -> {
                    val eqName = HvDictionary.equipment(outcome.equipName.ifBlank { fallbackPrizeName }, language)
                    if (isZh) "🎉 恭喜！$kind 中头奖（核心奖）：$eqName"
                    else "🎉 Congrats! Won $kind Core Grand Prize: $eqName"
                }
                is LotteryOutcome.ConsolationPrize -> {
                    val rank = LotteryDictZh.prizeRank(outcome.rankEn, language)
                    val reward = LotteryDictZh.prizeReward(outcome.rewardEn, language)
                    if (isZh) "🎁 $kind 中安慰奖（$rank）：$reward"
                    else "🎁 $kind Consolation ($rank): $reward"
                }
                LotteryOutcome.NotWon -> {
                    if (isZh) "🎫 $kind 已开奖：本期未中奖。"
                    else "🎫 $kind drawn: no prize won this period."
                }
                LotteryOutcome.NotDrawnYet -> ""
            }
        }
    }
}
