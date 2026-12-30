package com.hv.pocket.feature.battle.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hv.pocket.feature.battle.domain.BattleRule
import com.hv.pocket.feature.battle.domain.BattleRuleEngine
import com.hv.pocket.feature.battle.domain.JpxConfigImporter
import com.hv.pocket.feature.battle.domain.RuleAction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.battleRulesDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_battle_rules")

/** 战斗规则 JSON 编解码工具（支持单条与批量导入导出；分享导出时自动剔除个人物品槽位）。 */
object BattleRuleCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        classDiscriminator = "type"
    }

    /** 递归剔除物品动作中的个人槽位键（仅保留物品名），确保分享给他人时通用。 */
    fun stripPersonalSlots(rule: BattleRule): BattleRule {
        fun clean(action: RuleAction?): RuleAction? = when (action) {
            is RuleAction.UseItem -> action.copy(slotKey = null)
            else -> action
        }
        val cleanedActions = rule.effectiveActions.mapNotNull { clean(it) }
        return rule.copy(
            action = clean(rule.action),
            actions = cleanedActions,
            childRules = rule.childRules.map { stripPersonalSlots(it) },
        )
    }

    /** 导出单条规则用于剪贴板分享（自动剔除个人物品槽位）。 */
    fun encodeRule(rule: BattleRule): String = json.encodeToString(stripPersonalSlots(rule))

    /** 批量导出规则用于剪贴板分享（自动剔除个人物品槽位）。 */
    fun encodeRules(rules: List<BattleRule>): String = json.encodeToString(rules.map { stripPersonalSlots(it) })

    /** 本地持久化编码（保留槽位信息用于检测槽位变动）。 */
    internal fun encodeForLocalStorage(rules: List<BattleRule>): String = json.encodeToString(rules)

    /** 解析剪贴板 JSON：兼容单条规则对象 `{...}` 或规则数组 `[...]`。 */
    fun decodeImportedRules(raw: String): Result<List<BattleRule>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Empty clipboard" }
        val decoded = if (trimmed.startsWith("[")) {
            json.decodeFromString<List<BattleRule>>(trimmed)
        } else {
            listOf(json.decodeFromString<BattleRule>(trimmed))
        }
        require(decoded.isNotEmpty()) { "No rules found" }
        decoded
    }
}

