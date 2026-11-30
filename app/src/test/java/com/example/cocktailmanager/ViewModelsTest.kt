package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.canmake.CanMakeViewModel
import com.example.cocktailmanager.ui.editor.RecipeEditorViewModel
import com.example.cocktailmanager.ui.explore.ExploreFilter
import com.example.cocktailmanager.ui.explore.ExploreViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeCocktailRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeCocktailRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `explore view model allows browsing all seed recipes without selecting ingredients`() = runTest {
        repository.seedIfEmpty()
        val vm = ExploreViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(SeedData.initialRecipes.size, state.matches.size)
        assertEquals(0, state.onHandIngredientCount)

        vm.onSearchQueryChange("Espresso")
        advanceUntilIdle()
        assertEquals(listOf("Espresso Martini"), vm.uiState.value.matches.map { it.cocktail.name })

        vm.onSearchQueryChange("Campari")
        advanceUntilIdle()
        assertEquals(
            setOf("Boulevardier", "Negroni"),
            vm.uiState.value.matches.map { it.cocktail.name }.toSet()
        )

        vm.onSearchQueryChange("")
        vm.onFilterSelected(ExploreFilter.Spirit("Tequila"))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.matches.all { it.cocktail.baseSpirit.equals("Tequila", ignoreCase = true) })
        assertTrue(vm.uiState.value.matches.isNotEmpty())

        collectJob.cancel()
    }

    @Test
    fun `can make view model surfaces cocktails matching on-hand ingredients`() = runTest {
        repository.seedIfEmpty()
        val vm = CanMakeViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()
        assertTrue(vm.uiState.value.readyToMake.isEmpty())

        // Stock Gin, Lime Juice, Simple Syrup -> should unlock Gimlet
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Lime Juice", true)
        repository.markOnHandByName("Simple Syrup", true)
        advanceUntilIdle()

        val readyNames = vm.uiState.value.readyToMake.map { it.cocktail.name }
        assertTrue("Expected Gimlet to be ready, got $readyNames", "Gimlet" in readyNames)

        collectJob.cancel()
    }

    @Test
    fun `seed data includes imported recipes and matches them when stocked`() = runTest {
        repository.seedIfEmpty()
        val vm = CanMakeViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()
        val allSeedNames = SeedData.initialRecipes.map { it.name }.toSet()
        assertTrue("White Russian" in allSeedNames)
        assertTrue("Screwdriver" in allSeedNames)
        assertTrue("Mimi" in allSeedNames)
        assertTrue("Ocean Breeze" in allSeedNames)

        // Stock Vodka and Orange Juice -> should unlock Screwdriver
        repository.markOnHandByName("Vodka", true)
        repository.markOnHandByName("Orange Juice", true)
        advanceUntilIdle()

        val readyNames = vm.uiState.value.readyToMake.map { it.cocktail.name }
        assertTrue("Expected Screwdriver to be ready, got $readyNames", "Screwdriver" in readyNames)

        collectJob.cancel()
    }

    @Test
    fun `recipe editor validates required fields and saves new cocktail`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()
        assertNull(savedId)
        assertNotNull(vm.uiState.value.nameError)
        assertNotNull(vm.uiState.value.ingredientsError)
        assertNotNull(vm.uiState.value.instructionsError)

        vm.onNameChange("Golden Hour")
        vm.onBaseSpiritChange("Gin")
        vm.onIconColorChange(DrinkColor.BLUE)
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Gin")
        vm.updateIngredientAmount(rowId, "2 oz")
        val stepId = vm.uiState.value.steps.first().rowId
        vm.updateStepText(stepId, "Stir over ice and strain.")

        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertNotNull(saved)
        assertEquals("Golden Hour", saved?.name)
        assertEquals(DrinkColor.BLUE, saved?.iconColor)
        assertEquals(1, saved?.ingredients?.size)

        collectJob.cancel()
    }
}

private class FakeCocktailRepository : CocktailRepository {
    private var nextIngredientId = 1L
    private var nextCocktailId = 1L

    private val ingredientsFlow = MutableStateFlow<List<Ingredient>>(emptyList())
    private val cocktailsFlow = MutableStateFlow<List<Cocktail>>(emptyList())

    override fun observeAllCocktails(): Flow<List<Cocktail>> = cocktailsFlow

    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> =
        cocktailsFlow.map { list -> list.find { it.id == cocktailId } }

    override fun observeAllIngredients(): Flow<List<Ingredient>> = ingredientsFlow

    override suspend fun getCocktail(cocktailId: Long): Cocktail? =
        cocktailsFlow.value.find { it.id == cocktailId }

    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) {
        cocktailsFlow.value = cocktailsFlow.value.map {
            if (it.id == cocktailId) it.copy(isFavorite = isFavorite) else it
        }
    }

    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) {
        ingredientsFlow.value = ingredientsFlow.value.map {
            if (it.id == ingredientId) it.copy(isOnHand = isOnHand) else it
        }
        syncCocktailIngredients()
    }

    suspend fun markOnHandByName(name: String, onHand: Boolean) {
        val ing = ingredientsFlow.value.first { it.name.equals(name, ignoreCase = true) }
        setIngredientOnHand(ing.id, onHand)
    }

    override suspend fun clearAllOnHandIngredients() {
        ingredientsFlow.value = ingredientsFlow.value.map { it.copy(isOnHand = false) }
        syncCocktailIngredients()
    }

    override suspend fun addIngredient(
        name: String,
        category: IngredientCategory,
        isOnHand: Boolean
    ): Long {
        val existing = ingredientsFlow.value.find { it.name.equals(name.trim(), ignoreCase = true) }
        if (existing != null) return existing.id
        val created = Ingredient(nextIngredientId++, name.trim(), category, isOnHand)
        ingredientsFlow.value = ingredientsFlow.value + created
        return created.id
    }

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        val id = draft.id ?: nextCocktailId++
        val items = draft.ingredients.mapIndexed { idx, ingDraft ->
            val ingId = addIngredient(ingDraft.ingredientName, ingDraft.ingredientCategory, false)
            val ing = ingredientsFlow.value.first { it.id == ingId }
            CocktailIngredientItem(ing, ingDraft.amount, ingDraft.isOptional, idx)
        }
        val cocktail = Cocktail(
            id = id,
            name = draft.name,
            description = draft.description,
            category = draft.category,
            baseSpirit = draft.baseSpirit,
            glassware = draft.glassware,
            iconColor = draft.iconColor,
            garnish = draft.garnish,
            instructions = draft.instructions,
            isFavorite = draft.isFavorite,
            isCustom = draft.isCustom,
            ingredients = items
        )
        val remaining = cocktailsFlow.value.filterNot { it.id == id }
        cocktailsFlow.value = (remaining + cocktail).sortedBy { it.name.lowercase() }
        return id
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        cocktailsFlow.value = cocktailsFlow.value.filterNot { it.id == cocktailId }
    }

    override suspend fun seedIfEmpty() {
        if (cocktailsFlow.value.isNotEmpty()) return
        SeedData.initialRecipes.forEach { saveCocktail(it) }
    }

    private fun syncCocktailIngredients() {
        val byId = ingredientsFlow.value.associateBy { it.id }
        cocktailsFlow.value = cocktailsFlow.value.map { c ->
            c.copy(
                ingredients = c.ingredients.map { item ->
                    item.copy(ingredient = byId[item.ingredient.id] ?: item.ingredient)
                }
            )
        }
    }
}
