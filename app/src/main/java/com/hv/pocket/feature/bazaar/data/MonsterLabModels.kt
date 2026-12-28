package com.hv.pocket.feature.bazaar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.monsterLabDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_monster_lab")

@Serializable
data class MonsterSlotInfo(
    val slot: Int,
    val name: String,
    val powerLevel: Int,
    val monsterClass: String,
    val morale: Int = 24_000,       // 0..24000
    val moralePercent: Int = 100,   // 0..100
    val hunger: Int = 24_000,       // 0..24000
    val hungerPercent: Int = 100,   // 0..100
    val isEmpty: Boolean = false,
    val createUrl: String? = null,
    val wins: Int? = null,
    val kills: Int? = null,
    val giftChanceModifier: String? = null,
    val statsUpdatedAtMillis: Long = 0L,
)

@Serializable
data class MonsterGiftBatch(
    val monsterName: String,
    val items: Map<String, Int>,
)

@Serializable
data class MonsterGiftLogEntry(
    val timestampMillis: Long,
    val utcDate: String,
    val monsterName: String,
    val items: Map<String, Int>,
) {
    val totalCount: Int get() = items.values.sum()
}

@Serializable
data class MonsterUpgradePreset(
    val id: String,
    val name: String,
    val crystalTargets: Map<String, Int> = emptyMap(),
    val chaosTargets: Map<String, Int> = emptyMap(),
    val renameTemplate: String? = null,
)

@Serializable
data class MonsterLabPersistedData(
    val trackingStartedAtMillis: Long = System.currentTimeMillis(),
    val lastFetchedAtMillis: Long = 0L,
    val lastPopupHash: String? = null,
    val lastPopupUtcDate: String? = null,
    val popupSummary: MonsterGiftPopupSummary? = null,
    @SerialName("lastPopupSummaryText") private val legacyPopupSummaryText: String? = null,
    /** Total gifts given per monster name (lowercase key -> count) */
    val monsterGiftTotals: Map<String, Int> = emptyMap(),
    /** Detailed item counts per monster name (lowercase key -> (itemName -> count)) */
    val monsterGiftDetails: Map<String, Map<String, Int>> = emptyMap(),
    /** Latest gift count received in the most recent popup per monster name */
    val latestGainsByMonster: Map<String, Map<String, Int>> = emptyMap(),
    /** Aggregated item totals across all monsters since trackingStartedAtMillis */
    val totalItemsSummary: Map<String, Int> = emptyMap(),
    /** Chronological log entries (newest first, capped at 200) */
    val rewardLogs: List<MonsterGiftLogEntry> = emptyList(),
    /** Cached monster list snapshot */
    val monsters: List<MonsterSlotInfo> = emptyList(),
    val feedCost: MonsterFeedCost? = null,
    val unlockSlotCost: Int? = null,
    val unlockSlotStock: Int? = null,
    /** User-saved custom upgrade & rename presets */
    val upgradePresets: List<MonsterUpgradePreset> = emptyList(),
    /** 后台自动巡检收到的未查看送礼批次：玩家下次点进怪物实验室时自动补弹送礼弹窗，关闭后清空。 */
    val unviewedGiftBatches: List<MonsterGiftBatch> = emptyList(),
) {
    val totalGiftsCount: Int get() = totalItemsSummary.values.sum()

    // 旧缓存只保留摘要中的数值，不把已翻译文本传给界面。
    val latestPopupSummary: MonsterGiftPopupSummary?
        get() = popupSummary ?: legacyPopupSummaryText?.let { text ->
            val counts = Regex("""\d+""").findAll(text).map { it.value.toIntOrNull() }.toList()
            val monsters = counts.getOrNull(0)
            val gifts = counts.getOrNull(1)
            if (counts.size == 2 && monsters != null && gifts != null) {
                MonsterGiftPopupSummary(monsters, gifts)
            } else null
        }
}

@Serializable
data class MonsterGiftPopupSummary(val monsterCount: Int, val giftCount: Int)

