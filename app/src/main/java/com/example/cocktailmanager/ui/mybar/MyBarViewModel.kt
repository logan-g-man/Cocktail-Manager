package com.example.cocktailmanager.ui.mybar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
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
    val activeShelf: BarShelf? = null,
    val shelfCount: Int = 1,
    val groups: List<IngredientCategoryGroup> = emptyList(),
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

    private val searchQuery = MutableStateFlow("")
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MyBarUiState> = combine(
        repository.observeAllIngredients(),
        repository.observeAllCocktails(),
        repository.observeBarShelves(),
        searchQuery,
        statusMessage
    ) { ingredients, cocktails, shelves, query, message ->
        val activeShelf = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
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
            allIngredients = ingredients,
            recipeCountByIngredientId = recipeIdsByIngredient.mapValues { it.value.size },
            onHandCount = ingredients.count { it.isOnHand },
            totalCount = ingredients.size,
            makeableCocktailsCount = makeableCount,
            statusMessage = message,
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
                isOnHand = false
            )
            statusMessage.value = "Added \"$trimmed\" to ${category.displayName}"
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
                statusMessage.value = if (trimmed != ingredient.name) {
                    "Renamed \"${ingredient.name}\" to \"$trimmed\""
                } else {
                    "Updated \"${ingredient.name}\""
                }
            }
            onResult(result)
        }
    }

    fun deleteIngredient(ingredient: Ingredient) {
        viewModelScope.launch {
            repository.deleteIngredient(ingredient.id)
            statusMessage.value = "Deleted \"${ingredient.name}\""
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
                statusMessage.value = "Merged \"${source.name}\" into \"${target.name}\""
            }
            onResult(result)
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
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