@Singleton
class BattleRuleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private fun decodeWorldRules(raw: String?): List<BattleRule> {
        val trimmed = raw?.trim()
        return when {
            trimmed == null -> BattleRuleEngine.initialDefaultRules()
            trimmed.isEmpty() || trimmed == "[]" -> emptyList()
            else -> BattleRuleCodec.decodeImportedRules(trimmed)
                .onFailure { Timber.w(it, "Failed to decode battle rules; returning empty list") }
                .getOrElse { emptyList() }
        }
    }

    /** 主世界战斗规则流（兼容旧调用方）。 */
    val rules: Flow<List<BattleRule>> = context.battleRulesDataStore.data.map { prefs ->
        decodeWorldRules(prefs[KEY_RULES_JSON])
    }

    /** 异世界（赛季服）战斗规则流，与主世界完全隔离。 */
    val isekaiRules: Flow<List<BattleRule>> = context.battleRulesDataStore.data.map { prefs ->
        decodeWorldRules(prefs[KEY_RULES_JSON_ISEKAI])
    }

    fun rulesForWorld(isIsekai: Boolean): Flow<List<BattleRule>> =
        if (isIsekai) isekaiRules else rules

    private fun keyForWorld(isIsekai: Boolean): Preferences.Key<String> =
        if (isIsekai) KEY_RULES_JSON_ISEKAI else KEY_RULES_JSON

    suspend fun saveRules(list: List<BattleRule>, isIsekai: Boolean = false) {
        val encoded = BattleRuleCodec.encodeForLocalStorage(list)
        context.battleRulesDataStore.edit { it[keyForWorld(isIsekai)] = encoded }
    }

    suspend fun toggleRule(ruleId: String, enabled: Boolean, isIsekai: Boolean = false) {
        val current = rulesForWorld(isIsekai).first()
        saveRules(current.map { if (it.id == ruleId) it.copy(enabled = enabled) else it }, isIsekai)
    }

    suspend fun addRule(rule: BattleRule, isIsekai: Boolean = false) {
        val current = rulesForWorld(isIsekai).first()
        saveRules(current + rule, isIsekai)
    }

    suspend fun updateRule(rule: BattleRule, isIsekai: Boolean = false) {
        val current = rulesForWorld(isIsekai).first()
        val exists = current.any { it.id == rule.id }
        val updated = if (exists) {
            current.map { if (it.id == rule.id) rule else it }
        } else {
            current + rule
        }
        saveRules(updated, isIsekai)
    }

    /** 原子批量更新多条规则（用于 2D 快捷网格拖拽/挤压排版，避免并发覆盖）。 */
    suspend fun updateRulesBatch(updatedRules: List<BattleRule>, isIsekai: Boolean = false) {
        if (updatedRules.isEmpty()) return
        val byId = updatedRules.associateBy { it.id }
        val current = rulesForWorld(isIsekai).first()
        val merged = current.map { byId[it.id] ?: it }
        saveRules(merged, isIsekai)
    }

    suspend fun deleteRule(ruleId: String, isIsekai: Boolean = false) {
        val current = rulesForWorld(isIsekai).first()
        saveRules(current.filterNot { it.id == ruleId }, isIsekai)
    }

    suspend fun moveRule(ruleId: String, delta: Int, isIsekai: Boolean = false) {
        if (delta == 0) return
        val current = rulesForWorld(isIsekai).first().toMutableList()
        val idx = current.indexOfFirst { it.id == ruleId }
        if (idx < 0) return
        val kind = current[idx].triggerKind
        // 只在同触发类型（普通规则 vs 快捷按钮）内寻找相邻目标，避免被另一类隐藏规则挡住导致点一次不动
        val target = if (delta < 0) {
            (idx - 1 downTo 0).firstOrNull { current[it].triggerKind == kind }
        } else {
            (idx + 1 until current.size).firstOrNull { current[it].triggerKind == kind }
        } ?: return
        val item = current.removeAt(idx)
        current.add(target, item)
        saveRules(current, isIsekai)
    }

    /** 插入式拖拽重排：把 [fromId] 移动到 [toId] 所在位置。 */
    suspend fun reorderRule(fromId: String, toId: String, isIsekai: Boolean = false) {
        if (fromId == toId) return
        val current = rulesForWorld(isIsekai).first().toMutableList()
        val fromIdx = current.indexOfFirst { it.id == fromId }
        val toIdx = current.indexOfFirst { it.id == toId }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        val item = current.removeAt(fromIdx)
        current.add(toIdx, item)
        saveRules(current, isIsekai)
    }

    /**
     * 将一个世界的战斗规则与快捷按钮同步到另一个世界：
     * - [overwrite] = true：完全覆盖目标世界配置；
     * - [overwrite] = false：增量同步（保留目标世界已有规则，仅追加目标中不存在的规则，按 id 与同名同类型去重）。
     */
    suspend fun syncRulesBetweenWorlds(fromIsekai: Boolean, overwrite: Boolean = false): Int {
        val source = rulesForWorld(fromIsekai).first()
        if (overwrite) {
            saveRules(source, isIsekai = !fromIsekai)
            return source.size
        }
        val target = rulesForWorld(!fromIsekai).first()
        val toAdd = source.filter { src ->
            target.none { existing ->
                existing.id == src.id ||
                    (existing.name.isNotBlank() && existing.name == src.name && existing.triggerKind == src.triggerKind)
            }
        }
        if (toAdd.isNotEmpty()) {
            saveRules(target + toAdd, isIsekai = !fromIsekai)
        }
        return toAdd.size
    }

    /** 从剪贴板或文件 JSON 导入规则配置（兼容原生规则 JSON 与 JPX cfgBattle 配置），采用整体替换策略避免旧规则顶掉导入配置。 */
    suspend fun importFromJson(
        rawJson: String,
        isIsekai: Boolean = false,
        overwrite: Boolean = false,
        forceTriggerKind: com.hv.pocket.feature.battle.domain.RuleTriggerKind? = null,
    ): Result<Int> {
        val parsed = if (JpxConfigImporter.isJpxConfig(rawJson)) {
            JpxConfigImporter.convert(rawJson).map { it.rules }
        } else {
            BattleRuleCodec.decodeImportedRules(rawJson)
        }
        val rawImported = parsed.getOrElse { return Result.failure(it) }
        val imported = if (forceTriggerKind != null) {
            rawImported.map { r ->
                r.copy(
                    triggerKind = forceTriggerKind,
                    buttonLabel = if (forceTriggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON) {
                        r.buttonLabel.ifBlank { r.name.ifBlank { "快捷按钮" } }
                    } else {
                        r.buttonLabel
                    },
                )
            }
        } else {
            rawImported
        }
        val current = rulesForWorld(isIsekai).first()
        val hasTap = imported.any { it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.ENEMY_TAP }
        val hasBtn = imported.any { it.triggerKind == com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON }

        val baseList = if (overwrite) {
            when {
                hasTap && !hasBtn -> current.filter { it.triggerKind != com.hv.pocket.feature.battle.domain.RuleTriggerKind.ENEMY_TAP }
                hasBtn && !hasTap -> current.filter { it.triggerKind != com.hv.pocket.feature.battle.domain.RuleTriggerKind.CUSTOM_BUTTON }
                else -> emptyList()
            }
        } else {
            current
        }

        val usedIds = baseList.mapTo(HashSet()) { it.id }
        val normalized = imported.map { rule ->
            if (rule.id.isBlank() || rule.id in usedIds) {
                val freshId = UUID.randomUUID().toString()
                usedIds += freshId
                rule.copy(id = freshId)
            } else {
                usedIds += rule.id
                rule
            }
        }
        saveRules(baseList + normalized, isIsekai)
        return Result.success(normalized.size)
    }

    suspend fun clearAllRules(isIsekai: Boolean = false) {
        saveRules(emptyList(), isIsekai)
    }

    companion object {
        private val KEY_RULES_JSON = stringPreferencesKey("rules_json")
        private val KEY_RULES_JSON_ISEKAI = stringPreferencesKey("rules_json_isekai")
    }
}
