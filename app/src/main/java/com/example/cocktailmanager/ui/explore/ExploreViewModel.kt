package com.example.cocktailmanager.ui.explore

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
import kotlinx.coroutines.launch

sealed interface ExploreFilter {
    data object All : ExploreFilter
    data object Favorites : ExploreFilter
    data object ReadyToMake : ExploreFilter
    data class Spirit(val name: String) : ExploreFilter
}

data class ExploreUiState(
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val searchQuery: String = "",
    val selectedFilter: ExploreFilter = ExploreFilter.All,
    val availableSpirits: List<String> = emptyList(),
    val matches: List<CocktailMatch> = emptyList(),
    val totalRecipeCount: Int = 0,
    val onHandIngredientCount: Int = 0,
    val readyToMakeCount: Int = 0,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME
}

class ExploreViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow<ExploreFilter>(ExploreFilter.All)

    val uiState: StateFlow<ExploreUiState> = combine(
        repository.observeAllCocktails(),
        repository.observeAllIngredients(),
        repository.observeBarShelves(),
        searchQuery,
        selectedFilter
    ) { cocktails, ingredients, shelves, query, filter ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val allMatches = cocktails.map { CocktailMatcher.evaluate(it) }
        val onHandCount = ingredients.count { it.isOnHand }
        val readyCount = allMatches.count { it.canMake }
        val spirits = cocktails
            .map { it.baseSpirit.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()

        val trimmedQuery = query.trim().lowercase()
        val filtered = allMatches.filter { match ->
            val cocktail = match.cocktail
            val passesFilter = when (filter) {
                ExploreFilter.All -> true
                ExploreFilter.Favorites -> cocktail.isFavorite
                ExploreFilter.ReadyToMake -> match.canMake
                is ExploreFilter.Spirit -> cocktail.baseSpirit.equals(filter.name, ignoreCase = true)
            }
            if (!passesFilter) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true

            cocktail.name.lowercase().contains(trimmedQuery) ||
                cocktail.description.lowercase().contains(trimmedQuery) ||
                cocktail.baseSpirit.lowercase().contains(trimmedQuery) ||
                cocktail.category.displayName.lowercase().contains(trimmedQuery) ||
                cocktail.ingredients.any { it.ingredient.name.lowercase().contains(trimmedQuery) }
        }

        ExploreUiState(
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            searchQuery = query,
            selectedFilter = filter,
            availableSpirits = spirits,
            matches = filtered,
            totalRecipeCount = cocktails.size,
            onHandIngredientCount = onHandCount,
            readyToMakeCount = readyCount,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelected(filter: ExploreFilter) {
        selectedFilter.value = filter
    }

    fun toggleFavorite(cocktailId: Long, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(cocktailId, !currentlyFavorite)
        }
    }
}
