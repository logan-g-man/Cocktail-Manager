package com.example.cocktailmanager.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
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

enum class ShoppingSortOrder(val label: String) {
    ALPHABETICAL("A–Z"),
    FEWEST_MISSING("Fewest Needed"),
    MOST_MISSING("Most Needed"),
    FAVORITES_FIRST("Favorites First")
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
    val isManual: Boolean = false,
    val isAlreadyOnHand: Boolean = false,
    val isChecked: Boolean = false
)

data class ShoppingCategoryGroup(
    val category: IngredientCategory,
    val items: List<ShoppingListItem>
)

private data class ShoppingControls(
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val sortOrder: ShoppingSortOrder = ShoppingSortOrder.ALPHABETICAL,
    val maxMissingIngredients: Int? = null,
    val includeOptional: Boolean = false
)

private data class ShelfShoppingSelections(
    val selectedByShelf: Map<Long, Set<Long>> = emptyMap(),
    val manualByShelf: Map<Long, Set<Long>> = emptyMap(),
    val checkedByShelf: Map<Long, Set<Long>> = emptyMap()
)

data class ShoppingUiState(
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val searchQuery: String = "",
    val favoritesOnly: Boolean = false,
    val sortOrder: ShoppingSortOrder = ShoppingSortOrder.ALPHABETICAL,
    val maxMissingIngredients: Int? = null,
    val includeOptional: Boolean = false,
    val onHandIngredientCount: Int = 0,
    val totalIngredientCount: Int = 0,
    val totalCocktailCount: Int = 0,
    val allIngredients: List<Ingredient> = emptyList(),
    val selectedCocktails: List<Cocktail> = emptyList(),
    val manualIngredientIds: Set<Long> = emptySet(),
    val cocktailItems: List<ShoppingCocktailItem> = emptyList(),
    val pinnedSelectedCount: Int = 0,
    val shoppingGroups: List<ShoppingCategoryGroup> = emptyList(),
    val totalItemsToBuy: Int = 0,
    val checkedItemsCount: Int = 0,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME

    val hasAnyPlannedItems: Boolean
        get() = selectedCocktails.isNotEmpty() || manualIngredientIds.isNotEmpty()

    val hasActiveMenuFilters: Boolean
        get() = favoritesOnly || maxMissingIngredients != null
}

