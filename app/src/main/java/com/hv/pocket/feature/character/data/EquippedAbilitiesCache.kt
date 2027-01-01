package com.hv.pocket.feature.character.data

import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.network.HvHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 角色已装备技能槽位缓存（?s=Character&ss=ab）。
 *
 * 供装备页、换装助手在切套装或一键换装后，即时检测「当前穿戴护甲/武器流派 ↔ 已装备技能」是否一致；
 * 当用户在技能页（CharacterAbilitiesViewModel）修改技能槽位后会自动刷新缓存。
 */
@Singleton
class EquippedAbilitiesCache @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
) {
    private data class Snapshot(
        val slots: List<AbilitySlotEntry>,
        val fetchedAtMs: Long,
    )

    private val byWorld = ConcurrentHashMap<Boolean, Snapshot>()

    fun invalidateAll() {
        byWorld.clear()
    }

    suspend fun updateFromPage(page: CharacterAbilitiesPage) {
        if (!page.isLoggedIn || page.slots.isEmpty()) return
        val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        updateFromPageInWorld(page, isIsekai)
    }

    fun updateFromPageInWorld(page: CharacterAbilitiesPage, isIsekai: Boolean) {
        if (!page.isLoggedIn || page.slots.isEmpty()) return
        byWorld[isIsekai] = Snapshot(
            slots = page.slots,
            fetchedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun getOrFetch(force: Boolean = false): List<AbilitySlotEntry>? {
        val isIsekai = runCatching { preferencesRepository.prefs.first().isekaiMode }.getOrDefault(false)
        val now = System.currentTimeMillis()
        val existing = byWorld[isIsekai]
        if (!force && existing != null && (now - existing.fetchedAtMs) < CACHE_TTL_MS) {
            return existing.slots
        }
        val res = runCatching { httpClient.get(ABILITIES_URL) }.getOrNull()
        if (res == null || !res.isSuccess) return existing?.slots
        val parsed = withContext(Dispatchers.Default) {
            parser.parseAbilities(res.body, ABILITIES_URL)
        }
        if (parsed.isLoggedIn && parsed.slots.isNotEmpty()) {
            byWorld[isIsekai] = Snapshot(slots = parsed.slots, fetchedAtMs = now)
            return parsed.slots
        }
        return existing?.slots
    }

    companion object {
        private const val ABILITIES_URL = "https://hentaiverse.org/?s=Character&ss=ab"
        private const val CACHE_TTL_MS = 60_000L
    }
}
