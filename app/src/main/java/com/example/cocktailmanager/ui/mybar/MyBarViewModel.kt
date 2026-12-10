package com.example.cocktailmanager.ui.mybar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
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

data class IngredientCategoryGroup(
    val category: IngredientCategory,
    val ingredients: List<Ingredient>,
    val onHandCount: Int,
    val isCollapsed: Boolean = false
)

private data class MyBarControlsState(
    val searchQuery: String = "",
    val collapsedCategories: Set<IngredientCategory> = emptySet(),
    val searchCollapsedCategories: Set<IngredientCategory> = emptySet(),
    val statusMessage: String? = null
)

data class MyBarUiState(
    val searchQuery: String = "",
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val groups: List<IngredientCategoryGroup> = emptyList(),
    val collapsedCategories: Set<IngredientCategory> = emptySet(),
    val allIngredients: List<Ingredient> = emptyList(),
    val recipeCountByIngredientId: Map<Long, Int> = emptyMap(),
    val onHandCount: Int = 0,
    val totalCount: Int = 0,
    val makeableCocktailsCount: Int = 0,
    val statusMessage: String? = null,
    val isLoading: Boolean = true
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME
}

class MyBarViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val controlsState = MutableStateFlow(MyBarControlsState())

    val uiState: StateFlow<MyBarUiState> = combine(
        repository.observeAllIngredients(),
        repository.observeAllCocktails(),
        repository.observeBarShelves(),
        controlsState
    ) { ingredients, cocktails, shelves, controls ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        val query = controls.searchQuery
        val hasSearchQuery = query.isNotBlank()
        val scoredIngredients: List<Pair<Ingredient, Int>> = if (!hasSearchQuery) {
            ingredients.map { it to 0 }
        } else {
            ingredients.mapNotNull { ingredient ->
                val score = CocktailSearchEngine.evaluateIngredient(
                    ingredient = ingredient,
                    rawQuery = query,
                    includeCategory = true
                ) ?: return@mapNotNull null
                ingredient to score
            }
        }
        val activeCollapsed = if (hasSearchQuery) {
            controls.searchCollapsedCategories
        } else {
            controls.collapsedCategories
        }

        val groups = IngredientCategory.entries.mapNotNull { category ->
            val items = scoredIngredients
                .filter { it.first.category == category }
                .sortedWith(
                    if (hasSearchQuery) {
                        compareBy<Pair<Ingredient, Int>> { it.second }
                            .thenByDescending { it.first.isOnHand }
                            .thenBy { it.first.name.lowercase() }
                    } else {
                        compareByDescending<Pair<Ingredient, Int>> { it.first.isOnHand }
                            .thenBy { it.first.name.lowercase() }
                    }
                )
                .map { it.first }
            if (items.isEmpty()) {
                null
            } else {
                IngredientCategoryGroup(
                    category = category,
                    ingredients = items,
                    onHandCount = items.count { it.isOnHand },
                    isCollapsed = category in activeCollapsed
                )
            }
        }

        val recipeIdsByIngredient = mutableMapOf<Long, MutableSet<Long>>()
        val spiritIdByNormalizedName = ingredients
            .filter { it.category == IngredientCategory.SPIRITS }
            .associate { normalizeIngredientName(it.name) to it.id }

        cocktails.forEach { cocktail ->
            cocktail.ingredients.forEach { item ->
                recipeIdsByIngredient
                    .getOrPut(item.ingredient.id) { mutableSetOf() }
                    .add(cocktail.id)
            }
            val baseSpiritId = spiritIdByNormalizedName[normalizeIngredientName(cocktail.baseSpirit)]
            if (baseSpiritId != null) {
                recipeIdsByIngredient
                    .getOrPut(baseSpiritId) { mutableSetOf() }
                    .add(cocktail.id)
            }
        }

        val makeableCount = cocktails.count { CocktailMatcher.evaluate(it).canMake }

        MyBarUiState(
            searchQuery = query,
            activeShelf = activeShelf,
            shelfCount = shelves.size.coerceAtLeast(1),
            groups = groups,
            collapsedCategories = activeCollapsed,
            allIngredients = ingredients,
            recipeCountByIngredientId = recipeIdsByIngredient.mapValues { it.value.size },
            onHandCount = ingredients.count { it.isOnHand },
            totalCount = ingredients.size,
            makeableCocktailsCount = makeableCount,
            statusMessage = controls.statusMessage,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MyBarUiState()
    )

    fun onSearchQueryChange(query: String) {
        controlsState.update { current ->
            val wasSearching = current.searchQuery.isNotBlank()
            val isSearching = query.isNotBlank()
            current.copy(
                searchQuery = query,
                searchCollapsedCategories = if (!isSearching && wasSearching) {
                    emptySet()
                } else {
                    current.searchCollapsedCategories
                }
            )
        }
    }

    fun toggleCategoryCollapsed(category: IngredientCategory) {
        controlsState.update { current ->
            if (current.searchQuery.isNotBlank()) {
                val updated = if (category in current.searchCollapsedCategories) {
                    current.searchCollapsedCategories - category
                } else {
                    current.searchCollapsedCategories + category
                }
                current.copy(searchCollapsedCategories = updated)
            } else {
                val updated = if (category in current.collapsedCategories) {
                    current.collapsedCategories - category
                } else {
                    current.collapsedCategories + category
                }
                current.copy(collapsedCategories = updated)
            }
        }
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
                isOnHand = false
            )
            controlsState.update {
                it.copy(statusMessage = "Added \"$trimmed\" to ${category.displayName}")
            }
        }
    }

    fun renameIngredient(
        ingredient: Ingredient,
        newName: String,
        newCategory: IngredientCategory,
        onResult: (IngredientOperationResult) -> Unit = {}
    ) {
        val trimmed = newName.trim()
        viewModelScope.launch {
            val result = repository.renameIngredient(
                ingredientId = ingredient.id,
                newName = trimmed,
                newCategory = newCategory
            )
            if (result is IngredientOperationResult.Success) {
                val message = if (trimmed != ingredient.name) {
                    "Renamed \"${ingredient.name}\" to \"$trimmed\""
                } else {
                    "Updated \"${ingredient.name}\""
                }
                controlsState.update { it.copy(statusMessage = message) }
            }
            onResult(result)
        }
    }

    fun deleteIngredient(ingredient: Ingredient) {
        viewModelScope.launch {
            repository.deleteIngredient(ingredient.id)
            controlsState.update { it.copy(statusMessage = "Deleted \"${ingredient.name}\"") }
        }
    }

    fun mergeIngredients(
        source: Ingredient,
        target: Ingredient,
        onResult: (IngredientOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.mergeIngredients(
                sourceIngredientId = source.id,
                targetIngredientId = target.id
            )
            if (result is IngredientOperationResult.Success) {
                controlsState.update {
                    it.copy(statusMessage = "Merged \"${source.name}\" into \"${target.name}\"")
                }
            }
            onResult(result)
        }
    }

    fun dismissStatusMessage() {
        controlsState.update { it.copy(statusMessage = null) }
    }
}

