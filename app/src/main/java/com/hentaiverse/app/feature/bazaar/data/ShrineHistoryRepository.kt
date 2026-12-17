package com.hentaiverse.app.feature.bazaar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.shrineHistoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_shrine_history")

const val SHRINE_SESSION_MERGE_WINDOW_MILLIS: Long = 10L * 60L * 1000L
const val SHRINE_MAX_SESSIONS: Int = 100

val SHRINE_EQUIPMENT_QUALITIES: List<String> = listOf(
    "Peerless",
    "Legendary",
    "Magnificent",
    "Exquisite",
    "Superior",
    "Average",
    "Fair",
    "Crude",
)

val SHRINE_NOTABLE_QUALITIES: Set<String> = setOf(
    "Peerless",
    "Legendary",
    "Magnificent",
    "Exquisite",
)

val SHRINE_REWARD_ORDER: List<String> = listOf(
    "Peerless Voucher",
    "Energy Drink",
    "2 Hath",
    "1 Hath",
    "3x Last Elixir",
    "Last Elixir",
    "Flower Vase",
    "Bubble-Gum",
    "Chaos Token",
    "5000x Crystals",
    "3000x Crystals",
    "1000x Crystals",
    "Primary Attributes Bonuses",
    "3x High-Grade Materials",
    "2x High-Grade Materials",
    "1x High-Grade Materials",
    "High-Grade Materials",
    "Bindings",
    "Charm Pouch",
    "Charms",
)

val SHRINE_DEFAULT_HIDDEN_PATTERNS: Set<String> = setOf("Figurine")

@Serializable
data class ShrineSessionRecord(
    val id: String,
    val startedAtMillis: Long,
    val lastUpdatedAtMillis: Long,
    val itemName: String,
    val offeredCount: Int,
    val rewards: Map<String, Int> = emptyMap(),
    val equipmentByQuality: Map<String, Int> = emptyMap(),
    val notableEquipments: List<String> = emptyList(),
)

/**
 * 祭坛汇总统计条目（按献祭物品归类，汇总全部历史批次的献祭次数、品质分布、高价值装备与非装备奖励，对齐 HV Utils `_ss.log`）。
 */
data class ShrineItemSummary(
    val itemName: String,
    val totalOffered: Int,
    val sessionCount: Int,
    val equipmentByQuality: Map<String, Int> = emptyMap(),
    val rewards: Map<String, Int> = emptyMap(),
    val notableEquipments: List<String> = emptyList(),
)

fun aggregateShrineSummaries(sessions: List<ShrineSessionRecord>): List<ShrineItemSummary> {
    if (sessions.isEmpty()) return emptyList()
    return sessions.groupBy { it.itemName }
        .map { (itemName, group) ->
            val totalOffered = group.sumOf { it.offeredCount }
            val eqMap = linkedMapOf<String, Int>()
            val rwMap = linkedMapOf<String, Int>()
            val notable = mutableListOf<String>()
            group.forEach { s ->
                s.equipmentByQuality.forEach { (q, c) -> eqMap[q] = (eqMap[q] ?: 0) + c }
                s.rewards.forEach { (r, c) -> rwMap[r] = (rwMap[r] ?: 0) + c }
                notable += s.notableEquipments
            }
            ShrineItemSummary(
                itemName = itemName,
                totalOffered = totalOffered,
                sessionCount = group.size,
                equipmentByQuality = eqMap,
                rewards = rwMap,
                notableEquipments = notable.take(40),
            )
        }
        .sortedByDescending { it.totalOffered }
}

@Serializable
data class ShrineHistoryState(
    val sessions: List<ShrineSessionRecord> = emptyList(),
    val filterEnabled: Boolean = true,
    val hiddenItems: Set<String> = SHRINE_DEFAULT_HIDDEN_PATTERNS,
    val unhiddenItems: Set<String> = emptySet(),
)

data class ParsedShrineReward(
    val equipmentQuality: String? = null,
    val equipmentName: String? = null,
    val rewards: List<String> = emptyList(),
    val isInventoryFullError: Boolean = false,
)

/**
 * Returns true if the offering item only drops materials / currency / attribute bonuses
 * and NEVER drops equipment (e.g. Precursor Artifact, Coupons, Fortunes, Tenbora's Box, Figurines).
 * Returns false for Trophies and Peerless Voucher, which drop equipment and need a slot selection.
 */
