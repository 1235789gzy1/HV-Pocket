package com.hentaiverse.app.feature.news.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.newsMonitorDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_news_monitor")

@Serializable
enum class EncounterStatus {
    /** Newly discovered encounter link, ready to enter */
    ACTIVE,
    /** Attempted to visit, did NOT enter battle (kept in cache for retry in case of transient failure) */
    INVALIDATED,
}

@Serializable
data class EncounterRecord(
    val url: String,
    val encounterKey: String,
    val discoveredAtMillis: Long,
    val status: EncounterStatus = EncounterStatus.ACTIVE,
    val attemptCount: Int = 0,
    val lastAttemptAtMillis: Long? = null,
    val lastReason: String? = null,
)

@Serializable
data class DawnRewardRecord(
    val utcDate: String,
    val exp: String,
    val credits: String,
    val gp: String,
    val hath: String,
    val rewardSummary: String,
    val capturedAtMillis: Long,
    val homeSeenInSession: String? = null,
    val homeDismissed: Boolean = false,
) {
    fun shouldShowOnHome(sessionId: String): Boolean =
        !homeDismissed && (homeSeenInSession == null || homeSeenInSession == sessionId)
}

enum class NewsCheckStatus {
    DAWN_AND_ENCOUNTER, DAWN, ENCOUNTER, NO_EVENTS, SIGN_IN_REQUIRED, FAILED,
}

data class NewsMonitorState(
    val autoCheckEnabled: Boolean = true,
    val checkIntervalMinutes: Int = 10,
    val lastCheckedAtMillis: Long = 0L,
    val lastCheckStatus: NewsCheckStatus? = null,
    val isChecking: Boolean = false,
    val latestDawnReward: DawnRewardRecord? = null,
    val currentEncounter: EncounterRecord? = null,
    val lastHandledEncounterKey: String? = null,
)

@Singleton
class NewsMonitorRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val CHECK_INTERVAL_MIN = intPreferencesKey("check_interval_min")
        val LAST_CHECKED_AT    = longPreferencesKey("last_checked_at")
        val LAST_CHECK_MSG     = stringPreferencesKey("last_check_msg")
        val LATEST_DAWN_JSON   = stringPreferencesKey("latest_dawn_json")
        val HANDLED_ENCOUNTER = stringPreferencesKey("handled_encounter_key")
        val ENCOUNTER_JSON     = stringPreferencesKey("encounter_json")
    }

    val state: Flow<NewsMonitorState> = context.newsMonitorDataStore.data.map { p ->
        val dawn = p[Keys.LATEST_DAWN_JSON]?.let {
            runCatching { json.decodeFromString<DawnRewardRecord>(it) }.getOrNull()
        }
        val encounter = p[Keys.ENCOUNTER_JSON]?.let {
            runCatching { json.decodeFromString<EncounterRecord>(it) }.getOrNull()
        }
        NewsMonitorState(
            autoCheckEnabled = p[Keys.AUTO_CHECK_ENABLED] ?: true,
            checkIntervalMinutes = p[Keys.CHECK_INTERVAL_MIN] ?: 10,
            lastCheckedAtMillis = p[Keys.LAST_CHECKED_AT] ?: 0L,
            lastCheckStatus = p[Keys.LAST_CHECK_MSG]?.let { value ->
                runCatching { NewsCheckStatus.valueOf(value.uppercase(java.util.Locale.ROOT)) }.getOrNull()
            },
            latestDawnReward = dawn,
            currentEncounter = encounter,
            lastHandledEncounterKey = p[Keys.HANDLED_ENCOUNTER],
        )
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.newsMonitorDataStore.edit { it[Keys.AUTO_CHECK_ENABLED] = enabled }
    }

    suspend fun setCheckIntervalMinutes(minutes: Int) {
        context.newsMonitorDataStore.edit { it[Keys.CHECK_INTERVAL_MIN] = minutes.coerceIn(1, 180) }
    }

    suspend fun updateCheckMeta(timestampMillis: Long, status: NewsCheckStatus) {
        context.newsMonitorDataStore.edit { p ->
            p[Keys.LAST_CHECKED_AT] = timestampMillis
            p[Keys.LAST_CHECK_MSG] = status.name
        }
    }

    suspend fun updateDawnHomeState(utcDate: String, sessionId: String, dismiss: Boolean) {
        context.newsMonitorDataStore.edit { p ->
            val current = p[Keys.LATEST_DAWN_JSON]?.let {
                runCatching { json.decodeFromString<DawnRewardRecord>(it) }.getOrNull()
            } ?: return@edit
            if (current.utcDate != utcDate || !current.shouldShowOnHome(sessionId)) return@edit
            val updated = current.copy(homeSeenInSession = sessionId, homeDismissed = dismiss)
            if (updated != current) p[Keys.LATEST_DAWN_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun saveDawnReward(record: DawnRewardRecord) {
        context.newsMonitorDataStore.edit { p ->
            p[Keys.LATEST_DAWN_JSON] = json.encodeToString(record)
        }
    }

    suspend fun saveEncounter(record: EncounterRecord) {
        context.newsMonitorDataStore.edit { p ->
            p[Keys.ENCOUNTER_JSON] = json.encodeToString(record)
        }
    }

    suspend fun clearEncounterManually() {
        context.newsMonitorDataStore.edit { p ->
            p.remove(Keys.ENCOUNTER_JSON)?.let { raw ->
                runCatching { json.decodeFromString<EncounterRecord>(raw) }.getOrNull()?.let {
                    p[Keys.HANDLED_ENCOUNTER] = it.encounterKey
                    when (p[Keys.LAST_CHECK_MSG]) {
                        NewsCheckStatus.DAWN_AND_ENCOUNTER.name -> p[Keys.LAST_CHECK_MSG] = NewsCheckStatus.DAWN.name
                        NewsCheckStatus.ENCOUNTER.name -> p[Keys.LAST_CHECK_MSG] = NewsCheckStatus.NO_EVENTS.name
                    }
                }
            }
        }
    }
}
