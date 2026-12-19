package com.hentaiverse.app.feature.battle.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.feature.battle.domain.BattleType
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class PersistedBattleDrop(
    val name: String,
    val kind: String,
    val count: Long,
)

@Serializable
data class PersistedDamageDetail(
    val byType: Map<String, Long> = emptyMap(),
    val outcomes: Map<String, Int> = emptyMap(),
    val extra: Long = 0L,
)

/**
 * 完整可序列化的战后结算快照（不含原始日志 lines，确保清理原始日志后仍可原样打开完整战后统计页）。
 */
@Serializable
data class PersistedBattleSettlement(
    val outcome: String = "Unknown",
    val roundCurrent: Int? = null,
    val roundTotal: Int? = null,
    val battleName: String? = null,
    val actions: Int = 0,
    val turns: Int = 0,
    val elapsedMillis: Long? = null,
    val peakSpeed: Double? = null,
    val riddles: Int = 0,
    val sparks: Int = 0,
    val dealt: Map<String, PersistedDamageDetail> = emptyMap(),
    val taken: Map<String, PersistedDamageDetail> = emptyMap(),
    val critStacks: Map<Int, Int> = emptyMap(),
    val debuffResists: Map<Int, Int> = emptyMap(),
    val spiritShield: Long = 0L,
    val basicActions: Map<String, Int> = emptyMap(),
    val skills: Map<String, Int> = emptyMap(),
    val items: Map<String, Int> = emptyMap(),
    val exp: Long = 0L,
    val credits: Long = 0L,
    val proficiency: Map<String, String> = emptyMap(),
    val loot: List<PersistedBattleDrop> = emptyList(),
    val salvageLoot: List<PersistedBattleDrop> = emptyList(),
    val salvageCredits: Long = 0L,
)

@Serializable
@Entity(
    tableName = "battle_history",
    indices = [
        Index(value = ["world", "finishedAtMillis"]),
        Index(value = ["world", "battleType"]),
    ],
)
data class BattleHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val world: String,
    val battleType: String,
    val battleName: String,
    val outcome: String,
    val finishedAtMillis: Long,
    val elapsedMillis: Long,
    val roundsCurrent: Int,
    val roundsTotal: Int,
    val turns: Int,
    val actions: Int,
    val actionsPerSec: Float,
    val peakSpeed: Float,
    val sparks: Int,
    val riddles: Int,
    val damageDealt: Long,
    val damageTaken: Long,
    val expGained: Long,
    val creditsGained: Long,
    val totalDropCount: Long,
    val settlementJson: String,
    val logsJson: String,
    val logLineCount: Int,
)

/**
 * 列表与统计汇总用的轻量投影（不加载大体积 settlementJson / logsJson）。
 */
data class BattleHistorySummary(
    val id: Long,
    val world: String,
    val battleType: String,
    val battleName: String,
    val outcome: String,
    val finishedAtMillis: Long,
    val elapsedMillis: Long,
    val roundsCurrent: Int,
    val roundsTotal: Int,
    val turns: Int,
    val actions: Int,
    val actionsPerSec: Float,
    val peakSpeed: Float,
    val sparks: Int,
    val riddles: Int,
    val damageDealt: Long,
    val damageTaken: Long,
    val expGained: Long,
    val creditsGained: Long,
    val totalDropCount: Long,
    val logLineCount: Int,
)

@Dao
interface BattleHistoryDao {
    @Query(
        "SELECT id, world, battleType, battleName, outcome, finishedAtMillis, elapsedMillis, " +
            "roundsCurrent, roundsTotal, turns, actions, actionsPerSec, peakSpeed, sparks, riddles, " +
            "damageDealt, damageTaken, expGained, creditsGained, totalDropCount, logLineCount " +
            "FROM battle_history WHERE world = :world ORDER BY finishedAtMillis DESC",
    )
    fun observeSummaries(world: String): Flow<List<BattleHistorySummary>>

    @Query("SELECT * FROM battle_history ORDER BY finishedAtMillis DESC")
    suspend fun getAll(): List<BattleHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<BattleHistoryEntity>)

    @Query("SELECT * FROM battle_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BattleHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BattleHistoryEntity): Long

    @Query("DELETE FROM battle_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM battle_history WHERE world = :world")
    suspend fun clearWorld(world: String)

    /** 清理超过保留天数的原始日志文本（保留完整战后统计 settlementJson）。 */
    @Query("UPDATE battle_history SET logsJson = '', logLineCount = 0 WHERE finishedAtMillis < :cutoffMillis AND logLineCount > 0")
    suspend fun pruneRawLogsOlderThan(cutoffMillis: Long): Int
}

