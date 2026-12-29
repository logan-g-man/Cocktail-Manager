package com.example.cocktailmanager.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.findBuiltInCategoryByStyleName

@Entity(tableName = "cocktails")
data class CocktailEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String,
    val category: CocktailCategory,
    @ColumnInfo(defaultValue = "")
    val styles: List<String> = emptyList(),
    val baseSpirit: String,
    val glassware: GlasswareType,
    val iconColor: DrinkColor? = null,
    val imageUri: String? = null,
    val imageAttribution: String? = null,
    val garnish: String,
    val instructions: List<String>,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false
)

@Entity(
    tableName = "custom_styles",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class CustomStyleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val normalizedName: String = normalizeIngredientName(name),
    val defaultColor: DrinkColor
)

@Entity(
    tableName = "ingredients",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class IngredientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val normalizedName: String = normalizeIngredientName(name),
    val category: IngredientCategory,
    /** Legacy single-bar column kept for migration safety on minSdk 24; per-shelf stock lives in bar_shelf_ingredients. */
    val isOnHand: Boolean = false
)

@Entity(
    tableName = "bar_shelves",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class BarShelfEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val normalizedName: String = normalizeIngredientName(name),
    val sortOrder: Int = 0,
    val isActive: Boolean = false
)

@Entity(
    tableName = "bar_shelf_ingredients",
    primaryKeys = ["shelfId", "ingredientId"],
    foreignKeys = [
        ForeignKey(
            entity = BarShelfEntity::class,
            parentColumns = ["id"],
            childColumns = ["shelfId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["shelfId"]),
        Index(value = ["ingredientId"])
    ]
)
data class BarShelfIngredientCrossRef(
    val shelfId: Long,
    val ingredientId: Long
)

data class BarShelfWithCount(
    @Embedded
    val shelf: BarShelfEntity,
    val onHandCount: Int
)

@Entity(
    tableName = "cocktail_ingredients",
    primaryKeys = ["cocktailId", "ingredientId"],
    foreignKeys = [
        ForeignKey(
            entity = CocktailEntity::class,
            parentColumns = ["id"],
            childColumns = ["cocktailId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["id"],
            childColumns = ["ingredientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["cocktailId"]),
        Index(value = ["ingredientId"])
    ]
)
data class CocktailIngredientCrossRef(
    val cocktailId: Long,
    val ingredientId: Long,
    val amount: String,
    val isOptional: Boolean = false,
    val sortOrder: Int = 0
)

data class IngredientRefWithIngredient(
    @Embedded
    val crossRef: CocktailIngredientCrossRef,
    @Relation(
        parentColumn = "ingredientId",
        entityColumn = "id"
    )
    val ingredient: IngredientEntity
)

data class CocktailWithIngredientDetails(
    @Embedded
    val cocktail: CocktailEntity,
    @Relation(
        entity = CocktailIngredientCrossRef::class,
        parentColumn = "id",
        entityColumn = "cocktailId"
    )
    val ingredientRefs: List<IngredientRefWithIngredient>
)

fun normalizeIngredientName(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

fun BarShelfWithCount.toDomain(): BarShelf = BarShelf(
    id = shelf.id,
    name = shelf.name,
    isActive = shelf.isActive,
    onHandCount = onHandCount
)

fun BarShelfEntity.toDomain(onHandCount: Int = 0): BarShelf = BarShelf(
    id = id,
    name = name,
    isActive = isActive,
    onHandCount = onHandCount
)

fun IngredientEntity.toDomain(isOnHandOverride: Boolean = isOnHand): Ingredient = Ingredient(
    id = id,
    name = name,
    category = category,
    isOnHand = isOnHandOverride
)

fun CustomStyleEntity.toDomain(): CustomStyle = CustomStyle(
    id = id,
    name = name,
    defaultColor = defaultColor
)

fun CocktailWithIngredientDetails.toDomain(
    onHandIngredientIds: Set<Long>? = null,
    customStyleColorsByNormalizedName: Map<String, DrinkColor> = emptyMap()
): Cocktail {
    val resolvedStyles = cocktail.styles
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { normalizeIngredientName(it) }

    val primaryStyleName = resolvedStyles.firstOrNull()
    val primaryBuiltIn = primaryStyleName?.let { findBuiltInCategoryByStyleName(it) }
    val primaryStyleColor = if (primaryStyleName != null && primaryBuiltIn == null) {
        customStyleColorsByNormalizedName[normalizeIngredientName(primaryStyleName)]
    } else {
        null
    }

    return Cocktail(
        id = cocktail.id,
        name = cocktail.name,
        description = cocktail.description,
        category = primaryBuiltIn ?: cocktail.category,
        styles = resolvedStyles,
        primaryStyleColor = primaryStyleColor,
        baseSpirit = cocktail.baseSpirit,
        glassware = cocktail.glassware,
        iconColor = cocktail.iconColor,
        imageUri = cocktail.imageUri,
        imageAttribution = cocktail.imageAttribution,
        garnish = cocktail.garnish,
        instructions = cocktail.instructions,
        isFavorite = cocktail.isFavorite,
        isCustom = cocktail.isCustom,
        ingredients = ingredientRefs
            .sortedBy { it.crossRef.sortOrder }
            .map { ref ->
                val onHand = onHandIngredientIds?.contains(ref.ingredient.id) ?: ref.ingredient.isOnHand
                CocktailIngredientItem(
                    ingredient = ref.ingredient.toDomain(isOnHandOverride = onHand),
                    amount = ref.crossRef.amount,
                    isOptional = ref.crossRef.isOptional,
                    sortOrder = ref.crossRef.sortOrder
                )
            }
    )
}
