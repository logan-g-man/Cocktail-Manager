package com.example.cocktailmanager.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.CocktailSearchEvaluation
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ShoppingCocktailFilter(val label: String) {
    ALL("All"),
    NEED_INGREDIENTS("Need Items"),
    SELECTED("Selected"),
    FAVORITES("Favorites")
}

data class ShoppingCocktailItem(
    val cocktail: Cocktail,
    val isSelected: Boolean,
    val missingIngredients: List<Ingredient>,
    val additionalMissingCount: Int,
    val matchedIngredients: List<String> = emptyList()
) {
    val alreadyMakeable: Boolean get() = missingIngredients.isEmpty()
}

data class ShoppingListItem(
    val ingredient: Ingredient,
    val neededForCocktails: List<String>,
    val isOptionalOnly: Boolean,
    val isChecked: Boolean = false
)

data class ShoppingCategoryGroup(
    val category: IngredientCategory,
    val items: List<ShoppingListItem>
)

data class ShoppingUiState(
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val searchQuery: String = "",
    val filter: ShoppingCocktailFilter = ShoppingCocktailFilter.ALL,
    val includeOptional: Boolean = false,
    val onHandIngredientCount: Int = 0,
    val totalIngredientCount: Int = 0,
    val totalCocktailCount: Int = 0,
    val selectedCocktails: List<Cocktail> = emptyList(),
    val cocktailItems: List<ShoppingCocktailItem> = emptyList(),
    val shoppingGroups: List<ShoppingCategoryGroup> = emptyList(),
    val totalItemsToBuy: Int = 0,
    val checkedItemsCount: Int = 0,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME
}

