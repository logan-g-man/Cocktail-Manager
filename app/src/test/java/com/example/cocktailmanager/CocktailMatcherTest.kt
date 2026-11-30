package com.example.cocktailmanager

import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CocktailMatchStatus
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CocktailMatcherTest {

    private fun ingredient(id: Long, name: String, onHand: Boolean) = Ingredient(
        id = id,
        name = name,
        category = IngredientCategory.SPIRITS,
        isOnHand = onHand
    )

    private fun cocktail(
        id: Long,
        name: String,
        items: List<CocktailIngredientItem>
    ) = Cocktail(
        id = id,
        name = name,
        description = "",
        category = CocktailCategory.CLASSIC,
        baseSpirit = "Gin",
        glassware = GlasswareType.ROCKS,
        garnish = "",
        instructions = listOf("Mix"),
        isFavorite = false,
        isCustom = false,
        ingredients = items
    )

    @Test
    fun `evaluate marks cocktail as CAN_MAKE when all required ingredients are on hand`() {
        val c = cocktail(
            id = 1,
            name = "Old Fashioned",
            items = listOf(
                CocktailIngredientItem(ingredient(1, "Bourbon", true), "2 oz"),
                CocktailIngredientItem(ingredient(2, "Simple Syrup", true), "0.25 oz"),
                CocktailIngredientItem(ingredient(3, "Orange Peel", false), "1 twist", isOptional = true)
            )
        )

        val match = CocktailMatcher.evaluate(c)

        assertEquals(CocktailMatchStatus.CAN_MAKE, match.status)
        assertTrue(match.canMake)
        assertEquals(2, match.requiredCount)
        assertEquals(2, match.onHandRequiredCount)
        assertTrue(match.missingRequired.isEmpty())
    }

    @Test
    fun `evaluate marks cocktail as ALMOST_THERE when missing 1 or 2 required ingredients`() {
        val campari = ingredient(2, "Campari", false)
        val c = cocktail(
            id = 2,
            name = "Negroni",
            items = listOf(
                CocktailIngredientItem(ingredient(1, "Gin", true), "1 oz"),
                CocktailIngredientItem(campari, "1 oz"),
                CocktailIngredientItem(ingredient(3, "Sweet Vermouth", true), "1 oz")
            )
        )

        val match = CocktailMatcher.evaluate(c)

        assertEquals(CocktailMatchStatus.ALMOST_THERE, match.status)
        assertEquals(1, match.missingCount)
        assertEquals(listOf(campari), match.missingRequired)
    }

    @Test
    fun `evaluate marks cocktail as MISSING_MORE when 3 or more required ingredients missing`() {
        val c = cocktail(
            id = 3,
            name = "Paper Plane",
            items = listOf(
                CocktailIngredientItem(ingredient(1, "Bourbon", true), "0.75 oz"),
                CocktailIngredientItem(ingredient(2, "Aperol", false), "0.75 oz"),
                CocktailIngredientItem(ingredient(3, "Amaro Nonino", false), "0.75 oz"),
                CocktailIngredientItem(ingredient(4, "Lemon Juice", false), "0.75 oz")
            )
        )

        val match = CocktailMatcher.evaluate(c)

        assertEquals(CocktailMatchStatus.MISSING_MORE, match.status)
        assertEquals(3, match.missingCount)
        assertEquals(1, match.onHandRequiredCount)
    }

    @Test
    fun `evaluateAll sorts ready cocktails before almost-there and missing-more`() {
        val ready = cocktail(
            id = 1,
            name = "Gimlet",
            items = listOf(
                CocktailIngredientItem(ingredient(1, "Gin", true), "2 oz"),
                CocktailIngredientItem(ingredient(2, "Lime Juice", true), "0.75 oz")
            )
        )
        val almost = cocktail(
            id = 2,
            name = "Negroni",
            items = listOf(
                CocktailIngredientItem(ingredient(1, "Gin", true), "1 oz"),
                CocktailIngredientItem(ingredient(3, "Campari", false), "1 oz")
            )
        )
        val missing = cocktail(
            id = 3,
            name = "Complex",
            items = listOf(
                CocktailIngredientItem(ingredient(4, "A", false), "1 oz"),
                CocktailIngredientItem(ingredient(5, "B", false), "1 oz"),
                CocktailIngredientItem(ingredient(6, "C", false), "1 oz")
            )
        )

        val sorted = CocktailMatcher.evaluateAll(listOf(missing, almost, ready))

        assertEquals(listOf("Gimlet", "Negroni", "Complex"), sorted.map { it.cocktail.name })
    }
}
