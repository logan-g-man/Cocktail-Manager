package com.example.cocktailmanager.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.cocktailmanager.data.local.entity.IngredientEntity
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface IngredientDao {

    @Query("SELECT * FROM ingredients ORDER BY name COLLATE NOCASE ASC")
    fun observeAllIngredients(): Flow<List<IngredientEntity>>

    @Query("SELECT * FROM ingredients ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllIngredients(): List<IngredientEntity>

    @Query("SELECT COUNT(*) FROM ingredients")
    suspend fun countIngredients(): Int

    @Query("SELECT * FROM ingredients WHERE id = :ingredientId LIMIT 1")
    suspend fun findById(ingredientId: Long): IngredientEntity?

    @Query("SELECT * FROM ingredients WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): IngredientEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIngredient(ingredient: IngredientEntity): Long

    @Query(
        """
        UPDATE ingredients
        SET name = :name, normalizedName = :normalizedName, category = :category
        WHERE id = :ingredientId
        """
    )
    suspend fun updateIngredient(
        ingredientId: Long,
        name: String,
        normalizedName: String,
        category: IngredientCategory
    )

    @Query("DELETE FROM ingredients WHERE id = :ingredientId")
    suspend fun deleteIngredientById(ingredientId: Long)

    @Query("DELETE FROM ingredients")
    suspend fun deleteAllIngredients()

    @Query("UPDATE ingredients SET isOnHand = :isOnHand WHERE id = :ingredientId")
    suspend fun setOnHand(ingredientId: Long, isOnHand: Boolean)

    @Query("UPDATE ingredients SET isOnHand = 0")
    suspend fun clearAllOnHand()
}
