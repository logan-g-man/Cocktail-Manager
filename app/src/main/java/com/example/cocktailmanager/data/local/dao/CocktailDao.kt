package com.example.cocktailmanager.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.cocktailmanager.data.local.entity.CocktailEntity
import com.example.cocktailmanager.data.local.entity.CocktailIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.CocktailWithIngredientDetails
import com.example.cocktailmanager.domain.model.CocktailCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface CocktailDao {

    @Transaction
    @Query("SELECT * FROM cocktails ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCocktails(): Flow<List<CocktailWithIngredientDetails>>

    @Transaction
    @Query("SELECT * FROM cocktails")
    suspend fun getAllCocktailsWithIngredients(): List<CocktailWithIngredientDetails>

    @Transaction
    @Query("SELECT * FROM cocktails WHERE id = :cocktailId")
    fun observeCocktailById(cocktailId: Long): Flow<CocktailWithIngredientDetails?>

    @Transaction
    @Query("SELECT * FROM cocktails WHERE id = :cocktailId")
    suspend fun getCocktailById(cocktailId: Long): CocktailWithIngredientDetails?

    @Query("SELECT * FROM cocktails")
    suspend fun getAllCocktailEntities(): List<CocktailEntity>

    @Query("SELECT * FROM cocktails WHERE id = :cocktailId LIMIT 1")
    suspend fun getCocktailEntityById(cocktailId: Long): CocktailEntity?

    @Query("SELECT COUNT(*) FROM cocktails")
    suspend fun countCocktails(): Int

    @Query("SELECT COUNT(*) FROM cocktails WHERE imageUri = :imageUri")
    suspend fun countCocktailsWithImageUri(imageUri: String): Int

    @Query("SELECT name FROM cocktails")
    suspend fun getAllCocktailNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCocktail(cocktail: CocktailEntity): Long

    @Update
    suspend fun updateCocktail(cocktail: CocktailEntity)

    @Query("UPDATE cocktails SET baseSpirit = :baseSpirit WHERE id = :cocktailId")
    suspend fun updateBaseSpirit(cocktailId: Long, baseSpirit: String)

    @Query("UPDATE cocktails SET styles = :styles, category = :category WHERE id = :cocktailId")
    suspend fun updateStylesAndCategory(
        cocktailId: Long,
        styles: List<String>,
        category: CocktailCategory
    )

    @Query("UPDATE cocktails SET imageUri = :imageUri, imageAttribution = :imageAttribution WHERE id = :cocktailId")
    suspend fun updateCocktailImage(cocktailId: Long, imageUri: String?, imageAttribution: String?)

    @Query("UPDATE cocktails SET isFavorite = :isFavorite WHERE id = :cocktailId")
    suspend fun setFavorite(cocktailId: Long, isFavorite: Boolean)

    @Query("UPDATE cocktails SET isFavorite = :isFavorite WHERE id IN (:cocktailIds)")
    suspend fun setFavorites(cocktailIds: List<Long>, isFavorite: Boolean)

    @Query("DELETE FROM cocktails WHERE id = :cocktailId")
    suspend fun deleteCocktailById(cocktailId: Long)

    @Query("DELETE FROM cocktails")
    suspend fun deleteAllCocktails()

    @Query("SELECT * FROM cocktail_ingredients WHERE ingredientId = :ingredientId")
    suspend fun getCrossRefsForIngredient(ingredientId: Long): List<CocktailIngredientCrossRef>

    @Query(
        """
        SELECT * FROM cocktail_ingredients
        WHERE cocktailId = :cocktailId AND ingredientId = :ingredientId
        LIMIT 1
        """
    )
    suspend fun findCrossRef(cocktailId: Long, ingredientId: Long): CocktailIngredientCrossRef?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(ref: CocktailIngredientCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<CocktailIngredientCrossRef>)

    @Query("DELETE FROM cocktail_ingredients WHERE cocktailId = :cocktailId")
    suspend fun deleteCrossRefsForCocktail(cocktailId: Long)

    @Query(
        """
        DELETE FROM cocktail_ingredients
        WHERE cocktailId = :cocktailId AND ingredientId = :ingredientId
        """
    )
    suspend fun deleteCrossRef(cocktailId: Long, ingredientId: Long)
}
