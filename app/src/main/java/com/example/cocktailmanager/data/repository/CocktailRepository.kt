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
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    suspend fun saveCocktail(draft: CocktailDraft): Long
    suspend fun deleteCocktail(cocktailId: Long)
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

    override suspend fun saveCocktail(draft: CocktailDraft): Long {
        return database.withTransaction {
            saveCocktailInTransaction(draft)
        }
    }

    override suspend fun deleteCocktail(cocktailId: Long) {
        cocktailDao.deleteCocktailById(cocktailId)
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
