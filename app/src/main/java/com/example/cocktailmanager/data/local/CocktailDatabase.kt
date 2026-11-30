package com.example.cocktailmanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.cocktailmanager.data.local.dao.CocktailDao
import com.example.cocktailmanager.data.local.dao.IngredientDao
import com.example.cocktailmanager.data.local.entity.CocktailEntity
import com.example.cocktailmanager.data.local.entity.CocktailIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.IngredientEntity

@Database(
    entities = [
        CocktailEntity::class,
        IngredientEntity::class,
        CocktailIngredientCrossRef::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class CocktailDatabase : RoomDatabase() {

    abstract fun cocktailDao(): CocktailDao
    abstract fun ingredientDao(): IngredientDao

    companion object {
        @Volatile
        private var INSTANCE: CocktailDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN iconColor TEXT")
            }
        }

        fun getInstance(context: Context): CocktailDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CocktailDatabase::class.java,
                    "cocktail_manager.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
