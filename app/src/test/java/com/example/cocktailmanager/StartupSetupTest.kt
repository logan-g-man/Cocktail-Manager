package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.data.repository.ShelfOperationResult
import com.example.cocktailmanager.data.repository.StarterImportResult
import com.example.cocktailmanager.data.repository.StartupMode
import com.example.cocktailmanager.data.repository.StartupResolution
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.data.repository.decideStartupResolution
import com.example.cocktailmanager.data.transfer.CocktailBackupPayload
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.onboarding.StartupOption
import com.example.cocktailmanager.ui.onboarding.StartupPhase
import com.example.cocktailmanager.ui.onboarding.StartupViewModel
import com.example.cocktailmanager.ui.transfer.BackupTransferViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupSetupTest {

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
    fun decideStartupResolution_brandNewInstall_needsChoice() {
        val result = decideStartupResolution(
            savedMode = null,
            savedSeedVersion = null,
            existingCocktailCount = 0,
            existingIngredientCount = 0,
            currentSeedVersion = 2
        )
        assertEquals(StartupResolution.NeedsChoice, result)
    }

    @Test
    fun decideStartupResolution_existingV1User_skipsChoiceAndUpdatesSeed() {
        val result = decideStartupResolution(
            savedMode = null,
            savedSeedVersion = 1,
            existingCocktailCount = 12,
            existingIngredientCount = 30,
            currentSeedVersion = 2
        )
        assertEquals(
            StartupResolution.Ready(
                persistMode = StartupMode.PRELOADED,
                applySeedUpdatesFromVersion = 1
            ),
            result
        )
    }

    @Test
    fun decideStartupResolution_existingUserWithRecipesOnly_skipsChoiceAndPersistsPreloaded() {
        val result = decideStartupResolution(
            savedMode = null,
            savedSeedVersion = null,
            existingCocktailCount = 5,
            existingIngredientCount = 0,
            currentSeedVersion = 2
        )
        assertEquals(
            StartupResolution.Ready(
                persistMode = StartupMode.PRELOADED,
                applySeedUpdatesFromVersion = 1
            ),
            result
        )
    }

    @Test
    fun decideStartupResolution_existingUserWithIngredientsOnly_skipsChoice() {
        val result = decideStartupResolution(
            savedMode = null,
            savedSeedVersion = null,
            existingCocktailCount = 0,
            existingIngredientCount = 3,
            currentSeedVersion = 2
        )
        assertEquals(
            StartupResolution.Ready(
                persistMode = StartupMode.PRELOADED,
                applySeedUpdatesFromVersion = 1
            ),
            result
        )
    }

    @Test
    fun decideStartupResolution_existingV2UserWhoClearedAllData_skipsChoiceWithoutReseeding() {
        val result = decideStartupResolution(
            savedMode = null,
            savedSeedVersion = 2,
            existingCocktailCount = 0,
            existingIngredientCount = 0,
            currentSeedVersion = 2
        )
        assertEquals(
            StartupResolution.Ready(
                persistMode = StartupMode.PRELOADED,
                applySeedUpdatesFromVersion = null
            ),
            result
        )
    }

    @Test
    fun decideStartupResolution_returningPreloadedUser_onlyAppliesFutureSeedUpdates() {
        val upToDate = decideStartupResolution(
            savedMode = StartupMode.PRELOADED,
            savedSeedVersion = 2,
            existingCocktailCount = 0,
            existingIngredientCount = 0,
            currentSeedVersion = 2
        )
        assertEquals(
            StartupResolution.Ready(persistMode = null, applySeedUpdatesFromVersion = null),
            upToDate
        )

        val bumpedVersion = decideStartupResolution(
            savedMode = StartupMode.PRELOADED,
            savedSeedVersion = 2,
            existingCocktailCount = 20,
            existingIngredientCount = 40,
            currentSeedVersion = 3
        )
        assertEquals(
            StartupResolution.Ready(persistMode = null, applySeedUpdatesFromVersion = 2),
            bumpedVersion
        )
    }

    @Test
    fun decideStartupResolution_returningFreshUser_neverSeedsEvenOnFutureVersions() {
        val result = decideStartupResolution(
            savedMode = StartupMode.FRESH,
            savedSeedVersion = null,
            existingCocktailCount = 0,
            existingIngredientCount = 0,
            currentSeedVersion = 99
        )
        assertEquals(
            StartupResolution.Ready(persistMode = null, applySeedUpdatesFromVersion = null),
            result
        )
    }

    @Test
    fun seedData_countsMatchInitialRecipes() {
        val expectedIngredients = SeedData.initialRecipes
            .flatMap { it.ingredients }
            .map { normalizeIngredientName(it.ingredientName) }
            .filter { it.isNotEmpty() }
            .toSet()
            .size
        assertEquals(SeedData.initialRecipes.size, SeedData.starterRecipeCount)
        assertEquals(expectedIngredients, SeedData.starterIngredientCount)
        assertTrue(SeedData.starterRecipeCount > 0)
        assertTrue(SeedData.starterIngredientCount > 0)
    }

    @Test
    fun startupViewModel_existingUser_transitionsDirectlyToReady() = runTest(testDispatcher) {
        val repo = StartupStubRepository(needsChoice = false)
        val viewModel = StartupViewModel(repo, ioDispatcher = testDispatcher)

        assertEquals(StartupPhase.LOADING, viewModel.uiState.value.phase)
        advanceUntilIdle()

        assertEquals(StartupPhase.READY, viewModel.uiState.value.phase)
        assertTrue(repo.recordedChoices.isEmpty())
    }

    @Test
    fun startupViewModel_freshInstall_preloadChoiceCompletesSetup() = runTest(testDispatcher) {
        val repo = StartupStubRepository(needsChoice = true)
        val viewModel = StartupViewModel(repo, ioDispatcher = testDispatcher)
        advanceUntilIdle()

        assertEquals(StartupPhase.CHOOSE_SETUP, viewModel.uiState.value.phase)

        viewModel.choosePreloadStarterData()
        advanceUntilIdle()

        assertEquals(listOf(true), repo.recordedChoices)
        assertEquals(StartupPhase.READY, viewModel.uiState.value.phase)
        assertFalse(viewModel.uiState.value.isApplyingChoice)
    }

    @Test
    fun startupViewModel_freshInstall_startFreshChoiceCompletesSetup() = runTest(testDispatcher) {
        val repo = StartupStubRepository(needsChoice = true)
        val viewModel = StartupViewModel(repo, ioDispatcher = testDispatcher)
        advanceUntilIdle()

        assertEquals(StartupPhase.CHOOSE_SETUP, viewModel.uiState.value.phase)

        viewModel.chooseStartFresh()
        advanceUntilIdle()

        assertEquals(listOf(false), repo.recordedChoices)
        assertEquals(StartupPhase.READY, viewModel.uiState.value.phase)
        assertFalse(viewModel.uiState.value.isApplyingChoice)
    }

    @Test
    fun startupViewModel_ignoresDoubleTapWhileApplyingChoice() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val repo = StartupStubRepository(needsChoice = true, completeGate = gate)
        val viewModel = StartupViewModel(repo, ioDispatcher = testDispatcher)
        advanceUntilIdle()

        viewModel.choosePreloadStarterData()
        assertTrue(viewModel.uiState.value.isApplyingChoice)
        assertEquals(StartupOption.PRELOAD, viewModel.uiState.value.selectedOption)

        // Second tap while in flight should be ignored
        viewModel.chooseStartFresh()
        assertEquals(StartupOption.PRELOAD, viewModel.uiState.value.selectedOption)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(true), repo.recordedChoices)
        assertEquals(StartupPhase.READY, viewModel.uiState.value.phase)
    }

    @Test
    fun startupViewModel_resetsSelectionIfSetupFails() = runTest(testDispatcher) {
        val repo = StartupStubRepository(needsChoice = true, failOnComplete = true)
        val viewModel = StartupViewModel(repo, ioDispatcher = testDispatcher)
        advanceUntilIdle()

        viewModel.choosePreloadStarterData()
        advanceUntilIdle()

        assertEquals(StartupPhase.CHOOSE_SETUP, viewModel.uiState.value.phase)
        assertFalse(viewModel.uiState.value.isApplyingChoice)
        assertNull(viewModel.uiState.value.selectedOption)
    }

    @Test
    fun backupTransferViewModel_importStarterLibrary_reportsAddedCounts() = runTest(testDispatcher) {
        val repo = StartupStubRepository(
            needsChoice = false,
            starterImportResult = StarterImportResult(
                addedRecipes = 30,
                skippedExistingRecipes = 0,
                addedIngredients = 48
            )
        )
        val viewModel = BackupTransferViewModel(repo)

        viewModel.importStarterLibrary()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isBusy)
        assertEquals(
            "Imported 30 starter recipes • 48 ingredients",
            viewModel.uiState.value.feedback?.message
        )
    }

    @Test
    fun backupTransferViewModel_importStarterLibrary_reportsAlreadyInBarWhenNothingAdded() =
        runTest(testDispatcher) {
            val repo = StartupStubRepository(
                needsChoice = false,
                starterImportResult = StarterImportResult(
                    addedRecipes = 0,
                    skippedExistingRecipes = 30,
                    addedIngredients = 0
                )
            )
            val viewModel = BackupTransferViewModel(repo)

            viewModel.importStarterLibrary()
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isBusy)
            assertEquals(
                "Starter library is already in your bar",
                viewModel.uiState.value.feedback?.message
            )
        }

    @Test
    fun backupTransferViewModel_importStarterLibrary_reportsErrorOnFailure() = runTest(testDispatcher) {
        val repo = StartupStubRepository(
            needsChoice = false,
            failOnStarterImport = true
        )
        val viewModel = BackupTransferViewModel(repo)

        viewModel.importStarterLibrary()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isBusy)
        assertEquals(
            "Failed to import starter library.",
            viewModel.uiState.value.feedback?.message
        )
    }

    @Test
    fun backupTransferViewModel_tracksStarterLibraryImportedState() = runTest(testDispatcher) {
        val repo = StartupStubRepository(
            needsChoice = false,
            initiallyImportedStarter = false,
            starterImportResult = StarterImportResult(
                addedRecipes = 30,
                skippedExistingRecipes = 0,
                addedIngredients = 48
            )
        )
        val viewModel = BackupTransferViewModel(repo)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isStarterLibraryImported)

        viewModel.importStarterLibrary()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isStarterLibraryImported)
    }

    @Test
    fun backupTransferViewModel_hidesStarterImportWhenAlreadyPreloaded() = runTest(testDispatcher) {
        val repo = StartupStubRepository(
            needsChoice = false,
            initiallyImportedStarter = true
        )
        val viewModel = BackupTransferViewModel(repo)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isStarterLibraryImported)
    }
}