class ShoppingViewModel(
    private val repository: CocktailRepository,
    private val preferences: ShoppingStateStore? = null
) : ViewModel() {

    private val selectedByShelf = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())
    private val checkedByShelf = MutableStateFlow<Map<Long, Set<Long>>>(emptyMap())
    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(ShoppingCocktailFilter.ALL)
    private val includeOptional = MutableStateFlow(false)

    @Volatile
    private var currentShelfId: Long = FALLBACK_SHELF_ID

    val uiState: StateFlow<ShoppingUiState> = combine(
        repository.observeAllCocktails(),
        repository.observeAllIngredients(),
        repository.observeBarShelves(),
        combine(selectedByShelf, checkedByShelf) { selected, checked -> selected to checked },
        combine(searchQuery, filter, includeOptional) { q, f, opt -> Triple(q, f, opt) }
    ) { cocktails, ingredients, shelves, selectionState, controls ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val shelfId = activeShelf?.id ?: FALLBACK_SHELF_ID
        currentShelfId = shelfId

        val (selectedMap, checkedMap) = selectionState
        val (query, activeFilter, includeOpt) = controls

        val rawSelectedIds = selectedMap[shelfId]
            ?: preferences?.loadSelectedCocktailIds(shelfId).orEmpty()
        val rawCheckedIds = checkedMap[shelfId]
            ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()

        val existingCocktailIds = cocktails.map { it.id }.toSet()
        val validSelectedIds = rawSelectedIds.intersect(existingCocktailIds)

        val selectedCocktails = cocktails.filter { it.id in validSelectedIds }

        // Build deduplicated shopping list of ONLY missing (not on-hand) ingredients for active shelf
        val ingredientToCocktails = linkedMapOf<Long, MutableSet<String>>()
        val ingredientById = linkedMapOf<Long, Ingredient>()
        val ingredientRequiredFlags = mutableMapOf<Long, Boolean>()

        selectedCocktails.forEach { cocktail ->
            cocktail.ingredients
                .filter { item -> !item.ingredient.isOnHand && (includeOpt || !item.isOptional) }
                .forEach { item ->
                    val ing = item.ingredient
                    ingredientById[ing.id] = ing
                    ingredientToCocktails.getOrPut(ing.id) { linkedSetOf() }.add(cocktail.name)
                    val currentlyRequired = ingredientRequiredFlags[ing.id] ?: false
                    ingredientRequiredFlags[ing.id] = currentlyRequired || !item.isOptional
                }
        }

        val validCheckedIds = rawCheckedIds.intersect(ingredientById.keys)

        val allShoppingItems = ingredientById.values.map { ing ->
            ShoppingListItem(
                ingredient = ing,
                neededForCocktails = ingredientToCocktails[ing.id]
                    .orEmpty()
                    .sortedBy { it.lowercase() },
                isOptionalOnly = !(ingredientRequiredFlags[ing.id] ?: false),
                isChecked = ing.id in validCheckedIds
            )
        }

        val shoppingGroups = IngredientCategory.entries.mapNotNull { category ->
            val categoryItems = allShoppingItems
                .filter { it.ingredient.category == category }
                .sortedWith(
                    compareBy<ShoppingListItem> { it.isChecked }
                        .thenByDescending { it.neededForCocktails.size }
                        .thenBy { it.ingredient.name.lowercase() }
                )
            if (categoryItems.isEmpty()) {
                null
            } else {
                ShoppingCategoryGroup(category = category, items = categoryItems)
            }
        }

        val plannedBuyIds = ingredientById.keys
        val hasSearchQuery = query.isNotBlank()

        val cocktailItems = cocktails
            .mapNotNull { cocktail ->
                val isSelected = cocktail.id in validSelectedIds
                val missing = cocktail.ingredients
                    .filter { item -> !item.ingredient.isOnHand && (includeOpt || !item.isOptional) }
                    .map { it.ingredient }
                    .distinctBy { it.id }
                val additionalCount = if (isSelected) {
                    0
                } else {
                    missing.count { it.id !in plannedBuyIds }
                }
                val item = ShoppingCocktailItem(
                    cocktail = cocktail,
                    isSelected = isSelected,
                    missingIngredients = missing,
                    additionalMissingCount = additionalCount
                )
                val passesFilter = when (activeFilter) {
                    ShoppingCocktailFilter.ALL -> true
                    ShoppingCocktailFilter.NEED_INGREDIENTS -> !item.alreadyMakeable
                    ShoppingCocktailFilter.SELECTED -> item.isSelected
                    ShoppingCocktailFilter.FAVORITES -> item.cocktail.isFavorite
                }
                if (!passesFilter) return@mapNotNull null

                if (!hasSearchQuery) {
                    item to null
                } else {
                    val eval = CocktailSearchEngine.evaluateCocktail(cocktail, query)
                        ?: return@mapNotNull null
                    item.copy(matchedIngredients = eval.matchedIngredients) to eval
                }
            }
            .sortedWith(
                if (hasSearchQuery) {
                    compareBy<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                        it.second?.score ?: Int.MAX_VALUE
                    }
                        .thenByDescending { it.first.isSelected }
                        .thenBy { it.first.alreadyMakeable }
                        .thenBy { it.first.additionalMissingCount }
                        .thenBy { it.first.cocktail.name.lowercase() }
                } else {
                    compareByDescending<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                        it.first.isSelected
                    }
                        .thenBy { it.first.alreadyMakeable }
                        .thenBy { it.first.additionalMissingCount }
                        .thenBy { it.first.cocktail.name.lowercase() }
                }
            )
            .map { it.first }

        ShoppingUiState(
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            searchQuery = query,
            filter = activeFilter,
            includeOptional = includeOpt,
            onHandIngredientCount = ingredients.count { it.isOnHand },
            totalIngredientCount = ingredients.size,
            totalCocktailCount = cocktails.size,
            selectedCocktails = selectedCocktails,
            cocktailItems = cocktailItems,
            shoppingGroups = shoppingGroups,
            totalItemsToBuy = allShoppingItems.size,
            checkedItemsCount = validCheckedIds.size,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingUiState()
    )

    fun toggleCocktailSelected(cocktailId: Long) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selectedByShelf.update { map ->
            val current = map[shelfId] ?: preferences?.loadSelectedCocktailIds(shelfId).orEmpty()
            val updated = if (cocktailId in current) current - cocktailId else current + cocktailId
            preferences?.saveSelectedCocktailIds(shelfId, updated)
            map + (shelfId to updated)
        }
    }

    fun clearSelectedCocktails() {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selectedByShelf.update { it + (shelfId to emptySet()) }
        checkedByShelf.update { it + (shelfId to emptySet()) }
        preferences?.saveSelectedCocktailIds(shelfId, emptySet())
        preferences?.saveCheckedIngredientIds(shelfId, emptySet())
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterChange(newFilter: ShoppingCocktailFilter) {
        filter.value = newFilter
    }

    fun onIncludeOptionalChange(include: Boolean) {
        includeOptional.value = include
    }

    fun toggleItemChecked(ingredientId: Long) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        checkedByShelf.update { map ->
            val current = map[shelfId] ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()
            val updated = if (ingredientId in current) current - ingredientId else current + ingredientId
            preferences?.saveCheckedIngredientIds(shelfId, updated)
            map + (shelfId to updated)
        }
    }

    fun addCheckedItemsToMyBar(onAdded: (Int) -> Unit = {}) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        val checkedIds = uiState.value.shoppingGroups
            .flatMap { it.items }
            .filter { it.isChecked }
            .map { it.ingredient.id }
        if (checkedIds.isEmpty()) return

        viewModelScope.launch {
            checkedIds.forEach { id ->
                repository.setIngredientOnHand(id, true)
            }
            checkedByShelf.update { map ->
                val current = map[shelfId] ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()
                val remaining = current - checkedIds.toSet()
                preferences?.saveCheckedIngredientIds(shelfId, remaining)
                map + (shelfId to remaining)
            }
            onAdded(checkedIds.size)
        }
    }

    companion object {
        private const val FALLBACK_SHELF_ID = 1L
    }
}