@Database(
    entities = [BattleHistoryEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class BattleHistoryDatabase : RoomDatabase() {
    abstract fun battleHistoryDao(): BattleHistoryDao
}

@Module
@InstallIn(SingletonComponent::class)
object BattleHistoryDatabaseModule {
    @Provides
    @Singleton
    fun provideBattleHistoryDatabase(@ApplicationContext context: Context): BattleHistoryDatabase =
        Room.databaseBuilder(
            context,
            BattleHistoryDatabase::class.java,
            "hv_battle_history.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideBattleHistoryDao(db: BattleHistoryDatabase): BattleHistoryDao = db.battleHistoryDao()
}

@Singleton
class BattleHistoryRepository @Inject constructor(
    private val dao: BattleHistoryDao,
    private val prefsRepo: AppPreferencesRepository,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun observeSummaries(isIsekai: Boolean): Flow<List<BattleHistorySummary>> =
        dao.observeSummaries(if (isIsekai) "isekai" else "persistent")

    suspend fun getDetail(id: Long): BattleHistoryEntity? =
        runCatching { dao.getById(id) }.getOrNull()

    suspend fun deleteById(id: Long) {
        runCatching { dao.deleteById(id) }
            .onFailure { Timber.w(it, "Failed to delete battle history id=%d", id) }
    }

    suspend fun clearWorld(isIsekai: Boolean) {
        runCatching { dao.clearWorld(if (isIsekai) "isekai" else "persistent") }
            .onFailure { Timber.w(it, "Failed to clear battle history") }
    }

    suspend fun pruneExpiredRawLogs() {
        val days = runCatching { prefsRepo.prefs.first().battleLogRetentionDays }.getOrDefault(7)
        val cutoff = System.currentTimeMillis() - days.toLong() * 24L * 3_600_000L
        runCatching { dao.pruneRawLogsOlderThan(cutoff) }
            .onFailure { Timber.w(it, "Failed to prune expired battle raw logs") }
    }

    internal suspend fun recordSettlement(
        isIsekai: Boolean,
        battleType: BattleType,
        settlement: BattleSettlement,
    ) {
        val resolvedType = if (battleType != BattleType.UNKNOWN) {
            battleType
        } else {
            BattleType.detectFromLogs(settlement.lines.map { it.text })
                ?: settlement.battleName?.let { BattleType.fromQuery(it) }
                ?: BattleType.UNKNOWN
        }
        val outcomeName = when (settlement.outcome) {
            BattleOutcome.Victory -> "Victory"
            BattleOutcome.Defeat -> "Defeat"
            BattleOutcome.Fled -> "Fled"
            BattleOutcome.Unknown -> "Unknown"
        }
        val drops = settlement.loot.entries.map { (loot, count) ->
            PersistedBattleDrop(name = loot.name, kind = loot.kind.name, count = count)
        }
        val salvageDrops = settlement.salvageLoot.entries.map { (loot, count) ->
            PersistedBattleDrop(name = loot.name, kind = loot.kind.name, count = count)
        }
        val persisted = PersistedBattleSettlement(
            outcome = outcomeName,
            roundCurrent = settlement.round?.current,
            roundTotal = settlement.round?.total,
            battleName = settlement.battleName,
            actions = settlement.actions,
            turns = settlement.turns,
            elapsedMillis = settlement.elapsedMillis,
            peakSpeed = settlement.peakSpeed,
            riddles = settlement.riddles,
            sparks = settlement.sparks,
            dealt = settlement.dealt.entries.associate { (k, v) ->
                k.name to PersistedDamageDetail(
                    byType = v.byType,
                    outcomes = v.outcomes.entries.associate { (hk, hv) -> hk.name to hv },
                    extra = v.extra,
                )
            },
            taken = settlement.taken.entries.associate { (k, v) ->
                k.name to PersistedDamageDetail(
                    byType = v.byType,
                    outcomes = v.outcomes.entries.associate { (hk, hv) -> hk.name to hv },
                    extra = v.extra,
                )
            },
            critStacks = settlement.critStacks,
            debuffResists = settlement.debuffResists,
            spiritShield = settlement.spiritShield,
            basicActions = settlement.basicActions,
            skills = settlement.skills,
            items = settlement.items,
            exp = settlement.exp,
            credits = settlement.credits,
            proficiency = settlement.proficiency.mapValues { (_, v) -> v.stripTrailingZeros().toPlainString() },
            loot = drops,
            salvageLoot = salvageDrops,
            salvageCredits = settlement.salvageCredits,
        )
        val elapsed = (settlement.elapsedMillis ?: 0L).coerceAtLeast(0L)
        val avgSpeed = if (elapsed >= 500L && settlement.turns > 0) {
            (settlement.turns * 1000.0 / elapsed).toFloat()
        } else 0f
        val peak = (settlement.peakSpeed?.toFloat() ?: avgSpeed).coerceAtLeast(avgSpeed)
        val rawLines = settlement.lines.map { it.text }
        val entity = BattleHistoryEntity(
            world = if (isIsekai) "isekai" else "persistent",
            battleType = resolvedType.name,
            battleName = settlement.battleName.orEmpty(),
            outcome = outcomeName,
            finishedAtMillis = System.currentTimeMillis(),
            elapsedMillis = elapsed,
            roundsCurrent = settlement.round?.current ?: 1,
            roundsTotal = settlement.round?.total ?: 1,
            turns = settlement.turns,
            actions = settlement.actions,
            actionsPerSec = avgSpeed,
            peakSpeed = peak,
            sparks = settlement.sparks,
            riddles = settlement.riddles,
            damageDealt = settlement.dealt.values.sumOf { it.total },
            damageTaken = settlement.taken.values.sumOf { it.total },
            expGained = settlement.exp,
            creditsGained = settlement.credits,
            totalDropCount = drops.sumOf { it.count },
            settlementJson = runCatching { json.encodeToString(persisted) }.getOrDefault("{}"),
            logsJson = runCatching { json.encodeToString(rawLines) }.getOrDefault("[]"),
            logLineCount = rawLines.size,
        )
        runCatching { dao.insert(entity) }
            .onFailure { Timber.w(it, "Failed to save battle history record") }
        pruneExpiredRawLogs()
    }

    /** 将本地留存的历史记录 100% 还原为原生 [BattleSettlement]，直接复用原版战后结算界面。 */
    internal fun toBattleSettlement(entity: BattleHistoryEntity): BattleSettlement {
        val p = runCatching { json.decodeFromString<PersistedBattleSettlement>(entity.settlementJson) }
            .getOrElse { PersistedBattleSettlement() }
        val outcome = when (p.outcome) {
            "Victory" -> BattleOutcome.Victory
            "Defeat" -> BattleOutcome.Defeat
            "Fled" -> BattleOutcome.Fled
            else -> BattleOutcome.Unknown
        }
        val round = if (p.roundCurrent != null && p.roundTotal != null) {
            BattleRound(p.roundCurrent, p.roundTotal)
        } else {
            BattleRound(entity.roundsCurrent, entity.roundsTotal)
        }
        fun decodeDamageMap(src: Map<String, PersistedDamageDetail>): Map<BattleDamageKind, BattleDamage> =
            src.entries.mapNotNull { (k, v) ->
                val kind = runCatching { BattleDamageKind.valueOf(k) }.getOrNull() ?: return@mapNotNull null
                val outcomes = v.outcomes.entries.mapNotNull { (hk, hv) ->
                    runCatching { BattleHit.valueOf(hk) }.getOrNull()?.let { it to hv }
                }.toMap()
                kind to BattleDamage(byType = v.byType, outcomes = outcomes, extra = v.extra)
            }.toMap()

        val prof = p.proficiency.entries.mapNotNull { (k, v) ->
            v.toBigDecimalOrNull()?.let { k to it }
        }.toMap()
        val loot = p.loot.associate { d ->
            val kind = runCatching { BattleLootKind.valueOf(d.kind) }.getOrDefault(BattleLootKind.Other)
            BattleLoot(d.name, kind) to d.count
        }
        val salvageLoot = p.salvageLoot.associate { d ->
            val kind = runCatching { BattleLootKind.valueOf(d.kind) }.getOrDefault(BattleLootKind.Material)
            BattleLoot(d.name, kind) to d.count
        }
        val rawLogs = decodeLogs(entity.logsJson).map { BattleLogLine(it) }
        return BattleSettlement(
            outcome = outcome,
            round = round,
            battleName = p.battleName ?: entity.battleName.takeIf { it.isNotBlank() },
            actions = p.actions,
            turns = p.turns,
            elapsedMillis = p.elapsedMillis ?: entity.elapsedMillis.takeIf { it > 0L },
            peakSpeed = p.peakSpeed ?: entity.peakSpeed.toDouble().takeIf { it > 0.0 },
            riddles = p.riddles,
            sparks = p.sparks,
            dealt = decodeDamageMap(p.dealt),
            taken = decodeDamageMap(p.taken),
            critStacks = p.critStacks,
            debuffResists = p.debuffResists,
            spiritShield = p.spiritShield,
            basicActions = p.basicActions,
            skills = p.skills,
            items = p.items,
            exp = p.exp,
            credits = p.credits,
            proficiency = prof,
            loot = loot,
            lines = rawLogs,
            salvageLoot = salvageLoot,
            salvageCredits = p.salvageCredits,
        )
    }

    fun decodeLogs(logsJson: String): List<String> =
        if (logsJson.isBlank() || logsJson == "[]") emptyList()
        else runCatching { json.decodeFromString<List<String>>(logsJson) }.getOrDefault(emptyList())
}
