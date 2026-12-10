package com.hentaiverse.app.feature.character.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hentaiverse.app.core.network.HvHttpClient
import com.hentaiverse.app.feature.character.data.CharacterSubPagesParser
import com.hentaiverse.app.feature.character.data.CharacterTrainingPage
import com.hentaiverse.app.feature.character.data.TrainingPlanRepository
import com.hentaiverse.app.feature.character.data.TrainingPlanState
import com.hentaiverse.app.feature.character.domain.TrainingPlanManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class CharacterTrainingUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val page: CharacterTrainingPage = CharacterTrainingPage(),
    val planState: TrainingPlanState = TrainingPlanState(),
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class CharacterTrainingViewModel @Inject constructor(
    private val httpClient: HvHttpClient,
    private val parser: CharacterSubPagesParser,
    private val planRepository: TrainingPlanRepository,
    private val planManager: TrainingPlanManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterTrainingUiState(isLoading = true))
    val uiState: StateFlow<CharacterTrainingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            planRepository.state.collect { plan ->
                _uiState.update { it.copy(planState = plan) }
            }
        }
        refresh()
    }

    fun refresh(notifyOnComplete: Boolean = false) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val res = httpClient.get(TRAINING_URL)
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseTraining(res.body) }
                val synced = planManager.syncAndAdvancePlan(parsed, notifyOnComplete = notifyOnComplete)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        page = synced,
                        statusMessage = synced.serverMessage ?: it.statusMessage,
                    )
                }
            }
        }
    }

    fun startTraining(trainId: String) {
        if (_uiState.value.isSubmitting || trainId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            val res = httpClient.postForm(
                TRAINING_URL,
                mapOf("start_train" to trainId, "cancel_train" to "0"),
            )
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseTraining(res.body) }
                val synced = planManager.syncAndAdvancePlan(parsed, notifyOnComplete = false)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = synced,
                        statusMessage = synced.serverMessage,
                    )
                }
            }
        }
    }

    fun cancelTraining(cancelId: String) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            // 手动取消当前训练时暂停自动计划，避免立刻又自动重启
            planRepository.setAutoRunEnabled(false)
            planRepository.setLastWatchedActiveName(null)
            planManager.cancelScheduledCheck()
            val res = httpClient.postForm(
                TRAINING_URL,
                mapOf("start_train" to "0", "cancel_train" to cancelId.ifBlank { "1" }),
            )
            if (!res.isSuccess) {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.errorMessage ?: "HTTP ${res.statusCode}")
                }
            } else {
                val parsed = withContext(Dispatchers.Default) { parser.parseTraining(res.body) }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        page = parsed,
                        statusMessage = parsed.serverMessage,
                    )
                }
            }
        }
    }

    fun addOrUpdatePlan(trainingName: String, targetLevel: Int) {
        viewModelScope.launch {
            planRepository.addOrUpdatePlan(trainingName, targetLevel)
            // 若当前没有在训练，立刻尝试按计划启动第一项
            val curPage = _uiState.value.page
            if (curPage.isLoggedIn && curPage.activeTraining == null && curPage.items.isNotEmpty()) {
                val synced = planManager.syncAndAdvancePlan(curPage, notifyOnComplete = false)
                _uiState.update { it.copy(page = synced, statusMessage = synced.serverMessage ?: it.statusMessage) }
            }
        }
    }

    fun removePlan(id: String) {
        viewModelScope.launch { planRepository.removePlan(id) }
    }

    fun clearPlans() {
        viewModelScope.launch { planRepository.clearPlans() }
    }

    fun setAutoRunEnabled(enabled: Boolean) {
        viewModelScope.launch {
            planRepository.setAutoRunEnabled(enabled)
            if (enabled) {
                val curPage = _uiState.value.page
                if (curPage.isLoggedIn && curPage.activeTraining == null && curPage.items.isNotEmpty()) {
                    val synced = planManager.syncAndAdvancePlan(curPage, notifyOnComplete = false)
                    _uiState.update { it.copy(page = synced) }
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        const val TRAINING_URL = "https://hentaiverse.org/?s=Character&ss=tr"
    }
}
