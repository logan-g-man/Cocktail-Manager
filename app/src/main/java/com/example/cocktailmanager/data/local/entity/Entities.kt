package com.example.cocktailmanager.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory

@Entity(tableName = "cocktails")
data class CocktailEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val description: String,
    val category: CocktailCategory,
    val baseSpirit: String,
    val glassware: GlasswareType,
    val iconColor: DrinkColor? = null,
    val garnish: String,
    val instructions: List<String>,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false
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
    val isOnHand: Boolean = false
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

fun IngredientEntity.toDomain(): Ingredient = Ingredient(
    id = id,
    name = name,
    category = category,
    isOnHand = isOnHand
)

fun CocktailWithIngredientDetails.toDomain(): Cocktail = Cocktail(
    id = cocktail.id,
    name = cocktail.name,
    description = cocktail.description,
    category = cocktail.category,
    baseSpirit = cocktail.baseSpirit,
    glassware = cocktail.glassware,
    iconColor = cocktail.iconColor,
    garnish = cocktail.garnish,
    instructions = cocktail.instructions,
    isFavorite = cocktail.isFavorite,
    isCustom = cocktail.isCustom,
    ingredients = ingredientRefs
        .sortedBy { it.crossRef.sortOrder }
        .map { ref ->
            CocktailIngredientItem(
                ingredient = ref.ingredient.toDomain(),
                amount = ref.crossRef.amount,
                isOptional = ref.crossRef.isOptional,
                sortOrder = ref.crossRef.sortOrder
            )
        }
)
