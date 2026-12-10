package com.example.cocktailmanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.cocktailmanager.data.local.dao.BarShelfDao
import com.example.cocktailmanager.data.local.dao.CocktailDao
import com.example.cocktailmanager.data.local.dao.IngredientDao
import com.example.cocktailmanager.data.local.entity.BarShelfEntity
import com.example.cocktailmanager.data.local.entity.BarShelfIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.CocktailEntity
import com.example.cocktailmanager.data.local.entity.CocktailIngredientCrossRef
import com.example.cocktailmanager.data.local.entity.IngredientEntity

@Database(
    entities = [
        CocktailEntity::class,
        IngredientEntity::class,
        CocktailIngredientCrossRef::class,
        BarShelfEntity::class,
        BarShelfIngredientCrossRef::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CocktailDatabase : RoomDatabase() {

    abstract fun cocktailDao(): CocktailDao
    abstract fun ingredientDao(): IngredientDao
    abstract fun barShelfDao(): BarShelfDao

    companion object {
        @Volatile
        private var INSTANCE: CocktailDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN iconColor TEXT")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bar_shelves` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalizedName` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_bar_shelves_normalizedName`
                    ON `bar_shelves` (`normalizedName`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bar_shelf_ingredients` (
                        `shelfId` INTEGER NOT NULL,
                        `ingredientId` INTEGER NOT NULL,
                        PRIMARY KEY(`shelfId`, `ingredientId`),
                        FOREIGN KEY(`shelfId`) REFERENCES `bar_shelves`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`ingredientId`) REFERENCES `ingredients`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_bar_shelf_ingredients_shelfId`
                    ON `bar_shelf_ingredients` (`shelfId`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_bar_shelf_ingredients_ingredientId`
                    ON `bar_shelf_ingredients` (`ingredientId`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `bar_shelves` (`id`, `name`, `normalizedName`, `sortOrder`, `isActive`)
                    VALUES (1, 'My Bar', 'my bar', 0, 1)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `bar_shelf_ingredients` (`shelfId`, `ingredientId`)
                    SELECT 1, `id` FROM `ingredients` WHERE `isOnHand` = 1
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cocktails ADD COLUMN imageUri TEXT")
                db.execSQL("ALTER TABLE cocktails ADD COLUMN imageAttribution TEXT")
            }
        }

        fun getInstance(context: Context): CocktailDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CocktailDatabase::class.java,
                    "cocktail_manager.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
