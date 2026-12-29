package com.example.cocktailmanager.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.cocktailmanager.data.local.entity.CustomStyleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomStyleDao {

    @Query("SELECT * FROM custom_styles ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CustomStyleEntity>>

    @Query("SELECT * FROM custom_styles ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CustomStyleEntity>

    @Query("SELECT * FROM custom_styles WHERE id = :styleId LIMIT 1")
    suspend fun findById(styleId: Long): CustomStyleEntity?

    @Query("SELECT * FROM custom_styles WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): CustomStyleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(style: CustomStyleEntity): Long

    @Update
    suspend fun update(style: CustomStyleEntity)

    @Query("DELETE FROM custom_styles WHERE id = :styleId")
    suspend fun deleteById(styleId: Long)

    @Query("DELETE FROM custom_styles")
    suspend fun deleteAll()
}
