package com.example.cocktailmanager.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailMatch
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.CocktailSearchEvaluation
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.StyleOption
import com.example.cocktailmanager.domain.model.buildAvailableStyles
import com.example.cocktailmanager.ui.settings.ExplorePreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreScope(val label: String) {
    ALL("All"),
    CAN_MAKE("Can Make"),
    FAVORITES("Favorites")
}

data class ExploreFilters(
    val spirits: Set<String> = emptySet(),
    val styles: Set<String> = emptySet(),
    val ingredientIds: Set<Long> = emptySet()
) {
    val activeCount: Int
        get() = spirits.size + styles.size + ingredientIds.size

    val isActive: Boolean
        get() = activeCount > 0
}

private data class ExploreFilterState(
    val scope: ExploreScope = ExploreScope.ALL,
    val filters: ExploreFilters = ExploreFilters()
)

private data class ExploreUiControls(
    val query: String,
    val filterState: ExploreFilterState,
    val selectedIds: Set<Long>,
    val defaultScope: ExploreScope
)

data class ExploreUiState(
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val searchQuery: String = "",
    val selectedScope: ExploreScope = ExploreScope.ALL,
    val defaultScope: ExploreScope = ExploreScope.ALL,
    val filters: ExploreFilters = ExploreFilters(),
    val availableSpirits: List<String> = emptyList(),
    val availableStyles: List<StyleOption> = buildAvailableStyles(emptyList()),
    val availableIngredients: List<Ingredient> = emptyList(),
    val matches: List<CocktailMatch> = emptyList(),
    val matchedIngredientsByCocktailId: Map<Long, List<String>> = emptyMap(),
    val selectedCocktailIds: Set<Long> = emptySet(),
    val selectedCocktails: List<Cocktail> = emptyList(),
    val totalRecipeCount: Int = 0,
    val onHandIngredientCount: Int = 0,
    val readyToMakeCount: Int = 0,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME

    val hasActiveFilters: Boolean
        get() = filters.isActive

    val activeFilterCount: Int
        get() = filters.activeCount

    val isSelectionMode: Boolean
        get() = selectedCocktailIds.isNotEmpty()

    val allVisibleSelected: Boolean
        get() = matches.isNotEmpty() && matches.all { it.cocktail.id in selectedCocktailIds }

    val allSelectedAreFavorites: Boolean
        get() = selectedCocktails.isNotEmpty() && selectedCocktails.all { it.isFavorite }
}