fun isArtifactOrNonEquipOffering(itemName: String, itemType: String = ""): Boolean {
    val lower = itemName.trim().lowercase(Locale.US)
    if (lower.isEmpty()) return false
    if (lower.contains("peerless voucher")) return false
    if (lower == "bunny-girl costume") return false
    if (lower == "precursor artifact" ||
        lower.contains("artifact") ||
        lower == "shrine fortune" ||
        lower == "festival coupon" ||
        lower == "stocking stuffers" ||
        lower.endsWith("coupon") ||
        lower == "tenbora's box" ||
        lower.contains("figurine") ||
        lower.startsWith("bunny girl:")
    ) {
        return true
    }
    if (itemType.equals("Artifact", ignoreCase = true) ||
        itemType.equals("Collectible", ignoreCase = true)
    ) {
        return true
    }
    return false
}

/**
 * Determines whether [itemName] is hidden by the current filter rules.
 * Supports exact item names as well as substring patterns (such as default "Figurine"),
 * while allowing explicit per-item overrides in [unhiddenItems].
 */
fun isShrineItemHidden(
    itemName: String,
    hiddenItems: Set<String> = SHRINE_DEFAULT_HIDDEN_PATTERNS,
    unhiddenItems: Set<String> = emptySet(),
): Boolean {
    if (itemName in unhiddenItems) return false
    if (itemName in hiddenItems) return true
    return hiddenItems.any { pattern ->
        pattern.isNotBlank() && itemName.contains(pattern, ignoreCase = true)
    }
}

/**
 * Formats a drop probability percentage with one decimal place (e.g. 2 / 200 -> "1.0%").
 */
fun formatShrineDropRate(count: Int, offeredCount: Int): String {
    if (offeredCount <= 0 || count <= 0) return "0.0%"
    return String.format(Locale.US, "%.1f%%", count * 100.0 / offeredCount)
}

private val equipQualityRegex = Regex(
    """\b(Peerless|Legendary|Magnificent|Exquisite|Superior|Average|Fair|Crude)\s+[A-Za-z]""",
    RegexOption.IGNORE_CASE,
)
private val crystalRegex = Regex("""(\d+x)\s+Crystal of\s+[A-Za-z]+""", RegexOption.IGNORE_CASE)
private val pabRegex = Regex("""was increased by 1|has increased by one""", RegexOption.IGNORE_CASE)
private val highGradeRegex = Regex("""(?:(\d+x)\s+)?High-Grade\s+[A-Za-z]+""", RegexOption.IGNORE_CASE)
private val bindingRegex = Regex("""Binding of\s+[A-Za-z ]+""", RegexOption.IGNORE_CASE)
private val charmPouchRegex = Regex("""[A-Za-z]+\s+Charm Pouch\b""", RegexOption.IGNORE_CASE)
private val charmRegex = Regex("""(?:Greater|Lesser)\s+[A-Za-z ]+?Charm\b""", RegexOption.IGNORE_CASE)
private val receivedFallbackRegex = Regex("""Received\s+(?:1x\s+)?([^!\n.]+?)(?:!|\.|$|\n|Hit Space)""", RegexOption.IGNORE_CASE)

/**
 * Parses a HentaiVerse Shrine response message and optional extracted equipment name
 * into structured equipment quality + material/currency/bonus reward buckets (matching HV Utils `_ss`).
 */