fun findSimilarIngredients(
    source: Ingredient,
    allIngredients: List<Ingredient>,
    maxResults: Int = 5
): List<Ingredient> {
    val sourceNorm = normalizeIngredientName(source.name)
    if (sourceNorm.isEmpty()) return emptyList()
    val sourceTokens = sourceNorm.split(" ").filter { it.length >= 3 }.toSet()

    return allIngredients
        .asSequence()
        .filter { it.id != source.id }
        .mapNotNull { candidate ->
            val candNorm = normalizeIngredientName(candidate.name)
            if (candNorm.isEmpty()) return@mapNotNull null

            val distance = levenshteinDistance(sourceNorm, candNorm)
            val maxLen = maxOf(sourceNorm.length, candNorm.length)
            val maxAllowedDistance = when {
                maxLen <= 4 -> 1
                maxLen <= 8 -> 2
                else -> maxOf(3, maxLen / 3)
            }

            val isSubstring = candNorm.contains(sourceNorm) || sourceNorm.contains(candNorm)
            val candTokens = candNorm.split(" ").filter { it.length >= 3 }.toSet()
            val sharedTokens = sourceTokens.intersect(candTokens).size
            val hasCloseToken = sourceTokens.any { st ->
                candTokens.any { ct ->
                    val tokenMax = maxOf(st.length, ct.length)
                    val tokenDist = levenshteinDistance(st, ct)
                    tokenDist <= if (tokenMax <= 4) 1 else 2
                }
            }

            val isSimilar = distance <= maxAllowedDistance ||
                isSubstring ||
                sharedTokens > 0 ||
                hasCloseToken

            if (!isSimilar) {
                null
            } else {
                val baseScore = when {
                    distance <= 2 -> distance * 10
                    isSubstring -> 25
                    sharedTokens > 0 -> 35 - (sharedTokens * 5).coerceAtMost(15)
                    hasCloseToken -> 40
                    else -> 50 + distance
                }
                val categoryPenalty = if (candidate.category == source.category) 0 else 6
                candidate to (baseScore + categoryPenalty)
            }
        }
        .sortedWith(
            compareBy<Pair<Ingredient, Int>> { it.second }
                .thenBy { it.first.name.lowercase() }
        )
        .take(maxResults)
        .map { it.first }
        .toList()
}

private fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length

    var previous = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)

    for (i in a.indices) {
        current[0] = i + 1
        for (j in b.indices) {
            val cost = if (a[i] == b[j]) 0 else 1
            current[j + 1] = minOf(
                current[j] + 1,
                previous[j + 1] + 1,
                previous[j] + cost
            )
        }
        val tmp = previous
        previous = current
        current = tmp
    }
    return previous[b.length]
}
