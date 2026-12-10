package com.example.cocktailmanager.domain.model

const val DEFAULT_BAR_SHELF_NAME = "My Bar"

data class BarShelf(
    val id: Long,
    val name: String,
    val isActive: Boolean,
    val onHandCount: Int = 0
)

data class Ingredient(
    val id: Long,
    val name: String,
    val category: IngredientCategory,
    val isOnHand: Boolean
)

data class CocktailIngredientItem(
    val ingredient: Ingredient,
    val amount: String,
    val isOptional: Boolean = false,
    val sortOrder: Int = 0
)

data class Cocktail(
    val id: Long,
    val name: String,
    val description: String,
    val category: CocktailCategory,
    val baseSpirit: String,
    val glassware: GlasswareType,
    val iconColor: DrinkColor? = null,
    val imageUri: String? = null,
    val imageAttribution: String? = null,
    val garnish: String,
    val instructions: List<String>,
    val isFavorite: Boolean,
    val isCustom: Boolean,
    val ingredients: List<CocktailIngredientItem>
)

data class CocktailIngredientDraft(
    val ingredientName: String,
    val ingredientCategory: IngredientCategory,
    val amount: String,
    val isOptional: Boolean = false
)

data class CocktailDraft(
    val id: Long? = null,
    val name: String,
    val description: String,
    val category: CocktailCategory,
    val baseSpirit: String,
    val glassware: GlasswareType,
    val iconColor: DrinkColor? = null,
    val imageUri: String? = null,
    val imageAttribution: String? = null,
    val garnish: String,
    val instructions: List<String>,
    val ingredients: List<CocktailIngredientDraft>,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = true
)

enum class CocktailMatchStatus {
    CAN_MAKE,
    ALMOST_THERE,
    MISSING_MORE
}

data class CocktailMatch(
    val cocktail: Cocktail,
    val requiredCount: Int,
    val onHandRequiredCount: Int,
    val missingRequired: List<Ingredient>,
    val status: CocktailMatchStatus
) {
    val canMake: Boolean get() = status == CocktailMatchStatus.CAN_MAKE
    val missingCount: Int get() = missingRequired.size
}

object CocktailMatcher {
    fun evaluate(cocktail: Cocktail): CocktailMatch {
        val requiredItems = cocktail.ingredients.filterNot { it.isOptional }
        val missingRequired = requiredItems
            .filterNot { it.ingredient.isOnHand }
            .map { it.ingredient }
        val requiredCount = requiredItems.size
        val onHandRequiredCount = requiredCount - missingRequired.size

        val status = when (missingRequired.size) {
            0 -> CocktailMatchStatus.CAN_MAKE
            1, 2 -> CocktailMatchStatus.ALMOST_THERE
            else -> CocktailMatchStatus.MISSING_MORE
        }

        return CocktailMatch(
            cocktail = cocktail,
            requiredCount = requiredCount,
            onHandRequiredCount = onHandRequiredCount,
            missingRequired = missingRequired,
            status = status
        )
    }

    fun evaluateAll(cocktails: List<Cocktail>): List<CocktailMatch> {
        return cocktails
            .map { evaluate(it) }
            .sortedWith(
                compareBy<CocktailMatch> { it.missingCount }
                    .thenByDescending { it.onHandRequiredCount }
                    .thenBy { it.cocktail.name.lowercase() }
            )
    }
}