fun parseShrineReward(rawMessage: String?, equipmentName: String? = null): ParsedShrineReward {
    val msg = rawMessage.orEmpty().trim()
    val eqName = equipmentName?.trim()?.takeIf { it.isNotBlank() }

    if (msg.contains("equipment inventory is full", ignoreCase = true)) {
        return ParsedShrineReward(isInventoryFullError = true)
    }

    // Detect equipment quality (excluding "Peerless Voucher" which is a bonus item, not equipment)
    val sanitizedEqName = eqName?.takeUnless { it.contains("Peerless Voucher", ignoreCase = true) }
    val msgWithoutVoucher = msg.replace(Regex("""Peerless Voucher""", RegexOption.IGNORE_CASE), "")

    var detectedQuality: String? = null
    if (sanitizedEqName != null) {
        detectedQuality = SHRINE_EQUIPMENT_QUALITIES.firstOrNull { q ->
            sanitizedEqName.startsWith("$q ", ignoreCase = true)
        }
    }
    if (detectedQuality == null && msgWithoutVoucher.isNotBlank()) {
        val m = equipQualityRegex.find(msgWithoutVoucher)
        if (m != null) {
            val matched = m.groupValues[1]
            detectedQuality = SHRINE_EQUIPMENT_QUALITIES.firstOrNull { it.equals(matched, ignoreCase = true) }
        }
    }

    val rewards = mutableListOf<String>()

    if (msg.isNotBlank()) {
        if (msg.contains("Peerless Voucher", ignoreCase = true)) {
            rewards += "Peerless Voucher"
        }
        if (msg.contains("Energy Drink", ignoreCase = true)) {
            rewards += "Energy Drink"
        }
        if (msg.contains("2 Hath", ignoreCase = true)) {
            rewards += "2 Hath"
        } else if (msg.contains("1 Hath", ignoreCase = true)) {
            rewards += "1 Hath"
        }
        if (msg.contains("3x Last Elixir", ignoreCase = true)) {
            rewards += "3x Last Elixir"
        } else if (msg.contains("Last Elixir", ignoreCase = true)) {
            rewards += "Last Elixir"
        }
        if (msg.contains("Flower Vase", ignoreCase = true)) {
            rewards += "Flower Vase"
        }
        if (msg.contains("Bubble-Gum", ignoreCase = true)) {
            rewards += "Bubble-Gum"
        }
        if (msg.contains("Chaos Token", ignoreCase = true)) {
            rewards += "Chaos Token"
        }

        crystalRegex.findAll(msg).forEach { match ->
            val qty = match.groupValues[1].lowercase(Locale.US)
            rewards += "$qty Crystals"
        }

        if (pabRegex.containsMatchIn(msg)) {
            rewards += "Primary Attributes Bonuses"
        }

        highGradeRegex.findAll(msg).forEach { match ->
            val qty = match.groupValues[1].lowercase(Locale.US)
            rewards += if (qty.isNotBlank()) "$qty High-Grade Materials" else "High-Grade Materials"
        }

        if (bindingRegex.containsMatchIn(msg)) {
            rewards += "Bindings"
        }

        if (charmPouchRegex.containsMatchIn(msg)) {
            rewards += "Charm Pouch"
        } else if (charmRegex.containsMatchIn(msg)) {
            rewards += "Charms"
        }

        // Fallback for unrecognized non-equipment rewards
        if (detectedQuality == null && rewards.isEmpty()) {
            val fallback = receivedFallbackRegex.find(msg)?.groupValues?.getOrNull(1)?.trim()
            if (!fallback.isNullOrBlank()) {
                rewards += fallback
            }
        }
    }

    return ParsedShrineReward(
        equipmentQuality = detectedQuality,
        equipmentName = sanitizedEqName,
        rewards = rewards,
        isInventoryFullError = false,
    )
}

/**
 * Pure session-grouping accumulator:
 * - Same [itemName] within [SHRINE_SESSION_MERGE_WINDOW_MILLIS] (10 min) of latest session's
 *   [ShrineSessionRecord.lastUpdatedAtMillis] (and not [forceNewSession]) merges into that session.
 * - Different item, > 10 min elapsed, or [forceNewSession] starts a new [ShrineSessionRecord] at index 0.
 * - Capped at [SHRINE_MAX_SESSIONS] (100) newest sessions.
 */
fun mergeOfferingIntoSessions(
    sessions: List<ShrineSessionRecord>,
    itemName: String,
    parsedReward: ParsedShrineReward,
    nowMillis: Long,
    forceNewSession: Boolean = false,
    newSessionId: String = "${nowMillis}_${itemName.hashCode()}",
): List<ShrineSessionRecord> {
    if (parsedReward.isInventoryFullError) return sessions

    val latest = sessions.firstOrNull()
    val elapsed = if (latest != null) nowMillis - latest.lastUpdatedAtMillis else Long.MAX_VALUE
    val canMerge = !forceNewSession &&
        latest?.itemName == itemName &&
        elapsed in 0L..SHRINE_SESSION_MERGE_WINDOW_MILLIS

    val notableName = parsedReward.equipmentName?.takeIf {
        parsedReward.equipmentQuality in SHRINE_NOTABLE_QUALITIES
    }

    if (latest != null && canMerge) {
        val updatedRewards = latest.rewards.toMutableMap()
        parsedReward.rewards.forEach { r ->
            updatedRewards[r] = (updatedRewards[r] ?: 0) + 1
        }
        val updatedEquip = latest.equipmentByQuality.toMutableMap()
        parsedReward.equipmentQuality?.let { q ->
            updatedEquip[q] = (updatedEquip[q] ?: 0) + 1
        }
        val updatedNotable = if (notableName != null) {
            (listOf(notableName) + latest.notableEquipments).take(50)
        } else {
            latest.notableEquipments
        }
        val updated = latest.copy(
            lastUpdatedAtMillis = nowMillis,
            offeredCount = latest.offeredCount + 1,
            rewards = updatedRewards,
            equipmentByQuality = updatedEquip,
            notableEquipments = updatedNotable,
        )
        return listOf(updated) + sessions.drop(1)
    }

    val initialRewards = mutableMapOf<String, Int>()
    parsedReward.rewards.forEach { r ->
        initialRewards[r] = (initialRewards[r] ?: 0) + 1
    }
    val initialEquip = mutableMapOf<String, Int>()
    parsedReward.equipmentQuality?.let { q ->
        initialEquip[q] = 1
    }
    val created = ShrineSessionRecord(
        id = newSessionId,
        startedAtMillis = nowMillis,
        lastUpdatedAtMillis = nowMillis,
        itemName = itemName,
        offeredCount = 1,
        rewards = initialRewards,
        equipmentByQuality = initialEquip,
        notableEquipments = listOfNotNull(notableName),
    )
    return (listOf(created) + sessions).take(SHRINE_MAX_SESSIONS)
}

