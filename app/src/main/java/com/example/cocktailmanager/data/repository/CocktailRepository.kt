package com.example.cocktailmanager.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import com.example.cocktailmanager.data.local.CocktailDatabase
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.local.RecipeTextSanitizer
import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.local.entity.BarShelfEntity
import com.example.cocktailmanager.data.local.entity.BarShelfIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.CocktailEntity
import com.example.cocktailmanager.data.local.entity.CocktailIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.CustomStyleEntity
import com.example.cocktailmanager.data.local.entity.IngredientEntity
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.local.entity.toDomain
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
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.findBuiltInCategoryByStyleName
import com.example.cocktailmanager.domain.model.resolvePrimaryBuiltInCategory
import com.example.cocktailmanager.ui.shopping.ShoppingPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface IngredientOperationResult {
    data object Success : IngredientOperationResult
    data class DuplicateName(val existing: Ingredient) : IngredientOperationResult
    data class Invalid(val message: String) : IngredientOperationResult
}

sealed interface ShelfOperationResult {
    data class Success(val shelfId: Long) : ShelfOperationResult
    data class DuplicateName(val existingName: String) : ShelfOperationResult
    data object CannotDeleteLastShelf : ShelfOperationResult
    data class Invalid(val message: String) : ShelfOperationResult
}

sealed interface StyleOperationResult {
    data class Success(val style: CustomStyle) : StyleOperationResult
    data class DuplicateName(val existingName: String) : StyleOperationResult
    data class Invalid(val message: String) : StyleOperationResult
}

interface CocktailRepository {
    fun observeBarShelves(): Flow<List<BarShelf>>
    fun observeActiveShelf(): Flow<BarShelf?>
    suspend fun setActiveShelf(shelfId: Long)
    suspend fun createShelf(
        name: String,
        copyFromShelfId: Long? = null,
        activate: Boolean = true
    ): ShelfOperationResult
    suspend fun renameShelf(shelfId: Long, newName: String): ShelfOperationResult
    suspend fun deleteShelf(shelfId: Long): ShelfOperationResult

    fun observeCustomStyles(): Flow<List<CustomStyle>>
    suspend fun createCustomStyle(name: String, defaultColor: DrinkColor): StyleOperationResult
    suspend fun updateCustomStyle(
        styleId: Long,
        newName: String,
        newDefaultColor: DrinkColor
    ): StyleOperationResult
    suspend fun deleteCustomStyle(styleId: Long)

    fun observeAllCocktails(): Flow<List<Cocktail>>
    fun observeCocktail(cocktailId: Long): Flow<Cocktail?>
    fun observeAllIngredients(): Flow<List<Ingredient>>
    suspend fun getCocktail(cocktailId: Long): Cocktail?
    suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean)
    suspend fun setFavorites(cocktailIds: Collection<Long>, isFavorite: Boolean)
    suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean)
    suspend fun clearAllOnHandIngredients()
    suspend fun addIngredient(
        name: String,
        category: IngredientCategory,
        isOnHand: Boolean = true
    ): Long
    suspend fun renameIngredient(
        ingredientId: Long,
        newName: String,
        newCategory: IngredientCategory? = null
    ): IngredientOperationResult
    suspend fun deleteIngredient(ingredientId: Long)
    suspend fun mergeIngredients(
        sourceIngredientId: Long,
        targetIngredientId: Long
    ): IngredientOperationResult
    suspend fun saveCocktail(draft: CocktailDraft): Long
    suspend fun deleteCocktail(cocktailId: Long)
    suspend fun deleteCocktails(cocktailIds: Collection<Long>)
    suspend fun exportFullBackup(): CocktailBackupPayload
    suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview
    suspend fun importBackup(payload: CocktailBackupPayload, mode: ImportMode): ImportResult
    fun observeStarterLibraryImported(): Flow<Boolean>
    suspend fun importStarterLibrary(): StarterImportResult
    suspend fun resolveInitialStartup(): Boolean
    suspend fun completeInitialSetup(preloadStarterData: Boolean)
    suspend fun seedIfEmpty()
}

data class StarterImportResult(
    val addedRecipes: Int,
    val skippedExistingRecipes: Int,
    val addedIngredients: Int
)

enum class StartupMode(val prefValue: String) {
    PRELOADED("preloaded"),
    FRESH("fresh");

    companion object {
        fun fromPrefValue(raw: String?): StartupMode? =
            entries.firstOrNull { it.prefValue == raw }
    }
}

internal sealed interface StartupResolution {
    data object NeedsChoice : StartupResolution
    data class Ready(
        val persistMode: StartupMode? = null,
        val applySeedUpdatesFromVersion: Int? = null
    ) : StartupResolution
}

internal fun decideStartupResolution(
    savedMode: StartupMode?,
    savedSeedVersion: Int?,
    existingCocktailCount: Int,
    existingIngredientCount: Int,
    currentSeedVersion: Int = SeedData.CURRENT_SEED_VERSION
): StartupResolution {
    return when (savedMode) {
        StartupMode.FRESH -> StartupResolution.Ready()
        StartupMode.PRELOADED -> {
            val applied = savedSeedVersion ?: 1
            val updateFrom = applied.takeIf { it < currentSeedVersion }
            StartupResolution.Ready(applySeedUpdatesFromVersion = updateFrom)
        }
        null -> {
            val isExistingUser = savedSeedVersion != null ||
                existingCocktailCount > 0 ||
                existingIngredientCount > 0
            if (isExistingUser) {
                val applied = savedSeedVersion ?: 1
                val updateFrom = applied.takeIf { it < currentSeedVersion }
                StartupResolution.Ready(
                    persistMode = StartupMode.PRELOADED,
                    applySeedUpdatesFromVersion = updateFrom
                )
            } else {
                StartupResolution.NeedsChoice
            }
        }
    }
}

