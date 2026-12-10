package com.example.cocktailmanager.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.CocktailMatch
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CocktailDetailUiState(
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val match: CocktailMatch? = null,
    val usedIngredientIds: Set<Long> = emptySet(),
    val highlightMissingIngredients: Boolean = false,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME
}

class CocktailDetailViewModel(
    private val cocktailId: Long,
    private val repository: CocktailRepository
) : ViewModel() {

    private val usedIngredientIds = MutableStateFlow<Set<Long>>(emptySet())
    private val highlightMissingIngredients = MutableStateFlow(false)

    val uiState: StateFlow<CocktailDetailUiState> = combine(
        repository.observeCocktail(cocktailId),
        repository.observeBarShelves(),
        usedIngredientIds,
        highlightMissingIngredients
    ) { cocktail, shelves, usedIds, highlightMissing ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val match = cocktail?.let { CocktailMatcher.evaluate(it) }
        val validIds = cocktail?.ingredients?.map { it.ingredient.id }?.toSet().orEmpty()
        val hasMissing = (match?.missingCount ?: 0) > 0
        CocktailDetailUiState(
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            match = match,
            usedIngredientIds = usedIds.intersect(validIds),
            highlightMissingIngredients = highlightMissing && hasMissing,
            isLoading = false
        )
    }.stateIn(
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

    fun toggleIngredientUsed(ingredientId: Long) {
        usedIngredientIds.update { current ->
            if (ingredientId in current) current - ingredientId else current + ingredientId
        }
    }

    fun toggleHighlightMissingIngredients() {
        val hasMissing = (uiState.value.match?.missingCount ?: 0) > 0
        if (!hasMissing) {
            highlightMissingIngredients.value = false
            return
        }
        highlightMissingIngredients.update { !it }
    }

    fun deleteCocktail(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCocktail(cocktailId)
            onDeleted()
        }
    }
}
