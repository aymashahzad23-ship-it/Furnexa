package com.example.furnexa.ui.recommendation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.furnexa.data.Furniture
import com.example.furnexa.data.RecommendationRepository
import com.example.furnexa.data.RoomConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RecommendationUiState {
    object Loading : RecommendationUiState
    data class Success(
        val roomConfig: RoomConfig,
        val recommendedItems: List<Furniture>,
        val selectedItemIds: Set<Int> = emptySet(),
        val totalCost: Int = 0,
        val remainingBudget: Int,
        val isOverBudget: Boolean = false,
        val styleMatchMessage: String = "",
        val mpiProcessesUsed: Int = 0
    ) : RecommendationUiState
    data class Error(val message: String) : RecommendationUiState
}

class RecommendationViewModel(
    private val repository: RecommendationRepository = RecommendationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<RecommendationUiState>(RecommendationUiState.Loading)
    val uiState: StateFlow<RecommendationUiState> = _uiState.asStateFlow()

    fun loadRecommendations(config: RoomConfig) {
        viewModelScope.launch {
            _uiState.value = RecommendationUiState.Loading
            val budget = config.budgetPkr.toIntOrNull() ?: 150000

            repository.fetchRecommendations(
                roomType = config.roomType,
                style = config.interiorStyle,
                budget = budget,
                mpiProcesses = 2
            ).fold(
                onSuccess = { response ->
                    _uiState.value = RecommendationUiState.Success(
                        roomConfig = config,
                        recommendedItems = response.recommendations,
                        selectedItemIds = emptySet(),
                        totalCost = 0,
                        remainingBudget = budget,
                        isOverBudget = false,
                        styleMatchMessage = response.message,
                        mpiProcessesUsed = response.mpiProcessesUsed
                    )
                },
                onFailure = { err ->
                    _uiState.value = RecommendationUiState.Error(err.localizedMessage ?: "Failed to load recommendations.")
                }
            )
        }
    }

    fun toggleItemSelection(item: Furniture) {
        val state = _uiState.value
        if (state is RecommendationUiState.Success) {
            val newSelection = if (state.selectedItemIds.contains(item.id)) {
                state.selectedItemIds - item.id
            } else {
                state.selectedItemIds + item.id
            }

            val totalCost = state.recommendedItems
                .filter { newSelection.contains(it.id) }
                .sumOf { it.pricePkr }

            val budget = state.roomConfig.budgetPkr.toIntOrNull() ?: 0
            val remaining = budget - totalCost
            val isOver = totalCost > budget

            _uiState.value = state.copy(
                selectedItemIds = newSelection,
                totalCost = totalCost,
                remainingBudget = remaining,
                isOverBudget = isOver
            )
        }
    }
}
