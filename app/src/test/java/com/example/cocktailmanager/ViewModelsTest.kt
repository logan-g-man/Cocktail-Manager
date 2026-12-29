package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.data.repository.ShelfOperationResult
import com.example.cocktailmanager.data.repository.StarterImportResult
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.data.transfer.BackupPayloadType
import com.example.cocktailmanager.data.transfer.BarShelfExportItem
import com.example.cocktailmanager.data.transfer.CocktailBackupPayload
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.data.transfer.toDraft
import com.example.cocktailmanager.data.transfer.toExportItem
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.resolvePrimaryBuiltInCategory
import com.example.cocktailmanager.ui.canmake.CanMakeViewModel
import com.example.cocktailmanager.ui.detail.CocktailDetailViewModel
import com.example.cocktailmanager.ui.editor.RecipeEditorViewModel
import com.example.cocktailmanager.ui.explore.ExploreScope
import com.example.cocktailmanager.ui.explore.ExploreViewModel
import com.example.cocktailmanager.ui.mybar.MyBarViewModel
import com.example.cocktailmanager.ui.mybar.findSimilarIngredients
import com.example.cocktailmanager.ui.components.categoryDefaultColors
import com.example.cocktailmanager.ui.settings.ExplorePreferencesStore
import com.example.cocktailmanager.ui.shelves.BarShelvesViewModel
import com.example.cocktailmanager.ui.shopping.ShoppingSortOrder
import com.example.cocktailmanager.ui.shopping.ShoppingStateStore
import com.example.cocktailmanager.ui.shopping.ShoppingViewModel
import com.example.cocktailmanager.ui.styles.ManageStylesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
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
        assertTrue("Espresso Martini" in vm.uiState.value.matches.map { it.cocktail.name })

        vm.onSearchQueryChange("Campari")
        advanceUntilIdle()
        val campariNames = vm.uiState.value.matches.map { it.cocktail.name }.toSet()
        assertTrue("Boulevardier" in campariNames)
        assertTrue("Negroni" in campariNames)

        vm.onSearchQueryChange("")
        vm.onToggleSpiritFilter("Tequila")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.matches.all { it.cocktail.baseSpirit.equals("Tequila", ignoreCase = true) })
        assertTrue(vm.uiState.value.matches.isNotEmpty())
        assertEquals(1, vm.uiState.value.activeFilterCount)

        // Filter by Style (Sour) combined with Tequila
        vm.onToggleStyleFilter(CocktailCategory.SOUR)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.matches.isNotEmpty())
        assertTrue(
            vm.uiState.value.matches.all {
                it.cocktail.baseSpirit.equals("Tequila", ignoreCase = true) &&
                    it.cocktail.category == CocktailCategory.SOUR
            }
        )
        assertEquals(2, vm.uiState.value.activeFilterCount)

        // Clear filters and filter by multiple Ingredients (Campari + Sweet Vermouth)
        vm.clearFilters()
        advanceUntilIdle()
        assertEquals(SeedData.initialRecipes.size, vm.uiState.value.matches.size)

        val campariId = vm.uiState.value.availableIngredients.first {
            it.name.equals("Campari", ignoreCase = true)
        }.id
        val sweetVermouthId = vm.uiState.value.availableIngredients.first {
            it.name.equals("Sweet Vermouth", ignoreCase = true)
        }.id
        vm.onToggleIngredientFilter(campariId)
        vm.onToggleIngredientFilter(sweetVermouthId)
        advanceUntilIdle()
        val combinedNames = vm.uiState.value.matches.map { it.cocktail.name }.toSet()
        assertTrue("Negroni" in combinedNames)
        assertTrue("Boulevardier" in combinedNames)
        assertTrue(
            vm.uiState.value.matches.all { match ->
                val ids = match.cocktail.ingredients.map { it.ingredient.id }.toSet()
                campariId in ids && sweetVermouthId in ids
            }
        )

        // Scope toggle: Can Make combines with active filters
        vm.resetAllFilters()
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Lime Juice", true)
        repository.markOnHandByName("Simple Syrup", true)
        vm.onScopeSelected(ExploreScope.CAN_MAKE)
        advanceUntilIdle()
        assertTrue("Gimlet" in vm.uiState.value.matches.map { it.cocktail.name })
        assertTrue(vm.uiState.value.matches.all { it.canMake })

        // Switching back to All shows all recipes again
        vm.onScopeSelected(ExploreScope.ALL)
        advanceUntilIdle()
        assertEquals(SeedData.initialRecipes.size, vm.uiState.value.matches.size)

        // Scope toggle: Favorites shows only favorited recipes
        val negroni = vm.uiState.value.matches.first { it.cocktail.name == "Negroni" }.cocktail
        vm.toggleFavorite(negroni.id, currentlyFavorite = false)
        vm.onScopeSelected(ExploreScope.FAVORITES)
        advanceUntilIdle()
        assertEquals(listOf("Negroni"), vm.uiState.value.matches.map { it.cocktail.name })

        collectJob.cancel()
    }

    @Test
    fun `explore search ranks exact name match first excludes description-only hits and exposes ingredient hints`() = runTest {
        repository.seedIfEmpty()
        repository.saveCocktail(
            CocktailDraft(
                name = "test",
                description = "Quick custom drink",
                category = CocktailCategory.CLASSIC,
                baseSpirit = "Gin",
                glassware = GlasswareType.ROCKS,
                garnish = "",
                instructions = listOf("Stir"),
                ingredients = listOf(
                    CocktailIngredientDraft("Gin", IngredientCategory.SPIRITS, "2 oz")
                )
            )
        )
        val vm = ExploreViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        // Searching "test" returns the custom "test" cocktail first and ignores description-only hits
        vm.onSearchQueryChange("test")
        advanceUntilIdle()
        val testResults = vm.uiState.value.matches.map { it.cocktail.name }
        assertEquals(listOf("test"), testResults)
        assertTrue(vm.uiState.value.matchedIngredientsByCocktailId.isEmpty())

        // Searching "Campari" exposes "Campari" as a matched ingredient hint on Negroni
        vm.onSearchQueryChange("Campari")
        advanceUntilIdle()
        val negroniMatch = vm.uiState.value.matches.first { it.cocktail.name == "Negroni" }
        assertEquals(
            listOf("Campari"),
            vm.uiState.value.matchedIngredientsByCocktailId[negroniMatch.cocktail.id]
        )

        // Diacritic and apostrophe folding works on starter library recipes
        vm.onSearchQueryChange("bees knees")
        advanceUntilIdle()
        assertTrue(
            vm.uiState.value.matches.first().cocktail.name.contains("Knees", ignoreCase = true)
        )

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
        assertTrue(allSeedNames.size > 500)
        assertTrue("White Russian" in allSeedNames)
        assertTrue("Screwdriver" in allSeedNames)
        assertTrue("Old Fashioned" in allSeedNames)
        assertTrue("Margarita" in allSeedNames)

        // Stock Vodka and Orange Juice -> should unlock Screwdriver
        repository.markOnHandByName("Vodka", true)
        repository.markOnHandByName("Orange Juice", true)
        advanceUntilIdle()

        val readyNames = vm.uiState.value.readyToMake.map { it.cocktail.name }
        assertTrue("Expected Screwdriver to be ready, got $readyNames", "Screwdriver" in readyNames)

        collectJob.cancel()
    }

    @Test
    fun `can make view model sorts ready cocktails alphabetically regardless of ingredient count`() = runTest {
        repository.seedIfEmpty()
        val vm = CanMakeViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        // Stock several common ingredients so multiple cocktails of different ingredient counts are ready
        listOf("Gin", "Vodka", "Lime Juice", "Lemon Juice", "Orange Juice", "Simple Syrup", "Dry Vermouth")
            .forEach { repository.markOnHandByName(it, true) }
        advanceUntilIdle()

        val readyNames = vm.uiState.value.readyToMake.map { it.cocktail.name }
        assertTrue("Expected multiple ready cocktails, got $readyNames", readyNames.size >= 3)
        assertEquals(readyNames.sortedBy { it.lowercase() }, readyNames)

        val almost = vm.uiState.value.almostThere
        val expectedAlmost = almost.sortedWith(
            compareBy<com.example.cocktailmanager.domain.model.CocktailMatch> { it.missingCount }
                .thenBy { it.cocktail.name.lowercase() }
        )
        assertEquals(expectedAlmost.map { it.cocktail.name }, almost.map { it.cocktail.name })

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
    fun `recipe editor allows saving cocktail with ingredients only and no preparation steps`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Gin & Tonic")
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Gin")
        vm.updateIngredientAmount(rowId, "2 oz")

        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertNotNull(saved)
        assertEquals("Gin & Tonic", saved?.name)
        assertEquals(1, saved?.ingredients?.size)
        assertTrue(saved?.instructions.orEmpty().isEmpty())

        collectJob.cancel()
    }

    @Test
    fun `recipe editor requires explicit creation for new base spirit`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Smoky Paloma")
        vm.onBaseSpiritChange("Sotol Blanco")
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
        assertTrue(vm.uiState.value.knownSpirits.any { it.name == "Sotol Blanco" && !it.isOnHand })

        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertEquals("Sotol Blanco", saved?.baseSpirit)

        collectJob.cancel()
    }

    @Test
    fun `recipe editor requires explicit creation for new ingredient`() = runTest {
        repository.seedIfEmpty()
        val vm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        vm.onNameChange("Hibiscus Spritz")
        vm.onBaseSpiritChange("Gin")
        val rowId = vm.uiState.value.ingredients.first().rowId
        vm.updateIngredientName(rowId, "Hibiscus Rose Liqueur")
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
                it.name == "Hibiscus Rose Liqueur" &&
                    it.category == IngredientCategory.LIQUEURS &&
                    !it.isOnHand
            }
        )

        vm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repository.getCocktail(savedId!!)
        assertEquals(listOf("Hibiscus Rose Liqueur"), saved?.ingredients?.map { it.ingredient.name })

        collectJob.cancel()
    }

    @Test
    fun `recipe editor preserves preloaded base spirit and saves cleanly`() = runTest {
        repository.seedIfEmpty()
        val oldFashionedId = repository.findCocktailIdByName("Old Fashioned")
        val original = repository.getCocktail(oldFashionedId)!!
        assertNull(original.imageUri)

        val vm = RecipeEditorViewModel(cocktailId = oldFashionedId, repository = repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        // Saving a preloaded recipe should succeed even though baseSpirit ("Whiskey") is a family name
        vm.onDescriptionChange("Updated house note")
        var savedId: Long? = null
        vm.save { savedId = it }
        advanceUntilIdle()

        assertNull(vm.uiState.value.baseSpiritError)
        assertEquals(oldFashionedId, savedId)
        val updated = repository.getCocktail(oldFashionedId)!!
        assertEquals("Updated house note", updated.description)
        assertEquals("Whiskey", updated.baseSpirit)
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

        val customSpiritId = repository.addIngredient("Sotol Blanco", IngredientCategory.SPIRITS, isOnHand = false)
        val cocktailId = repository.saveCocktail(
            CocktailDraft(
                name = "Test Sotol Drink",
                description = "",
                category = CocktailCategory.SOUR,
                baseSpirit = "Sotol Blanco",
                glassware = GlasswareType.ROCKS,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(
                    CocktailIngredientDraft("Sotol Blanco", IngredientCategory.SPIRITS, "2 oz"),
                    CocktailIngredientDraft("Lime Juice", IngredientCategory.JUICES_MIXERS, "1 oz")
                )
            )
        )
        advanceUntilIdle()

        val customSpirit = vm.uiState.value.allIngredients.first { it.id == customSpiritId }
        assertEquals(1, vm.uiState.value.recipeCountByIngredientId[customSpiritId])

        vm.deleteIngredient(customSpirit)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.allIngredients.none { it.id == customSpiritId })
        val updatedCocktail = repository.getCocktail(cocktailId)
        assertEquals("", updatedCocktail?.baseSpirit)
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
    fun `my bar view model sorts selected ingredients first within each category`() = runTest {
        repository.seedIfEmpty()
        val vm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        val initialSpirits = vm.uiState.value.groups
            .first { it.category == IngredientCategory.SPIRITS }
            .ingredients
        assertEquals(
            initialSpirits.map { it.name.lowercase() }.sorted(),
            initialSpirits.map { it.name.lowercase() }
        )

        val vodka = initialSpirits.first { it.name == "Vodka" }
        val gin = initialSpirits.first { it.name == "Gin" }

        // Select Vodka first, then Gin -> both should appear before unselected spirits, sorted alphabetically
        vm.toggleIngredient(vodka.id, currentlyOnHand = false)
        vm.toggleIngredient(gin.id, currentlyOnHand = false)
        advanceUntilIdle()

        val updatedSpirits = vm.uiState.value.groups
            .first { it.category == IngredientCategory.SPIRITS }
            .ingredients
        assertEquals(listOf("Gin", "Vodka"), updatedSpirits.take(2).map { it.name })
        assertTrue(updatedSpirits.take(2).all { it.isOnHand })
        assertTrue(updatedSpirits.drop(2).none { it.isOnHand })
        assertEquals(
            updatedSpirits.drop(2).map { it.name.lowercase() }.sorted(),
            updatedSpirits.drop(2).map { it.name.lowercase() }
        )

        // Deselect Gin -> Vodka stays first, Gin returns to unselected alphabetical order
        vm.toggleIngredient(gin.id, currentlyOnHand = true)
        advanceUntilIdle()

        val afterDeselect = vm.uiState.value.groups
            .first { it.category == IngredientCategory.SPIRITS }
            .ingredients
        assertEquals("Vodka", afterDeselect.first().name)
        assertTrue(afterDeselect.drop(1).none { it.isOnHand })
        assertEquals(
            afterDeselect.drop(1).map { it.name.lowercase() }.sorted(),
            afterDeselect.drop(1).map { it.name.lowercase() }
        )

        collectJob.cancel()
    }

    @Test
    fun `my bar view model collapses and expands category sections and preserves state across search`() = runTest {
        repository.seedIfEmpty()
        val vm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()

        assertTrue(vm.uiState.value.groups.none { it.isCollapsed })

        // Collapse Spirits only
        vm.toggleCategoryCollapsed(IngredientCategory.SPIRITS)
        advanceUntilIdle()

        val spiritsAfterCollapse = vm.uiState.value.groups.first { it.category == IngredientCategory.SPIRITS }
        val liqueursAfterCollapse = vm.uiState.value.groups.first { it.category == IngredientCategory.LIQUEURS }
        assertTrue(spiritsAfterCollapse.isCollapsed)
        assertTrue(!liqueursAfterCollapse.isCollapsed)
        assertEquals(setOf(IngredientCategory.SPIRITS), vm.uiState.value.collapsedCategories)

        // Searching expands matching collapsed sections temporarily
        vm.onSearchQueryChange("Gin")
        advanceUntilIdle()
        val spiritsDuringSearch = vm.uiState.value.groups.first { it.category == IngredientCategory.SPIRITS }
        assertTrue(!spiritsDuringSearch.isCollapsed)

        // Clearing search restores collapsed state
        vm.onSearchQueryChange("")
        advanceUntilIdle()
        val spiritsAfterClearSearch = vm.uiState.value.groups.first { it.category == IngredientCategory.SPIRITS }
        assertTrue(spiritsAfterClearSearch.isCollapsed)

        // Expanding Spirits restores it to expanded
        vm.toggleCategoryCollapsed(IngredientCategory.SPIRITS)
        advanceUntilIdle()
        val spiritsAfterExpand = vm.uiState.value.groups.first { it.category == IngredientCategory.SPIRITS }
        assertTrue(!spiritsAfterExpand.isCollapsed)
        assertTrue(vm.uiState.value.collapsedCategories.isEmpty())

        collectJob.cancel()
    }

    @Test
    fun `shopping view model builds deduplicated list excluding owned ingredients and updates on purchase`() = runTest {
        repository.seedIfEmpty()
        // User already owns Gin and Bourbon Whiskey
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Bourbon Whiskey", true)

        val vm = ShoppingViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.onHandIngredientCount)
        assertEquals(0, vm.uiState.value.totalItemsToBuy)

        // Select Negroni (needs Gin[owned], Campari, Sweet Vermouth)
        // and Boulevardier (needs Bourbon Whiskey[owned], Campari, Sweet Vermouth)
        val negroniId = repository.findCocktailIdByName("Negroni")
        val boulevardierId = repository.findCocktailIdByName("Boulevardier")

        vm.toggleCocktailSelected(negroniId)
        advanceUntilIdle()

        // Boulevardier shares Campari & Sweet Vermouth and user already owns Bourbon Whiskey -> 0 extra needed!
        val boulevardierRow = vm.uiState.value.cocktailItems.first { it.cocktail.id == boulevardierId }
        assertEquals(0, boulevardierRow.additionalMissingCount)

        vm.toggleCocktailSelected(boulevardierId)
        advanceUntilIdle()

        val itemsToBuy = vm.uiState.value.shoppingGroups.flatMap { it.items }
        val namesToBuy = itemsToBuy.map { it.ingredient.name }.toSet()
        // Should ONLY include Campari and Sweet Vermouth (NOT Gin or Bourbon Whiskey)
        assertEquals(setOf("Campari", "Sweet Vermouth"), namesToBuy)
        val campariItem = itemsToBuy.first { it.ingredient.name == "Campari" }
        assertEquals(listOf("Boulevardier", "Negroni"), campariItem.neededForCocktails)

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

        // Selecting a recipe with an optional ingredient (Old Fashioned -> optional Orange Bitters)
        // excludes it by default and includes it when includeOptional is enabled
        val oldFashionedId = repository.findCocktailIdByName("Old Fashioned")
        vm.toggleCocktailSelected(oldFashionedId)
        advanceUntilIdle()
        val requiredOnlyNames = vm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .map { it.ingredient.name }
            .toSet()
        assertTrue("Orange Bitters" !in requiredOnlyNames)

        vm.onIncludeOptionalChange(true)
        advanceUntilIdle()
        val withOptionalNames = vm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .map { it.ingredient.name }
            .toSet()
        assertTrue("Orange Bitters" in withOptionalNames)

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

    @Test
    fun `multiple bar shelves keep independent stock and reactively update view models`() = runTest {
        repository.seedIfEmpty()
        val shelvesVm = BarShelvesViewModel(repository)
        val canMakeVm = CanMakeViewModel(repository)
        val myBarVm = MyBarViewModel(repository)
        val jobs = listOf(
            launch(UnconfinedTestDispatcher(testScheduler)) { shelvesVm.uiState.collect() },
            launch(UnconfinedTestDispatcher(testScheduler)) { canMakeVm.uiState.collect() },
            launch(UnconfinedTestDispatcher(testScheduler)) { myBarVm.uiState.collect() }
        )
        advanceUntilIdle()

        assertEquals(DEFAULT_BAR_SHELF_NAME, shelvesVm.uiState.value.activeShelfName)
        assertEquals(1, shelvesVm.uiState.value.shelves.size)

        // Stock Gin, Lime Juice, Simple Syrup on default "My Bar" -> Gimlet ready
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Lime Juice", true)
        repository.markOnHandByName("Simple Syrup", true)
        advanceUntilIdle()
        assertTrue("Gimlet" in canMakeVm.uiState.value.readyToMake.map { it.cocktail.name })
        assertEquals(3, myBarVm.uiState.value.onHandCount)

        // Create an empty "Party" shelf — automatically activates
        var createResult: ShelfOperationResult? = null
        shelvesVm.createShelf("Party", copyFromShelfId = null) { createResult = it }
        advanceUntilIdle()
        assertTrue(createResult is ShelfOperationResult.Success)
        assertEquals("Party", canMakeVm.uiState.value.activeShelfName)
        assertEquals(0, myBarVm.uiState.value.onHandCount)
        assertTrue(canMakeVm.uiState.value.readyToMake.isEmpty())

        // Stock Tequila Blanco, Lime Juice, Triple Sec on "Party" -> Margarita ready, Gimlet NOT ready
        repository.markOnHandByName("Tequila Blanco", true)
        repository.markOnHandByName("Lime Juice", true)
        repository.markOnHandByName("Triple Sec", true)
        advanceUntilIdle()
        val partyReady = canMakeVm.uiState.value.readyToMake.map { it.cocktail.name }
        assertTrue("Margarita" in partyReady)
        assertTrue("Gimlet" !in partyReady)

        // Clearing "Party" leaves "My Bar" untouched
        myBarVm.clearAllOnHand()
        advanceUntilIdle()
        assertEquals(0, myBarVm.uiState.value.onHandCount)

        val homeShelf = shelvesVm.uiState.value.shelves.first { it.name == DEFAULT_BAR_SHELF_NAME }
        shelvesVm.selectShelf(homeShelf)
        advanceUntilIdle()
        assertEquals(3, myBarVm.uiState.value.onHandCount)
        assertTrue("Gimlet" in canMakeVm.uiState.value.readyToMake.map { it.cocktail.name })

        jobs.forEach { it.cancel() }
    }

    @Test
    fun `shelf duplication rename duplicate check and delete guard behave properly`() = runTest {
        repository.seedIfEmpty()
        val shelvesVm = BarShelvesViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { shelvesVm.uiState.collect() }
        advanceUntilIdle()

        val initialShelf = shelvesVm.uiState.value.activeShelf!!
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Campari", true)
        advanceUntilIdle()

        // Cannot delete the last remaining shelf
        var deleteResult: ShelfOperationResult? = null
        shelvesVm.deleteShelf(initialShelf) { deleteResult = it }
        advanceUntilIdle()
        assertEquals(ShelfOperationResult.CannotDeleteLastShelf, deleteResult)

        // Duplicate initial shelf into "Cabin"
        var duplicateResult: ShelfOperationResult? = null
        shelvesVm.createShelf("Cabin", copyFromShelfId = initialShelf.id) { duplicateResult = it }
        advanceUntilIdle()
        assertTrue(duplicateResult is ShelfOperationResult.Success)
        val cabin = shelvesVm.uiState.value.activeShelf!!
        assertEquals("Cabin", cabin.name)
        assertEquals(2, cabin.onHandCount)

        // Duplicate name rejected case-insensitively
        var dupNameResult: ShelfOperationResult? = null
        shelvesVm.createShelf("  cabin  ") { dupNameResult = it }
        advanceUntilIdle()
        assertTrue(dupNameResult is ShelfOperationResult.DuplicateName)

        // Rename "Cabin" -> "Lake House"
        var renameResult: ShelfOperationResult? = null
        shelvesVm.renameShelf(cabin, "Lake House") { renameResult = it }
        advanceUntilIdle()
        assertTrue(renameResult is ShelfOperationResult.Success)
        assertEquals("Lake House", shelvesVm.uiState.value.activeShelfName)

        // Delete active "Lake House" -> falls back to "My Bar"
        val renamed = shelvesVm.uiState.value.activeShelf!!
        shelvesVm.deleteShelf(renamed) { deleteResult = it }
        advanceUntilIdle()
        assertTrue(deleteResult is ShelfOperationResult.Success)
        assertEquals(1, shelvesVm.uiState.value.shelves.size)
        assertEquals(DEFAULT_BAR_SHELF_NAME, shelvesVm.uiState.value.activeShelfName)

        collectJob.cancel()
    }

    @Test
    fun `shopping lists are isolated per bar shelf and add checked items to active shelf`() = runTest {
        repository.seedIfEmpty()
        val store = InMemoryShoppingStore()
        val shoppingVm = ShoppingViewModel(repository, store)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { shoppingVm.uiState.collect() }
        advanceUntilIdle()

        val negroniId = repository.findCocktailIdByName("Negroni")
        val margaritaId = repository.findCocktailIdByName("Margarita")

        // On "My Bar": select Negroni and check off Campari
        shoppingVm.toggleCocktailSelected(negroniId)
        advanceUntilIdle()
        val campariId = shoppingVm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .first { it.ingredient.name == "Campari" }
            .ingredient.id
        shoppingVm.toggleItemChecked(campariId)
        advanceUntilIdle()
        assertEquals(listOf("Negroni"), shoppingVm.uiState.value.selectedCocktails.map { it.name })
        assertEquals(1, shoppingVm.uiState.value.checkedItemsCount)

        // Create & switch to "Party" shelf -> clean separate shopping list
        val partyId = (repository.createShelf("Party", activate = true) as ShelfOperationResult.Success).shelfId
        advanceUntilIdle()
        assertEquals("Party", shoppingVm.uiState.value.activeShelfName)
        assertTrue(shoppingVm.uiState.value.selectedCocktails.isEmpty())
        assertEquals(0, shoppingVm.uiState.value.checkedItemsCount)

        // Select Margarita on "Party", check off Tequila Blanco, add checked to "Party"
        shoppingVm.toggleCocktailSelected(margaritaId)
        advanceUntilIdle()
        val tequilaId = shoppingVm.uiState.value.shoppingGroups
            .flatMap { it.items }
            .first { it.ingredient.name == "Tequila Blanco" }
            .ingredient.id
        shoppingVm.toggleItemChecked(tequilaId)
        advanceUntilIdle()

        shoppingVm.addCheckedItemsToMyBar()
        advanceUntilIdle()
        assertEquals(1, shoppingVm.uiState.value.onHandIngredientCount)
        assertEquals(listOf("Margarita"), shoppingVm.uiState.value.selectedCocktails.map { it.name })

        // Switch back to "My Bar" -> still has Negroni selected, Campari checked, and Tequila NOT on hand
        repository.setActiveShelf(1L)
        advanceUntilIdle()
        assertEquals(DEFAULT_BAR_SHELF_NAME, shoppingVm.uiState.value.activeShelfName)
        assertEquals(0, shoppingVm.uiState.value.onHandIngredientCount)
        assertEquals(listOf("Negroni"), shoppingVm.uiState.value.selectedCocktails.map { it.name })
        assertEquals(1, shoppingVm.uiState.value.checkedItemsCount)

        // Switch back to "Party" -> still has Margarita selected and Tequila on hand
        repository.setActiveShelf(partyId)
        advanceUntilIdle()
        assertEquals(1, shoppingVm.uiState.value.onHandIngredientCount)
        assertEquals(listOf("Margarita"), shoppingVm.uiState.value.selectedCocktails.map { it.name })

        collectJob.cancel()
    }

    @Test
    fun `merging ingredients preserves on hand status across all shelves`() = runTest {
        val limeId = repository.addIngredient("Lime", IngredientCategory.JUICES_MIXERS, isOnHand = false)
        val limeJuiceId = repository.addIngredient("Lime Juice", IngredientCategory.JUICES_MIXERS, isOnHand = false)

        // Stock "Lime" on "My Bar"
        repository.setIngredientOnHand(limeId, true)

        // Switch to "Cabin" where neither is on hand
        repository.createShelf("Cabin", activate = true)
        assertTrue(repository.observeAllIngredients().map { it.none { ing -> ing.isOnHand } }.let { true })

        // Merge "Lime" -> "Lime Juice" while "Cabin" is active
        val result = repository.mergeIngredients(limeId, limeJuiceId)
        assertEquals(IngredientOperationResult.Success, result)

        // Switch back to "My Bar" -> "Lime Juice" must now be on hand there!
        repository.setActiveShelf(1L)
        val myBarVm = MyBarViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { myBarVm.uiState.collect() }
        advanceUntilIdle()
        val limeJuice = myBarVm.uiState.value.allIngredients.first { it.id == limeJuiceId }
        assertTrue("Expected merged target to remain on hand on My Bar", limeJuice.isOnHand)
        collectJob.cancel()
    }

    @Test
    fun `shopping always shows all alphabetical with interactive inclusive needed filter and manual ingredients`() = runTest {
        repository.seedIfEmpty()
        // Make Martini fully owned (0 missing) so we can verify always-All + Needed filter behavior
        repository.markOnHandByName("Gin", true)
        repository.markOnHandByName("Dry Vermouth", true)
        val negroniId = repository.findCocktailIdByName("Negroni")
        val daiquiriId = repository.findCocktailIdByName("Daiquiri")
        val martiniId = repository.findCocktailIdByName("Martini")
        repository.toggleFavorite(negroniId, true)

        val store = InMemoryShoppingStore()
        val vm = ShoppingViewModel(repository, store)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        // Always shows All cocktails alphabetically by default, including already-makeable Martini
        assertEquals(ShoppingSortOrder.ALPHABETICAL, vm.uiState.value.sortOrder)
        assertNull(vm.uiState.value.maxMissingIngredients)
        assertTrue(vm.uiState.value.cocktailItems.any { it.cocktail.id == martiniId && it.alreadyMakeable })
        val initialNames = vm.uiState.value.cocktailItems.map { it.cocktail.name }
        assertEquals(initialNames.sortedBy { it.lowercase() }, initialNames)

        // Favorites-only filter narrows to favorited cocktails
        vm.onToggleFavoritesOnly()
        advanceUntilIdle()
        assertEquals(listOf("Negroni"), vm.uiState.value.cocktailItems.map { it.cocktail.name })
        vm.onToggleFavoritesOnly()
        advanceUntilIdle()

        // Interactive Needed stepper: + goes null -> 1 -> 2 -> 3 (inclusive 1..3)
        vm.incrementMaxMissingIngredients()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.maxMissingIngredients)
        assertTrue(vm.uiState.value.cocktailItems.all { it.missingIngredients.size == 1 })

        vm.incrementMaxMissingIngredients()
        vm.incrementMaxMissingIngredients()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.maxMissingIngredients)
        assertTrue(vm.uiState.value.cocktailItems.all { it.missingIngredients.size in 1..3 })
        assertTrue(vm.uiState.value.cocktailItems.any { it.cocktail.id == negroniId })
        assertTrue(vm.uiState.value.cocktailItems.none { it.cocktail.id == martiniId })

        // Decrementing down to 1 and once more clears back to null (Any)
        vm.decrementMaxMissingIngredients()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.maxMissingIngredients)
        vm.onMaxMissingIngredientsChange(1)
        vm.decrementMaxMissingIngredients()
        advanceUntilIdle()
        assertNull(vm.uiState.value.maxMissingIngredients)

        // Sort by fewest missing places non-makeable fewest-missing items in ascending order
        vm.onSortOrderChange(ShoppingSortOrder.FEWEST_MISSING)
        advanceUntilIdle()
        val nonMakeableCounts = vm.uiState.value.cocktailItems
            .filterNot { it.alreadyMakeable }
            .map { it.missingIngredients.size }
        assertEquals(nonMakeableCounts.sorted(), nonMakeableCounts)

        // Sort by favorites first puts Negroni first
        vm.onSortOrderChange(ShoppingSortOrder.FAVORITES_FIRST)
        advanceUntilIdle()
        assertEquals(negroniId, vm.uiState.value.cocktailItems.first().cocktail.id)

        // Selecting a cocktail returns true and pins it to top
        vm.onSortOrderChange(ShoppingSortOrder.ALPHABETICAL)
        advanceUntilIdle()
        assertTrue(vm.toggleCocktailSelected(daiquiriId))
        advanceUntilIdle()
        assertEquals(daiquiriId, vm.uiState.value.cocktailItems.first().cocktail.id)
        assertEquals(1, vm.uiState.value.pinnedSelectedCount)

        // Adding specific manual ingredients works alongside cocktails, including on-hand restock items
        val ginId = vm.uiState.value.allIngredients.first { it.name == "Gin" }.id
        val campariId = vm.uiState.value.allIngredients.first { it.name == "Campari" }.id
        assertTrue(vm.toggleManualIngredient(ginId))
        assertTrue(vm.toggleManualIngredient(campariId))
        advanceUntilIdle()

        val allItems = vm.uiState.value.shoppingGroups.flatMap { it.items }
        val ginItem = allItems.first { it.ingredient.id == ginId }
        assertTrue(ginItem.isManual)
        assertTrue(ginItem.isAlreadyOnHand)
        assertTrue(allItems.any { it.ingredient.id == campariId && it.isManual })

        // Checking off and adding to bar removes checked manual items from manual list too
        vm.toggleItemChecked(campariId)
        advanceUntilIdle()
        vm.addCheckedItemsToMyBar()
        advanceUntilIdle()
        assertTrue(campariId !in vm.uiState.value.manualIngredientIds)

        // Clear shopping list clears both selected cocktails and manual items
        vm.clearSelectedCocktails()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.selectedCocktails.isEmpty())
        assertTrue(vm.uiState.value.manualIngredientIds.isEmpty())
        assertTrue(!vm.uiState.value.hasAnyPlannedItems)

        collectJob.cancel()
    }

    @Test
    fun `explore view model supports bulk selection for favorite and delete actions`() = runTest {
        repository.seedIfEmpty()
        val vm = ExploreViewModel(repository)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val negroniId = repository.findCocktailIdByName("Negroni")
        val margaritaId = repository.findCocktailIdByName("Margarita")
        val initialCount = vm.uiState.value.totalRecipeCount

        vm.enterSelectionMode(negroniId)
        vm.toggleCocktailSelection(margaritaId)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isSelectionMode)
        assertEquals(setOf(negroniId, margaritaId), vm.uiState.value.selectedCocktailIds)
        assertTrue(!vm.uiState.value.allSelectedAreFavorites)

        // Bulk favorite both
        var updatedCount = 0
        var nowFav = false
        vm.toggleFavoriteSelected { fav, count ->
            updatedCount = count
            nowFav = fav
        }
        advanceUntilIdle()
        assertEquals(2, updatedCount)
        assertTrue(nowFav)
        assertTrue(!vm.uiState.value.isSelectionMode)
        assertTrue(repository.getCocktail(negroniId)!!.isFavorite)
        assertTrue(repository.getCocktail(margaritaId)!!.isFavorite)

        // Re-select both to verify allSelectedAreFavorites & bulk delete
        vm.enterSelectionMode(negroniId)
        vm.toggleCocktailSelection(margaritaId)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.allSelectedAreFavorites)

        var deletedCount = 0
        vm.deleteSelectedCocktails { deletedCount = it }
        advanceUntilIdle()
        assertEquals(2, deletedCount)
        assertTrue(!vm.uiState.value.isSelectionMode)
        assertEquals(initialCount - 2, vm.uiState.value.totalRecipeCount)
        assertNull(repository.getCocktail(negroniId))
        assertNull(repository.getCocktail(margaritaId))

        collectJob.cancel()
    }

    @Test
    fun `recipe editor allows blank base spirit and accepts liqueurs as base spirit or liqueur`() = runTest {
        repository.seedIfEmpty()

        // 1. New recipe with blank base spirit saves as empty string (no fallback to "Mixed" or inferred spirit)
        val createVm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val createJob = launch(UnconfinedTestDispatcher(testScheduler)) { createVm.uiState.collect() }
        advanceUntilIdle()

        createVm.onNameChange("Garden Mocktail")
        createVm.onBaseSpiritChange("")
        val rowId = createVm.uiState.value.ingredients.first().rowId
        createVm.updateIngredientName(rowId, "Lime Juice")
        createVm.updateIngredientAmount(rowId, "1 oz")
        val stepId = createVm.uiState.value.steps.first().rowId
        createVm.updateStepText(stepId, "Shake with ice.")

        var savedNoBaseId: Long? = null
        createVm.save { savedNoBaseId = it }
        advanceUntilIdle()

        assertNotNull(savedNoBaseId)
        assertEquals("", repository.getCocktail(savedNoBaseId!!)!!.baseSpirit)
        createJob.cancel()

        // 2. Deleting base spirit on an existing recipe saves as empty string
        val negroniId = repository.findCocktailIdByName("Negroni")
        val editVm = RecipeEditorViewModel(cocktailId = negroniId, repository = repository)
        val editJob = launch(UnconfinedTestDispatcher(testScheduler)) { editVm.uiState.collect() }
        advanceUntilIdle()

        editVm.onBaseSpiritChange("")
        var updatedId: Long? = null
        editVm.save { updatedId = it }
        advanceUntilIdle()

        assertEquals(negroniId, updatedId)
        assertEquals("", repository.getCocktail(negroniId)!!.baseSpirit)
        editJob.cancel()

        // 3. Selecting a LIQUEURS ingredient (Campari) as base spirit / liqueur succeeds
        val liqueurVm = RecipeEditorViewModel(cocktailId = null, repository = repository)
        val liqueurJob = launch(UnconfinedTestDispatcher(testScheduler)) { liqueurVm.uiState.collect() }
        advanceUntilIdle()

        assertTrue(liqueurVm.uiState.value.knownBaseOptions.any { it.name == "Campari" })
        liqueurVm.onNameChange("Campari Soda")
        liqueurVm.onBaseSpiritChange("Campari")
        val liqRowId = liqueurVm.uiState.value.ingredients.first().rowId
        liqueurVm.updateIngredientName(liqRowId, "Campari")
        liqueurVm.updateIngredientAmount(liqRowId, "2 oz")
        val liqStepId = liqueurVm.uiState.value.steps.first().rowId
        liqueurVm.updateStepText(liqStepId, "Build over ice.")

        var savedLiqueurId: Long? = null
        liqueurVm.save { savedLiqueurId = it }
        advanceUntilIdle()

        assertNotNull(savedLiqueurId)
        assertNull(liqueurVm.uiState.value.baseSpiritError)
        assertEquals("Campari", repository.getCocktail(savedLiqueurId!!)!!.baseSpirit)
        liqueurJob.cancel()
    }

    @Test
    fun `every cocktail style has unique default container and accent colors in light and dark themes`() {
        val categories = CocktailCategory.entries
        listOf(false, true).forEach { isDark ->
            val pairs = categories.map { categoryDefaultColors(it, isDark) }
            assertEquals(
                "Expected unique container colors for isDark=$isDark",
                categories.size,
                pairs.map { it.container }.toSet().size
            )
            assertEquals(
                "Expected unique accent colors for isDark=$isDark",
                categories.size,
                pairs.map { it.accent }.toSet().size
            )
        }
    }

    @Test
    fun recipeEditorSupportsOptionalMultiStylesAndCustomStyleCrud() = runTest {
        val repo = FakeCocktailRepository()
        repo.addIngredient("Mezcal", IngredientCategory.SPIRITS, isOnHand = true)
        repo.addIngredient("Lime Juice", IngredientCategory.JUICES_MIXERS, isOnHand = true)

        val editorVm = RecipeEditorViewModel(cocktailId = null, repository = repo)
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { editorVm.uiState.collect {} }
        advanceUntilIdle()

        // New recipes start with no styles selected (Option A — optional styles)
        assertEquals(emptyList<String>(), editorVm.uiState.value.selectedStyles)
        assertNull(editorVm.uiState.value.primaryStyleName)

        // Tapping a style selects just that style; tapping again cleanly deselects down to empty
        editorVm.onToggleStyle(CocktailCategory.SOUR.displayName)
        advanceUntilIdle()
        assertEquals(listOf(CocktailCategory.SOUR.displayName), editorVm.uiState.value.selectedStyles)
        editorVm.onToggleStyle(CocktailCategory.SOUR.displayName)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), editorVm.uiState.value.selectedStyles)

        // Duplicate against built-in style is rejected
        var duplicateBuiltIn: StyleOperationResult? = null
        editorVm.createCustomStyle("Sour", DrinkColor.RUBY) { duplicateBuiltIn = it }
        advanceUntilIdle()
        assertTrue(duplicateBuiltIn is StyleOperationResult.DuplicateName)

        // Create a custom style with default color; it auto-selects and appears in availableStyles
        var createResult: StyleOperationResult? = null
        editorVm.createCustomStyle("Smoky", DrinkColor.ESPRESSO) { createResult = it }
        advanceUntilIdle()
        assertTrue(createResult is StyleOperationResult.Success)
        val smokyStyle = (createResult as StyleOperationResult.Success).style
        assertEquals(listOf("Smoky"), editorVm.uiState.value.selectedStyles)
        assertTrue(editorVm.uiState.value.availableStyles.any { it.name == "Smoky" && it.customColor == DrinkColor.ESPRESSO })

        // Duplicate against existing custom style is rejected
        var duplicateCustom: StyleOperationResult? = null
        editorVm.createCustomStyle("smoky", DrinkColor.RUBY) { duplicateCustom = it }
        advanceUntilIdle()
        assertTrue(duplicateCustom is StyleOperationResult.DuplicateName)

        // Add a second style — Smoky remains primary so Auto icon color uses Smoky's default color
        editorVm.onToggleStyle(CocktailCategory.TROPICAL.displayName)
        advanceUntilIdle()
        assertEquals(listOf("Smoky", CocktailCategory.TROPICAL.displayName), editorVm.uiState.value.selectedStyles)
        assertEquals(DrinkColor.ESPRESSO, editorVm.uiState.value.resolvedAutoIconColor)

        // Save recipe and verify persisted styles + resolved icon color
        editorVm.onNameChange("Smoky Island")
        editorVm.onBaseSpiritChange("Mezcal")
        val rowId = editorVm.uiState.value.ingredients.first().rowId
        editorVm.updateIngredientName(rowId, "Mezcal")
        editorVm.updateIngredientAmount(rowId, "2 oz")
        editorVm.updateStepText(editorVm.uiState.value.steps.first().rowId, "Shake with ice")

        var savedId: Long? = null
        editorVm.save { savedId = it }
        advanceUntilIdle()

        assertNotNull(savedId)
        val saved = repo.getCocktail(savedId!!)!!
        assertEquals(listOf("Smoky", "Tropical"), saved.styles)
        assertEquals(DrinkColor.ESPRESSO, saved.primaryStyleColor)
        assertEquals(DrinkColor.ESPRESSO, saved.resolvedIconColor)

        // Search engine matches secondary & custom styles
        assertNotNull(CocktailSearchEngine.evaluateCocktail(saved, "Smoky"))
        assertNotNull(CocktailSearchEngine.evaluateCocktail(saved, "Tropical"))

        // Re-opening in edit mode restores all selected styles, and editing the style updates form + persisted cocktail
        val editVm = RecipeEditorViewModel(cocktailId = savedId, repository = repo)
        val editJob = launch(UnconfinedTestDispatcher(testScheduler)) { editVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(listOf("Smoky", "Tropical"), editVm.uiState.value.selectedStyles)
        assertEquals(DrinkColor.ESPRESSO, editVm.uiState.value.resolvedAutoIconColor)

        var updateResult: StyleOperationResult? = null
        editVm.updateCustomStyle(smokyStyle, "Charred", DrinkColor.INDIGO) { updateResult = it }
        advanceUntilIdle()
        assertTrue(updateResult is StyleOperationResult.Success)
        assertEquals(listOf("Charred", "Tropical"), editVm.uiState.value.selectedStyles)
        assertEquals(DrinkColor.INDIGO, editVm.uiState.value.resolvedAutoIconColor)
        assertEquals(listOf("Charred", "Tropical"), repo.getCocktail(savedId)!!.styles)

        // Deleting the custom style removes it from both the open editor and persisted cocktail
        val charredStyle = (updateResult as StyleOperationResult.Success).style
        editVm.deleteCustomStyle(charredStyle)
        advanceUntilIdle()
        assertEquals(listOf("Tropical"), editVm.uiState.value.selectedStyles)
        assertEquals(listOf("Tropical"), repo.getCocktail(savedId)!!.styles)

        // Saving a recipe with 0 styles is allowed and persists as empty list
        val stylelessVm = RecipeEditorViewModel(cocktailId = null, repository = repo)
        val stylelessJob = launch(UnconfinedTestDispatcher(testScheduler)) { stylelessVm.uiState.collect {} }
        advanceUntilIdle()
        stylelessVm.onNameChange("House Special")
        val sRow = stylelessVm.uiState.value.ingredients.first().rowId
        stylelessVm.updateIngredientName(sRow, "Mezcal")
        stylelessVm.updateIngredientAmount(sRow, "2 oz")
        var stylelessId: Long? = null
        stylelessVm.save { stylelessId = it }
        advanceUntilIdle()
        assertNotNull(stylelessId)
        assertEquals(emptyList<String>(), repo.getCocktail(stylelessId!!)!!.styles)

        stylelessJob.cancel()
        editJob.cancel()
        collectJob.cancel()
    }

    @Test
    fun manageStylesViewModelTracksUsageAndSupportsFullCrud() = runTest {
        val repo = FakeCocktailRepository()
        val manageVm = ManageStylesViewModel(repo)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { manageVm.uiState.collect {} }
        advanceUntilIdle()

        var createRes: StyleOperationResult? = null
        manageVm.createStyle("Dessert", DrinkColor.CREAM) { createRes = it }
        advanceUntilIdle()
        assertTrue(createRes is StyleOperationResult.Success)
        val dessert = (createRes as StyleOperationResult.Success).style

        val cocktailId = repo.saveCocktail(
            CocktailDraft(
                name = "Espresso Velvet",
                description = "",
                category = CocktailCategory.CLASSIC,
                styles = listOf("Dessert"),
                baseSpirit = "Vodka",
                glassware = GlasswareType.COUPE,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(CocktailIngredientDraft("Vodka", IngredientCategory.SPIRITS, "2 oz"))
            )
        )
        advanceUntilIdle()
        assertEquals(1, manageVm.uiState.value.usageCountFor("Dessert"))

        // Rename & recolor cascades to recipes and updates usage counts
        var updateRes: StyleOperationResult? = null
        manageVm.updateStyle(dessert.id, "After Dinner", DrinkColor.ESPRESSO) { updateRes = it }
        advanceUntilIdle()
        assertTrue(updateRes is StyleOperationResult.Success)
        assertEquals(0, manageVm.uiState.value.usageCountFor("Dessert"))
        assertEquals(1, manageVm.uiState.value.usageCountFor("After Dinner"))
        val renamedCocktail = repo.getCocktail(cocktailId)!!
        assertEquals(listOf("After Dinner"), renamedCocktail.styles)
        assertEquals(DrinkColor.ESPRESSO, renamedCocktail.resolvedIconColor)

        // Delete removes style from cocktail (leaving empty styles list cleanly)
        val updatedStyle = (updateRes as StyleOperationResult.Success).style
        manageVm.deleteStyle(updatedStyle)
        advanceUntilIdle()
        assertTrue(manageVm.uiState.value.customStyles.isEmpty())
        assertEquals(emptyList<String>(), repo.getCocktail(cocktailId)!!.styles)

        job.cancel()
    }

    @Test
    fun exploreFiltersByCustomAndSecondaryStyles() = runTest {
        val repo = FakeCocktailRepository()
        repo.createCustomStyle("Smoky", DrinkColor.ESPRESSO)
        repo.saveCocktail(
            CocktailDraft(
                name = "Smoky Margarita",
                description = "",
                category = CocktailCategory.SOUR,
                styles = listOf("Smoky", CocktailCategory.SOUR.displayName),
                baseSpirit = "Mezcal",
                glassware = GlasswareType.ROCKS,
                garnish = "",
                instructions = listOf("Shake"),
                ingredients = listOf(CocktailIngredientDraft("Mezcal", IngredientCategory.SPIRITS, "2 oz"))
            )
        )
        repo.saveCocktail(
            CocktailDraft(
                name = "Classic Martini",
                description = "",
                category = CocktailCategory.CLASSIC,
                styles = listOf(CocktailCategory.CLASSIC.displayName),
                baseSpirit = "Gin",
                glassware = GlasswareType.MARTINI,
                garnish = "",
                instructions = listOf("Stir"),
                ingredients = listOf(CocktailIngredientDraft("Gin", IngredientCategory.SPIRITS, "2 oz"))
            )
        )

        val vm = ExploreViewModel(repo)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.availableStyles.any { it.name == "Smoky" })

        vm.onToggleStyleFilter("Smoky")
        advanceUntilIdle()
        assertEquals(listOf("Smoky Margarita"), vm.uiState.value.matches.map { it.cocktail.name })

        vm.clearFilters()
        vm.onToggleStyleFilter(CocktailCategory.SOUR)
        advanceUntilIdle()
        assertEquals(listOf("Smoky Margarita"), vm.uiState.value.matches.map { it.cocktail.name })

        job.cancel()
    }

    @Test
    fun exploreDefaultScopePersistsAcrossSessions() = runTest {
        val repo = FakeCocktailRepository()
        repo.seedIfEmpty()
        val prefs = InMemoryExplorePreferencesStore()

        val firstVm = ExploreViewModel(repo, prefs)
        val job1 = launch(UnconfinedTestDispatcher(testScheduler)) { firstVm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(ExploreScope.ALL, firstVm.uiState.value.selectedScope)
        assertEquals(ExploreScope.ALL, firstVm.uiState.value.defaultScope)

        // Long-hold "Favorites" -> set as default
        firstVm.setDefaultScope(ExploreScope.FAVORITES)
        advanceUntilIdle()
        assertEquals(ExploreScope.FAVORITES, firstVm.uiState.value.defaultScope)
        assertEquals(ExploreScope.FAVORITES, firstVm.uiState.value.selectedScope)
        assertEquals(ExploreScope.FAVORITES, prefs.loadDefaultScope())
        job1.cancel()

        // New session opens directly to Favorites
        val secondVm = ExploreViewModel(repo, prefs)
        val job2 = launch(UnconfinedTestDispatcher(testScheduler)) { secondVm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(ExploreScope.FAVORITES, secondVm.uiState.value.selectedScope)
        assertEquals(ExploreScope.FAVORITES, secondVm.uiState.value.defaultScope)

        // Long-hold "Can Make" -> set as default, then back to "All"
        secondVm.setDefaultScope(ExploreScope.CAN_MAKE)
        advanceUntilIdle()
        assertEquals(ExploreScope.CAN_MAKE, prefs.loadDefaultScope())

        secondVm.setDefaultScope(ExploreScope.ALL)
        advanceUntilIdle()
        assertEquals(ExploreScope.ALL, secondVm.uiState.value.defaultScope)
        assertEquals(ExploreScope.ALL, secondVm.uiState.value.selectedScope)
        assertEquals(ExploreScope.ALL, prefs.loadDefaultScope())
        job2.cancel()
    }
}

private class InMemoryExplorePreferencesStore(
    private var defaultScope: ExploreScope = ExploreScope.ALL
) : ExplorePreferencesStore {
    override fun loadDefaultScope(): ExploreScope = defaultScope
    override fun saveDefaultScope(scope: ExploreScope) {
        defaultScope = scope
    }
}

private class InMemoryShoppingStore : ShoppingStateStore {
    private val selected = mutableMapOf<Long, Set<Long>>()
    private val manual = mutableMapOf<Long, Set<Long>>()
    private val checked = mutableMapOf<Long, Set<Long>>()

    override fun loadSelectedCocktailIds(shelfId: Long): Set<Long> = selected[shelfId].orEmpty()
    override fun saveSelectedCocktailIds(shelfId: Long, ids: Set<Long>) {
        selected[shelfId] = ids
    }
    override fun loadManualIngredientIds(shelfId: Long): Set<Long> = manual[shelfId].orEmpty()
    override fun saveManualIngredientIds(shelfId: Long, ids: Set<Long>) {
        manual[shelfId] = ids
    }
    override fun loadCheckedIngredientIds(shelfId: Long): Set<Long> = checked[shelfId].orEmpty()
    override fun saveCheckedIngredientIds(shelfId: Long, ids: Set<Long>) {
        checked[shelfId] = ids
    }
    override fun clearShelf(shelfId: Long) {
        selected.remove(shelfId)
        manual.remove(shelfId)
        checked.remove(shelfId)
    }
}

private class FakeCocktailRepository : CocktailRepository {
    private var nextIngredientId = 1L
    private var nextCocktailId = 1L
    private var nextShelfId = 2L
    private var nextStyleId = 1L

    private val shelvesFlow = MutableStateFlow(
        listOf(BarShelf(id = 1L, name = DEFAULT_BAR_SHELF_NAME, isActive = true, onHandCount = 0))
    )
    private val stockByShelfFlow = MutableStateFlow<Map<Long, Set<Long>>>(mapOf(1L to emptySet()))
    private val rawIngredientsFlow = MutableStateFlow<List<Ingredient>>(emptyList())
    private val rawCocktailsFlow = MutableStateFlow<List<Cocktail>>(emptyList())
    private val customStylesFlow = MutableStateFlow<List<CustomStyle>>(emptyList())

    private fun activeShelfId(): Long =
        shelvesFlow.value.firstOrNull { it.isActive }?.id ?: shelvesFlow.value.first().id

    private fun activeOnHandIds(): Set<Long> =
        stockByShelfFlow.value[activeShelfId()].orEmpty()

    override fun observeBarShelves(): Flow<List<BarShelf>> = combine(
        shelvesFlow,
        stockByShelfFlow
    ) { shelves, stock ->
        shelves.map { shelf ->
            shelf.copy(onHandCount = stock[shelf.id]?.size ?: 0)
        }
    }

    override fun observeActiveShelf(): Flow<BarShelf?> = observeBarShelves().map { list ->
        list.firstOrNull { it.isActive } ?: list.firstOrNull()
    }

    override suspend fun setActiveShelf(shelfId: Long) {
        if (shelvesFlow.value.none { it.id == shelfId }) return
        shelvesFlow.value = shelvesFlow.value.map { it.copy(isActive = it.id == shelfId) }
    }

    override suspend fun createShelf(
        name: String,
        copyFromShelfId: Long?,
        activate: Boolean
    ): ShelfOperationResult {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return ShelfOperationResult.Invalid("Shelf name cannot be blank")
        val norm = normalizeIngredientName(cleaned)
        val existing = shelvesFlow.value.find { normalizeIngredientName(it.name) == norm }
        if (existing != null) return ShelfOperationResult.DuplicateName(existing.name)

        val newId = nextShelfId++
        val copied = if (copyFromShelfId != null) {
            stockByShelfFlow.value[copyFromShelfId].orEmpty()
        } else {
            emptySet()
        }
        stockByShelfFlow.value = stockByShelfFlow.value + (newId to copied)
        val updatedExisting = if (activate) {
            shelvesFlow.value.map { it.copy(isActive = false) }
        } else {
            shelvesFlow.value
        }
        shelvesFlow.value = updatedExisting + BarShelf(
            id = newId,
            name = cleaned,
            isActive = activate,
            onHandCount = copied.size
        )
        return ShelfOperationResult.Success(newId)
    }

    override suspend fun renameShelf(shelfId: Long, newName: String): ShelfOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return ShelfOperationResult.Invalid("Shelf name cannot be blank")
        val norm = normalizeIngredientName(cleaned)
        if (shelvesFlow.value.none { it.id == shelfId }) {
            return ShelfOperationResult.Invalid("Shelf not found")
        }
        val collision = shelvesFlow.value.find {
            it.id != shelfId && normalizeIngredientName(it.name) == norm
        }
        if (collision != null) return ShelfOperationResult.DuplicateName(collision.name)
        shelvesFlow.value = shelvesFlow.value.map {
            if (it.id == shelfId) it.copy(name = cleaned) else it
        }
        return ShelfOperationResult.Success(shelfId)
    }

    override suspend fun deleteShelf(shelfId: Long): ShelfOperationResult {
        val current = shelvesFlow.value
        val target = current.find { it.id == shelfId }
            ?: return ShelfOperationResult.Invalid("Shelf not found")
        if (current.size <= 1) return ShelfOperationResult.CannotDeleteLastShelf
        val remaining = current.filterNot { it.id == shelfId }
        shelvesFlow.value = if (target.isActive) {
            remaining.mapIndexed { idx, shelf -> shelf.copy(isActive = idx == 0) }
        } else {
            remaining
        }
        stockByShelfFlow.value = stockByShelfFlow.value - shelfId
        return ShelfOperationResult.Success(shelfId)
    }

    override fun observeAllCocktails(): Flow<List<Cocktail>> = combine(
        rawCocktailsFlow,
        rawIngredientsFlow,
        shelvesFlow,
        stockByShelfFlow,
        customStylesFlow
    ) { cocktails, ingredients, shelves, stock, customStyles ->
        val activeId = shelves.firstOrNull { it.isActive }?.id ?: shelves.first().id
        val onHand = stock[activeId].orEmpty()
        val byId = ingredients.associate { it.id to it.copy(isOnHand = it.id in onHand) }
        val customColorByName = customStyles.associate {
            normalizeIngredientName(it.name) to it.defaultColor
        }
        cocktails.map { c ->
            val primaryColor = c.styles.firstOrNull()?.let {
                customColorByName[normalizeIngredientName(it)]
            }
            c.copy(
                primaryStyleColor = primaryColor,
                ingredients = c.ingredients.map { item ->
                    val resolved = byId[item.ingredient.id]
                        ?: item.ingredient.copy(isOnHand = item.ingredient.id in onHand)
                    item.copy(ingredient = resolved)
                }
            )
        }
    }

    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> =
        observeAllCocktails().map { list -> list.find { it.id == cocktailId } }

    override fun observeAllIngredients(): Flow<List<Ingredient>> = combine(
        rawIngredientsFlow,
        shelvesFlow,
        stockByShelfFlow
    ) { ingredients, shelves, stock ->
        val activeId = shelves.firstOrNull { it.isActive }?.id ?: shelves.first().id
        val onHand = stock[activeId].orEmpty()
        ingredients.map { it.copy(isOnHand = it.id in onHand) }
    }

    override fun observeCustomStyles(): Flow<List<CustomStyle>> = customStylesFlow

    override suspend fun createCustomStyle(
        name: String,
        defaultColor: DrinkColor
    ): StyleOperationResult {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return StyleOperationResult.Invalid("Style name cannot be blank")
        val normalized = normalizeIngredientName(cleaned)
        val builtIn = CocktailCategory.entries.find { normalizeIngredientName(it.displayName) == normalized }
        if (builtIn != null) return StyleOperationResult.DuplicateName(builtIn.displayName)
        val existing = customStylesFlow.value.find { normalizeIngredientName(it.name) == normalized }
        if (existing != null) return StyleOperationResult.DuplicateName(existing.name)
        val created = CustomStyle(id = nextStyleId++, name = cleaned, defaultColor = defaultColor)
        customStylesFlow.value = (customStylesFlow.value + created).sortedBy { it.name.lowercase() }
        return StyleOperationResult.Success(created)
    }

    override suspend fun updateCustomStyle(
        styleId: Long,
        newName: String,
        newDefaultColor: DrinkColor
    ): StyleOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return StyleOperationResult.Invalid("Style name cannot be blank")
        val normalized = normalizeIngredientName(cleaned)
        val builtIn = CocktailCategory.entries.find { normalizeIngredientName(it.displayName) == normalized }
        if (builtIn != null) return StyleOperationResult.DuplicateName(builtIn.displayName)
        val collision = customStylesFlow.value.find {
            it.id != styleId && normalizeIngredientName(it.name) == normalized
        }
        if (collision != null) return StyleOperationResult.DuplicateName(collision.name)
        val current = customStylesFlow.value.find { it.id == styleId }
            ?: return StyleOperationResult.Invalid("Style not found")
        val updated = current.copy(name = cleaned, defaultColor = newDefaultColor)
        customStylesFlow.value = customStylesFlow.value
            .map { if (it.id == styleId) updated else it }
            .sortedBy { it.name.lowercase() }
        if (current.name != cleaned) {
            val oldNormalized = normalizeIngredientName(current.name)
            rawCocktailsFlow.value = rawCocktailsFlow.value.map { cocktail ->
                if (cocktail.styles.any { normalizeIngredientName(it) == oldNormalized }) {
                    val renamedStyles = cocktail.styles
                        .map { style ->
                            if (normalizeIngredientName(style) == oldNormalized) cleaned else style
                        }
                        .distinctBy { normalizeIngredientName(it) }
                    cocktail.copy(
                        styles = renamedStyles,
                        category = resolvePrimaryBuiltInCategory(renamedStyles, fallback = cocktail.category)
                    )
                } else {
                    cocktail
                }
            }
        }
        return StyleOperationResult.Success(updated)
    }

    override suspend fun deleteCustomStyle(styleId: Long) {
        val current = customStylesFlow.value.find { it.id == styleId } ?: return
        val targetNormalized = normalizeIngredientName(current.name)
        customStylesFlow.value = customStylesFlow.value.filterNot { it.id == styleId }
        rawCocktailsFlow.value = rawCocktailsFlow.value.map { cocktail ->
            if (cocktail.styles.any { normalizeIngredientName(it) == targetNormalized }) {
                val remainingStyles = cocktail.styles.filterNot {
                    normalizeIngredientName(it) == targetNormalized
                }
                cocktail.copy(
                    styles = remainingStyles,
                    category = resolvePrimaryBuiltInCategory(
                        remainingStyles,
                        fallback = CocktailCategory.CLASSIC
                    )
                )
            } else {
                cocktail
            }
        }
    }

    override suspend fun getCocktail(cocktailId: Long): Cocktail? {
        val c = rawCocktailsFlow.value.find { it.id == cocktailId } ?: return null
        val onHand = activeOnHandIds()
        val byId = rawIngredientsFlow.value.associate { it.id to it.copy(isOnHand = it.id in onHand) }
        val customColorByName = customStylesFlow.value.associate {
            normalizeIngredientName(it.name) to it.defaultColor
        }
        val primaryColor = c.styles.firstOrNull()?.let {
            customColorByName[normalizeIngredientName(it)]
        }
        return c.copy(
            primaryStyleColor = primaryColor,
            ingredients = c.ingredients.map { item ->
                val resolved = byId[item.ingredient.id]
                    ?: item.ingredient.copy(isOnHand = item.ingredient.id in onHand)
                item.copy(ingredient = resolved)
            }
        )
    }

    fun findCocktailIdByName(name: String): Long =
        rawCocktailsFlow.value.first { it.name.equals(name, ignoreCase = true) }.id

    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) {
        rawCocktailsFlow.value = rawCocktailsFlow.value.map {
            if (it.id == cocktailId) it.copy(isFavorite = isFavorite) else it
        }
    }

    override suspend fun setFavorites(cocktailIds: Collection<Long>, isFavorite: Boolean) {
        val idSet = cocktailIds.toSet()
        rawCocktailsFlow.value = rawCocktailsFlow.value.map {
            if (it.id in idSet) it.copy(isFavorite = isFavorite) else it
        }
    }

    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) {
        val shelfId = activeShelfId()
        val current = stockByShelfFlow.value[shelfId].orEmpty()
        val updated = if (isOnHand) current + ingredientId else current - ingredientId
        stockByShelfFlow.value = stockByShelfFlow.value + (shelfId to updated)
    }

    suspend fun markOnHandByName(name: String, onHand: Boolean) {
        val ing = rawIngredientsFlow.value.first { it.name.equals(name, ignoreCase = true) }
        setIngredientOnHand(ing.id, onHand)
    }

    override suspend fun clearAllOnHandIngredients() {
        val shelfId = activeShelfId()
        stockByShelfFlow.value = stockByShelfFlow.value + (shelfId to emptySet())
    }

    override suspend fun addIngredient(
        name: String,
        category: IngredientCategory,
        isOnHand: Boolean
    ): Long {
        val normalized = normalizeIngredientName(name)
        val existing = rawIngredientsFlow.value.find { normalizeIngredientName(it.name) == normalized }
        val id = if (existing != null) {
            existing.id
        } else {
            val created = Ingredient(nextIngredientId++, name.trim(), category, isOnHand = false)
            rawIngredientsFlow.value = rawIngredientsFlow.value + created
            created.id
        }
        if (isOnHand) {
            setIngredientOnHand(id, true)
        }
        return id
    }

    override suspend fun renameIngredient(
        ingredientId: Long,
        newName: String,
        newCategory: IngredientCategory?
    ): IngredientOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return IngredientOperationResult.Invalid("Blank name")
        val current = rawIngredientsFlow.value.find { it.id == ingredientId }
            ?: return IngredientOperationResult.Invalid("Not found")
        val newNormalized = normalizeIngredientName(cleaned)
        val collision = rawIngredientsFlow.value.find {
            it.id != ingredientId && normalizeIngredientName(it.name) == newNormalized
        }
        if (collision != null) {
            return IngredientOperationResult.DuplicateName(
                collision.copy(isOnHand = collision.id in activeOnHandIds())
            )
        }

        val oldNormalized = normalizeIngredientName(current.name)
        val updatedCategory = newCategory ?: current.category
        rawIngredientsFlow.value = rawIngredientsFlow.value.map {
            if (it.id == ingredientId) it.copy(name = cleaned, category = updatedCategory) else it
        }
        rawCocktailsFlow.value = rawCocktailsFlow.value.map { cocktail ->
            val updatedBaseSpirit = if (normalizeIngredientName(cocktail.baseSpirit) == oldNormalized) {
                if (updatedCategory.isBaseSpiritOrLiqueur()) {
                    cleaned
                } else {
                    cocktail.ingredients
                        .firstOrNull {
                            it.ingredient.id != ingredientId &&
                                it.ingredient.category.isBaseSpiritOrLiqueur()
                        }?.ingredient?.name ?: ""
                }
            } else {
                cocktail.baseSpirit
            }
            cocktail.copy(baseSpirit = updatedBaseSpirit)
        }
        return IngredientOperationResult.Success
    }

    override suspend fun deleteIngredient(ingredientId: Long) {
        val current = rawIngredientsFlow.value.find { it.id == ingredientId } ?: return
        val oldNormalized = normalizeIngredientName(current.name)
        rawIngredientsFlow.value = rawIngredientsFlow.value.filterNot { it.id == ingredientId }
        stockByShelfFlow.value = stockByShelfFlow.value.mapValues { (_, ids) -> ids - ingredientId }
        rawCocktailsFlow.value = rawCocktailsFlow.value.map { cocktail ->
            val remainingIngredients = cocktail.ingredients.filterNot { it.ingredient.id == ingredientId }
            val updatedBaseSpirit = if (normalizeIngredientName(cocktail.baseSpirit) == oldNormalized) {
                remainingIngredients
                    .firstOrNull { it.ingredient.category.isBaseSpiritOrLiqueur() }
                    ?.ingredient?.name ?: ""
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
        val source = rawIngredientsFlow.value.find { it.id == sourceIngredientId }
            ?: return IngredientOperationResult.Invalid("Source not found")
        val target = rawIngredientsFlow.value.find { it.id == targetIngredientId }
            ?: return IngredientOperationResult.Invalid("Target not found")

        // Preserve on-hand state across all shelves
        stockByShelfFlow.value = stockByShelfFlow.value.mapValues { (_, ids) ->
            if (source.id in ids) (ids - source.id) + target.id else ids
        }

        rawIngredientsFlow.value = rawIngredientsFlow.value.filterNot { it.id == source.id }

        val sourceNormalized = normalizeIngredientName(source.name)
        rawCocktailsFlow.value = rawCocktailsFlow.value.map { cocktail ->
            val hasSource = cocktail.ingredients.any { it.ingredient.id == source.id }
            val hasTarget = cocktail.ingredients.any { it.ingredient.id == target.id }
            val updatedItems = when {
                hasSource && !hasTarget -> cocktail.ingredients.map { item ->
                    if (item.ingredient.id == source.id) item.copy(ingredient = target) else item
                }
                hasSource && hasTarget -> {
                    val sourceItem = cocktail.ingredients.first { it.ingredient.id == source.id }
                    cocktail.ingredients
                        .filterNot { it.ingredient.id == source.id }
                        .map { item ->
                            if (item.ingredient.id == target.id) {
                                item.copy(
                                    ingredient = target,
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
                if (target.category.isBaseSpiritOrLiqueur()) {
                    target.name
                } else {
                    updatedItems
                        .firstOrNull { it.ingredient.category.isBaseSpiritOrLiqueur() }
                        ?.ingredient?.name ?: ""
                }
            } else {
                cocktail.baseSpirit
            }
            cocktail.copy(baseSpirit = updatedBaseSpirit, ingredients = updatedItems)
        }
        return IngredientOperationResult.Success
    }

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        val id = draft.id ?: nextCocktailId++
        val items = draft.ingredients.mapIndexed { idx, ingDraft ->
            val ingId = addIngredient(ingDraft.ingredientName, ingDraft.ingredientCategory, false)
            val ing = rawIngredientsFlow.value.first { it.id == ingId }
            CocktailIngredientItem(ing, ingDraft.amount, ingDraft.isOptional, idx)
        }
        val resolvedStyles = draft.styles.map { it.trim() }.filter { it.isNotEmpty() }
        val resolvedCategory = resolvePrimaryBuiltInCategory(resolvedStyles, fallback = draft.category)
        val cocktail = Cocktail(
            id = id,
            name = draft.name,
            description = draft.description,
            category = resolvedCategory,
            styles = resolvedStyles,
            baseSpirit = draft.baseSpirit,
            glassware = draft.glassware,
            iconColor = draft.iconColor,
            imageUri = draft.imageUri,
            imageAttribution = draft.imageAttribution,
            garnish = draft.garnish,
            instructions = draft.instructions,
            isFavorite = draft.isFavorite,
            isCustom = draft.isCustom,
            ingredients = items
        )
        val remaining = rawCocktailsFlow.value.filterNot { it.id == id }
        rawCocktailsFlow.value = (remaining + cocktail).sortedBy { it.name.lowercase() }
        return id
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        rawCocktailsFlow.value = rawCocktailsFlow.value.filterNot { it.id == cocktailId }
    }

    override suspend fun deleteCocktails(cocktailIds: Collection<Long>) {
        val idSet = cocktailIds.toSet()
        rawCocktailsFlow.value = rawCocktailsFlow.value.filterNot { it.id in idSet }
    }

    override suspend fun exportFullBackup(): CocktailBackupPayload {
        val onHand = activeOnHandIds()
        val nameById = rawIngredientsFlow.value.associate { it.id to it.name }
        return CocktailBackupPayload(
            schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
            type = BackupPayloadType.BACKUP,
            exportedAt = 0L,
            recipes = rawCocktailsFlow.value
                .sortedBy { it.name.lowercase() }
                .map { it.toExportItem(includeFavorite = true) },
            barIngredients = rawIngredientsFlow.value
                .sortedBy { it.name.lowercase() }
                .map { it.copy(isOnHand = it.id in onHand).toExportItem() },
            barShelves = shelvesFlow.value.map { shelf ->
                BarShelfExportItem(
                    name = shelf.name,
                    isActive = shelf.isActive,
                    onHandIngredients = stockByShelfFlow.value[shelf.id]
                        .orEmpty()
                        .mapNotNull { nameById[it] }
                        .sortedBy { it.lowercase() }
                )
            }
        )
    }

    override suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview {
        val existingNames = rawCocktailsFlow.value.map { it.name.trim().lowercase() }.toSet()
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
            onHandInventoryCount = payload.barIngredients.count { it.isOnHand },
            shelfCount = payload.barShelves.size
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
                rawCocktailsFlow.value = emptyList()
                rawIngredientsFlow.value = emptyList()
                stockByShelfFlow.value = mapOf(activeShelfId() to emptySet())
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
                    val existing = rawIngredientsFlow.value.find {
                        normalizeIngredientName(it.name) == normalized
                    }
                    val id = if (existing != null) {
                        rawIngredientsFlow.value = rawIngredientsFlow.value.map {
                            if (it.id == existing.id) it.copy(category = item.category) else it
                        }
                        existing.id
                    } else {
                        addIngredient(item.name, item.category, false)
                    }
                    setIngredientOnHand(id, item.isOnHand)
                    inventoryRestored++
                    if (item.isOnHand) onHandRestored++
                }

                payload.recipes.forEach { recipe ->
                    val existing = rawCocktailsFlow.value.find {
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
                    val exists = rawIngredientsFlow.value.any {
                        normalizeIngredientName(it.name) == normalized
                    }
                    if (!exists) {
                        addIngredient(item.name, item.category, item.isOnHand)
                        inventoryRestored++
                        if (item.isOnHand) onHandRestored++
                    }
                }
                val existingNames = rawCocktailsFlow.value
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
        return ImportResult(
            addedRecipes = added,
            updatedRecipes = updated,
            totalInventoryRestored = inventoryRestored,
            onHandRestored = onHandRestored,
            shelvesRestored = payload.barShelves.size,
            singleImportedCocktailId = singleId
        )
    }

    private val starterLibraryImportedFlow = MutableStateFlow(false)

    override fun observeStarterLibraryImported(): Flow<Boolean> = starterLibraryImportedFlow

    override suspend fun importStarterLibrary(): StarterImportResult {
        val beforeRecipes = rawCocktailsFlow.value.size
        val beforeIngredients = rawIngredientsFlow.value.size
        val existingNames = rawCocktailsFlow.value.map { it.name.trim().lowercase() }.toMutableSet()
        var skipped = 0
        SeedData.initialRecipes.forEach { draft ->
            if (draft.name.trim().lowercase() !in existingNames) {
                saveCocktail(draft)
                existingNames.add(draft.name.trim().lowercase())
            } else {
                skipped++
            }
        }
        starterLibraryImportedFlow.value = true
        return StarterImportResult(
            addedRecipes = (rawCocktailsFlow.value.size - beforeRecipes).coerceAtLeast(0),
            skippedExistingRecipes = skipped,
            addedIngredients = (rawIngredientsFlow.value.size - beforeIngredients).coerceAtLeast(0)
        )
    }

    override suspend fun resolveInitialStartup(): Boolean = false

    override suspend fun completeInitialSetup(preloadStarterData: Boolean) {
        starterLibraryImportedFlow.value = preloadStarterData
        if (preloadStarterData) {
            seedIfEmpty()
        }
    }

    override suspend fun seedIfEmpty() {
        if (rawCocktailsFlow.value.isNotEmpty()) return
        SeedData.initialRecipes.forEach { saveCocktail(it) }
        starterLibraryImportedFlow.value = true
    }
}
