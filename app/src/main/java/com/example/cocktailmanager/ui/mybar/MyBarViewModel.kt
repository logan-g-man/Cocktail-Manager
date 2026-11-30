package com.example.cocktailmanager.ui.mybar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IngredientCategoryGroup(
    val category: IngredientCategory,
    val ingredients: List<Ingredient>,
    val onHandCount: Int
)

data class MyBarUiState(
    val searchQuery: String = "",
    val groups: List<IngredientCategoryGroup> = emptyList(),
    val onHandCount: Int = 0,
    val totalCount: Int = 0,
    val makeableCocktailsCount: Int = 0,
    val isLoading: Boolean = true
)

class MyBarViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<MyBarUiState> = combine(
        repository.observeAllIngredients(),
        repository.observeAllCocktails(),
        searchQuery
    ) { ingredients, cocktails, query ->
        val trimmed = query.trim().lowercase()
        val filtered = if (trimmed.isEmpty()) {
            ingredients
        } else {
            ingredients.filter {
                it.name.lowercase().contains(trimmed) ||
                    it.category.displayName.lowercase().contains(trimmed)
            }
        }

        val groups = IngredientCategory.entries.mapNotNull { category ->
            val items = filtered.filter { it.category == category }
            if (items.isEmpty()) {
                null
            } else {
                IngredientCategoryGroup(
                    category = category,
                    ingredients = items,
                    onHandCount = items.count { it.isOnHand }
                )
            }
        }

        val makeableCount = cocktails.count { CocktailMatcher.evaluate(it).canMake }

        MyBarUiState(
            searchQuery = query,
            groups = groups,
            onHandCount = ingredients.count { it.isOnHand },
            totalCount = ingredients.size,
            makeableCocktailsCount = makeableCount,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MyBarUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun toggleIngredient(ingredientId: Long, currentlyOnHand: Boolean) {
        viewModelScope.launch {
            repository.setIngredientOnHand(ingredientId, !currentlyOnHand)
        }
    }

    fun clearAllOnHand() {
        viewModelScope.launch {
            repository.clearAllOnHandIngredients()
        }
    }

    fun addCustomIngredient(name: String, category: IngredientCategory) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addIngredient(
                name = trimmed,
                category = category,
                isOnHand = true
            )
        }
    }
}
