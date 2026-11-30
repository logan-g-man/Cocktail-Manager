package com.example.cocktailmanager.ui.canmake

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.CocktailMatch
import com.example.cocktailmanager.domain.model.CocktailMatchStatus
import com.example.cocktailmanager.domain.model.CocktailMatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CanMakeUiState(
    val readyToMake: List<CocktailMatch> = emptyList(),
    val almostThere: List<CocktailMatch> = emptyList(),
    val onHandIngredientCount: Int = 0,
    val totalIngredientCount: Int = 0,
    val totalCocktailCount: Int = 0,
    val isLoading: Boolean = true
)

class CanMakeViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    val uiState: StateFlow<CanMakeUiState> = combine(
        repository.observeAllCocktails(),
        repository.observeAllIngredients()
    ) { cocktails, ingredients ->
        val evaluated = CocktailMatcher.evaluateAll(cocktails)
        val onHandCount = ingredients.count { it.isOnHand }
        val ready = evaluated.filter { it.status == CocktailMatchStatus.CAN_MAKE }
        val almost = evaluated.filter {
            it.status == CocktailMatchStatus.ALMOST_THERE && it.onHandRequiredCount > 0
        }

        CanMakeUiState(
            readyToMake = ready,
            almostThere = almost,
            onHandIngredientCount = onHandCount,
            totalIngredientCount = ingredients.size,
            totalCocktailCount = cocktails.size,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CanMakeUiState()
    )

    fun toggleFavorite(cocktailId: Long, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(cocktailId, !currentlyFavorite)
        }
    }
}