private class StartupStubRepository(
    private val needsChoice: Boolean,
    private val completeGate: CompletableDeferred<Unit>? = null,
    private val failOnComplete: Boolean = false,
    private val starterImportResult: StarterImportResult = StarterImportResult(0, 0, 0),
    private val failOnStarterImport: Boolean = false,
    initiallyImportedStarter: Boolean = false
) : CocktailRepository {
    val recordedChoices = mutableListOf<Boolean>()
    private val starterImported = MutableStateFlow(initiallyImportedStarter)

    override fun observeStarterLibraryImported(): Flow<Boolean> = starterImported.asStateFlow()

    override suspend fun resolveInitialStartup(): Boolean = needsChoice

    override suspend fun completeInitialSetup(preloadStarterData: Boolean) {
        completeGate?.await()
        if (failOnComplete) error("Simulated failure")
        recordedChoices += preloadStarterData
        starterImported.value = preloadStarterData
    }

    override suspend fun importStarterLibrary(): StarterImportResult {
        if (failOnStarterImport) error("Simulated starter import failure")
        starterImported.value = true
        return starterImportResult
    }

    override suspend fun seedIfEmpty() = Unit
    override fun observeBarShelves(): Flow<List<BarShelf>> = emptyFlow()
    override fun observeActiveShelf(): Flow<BarShelf?> = emptyFlow()
    override suspend fun setActiveShelf(shelfId: Long) = Unit
    override suspend fun createShelf(name: String, copyFromShelfId: Long?, activate: Boolean): ShelfOperationResult =
        ShelfOperationResult.Invalid("Not implemented")
    override suspend fun renameShelf(shelfId: Long, newName: String): ShelfOperationResult =
        ShelfOperationResult.Invalid("Not implemented")
    override suspend fun deleteShelf(shelfId: Long): ShelfOperationResult =
        ShelfOperationResult.Invalid("Not implemented")
    override fun observeAllCocktails(): Flow<List<Cocktail>> = emptyFlow()
    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> = emptyFlow()
    override fun observeAllIngredients(): Flow<List<Ingredient>> = emptyFlow()
    override fun observeCustomStyles(): Flow<List<CustomStyle>> = emptyFlow()
    override suspend fun createCustomStyle(name: String, defaultColor: DrinkColor): StyleOperationResult =
        StyleOperationResult.Invalid("Not implemented")
    override suspend fun updateCustomStyle(
        styleId: Long,
        newName: String,
        newDefaultColor: DrinkColor
    ): StyleOperationResult = StyleOperationResult.Invalid("Not implemented")
    override suspend fun deleteCustomStyle(styleId: Long) = Unit
    override suspend fun getCocktail(cocktailId: Long): Cocktail? = null
    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) = Unit
    override suspend fun setFavorites(cocktailIds: Collection<Long>, isFavorite: Boolean) = Unit
    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) = Unit
    override suspend fun clearAllOnHandIngredients() = Unit
    override suspend fun addIngredient(name: String, category: IngredientCategory, isOnHand: Boolean): Long = 0L
    override suspend fun renameIngredient(ingredientId: Long, newName: String, newCategory: IngredientCategory?): IngredientOperationResult =
        IngredientOperationResult.Invalid("Not implemented")
    override suspend fun deleteIngredient(ingredientId: Long) = Unit
    override suspend fun mergeIngredients(sourceIngredientId: Long, targetIngredientId: Long): IngredientOperationResult =
        IngredientOperationResult.Invalid("Not implemented")
    override suspend fun saveCocktail(draft: CocktailDraft): Long = 0L
    override suspend fun deleteCocktail(cocktailId: Long) = Unit
    override suspend fun deleteCocktails(cocktailIds: Collection<Long>) = Unit
    override suspend fun exportFullBackup(): CocktailBackupPayload = error("Not implemented")
    override suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview = error("Not implemented")
    override suspend fun importBackup(payload: CocktailBackupPayload, mode: ImportMode): ImportResult = error("Not implemented")
}
