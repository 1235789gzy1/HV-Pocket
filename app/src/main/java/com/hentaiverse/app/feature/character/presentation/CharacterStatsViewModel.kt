package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.R
import com.hentaiverse.app.feature.battle.domain.BattleStateManager
import com.hentaiverse.app.feature.character.data.CharacterOverviewRepository
import com.hentaiverse.app.feature.character.data.CharacterOverviewUiState
import com.hentaiverse.app.feature.news.data.NewsMonitorState
import com.hentaiverse.app.feature.news.domain.EncounterEnterResult
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CharacterStatsViewModel @Inject constructor(
    private val newsMonitorManager: NewsMonitorManager,
    private val battleStateManager: BattleStateManager,
    private val repository: CharacterOverviewRepository,
) : ViewModel() {

    val newsState: StateFlow<NewsMonitorState> = newsMonitorManager.state
    val uiState: StateFlow<CharacterOverviewUiState> = repository.state

    private val _encounterFeedback = MutableStateFlow<Int?>(null)
    val encounterFeedback: StateFlow<Int?> = _encounterFeedback.asStateFlow()

    private val _isEnteringEncounter = MutableStateFlow(false)
    val isEnteringEncounter: StateFlow<Boolean> = _isEnteringEncounter.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureLoadedIfNeeded()
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            repository.refreshAll()
        }
    }

    fun fetchCurrencies() {
        viewModelScope.launch {
            repository.refreshCurrencies()
        }
    }

    fun adjustAttribute(key: String, delta: Int) = repository.adjustAttribute(key, delta)

    fun setAttributeTarget(key: String, targetValue: Int) = repository.setAttributeTarget(key, targetValue)

    fun resetAttributes() = repository.resetAttributes()

    fun applyAttributes() {
        viewModelScope.launch {
            repository.applyAttributes()
        }
    }

    fun switchPersona(personaId: String) {
        viewModelScope.launch {
            repository.switchPersona(personaId)
        }
    }

    fun dismissStatusMessage() = repository.dismissStatusMessage()

    fun checkNewsNow() {
        viewModelScope.launch {
            newsMonitorManager.checkNewsNow()
        }
    }

    fun markDawnHomeSeen(utcDate: String, sessionId: String, dismiss: Boolean = false) {
        newsMonitorManager.updateDawnHomeState(utcDate, sessionId, dismiss)
    }

    fun enterCachedEncounter() {
        if (_isEnteringEncounter.value) return
        viewModelScope.launch {
            _isEnteringEncounter.value = true
            try {
                when (newsMonitorManager.tryEnterCachedEncounter()) {
                    is EncounterEnterResult.EnteredBattle -> {
                        battleStateManager.markInBattle()
                    }
                    is EncounterEnterResult.MarkedInvalid -> {
                        _encounterFeedback.value = R.string.encounter_enter_failed
                    }
                }
            } finally {
                newsMonitorManager.clearCurrentEncounter()
                _isEnteringEncounter.value = false
            }
        }
    }

    fun dismissFeedback() {
        _encounterFeedback.value = null
    }
}