@Serializable
data class MonsterFeedCost(
    val cuisine: Int,
    val chow: Int,
    val happyPills: Int = 0,
    val cuisineStock: Long? = null,
    val chowStock: Long? = null,
    val happyPillsStock: Long? = null,
)

data class MonsterCreateClassOption(
    val id: String,
    val key: String,
    val name: String,
    val imagePath: String? = null,
)

data class MonsterCreatePatkOption(
    val value: String,
    val label: String,
)

data class ParsedMonsterCreatePage(
    val isLoggedIn: Boolean,
    val formAction: String,
    val hiddenFields: Map<String, String>,
    val classOptions: List<MonsterCreateClassOption>,
    val patkOptions: List<MonsterCreatePatkOption>,
    val nameFieldName: String? = null,
    val infoNotes: List<String> = emptyList(),
    val costNote: String? = null,
    val messageBoxText: String? = null,
) {
    val canCreate: Boolean
        get() = isLoggedIn && classOptions.isNotEmpty()
}

@Singleton
class MonsterLabRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val dataKey = stringPreferencesKey("monster_lab_data_json")

    val data: Flow<MonsterLabPersistedData> = context.monsterLabDataStore.data.map { prefs ->
        val raw = prefs[dataKey]
        if (raw.isNullOrBlank()) {
            MonsterLabPersistedData()
        } else {
            runCatching { json.decodeFromString<MonsterLabPersistedData>(raw) }
                .getOrElse { MonsterLabPersistedData() }
        }
    }

    suspend fun applyParsedPage(
        parsed: ParsedMonsterLabPage,
        nowMillis: Long = System.currentTimeMillis(),
        markUnviewed: Boolean = false,
    ) {
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: MonsterLabPersistedData(trackingStartedAtMillis = nowMillis)

            val updatedTotalsByMonster = current.monsterGiftTotals.toMutableMap()
            val updatedDetailsByMonster = current.monsterGiftDetails
                .mapValues { it.value.toMutableMap() }
                .toMutableMap()
            val updatedSummary = current.totalItemsSummary.toMutableMap()
            val updatedLogs = current.rewardLogs.toMutableList()
            var latestGains = current.latestGainsByMonster
            var popupHash = current.lastPopupHash
            var popupUtcDate = current.lastPopupUtcDate
            var popupSummary = current.latestPopupSummary
            var unviewedBatches = current.unviewedGiftBatches

            // Record popup gift batches only if this popup content hasn't been counted yet
            if (parsed.giftBatches.isNotEmpty() && parsed.popupHash != null &&
                parsed.popupHash != current.lastPopupHash
            ) {
                popupHash = parsed.popupHash
                popupUtcDate = parsed.utcDate
                val gainsMap = mutableMapOf<String, Map<String, Int>>()

                parsed.giftBatches.forEach { batch ->
                    val key = batch.monsterName.trim().lowercase()
                    val batchTotal = batch.items.values.sum()
                    updatedTotalsByMonster[key] = (updatedTotalsByMonster[key] ?: 0) + batchTotal

                    val mobDetail = updatedDetailsByMonster.getOrPut(key) { mutableMapOf() }
                    batch.items.forEach { (itemName, count) ->
                        mobDetail[itemName] = (mobDetail[itemName] ?: 0) + count
                        updatedSummary[itemName] = (updatedSummary[itemName] ?: 0) + count
                    }

                    gainsMap[key] = batch.items
                    updatedLogs.add(
                        0,
                        MonsterGiftLogEntry(
                            timestampMillis = nowMillis,
                            utcDate = parsed.utcDate,
                            monsterName = batch.monsterName,
                            items = batch.items,
                        )
                    )
                }

                latestGains = gainsMap
                val totalMobs = parsed.giftBatches.size
                val totalItems = parsed.giftBatches.sumOf { it.items.values.sum() }
                popupSummary = MonsterGiftPopupSummary(totalMobs, totalItems)
                if (markUnviewed) {
                    unviewedBatches = unviewedBatches + parsed.giftBatches
                }
            }

            val mergedMonsters = if (parsed.hasSlotList) {
                val previousBySlot = current.monsters.associateBy { it.slot }
                parsed.monsters.map { incoming ->
                    val prev = previousBySlot[incoming.slot]
                    if (!incoming.isEmpty && prev != null && !prev.isEmpty &&
                        prev.name.equals(incoming.name, ignoreCase = true)
                    ) {
                        incoming.copy(
                            wins = incoming.wins ?: prev.wins,
                            kills = incoming.kills ?: prev.kills,
                            giftChanceModifier = incoming.giftChanceModifier ?: prev.giftChanceModifier,
                            statsUpdatedAtMillis = if (incoming.statsUpdatedAtMillis > 0L) {
                                incoming.statsUpdatedAtMillis
                            } else {
                                prev.statsUpdatedAtMillis
                            },
                        )
                    } else {
                        incoming
                    }
                }
            } else {
                current.monsters
            }

            val updated = current.copy(
                lastFetchedAtMillis = nowMillis,
                lastPopupHash = popupHash,
                lastPopupUtcDate = popupUtcDate,
                popupSummary = popupSummary,
                legacyPopupSummaryText = null,
                monsterGiftTotals = updatedTotalsByMonster,
                monsterGiftDetails = updatedDetailsByMonster.mapValues { it.value.toMap() },
                latestGainsByMonster = latestGains,
                totalItemsSummary = updatedSummary,
                rewardLogs = updatedLogs.take(200),
                monsters = mergedMonsters,
                feedCost = if (parsed.hasSlotList) parsed.feedCost else current.feedCost,
                unlockSlotCost = if (parsed.hasSlotList) parsed.unlockSlotCost else current.unlockSlotCost,
                unlockSlotStock = if (parsed.hasSlotList) parsed.unlockSlotStock else current.unlockSlotStock,
                unviewedGiftBatches = unviewedBatches,
            )
            prefs[dataKey] = json.encodeToString(updated)
        }
    }

    suspend fun clearUnviewedGiftBatches() {
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: return@edit
            if (current.unviewedGiftBatches.isEmpty()) return@edit
            prefs[dataKey] = json.encodeToString(current.copy(unviewedGiftBatches = emptyList()))
        }
    }

    suspend fun updateMonsterStatsBatch(
        details: List<MonsterDetailPage>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (details.isEmpty()) return
        val detailBySlot = details.filter { it.isLoggedIn && it.slot > 0 }.associateBy { it.slot }
        if (detailBySlot.isEmpty()) return
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: return@edit
            val updatedMonsters = current.monsters.map { slotInfo ->
                val detail = detailBySlot[slotInfo.slot] ?: return@map slotInfo
                if (slotInfo.isEmpty) return@map slotInfo
                slotInfo.copy(
                    name = detail.name.ifBlank { slotInfo.name },
                    powerLevel = if (detail.powerLevel > 0) detail.powerLevel else slotInfo.powerLevel,
                    morale = detail.morale ?: slotInfo.morale,
                    moralePercent = detail.moralePercent ?: slotInfo.moralePercent,
                    hunger = detail.hunger ?: slotInfo.hunger,
                    hungerPercent = detail.hungerPercent ?: slotInfo.hungerPercent,
                    wins = detail.wins ?: slotInfo.wins,
                    kills = detail.kills ?: slotInfo.kills,
                    giftChanceModifier = detail.giftChanceModifier ?: slotInfo.giftChanceModifier,
                    statsUpdatedAtMillis = nowMillis,
                )
            }
            prefs[dataKey] = json.encodeToString(current.copy(monsters = updatedMonsters))
        }
    }

    suspend fun updateMonsterStatsFromDetail(
        detail: MonsterDetailPage,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        updateMonsterStatsBatch(listOf(detail), nowMillis)
    }

    suspend fun resetRewardLogs(nowMillis: Long = System.currentTimeMillis()) {
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: MonsterLabPersistedData()

            val reset = current.copy(
                trackingStartedAtMillis = nowMillis,
                lastPopupHash = null,
                lastPopupUtcDate = null,
                popupSummary = null,
                legacyPopupSummaryText = null,
                monsterGiftTotals = emptyMap(),
                monsterGiftDetails = emptyMap(),
                latestGainsByMonster = emptyMap(),
                totalItemsSummary = emptyMap(),
                rewardLogs = emptyList(),
            )
            prefs[dataKey] = json.encodeToString(reset)
        }
    }

    suspend fun saveUpgradePreset(preset: MonsterUpgradePreset) {
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: MonsterLabPersistedData()
            val updatedList = current.upgradePresets.filterNot {
                it.id == preset.id || it.name.equals(preset.name, ignoreCase = true)
            } + preset
            prefs[dataKey] = json.encodeToString(current.copy(upgradePresets = updatedList))
        }
    }

    suspend fun deleteUpgradePreset(presetId: String) {
        context.monsterLabDataStore.edit { prefs ->
            val current = prefs[dataKey]?.let {
                runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull()
            } ?: MonsterLabPersistedData()
            val updatedList = current.upgradePresets.filterNot { it.id == presetId }
            prefs[dataKey] = json.encodeToString(current.copy(upgradePresets = updatedList))
        }
    }

    suspend fun exportPersistedData(): MonsterLabPersistedData {
        val raw = context.monsterLabDataStore.data.first()[dataKey]
        return raw?.let { runCatching { json.decodeFromString<MonsterLabPersistedData>(it) }.getOrNull() }
            ?: MonsterLabPersistedData()
    }

    suspend fun restorePersistedData(data: MonsterLabPersistedData) {
        context.monsterLabDataStore.edit { prefs ->
            prefs[dataKey] = json.encodeToString(data)
        }
    }
}

