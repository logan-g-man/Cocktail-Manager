package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.data.transfer.BackupPayloadType
import com.example.cocktailmanager.data.transfer.CocktailBackupPayload
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.data.transfer.toDraft
import com.example.cocktailmanager.data.transfer.toExportItem
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.canmake.CanMakeViewModel
import com.example.cocktailmanager.ui.detail.CocktailDetailViewModel
import com.example.cocktailmanager.ui.editor.RecipeEditorViewModel
import com.example.cocktailmanager.ui.explore.ExploreFilter
import com.example.cocktailmanager.ui.explore.ExploreViewModel
import com.example.cocktailmanager.ui.mybar.MyBarViewModel
import com.example.cocktailmanager.ui.mybar.findSimilarIngredients
import com.example.cocktailmanager.ui.shopping.ShoppingViewModel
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

    @Test
    fun `recipe editor requires explicit creation for new base spirit`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Smoky Paloma")
        vm.onBaseSpiritChange("Mezcal")
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Lime Juice")
        vm.updateIngredientAmount(rowId, "1 oz")
        val stepId = vm.uiState.value.steps.first().rowId
        vm.updateStepText(stepId, "Shake with ice and strain.")

        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()

        assertNull(savedId)
        assertNotNull(vm.uiState.value.baseSpiritError)

        vm.createBaseSpirit()
        advanceUntilIdle()

        assertNull(vm.uiState.value.baseSpiritError)
        assertTrue(vm.uiState.value.knownSpirits.any { it.name == "Mezcal" && !it.isOnHand })

        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertEquals("Mezcal", saved?.baseSpirit)

        collectJob.cancel()
    }

    @Test
    fun `recipe editor requires explicit creation for new ingredient`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Elderflower Spritz")
        vm.onBaseSpiritChange("Gin")
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Elderflower Liqueur")
        vm.updateIngredientCategory(rowId, IngredientCategory.LIQUEURS)
        vm.updateIngredientAmount(rowId, "1 oz")
        val stepId = vm.uiState.value.steps.first().rowId
        vm.updateStepText(stepId, "Build over ice and stir.")

        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()

        assertNull(savedId)
        assertNotNull(vm.uiState.value.ingredientsError)
        assertTrue(rowId in vm.uiState.value.unmatchedIngredientRowIds)

        vm.createIngredient(rowId)
        advanceUntilIdle()

        assertNull(vm.uiState.value.ingredientsError)
        assertTrue(vm.uiState.value.unmatchedIngredientRowIds.isEmpty())
        assertTrue(
            vm.uiState.value.knownIngredients.any {
                it.name == "Elderflower Liqueur" &&
                    it.category == IngredientCategory.LIQUEURS &&
                    !it.isOnHand
            }
        )

        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertEquals(listOf("Elderflower Liqueur"), saved?.ingredients?.map { it.ingredient.name })

        collectJob.cancel()
    }

    @Test
    fun `recipe editor rejects non-spirit ingredient as base spirit`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Citrus Cooler")
        vm.onBaseSpiritChange("Lime Juice")
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Gin")
        vm.updateIngredientAmount(rowId, "2 oz")
        val stepId = vm.uiState.value.steps.first().rowId
        vm.updateStepText(stepId, "Stir over ice.")

        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()

        assertNull(savedId)
        assertNotNull(vm.uiState.value.baseSpiritError)

        collectJob.cancel()
    }

    @Test
    fun `my bar view model renames ingredient and syncs recipes and base spirits`() = runTest {
        repository.seedIfEmpty()
        val vm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        val gin = vm.uiState.value.allIngredients.first { it.name == "Gin" }
        var result: IngredientOperationResult? = null
        vm.renameIngredient(gin, "London Dry Gin", IngredientCategory.SPIRITS) { result = it }
        advanceUntilIdle()

        assertEquals(IngredientOperationResult.Success, result)
        assertTrue(vm.uiState.value.allIngredients.any { it.id == gin.id && it.name == "London Dry Gin" })

        val negroni = repository.getCocktail(
            repository.findCocktailIdByName("Negroni")
        )
        assertEquals("London Dry Gin", negroni?.baseSpirit)
        assertTrue(negroni?.ingredients?.any { it.ingredient.name == "London Dry Gin" } == true)

        // Attempting to rename to an already existing name returns DuplicateName
        val vodka = vm.uiState.value.allIngredients.first { it.name == "Vodka" }
        var dupResult: IngredientOperationResult? = null
        vm.renameIngredient(vodka, "London Dry Gin", IngredientCategory.SPIRITS) { dupResult = it }
        advanceUntilIdle()
        assertTrue(dupResult is IngredientOperationResult.DuplicateName)

        collectJob.cancel()
    }

    @Test
    fun `my bar view model deletes ingredient and updates affected recipes`() = runTest {
        repository.seedIfEmpty()
        val vm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        val mezcalId = repository.addIngredient("Mezcal", IngredientCategory.SPIRITS, isOnHand = false)
        val cocktailId = repository.saveCocktail(
            CocktailDraft(
                name = "Test Mezcal Drink",
                description = "",
                category = CocktailCategory.SOUR,
                baseSpirit = "Mezcal",
                glassware = GlasswareType.ROCKS,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(
                    CocktailIngredientDraft("Mezcal", IngredientCategory.SPIRITS, "2 oz"),
                    CocktailIngredientDraft("Lime Juice", IngredientCategory.JUICES_MIXERS, "1 oz")
                )
            )
        )
        advanceUntilIdle()

        val mezcal = vm.uiState.value.allIngredients.first { it.id == mezcalId }
        assertEquals(1, vm.uiState.value.recipeCountByIngredientId[mezcalId])

        vm.deleteIngredient(mezcal)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.allIngredients.none { it.id == mezcalId })
        val updatedCocktail = repository.getCocktail(cocktailId)
        assertEquals("Mixed", updatedCocktail?.baseSpirit)
        assertEquals(listOf("Lime Juice"), updatedCocktail?.ingredients?.map { it.ingredient.name })

        collectJob.cancel()
    }

    @Test
    fun `my bar view model merges duplicate ingredients and base spirits cleanly`() = runTest {
        repository.seedIfEmpty()
        val vm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        // Create typo duplicate "Lime Joice" marked on hand and used in a recipe
        val limeJoiceId = repository.addIngredient(
            "Lime Joice",
            IngredientCategory.JUICES_MIXERS,
            isOnHand = true
        )
        val customId = repository.saveCocktail(
            CocktailDraft(
                name = "Typo Gimlet",
                description = "",
                category = CocktailCategory.SOUR,
                baseSpirit = "Gin",
                glassware = GlasswareType.COUPE,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(
                    CocktailIngredientDraft("Gin", IngredientCategory.SPIRITS, "2 oz"),
                    CocktailIngredientDraft("Lime Joice", IngredientCategory.JUICES_MIXERS, "0.75 oz")
                )
            )
        )
        // Also create duplicate base spirit "Mezcall" and target "Mezcal"
        val mezcalId = repository.addIngredient("Mezcal", IngredientCategory.SPIRITS, isOnHand = false)
        val mezcallId = repository.addIngredient("Mezcall", IngredientCategory.SPIRITS, isOnHand = true)
        val mezcalCocktailId = repository.saveCocktail(
            CocktailDraft(
                name = "Smoky Margarita",
                description = "",
                category = CocktailCategory.SOUR,
                baseSpirit = "Mezcall",
                glassware = GlasswareType.ROCKS,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(
                    CocktailIngredientDraft("Mezcall", IngredientCategory.SPIRITS, "2 oz"),
                    CocktailIngredientDraft("Lime Juice", IngredientCategory.JUICES_MIXERS, "1 oz")
                )
            )
        )
        advanceUntilIdle()

        val all = vm.uiState.value.allIngredients
        val limeJoice = all.first { it.id == limeJoiceId }
        val limeJuice = all.first { it.name == "Lime Juice" }

        // Similarity helper should rank "Lime Juice" first for "Lime Joice"
        val suggestions = findSimilarIngredients(limeJoice, all)
        assertEquals("Lime Juice", suggestions.firstOrNull()?.name)

        var mergeResult: IngredientOperationResult? = null
        vm.mergeIngredients(limeJoice, limeJuice) { mergeResult = it }
        advanceUntilIdle()

        assertEquals(IngredientOperationResult.Success, mergeResult)
        assertTrue(vm.uiState.value.allIngredients.none { it.id == limeJoiceId })
        val mergedLimeJuice = vm.uiState.value.allIngredients.first { it.id == limeJuice.id }
        assertTrue("On-hand status should carry over from duplicate", mergedLimeJuice.isOnHand)

        val updatedGimlet = repository.getCocktail(customId)
        assertEquals(
            setOf("Gin", "Lime Juice"),
            updatedGimlet?.ingredients?.map { it.ingredient.name }?.toSet()
        )

        // Merge duplicate spirit "Mezcall" -> "Mezcal"
        val mezcal = vm.uiState.value.allIngredients.first { it.id == mezcalId }
        val mezcall = vm.uiState.value.allIngredients.first { it.id == mezcallId }
        vm.mergeIngredients(mezcall, mezcal)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.allIngredients.none { it.id == mezcallId })
        val updatedMezcalDrink = repository.getCocktail(mezcalCocktailId)
        assertEquals("Mezcal", updatedMezcalDrink?.baseSpirit)
        assertTrue(updatedMezcalDrink?.ingredients?.any { it.ingredient.id == mezcalId } == true)

        collectJob.cancel()
    }

    @Test
    fun `shopping view model builds deduplicated list excluding owned ingredients and updates on purchase`() = runTest {
        repository.seedIfEmpty()
        // User already owns Gin and Bourbon
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Bourbon", true)

        val vm = ShoppingViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.onHandIngredientCount)
        assertEquals(0, vm.uiState.value.totalItemsToBuy)

        // Select Negroni (needs Gin[owned], Campari, Sweet Vermouth; Orange Peel optional)
        // and Boulevardier (needs Bourbon[owned], Campari, Sweet Vermouth; Orange Peel optional)
        val negroniId = repository.findCocktailIdByName("Negroni")
        val boulevardierId = repository.findCocktailIdByName("Boulevardier")

        vm.toggleCocktailSelected(negroniId)
        advanceUntilIdle()

        // Boulevardier shares Campari & Sweet Vermouth and user already owns Bourbon -> 0 extra needed!
        val boulevardierRow = vm.uiState.value.cocktailItems.first { it.cocktail.id == boulevardierId }
        assertEquals(0, boulevardierRow.additionalMissingCount)

        vm.toggleCocktailSelected(boulevardierId)
        advanceUntilIdle()

        val itemsToBuy = vm.uiState.value.shoppingGroups.flatMap { it.items }
        val namesToBuy = itemsToBuy.map { it.ingredient.name }.toSet()
        // Should ONLY include Campari and Sweet Vermouth (NOT Gin, Bourbon, or optional Orange Peel)
        assertEquals(setOf("Campari", "Sweet Vermouth"), namesToBuy)
        val campariItem = itemsToBuy.first { it.ingredient.name == "Campari" }
        assertEquals(listOf("Boulevardier", "Negroni"), campariItem.neededForCocktails)

        // Including optional garnishes adds Orange Peel
        vm.onIncludeOptionalChange(true)
        advanceUntilIdle()
        val withOptionalNames = vm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .map { it.ingredient.name }
            .toSet()
        assertTrue("Orange Peel" in withOptionalNames)

        vm.onIncludeOptionalChange(false)
        advanceUntilIdle()

        // Checking Campari marks it checked and moves it to the bottom of its section without mutating My Bar yet
        vm.toggleItemChecked(campariItem.ingredient.id)
        advanceUntilIdle()

        val liqueursGroup = vm.uiState.value.shoppingGroups.first { it.category == IngredientCategory.LIQUEURS }
        assertEquals(listOf("Sweet Vermouth", "Campari"), liqueursGroup.items.map { it.ingredient.name })
        assertEquals(listOf(false, true), liqueursGroup.items.map { it.isChecked })
        assertEquals(1, vm.uiState.value.checkedItemsCount)
        assertEquals(2, vm.uiState.value.onHandIngredientCount)

        // Adding all checked ingredients moves only Campari into My Bar
        var addedCount = 0
        vm.addCheckedItemsToMyBar { addedCount = it }
        advanceUntilIdle()

        assertEquals(1, addedCount)
        assertEquals(0, vm.uiState.value.checkedItemsCount)
        val remainingNames = vm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .map { it.ingredient.name }
        assertEquals(listOf("Sweet Vermouth"), remainingNames)
        assertEquals(3, vm.uiState.value.onHandIngredientCount)

        collectJob.cancel()
    }

    @Test
    fun `cocktail detail checkboxes track local progress without changing my bar and missing badge toggles highlight`() = runTest {
        repository.seedIfEmpty()
        repository.markOnHandByName("Gin", true)

        val negroniId = repository.findCocktailIdByName("Negroni")
        val vm = CocktailDetailViewModel(negroniId, repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        val initialState = vm.uiState.value
        assertTrue("Checkboxes should start empty", initialState.usedIngredientIds.isEmpty())
        assertTrue(!initialState.highlightMissingIngredients)

        val campari = initialState.match!!.cocktail.ingredients.first { it.ingredient.name == "Campari" }.ingredient
        assertTrue(!campari.isOnHand)

        // Checking off Campari locally should NOT mark it on hand in My Bar
        vm.toggleIngredientUsed(campari.id)
        advanceUntilIdle()
        assertTrue(campari.id in vm.uiState.value.usedIngredientIds)
        val refreshedCampari = repository.getCocktail(negroniId)!!
            .ingredients.first { it.ingredient.id == campari.id }.ingredient
        assertTrue("Local check should not mutate My Bar", !refreshedCampari.isOnHand)

        // Tapping the missing badge toggles missing ingredient highlight
        vm.toggleHighlightMissingIngredients()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.highlightMissingIngredients)

        vm.toggleHighlightMissingIngredients()
        advanceUntilIdle()
        assertTrue(!vm.uiState.value.highlightMissingIngredients)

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

    fun findCocktailIdByName(name: String): Long =
        cocktailsFlow.value.first { it.name.equals(name, ignoreCase = true) }.id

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
        val normalized = normalizeIngredientName(name)
        val existing = ingredientsFlow.value.find { normalizeIngredientName(it.name) == normalized }
        if (existing != null) return existing.id
        val created = Ingredient(nextIngredientId++, name.trim(), category, isOnHand)
        ingredientsFlow.value = ingredientsFlow.value + created
        return created.id
    }

    override suspend fun renameIngredient(
        ingredientId: Long,
        newName: String,
        newCategory: IngredientCategory?
    ): IngredientOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return IngredientOperationResult.Invalid("Blank name")
        val current = ingredientsFlow.value.find { it.id == ingredientId }
            ?: return IngredientOperationResult.Invalid("Not found")
        val newNormalized = normalizeIngredientName(cleaned)
        val collision = ingredientsFlow.value.find {
            it.id != ingredientId && normalizeIngredientName(it.name) == newNormalized
        }
        if (collision != null) return IngredientOperationResult.DuplicateName(collision)

        val oldNormalized = normalizeIngredientName(current.name)
        val updatedCategory = newCategory ?: current.category
        ingredientsFlow.value = ingredientsFlow.value.map {
            if (it.id == ingredientId) it.copy(name = cleaned, category = updatedCategory) else it
        }
        cocktailsFlow.value = cocktailsFlow.value.map { cocktail ->
            val updatedBaseSpirit = if (normalizeIngredientName(cocktail.baseSpirit) == oldNormalized) {
                if (updatedCategory == IngredientCategory.SPIRITS) {
                    cleaned
                } else {
                    cocktail.ingredients
                        .firstOrNull {
                            it.ingredient.id != ingredientId &&
                                it.ingredient.category == IngredientCategory.SPIRITS
                        }?.ingredient?.name ?: "Mixed"
                }
            } else {
                cocktail.baseSpirit
            }
            cocktail.copy(baseSpirit = updatedBaseSpirit)
        }
        syncCocktailIngredients()
        return IngredientOperationResult.Success
    }

    override suspend fun deleteIngredient(ingredientId: Long) {
        val current = ingredientsFlow.value.find { it.id == ingredientId } ?: return
        val oldNormalized = normalizeIngredientName(current.name)
        ingredientsFlow.value = ingredientsFlow.value.filterNot { it.id == ingredientId }
        cocktailsFlow.value = cocktailsFlow.value.map { cocktail ->
            val remainingIngredients = cocktail.ingredients.filterNot { it.ingredient.id == ingredientId }
            val updatedBaseSpirit = if (normalizeIngredientName(cocktail.baseSpirit) == oldNormalized) {
                remainingIngredients
                    .firstOrNull { it.ingredient.category == IngredientCategory.SPIRITS }
                    ?.ingredient?.name ?: "Mixed"
            } else {
                cocktail.baseSpirit
            }
            cocktail.copy(baseSpirit = updatedBaseSpirit, ingredients = remainingIngredients)
        }
    }

    override suspend fun mergeIngredients(
        sourceIngredientId: Long,
        targetIngredientId: Long
    ): IngredientOperationResult {
        if (sourceIngredientId == targetIngredientId) {
            return IngredientOperationResult.Invalid("Same ingredient")
        }
        val source = ingredientsFlow.value.find { it.id == sourceIngredientId }
            ?: return IngredientOperationResult.Invalid("Source not found")
        val target = ingredientsFlow.value.find { it.id == targetIngredientId }
            ?: return IngredientOperationResult.Invalid("Target not found")

        val updatedTarget = target.copy(isOnHand = target.isOnHand || source.isOnHand)
        ingredientsFlow.value = ingredientsFlow.value
            .filterNot { it.id == source.id }
            .map { if (it.id == updatedTarget.id) updatedTarget else it }

        val sourceNormalized = normalizeIngredientName(source.name)
        cocktailsFlow.value = cocktailsFlow.value.map { cocktail ->
            val hasSource = cocktail.ingredients.any { it.ingredient.id == source.id }
            val hasTarget = cocktail.ingredients.any { it.ingredient.id == target.id }
            val updatedItems = when {
                hasSource && !hasTarget -> cocktail.ingredients.map { item ->
                    if (item.ingredient.id == source.id) item.copy(ingredient = updatedTarget) else item
                }
                hasSource && hasTarget -> {
                    val sourceItem = cocktail.ingredients.first { it.ingredient.id == source.id }
                    cocktail.ingredients
                        .filterNot { it.ingredient.id == source.id }
                        .map { item ->
                            if (item.ingredient.id == target.id) {
                                item.copy(
                                    ingredient = updatedTarget,
                                    amount = item.amount.ifBlank { sourceItem.amount },
                                    isOptional = item.isOptional && sourceItem.isOptional
                                )
                            } else {
                                item
                            }
                        }
                }
                else -> cocktail.ingredients
            }
            val updatedBaseSpirit = if (normalizeIngredientName(cocktail.baseSpirit) == sourceNormalized) {
                if (updatedTarget.category == IngredientCategory.SPIRITS) {
                    updatedTarget.name
                } else {
                    updatedItems
                        .firstOrNull { it.ingredient.category == IngredientCategory.SPIRITS }
                        ?.ingredient?.name ?: "Mixed"
                }
            } else {
                cocktail.baseSpirit
            }
            cocktail.copy(baseSpirit = updatedBaseSpirit, ingredients = updatedItems)
        }
        syncCocktailIngredients()
        return IngredientOperationResult.Success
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

    override suspend fun exportFullBackup(): CocktailBackupPayload {
        return CocktailBackupPayload(
            schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
            type = BackupPayloadType.BACKUP,
            exportedAt = 0L,
            recipes = cocktailsFlow.value
                .sortedBy { it.name.lowercase() }
                .map { it.toExportItem(includeFavorite = true) },
            barIngredients = ingredientsFlow.value
                .sortedBy { it.name.lowercase() }
                .map { it.toExportItem() }
        )
    }

    override suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview {
        val existingNames = cocktailsFlow.value.map { it.name.trim().lowercase() }.toSet()
        var newCount = 0
        var matchingCount = 0
        val seen = mutableSetOf<String>()
        payload.recipes.forEach { recipe ->
            val key = recipe.name.trim().lowercase()
            if (key.isEmpty() || !seen.add(key)) return@forEach
            if (key in existingNames) matchingCount++ else newCount++
        }
        return ImportPreview(
            payload = payload,
            newRecipeCount = newCount,
            matchingRecipeCount = matchingCount,
            totalInventoryCount = payload.barIngredients.size,
            onHandInventoryCount = payload.barIngredients.count { it.isOnHand }
        )
    }

    override suspend fun importBackup(
        payload: CocktailBackupPayload,
        mode: ImportMode
    ): ImportResult {
        var added = 0
        var updated = 0
        var inventoryRestored = 0
        var onHandRestored = 0
        var singleId: Long? = null
        val isFullBackup = payload.type == BackupPayloadType.BACKUP

        when (mode) {
            ImportMode.REPLACE_ALL -> {
                cocktailsFlow.value = emptyList()
                ingredientsFlow.value = emptyList()
                payload.barIngredients.forEach { item ->
                    val id = addIngredient(item.name, item.category, item.isOnHand)
                    setIngredientOnHand(id, item.isOnHand)
                    inventoryRestored++
                    if (item.isOnHand) onHandRestored++
                }
                payload.recipes.forEach { recipe ->
                    val id = saveCocktail(
                        recipe.toDraft(
                            existingId = null,
                            isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                            isCustomOverride = if (isFullBackup) recipe.isCustom else true
                        )
                    )
                    added++
                    if (payload.recipes.size == 1) singleId = id
                }
            }

            ImportMode.MERGE_UPDATE -> {
                payload.barIngredients.forEach { item ->
                    val normalized = normalizeIngredientName(item.name)
                    val existing = ingredientsFlow.value.find {
                        normalizeIngredientName(it.name) == normalized
                    }
                    if (existing != null) {
                        ingredientsFlow.value = ingredientsFlow.value.map {
                            if (it.id == existing.id) {
                                it.copy(category = item.category, isOnHand = item.isOnHand)
                            } else {
                                it
                            }
                        }
                    } else {
                        addIngredient(item.name, item.category, item.isOnHand)
                    }
                    inventoryRestored++
                    if (item.isOnHand) onHandRestored++
                }
                syncCocktailIngredients()

                payload.recipes.forEach { recipe ->
                    val existing = cocktailsFlow.value.find {
                        it.name.trim().equals(recipe.name.trim(), ignoreCase = true)
                    }
                    val id = if (existing != null) {
                        updated++
                        saveCocktail(
                            recipe.toDraft(
                                existingId = existing.id,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else existing.isFavorite,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else existing.isCustom
                            )
                        )
                    } else {
                        added++
                        saveCocktail(
                            recipe.toDraft(
                                existingId = null,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else true
                            )
                        )
                    }
                    if (payload.recipes.size == 1) singleId = id
                }
            }

            ImportMode.IMPORT_AS_COPY -> {
                payload.barIngredients.forEach { item ->
                    val normalized = normalizeIngredientName(item.name)
                    val exists = ingredientsFlow.value.any {
                        normalizeIngredientName(it.name) == normalized
                    }
                    if (!exists) {
                        addIngredient(item.name, item.category, item.isOnHand)
                        inventoryRestored++
                        if (item.isOnHand) onHandRestored++
                    }
                }
                val existingNames = cocktailsFlow.value
                    .map { it.name.trim().lowercase() }
                    .toMutableSet()
                payload.recipes.forEach { recipe ->
                    val base = recipe.name.trim()
                    var candidate = base
                    var suffix = 1
                    while (candidate.lowercase() in existingNames) {
                        candidate = if (suffix == 1) "$base (Imported)" else "$base (Imported $suffix)"
                        suffix++
                    }
                    existingNames.add(candidate.lowercase())
                    val id = saveCocktail(
                        recipe.toDraft(
                            existingId = null,
                            overrideName = candidate,
                            isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                            isCustomOverride = true
                        )
                    )
                    added++
                    if (payload.recipes.size == 1) singleId = id
                }
            }
        }
        return ImportResult(added, updated, inventoryRestored, onHandRestored, singleId)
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
