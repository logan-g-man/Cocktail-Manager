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
import kotlinx.coroutines.flow.Flow

@Dao
interface CocktailDao {

    @Transaction
    @Query("SELECT * FROM cocktails ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCocktails(): Flow<List<CocktailWithIngredientDetails>>

    @Transaction
    @Query("SELECT * FROM cocktails WHERE id = :cocktailId")
    fun observeCocktailById(cocktailId: Long): Flow<CocktailWithIngredientDetails?>

    @Transaction
    @Query("SELECT * FROM cocktails WHERE id = :cocktailId")
    suspend fun getCocktailById(cocktailId: Long): CocktailWithIngredientDetails?

    @Query("SELECT COUNT(*) FROM cocktails")
    suspend fun countCocktails(): Int

    @Query("SELECT name FROM cocktails")
    suspend fun getAllCocktailNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCocktail(cocktail: CocktailEntity): Long

    @Update
    suspend fun updateCocktail(cocktail: CocktailEntity)

    @Query("UPDATE cocktails SET isFavorite = :isFavorite WHERE id = :cocktailId")
    suspend fun setFavorite(cocktailId: Long, isFavorite: Boolean)

    @Query("DELETE FROM cocktails WHERE id = :cocktailId")
    suspend fun deleteCocktailById(cocktailId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<CocktailIngredientCrossRef>)

    @Query("DELETE FROM cocktail_ingredients WHERE cocktailId = :cocktailId")
    suspend fun deleteCrossRefsForCocktail(cocktailId: Long)
}
