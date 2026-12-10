package com.example.cocktailmanager.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.cocktailmanager.data.local.entity.BarShelfEntity
import com.example.cocktailmanager.data.local.entity.BarShelfIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.BarShelfWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface BarShelfDao {

    @Query(
        """
        SELECT s.*, COUNT(bsi.ingredientId) AS onHandCount
        FROM bar_shelves s
        LEFT JOIN bar_shelf_ingredients bsi ON s.id = bsi.shelfId
        GROUP BY s.id
        ORDER BY s.sortOrder ASC, s.id ASC
        """
    )
    fun observeAllShelvesWithCount(): Flow<List<BarShelfWithCount>>

    @Query(
        """
        SELECT s.*, COUNT(bsi.ingredientId) AS onHandCount
        FROM bar_shelves s
        LEFT JOIN bar_shelf_ingredients bsi ON s.id = bsi.shelfId
        WHERE s.isActive = 1
        GROUP BY s.id
        LIMIT 1
        """
    )
    fun observeActiveShelfWithCount(): Flow<BarShelfWithCount?>

    @Query(
        """
        SELECT bsi.ingredientId
        FROM bar_shelf_ingredients bsi
        INNER JOIN bar_shelves s ON s.id = bsi.shelfId
        WHERE s.isActive = 1
        """
    )
    fun observeActiveShelfIngredientIds(): Flow<List<Long>>

    @Query(
        """
        SELECT bsi.ingredientId
        FROM bar_shelf_ingredients bsi
        INNER JOIN bar_shelves s ON s.id = bsi.shelfId
        WHERE s.isActive = 1
        """
    )
    suspend fun getActiveShelfIngredientIds(): List<Long>

    @Query("SELECT * FROM bar_shelves ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllShelves(): List<BarShelfEntity>

    @Query("SELECT * FROM bar_shelves WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveShelf(): BarShelfEntity?

    @Query("SELECT * FROM bar_shelves WHERE id = :shelfId LIMIT 1")
    suspend fun findById(shelfId: Long): BarShelfEntity?

    @Query("SELECT * FROM bar_shelves WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): BarShelfEntity?

    @Query("SELECT COUNT(*) FROM bar_shelves")
    suspend fun countShelves(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM bar_shelves")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelf(shelf: BarShelfEntity): Long

    @Query("UPDATE bar_shelves SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE bar_shelves SET isActive = 1 WHERE id = :shelfId")
    suspend fun setActiveFlag(shelfId: Long)

    @Query(
        """
        UPDATE bar_shelves
        SET name = :name, normalizedName = :normalizedName
        WHERE id = :shelfId
        """
    )
    suspend fun updateShelfName(
        shelfId: Long,
        name: String,
        normalizedName: String
    )

    @Query("DELETE FROM bar_shelves WHERE id = :shelfId")
    suspend fun deleteShelfById(shelfId: Long)

    @Query("DELETE FROM bar_shelves")
    suspend fun deleteAllShelves()

    @Query("SELECT ingredientId FROM bar_shelf_ingredients WHERE shelfId = :shelfId")
    suspend fun getIngredientIdsForShelf(shelfId: Long): List<Long>

    @Query("SELECT shelfId FROM bar_shelf_ingredients WHERE ingredientId = :ingredientId")
    suspend fun getShelfIdsForIngredient(ingredientId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelfIngredient(ref: BarShelfIngredientCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertShelfIngredients(refs: List<BarShelfIngredientCrossRef>)

    @Query(
        """
        DELETE FROM bar_shelf_ingredients
        WHERE shelfId = :shelfId AND ingredientId = :ingredientId
        """
    )
    suspend fun deleteShelfIngredient(shelfId: Long, ingredientId: Long)

    @Query("DELETE FROM bar_shelf_ingredients WHERE shelfId = :shelfId")
    suspend fun clearShelfIngredients(shelfId: Long)

    @Query(
        """
        INSERT OR IGNORE INTO bar_shelf_ingredients (shelfId, ingredientId)
        SELECT :targetShelfId, ingredientId
        FROM bar_shelf_ingredients
        WHERE shelfId = :sourceShelfId
        """
    )
    suspend fun copyShelfIngredients(sourceShelfId: Long, targetShelfId: Long)
}