// ─── Single-Monster Detail / Upgrade / Rename Models (?s=Bazaar&ss=ml&slot=N) ───

data class MonsterCrystalStat(
    val query: String,          // e.g. "pa_str", "er_fire"
    val isPrimary: Boolean,
    val level: Int,             // current upgrade level (+0..+25 or +0..+50)
    val effectiveValue: Int,    // total displayed stat / mitigation
    val nextCost: Long?,        // next 1-level crystal cost parsed from hover tooltip
    val stock: Long?,           // player crystal stock parsed from hover tooltip
)

data class MonsterChaosPerk(
    val query: String,          // e.g. "affect", "health"
    val nameEn: String,         // e.g. "Scavenging"
    val level: Int,             // current level (count of .mcu1)
    val maxLevel: Int,          // total dots (usually 20)
    val isUnlocked: Boolean,    // true when inc.png + do_chaos_upgrade is present
    val nextCost: Long?,        // chaos token cost for next level
    val stock: Long?,           // player chaos token stock
    val unlockHint: String?,    // e.g. "Next upgrade available at powerlevel 5"
    val descriptionEn: String,
)

data class MonsterDetailPage(
    val isLoggedIn: Boolean = true,
    val slot: Int,
    val name: String = "",
    val powerLevel: Int = 0,
    val monsterClass: String = "",
    val morale: Int? = null,
    val moralePercent: Int? = null,
    val hunger: Int? = null,
    val hungerPercent: Int? = null,
    val wins: Int? = null,
    val kills: Int? = null,
    val giftChanceModifier: String? = null,
    val needsActivation: Boolean = false,
    val activationMessage: String? = null,
    val canRename: Boolean = false,
    val canDelete: Boolean = false,
    val crystalStats: List<MonsterCrystalStat> = emptyList(),
    val chaosPerks: List<MonsterChaosPerk> = emptyList(),
    val chaosTokenStock: Long? = null,
    val serverMessage: String? = null,
) {
    val primaryStats: List<MonsterCrystalStat> get() = crystalStats.filter { it.isPrimary }
    val elementalStats: List<MonsterCrystalStat> get() = crystalStats.filter { !it.isPrimary }
}

data class MonsterBatchProgress(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentSlot: Int = 0,
    val currentStep: String = "",
    val succeededCount: Int = 0,
    val skippedRenameCount: Int = 0,
    val failedCount: Int = 0,
    val summaryMessage: String? = null,
)