class ShoppingViewModel(
    private val repository: CocktailRepository,
    private val preferences: ShoppingStateStore? = null
) : ViewModel() {

    private val selections = MutableStateFlow(ShelfShoppingSelections())
    private val controls = MutableStateFlow(ShoppingControls())

    @Volatile
    private var currentShelfId: Long = FALLBACK_SHELF_ID

    val uiState: StateFlow<ShoppingUiState> = combine(
        repository.observeAllCocktails(),
        repository.observeAllIngredients(),
        repository.observeBarShelves(),
        selections,
        controls
    ) { cocktails, ingredients, shelves, selectionState, ctrl ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val shelfId = activeShelf?.id ?: FALLBACK_SHELF_ID
        currentShelfId = shelfId

        val rawSelectedIds = selectionState.selectedByShelf[shelfId]
            ?: preferences?.loadSelectedCocktailIds(shelfId).orEmpty()
        val rawManualIds = selectionState.manualByShelf[shelfId]
            ?: preferences?.loadManualIngredientIds(shelfId).orEmpty()
        val rawCheckedIds = selectionState.checkedByShelf[shelfId]
            ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()

        val existingCocktailIds = cocktails.map { it.id }.toSet()
        val validSelectedIds = rawSelectedIds.intersect(existingCocktailIds)

        val ingredientsById = ingredients.associateBy { it.id }
        val validManualIds = rawManualIds.intersect(ingredientsById.keys)

        val selectedCocktails = cocktails
            .filter { it.id in validSelectedIds }
            .sortedBy { it.name.lowercase() }

        // Build deduplicated shopping list combining:
        // 1) missing (not on-hand) ingredients for selected cocktails
        // 2) manually added specific ingredients (shown even if currently on-hand, for restocking)
        val ingredientToCocktails = linkedMapOf<Long, MutableSet<String>>()
        val shoppingIngredientById = linkedMapOf<Long, Ingredient>()
        val ingredientRequiredFlags = mutableMapOf<Long, Boolean>()

        selectedCocktails.forEach { cocktail ->
            cocktail.ingredients
                .filter { item -> !item.ingredient.isOnHand && (ctrl.includeOptional || !item.isOptional) }
                .forEach { item ->
                    val ing = item.ingredient
                    shoppingIngredientById[ing.id] = ing
                    ingredientToCocktails.getOrPut(ing.id) { linkedSetOf() }.add(cocktail.name)
                    val currentlyRequired = ingredientRequiredFlags[ing.id] ?: false
                    ingredientRequiredFlags[ing.id] = currentlyRequired || !item.isOptional
                }
        }

        validManualIds.forEach { manualId ->
            val ing = ingredientsById[manualId] ?: return@forEach
            shoppingIngredientById[ing.id] = ing
            ingredientRequiredFlags[ing.id] = true
        }

        val validCheckedIds = rawCheckedIds.intersect(shoppingIngredientById.keys)

        val allShoppingItems = shoppingIngredientById.values.map { ing ->
            val isManual = ing.id in validManualIds
            ShoppingListItem(
                ingredient = ing,
                neededForCocktails = ingredientToCocktails[ing.id]
                    .orEmpty()
                    .sortedBy { it.lowercase() },
                isOptionalOnly = !isManual && !(ingredientRequiredFlags[ing.id] ?: false),
                isManual = isManual,
                isAlreadyOnHand = ing.isOnHand,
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

        val plannedBuyIds = shoppingIngredientById.keys
        val hasSearchQuery = ctrl.searchQuery.isNotBlank()

        val cocktailItems = cocktails
            .mapNotNull { cocktail ->
                val isSelected = cocktail.id in validSelectedIds
                val missing = cocktail.ingredients
                    .filter { item -> !item.ingredient.isOnHand && (ctrl.includeOptional || !item.isOptional) }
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

                if (ctrl.favoritesOnly && !item.cocktail.isFavorite) {
                    return@mapNotNull null
                }

                val maxMissing = ctrl.maxMissingIngredients
                val passesMissingFilter = when {
                    maxMissing == null -> true
                    maxMissing == 0 -> item.missingIngredients.isEmpty()
                    else -> item.missingIngredients.size in 1..maxMissing
                }
                if (!passesMissingFilter) return@mapNotNull null

                if (!hasSearchQuery) {
                    item to null
                } else {
                    val eval = CocktailSearchEngine.evaluateCocktail(cocktail, ctrl.searchQuery)
                        ?: return@mapNotNull null
                    item.copy(matchedIngredients = eval.matchedIngredients) to eval
                }
            }
            .sortedWith(buildCocktailComparator(hasSearchQuery, ctrl.sortOrder))
            .map { it.first }

        val pinnedSelectedCount = if (!hasSearchQuery) {
            cocktailItems.takeWhile { it.isSelected }.size
        } else {
            0
        }

        ShoppingUiState(
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            searchQuery = ctrl.searchQuery,
            favoritesOnly = ctrl.favoritesOnly,
            sortOrder = ctrl.sortOrder,
            maxMissingIngredients = ctrl.maxMissingIngredients,
            includeOptional = ctrl.includeOptional,
            onHandIngredientCount = ingredients.count { it.isOnHand },
            totalIngredientCount = ingredients.size,
            totalCocktailCount = cocktails.size,
            allIngredients = ingredients.sortedBy { it.name.lowercase() },
            selectedCocktails = selectedCocktails,
            manualIngredientIds = validManualIds,
            cocktailItems = cocktailItems,
            pinnedSelectedCount = pinnedSelectedCount,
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

    private fun buildCocktailComparator(
        hasSearchQuery: Boolean,
        sortOrder: ShoppingSortOrder
    ): Comparator<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
        val orderComparator: Comparator<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> =
            when (sortOrder) {
                ShoppingSortOrder.ALPHABETICAL -> compareBy { it.first.cocktail.name.lowercase() }
                ShoppingSortOrder.FEWEST_MISSING -> compareBy<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                    it.first.alreadyMakeable
                }
                    .thenBy { it.first.missingIngredients.size }
                    .thenBy { it.first.additionalMissingCount }
                    .thenBy { it.first.cocktail.name.lowercase() }
                ShoppingSortOrder.MOST_MISSING -> compareBy<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                    it.first.alreadyMakeable
                }
                    .thenByDescending { it.first.missingIngredients.size }
                    .thenBy { it.first.cocktail.name.lowercase() }
                ShoppingSortOrder.FAVORITES_FIRST -> compareByDescending<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                    it.first.cocktail.isFavorite
                }
                    .thenBy { it.first.cocktail.name.lowercase() }
            }

        return if (hasSearchQuery) {
            compareBy<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                it.second?.score ?: Int.MAX_VALUE
            }
                .thenByDescending { it.first.isSelected }
                .then(orderComparator)
        } else {
            compareByDescending<Pair<ShoppingCocktailItem, CocktailSearchEvaluation?>> {
                it.first.isSelected
            }.then(orderComparator)
        }
    }

    /**
     * Toggles cocktail selection and returns true if the cocktail is now selected, false if deselected.
     */
    fun toggleCocktailSelected(cocktailId: Long): Boolean {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        var nowSelected = false
        selections.update { state ->
            val current = state.selectedByShelf[shelfId]
                ?: preferences?.loadSelectedCocktailIds(shelfId).orEmpty()
            val updated = if (cocktailId in current) {
                nowSelected = false
                current - cocktailId
            } else {
                nowSelected = true
                current + cocktailId
            }
            preferences?.saveSelectedCocktailIds(shelfId, updated)
            state.copy(selectedByShelf = state.selectedByShelf + (shelfId to updated))
        }
        return nowSelected
    }

    fun toggleManualIngredient(ingredientId: Long): Boolean {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        var nowAdded = false
        selections.update { state ->
            val current = state.manualByShelf[shelfId]
                ?: preferences?.loadManualIngredientIds(shelfId).orEmpty()
            val updated = if (ingredientId in current) {
                nowAdded = false
                current - ingredientId
            } else {
                nowAdded = true
                current + ingredientId
            }
            preferences?.saveManualIngredientIds(shelfId, updated)
            val currentChecked = state.checkedByShelf[shelfId]
                ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()
            val updatedChecked = if (!nowAdded) currentChecked - ingredientId else currentChecked
            if (updatedChecked != currentChecked) {
                preferences?.saveCheckedIngredientIds(shelfId, updatedChecked)
            }
            state.copy(
                manualByShelf = state.manualByShelf + (shelfId to updated),
                checkedByShelf = state.checkedByShelf + (shelfId to updatedChecked)
            )
        }
        return nowAdded
    }

    fun addManualIngredient(ingredientId: Long) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selections.update { state ->
            val current = state.manualByShelf[shelfId]
                ?: preferences?.loadManualIngredientIds(shelfId).orEmpty()
            val updated = current + ingredientId
            preferences?.saveManualIngredientIds(shelfId, updated)
            state.copy(manualByShelf = state.manualByShelf + (shelfId to updated))
        }
    }

    fun removeManualIngredient(ingredientId: Long) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selections.update { state ->
            val current = state.manualByShelf[shelfId]
                ?: preferences?.loadManualIngredientIds(shelfId).orEmpty()
            if (ingredientId !in current) return@update state
            val updated = current - ingredientId
            preferences?.saveManualIngredientIds(shelfId, updated)
            state.copy(manualByShelf = state.manualByShelf + (shelfId to updated))
        }
    }

    fun createAndAddManualIngredient(
        name: String,
        category: IngredientCategory,
        onAdded: (String) -> Unit = {}
    ) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        val normalized = normalizeIngredientName(cleaned)
        val existing = uiState.value.allIngredients.find {
            normalizeIngredientName(it.name) == normalized
        }
        if (existing != null) {
            addManualIngredient(existing.id)
            onAdded(existing.name)
            return
        }
        viewModelScope.launch {
            val createdId = repository.addIngredient(
                name = cleaned,
                category = category,
                isOnHand = false
            )
            addManualIngredient(createdId)
            onAdded(cleaned)
        }
    }

    fun clearSelectedCocktails() {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selections.update { state ->
            state.copy(
                selectedByShelf = state.selectedByShelf + (shelfId to emptySet()),
                manualByShelf = state.manualByShelf + (shelfId to emptySet()),
                checkedByShelf = state.checkedByShelf + (shelfId to emptySet())
            )
        }
        preferences?.saveSelectedCocktailIds(shelfId, emptySet())
        preferences?.saveManualIngredientIds(shelfId, emptySet())
        preferences?.saveCheckedIngredientIds(shelfId, emptySet())
    }

    fun onSearchQueryChange(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun onToggleFavoritesOnly() {
        controls.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    }

    fun onFavoritesOnlyChange(enabled: Boolean) {
        controls.update { it.copy(favoritesOnly = enabled) }
    }

    fun onSortOrderChange(newOrder: ShoppingSortOrder) {
        controls.update { it.copy(sortOrder = newOrder) }
    }

    fun onMaxMissingIngredientsChange(maxMissing: Int?) {
        val sanitized = maxMissing?.coerceIn(0, MAX_MISSING_LIMIT)
        controls.update { it.copy(maxMissingIngredients = sanitized) }
    }

    fun incrementMaxMissingIngredients() {
        controls.update { current ->
            val next = ((current.maxMissingIngredients ?: 0) + 1).coerceAtMost(MAX_MISSING_LIMIT)
            current.copy(maxMissingIngredients = next)
        }
    }

    fun decrementMaxMissingIngredients() {
        controls.update { current ->
            val cur = current.maxMissingIngredients ?: return@update current
            val next = if (cur <= 1) null else cur - 1
            current.copy(maxMissingIngredients = next)
        }
    }

    fun resetCocktailFilters() {
        controls.update {
            it.copy(
                searchQuery = "",
                favoritesOnly = false,
                maxMissingIngredients = null
            )
        }
    }

    fun onIncludeOptionalChange(include: Boolean) {
        controls.update { it.copy(includeOptional = include) }
    }

    fun toggleItemChecked(ingredientId: Long) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        selections.update { state ->
            val current = state.checkedByShelf[shelfId]
                ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()
            val updated = if (ingredientId in current) current - ingredientId else current + ingredientId
            preferences?.saveCheckedIngredientIds(shelfId, updated)
            state.copy(checkedByShelf = state.checkedByShelf + (shelfId to updated))
        }
    }

    fun addCheckedItemsToMyBar(onAdded: (Int) -> Unit = {}) {
        val shelfId = uiState.value.activeShelf?.id ?: currentShelfId
        val checkedIds = uiState.value.shoppingGroups
            .flatMap { it.items }
            .filter { it.isChecked }
            .map { it.ingredient.id }
        if (checkedIds.isEmpty()) return

        val checkedSet = checkedIds.toSet()
        viewModelScope.launch {
            checkedIds.forEach { id ->
                repository.setIngredientOnHand(id, true)
            }
            selections.update { state ->
                val currentChecked = state.checkedByShelf[shelfId]
                    ?: preferences?.loadCheckedIngredientIds(shelfId).orEmpty()
                val remainingChecked = currentChecked - checkedSet
                preferences?.saveCheckedIngredientIds(shelfId, remainingChecked)

                val currentManual = state.manualByShelf[shelfId]
                    ?: preferences?.loadManualIngredientIds(shelfId).orEmpty()
                val remainingManual = currentManual - checkedSet
                preferences?.saveManualIngredientIds(shelfId, remainingManual)

                state.copy(
                    manualByShelf = state.manualByShelf + (shelfId to remainingManual),
                    checkedByShelf = state.checkedByShelf + (shelfId to remainingChecked)
                )
            }
            onAdded(checkedIds.size)
        }
    }

    companion object {
        private const val FALLBACK_SHELF_ID = 1L
        private const val MAX_MISSING_LIMIT = 99
    }
}