class RoomCocktailRepository(
    private val database: CocktailDatabase,
    private val preferences: SharedPreferences? = null,
    private val onDeleteLocalPhoto: ((String) -> Unit)? = null,
    private val onEncodeLocalPhoto: ((String) -> String?)? = null,
    private val onDecodeLocalPhoto: ((String) -> String?)? = null
) : CocktailRepository {

    private val cocktailDao = database.cocktailDao()
    private val ingredientDao = database.ingredientDao()
    private val barShelfDao = database.barShelfDao()
    private val customStyleDao = database.customStyleDao()
    private val seedMutex = Mutex()
    private val starterLibraryImportedFlow = MutableStateFlow(
        StartupMode.fromPrefValue(preferences?.getString(KEY_STARTUP_MODE, null)) == StartupMode.PRELOADED
    )

    override fun observeStarterLibraryImported(): Flow<Boolean> =
        starterLibraryImportedFlow.asStateFlow()

    override fun observeBarShelves(): Flow<List<BarShelf>> =
        barShelfDao.observeAllShelvesWithCount().map { list -> list.map { it.toDomain() } }

    override fun observeActiveShelf(): Flow<BarShelf?> =
        barShelfDao.observeActiveShelfWithCount().map { it?.toDomain() }

    override suspend fun setActiveShelf(shelfId: Long) {
        database.withTransaction {
            val target = barShelfDao.findById(shelfId) ?: return@withTransaction
            if (target.isActive) return@withTransaction
            barShelfDao.clearActiveFlags()
            barShelfDao.setActiveFlag(shelfId)
        }
    }

    override suspend fun createShelf(
        name: String,
        copyFromShelfId: Long?,
        activate: Boolean
    ): ShelfOperationResult {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            return ShelfOperationResult.Invalid("Shelf name cannot be blank")
        }
        val normalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            val existing = barShelfDao.findByNormalizedName(normalized)
            if (existing != null) {
                return@withTransaction ShelfOperationResult.DuplicateName(existing.name)
            }
            val nextSortOrder = barShelfDao.getMaxSortOrder() + 1
            if (activate) {
                barShelfDao.clearActiveFlags()
            }
            val shouldBeActive = activate || barShelfDao.getActiveShelf() == null
            val shelfId = barShelfDao.insertShelf(
                BarShelfEntity(
                    name = cleaned,
                    normalizedName = normalized,
                    sortOrder = nextSortOrder,
                    isActive = shouldBeActive
                )
            )
            if (shelfId == -1L) {
                val collision = barShelfDao.findByNormalizedName(normalized)
                return@withTransaction if (collision != null) {
                    ShelfOperationResult.DuplicateName(collision.name)
                } else {
                    ShelfOperationResult.Invalid("Unable to create shelf")
                }
            }
            if (copyFromShelfId != null && barShelfDao.findById(copyFromShelfId) != null) {
                barShelfDao.copyShelfIngredients(
                    sourceShelfId = copyFromShelfId,
                    targetShelfId = shelfId
                )
            }
            ShelfOperationResult.Success(shelfId)
        }
    }

    override suspend fun renameShelf(shelfId: Long, newName: String): ShelfOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) {
            return ShelfOperationResult.Invalid("Shelf name cannot be blank")
        }
        val normalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            barShelfDao.findById(shelfId)
                ?: return@withTransaction ShelfOperationResult.Invalid("Shelf not found")
            val collision = barShelfDao.findByNormalizedName(normalized)
            if (collision != null && collision.id != shelfId) {
                return@withTransaction ShelfOperationResult.DuplicateName(collision.name)
            }
            barShelfDao.updateShelfName(
                shelfId = shelfId,
                name = cleaned,
                normalizedName = normalized
            )
            ShelfOperationResult.Success(shelfId)
        }
    }

    override suspend fun deleteShelf(shelfId: Long): ShelfOperationResult {
        val result = database.withTransaction {
            val shelves = barShelfDao.getAllShelves()
            val target = shelves.find { it.id == shelfId }
                ?: return@withTransaction ShelfOperationResult.Invalid("Shelf not found")
            if (shelves.size <= 1) {
                return@withTransaction ShelfOperationResult.CannotDeleteLastShelf
            }
            barShelfDao.deleteShelfById(shelfId)
            if (target.isActive) {
                val fallback = shelves.first { it.id != shelfId }
                barShelfDao.clearActiveFlags()
                barShelfDao.setActiveFlag(fallback.id)
            }
            ShelfOperationResult.Success(shelfId)
        }
        if (result is ShelfOperationResult.Success && preferences != null) {
            ShoppingPreferences.clearShelf(preferences, shelfId)
        }
        return result
    }

    override fun observeCustomStyles(): Flow<List<CustomStyle>> =
        customStyleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun createCustomStyle(
        name: String,
        defaultColor: DrinkColor
    ): StyleOperationResult {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            return StyleOperationResult.Invalid("Style name cannot be blank")
        }
        val builtInCollision = findBuiltInCategoryByStyleName(cleaned)
        if (builtInCollision != null) {
            return StyleOperationResult.DuplicateName(builtInCollision.displayName)
        }
        val normalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            val existing = customStyleDao.findByNormalizedName(normalized)
            if (existing != null) {
                return@withTransaction StyleOperationResult.DuplicateName(existing.name)
            }
            val entity = CustomStyleEntity(
                name = cleaned,
                normalizedName = normalized,
                defaultColor = defaultColor
            )
            val id = customStyleDao.insert(entity)
            StyleOperationResult.Success(entity.copy(id = id).toDomain())
        }
    }

    override suspend fun updateCustomStyle(
        styleId: Long,
        newName: String,
        newDefaultColor: DrinkColor
    ): StyleOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) {
            return StyleOperationResult.Invalid("Style name cannot be blank")
        }
        val builtInCollision = findBuiltInCategoryByStyleName(cleaned)
        if (builtInCollision != null) {
            return StyleOperationResult.DuplicateName(builtInCollision.displayName)
        }
        val normalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            val current = customStyleDao.findById(styleId)
                ?: return@withTransaction StyleOperationResult.Invalid("Style not found")
            val existing = customStyleDao.findByNormalizedName(normalized)
            if (existing != null && existing.id != styleId) {
                return@withTransaction StyleOperationResult.DuplicateName(existing.name)
            }
            val updated = current.copy(
                name = cleaned,
                normalizedName = normalized,
                defaultColor = newDefaultColor
            )
            customStyleDao.update(updated)
            if (current.name != cleaned) {
                val oldNormalized = normalizeIngredientName(current.name)
                cocktailDao.getAllCocktailEntities().forEach { cocktail ->
                    if (cocktail.styles.any { normalizeIngredientName(it) == oldNormalized }) {
                        val renamedStyles = cocktail.styles
                            .map { style ->
                                if (normalizeIngredientName(style) == oldNormalized) cleaned else style
                            }
                            .distinctBy { normalizeIngredientName(it) }
                        cocktailDao.updateStylesAndCategory(
                            cocktailId = cocktail.id,
                            styles = renamedStyles,
                            category = resolvePrimaryBuiltInCategory(
                                renamedStyles,
                                fallback = cocktail.category
                            )
                        )
                    }
                }
            }
            StyleOperationResult.Success(updated.toDomain())
        }
    }

    override suspend fun deleteCustomStyle(styleId: Long) {
        database.withTransaction {
            val current = customStyleDao.findById(styleId) ?: return@withTransaction
            val targetNormalized = normalizeIngredientName(current.name)
            cocktailDao.getAllCocktailEntities().forEach { cocktail ->
                if (cocktail.styles.any { normalizeIngredientName(it) == targetNormalized }) {
                    val remainingStyles = cocktail.styles.filterNot {
                        normalizeIngredientName(it) == targetNormalized
                    }
                    cocktailDao.updateStylesAndCategory(
                        cocktailId = cocktail.id,
                        styles = remainingStyles,
                        category = resolvePrimaryBuiltInCategory(
                            remainingStyles,
                            fallback = com.example.cocktailmanager.domain.model.CocktailCategory.CLASSIC
                        )
                    )
                }
            }
            customStyleDao.deleteById(styleId)
        }
    }

    override fun observeAllCocktails(): Flow<List<Cocktail>> = combine(
        cocktailDao.observeAllCocktails(),
        barShelfDao.observeActiveShelfIngredientIds(),
        customStyleDao.observeAll()
    ) { cocktails, activeOnHandIds, customStyles ->
        val onHandSet = activeOnHandIds.toHashSet()
        val styleColors = customStyles.associate { it.normalizedName to it.defaultColor }
        cocktails.map { it.toDomain(onHandSet, styleColors) }
    }

    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> = combine(
        cocktailDao.observeCocktailById(cocktailId),
        barShelfDao.observeActiveShelfIngredientIds(),
        customStyleDao.observeAll()
    ) { cocktail, activeOnHandIds, customStyles ->
        val onHandSet = activeOnHandIds.toHashSet()
        val styleColors = customStyles.associate { it.normalizedName to it.defaultColor }
        cocktail?.toDomain(onHandSet, styleColors)
    }

    override fun observeAllIngredients(): Flow<List<Ingredient>> = combine(
        ingredientDao.observeAllIngredients(),
        barShelfDao.observeActiveShelfIngredientIds()
    ) { ingredients, activeOnHandIds ->
        val onHandSet = activeOnHandIds.toHashSet()
        ingredients.map { it.toDomain(isOnHandOverride = it.id in onHandSet) }
    }

    override suspend fun getCocktail(cocktailId: Long): Cocktail? {
        val entity = cocktailDao.getCocktailById(cocktailId) ?: return null
        val onHandSet = barShelfDao.getActiveShelfIngredientIds().toHashSet()
        val styleColors = customStyleDao.getAll().associate { it.normalizedName to it.defaultColor }
        return entity.toDomain(onHandSet, styleColors)
    }

    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) {
        cocktailDao.setFavorite(cocktailId, isFavorite)
    }

    override suspend fun setFavorites(cocktailIds: Collection<Long>, isFavorite: Boolean) {
        val uniqueIds = cocktailIds.distinct()
        if (uniqueIds.isEmpty()) return
        database.withTransaction {
            uniqueIds.chunked(500).forEach { batch ->
                cocktailDao.setFavorites(batch, isFavorite)
            }
        }
    }

    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) {
        database.withTransaction {
            val activeShelfId = ensureActiveShelfIdInTransaction()
            if (isOnHand) {
                barShelfDao.insertShelfIngredient(
                    BarShelfIngredientCrossRef(
                        shelfId = activeShelfId,
                        ingredientId = ingredientId
                    )
                )
            } else {
                barShelfDao.deleteShelfIngredient(
                    shelfId = activeShelfId,
                    ingredientId = ingredientId
                )
            }
        }
    }

    override suspend fun clearAllOnHandIngredients() {
        database.withTransaction {
            val activeShelfId = ensureActiveShelfIdInTransaction()
            barShelfDao.clearShelfIngredients(activeShelfId)
        }
    }

    override suspend fun addIngredient(
        name: String,
        category: IngredientCategory,
        isOnHand: Boolean
    ): Long {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Ingredient name cannot be blank" }
        val normalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            val existing = ingredientDao.findByNormalizedName(normalized)
            val ingredientId = if (existing != null) {
                existing.id
            } else {
                val insertedId = ingredientDao.insertIngredient(
                    IngredientEntity(
                        name = cleaned,
                        normalizedName = normalized,
                        category = category,
                        isOnHand = false
                    )
                )
                if (insertedId != -1L) {
                    insertedId
                } else {
                    ingredientDao.findByNormalizedName(normalized)?.id
                        ?: error("Failed to resolve ingredient $cleaned")
                }
            }
            if (isOnHand) {
                val activeShelfId = ensureActiveShelfIdInTransaction()
                barShelfDao.insertShelfIngredient(
                    BarShelfIngredientCrossRef(
                        shelfId = activeShelfId,
                        ingredientId = ingredientId
                    )
                )
            }
            ingredientId
        }
    }

    override suspend fun renameIngredient(
        ingredientId: Long,
        newName: String,
        newCategory: IngredientCategory?
    ): IngredientOperationResult {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) {
            return IngredientOperationResult.Invalid("Ingredient name cannot be blank")
        }
        val newNormalized = normalizeIngredientName(cleaned)
        return database.withTransaction {
            val current = ingredientDao.findById(ingredientId)
                ?: return@withTransaction IngredientOperationResult.Invalid("Ingredient not found")
            val targetCategory = newCategory ?: current.category
            val collision = ingredientDao.findByNormalizedName(newNormalized)
            if (collision != null && collision.id != ingredientId) {
                val activeOnHandIds = barShelfDao.getActiveShelfIngredientIds().toHashSet()
                return@withTransaction IngredientOperationResult.DuplicateName(
                    collision.toDomain(isOnHandOverride = collision.id in activeOnHandIds)
                )
            }

            val oldNormalized = current.normalizedName
            ingredientDao.updateIngredient(
                ingredientId = ingredientId,
                name = cleaned,
                normalizedName = newNormalized,
                category = targetCategory
            )

            val allCocktails = cocktailDao.getAllCocktailsWithIngredients()
            allCocktails.forEach { details ->
                if (normalizeIngredientName(details.cocktail.baseSpirit) == oldNormalized) {
                    val updatedBaseSpirit = if (targetCategory.isBaseSpiritOrLiqueur()) {
                        cleaned
                    } else {
                        details.ingredientRefs
                            .sortedBy { it.crossRef.sortOrder }
                            .firstOrNull {
                                it.ingredient.id != ingredientId &&
                                    it.ingredient.category.isBaseSpiritOrLiqueur()
                            }?.ingredient?.name ?: ""
                    }
                    cocktailDao.updateBaseSpirit(details.cocktail.id, updatedBaseSpirit)
                }
            }
            IngredientOperationResult.Success
        }
    }

    override suspend fun deleteIngredient(ingredientId: Long) {
        database.withTransaction {
            val current = ingredientDao.findById(ingredientId) ?: return@withTransaction
            val oldNormalized = current.normalizedName

            val allCocktails = cocktailDao.getAllCocktailsWithIngredients()
            allCocktails.forEach { details ->
                if (normalizeIngredientName(details.cocktail.baseSpirit) == oldNormalized) {
                    val fallbackSpirit = details.ingredientRefs
                        .sortedBy { it.crossRef.sortOrder }
                        .firstOrNull {
                            it.ingredient.id != ingredientId &&
                                it.ingredient.category.isBaseSpiritOrLiqueur()
                        }?.ingredient?.name ?: ""
                    cocktailDao.updateBaseSpirit(details.cocktail.id, fallbackSpirit)
                }
            }

            ingredientDao.deleteIngredientById(ingredientId)
        }
    }

    override suspend fun mergeIngredients(
        sourceIngredientId: Long,
        targetIngredientId: Long
    ): IngredientOperationResult {
        if (sourceIngredientId == targetIngredientId) {
            return IngredientOperationResult.Invalid("Select two different ingredients to merge")
        }
        return database.withTransaction {
            val source = ingredientDao.findById(sourceIngredientId)
                ?: return@withTransaction IngredientOperationResult.Invalid("Source ingredient not found")
            val target = ingredientDao.findById(targetIngredientId)
                ?: return@withTransaction IngredientOperationResult.Invalid("Target ingredient not found")

            // Preserve on-hand state across EVERY shelf where the source ingredient was stocked
            val sourceShelfIds = barShelfDao.getShelfIdsForIngredient(source.id)
            if (sourceShelfIds.isNotEmpty()) {
                barShelfDao.insertShelfIngredients(
                    sourceShelfIds.map { shelfId ->
                        BarShelfIngredientCrossRef(
                            shelfId = shelfId,
                            ingredientId = target.id
                        )
                    }
                )
            }

            val sourceRefs = cocktailDao.getCrossRefsForIngredient(source.id)
            sourceRefs.forEach { sourceRef ->
                val existingTargetRef = cocktailDao.findCrossRef(sourceRef.cocktailId, target.id)
                if (existingTargetRef == null) {
                    cocktailDao.insertCrossRef(
                        sourceRef.copy(ingredientId = target.id)
                    )
                } else {
                    val mergedAmount = existingTargetRef.amount.ifBlank { sourceRef.amount }
                    val mergedOptional = existingTargetRef.isOptional && sourceRef.isOptional
                    if (mergedAmount != existingTargetRef.amount ||
                        mergedOptional != existingTargetRef.isOptional
                    ) {
                        cocktailDao.insertCrossRef(
                            existingTargetRef.copy(
                                amount = mergedAmount,
                                isOptional = mergedOptional
                            )
                        )
                    }
                }
                cocktailDao.deleteCrossRef(sourceRef.cocktailId, source.id)
            }

            val sourceNormalized = source.normalizedName
            val allCocktails = cocktailDao.getAllCocktailsWithIngredients()
            allCocktails.forEach { details ->
                if (normalizeIngredientName(details.cocktail.baseSpirit) == sourceNormalized) {
                    val updatedBaseSpirit = if (target.category.isBaseSpiritOrLiqueur()) {
                        target.name
                    } else {
                        details.ingredientRefs
                            .sortedBy { it.crossRef.sortOrder }
                            .firstOrNull {
                                it.ingredient.id != source.id &&
                                    it.ingredient.category.isBaseSpiritOrLiqueur()
                            }?.ingredient?.name ?: ""
                    }
                    cocktailDao.updateBaseSpirit(details.cocktail.id, updatedBaseSpirit)
                }
            }

            ingredientDao.deleteIngredientById(source.id)
            IngredientOperationResult.Success
        }
    }

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        var orphanedPhotoUri: String? = null
        val savedId = database.withTransaction {
            val previousPhotoUri = draft.id
                ?.takeIf { it > 0L }
                ?.let { cocktailDao.getCocktailEntityById(it)?.imageUri }
            val newPhotoUri = draft.imageUri?.trim()?.takeIf { it.isNotEmpty() }
            val id = saveCocktailInTransaction(draft)
            if (
                previousPhotoUri != null &&
                previousPhotoUri != newPhotoUri &&
                cocktailDao.countCocktailsWithImageUri(previousPhotoUri) == 0
            ) {
                orphanedPhotoUri = previousPhotoUri
            }
            id
        }
        orphanedPhotoUri?.let { onDeleteLocalPhoto?.invoke(it) }
        return savedId
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        deleteCocktails(listOf(cocktailId))
    }

    override suspend fun deleteCocktails(cocktailIds: Collection<Long>) {
        val uniqueIds = cocktailIds.distinct()
        if (uniqueIds.isEmpty()) return
        val orphanedPhotoUris = LinkedHashSet<String>()
        database.withTransaction {
            val candidatePhotoUris = LinkedHashSet<String>()
            uniqueIds.forEach { cocktailId ->
                cocktailDao.getCocktailEntityById(cocktailId)?.imageUri?.let { uri ->
                    candidatePhotoUris.add(uri)
                }
                cocktailDao.deleteCocktailById(cocktailId)
            }
            candidatePhotoUris.forEach { photoUri ->
                if (cocktailDao.countCocktailsWithImageUri(photoUri) == 0) {
                    orphanedPhotoUris.add(photoUri)
                }
            }
        }
        orphanedPhotoUris.forEach { onDeleteLocalPhoto?.invoke(it) }
    }

    override suspend fun exportFullBackup(): CocktailBackupPayload {
        val snapshot = database.withTransaction {
            ensureActiveShelfIdInTransaction()
            val activeOnHandIds = barShelfDao.getActiveShelfIngredientIds().toHashSet()
            val cocktails = cocktailDao.getAllCocktailsWithIngredients()
                .map { it.toDomain(activeOnHandIds) }
                .sortedBy { it.name.lowercase() }
            val ingredientEntities = ingredientDao.getAllIngredients()
            val ingredientNameById = ingredientEntities.associate { it.id to it.name }
            val ingredients = ingredientEntities.map {
                it.toDomain(isOnHandOverride = it.id in activeOnHandIds)
            }
            val shelves = barShelfDao.getAllShelves().map { shelf ->
                val onHandNames = barShelfDao.getIngredientIdsForShelf(shelf.id)
                    .mapNotNull { ingredientNameById[it] }
                    .sortedBy { it.lowercase() }
                BarShelfExportItem(
                    name = shelf.name,
                    isActive = shelf.isActive,
                    onHandIngredients = onHandNames
                )
            }
            val customStyles = customStyleDao.getAll().map { it.toDomain().toExportItem() }
            listOf(cocktails, ingredients, shelves, customStyles)
        }

        @Suppress("UNCHECKED_CAST")
        val cocktails = snapshot[0] as List<Cocktail>
        @Suppress("UNCHECKED_CAST")
        val ingredients = snapshot[1] as List<Ingredient>
        @Suppress("UNCHECKED_CAST")
        val shelves = snapshot[2] as List<BarShelfExportItem>
        @Suppress("UNCHECKED_CAST")
        val customStyles = snapshot[3] as List<com.example.cocktailmanager.data.transfer.CustomStyleExportItem>

        val exportedRecipes = withContext(Dispatchers.IO) {
            cocktails.map {
                it.toExportItem(
                    includeFavorite = true,
                    encodeLocalPhoto = onEncodeLocalPhoto
                )
            }
        }

        return CocktailBackupPayload(
            schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
            type = BackupPayloadType.BACKUP,
            exportedAt = System.currentTimeMillis(),
            recipes = exportedRecipes,
            barIngredients = ingredients.map { it.toExportItem() },
            barShelves = shelves,
            customStyles = customStyles
        )
    }

    override suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview {
        val existingNames = cocktailDao.getAllCocktailNames()
            .map { it.trim().lowercase() }
            .toSet()
        var newCount = 0
        var matchingCount = 0
        val seenInPayload = mutableSetOf<String>()
        payload.recipes.forEach { recipe ->
            val key = recipe.name.trim().lowercase()
            if (key.isEmpty() || !seenInPayload.add(key)) return@forEach
            if (key in existingNames) matchingCount++ else newCount++
        }
        val onHandCount = if (payload.barShelves.isNotEmpty()) {
            val activeShelf = payload.barShelves.firstOrNull { it.isActive }
                ?: payload.barShelves.first()
            activeShelf.onHandIngredients.map { normalizeIngredientName(it) }.toSet().size
        } else {
            payload.barIngredients.count { it.isOnHand }
        }
        return ImportPreview(
            payload = payload,
            newRecipeCount = newCount,
            matchingRecipeCount = matchingCount,
            totalInventoryCount = payload.barIngredients.size,
            onHandInventoryCount = onHandCount,
            shelfCount = payload.barShelves.size,
            customPhotoCount = payload.recipes.count { it.embeddedPhotoBase64 != null }
        )
    }

    override suspend fun importBackup(
        payload: CocktailBackupPayload,
        mode: ImportMode
    ): ImportResult {
        val newlyCreatedPhotoUris = mutableListOf<String>()
        val materializedPhotosByIndex = mutableMapOf<Int, String>()
        if (onDecodeLocalPhoto != null) {
            withContext(Dispatchers.IO) {
                payload.recipes.forEachIndexed { index, recipe ->
                    val encoded = recipe.embeddedPhotoBase64 ?: return@forEachIndexed
                    val savedUri = onDecodeLocalPhoto.invoke(encoded)
                    if (savedUri != null) {
                        materializedPhotosByIndex[index] = savedUri
                        newlyCreatedPhotoUris.add(savedUri)
                    }
                }
            }
        }

        val photosToDeleteAfterCommit = mutableSetOf<String>()

        val result = try {
            database.withTransaction {
                var addedRecipes = 0
                var updatedRecipes = 0
                var totalInventoryRestored = 0
                var onHandRestored = 0
                var shelvesRestored = 0
                var singleImportedId: Long? = null

                val isFullBackup = payload.type == BackupPayloadType.BACKUP

                when (mode) {
                    ImportMode.REPLACE_ALL -> {
                        require(
                            payload.recipes.isNotEmpty() ||
                                payload.barIngredients.isNotEmpty() ||
                                payload.barShelves.isNotEmpty()
                        ) {
                            "Cannot replace data with an empty backup"
                        }
                        val oldShelfIds = barShelfDao.getAllShelves().map { it.id }
                        val previousPhotoUris = cocktailDao.getAllCocktailEntities()
                            .mapNotNull { it.imageUri }
                            .distinct()
                        cocktailDao.deleteAllCocktails()
                        barShelfDao.deleteAllShelves()
                        ingredientDao.deleteAllIngredients()
                        customStyleDao.deleteAll()
                        if (preferences != null) {
                            oldShelfIds.forEach { ShoppingPreferences.clearShelf(preferences, it) }
                        }
                        photosToDeleteAfterCommit.addAll(previousPhotoUris)

                        val seenStyles = mutableSetOf<String>()
                        payload.customStyles.forEach { style ->
                            val cleaned = style.name.trim()
                            if (cleaned.isEmpty() || findBuiltInCategoryByStyleName(cleaned) != null) {
                                return@forEach
                            }
                            val norm = normalizeIngredientName(cleaned)
                            if (seenStyles.add(norm)) {
                                customStyleDao.insert(
                                    CustomStyleEntity(
                                        name = cleaned,
                                        normalizedName = norm,
                                        defaultColor = style.defaultColor
                                    )
                                )
                            }
                        }

                        val ingredientIdByNormalized = mutableMapOf<String, Long>()
                        val legacyOnHandIds = mutableListOf<Long>()

                        val seenIngredients = mutableSetOf<String>()
                        payload.barIngredients.forEach { item ->
                            val cleaned = item.name.trim()
                            if (cleaned.isEmpty()) return@forEach
                            val normalized = normalizeIngredientName(cleaned)
                            if (!seenIngredients.add(normalized)) return@forEach
                            val id = ingredientDao.insertIngredient(
                                IngredientEntity(
                                    name = cleaned,
                                    normalizedName = normalized,
                                    category = item.category,
                                    isOnHand = false
                                )
                            )
                            if (id != -1L) {
                                ingredientIdByNormalized[normalized] = id
                                if (item.isOnHand) legacyOnHandIds.add(id)
                            }
                            totalInventoryRestored++
                        }

                        payload.recipes.forEachIndexed { index, recipe ->
                            val materializedUri = materializedPhotosByIndex[index]
                            val savedId = saveCocktailInTransaction(
                                recipe.toDraft(
                                    existingId = null,
                                    isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                    isCustomOverride = if (isFullBackup) recipe.isCustom else true,
                                    imageUriOverride = materializedUri ?: recipe.imageUri,
                                    imageAttributionOverride = if (materializedUri != null) {
                                        null
                                    } else {
                                        recipe.imageAttribution
                                    }
                                )
                            )
                            addedRecipes++
                            if (payload.recipes.size == 1) singleImportedId = savedId
                        }

                    // Ensure map has any ingredients created via recipes
                    ingredientDao.getAllIngredients().forEach {
                        ingredientIdByNormalized[it.normalizedName] = it.id
                    }

                    if (payload.barShelves.isNotEmpty()) {
                        val seenShelves = mutableSetOf<String>()
                        val normalizedShelves = payload.barShelves.mapNotNull { shelf ->
                            val cleaned = shelf.name.trim()
                            if (cleaned.isEmpty()) return@mapNotNull null
                            val norm = normalizeIngredientName(cleaned)
                            if (!seenShelves.add(norm)) return@mapNotNull null
                            shelf.copy(name = cleaned)
                        }
                        val activeIndex = normalizedShelves.indexOfFirst { it.isActive }
                            .takeIf { it >= 0 } ?: 0
                        normalizedShelves.forEachIndexed { index, shelf ->
                            val isActive = index == activeIndex
                            val shelfId = barShelfDao.insertShelf(
                                BarShelfEntity(
                                    name = shelf.name,
                                    normalizedName = normalizeIngredientName(shelf.name),
                                    sortOrder = index,
                                    isActive = isActive
                                )
                            )
                            if (shelfId != -1L) {
                                shelvesRestored++
                                val refs = shelf.onHandIngredients
                                    .mapNotNull { rawName ->
                                        val cleaned = rawName.trim()
                                        if (cleaned.isEmpty()) return@mapNotNull null
                                        val norm = normalizeIngredientName(cleaned)
                                        val ingId = ingredientIdByNormalized[norm]
                                            ?: getOrInsertIngredient(cleaned, IngredientCategory.SPIRITS).also {
                                                ingredientIdByNormalized[norm] = it
                                            }
                                        BarShelfIngredientCrossRef(
                                            shelfId = shelfId,
                                            ingredientId = ingId
                                        )
                                    }
                                    .distinctBy { it.ingredientId }
                                if (refs.isNotEmpty()) {
                                    barShelfDao.insertShelfIngredients(refs)
                                }
                                if (isActive) {
                                    onHandRestored = refs.size
                                }
                            }
                        }
                    } else {
                        val defaultShelfId = ensureActiveShelfIdInTransaction()
                        shelvesRestored = 1
                        if (legacyOnHandIds.isNotEmpty()) {
                            barShelfDao.insertShelfIngredients(
                                legacyOnHandIds.map { ingId ->
                                    BarShelfIngredientCrossRef(
                                        shelfId = defaultShelfId,
                                        ingredientId = ingId
                                    )
                                }
                            )
                        }
                        onHandRestored = legacyOnHandIds.size
                    }

                    ensureActiveShelfIdInTransaction()

                    if (payload.recipes.isNotEmpty()) {
                        preferences?.edit {
                            putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                        }
                    }
                }

                ImportMode.MERGE_UPDATE -> {
                    val activeShelfId = ensureActiveShelfIdInTransaction()
                    val seenIngredients = mutableSetOf<String>()
                    val ingredientIdByNormalized = ingredientDao.getAllIngredients()
                        .associate { it.normalizedName to it.id }
                        .toMutableMap()

                    payload.barIngredients.forEach { item ->
                        val cleaned = item.name.trim()
                        if (cleaned.isEmpty()) return@forEach
                        val normalized = normalizeIngredientName(cleaned)
                        if (!seenIngredients.add(normalized)) return@forEach
                        val existing = ingredientDao.findByNormalizedName(normalized)
                        val ingredientId = if (existing != null) {
                            ingredientDao.updateIngredient(
                                ingredientId = existing.id,
                                name = existing.name,
                                normalizedName = normalized,
                                category = item.category
                            )
                            existing.id
                        } else {
                            val inserted = ingredientDao.insertIngredient(
                                IngredientEntity(
                                    name = cleaned,
                                    normalizedName = normalized,
                                    category = item.category,
                                    isOnHand = false
                                )
                            )
                            if (inserted != -1L) inserted else ingredientDao.findByNormalizedName(normalized)?.id ?: return@forEach
                        }
                        ingredientIdByNormalized[normalized] = ingredientId
                        // For legacy v1 backups without barShelves, update the currently active shelf
                        if (payload.barShelves.isEmpty()) {
                            if (item.isOnHand) {
                                barShelfDao.insertShelfIngredient(
                                    BarShelfIngredientCrossRef(activeShelfId, ingredientId)
                                )
                                onHandRestored++
                            } else {
                                barShelfDao.deleteShelfIngredient(activeShelfId, ingredientId)
                            }
                        }
                        totalInventoryRestored++
                    }

                    val existingByName = cocktailDao.getAllCocktailsWithIngredients()
                        .associate { it.cocktail.name.trim().lowercase() to it.cocktail }
                        .toMutableMap()

                    payload.recipes.forEachIndexed { index, recipe ->
                        val key = recipe.name.trim().lowercase()
                        if (key.isEmpty()) return@forEachIndexed
                        val existing = existingByName[key]
                        val materializedUri = materializedPhotosByIndex[index]
                        val incomingPhotoUri = materializedUri ?: recipe.imageUri
                        val incomingAttribution = if (materializedUri != null) {
                            null
                        } else {
                            recipe.imageAttribution
                        }
                        val savedId = if (existing != null) {
                            val resolvedImageUri = incomingPhotoUri ?: existing.imageUri
                            val resolvedAttribution = if (incomingPhotoUri != null) {
                                incomingAttribution
                            } else {
                                existing.imageAttribution
                            }
                            if (existing.imageUri != null && existing.imageUri != resolvedImageUri) {
                                photosToDeleteAfterCommit.add(existing.imageUri)
                            }
                            val draft = recipe.toDraft(
                                existingId = existing.id,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else existing.isFavorite,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else existing.isCustom,
                                imageUriOverride = resolvedImageUri,
                                imageAttributionOverride = resolvedAttribution
                            )
                            updatedRecipes++
                            saveCocktailInTransaction(draft, ingredientIdByNormalized)
                        } else {
                            val draft = recipe.toDraft(
                                existingId = null,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else true,
                                imageUriOverride = incomingPhotoUri,
                                imageAttributionOverride = incomingAttribution
                            )
                            addedRecipes++
                            saveCocktailInTransaction(draft, ingredientIdByNormalized).also { newId ->
                                existingByName[key] = CocktailEntity(
                                    id = newId,
                                    name = draft.name,
                                    description = draft.description,
                                    category = draft.category,
                                    baseSpirit = draft.baseSpirit,
                                    glassware = draft.glassware,
                                    iconColor = draft.iconColor,
                                    imageUri = draft.imageUri,
                                    imageAttribution = draft.imageAttribution,
                                    garnish = draft.garnish,
                                    instructions = draft.instructions,
                                    isFavorite = draft.isFavorite,
                                    isCustom = draft.isCustom
                                )
                            }
                        }
                        if (payload.recipes.size == 1) singleImportedId = savedId
                    }

                    if (payload.barShelves.isNotEmpty()) {
                        ingredientDao.getAllIngredients().forEach {
                            ingredientIdByNormalized[it.normalizedName] = it.id
                        }
                        val seenShelves = mutableSetOf<String>()
                        var nextSortOrder = barShelfDao.getMaxSortOrder() + 1
                        payload.barShelves.forEach { shelf ->
                            val cleaned = shelf.name.trim()
                            if (cleaned.isEmpty()) return@forEach
                            val norm = normalizeIngredientName(cleaned)
                            if (!seenShelves.add(norm)) return@forEach

                            val existingShelf = barShelfDao.findByNormalizedName(norm)
                            val targetShelfId = if (existingShelf != null) {
                                barShelfDao.clearShelfIngredients(existingShelf.id)
                                existingShelf.id
                            } else {
                                val inserted = barShelfDao.insertShelf(
                                    BarShelfEntity(
                                        name = cleaned,
                                        normalizedName = norm,
                                        sortOrder = nextSortOrder++,
                                        isActive = false
                                    )
                                )
                                if (inserted != -1L) inserted else barShelfDao.findByNormalizedName(norm)?.id ?: return@forEach
                            }
                            shelvesRestored++

                            val refs = shelf.onHandIngredients
                                .mapNotNull { rawName ->
                                    val ingName = rawName.trim()
                                    if (ingName.isEmpty()) return@mapNotNull null
                                    val ingNorm = normalizeIngredientName(ingName)
                                    val ingId = ingredientIdByNormalized[ingNorm]
                                        ?: getOrInsertIngredient(ingName, IngredientCategory.SPIRITS).also {
                                            ingredientIdByNormalized[ingNorm] = it
                                        }
                                    BarShelfIngredientCrossRef(targetShelfId, ingId)
                                }
                                .distinctBy { it.ingredientId }
                            if (refs.isNotEmpty()) {
                                barShelfDao.insertShelfIngredients(refs)
                            }
                            if (shelf.isActive) {
                                onHandRestored = refs.size
                            }
                        }
                        if (onHandRestored == 0) {
                            onHandRestored = barShelfDao.getActiveShelfIngredientIds().size
                        }
                    }
                }

                ImportMode.IMPORT_AS_COPY -> {
                    val activeShelfId = ensureActiveShelfIdInTransaction()
                    val seenIngredients = mutableSetOf<String>()
                    payload.barIngredients.forEach { item ->
                        val cleaned = item.name.trim()
                        if (cleaned.isEmpty()) return@forEach
                        val normalized = normalizeIngredientName(cleaned)
                        if (!seenIngredients.add(normalized)) return@forEach
                        val existing = ingredientDao.findByNormalizedName(normalized)
                        if (existing == null) {
                            val insertedId = ingredientDao.insertIngredient(
                                IngredientEntity(
                                    name = cleaned,
                                    normalizedName = normalized,
                                    category = item.category,
                                    isOnHand = false
                                )
                            )
                            totalInventoryRestored++
                            if (item.isOnHand && insertedId != -1L) {
                                barShelfDao.insertShelfIngredient(
                                    BarShelfIngredientCrossRef(activeShelfId, insertedId)
                                )
                                onHandRestored++
                            }
                        }
                    }

                    val existingNames = cocktailDao.getAllCocktailNames()
                        .map { it.trim().lowercase() }
                        .toMutableSet()

                    payload.recipes.forEachIndexed { index, recipe ->
                        val baseName = recipe.name.trim()
                        if (baseName.isEmpty()) return@forEachIndexed
                        val uniqueName = generateUniqueName(baseName, existingNames)
                        existingNames.add(uniqueName.lowercase())
                        val materializedUri = materializedPhotosByIndex[index]
                        val savedId = saveCocktailInTransaction(
                            recipe.toDraft(
                                existingId = null,
                                overrideName = uniqueName,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = true,
                                imageUriOverride = materializedUri ?: recipe.imageUri,
                                imageAttributionOverride = if (materializedUri != null) {
                                    null
                                } else {
                                    recipe.imageAttribution
                                }
                            )
                        )
                        addedRecipes++
                        if (payload.recipes.size == 1) singleImportedId = savedId
                    }
                }
            }

            if (mode != ImportMode.REPLACE_ALL && payload.customStyles.isNotEmpty()) {
                payload.customStyles.forEach { style ->
                    val cleaned = style.name.trim()
                    if (cleaned.isEmpty() || findBuiltInCategoryByStyleName(cleaned) != null) {
                        return@forEach
                    }
                    val norm = normalizeIngredientName(cleaned)
                    val existing = customStyleDao.findByNormalizedName(norm)
                    if (existing == null) {
                        customStyleDao.insert(
                            CustomStyleEntity(
                                name = cleaned,
                                normalizedName = norm,
                                defaultColor = style.defaultColor
                            )
                        )
                    } else if (mode == ImportMode.MERGE_UPDATE) {
                        customStyleDao.update(existing.copy(defaultColor = style.defaultColor))
                    }
                }
            }

            if (preferences != null && !preferences.contains(KEY_STARTUP_MODE)) {
                preferences.edit {
                    putString(KEY_STARTUP_MODE, StartupMode.FRESH.prefValue)
                }
            }

            // Filter out any replaced photo URIs that are still referenced by another recipe
            val unreferencedOldPhotos = photosToDeleteAfterCommit.filter { uri ->
                cocktailDao.countCocktailsWithImageUri(uri) == 0
            }
            photosToDeleteAfterCommit.clear()
            photosToDeleteAfterCommit.addAll(unreferencedOldPhotos)

            ImportResult(
                addedRecipes = addedRecipes,
                updatedRecipes = updatedRecipes,
                totalInventoryRestored = totalInventoryRestored,
                onHandRestored = onHandRestored,
                shelvesRestored = shelvesRestored,
                singleImportedCocktailId = singleImportedId
            )
            }
        } catch (t: Throwable) {
            if (newlyCreatedPhotoUris.isNotEmpty() && onDeleteLocalPhoto != null) {
                withContext(Dispatchers.IO) {
                    newlyCreatedPhotoUris.forEach { onDeleteLocalPhoto.invoke(it) }
                }
            }
            throw t
        }

        if (photosToDeleteAfterCommit.isNotEmpty() && onDeleteLocalPhoto != null) {
            withContext(Dispatchers.IO) {
                photosToDeleteAfterCommit.forEach { onDeleteLocalPhoto.invoke(it) }
            }
        }

        return result
    }

    private fun generateUniqueName(baseName: String, existingLowerNames: Set<String>): String {
        if (baseName.lowercase() !in existingLowerNames) return baseName
        var suffix = 1
        while (true) {
            val candidate = if (suffix == 1) {
                "$baseName (Imported)"
            } else {
                "$baseName (Imported $suffix)"
            }
            if (candidate.lowercase() !in existingLowerNames) return candidate
            suffix++
        }
    }

    override suspend fun resolveInitialStartup(): Boolean {
        return seedMutex.withLock {
            database.withTransaction {
                ensureActiveShelfIdInTransaction()
            }

            val savedMode = StartupMode.fromPrefValue(
                preferences?.getString(KEY_STARTUP_MODE, null)
            )
            val savedSeedVersion = if (preferences != null && preferences.contains(KEY_SEED_VERSION)) {
                preferences.getInt(KEY_SEED_VERSION, 1)
            } else {
                null
            }

            val existingCocktailCount = if (savedMode == null && savedSeedVersion == null) {
                cocktailDao.countCocktails()
            } else {
                0
            }
            val existingIngredientCount = if (
                savedMode == null && savedSeedVersion == null && existingCocktailCount == 0
            ) {
                ingredientDao.countIngredients()
            } else {
                0
            }

            when (
                val resolution = decideStartupResolution(
                    savedMode = savedMode,
                    savedSeedVersion = savedSeedVersion,
                    existingCocktailCount = existingCocktailCount,
                    existingIngredientCount = existingIngredientCount
                )
            ) {
                StartupResolution.NeedsChoice -> true
                is StartupResolution.Ready -> {
                    val updateFrom = resolution.applySeedUpdatesFromVersion
                    if (updateFrom != null) {
                        applyIncrementalSeedUpdates(updateFrom)
                    }
                    if (resolution.persistMode != null || updateFrom != null) {
                        preferences?.edit {
                            resolution.persistMode?.let {
                                putString(KEY_STARTUP_MODE, it.prefValue)
                            }
                            if (updateFrom != null) {
                                putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                            }
                        }
                    }
                    val resolvedMode = resolution.persistMode ?: savedMode
                    starterLibraryImportedFlow.value = resolvedMode == StartupMode.PRELOADED
                    false
                }
            }
        }
    }

    override suspend fun importStarterLibrary(): StarterImportResult {
        return seedMutex.withLock {
            val result = database.withTransaction {
                ensureActiveShelfIdInTransaction()
                val existingByName = cocktailDao.getAllCocktailEntities()
                    .associateBy { it.name.trim().lowercase() }
                    .toMutableMap()
                val ingredientIdCache = ingredientDao.getAllIngredients()
                    .associate { it.normalizedName to it.id }
                    .toMutableMap()
                val ingredientCountBefore = ingredientIdCache.size

                var addedRecipes = 0
                var skippedExistingRecipes = 0

                SeedData.initialRecipes.forEach { draft ->
                    val normalizedName = draft.name.trim().lowercase()
                    val existing = existingByName[normalizedName]
                    if (existing == null) {
                        saveCocktailInTransaction(draft, ingredientIdCache)
                        existingByName[normalizedName] = CocktailEntity(
                            name = draft.name,
                            description = draft.description,
                            category = draft.category,
                            baseSpirit = draft.baseSpirit,
                            glassware = draft.glassware,
                            imageUri = draft.imageUri,
                            imageAttribution = draft.imageAttribution,
                            garnish = draft.garnish,
                            instructions = draft.instructions
                        )
                        addedRecipes++
                    } else {
                        skippedExistingRecipes++
                        val clearBundledPhoto = CocktailPhotoStorage.isBundledAssetUri(existing.imageUri)
                        val cleanedDescription = if (existing.isCustom) {
                            existing.description
                        } else {
                            RecipeTextSanitizer.sanitize(existing.description)
                        }
                        val cleanedInstructions = if (existing.isCustom) {
                            existing.instructions
                        } else {
                            existing.instructions
                                .map(RecipeTextSanitizer::sanitize)
                                .filter { it.isNotEmpty() }
                        }
                        if (clearBundledPhoto ||
                            cleanedDescription != existing.description ||
                            cleanedInstructions != existing.instructions
                        ) {
                            cocktailDao.updateCocktail(
                                existing.copy(
                                    description = cleanedDescription,
                                    instructions = cleanedInstructions,
                                    imageUri = if (clearBundledPhoto) null else existing.imageUri,
                                    imageAttribution = if (clearBundledPhoto) null else existing.imageAttribution
                                )
                            )
                        }
                        draft.ingredients.forEach { item ->
                            val cleanedName = item.ingredientName.trim()
                            if (cleanedName.isNotEmpty()) {
                                getOrInsertIngredient(
                                    name = cleanedName,
                                    category = item.ingredientCategory,
                                    ingredientIdCache = ingredientIdCache
                                )
                            }
                        }
                    }
                }

                val addedIngredients = (ingredientIdCache.size - ingredientCountBefore)
                    .coerceAtLeast(0)

                StarterImportResult(
                    addedRecipes = addedRecipes,
                    skippedExistingRecipes = skippedExistingRecipes,
                    addedIngredients = addedIngredients
                )
            }

            preferences?.edit {
                putString(KEY_STARTUP_MODE, StartupMode.PRELOADED.prefValue)
                putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
            }
            starterLibraryImportedFlow.value = true

            result
        }
    }

    override suspend fun completeInitialSetup(preloadStarterData: Boolean) {
        seedMutex.withLock {
            if (preloadStarterData) {
                database.withTransaction {
                    ensureActiveShelfIdInTransaction()
                    val existingNames = cocktailDao.getAllCocktailNames()
                        .map { it.trim().lowercase() }
                        .toHashSet()
                    val ingredientIdCache = ingredientDao.getAllIngredients()
                        .associate { it.normalizedName to it.id }
                        .toMutableMap()
                    SeedData.initialRecipes.forEach { draft ->
                        val normalizedName = draft.name.trim().lowercase()
                        if (normalizedName !in existingNames) {
                            saveCocktailInTransaction(draft, ingredientIdCache)
                            existingNames.add(normalizedName)
                        }
                    }
                }
                preferences?.edit {
                    putString(KEY_STARTUP_MODE, StartupMode.PRELOADED.prefValue)
                    putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                }
                starterLibraryImportedFlow.value = true
            } else {
                database.withTransaction {
                    ensureActiveShelfIdInTransaction()
                }
                preferences?.edit {
                    putString(KEY_STARTUP_MODE, StartupMode.FRESH.prefValue)
                }
                starterLibraryImportedFlow.value = false
            }
        }
    }

    override suspend fun seedIfEmpty() {
        seedMutex.withLock {
            database.withTransaction {
                ensureActiveShelfIdInTransaction()
            }

            val existingCount = cocktailDao.countCocktails()
            if (existingCount == 0) {
                database.withTransaction {
                    ensureActiveShelfIdInTransaction()
                    if (cocktailDao.countCocktails() > 0) return@withTransaction
                    val ingredientIdCache = ingredientDao.getAllIngredients()
                        .associate { it.normalizedName to it.id }
                        .toMutableMap()
                    SeedData.initialRecipes.forEach { draft ->
                        saveCocktailInTransaction(draft, ingredientIdCache)
                    }
                }
                preferences?.edit {
                    putString(KEY_STARTUP_MODE, StartupMode.PRELOADED.prefValue)
                    putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                }
                starterLibraryImportedFlow.value = true
                return
            }

            val appliedVersion = preferences?.getInt(KEY_SEED_VERSION, 1)
                ?: SeedData.CURRENT_SEED_VERSION
            if (appliedVersion < SeedData.CURRENT_SEED_VERSION) {
                applyIncrementalSeedUpdates(appliedVersion)
                preferences?.edit {
                    putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                }
            }
        }
    }

    private suspend fun applyIncrementalSeedUpdates(appliedVersion: Int) {
        val recipesToAdd = SeedData.recipesAddedSince(appliedVersion)
        if (recipesToAdd.isEmpty()) return
        database.withTransaction {
            val allExisting = cocktailDao.getAllCocktailEntities()
            allExisting.forEach { entity ->
                val clearBundledPhoto = CocktailPhotoStorage.isBundledAssetUri(entity.imageUri)
                val cleanedDescription = if (entity.isCustom) {
                    entity.description
                } else {
                    RecipeTextSanitizer.sanitize(entity.description)
                }
                val cleanedInstructions = if (entity.isCustom) {
                    entity.instructions
                } else {
                    entity.instructions
                        .map(RecipeTextSanitizer::sanitize)
                        .filter { it.isNotEmpty() }
                }
                if (clearBundledPhoto ||
                    cleanedDescription != entity.description ||
                    cleanedInstructions != entity.instructions
                ) {
                    cocktailDao.updateCocktail(
                        entity.copy(
                            description = cleanedDescription,
                            instructions = cleanedInstructions,
                            imageUri = if (clearBundledPhoto) null else entity.imageUri,
                            imageAttribution = if (clearBundledPhoto) null else entity.imageAttribution
                        )
                    )
                }
            }
            val existingByName = allExisting
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()
            val ingredientIdCache = ingredientDao.getAllIngredients()
                .associate { it.normalizedName to it.id }
                .toMutableMap()
            recipesToAdd.forEach { draft ->
                val normalizedName = draft.name.trim().lowercase()
                val existing = existingByName[normalizedName]
                if (existing == null) {
                    saveCocktailInTransaction(draft, ingredientIdCache)
                    existingByName[normalizedName] = CocktailEntity(
                        name = draft.name,
                        description = draft.description,
                        category = draft.category,
                        baseSpirit = draft.baseSpirit,
                        glassware = draft.glassware,
                        imageUri = draft.imageUri,
                        imageAttribution = draft.imageAttribution,
                        garnish = draft.garnish,
                        instructions = draft.instructions
                    )
                }
            }
        }
    }

    private suspend fun ensureActiveShelfIdInTransaction(): Long {
        val active = barShelfDao.getActiveShelf()
        if (active != null) return active.id

        val all = barShelfDao.getAllShelves()
        if (all.isNotEmpty()) {
            val first = all.first()
            barShelfDao.clearActiveFlags()
            barShelfDao.setActiveFlag(first.id)
            return first.id
        }

        val normalized = normalizeIngredientName(DEFAULT_BAR_SHELF_NAME)
        val insertedId = barShelfDao.insertShelf(
            BarShelfEntity(
                name = DEFAULT_BAR_SHELF_NAME,
                normalizedName = normalized,
                sortOrder = 0,
                isActive = true
            )
        )
        return if (insertedId != -1L) {
            insertedId
        } else {
            val existing = barShelfDao.findByNormalizedName(normalized)
                ?: error("Failed to initialize default bar shelf")
            barShelfDao.clearActiveFlags()
            barShelfDao.setActiveFlag(existing.id)
            existing.id
        }
    }

    companion object {
        private const val KEY_SEED_VERSION = "seed_version"
        private const val KEY_STARTUP_MODE = "startup_mode"
    }

    private suspend fun saveCocktailInTransaction(
        draft: CocktailDraft,
        ingredientIdCache: MutableMap<String, Long>? = null
    ): Long {
        val cleanedInstructions = draft.instructions
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val cleanedStyles = draft.styles
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalizeIngredientName(it) }

        val entity = CocktailEntity(
            id = draft.id ?: 0L,
            name = draft.name.trim(),
            description = draft.description.trim(),
            category = resolvePrimaryBuiltInCategory(cleanedStyles, fallback = draft.category),
            styles = cleanedStyles,
            baseSpirit = draft.baseSpirit.trim(),
            glassware = draft.glassware,
            iconColor = draft.iconColor,
            imageUri = draft.imageUri?.trim()?.takeIf { it.isNotEmpty() },
            imageAttribution = draft.imageAttribution?.trim()?.takeIf { it.isNotEmpty() },
            garnish = draft.garnish.trim(),
            instructions = cleanedInstructions,
            isFavorite = draft.isFavorite,
            isCustom = draft.isCustom
        )

        val cocktailId = if (draft.id == null || draft.id == 0L) {
            cocktailDao.insertCocktail(entity)
        } else {
            cocktailDao.updateCocktail(entity)
            cocktailDao.deleteCrossRefsForCocktail(draft.id)
            draft.id
        }

        val seenIngredientIds = LinkedHashSet<Long>()
        val crossRefs = mutableListOf<CocktailIngredientCrossRef>()

        draft.ingredients.forEachIndexed { index, item ->
            val cleanedName = item.ingredientName.trim()
            if (cleanedName.isEmpty()) return@forEachIndexed
            val ingredientId = getOrInsertIngredient(
                name = cleanedName,
                category = item.ingredientCategory,
                ingredientIdCache = ingredientIdCache
            )
            if (seenIngredientIds.add(ingredientId)) {
                crossRefs.add(
                    CocktailIngredientCrossRef(
                        cocktailId = cocktailId,
                        ingredientId = ingredientId,
                        amount = item.amount.trim(),
                        isOptional = item.isOptional,
                        sortOrder = index
                    )
                )
            }
        }

        if (crossRefs.isNotEmpty()) {
            cocktailDao.insertCrossRefs(crossRefs)
        }
        return cocktailId
    }

    private suspend fun getOrInsertIngredient(
        name: String,
        category: IngredientCategory,
        ingredientIdCache: MutableMap<String, Long>? = null
    ): Long {
        val normalized = normalizeIngredientName(name)
        ingredientIdCache?.get(normalized)?.let { return it }

        val existing = ingredientDao.findByNormalizedName(normalized)
        if (existing != null) {
            ingredientIdCache?.put(normalized, existing.id)
            return existing.id
        }

        val insertedId = ingredientDao.insertIngredient(
            IngredientEntity(
                name = name,
                normalizedName = normalized,
                category = category,
                isOnHand = false
            )
        )
        val resolvedId = if (insertedId != -1L) {
            insertedId
        } else {
            ingredientDao.findByNormalizedName(normalized)?.id
                ?: error("Unable to find or insert ingredient: $name")
        }
        ingredientIdCache?.put(normalized, resolvedId)
        return resolvedId
    }
}
