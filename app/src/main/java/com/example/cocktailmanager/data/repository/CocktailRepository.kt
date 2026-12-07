package com.example.cocktailmanager.data.repository

import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.room.withTransaction
import com.example.cocktailmanager.data.local.CocktailDatabase
import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.local.entity.CocktailEntity
import com.example.cocktailmanager.data.local.entity.CocktailIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.IngredientEntity
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.local.entity.toDomain
import com.example.cocktailmanager.data.transfer.BackupPayloadType
import com.example.cocktailmanager.data.transfer.CocktailBackupPayload
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.data.transfer.toDraft
import com.example.cocktailmanager.data.transfer.toExportItem
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface IngredientOperationResult {
    data object Success : IngredientOperationResult
    data class DuplicateName(val existing: Ingredient) : IngredientOperationResult
    data class Invalid(val message: String) : IngredientOperationResult
}

interface CocktailRepository {
    fun observeAllCocktails(): Flow<List<Cocktail>>
    fun observeCocktail(cocktailId: Long): Flow<Cocktail?>
    fun observeAllIngredients(): Flow<List<Ingredient>>
    suspend fun getCocktail(cocktailId: Long): Cocktail?
    suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean)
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
    suspend fun exportFullBackup(): CocktailBackupPayload
    suspend fun previewImport(payload: CocktailBackupPayload): ImportPreview
    suspend fun importBackup(payload: CocktailBackupPayload, mode: ImportMode): ImportResult
    suspend fun seedIfEmpty()
}

