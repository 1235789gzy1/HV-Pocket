package com.hentaiverse.app.feature.battle.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hentaiverse.app.feature.battle.domain.BattleRule
import com.hentaiverse.app.feature.battle.domain.BattleRuleEngine
import com.hentaiverse.app.feature.battle.domain.JpxConfigImporter
import com.hentaiverse.app.feature.battle.domain.RuleAction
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
    val rules: Flow<List<BattleRule>> = context.battleRulesDataStore.data.map { prefs ->
        val raw = prefs[KEY_RULES_JSON]
        if (raw.isNullOrBlank()) {
            BattleRuleEngine.defaultPresets()
        } else {
            BattleRuleCodec.decodeImportedRules(raw)
                .onFailure { Timber.w(it, "Failed to decode battle rules; falling back to defaults") }
                .getOrElse { BattleRuleEngine.defaultPresets() }
        }
    }

    suspend fun saveRules(list: List<BattleRule>) {
        val encoded = BattleRuleCodec.encodeForLocalStorage(list)
        context.battleRulesDataStore.edit { it[KEY_RULES_JSON] = encoded }
    }

    suspend fun toggleRule(ruleId: String, enabled: Boolean) {
        val current = rules.first()
        saveRules(current.map { if (it.id == ruleId) it.copy(enabled = enabled) else it })
    }

    suspend fun addRule(rule: BattleRule) {
        val current = rules.first()
        saveRules(current + rule)
    }

    suspend fun updateRule(rule: BattleRule) {
        val current = rules.first()
        val exists = current.any { it.id == rule.id }
        val updated = if (exists) {
            current.map { if (it.id == rule.id) rule else it }
        } else {
            current + rule
        }
        saveRules(updated)
    }

    suspend fun deleteRule(ruleId: String) {
        val current = rules.first()
        saveRules(current.filterNot { it.id == ruleId })
    }

    suspend fun moveRule(ruleId: String, delta: Int) {
        val current = rules.first().toMutableList()
        val idx = current.indexOfFirst { it.id == ruleId }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val item = current.removeAt(idx)
        current.add(target, item)
        saveRules(current)
    }

    /** 从剪贴板或文件 JSON 导入单条或批量规则（兼容原生规则 JSON 与 JPX cfgBattle 配置），自动去重 ID 避免覆盖已有规则。 */
    suspend fun importFromJson(rawJson: String): Result<Int> {
        val parsed = if (JpxConfigImporter.isJpxConfig(rawJson)) {
            JpxConfigImporter.convert(rawJson).map { it.rules }
        } else {
            BattleRuleCodec.decodeImportedRules(rawJson)
        }
        val imported = parsed.getOrElse { return Result.failure(it) }
        val current = rules.first()
        val existingIds = current.mapTo(HashSet(current.size)) { it.id }
        val normalized = imported.map { rule ->
            if (rule.id.isBlank() || rule.id in existingIds) {
                val freshId = UUID.randomUUID().toString()
                existingIds += freshId
                rule.copy(id = freshId)
            } else {
                existingIds += rule.id
                rule
            }
        }
        saveRules(current + normalized)
        return Result.success(normalized.size)
    }

    suspend fun resetDefaults() {
        saveRules(BattleRuleEngine.defaultPresets())
    }

    companion object {
        private val KEY_RULES_JSON = stringPreferencesKey("rules_json")
    }
}
