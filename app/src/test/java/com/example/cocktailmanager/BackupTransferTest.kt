package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.data.repository.ShelfOperationResult
import com.example.cocktailmanager.data.repository.StarterImportResult
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.data.transfer.BackupPayloadType
import com.example.cocktailmanager.data.transfer.BarIngredientExportItem
import com.example.cocktailmanager.data.transfer.BarShelfExportItem
import com.example.cocktailmanager.data.transfer.CocktailBackupCodec
import com.example.cocktailmanager.data.transfer.CocktailBackupPayload
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.data.transfer.RecipeTextFormatter
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import com.example.cocktailmanager.data.transfer.toDraft
import com.example.cocktailmanager.data.transfer.toExportItem
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.resolvePrimaryBuiltInCategory
import com.example.cocktailmanager.ui.transfer.BackupTransferViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupTransferTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `plain text formatter renders ingredients optional labels and numbered steps`() {
        val negroni = sampleNegroni()
        val formatted = RecipeTextFormatter.format(negroni)

        assertTrue(formatted.contains("Negroni"))
        assertTrue(formatted.contains("Classic • Rocks Glass • Garnish: Orange peel"))
        assertTrue(formatted.contains("• 1 oz Gin"))
        assertTrue(formatted.contains("• 1 dash Orange Bitters (optional)"))
        assertTrue(formatted.contains("1. Stir all ingredients over ice."))
        assertTrue(formatted.contains("2. Strain over a large cube and express orange peel."))
    }

    @Test
    fun `full backup codec round trips recipes favorites and full on-hand and off-hand inventory`() {
        val negroni = sampleNegroni(isFavorite = true)
        val ingredients = listOf(
            Ingredient(1L, "Gin", IngredientCategory.SPIRITS, isOnHand = true),
            Ingredient(2L, "Campari", IngredientCategory.LIQUEURS, isOnHand = false),
            Ingredient(3L, "Sweet Vermouth", IngredientCategory.LIQUEURS, isOnHand = true),
            Ingredient(4L, "Orange Bitters", IngredientCategory.BITTERS_GARNISH, isOnHand = false),
            Ingredient(5L, "Standalone Mezcal", IngredientCategory.SPIRITS, isOnHand = true),
            Ingredient(6L, "Empty Tonic", IngredientCategory.JUICES_MIXERS, isOnHand = false)
        )

        val json = CocktailBackupCodec.encodeFullBackup(
            cocktails = listOf(negroni),
            ingredients = ingredients,
            exportedAt = 123456789L
        )
        val decoded = CocktailBackupCodec.decode(json).getOrThrow()

        assertEquals(CocktailBackupPayload.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(BackupPayloadType.BACKUP, decoded.type)
        assertEquals(123456789L, decoded.exportedAt)
        assertEquals(1, decoded.recipes.size)
        assertEquals("Negroni", decoded.recipes.first().name)
        assertTrue(decoded.recipes.first().isFavorite)
        assertEquals(DrinkColor.RUBY, decoded.recipes.first().iconColor)
        assertEquals(4, decoded.recipes.first().ingredients.size)
        assertTrue(decoded.recipes.first().ingredients.last().isOptional)

        assertEquals(6, decoded.barIngredients.size)
        assertEquals(
            mapOf(
                "Gin" to true,
                "Campari" to false,
                "Sweet Vermouth" to true,
                "Orange Bitters" to false,
                "Standalone Mezcal" to true,
                "Empty Tonic" to false
            ),
            decoded.barIngredients.associate { it.name to it.isOnHand }
        )
    }

    @Test
    fun `single recipe codec omits bar inventory and clears favorite flag`() {
        val negroni = sampleNegroni(isFavorite = true)
        val json = CocktailBackupCodec.encodeSingleRecipe(negroni, exportedAt = 999L)
        val decoded = CocktailBackupCodec.decode(json).getOrThrow()

        assertTrue(decoded.isSingleRecipeShare)
        assertEquals(BackupPayloadType.RECIPE, decoded.type)
        assertEquals(1, decoded.recipes.size)
        assertFalse(decoded.recipes.first().isFavorite)
        assertTrue(decoded.barIngredients.isEmpty())
    }

    @Test
    fun `codec rejects invalid json and unsupported schema versions`() {
        assertTrue(CocktailBackupCodec.decode("").isFailure)
        assertTrue(CocktailBackupCodec.decode("not json").isFailure)
        assertTrue(CocktailBackupCodec.decode("""{"hello":"world"}""").isFailure)
        assertTrue(
            CocktailBackupCodec.decode("""{"schemaVersion":99,"recipes":[]}""").isFailure
        )
        assertTrue(
            CocktailBackupCodec.decode("""{"schemaVersion":1,"type":"backup","recipes":[]}""").isFailure
        )
    }

    @Test
    fun `codec falls back gracefully for unknown enum names`() {
        val json = """
            {
              "schemaVersion": 1,
              "type": "recipe",
              "recipes": [
                {
                  "name": "Mystery Fizz",
                  "category": "FUTURE_STYLE",
                  "baseSpirit": "Gin",
                  "glassware": "FUTURE_GLASS",
                  "iconColor": "UNKNOWN_COLOR",
                  "garnish": "",
                  "instructions": ["Shake well"],
                  "ingredients": [
                    { "name": "Gin", "category": "FUTURE_CAT", "amount": "2 oz" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val decoded = CocktailBackupCodec.decode(json).getOrThrow()
        val recipe = decoded.recipes.single()
        assertEquals(CocktailCategory.CLASSIC, recipe.category)
        assertEquals(GlasswareType.ROCKS, recipe.glassware)
        assertNull(recipe.iconColor)
        assertEquals(IngredientCategory.SPIRITS, recipe.ingredients.single().category)
    }

    @Test
    fun `recipe file name helper sanitizes special characters`() {
        assertEquals("old-fashioned-recipe.json", ShareFileHelper.recipeFileName("Old Fashioned!"))
        assertEquals("cocktail-recipe.json", ShareFileHelper.recipeFileName("   !!!  "))
    }

    @Test
    fun `share file name sanitizer blocks path traversal attempts`() {
        assertEquals("evil.json", ShareFileHelper.sanitizeShareFileName("../../evil.json"))
        assertEquals("secret.json", ShareFileHelper.sanitizeShareFileName("..\\..\\secret.json"))
        assertEquals("cocktail-manager.json", ShareFileHelper.sanitizeShareFileName(".."))
        assertEquals("cocktail-manager.json", ShareFileHelper.sanitizeShareFileName("."))
        assertEquals("cocktail-manager.json", ShareFileHelper.sanitizeShareFileName("   "))
    }

    @Test
    fun `incoming uri validation allows external content uris and rejects file or self provider uris`() {
        val pkg = "io.github.logangman.cocktailmanager"
        assertTrue(
            ShareFileHelper.isAllowedIncomingUri("content", "com.android.providers.downloads.documents", pkg)
        )
        assertFalse(ShareFileHelper.isAllowedIncomingUri("file", "", pkg))
        assertFalse(ShareFileHelper.isAllowedIncomingUri("FILE", null, pkg))
        assertFalse(ShareFileHelper.isAllowedIncomingUri("http", "example.com", pkg))
        assertFalse(ShareFileHelper.isAllowedIncomingUri("content", "$pkg.fileprovider", pkg))
        assertFalse(ShareFileHelper.isAllowedIncomingUri("content", "$pkg.FILEPROVIDER", pkg))
    }

    @Test
    fun `codec strips delimiter control characters and bounds long text`() {
        val longDescription = "a".repeat(10_000)
        val json = """
            {
              "schemaVersion": 1,
              "type": "recipe",
              "recipes": [
                {
                  "name": "Clean\u0000Drink",
                  "description": "$longDescription",
                  "category": "CLASSIC",
                  "baseSpirit": "Gin",
                  "glassware": "ROCKS",
                  "instructions": ["Step one\u001Finjected"],
                  "ingredients": [
                    { "name": "Gin", "category": "SPIRITS", "amount": "2 oz" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val decoded = CocktailBackupCodec.decode(json).getOrThrow()
        val recipe = decoded.recipes.single()
        assertEquals("CleanDrink", recipe.name)
        assertEquals(8_000, recipe.description.length)
        assertEquals("Step one injected", recipe.instructions.single())
    }

    @Test
    fun `transfer view model previews and imports single recipe conflict as copy by default`() = runTest {
        val repo = InMemoryTransferRepository()
        repo.saveCocktail(sampleNegroni().toExportItem(includeFavorite = false).toDraft())

        val vm = BackupTransferViewModel(repo)
        val sharedJson = CocktailBackupCodec.encodeSingleRecipe(sampleNegroni())

        vm.inspectIncomingJson(Result.success(sharedJson))
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNotNull(state.pendingImport)
        assertEquals(1, state.pendingImport?.matchingRecipeCount)
        assertEquals(ImportMode.IMPORT_AS_COPY, state.selectedMode)

        vm.confirmImport()
        advanceUntilIdle()

        val allCocktails = repo.observeAllCocktails().first()
        assertEquals(setOf("Negroni", "Negroni (Imported)"), allCocktails.map { it.name }.toSet())
        assertNotNull(vm.uiState.value.feedback?.openCocktailId)
    }

    @Test
    fun `transfer view model merges backup and restores favorites and full inventory states`() = runTest {
        val repo = InMemoryTransferRepository()
        repo.saveCocktail(sampleNegroni(isFavorite = false).toExportItem(includeFavorite = false).toDraft())
        repo.addIngredient("Extra Local Rum", IngredientCategory.SPIRITS, isOnHand = true)

        val backupPayload = CocktailBackupPayload(
            type = BackupPayloadType.BACKUP,
            exportedAt = 5000L,
            recipes = listOf(
                sampleNegroni(isFavorite = true).toExportItem(includeFavorite = true),
                sampleMezcalita().toExportItem(includeFavorite = true)
            ),
            barIngredients = listOf(
                BarIngredientExportItem("Gin", IngredientCategory.SPIRITS, isOnHand = true),
                BarIngredientExportItem("Campari", IngredientCategory.LIQUEURS, isOnHand = false),
                BarIngredientExportItem("Mezcal", IngredientCategory.SPIRITS, isOnHand = true),
                BarIngredientExportItem("Chartreuse", IngredientCategory.LIQUEURS, isOnHand = false)
            )
        )
        val backupJson = CocktailBackupCodec.encodePayload(backupPayload)

        val vm = BackupTransferViewModel(repo)
        vm.inspectIncomingJson(Result.success(backupJson))
        advanceUntilIdle()

        assertEquals(ImportMode.MERGE_UPDATE, vm.uiState.value.selectedMode)
        assertEquals(1, vm.uiState.value.pendingImport?.newRecipeCount)
        assertEquals(1, vm.uiState.value.pendingImport?.matchingRecipeCount)
        assertEquals(4, vm.uiState.value.pendingImport?.totalInventoryCount)
        assertEquals(2, vm.uiState.value.pendingImport?.onHandInventoryCount)

        vm.confirmImport()
        advanceUntilIdle()

        val cocktails = repo.observeAllCocktails().first().associateBy { it.name }
        assertTrue(cocktails.getValue("Negroni").isFavorite)
        assertTrue(cocktails.getValue("Smoky Mezcalita").isFavorite)

        val inventory = repo.observeAllIngredients().first().associate { it.name to it.isOnHand }
        assertEquals(true, inventory["Gin"])
        assertEquals(false, inventory["Campari"])
        assertEquals(true, inventory["Mezcal"])
        assertEquals(false, inventory["Chartreuse"])
        assertEquals(true, inventory["Extra Local Rum"])
    }

    @Test
    fun `replace all mode clears extra local items and restores exact backup snapshot`() = runTest {
        val repo = InMemoryTransferRepository()
        repo.saveCocktail(sampleNegroni().toExportItem(includeFavorite = false).toDraft())
        repo.addIngredient("Old Unwanted Syrup", IngredientCategory.SYRUPS, isOnHand = true)

        val backupPayload = CocktailBackupPayload(
            type = BackupPayloadType.BACKUP,
            exportedAt = 6000L,
            recipes = listOf(sampleMezcalita().toExportItem(includeFavorite = true)),
            barIngredients = listOf(
                BarIngredientExportItem("Mezcal", IngredientCategory.SPIRITS, isOnHand = true),
                BarIngredientExportItem("Lime Juice", IngredientCategory.JUICES_MIXERS, isOnHand = false)
            )
        )

        val vm = BackupTransferViewModel(repo)
        vm.inspectIncomingJson(Result.success(CocktailBackupCodec.encodePayload(backupPayload)))
        advanceUntilIdle()
        vm.selectImportMode(ImportMode.REPLACE_ALL)
        vm.confirmImport()
        advanceUntilIdle()

        val cocktails = repo.observeAllCocktails().first()
        assertEquals(listOf("Smoky Mezcalita"), cocktails.map { it.name })

        val inventory = repo.observeAllIngredients().first().associate { it.name to it.isOnHand }
        assertFalse("Old Unwanted Syrup" in inventory)
        assertEquals(true, inventory["Mezcal"])
        assertEquals(false, inventory["Lime Juice"])
    }

    private fun sampleNegroni(isFavorite: Boolean = false) = Cocktail(
        id = 1L,
        name = "Negroni",
        description = "Bitter, balanced Italian classic.",
        category = CocktailCategory.CLASSIC,
        baseSpirit = "Gin",
        glassware = GlasswareType.ROCKS,
        iconColor = DrinkColor.RUBY,
        garnish = "Orange peel",
        instructions = listOf(
            "Stir all ingredients over ice.",
            "Strain over a large cube and express orange peel."
        ),
        isFavorite = isFavorite,
        isCustom = false,
        ingredients = listOf(
            CocktailIngredientItem(
                Ingredient(1L, "Gin", IngredientCategory.SPIRITS, false),
                amount = "1 oz",
                isOptional = false,
                sortOrder = 0
            ),
            CocktailIngredientItem(
                Ingredient(2L, "Campari", IngredientCategory.LIQUEURS, false),
                amount = "1 oz",
                isOptional = false,
                sortOrder = 1
            ),
            CocktailIngredientItem(
                Ingredient(3L, "Sweet Vermouth", IngredientCategory.LIQUEURS, false),
                amount = "1 oz",
                isOptional = false,
                sortOrder = 2
            ),
            CocktailIngredientItem(
                Ingredient(4L, "Orange Bitters", IngredientCategory.BITTERS_GARNISH, false),
                amount = "1 dash",
                isOptional = true,
                sortOrder = 3
            )
        )
    )

    private fun sampleMezcalita() = Cocktail(
        id = 2L,
        name = "Smoky Mezcalita",
        description = "Bright and smoky citrus sour.",
        category = CocktailCategory.SOUR,
        baseSpirit = "Mezcal",
        glassware = GlasswareType.ROCKS,
        iconColor = DrinkColor.LIME,
        garnish = "Lime wheel",
        instructions = listOf("Shake with ice and strain."),
        isFavorite = true,
        isCustom = true,
        ingredients = listOf(
            CocktailIngredientItem(
                Ingredient(10L, "Mezcal", IngredientCategory.SPIRITS, true),
                amount = "2 oz",
                sortOrder = 0
            ),
            CocktailIngredientItem(
                Ingredient(11L, "Lime Juice", IngredientCategory.JUICES_MIXERS, false),
                amount = "1 oz",
                sortOrder = 1
            )
        )
    )
    @Test
    fun `full backup codec v2 round trips multiple bar shelves and active flag`() {
        val negroni = sampleNegroni(isFavorite = true)
        val ingredients = listOf(
            Ingredient(1L, "Gin", IngredientCategory.SPIRITS, isOnHand = true),
            Ingredient(2L, "Campari", IngredientCategory.LIQUEURS, isOnHand = false),
            Ingredient(3L, "Mezcal", IngredientCategory.SPIRITS, isOnHand = false)
        )
        val shelves = listOf(
            BarShelfExportItem(
                name = "My Bar",
                isActive = true,
                onHandIngredients = listOf("Gin")
            ),
            BarShelfExportItem(
                name = "Cabin",
                isActive = false,
                onHandIngredients = listOf("Campari", "Mezcal")
            )
        )

        val json = CocktailBackupCodec.encodeFullBackup(
            cocktails = listOf(negroni),
            ingredients = ingredients,
            barShelves = shelves,
            exportedAt = 999L
        )
        val decoded = CocktailBackupCodec.decode(json).getOrThrow()

        assertEquals(2, decoded.schemaVersion)
        assertEquals(2, decoded.barShelves.size)
        assertEquals("My Bar", decoded.barShelves[0].name)
        assertTrue(decoded.barShelves[0].isActive)
        assertEquals(listOf("Gin"), decoded.barShelves[0].onHandIngredients)
        assertEquals("Cabin", decoded.barShelves[1].name)
        assertFalse(decoded.barShelves[1].isActive)
        assertEquals(listOf("Campari", "Mezcal"), decoded.barShelves[1].onHandIngredients)
    }

    @Test
    fun `legacy v1 backup json without barShelves still decodes cleanly`() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "type": "backup",
              "exportedAt": 12345,
              "recipes": [],
              "barIngredients": [
                { "name": "Gin", "category": "SPIRITS", "isOnHand": true },
                { "name": "Campari", "category": "LIQUEURS", "isOnHand": false }
              ]
            }
        """.trimIndent()

        val decoded = CocktailBackupCodec.decode(v1Json).getOrThrow()
        assertEquals(1, decoded.schemaVersion)
        assertTrue(decoded.barShelves.isEmpty())
        assertEquals(2, decoded.barIngredients.size)
        assertTrue(decoded.barIngredients.first { it.name == "Gin" }.isOnHand)
    }

    @Test
    fun `encodeRecipes round-trips multiple recipes and preserves blank baseSpirit`() {
        val mocktail = Cocktail(
            id = 10L,
            name = "Zero Proof Fizz",
            description = "Refreshing citrus fizz",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Lime wheel",
            instructions = listOf("Build over ice and top with soda."),
            isFavorite = true,
            isCustom = true,
            ingredients = listOf(
                CocktailIngredientItem(
                    ingredient = Ingredient(1L, "Lime Juice", IngredientCategory.JUICES_MIXERS, isOnHand = false),
                    amount = "1 oz",
                    isOptional = false,
                    sortOrder = 0
                )
            )
        )
        val spritz = Cocktail(
            id = 11L,
            name = "Aperol Spritz",
            description = "Bright aperitivo",
            category = CocktailCategory.SPRITZ,
            baseSpirit = "Aperol",
            glassware = GlasswareType.WINE,
            garnish = "Orange slice",
            instructions = listOf("Build over ice."),
            isFavorite = false,
            isCustom = false,
            ingredients = listOf(
                CocktailIngredientItem(
                    ingredient = Ingredient(2L, "Aperol", IngredientCategory.LIQUEURS, isOnHand = false),
                    amount = "2 oz",
                    isOptional = false,
                    sortOrder = 0
                )
            )
        )

        val json = CocktailBackupCodec.encodeRecipes(
            cocktails = listOf(mocktail, spritz),
            exportedAt = 42_000L
        )
        val decoded = CocktailBackupCodec.decode(json).getOrThrow()

        assertEquals(BackupPayloadType.RECIPE, decoded.type)
        assertTrue(decoded.isMultiRecipeShare)
        assertEquals(2, decoded.recipes.size)
        assertEquals("", decoded.recipes[0].baseSpirit)
        assertEquals("", decoded.recipes[0].toDraft().baseSpirit)
        assertEquals("Aperol", decoded.recipes[1].baseSpirit)
    }

    @Test
    fun backupRoundTripPreservesMultipleStylesAndCustomStyleDefaultColors() {
        val customStyles = listOf(
            CustomStyle(id = 1L, name = "Smoky", defaultColor = DrinkColor.ESPRESSO),
            CustomStyle(id = 2L, name = "Spritz", defaultColor = DrinkColor.PEACH)
        )
        val recipe = Cocktail(
            id = 42L,
            name = "Smoky Sunset",
            description = "Layered citrus and smoke",
            category = CocktailCategory.SOUR,
            styles = listOf("Smoky", CocktailCategory.SOUR.displayName, "Spritz"),
            primaryStyleColor = DrinkColor.ESPRESSO,
            baseSpirit = "Mezcal",
            glassware = GlasswareType.ROCKS,
            iconColor = null,
            garnish = "Grapefruit peel",
            instructions = listOf("Shake with ice", "Strain over a large cube"),
            isFavorite = true,
            isCustom = true,
            ingredients = listOf(
                CocktailIngredientItem(
                    Ingredient(1L, "Mezcal", IngredientCategory.SPIRITS, isOnHand = true),
                    "2 oz"
                )
            )
        )
        val payload = CocktailBackupPayload(
            type = BackupPayloadType.BACKUP,
            exportedAt = 1_700_000_000_000L,
            recipes = listOf(recipe.toExportItem(includeFavorite = true)),
            barIngredients = emptyList(),
            customStyles = customStyles.map { it.toExportItem() }
        )

        val encoded = CocktailBackupCodec.encodePayload(payload)
        val decoded = CocktailBackupCodec.decode(encoded).getOrThrow()

        assertEquals(2, decoded.customStyles.size)
        assertEquals("Smoky", decoded.customStyles[0].name)
        assertEquals(DrinkColor.ESPRESSO, decoded.customStyles[0].defaultColor)
        assertEquals("Spritz", decoded.customStyles[1].name)
        assertEquals(DrinkColor.PEACH, decoded.customStyles[1].defaultColor)
        assertEquals(listOf("Smoky", "Sour", "Spritz"), decoded.recipes.single().styles)
        assertEquals(listOf("Smoky", "Sour", "Spritz"), decoded.recipes.single().toDraft().styles)

        val formatted = RecipeTextFormatter.format(recipe)
        assertTrue(formatted.contains("Smoky / Sour / Spritz"))

        // Styleless recipe round-trips with empty styles list and clean formatted text
        val styleless = recipe.copy(id = 43L, name = "Plain Sipper", styles = emptyList(), primaryStyleColor = null)
        val stylelessEncoded = CocktailBackupCodec.encodeSingleRecipe(styleless)
        val stylelessDecoded = CocktailBackupCodec.decode(stylelessEncoded).getOrThrow()
        assertEquals(emptyList<String>(), stylelessDecoded.recipes.single().styles)
        assertEquals(emptyList<String>(), stylelessDecoded.recipes.single().toDraft().styles)
        val stylelessText = RecipeTextFormatter.format(styleless)
        assertFalse(stylelessText.contains("• •"))
        assertTrue(stylelessText.lines()[1].startsWith("Rocks Glass"))
    }
}

private class InMemoryTransferRepository : CocktailRepository {
    private var nextIngredientId = 1L
    private var nextCocktailId = 1L
    private var nextShelfId = 2L
    private var nextStyleId = 1L
    private val shelvesFlow = MutableStateFlow(
        listOf(BarShelf(id = 1L, name = DEFAULT_BAR_SHELF_NAME, isActive = true, onHandCount = 0))
    )
    private val ingredientsFlow = MutableStateFlow<List<Ingredient>>(emptyList())
    private val cocktailsFlow = MutableStateFlow<List<Cocktail>>(emptyList())
    private val customStylesFlow = MutableStateFlow<List<CustomStyle>>(emptyList())

    override fun observeBarShelves(): Flow<List<BarShelf>> = shelvesFlow
    override fun observeActiveShelf(): Flow<BarShelf?> = shelvesFlow.map { it.firstOrNull { s -> s.isActive } }
    override suspend fun setActiveShelf(shelfId: Long) {
        shelvesFlow.value = shelvesFlow.value.map { it.copy(isActive = it.id == shelfId) }
    }
    override suspend fun createShelf(
        name: String,
        copyFromShelfId: Long?,
        activate: Boolean
    ): ShelfOperationResult {
        val id = nextShelfId++
        shelvesFlow.value = shelvesFlow.value.map { if (activate) it.copy(isActive = false) else it } +
            BarShelf(id = id, name = name.trim(), isActive = activate)
        return ShelfOperationResult.Success(id)
    }
    override suspend fun renameShelf(shelfId: Long, newName: String): ShelfOperationResult =
        ShelfOperationResult.Success(shelfId)
    override suspend fun deleteShelf(shelfId: Long): ShelfOperationResult =
        ShelfOperationResult.Success(shelfId)

    override fun observeAllCocktails(): Flow<List<Cocktail>> = cocktailsFlow
    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> =
        cocktailsFlow.map { list -> list.find { it.id == cocktailId } }
    override fun observeAllIngredients(): Flow<List<Ingredient>> = ingredientsFlow
    override fun observeCustomStyles(): Flow<List<CustomStyle>> = customStylesFlow
    override suspend fun createCustomStyle(name: String, defaultColor: DrinkColor): StyleOperationResult {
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
        return StyleOperationResult.Success(updated)
    }
    override suspend fun deleteCustomStyle(styleId: Long) {
        customStylesFlow.value = customStylesFlow.value.filterNot { it.id == styleId }
    }
    override suspend fun getCocktail(cocktailId: Long): Cocktail? =
        cocktailsFlow.value.find { it.id == cocktailId }

    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) {
        cocktailsFlow.value = cocktailsFlow.value.map {
            if (it.id == cocktailId) it.copy(isFavorite = isFavorite) else it
        }
    }

    override suspend fun setFavorites(cocktailIds: Collection<Long>, isFavorite: Boolean) {
        val idSet = cocktailIds.toSet()
        cocktailsFlow.value = cocktailsFlow.value.map {
            if (it.id in idSet) it.copy(isFavorite = isFavorite) else it
        }
    }

    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) {
        ingredientsFlow.value = ingredientsFlow.value.map {
            if (it.id == ingredientId) it.copy(isOnHand = isOnHand) else it
        }
    }

    override suspend fun clearAllOnHandIngredients() {
        ingredientsFlow.value = ingredientsFlow.value.map { it.copy(isOnHand = false) }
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
    ): IngredientOperationResult = IngredientOperationResult.Success

    override suspend fun deleteIngredient(ingredientId: Long) {
        ingredientsFlow.value = ingredientsFlow.value.filterNot { it.id == ingredientId }
    }

    override suspend fun mergeIngredients(
        sourceIngredientId: Long,
        targetIngredientId: Long
    ): IngredientOperationResult = IngredientOperationResult.Success

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        val id = draft.id ?: nextCocktailId++
        val items = draft.ingredients.mapIndexed { idx, ingDraft: CocktailIngredientDraft ->
            val ingId = addIngredient(ingDraft.ingredientName, ingDraft.ingredientCategory, false)
            val ing = ingredientsFlow.value.first { it.id == ingId }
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
            garnish = draft.garnish,
            instructions = draft.instructions,
            isFavorite = draft.isFavorite,
            isCustom = draft.isCustom,
            ingredients = items
        )
        cocktailsFlow.value = (cocktailsFlow.value.filterNot { it.id == id } + cocktail)
            .sortedBy { it.name.lowercase() }
        return id
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        cocktailsFlow.value = cocktailsFlow.value.filterNot { it.id == cocktailId }
    }

    override suspend fun deleteCocktails(cocktailIds: Collection<Long>) {
        val idSet = cocktailIds.toSet()
        cocktailsFlow.value = cocktailsFlow.value.filterNot { it.id in idSet }
    }

    override suspend fun exportFullBackup(): CocktailBackupPayload = CocktailBackupPayload(
        type = BackupPayloadType.BACKUP,
        exportedAt = 0L,
        recipes = cocktailsFlow.value.map { it.toExportItem(includeFavorite = true) },
        barIngredients = ingredientsFlow.value.map { it.toExportItem() },
        customStyles = customStylesFlow.value.map { it.toExportItem() }
    )

    override suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview {
        val existingNames = cocktailsFlow.value.map { it.name.trim().lowercase() }.toSet()
        var newCount = 0
        var matchingCount = 0
        payload.recipes.forEach { recipe ->
            if (recipe.name.trim().lowercase() in existingNames) matchingCount++ else newCount++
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
        var inv = 0
        var onHand = 0
        var singleId: Long? = null
        val isFullBackup = payload.type == BackupPayloadType.BACKUP

        when (mode) {
            ImportMode.REPLACE_ALL -> {
                cocktailsFlow.value = emptyList()
                ingredientsFlow.value = emptyList()
                payload.barIngredients.forEach { item ->
                    val id = addIngredient(item.name, item.category, item.isOnHand)
                    setIngredientOnHand(id, item.isOnHand)
                    inv++
                    if (item.isOnHand) onHand++
                }
                payload.recipes.forEach { recipe ->
                    val id = saveCocktail(recipe.toDraft(isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false))
                    added++
                    if (payload.recipes.size == 1) singleId = id
                }
            }

            ImportMode.MERGE_UPDATE -> {
                payload.barIngredients.forEach { item ->
                    val normalized = normalizeIngredientName(item.name)
                    val existing = ingredientsFlow.value.find { normalizeIngredientName(it.name) == normalized }
                    if (existing != null) {
                        ingredientsFlow.value = ingredientsFlow.value.map {
                            if (it.id == existing.id) it.copy(category = item.category, isOnHand = item.isOnHand) else it
                        }
                    } else {
                        addIngredient(item.name, item.category, item.isOnHand)
                    }
                    inv++
                    if (item.isOnHand) onHand++
                }
                payload.recipes.forEach { recipe ->
                    val existing = cocktailsFlow.value.find {
                        it.name.trim().equals(recipe.name.trim(), ignoreCase = true)
                    }
                    val id = if (existing != null) {
                        updated++
                        saveCocktail(
                            recipe.toDraft(
                                existingId = existing.id,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else existing.isFavorite
                            )
                        )
                    } else {
                        added++
                        saveCocktail(
                            recipe.toDraft(
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false
                            )
                        )
                    }
                    if (payload.recipes.size == 1) singleId = id
                }
            }

            ImportMode.IMPORT_AS_COPY -> {
                val existingNames = cocktailsFlow.value.map { it.name.trim().lowercase() }.toMutableSet()
                payload.recipes.forEach { recipe ->
                    val base = recipe.name.trim()
                    val name = if (base.lowercase() !in existingNames) base else "$base (Imported)"
                    existingNames.add(name.lowercase())
                    val id = saveCocktail(
                        recipe.toDraft(
                            overrideName = name,
                            isFavoriteOverride = false,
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
            totalInventoryRestored = inv,
            onHandRestored = onHand,
            shelvesRestored = payload.barShelves.size,
            singleImportedCocktailId = singleId
        )
    }

    override fun observeStarterLibraryImported(): Flow<Boolean> = MutableStateFlow(false)

    override suspend fun importStarterLibrary(): StarterImportResult =
        StarterImportResult(addedRecipes = 0, skippedExistingRecipes = 0, addedIngredients = 0)

    override suspend fun resolveInitialStartup(): Boolean = false

    override suspend fun completeInitialSetup(preloadStarterData: Boolean) = Unit

    override suspend fun seedIfEmpty() = Unit
}