@Singleton
class ShrineHistoryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val stateKey = stringPreferencesKey("shrine_history_state_json")
    private val stateKeyIsekai = stringPreferencesKey("shrine_history_state_isekai_json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 异世界也有祭坛(The Shrine)，与主世界是两个完全独立的角色/库存，
    // 供奉记录必须分开存，否则两边历史会混在一起。
    private fun keyFor(isekai: Boolean) = if (isekai) stateKeyIsekai else stateKey

    val historyState: StateFlow<ShrineHistoryState> = combine(
        context.shrineHistoryDataStore.data,
        preferencesRepository.prefs.map { it.isekaiMode },
    ) { prefs, isekai ->
        decode(prefs[keyFor(isekai)])
    }.stateIn(scope, SharingStarted.Eagerly, ShrineHistoryState())

    suspend fun recordOffering(
        itemName: String,
        rawMessage: String?,
        equipmentName: String? = null,
        forceNewSession: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ): ParsedShrineReward {
        val parsed = parseShrineReward(rawMessage, equipmentName)
        if (!parsed.isInventoryFullError) {
            updateState { cur ->
                cur.copy(
                    sessions = mergeOfferingIntoSessions(
                        sessions = cur.sessions,
                        itemName = itemName,
                        parsedReward = parsed,
                        nowMillis = nowMillis,
                        forceNewSession = forceNewSession,
                    ),
                )
            }
        }
        return parsed
    }

    suspend fun toggleFilter(enabled: Boolean) {
        updateState { it.copy(filterEnabled = enabled) }
    }

    suspend fun setItemHidden(name: String, hidden: Boolean) {
        updateState { cur ->
            if (hidden) {
                cur.copy(
                    hiddenItems = cur.hiddenItems + name,
                    unhiddenItems = cur.unhiddenItems - name,
                )
            } else {
                val nextHidden = cur.hiddenItems - name
                val stillMatchesPattern = nextHidden.any { pattern ->
                    pattern.isNotBlank() && name.contains(pattern, ignoreCase = true)
                }
                cur.copy(
                    hiddenItems = nextHidden,
                    unhiddenItems = if (stillMatchesPattern) cur.unhiddenItems + name else cur.unhiddenItems - name,
                )
            }
        }
    }

    suspend fun resetHiddenItemsToDefault() {
        updateState {
            it.copy(
                hiddenItems = SHRINE_DEFAULT_HIDDEN_PATTERNS,
                unhiddenItems = emptySet(),
            )
        }
    }

    suspend fun resetHistory() {
        updateState { it.copy(sessions = emptyList()) }
    }

    suspend fun deleteSession(id: String) {
        updateState { cur -> cur.copy(sessions = cur.sessions.filterNot { it.id == id }) }
    }

    private suspend fun updateState(transform: (ShrineHistoryState) -> ShrineHistoryState) {
        val isekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        context.shrineHistoryDataStore.edit { prefs ->
            val key = keyFor(isekai)
            val current = decode(prefs[key])
            val updated = transform(current)
            prefs[key] = json.encodeToString(updated)
        }
    }

    private fun decode(raw: String?): ShrineHistoryState {
        if (raw.isNullOrBlank()) return ShrineHistoryState()
        return runCatching { json.decodeFromString<ShrineHistoryState>(raw) }
            .getOrDefault(ShrineHistoryState())
    }

    suspend fun exportStates(): Pair<ShrineHistoryState, ShrineHistoryState> {
        val prefs = context.shrineHistoryDataStore.data.first()
        return decode(prefs[stateKey]) to decode(prefs[stateKeyIsekai])
    }

    suspend fun restoreStates(persistent: ShrineHistoryState?, isekai: ShrineHistoryState?) {
        context.shrineHistoryDataStore.edit { prefs ->
            if (persistent != null) prefs[stateKey] = json.encodeToString(persistent)
            if (isekai != null) prefs[stateKeyIsekai] = json.encodeToString(isekai)
        }
    }
}
