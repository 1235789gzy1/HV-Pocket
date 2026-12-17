package com.hentaiverse.app.feature.character.presentation

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.AbilityCategoryTab
import com.hentaiverse.app.feature.character.data.CharacterAbilitiesPage
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class CharacterAbilitiesUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val currentUrl: String = CharacterAbilitiesViewModel.ABILITIES_URL,
    val page: CharacterAbilitiesPage = CharacterAbilitiesPage(),
    val spriteSheets: Map<String, ImageBitmap> = emptyMap(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class CharacterAbilitiesViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val spriteRepository: com.hentaiverse.app.feature.character.data.AbilitySpriteRepository,
) : ViewModel() {

    private val spriteCache = ConcurrentHashMap<String, ImageBitmap>()
    private val _uiState = MutableStateFlow(CharacterAbilitiesUiState(isLoading = true))
    val uiState: StateFlow<CharacterAbilitiesUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh(url: String = _uiState.value.currentUrl) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, currentUrl = url, errorMessage = null) }
            val res = httpClient.get(url)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseAbilities(res.body, url) }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        page = parsed,
                        spriteSheets = spriteCache.toMap(),
                        statusMessage = parsed.serverMessage ?: it.statusMessage,
                    )
                }
                loadMissingSpriteSheets(parsed)
            }
        }
    }

    fun selectCategory(tab: AbilityCategoryTab) {
        if (tab.url == _uiState.value.currentUrl && !_uiState.value.isLoading) return
        refresh(tab.url)
    }

    /** 升级技能（#form_unlockability -> unlock_ability） */
    fun upgradeAbility(abilityId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank()) return
        val prevPage = _uiState.value.page
        val prevAb = prevPage.abilities.firstOrNull { it.id == abilityId }
        val prevLevel = prevPage.playerLevel
        val reqLevel = prevAb?.nextLevelReq
        if (prevLevel != null && reqLevel != null && reqLevel > 0 && prevLevel < reqLevel) {
            _uiState.update {
                it.copy(statusMessage = "等级不足：需要 Lv.$reqLevel（当前 Lv.$prevLevel）")
            }
            return
        }
        submitPost(
            params = mapOf("unlock_ability" to abilityId),
            fallbackMessage = { parsed ->
                val nextAb = parsed.abilities.firstOrNull { it.id == abilityId }
                val tierUnchanged = prevAb != null && nextAb != null && nextAb.currentTier <= prevAb.currentTier
                if (tierUnchanged) {
                    val lvHint = reqLevel?.takeIf { it > 0 }?.let { "（需 Lv.$it）" }.orEmpty()
                    "技能升级未生效：请检查角色等级$lvHint 或技能点是否满足要求"
                } else {
                    null
                }
            },
        )
    }

    /** 重置单个技能（#form_resetability -> reset_ability） */
    fun resetAbility(abilityId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank()) return
        submitPost(mapOf("reset_ability" to abilityId))
    }

    /** 重置全部技能与精通点（#form_resetall -> reset_all=1） */
    fun resetAllAbilities() {
        if (_uiState.value.isSubmitting) return
        submitPost(mapOf("reset_all" to "1"))
    }

    /** 消耗精通点解锁技能槽位（#form_unlockslot -> unlock_slot） */
    fun unlockSlot(slotId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank()) return
        submitPost(mapOf("unlock_slot" to slotId))
    }

    /** 装备技能到指定同色槽位（#form_equipslot -> equip_slot + equip_ability） */
    fun equipAbility(abilityId: String, slotId: String) {
        if (_uiState.value.isSubmitting || abilityId.isBlank() || slotId.isBlank()) return
        submitPost(
            mapOf(
                "equip_slot" to slotId,
                "equip_ability" to abilityId,
            ),
        )
    }

    /** 从指定槽位卸下技能（#form_equipslot -> equip_slot + equip_ability=0） */
    fun unequipSlot(slotId: String) {
        if (_uiState.value.isSubmitting || slotId.isBlank()) return
        submitPost(
            mapOf(
                "equip_slot" to slotId,
                "equip_ability" to "0",
            ),
        )
    }

    private fun submitPost(
        params: Map<String, String>,
        fallbackMessage: ((CharacterAbilitiesPage) -> String?)? = null,
    ) {
        val url = _uiState.value.currentUrl
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(url, params)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseAbilities(res.body, url) }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        spriteSheets = spriteCache.toMap(),
                        statusMessage = parsed.serverMessage ?: fallbackMessage?.invoke(parsed),
                    )
                }
                loadMissingSpriteSheets(parsed)
            }
        }
    }

    /** 并行拉取并缓存本页所需的 HV 技能雪碧图（复用代理与会话 Cookie）。 */
    private fun loadMissingSpriteSheets(page: CharacterAbilitiesPage) {
        val urls = buildSet {
            page.slots.forEach { if (it.iconSheetUrl.isNotBlank()) add(it.iconSheetUrl) }
            page.abilities.forEach { if (it.iconSheetUrl.isNotBlank()) add(it.iconSheetUrl) }
        }
        spriteCache.putAll(spriteRepository.cached(urls))
        _uiState.update { it.copy(spriteSheets = spriteCache.toMap()) }
        val missing = urls.filter { !spriteCache.containsKey(it) }
        if (missing.isEmpty()) return

        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                missing.map { url ->
                    async {
                        val bmp = spriteRepository.load(url) ?: return@async null
                        url to bmp
                    }
                }.awaitAll().filterNotNull()
            }
            if (loaded.isNotEmpty()) {
                loaded.forEach { (url, bmp) -> spriteCache[url] = bmp }
                _uiState.update { it.copy(spriteSheets = spriteCache.toMap()) }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        const val ABILITIES_URL = "https://hentaiverse.org/?s=Character&ss=ab"
    }
}
