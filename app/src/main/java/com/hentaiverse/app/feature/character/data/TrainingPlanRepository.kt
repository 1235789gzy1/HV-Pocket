package com.hentaiverse.app.feature.character.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.trainingPlanDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_training_plan")

@Serializable
data class TrainingPlanItem(
    val id: String,
    val trainingName: String,
    val targetLevel: Int,
)

@Serializable
data class TrainingPlanState(
    val items: List<TrainingPlanItem> = emptyList(),
    val autoRunEnabled: Boolean = true,
    val lastWatchedActiveName: String? = null,
    /**
     * 被监控训练的预计结束时刻（本地毫秒，由服务器进度反推）。
     * 0 表示没有可信锚点（旧数据或页面未给出进度），此时只能信任页面快照。
     */
    val lastWatchedFinishAtMillis: Long = 0L,
)

@Singleton
class TrainingPlanRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val stateKey = stringPreferencesKey("training_plan_state_json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val state: StateFlow<TrainingPlanState> = context.trainingPlanDataStore.data
        .map { prefs -> decode(prefs[stateKey]) }
        .stateIn(scope, SharingStarted.Eagerly, TrainingPlanState())

    suspend fun addOrUpdatePlan(trainingName: String, targetLevel: Int) {
        update { cur ->
            val existingIdx = cur.items.indexOfFirst { it.trainingName.equals(trainingName, ignoreCase = true) }
            val nextItems = if (existingIdx >= 0) {
                cur.items.toMutableList().apply {
                    this[existingIdx] = this[existingIdx].copy(targetLevel = targetLevel)
                }
            } else {
                cur.items + TrainingPlanItem(
                    id = "${System.currentTimeMillis()}_${trainingName.hashCode()}",
                    trainingName = trainingName,
                    targetLevel = targetLevel,
                )
            }
            cur.copy(items = nextItems, autoRunEnabled = true)
        }
    }

    suspend fun removePlan(id: String) {
        update { cur -> cur.copy(items = cur.items.filterNot { it.id == id }) }
    }

    suspend fun exportState(): TrainingPlanState =
        decode(context.trainingPlanDataStore.data.first()[stateKey])

    suspend fun restoreState(state: TrainingPlanState) {
        context.trainingPlanDataStore.edit { prefs ->
            prefs[stateKey] = json.encodeToString(state)
        }
    }

    suspend fun clearPlans() {
        update { cur -> cur.copy(items = emptyList()) }
    }

    suspend fun setAutoRunEnabled(enabled: Boolean) {
        update { cur -> cur.copy(autoRunEnabled = enabled) }
    }

    suspend fun setLastWatchedActiveName(name: String?) {
        update { cur ->
            cur.copy(
                lastWatchedActiveName = name,
                lastWatchedFinishAtMillis = if (name == null) 0L else cur.lastWatchedFinishAtMillis,
            )
        }
    }

    /** 记录被监控训练及其预计结束时刻；值未变化时不写盘，避免高频轮询刷写 DataStore。 */
    suspend fun markWatchedActive(name: String, finishAtMillis: Long) {
        update { cur ->
            if (cur.lastWatchedActiveName == name && cur.lastWatchedFinishAtMillis == finishAtMillis) {
                cur
            } else {
                cur.copy(lastWatchedActiveName = name, lastWatchedFinishAtMillis = finishAtMillis)
            }
        }
    }

    /** 直接读取 DataStore 最新值，避免 StateFlow 暖机期读到默认值而丢失监控锚点。 */
    suspend fun snapshot(): TrainingPlanState = decode(context.trainingPlanDataStore.data.first()[stateKey])

    suspend fun replaceState(transform: (TrainingPlanState) -> TrainingPlanState) {
        update(transform)
    }

    private suspend fun update(transform: (TrainingPlanState) -> TrainingPlanState) {
        context.trainingPlanDataStore.edit { prefs ->
            val cur = decode(prefs[stateKey])
            val next = transform(cur)
            prefs[stateKey] = json.encodeToString(next)
        }
    }

    private fun decode(raw: String?): TrainingPlanState {
        if (raw.isNullOrBlank()) return TrainingPlanState()
        return runCatching { json.decodeFromString<TrainingPlanState>(raw) }.getOrDefault(TrainingPlanState())
    }
}
