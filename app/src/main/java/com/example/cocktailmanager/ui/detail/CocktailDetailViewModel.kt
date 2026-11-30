package com.example.cocktailmanager.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.CocktailMatch
import com.example.cocktailmanager.domain.model.CocktailMatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CocktailDetailUiState(
    val match: CocktailMatch? = null,
    val isLoading: Boolean = true
)

class CocktailDetailViewModel(
    private val cocktailId: Long,
    private val repository: CocktailRepository
) : ViewModel() {

    val uiState: StateFlow<CocktailDetailUiState> = repository
        .observeCocktail(cocktailId)
        .map { cocktail ->
            CocktailDetailUiState(
                match = cocktail?.let { CocktailMatcher.evaluate(it) },
                isLoading = false
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CocktailDetailUiState()
        )

    fun toggleFavorite() {
        val current = uiState.value.match?.cocktail ?: return
        viewModelScope.launch {
            repository.toggleFavorite(current.id, !current.isFavorite)
        }
    }

    fun toggleIngredientOnHand(ingredientId: Long, currentlyOnHand: Boolean) {
        viewModelScope.launch {
            repository.setIngredientOnHand(ingredientId, !currentlyOnHand)
        }
    }

    fun deleteCocktail(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCocktail(cocktailId)
            onDeleted()
        }
    }
}
