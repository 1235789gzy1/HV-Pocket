package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterSettingsPage
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CharacterSettingsUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val page: CharacterSettingsPage = CharacterSettingsPage(),
    val selectedChallenge: String = "",
    val selectedTitle: String = "",
    val useCustomFont: Boolean = false,
    val eqsAbility: Boolean = false,
    val eqsItem: Boolean = false,
    val eqsSkillbar: Boolean = false,
    val selectedVitalStyle: String = "",
    val selectedTrophyUpgrade: String = "",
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
        _uiState.update {
            it.copy(
                isLoading = false,
                isSaving = false,
                page = parsed,
                selectedChallenge = parsed.challengeLevels.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["difflevel"].orEmpty(),
                selectedTitle = parsed.displayTitles.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["title_override"].orEmpty(),
                useCustomFont = parsed.useCustomFont,
                eqsAbility = parsed.eqsAbility,
                eqsItem = parsed.eqsItem,
                eqsSkillbar = parsed.eqsSkillbar,
                selectedVitalStyle = parsed.vitalStyleOptions.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["vitalstyle"].orEmpty(),
                selectedTrophyUpgrade = parsed.trophyUpgradeOptions.firstOrNull { o -> o.selected }?.value
                    ?: parsed.rawFormDefaults["trophyupgrade"].orEmpty(),
                savedSuccess = saved,
            )
        }
    }

    fun selectChallenge(value: String) = _uiState.update { it.copy(selectedChallenge = value, savedSuccess = false) }
    fun selectTitle(value: String) = _uiState.update { it.copy(selectedTitle = value, savedSuccess = false) }
    fun setUseCustomFont(checked: Boolean) = _uiState.update { it.copy(useCustomFont = checked, savedSuccess = false) }
    fun setEqsAbility(checked: Boolean) = _uiState.update { it.copy(eqsAbility = checked, savedSuccess = false) }
    fun setEqsItem(checked: Boolean) = _uiState.update { it.copy(eqsItem = checked, savedSuccess = false) }
    fun setEqsSkillbar(checked: Boolean) = _uiState.update { it.copy(eqsSkillbar = checked, savedSuccess = false) }
    fun selectVitalStyle(value: String) = _uiState.update { it.copy(selectedVitalStyle = value, savedSuccess = false) }
    fun selectTrophyUpgrade(value: String) = _uiState.update { it.copy(selectedTrophyUpgrade = value, savedSuccess = false) }

    fun saveSettings() {
        val st = _uiState.value
        if (st.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, savedSuccess = false) }
            val formParams = st.page.rawFormDefaults.toMutableMap()
            if (st.selectedChallenge.isNotBlank()) formParams["difflevel"] = st.selectedChallenge
            if (st.selectedTitle.isNotBlank()) formParams["title_override"] = st.selectedTitle
            if (st.selectedVitalStyle.isNotBlank()) formParams["vitalstyle"] = st.selectedVitalStyle
            if (st.selectedTrophyUpgrade.isNotBlank()) formParams["trophyupgrade"] = st.selectedTrophyUpgrade

            setCheckboxParam(formParams, "fontlocal", st.useCustomFont)
            setCheckboxParam(formParams, "eqs_ability", st.eqsAbility)
            setCheckboxParam(formParams, "eqs_item", st.eqsItem)
            setCheckboxParam(formParams, "eqs_skillbar", st.eqsSkillbar)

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
