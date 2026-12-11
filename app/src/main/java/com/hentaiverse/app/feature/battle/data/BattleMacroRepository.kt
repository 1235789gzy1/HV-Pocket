package com.hentaiverse.app.feature.battle.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hentaiverse.app.feature.battle.domain.BattleMacro
import com.hentaiverse.app.feature.battle.domain.BattleMacroEngine
import com.hentaiverse.app.feature.battle.domain.BattleMacroStep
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

private val Context.battleMacrosDataStore: DataStore<Preferences> by preferencesDataStore(name = "hv_battle_macros")

object BattleMacroCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        classDiscriminator = "type"
    }

    fun stripPersonalSlots(macro: BattleMacro): BattleMacro = macro.copy(
        steps = macro.steps.map { step ->
            when (step) {
                is BattleMacroStep.UseItem -> step.copy(slotKey = null)
                is BattleMacroStep.CastSelfMagic -> step
            }
        },
    )

    fun encodeMacro(macro: BattleMacro): String = json.encodeToString(stripPersonalSlots(macro))

    fun encodeMacros(macros: List<BattleMacro>): String = json.encodeToString(macros.map { stripPersonalSlots(it) })

    internal fun encodeForLocalStorage(macros: List<BattleMacro>): String = json.encodeToString(macros)

    fun decodeImportedMacros(raw: String): Result<List<BattleMacro>> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Empty clipboard" }
        val decoded = if (trimmed.startsWith("[")) {
            json.decodeFromString<List<BattleMacro>>(trimmed)
        } else {
            listOf(json.decodeFromString<BattleMacro>(trimmed))
        }
        require(decoded.isNotEmpty()) { "No macros found" }
        decoded
    }
}

@Singleton
class BattleMacroRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val macros: Flow<List<BattleMacro>> = context.battleMacrosDataStore.data.map { prefs ->
        val raw = prefs[KEY_MACROS_JSON]
        if (raw.isNullOrBlank()) {
            BattleMacroEngine.defaultMacros()
        } else {
            BattleMacroCodec.decodeImportedMacros(raw)
                .onFailure { Timber.w(it, "Failed to decode battle macros; falling back to defaults") }
                .getOrElse { BattleMacroEngine.defaultMacros() }
                .map { BattleMacroEngine.canonicalizeMacro(it) }
        }
    }

    suspend fun saveMacros(list: List<BattleMacro>) {
        val encoded = BattleMacroCodec.encodeForLocalStorage(list)
        context.battleMacrosDataStore.edit { it[KEY_MACROS_JSON] = encoded }
    }

    suspend fun toggleMacro(macroId: String, enabled: Boolean) {
        val current = macros.first()
        saveMacros(current.map { if (it.id == macroId) it.copy(enabled = enabled) else it })
    }

    suspend fun updateMacro(macro: BattleMacro) {
        val current = macros.first()
        val exists = current.any { it.id == macro.id }
        val updated = if (exists) {
            current.map { if (it.id == macro.id) macro else it }
        } else {
            current + macro
        }
        saveMacros(updated)
    }

    suspend fun deleteMacro(macroId: String) {
        val current = macros.first()
        saveMacros(current.filterNot { it.id == macroId })
    }

    suspend fun moveMacro(macroId: String, delta: Int) {
        val current = macros.first().toMutableList()
        val idx = current.indexOfFirst { it.id == macroId }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val item = current.removeAt(idx)
        current.add(target, item)
        saveMacros(current)
    }

    suspend fun importFromJson(raw: String): Result<Int> {
        val parsed = BattleMacroCodec.decodeImportedMacros(raw)
        if (parsed.isFailure) return Result.failure(parsed.exceptionOrNull()!!)
        val incoming = parsed.getOrThrow().map { it.copy(id = UUID.randomUUID().toString()) }
        val current = macros.first()
        saveMacros(current + incoming)
        return Result.success(incoming.size)
    }

    suspend fun resetDefaults() {
        saveMacros(BattleMacroEngine.defaultMacros())
    }

    companion object {
        private val KEY_MACROS_JSON = stringPreferencesKey("macros_json")
    }
}