class RoomCocktailRepository(
    private val database: CocktailDatabase,
    private val preferences: SharedPreferences? = null
) : CocktailRepository {

    private val cocktailDao = database.cocktailDao()
    private val ingredientDao = database.ingredientDao()
    private val seedMutex = Mutex()

    override fun observeAllCocktails(): Flow<List<Cocktail>> =
        cocktailDao.observeAllCocktails().map { list -> list.map { it.toDomain() } }

    override fun observeCocktail(cocktailId: Long): Flow<Cocktail?> =
        cocktailDao.observeCocktailById(cocktailId).map { it?.toDomain() }

    override fun observeAllIngredients(): Flow<List<Ingredient>> =
        ingredientDao.observeAllIngredients().map { list -> list.map { it.toDomain() } }

    override suspend fun getCocktail(cocktailId: Long): Cocktail? =
        cocktailDao.getCocktailById(cocktailId)?.toDomain()

    override suspend fun toggleFavorite(cocktailId: Long, isFavorite: Boolean) {
        cocktailDao.setFavorite(cocktailId, isFavorite)
    }

    override suspend fun setIngredientOnHand(ingredientId: Long, isOnHand: Boolean) {
        ingredientDao.setOnHand(ingredientId, isOnHand)
    }

    override suspend fun clearAllOnHandIngredients() {
        ingredientDao.clearAllOnHand()
    }

    override suspend fun addIngredient(
        name: String,
        category: IngredientCategory,
        isOnHand: Boolean
    ): Long {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Ingredient name cannot be blank" }
        val normalized = normalizeIngredientName(cleaned)
        val existing = ingredientDao.findByNormalizedName(normalized)
        if (existing != null) {
            if (isOnHand && !existing.isOnHand) {
                ingredientDao.setOnHand(existing.id, true)
            }
            return existing.id
        }
        val insertedId = ingredientDao.insertIngredient(
            IngredientEntity(
                name = cleaned,
                normalizedName = normalized,
                category = category,
                isOnHand = isOnHand
            )
        )
        return if (insertedId != -1L) {
            insertedId
        } else {
            ingredientDao.findByNormalizedName(normalized)?.id
                ?: error("Failed to resolve ingredient $cleaned")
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
                return@withTransaction IngredientOperationResult.DuplicateName(collision.toDomain())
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
                    val updatedBaseSpirit = if (targetCategory == IngredientCategory.SPIRITS) {
                        cleaned
                    } else {
                        details.ingredientRefs
                            .sortedBy { it.crossRef.sortOrder }
                            .firstOrNull {
                                it.ingredient.id != ingredientId &&
                                    it.ingredient.category == IngredientCategory.SPIRITS
                            }?.ingredient?.name ?: "Mixed"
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
                                it.ingredient.category == IngredientCategory.SPIRITS
                        }?.ingredient?.name ?: "Mixed"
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

            if (source.isOnHand && !target.isOnHand) {
                ingredientDao.setOnHand(target.id, true)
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
                    val updatedBaseSpirit = if (target.category == IngredientCategory.SPIRITS) {
                        target.name
                    } else {
                        details.ingredientRefs
                            .sortedBy { it.crossRef.sortOrder }
                            .firstOrNull {
                                it.ingredient.id != source.id &&
                                    it.ingredient.category == IngredientCategory.SPIRITS
                            }?.ingredient?.name ?: "Mixed"
                    }
                    cocktailDao.updateBaseSpirit(details.cocktail.id, updatedBaseSpirit)
                }
            }

            ingredientDao.deleteIngredientById(source.id)
            IngredientOperationResult.Success
        }
    }

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        return database.withTransaction {
            saveCocktailInTransaction(draft)
        }
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        cocktailDao.deleteCocktailById(cocktailId)
    }

    override suspend fun exportFullBackup(): CocktailBackupPayload {
        return database.withTransaction {
            val cocktails = cocktailDao.getAllCocktailsWithIngredients()
                .map { it.toDomain() }
                .sortedBy { it.name.lowercase() }
            val ingredients = ingredientDao.getAllIngredients()
                .map { it.toDomain() }
            CocktailBackupPayload(
                schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
                type = BackupPayloadType.BACKUP,
                exportedAt = System.currentTimeMillis(),
                recipes = cocktails.map { it.toExportItem(includeFavorite = true) },
                barIngredients = ingredients.map { it.toExportItem() }
            )
        }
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
        return database.withTransaction {
            var addedRecipes = 0
            var updatedRecipes = 0
            var totalInventoryRestored = 0
            var onHandRestored = 0
            var singleImportedId: Long? = null

            val isFullBackup = payload.type == BackupPayloadType.BACKUP

            when (mode) {
                ImportMode.REPLACE_ALL -> {
                    require(payload.recipes.isNotEmpty() || payload.barIngredients.isNotEmpty()) {
                        "Cannot replace data with an empty backup"
                    }
                    cocktailDao.deleteAllCocktails()
                    ingredientDao.deleteAllIngredients()

                    val seenIngredients = mutableSetOf<String>()
                    payload.barIngredients.forEach { item ->
                        val cleaned = item.name.trim()
                        if (cleaned.isEmpty()) return@forEach
                        val normalized = normalizeIngredientName(cleaned)
                        if (!seenIngredients.add(normalized)) return@forEach
                        ingredientDao.insertIngredient(
                            IngredientEntity(
                                name = cleaned,
                                normalizedName = normalized,
                                category = item.category,
                                isOnHand = item.isOnHand
                            )
                        )
                        totalInventoryRestored++
                        if (item.isOnHand) onHandRestored++
                    }

                    payload.recipes.forEach { recipe ->
                        val savedId = saveCocktailInTransaction(
                            recipe.toDraft(
                                existingId = null,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else true
                            )
                        )
                        addedRecipes++
                        if (payload.recipes.size == 1) singleImportedId = savedId
                    }

                    if (payload.recipes.isNotEmpty()) {
                        preferences?.edit {
                            putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION)
                        }
                    }
                }

                ImportMode.MERGE_UPDATE -> {
                    val seenIngredients = mutableSetOf<String>()
                    payload.barIngredients.forEach { item ->
                        val cleaned = item.name.trim()
                        if (cleaned.isEmpty()) return@forEach
                        val normalized = normalizeIngredientName(cleaned)
                        if (!seenIngredients.add(normalized)) return@forEach
                        val existing = ingredientDao.findByNormalizedName(normalized)
                        if (existing != null) {
                            ingredientDao.updateIngredient(
                                ingredientId = existing.id,
                                name = existing.name,
                                normalizedName = normalized,
                                category = item.category
                            )
                            ingredientDao.setOnHand(existing.id, item.isOnHand)
                        } else {
                            ingredientDao.insertIngredient(
                                IngredientEntity(
                                    name = cleaned,
                                    normalizedName = normalized,
                                    category = item.category,
                                    isOnHand = item.isOnHand
                                )
                            )
                        }
                        totalInventoryRestored++
                        if (item.isOnHand) onHandRestored++
                    }

                    val existingByName = cocktailDao.getAllCocktailsWithIngredients()
                        .associate { it.cocktail.name.trim().lowercase() to it.cocktail }
                        .toMutableMap()

                    payload.recipes.forEach { recipe ->
                        val key = recipe.name.trim().lowercase()
                        if (key.isEmpty()) return@forEach
                        val existing = existingByName[key]
                        val savedId = if (existing != null) {
                            val draft = recipe.toDraft(
                                existingId = existing.id,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else existing.isFavorite,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else existing.isCustom
                            )
                            updatedRecipes++
                            saveCocktailInTransaction(draft)
                        } else {
                            val draft = recipe.toDraft(
                                existingId = null,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = if (isFullBackup) recipe.isCustom else true
                            )
                            addedRecipes++
                            saveCocktailInTransaction(draft).also { newId ->
                                existingByName[key] = CocktailEntity(
                                    id = newId,
                                    name = draft.name,
                                    description = draft.description,
                                    category = draft.category,
                                    baseSpirit = draft.baseSpirit,
                                    glassware = draft.glassware,
                                    iconColor = draft.iconColor,
                                    garnish = draft.garnish,
                                    instructions = draft.instructions,
                                    isFavorite = draft.isFavorite,
                                    isCustom = draft.isCustom
                                )
                            }
                        }
                        if (payload.recipes.size == 1) singleImportedId = savedId
                    }
                }

                ImportMode.IMPORT_AS_COPY -> {
                    val seenIngredients = mutableSetOf<String>()
                    payload.barIngredients.forEach { item ->
                        val cleaned = item.name.trim()
                        if (cleaned.isEmpty()) return@forEach
                        val normalized = normalizeIngredientName(cleaned)
                        if (!seenIngredients.add(normalized)) return@forEach
                        val existing = ingredientDao.findByNormalizedName(normalized)
                        if (existing == null) {
                            ingredientDao.insertIngredient(
                                IngredientEntity(
                                    name = cleaned,
                                    normalizedName = normalized,
                                    category = item.category,
                                    isOnHand = item.isOnHand
                                )
                            )
                            totalInventoryRestored++
                            if (item.isOnHand) onHandRestored++
                        }
                    }

                    val existingNames = cocktailDao.getAllCocktailNames()
                        .map { it.trim().lowercase() }
                        .toMutableSet()

                    payload.recipes.forEach { recipe ->
                        val baseName = recipe.name.trim()
                        if (baseName.isEmpty()) return@forEach
                        val uniqueName = generateUniqueName(baseName, existingNames)
                        existingNames.add(uniqueName.lowercase())
                        val savedId = saveCocktailInTransaction(
                            recipe.toDraft(
                                existingId = null,
                                overrideName = uniqueName,
                                isFavoriteOverride = if (isFullBackup) recipe.isFavorite else false,
                                isCustomOverride = true
                            )
                        )
                        addedRecipes++
                        if (payload.recipes.size == 1) singleImportedId = savedId
                    }
                }
            }

            ImportResult(
                addedRecipes = addedRecipes,
                updatedRecipes = updatedRecipes,
                totalInventoryRestored = totalInventoryRestored,
                onHandRestored = onHandRestored,
                singleImportedCocktailId = singleImportedId
            )
        }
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

    override suspend fun seedIfEmpty() {
        seedMutex.withLock {
            val existingCount = cocktailDao.countCocktails()
            if (existingCount == 0) {
                database.withTransaction {
                    if (cocktailDao.countCocktails() > 0) return@withTransaction
                    SeedData.initialRecipes.forEach { draft ->
                        saveCocktailInTransaction(draft)
                    }
                }
                preferences?.edit { putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION) }
                return
            }

            val appliedVersion = preferences?.getInt(KEY_SEED_VERSION, 1)
                ?: SeedData.CURRENT_SEED_VERSION
            if (appliedVersion < SeedData.CURRENT_SEED_VERSION) {
                val recipesToAdd = SeedData.recipesAddedSince(appliedVersion)
                if (recipesToAdd.isNotEmpty()) {
                    database.withTransaction {
                        val existingNames = cocktailDao.getAllCocktailNames()
                            .map { it.trim().lowercase() }
                            .toSet()
                        recipesToAdd.forEach { draft ->
                            if (draft.name.trim().lowercase() !in existingNames) {
                                saveCocktailInTransaction(draft)
                            }
                        }
                    }
                }
                preferences?.edit { putInt(KEY_SEED_VERSION, SeedData.CURRENT_SEED_VERSION) }
            }
        }
    }

    companion object {
        private const val KEY_SEED_VERSION = "seed_version"
    }

    private suspend fun saveCocktailInTransaction(draft: CocktailDraft): Long {
        val cleanedInstructions = draft.instructions
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val entity = CocktailEntity(
            id = draft.id ?: 0L,
            name = draft.name.trim(),
            description = draft.description.trim(),
            category = draft.category,
            baseSpirit = draft.baseSpirit.trim().ifEmpty { "Mixed" },
            glassware = draft.glassware,
            iconColor = draft.iconColor,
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
                category = item.ingredientCategory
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
        category: IngredientCategory
    ): Long {
        val normalized = normalizeIngredientName(name)
        val existing = ingredientDao.findByNormalizedName(normalized)
        if (existing != null) return existing.id

        val insertedId = ingredientDao.insertIngredient(
            IngredientEntity(
                name = name,
                normalizedName = normalized,
                category = category,
                isOnHand = false
            )
        )
        return if (insertedId != -1L) {
            insertedId
        } else {
            ingredientDao.findByNormalizedName(normalized)?.id
                ?: error("Unable to find or insert ingredient: $name")
        }
    }
}