class ExploreViewModel(
    private val repository: CocktailRepository,
    private val preferences: ExplorePreferencesStore? = null
) : ViewModel() {

    private val initialDefaultScope = preferences?.loadDefaultScope() ?: ExploreScope.ALL
    private val searchQuery = MutableStateFlow("")
    private val filterState = MutableStateFlow(ExploreFilterState(scope = initialDefaultScope))
    private val defaultScope = MutableStateFlow(initialDefaultScope)
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<ExploreUiState> = combine(
        repository.observeAllCocktails(),
        repository.observeAllIngredients(),
        repository.observeBarShelves(),
        repository.observeCustomStyles(),
        combine(searchQuery, filterState, selectedIds, defaultScope) { q, f, s, d ->
            ExploreUiControls(q, f, s, d)
        }
    ) { cocktails, ingredients, shelves, customStyles, uiControls ->
        val (query, currentFilterState, rawSelectedIds, currentDefaultScope) = uiControls
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val allMatches = cocktails.map { CocktailMatcher.evaluate(it) }
        val onHandCount = ingredients.count { it.isOnHand }
        val readyCount = allMatches.count { it.canMake }
        val spirits = cocktails
            .map { it.baseSpirit.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }

        val builtAvailableStyles = buildAvailableStyles(customStyles)
        val extraCocktailStyleNames = cocktails
            .asSequence()
            .flatMap { it.styles.asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filter { name -> builtAvailableStyles.none { it.name.equals(name, ignoreCase = true) } }
            .sortedBy { it.lowercase() }
            .map { StyleOption(name = it, builtInCategory = null, customColor = null) }
            .toList()
        val allAvailableStyles = builtAvailableStyles + extraCocktailStyleNames

        val allIngredientIds = ingredients.map { it.id }.toSet()
        val effectiveFilters = ExploreFilters(
            spirits = currentFilterState.filters.spirits.mapNotNull { selected ->
                spirits.find { it.equals(selected, ignoreCase = true) }
            }.toSet(),
            styles = currentFilterState.filters.styles.mapNotNull { selected ->
                allAvailableStyles.find { it.name.equals(selected, ignoreCase = true) }?.name
            }.toSet(),
            ingredientIds = currentFilterState.filters.ingredientIds.intersect(allIngredientIds)
        )

        val usedIngredientIds = cocktails
            .asSequence()
            .flatMap { it.ingredients.asSequence() }
            .map { it.ingredient.id }
            .toSet()
        val filterableIngredients = ingredients
            .filter { it.id in usedIngredientIds || it.id in effectiveFilters.ingredientIds }
            .sortedBy { it.name.lowercase() }

        val hasSearchQuery = query.isNotBlank()
        val scopedAndFiltered = allMatches.filter { match ->
            val cocktail = match.cocktail

            when (currentFilterState.scope) {
                ExploreScope.ALL -> Unit
                ExploreScope.CAN_MAKE -> if (!match.canMake) return@filter false
                ExploreScope.FAVORITES -> if (!cocktail.isFavorite) return@filter false
            }

            if (effectiveFilters.spirits.isNotEmpty() &&
                effectiveFilters.spirits.none { cocktail.baseSpirit.equals(it, ignoreCase = true) }
            ) {
                return@filter false
            }

            if (effectiveFilters.styles.isNotEmpty() &&
                cocktail.styles.none { styleName ->
                    effectiveFilters.styles.any { it.equals(styleName, ignoreCase = true) }
                }
            ) {
                return@filter false
            }

            if (effectiveFilters.ingredientIds.isNotEmpty()) {
                val cocktailIngredientIds = cocktail.ingredients.map { it.ingredient.id }.toSet()
                if (!cocktailIngredientIds.containsAll(effectiveFilters.ingredientIds)) {
                    return@filter false
                }
            }

            true
        }

        val matchedIngredientsByCocktailId: Map<Long, List<String>>
        val filtered = if (!hasSearchQuery) {
            matchedIngredientsByCocktailId = emptyMap()
            scopedAndFiltered
        } else {
            val ranked = scopedAndFiltered
                .mapNotNull { match ->
                    val eval = CocktailSearchEngine.evaluateCocktail(match.cocktail, query)
                        ?: return@mapNotNull null
                    match to eval
                }
                .sortedWith(
                    compareBy<Pair<CocktailMatch, CocktailSearchEvaluation>> {
                        it.second.score
                    }.thenBy { it.first.cocktail.name.lowercase() }
                )

            matchedIngredientsByCocktailId = ranked
                .mapNotNull { (match, eval) ->
                    if (eval.matchedIngredients.isEmpty()) {
                        null
                    } else {
                        match.cocktail.id to eval.matchedIngredients
                    }
                }
                .toMap()

            ranked.map { it.first }
        }

        val existingCocktailIds = cocktails.map { it.id }.toSet()
        val validSelectedIds = rawSelectedIds.intersect(existingCocktailIds)
        val selectedCocktails = cocktails
            .filter { it.id in validSelectedIds }
            .sortedBy { it.name.lowercase() }

        ExploreUiState(
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            searchQuery = query,
            selectedScope = currentFilterState.scope,
            defaultScope = currentDefaultScope,
            filters = effectiveFilters,
            availableSpirits = spirits,
            availableStyles = allAvailableStyles,
            availableIngredients = filterableIngredients,
            matches = filtered,
            matchedIngredientsByCocktailId = matchedIngredientsByCocktailId,
            selectedCocktailIds = validSelectedIds,
            selectedCocktails = selectedCocktails,
            totalRecipeCount = cocktails.size,
            onHandIngredientCount = onHandCount,
            readyToMakeCount = readyCount,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState(
            selectedScope = initialDefaultScope,
            defaultScope = initialDefaultScope
        )
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onScopeSelected(scope: ExploreScope) {
        filterState.update { it.copy(scope = scope) }
    }

    fun setDefaultScope(scope: ExploreScope) {
        preferences?.saveDefaultScope(scope)
        defaultScope.value = scope
        filterState.update { it.copy(scope = scope) }
    }

    fun onToggleSpiritFilter(spirit: String) {
        val trimmed = spirit.trim()
        if (trimmed.isEmpty()) return
        filterState.update { current ->
            val existing = current.filters.spirits.find { it.equals(trimmed, ignoreCase = true) }
            val updatedSpirits = if (existing != null) {
                current.filters.spirits - existing
            } else {
                current.filters.spirits + trimmed
            }
            current.copy(filters = current.filters.copy(spirits = updatedSpirits))
        }
    }

    fun onToggleStyleFilter(style: CocktailCategory) {
        onToggleStyleFilter(style.displayName)
    }

    fun onToggleStyleFilter(styleName: String) {
        val trimmed = styleName.trim()
        if (trimmed.isEmpty()) return
        filterState.update { current ->
            val existing = current.filters.styles.find { it.equals(trimmed, ignoreCase = true) }
            val updatedStyles = if (existing != null) {
                current.filters.styles - existing
            } else {
                current.filters.styles + trimmed
            }
            current.copy(filters = current.filters.copy(styles = updatedStyles))
        }
    }

    fun onToggleIngredientFilter(ingredientId: Long) {
        filterState.update { current ->
            val updatedIds = if (ingredientId in current.filters.ingredientIds) {
                current.filters.ingredientIds - ingredientId
            } else {
                current.filters.ingredientIds + ingredientId
            }
            current.copy(filters = current.filters.copy(ingredientIds = updatedIds))
        }
    }

    fun clearFilters() {
        filterState.update { it.copy(filters = ExploreFilters()) }
    }

    fun resetAllFilters() {
        searchQuery.value = ""
        filterState.value = ExploreFilterState()
    }

    fun toggleFavorite(cocktailId: Long, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(cocktailId, !currentlyFavorite)
        }
    }

    fun enterSelectionMode(cocktailId: Long) {
        selectedIds.update { it + cocktailId }
    }

    fun toggleCocktailSelection(cocktailId: Long) {
        selectedIds.update { current ->
            if (cocktailId in current) current - cocktailId else current + cocktailId
        }
    }

    fun toggleSelectAllVisible() {
        val visibleIds = uiState.value.matches.map { it.cocktail.id }.toSet()
        if (visibleIds.isEmpty()) return
        selectedIds.update { current ->
            if (visibleIds.all { it in current }) {
                current - visibleIds
            } else {
                current + visibleIds
            }
        }
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun toggleFavoriteSelected(onCompleted: (favorited: Boolean, count: Int) -> Unit = { _, _ -> }) {
        val selected = uiState.value.selectedCocktails
        if (selected.isEmpty()) return
        val targetFavorite = !selected.all { it.isFavorite }
        val ids = selected.map { it.id }
        viewModelScope.launch {
            repository.setFavorites(ids, targetFavorite)
            selectedIds.value = emptySet()
            onCompleted(targetFavorite, ids.size)
        }
    }

    fun deleteSelectedCocktails(onCompleted: (Int) -> Unit = {}) {
        val ids = uiState.value.selectedCocktailIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteCocktails(ids)
            selectedIds.value = emptySet()
            onCompleted(ids.size)
        }
    }
}
