package com.hentaiverse.app.feature.character.presentation

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.hv.i18n.SettingsDictZh
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterSettingsPage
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

data class CharacterSettingsUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val page: CharacterSettingsPage = CharacterSettingsPage(),
    val selectedChallenge: String = "",
    val selectedTitle: String = "",
    val eqsAbility: Boolean = false,
    val eqsItem: Boolean = false,
    val eqsSkillbar: Boolean = false,
    val selectedVitalStyle: String = "",
    val selectedTrophyUpgrade: String = "",
    val quickbarSelections: Map<String, String> = emptyMap(),
    val autocastSelections: Map<String, String> = emptyMap(),
    val autoSellSelections: Map<String, String> = emptyMap(),
    val autoSalvageSelections: Map<String, String> = emptyMap(),
    val spellIcons: Map<String, ImageBitmap> = emptyMap(),
    val errorMessage: String? = null,
    val savedSuccess: Boolean = false,
)

@HiltViewModel
class CharacterSettingsViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterSettingsUiState(isLoading = true))
    val uiState: StateFlow<CharacterSettingsUiState> = _uiState.asStateFlow()

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, savedSuccess = false) }
            val res = httpClient.get(SETTINGS_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                applyParsedPage(parser.parseSettings(res.body), saved = false)
            }
        }
    }

    private fun applyParsedPage(parsed: CharacterSettingsPage, saved: Boolean) {
        val quickbarMap = parsed.quickbarSlots.associate { it.fieldName to it.selectedValue }
        val autocastMap = parsed.autocastSlots.associate { it.fieldName to it.selectedValue }
        val sellMap = parsed.autoSalvageRows.associate { it.sellFieldName to it.selectedSellValue }
        val salvageMap = parsed.autoSalvageRows.associate { it.salvageFieldName to it.selectedSalvageValue }

        _uiState.update {
            it.copy(
                isLoading = false,
                isSaving = false,
                page = parsed,
                selectedChallenge = parsed.challengeLevels.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["difflevel"].orEmpty(),
                selectedTitle = parsed.displayTitles.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["title_override"].orEmpty(),
                eqsAbility = parsed.eqsAbility,
                eqsItem = parsed.eqsItem,
                eqsSkillbar = parsed.eqsSkillbar,
                selectedVitalStyle = parsed.vitalStyleOptions.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["vitalstyle"].orEmpty(),
                selectedTrophyUpgrade = parsed.trophyUpgradeOptions.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["trophyupgrade"].orEmpty(),
                quickbarSelections = quickbarMap,
                autocastSelections = autocastMap,
                autoSellSelections = sellMap,
                autoSalvageSelections = salvageMap,
                spellIcons = iconCache.toMap(),
                savedSuccess = saved,
            )
        }
        loadSpellIcons(parsed)
    }

    private fun loadSpellIcons(page: CharacterSettingsPage) {
        val urlBySpellId = linkedMapOf<String, String>()
        (page.quickbarSlots + page.autocastSlots).forEach { slot ->
            slot.options.forEach { opt ->
                if (opt.value != "0" && !urlBySpellId.containsKey(opt.value)) {
                    SettingsDictZh.spellIconUrl(opt.value, opt.label)?.let { url ->
                        urlBySpellId[opt.value] = url
                    }
                }
            }
        }
        val missing = urlBySpellId.entries.filter { !iconCache.containsKey(it.key) }
        if (missing.isEmpty()) return

        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                missing.map { (spellId, url) ->
                    async {
                        val bytes = httpClient.getBytes(url) ?: return@async null
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            ?: return@async null
                        spellId to bmp
                    }
                }.awaitAll().filterNotNull()
            }
            if (loaded.isNotEmpty()) {
                loaded.forEach { (id, bmp) -> iconCache[id] = bmp }
                _uiState.update { it.copy(spellIcons = iconCache.toMap()) }
            }
        }
    }

    fun selectChallenge(value: String) = _uiState.update { it.copy(selectedChallenge = value, savedSuccess = false) }
    fun selectTitle(value: String) = _uiState.update { it.copy(selectedTitle = value, savedSuccess = false) }
    fun setEqsAbility(checked: Boolean) = _uiState.update { it.copy(eqsAbility = checked, savedSuccess = false) }
    fun setEqsItem(checked: Boolean) = _uiState.update { it.copy(eqsItem = checked, savedSuccess = false) }
    fun setEqsSkillbar(checked: Boolean) = _uiState.update { it.copy(eqsSkillbar = checked, savedSuccess = false) }
    fun selectVitalStyle(value: String) = _uiState.update { it.copy(selectedVitalStyle = value, savedSuccess = false) }
    fun selectTrophyUpgrade(value: String) = _uiState.update { it.copy(selectedTrophyUpgrade = value, savedSuccess = false) }

    fun selectQuickbarSpell(fieldName: String, spellId: String) {
        _uiState.update {
            it.copy(
                quickbarSelections = it.quickbarSelections + (fieldName to spellId),
                savedSuccess = false,
            )
        }
    }

    fun selectAutocastSpell(fieldName: String, spellId: String) {
        _uiState.update {
            it.copy(
                autocastSelections = it.autocastSelections + (fieldName to spellId),
                savedSuccess = false,
            )
        }
    }

    fun selectAutoSell(fieldName: String, value: String) {
        _uiState.update {
            it.copy(
                autoSellSelections = it.autoSellSelections + (fieldName to value),
                savedSuccess = false,
            )
        }
    }

    fun selectAutoSalvage(fieldName: String, value: String) {
        _uiState.update {
            it.copy(
                autoSalvageSelections = it.autoSalvageSelections + (fieldName to value),
                savedSuccess = false,
            )
        }
    }

    fun batchSetAutoSell(value: String) {
        _uiState.update { st ->
            val updated = st.page.autoSalvageRows.associate { it.sellFieldName to value }
            st.copy(autoSellSelections = st.autoSellSelections + updated, savedSuccess = false)
        }
    }

    fun batchSetAutoSalvage(value: String) {
        _uiState.update { st ->
            val updated = st.page.autoSalvageRows.associate { it.salvageFieldName to value }
            st.copy(autoSalvageSelections = st.autoSalvageSelections + updated, savedSuccess = false)
        }
    }

    fun saveSettings() {
        val st = _uiState.value
        if (st.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, savedSuccess = false) }
            // Preserve all raw defaults (including web font fields hidden from the mobile UI)
            val formParams = st.page.rawFormDefaults.toMutableMap()
            if (st.selectedChallenge.isNotBlank()) formParams["difflevel"] = st.selectedChallenge
            if (st.selectedTitle.isNotBlank()) formParams["title_override"] = st.selectedTitle
            if (st.page.vitalStyleOptions.isNotEmpty()) formParams["vitalstyle"] = st.selectedVitalStyle
            if (st.selectedTrophyUpgrade.isNotBlank()) formParams["trophyupgrade"] = st.selectedTrophyUpgrade

            setCheckboxParam(formParams, "eqs_ability", st.eqsAbility)
            setCheckboxParam(formParams, "eqs_item", st.eqsItem)
            setCheckboxParam(formParams, "eqs_skillbar", st.eqsSkillbar)

            st.quickbarSelections.forEach { (k, v) -> formParams[k] = v }
            st.autocastSelections.forEach { (k, v) -> formParams[k] = v }
            st.autoSellSelections.forEach { (k, v) -> formParams[k] = v }
            st.autoSalvageSelections.forEach { (k, v) -> formParams[k] = v }
            formParams["submit"] = "Apply Changes"

            val res = httpClient.postForm(SETTINGS_URL, formParams)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                applyParsedPage(parser.parseSettings(res.body), saved = true)
            }
        }
    }

    private fun setCheckboxParam(map: MutableMap<String, String>, key: String, checked: Boolean) {
        if (checked) {
            map[key] = map[key]?.takeIf { it.isNotBlank() } ?: "on"
        } else {
            map.remove(key)
        }
    }

    companion object {
        const val SETTINGS_URL = "https://hentaiverse.org/?s=Character&ss=se"
    }
}
