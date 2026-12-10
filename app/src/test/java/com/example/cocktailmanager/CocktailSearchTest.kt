package com.example.cocktailmanager

import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.CocktailSearchEvaluation
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CocktailSearchTest {

    private fun ingredient(
        id: Long,
        name: String,
        category: IngredientCategory = IngredientCategory.SPIRITS,
        isOnHand: Boolean = false
    ) = Ingredient(id = id, name = name, category = category, isOnHand = isOnHand)

    private fun cocktail(
        id: Long,
        name: String,
        description: String = "",
        baseSpirit: String = "Gin",
        category: CocktailCategory = CocktailCategory.CLASSIC,
        ingredients: List<Ingredient> = emptyList()
    ) = Cocktail(
        id = id,
        name = name,
        description = description,
        category = category,
        baseSpirit = baseSpirit,
        glassware = GlasswareType.COUPE,
        garnish = "",
        instructions = emptyList(),
        isFavorite = false,
        isCustom = false,
        ingredients = ingredients.mapIndexed { idx, ing ->
            CocktailIngredientItem(ingredient = ing, amount = "1 oz", sortOrder = idx)
        }
    )

    @Test
    fun `description text is excluded from search so searching test only matches structured fields`() {
        val angelFace = cocktail(
            id = 1,
            name = "Angel Face",
            description = "Follows the first testimonies (1942).",
            baseSpirit = "Gin",
            ingredients = listOf(ingredient(1, "Gin"))
        )
        val gimlet = cocktail(
            id = 2,
            name = "Gimlet",
            description = "First attested in 1928 and one of the greatest classics.",
            baseSpirit = "Gin",
            ingredients = listOf(ingredient(1, "Gin"), ingredient(2, "Lime Juice", IngredientCategory.JUICES_MIXERS))
        )
        val customTest = cocktail(
            id = 3,
            name = "test",
            description = "My experimental drink",
            baseSpirit = "Vodka",
            ingredients = listOf(ingredient(3, "Vodka"))
        )

        assertNull(CocktailSearchEngine.evaluateCocktail(angelFace, "test"))
        assertNull(CocktailSearchEngine.evaluateCocktail(gimlet, "test"))

        val testEval = CocktailSearchEngine.evaluateCocktail(customTest, "test")
        assertNotNull(testEval)
        assertEquals(0, testEval!!.score)
        assertTrue(testEval.matchedIngredients.isEmpty())
    }

    @Test
    fun `relevance ranking orders exact name then prefix then word match then spirit then ingredient then style`() {
        val gin = ingredient(1, "Gin")
        val gingerBeer = ingredient(2, "Ginger Beer", IngredientCategory.JUICES_MIXERS)
        val lime = ingredient(3, "Lime Juice", IngredientCategory.JUICES_MIXERS)

        val candidates = listOf(
            cocktail(1, "Ginger Rogers", baseSpirit = "Vodka", ingredients = listOf(gingerBeer)),
            cocktail(2, "Ramos Gin Fizz", baseSpirit = "Gin", ingredients = listOf(gin)),
            cocktail(3, "Gin & Tonic", baseSpirit = "Gin", ingredients = listOf(gin)),
            cocktail(4, "Gin", baseSpirit = "Gin", ingredients = listOf(gin)),
            cocktail(5, "Negroni", baseSpirit = "Gin", ingredients = listOf(gin)),
            cocktail(6, "Moscow Mule", baseSpirit = "Vodka", ingredients = listOf(gingerBeer, lime))
        )

        val rankedNames = candidates
            .mapNotNull { c -> CocktailSearchEngine.evaluateCocktail(c, "gin")?.let { c to it } }
            .sortedWith(
                compareBy<Pair<Cocktail, CocktailSearchEvaluation>> { it.second.score }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first.name }

        assertEquals(
            listOf(
                "Gin",
                "Gin & Tonic",
                "Ramos Gin Fizz",
                "Ginger Rogers",
                "Negroni",
                "Moscow Mule"
            ),
            rankedNames
        )
    }

    @Test
    fun `ingredient matches report matched ingredients only when hidden from visible card fields`() {
        val campari = ingredient(1, "Campari", IngredientCategory.LIQUEURS)
        val gin = ingredient(2, "Gin", IngredientCategory.SPIRITS)

        val negroni = cocktail(
            id = 1,
            name = "Negroni",
            baseSpirit = "Gin",
            category = CocktailCategory.SPIRIT_FORWARD,
            ingredients = listOf(gin, campari)
        )
        val campariSpritz = cocktail(
            id = 2,
            name = "Campari Spritz",
            baseSpirit = "Campari",
            category = CocktailCategory.SPRITZ,
            ingredients = listOf(campari)
        )

        // Searching "Campari" on Negroni matched via hidden ingredient -> reports ["Campari"]
        val negroniEval = CocktailSearchEngine.evaluateCocktail(negroni, "Campari")
        assertNotNull(negroniEval)
        assertEquals(listOf("Campari"), negroniEval!!.matchedIngredients)

        // Searching "Campari" on Campari Spritz matched via title -> no redundant badge
        val spritzEval = CocktailSearchEngine.evaluateCocktail(campariSpritz, "Campari")
        assertNotNull(spritzEval)
        assertTrue(spritzEval!!.matchedIngredients.isEmpty())

        // Searching "Gin" on Negroni matched visible baseSpirit -> no redundant badge
        val ginEval = CocktailSearchEngine.evaluateCocktail(negroni, "Gin")
        assertNotNull(ginEval)
        assertTrue(ginEval!!.matchedIngredients.isEmpty())

        // Cross-field search "gin campari" on Negroni -> gin is visible, campari is hidden
        val multiEval = CocktailSearchEngine.evaluateCocktail(negroni, "gin campari")
        assertNotNull(multiEval)
        assertEquals(listOf("Campari"), multiEval!!.matchedIngredients)
    }

    @Test
    fun `normalization folds diacritics apostrophes and hyphens`() {
        val beesKnees = cocktail(
            id = 1,
            name = "Bee\u2019s Knees",
            baseSpirit = "Gin",
            ingredients = listOf(ingredient(1, "Gin"))
        )
        val oldFashioned = cocktail(
            id = 2,
            name = "Benton\u2019s Old-Fashioned",
            baseSpirit = "Bourbon",
            ingredients = listOf(ingredient(2, "Dry Cura\u00E7ao", IngredientCategory.LIQUEURS))
        )
        val cremeDeMenthe = ingredient(3, "Cr\u00E8me de Menthe", IngredientCategory.LIQUEURS)

        assertNotNull(CocktailSearchEngine.evaluateCocktail(beesKnees, "bees knees"))
        assertEquals(0, CocktailSearchEngine.evaluateCocktail(beesKnees, "bees knees")!!.score)

        assertNotNull(CocktailSearchEngine.evaluateCocktail(oldFashioned, "old fashioned"))
        val curacaoEval = CocktailSearchEngine.evaluateCocktail(oldFashioned, "curacao")
        assertNotNull(curacaoEval)
        assertEquals(listOf("Dry Cura\u00E7ao"), curacaoEval!!.matchedIngredients)

        assertNotNull(CocktailSearchEngine.evaluateIngredient(cremeDeMenthe, "creme"))
    }

    @Test
    fun `short three-letter query like ice does not falsely match Juice ingredients`() {
        val limeJuice = ingredient(1, "Lime Juice", IngredientCategory.JUICES_MIXERS)
        val daiquiri = cocktail(
            id = 1,
            name = "Daiquiri",
            baseSpirit = "Rum",
            category = CocktailCategory.SOUR,
            ingredients = listOf(ingredient(2, "Rum"), limeJuice)
        )

        assertNull(CocktailSearchEngine.evaluateCocktail(daiquiri, "ice"))
    }

    @Test
    fun `multi-token query matches across spirit style and ingredients`() {
        val rum = ingredient(1, "Rum", IngredientCategory.SPIRITS)
        val lime = ingredient(2, "Lime Juice", IngredientCategory.JUICES_MIXERS)
        val daiquiri = cocktail(
            id = 1,
            name = "Daiquiri",
            baseSpirit = "Rum",
            category = CocktailCategory.SOUR,
            ingredients = listOf(rum, lime)
        )
        val mojito = cocktail(
            id = 2,
            name = "Mojito",
            baseSpirit = "Rum",
            category = CocktailCategory.REFRESHING,
            ingredients = listOf(rum, lime)
        )

        val daiquiriEval = CocktailSearchEngine.evaluateCocktail(daiquiri, "rum sour")
        assertNotNull(daiquiriEval)
        assertTrue(daiquiriEval!!.matchedIngredients.isEmpty())
        assertNull(CocktailSearchEngine.evaluateCocktail(mojito, "rum sour"))

        val rumLimeEval = CocktailSearchEngine.evaluateCocktail(daiquiri, "rum lime")
        assertNotNull(rumLimeEval)
        assertEquals(listOf("Lime Juice"), rumLimeEval!!.matchedIngredients)
    }

    @Test
    fun `punctuation-only query returns no match`() {
        val negroni = cocktail(id = 1, name = "Negroni")
        assertNull(CocktailSearchEngine.evaluateCocktail(negroni, "!!!"))
        assertNull(CocktailSearchEngine.evaluateText("Gin", "---"))
    }
}
