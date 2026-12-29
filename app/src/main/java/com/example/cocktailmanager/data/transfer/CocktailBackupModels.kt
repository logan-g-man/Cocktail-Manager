package com.example.cocktailmanager.data.transfer

import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.resolvePrimaryBuiltInCategory

enum class BackupPayloadType(val wireValue: String) {
    BACKUP("backup"),
    RECIPE("recipe");

    companion object {
        fun fromWireValue(value: String?): BackupPayloadType =
            entries.find { it.wireValue.equals(value, ignoreCase = true) } ?: BACKUP
    }
}

data class BarIngredientExportItem(
    val name: String,
    val category: IngredientCategory,
    val isOnHand: Boolean
)

data class BarShelfExportItem(
    val name: String,
    val isActive: Boolean = false,
    val onHandIngredients: List<String> = emptyList()
)

data class RecipeIngredientExportItem(
    val name: String,
    val category: IngredientCategory,
    val amount: String,
    val isOptional: Boolean = false
)

data class CustomStyleExportItem(
    val name: String,
    val defaultColor: DrinkColor
)

data class RecipeExportItem(
    val name: String,
    val description: String,
    val category: CocktailCategory,
    val styles: List<String> = listOf(category.displayName),
    val baseSpirit: String,
    val glassware: GlasswareType,
    val iconColor: DrinkColor? = null,
    val imageUri: String? = null,
    val imageAttribution: String? = null,
    val embeddedPhotoBase64: String? = null,
    val garnish: String,
    val instructions: List<String>,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = true,
    val ingredients: List<RecipeIngredientExportItem>
)

data class CocktailBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val type: BackupPayloadType,
    val exportedAt: Long,
    val recipes: List<RecipeExportItem>,
    val barIngredients: List<BarIngredientExportItem> = emptyList(),
    val barShelves: List<BarShelfExportItem> = emptyList(),
    val customStyles: List<CustomStyleExportItem> = emptyList()
) {
    val isSingleRecipeShare: Boolean
        get() = type == BackupPayloadType.RECIPE &&
            recipes.size == 1 &&
            barIngredients.isEmpty() &&
            barShelves.isEmpty()

    val isMultiRecipeShare: Boolean
        get() = type == BackupPayloadType.RECIPE &&
            recipes.size > 1 &&
            barIngredients.isEmpty() &&
            barShelves.isEmpty()

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

enum class ImportMode {
    MERGE_UPDATE,
    IMPORT_AS_COPY,
    REPLACE_ALL
}

data class ImportPreview(
    val payload: CocktailBackupPayload,
    val newRecipeCount: Int,
    val matchingRecipeCount: Int,
    val totalInventoryCount: Int,
    val onHandInventoryCount: Int,
    val shelfCount: Int = 0,
    val customPhotoCount: Int = 0
)

data class ImportResult(
    val addedRecipes: Int,
    val updatedRecipes: Int,
    val totalInventoryRestored: Int,
    val onHandRestored: Int,
    val shelvesRestored: Int = 0,
    val singleImportedCocktailId: Long? = null
)

fun CustomStyle.toExportItem(): CustomStyleExportItem = CustomStyleExportItem(
    name = name,
    defaultColor = defaultColor
)

fun Ingredient.toExportItem(): BarIngredientExportItem = BarIngredientExportItem(
    name = name,
    category = category,
    isOnHand = isOnHand
)

fun Cocktail.toExportItem(
    includeFavorite: Boolean,
    encodeLocalPhoto: ((String) -> String?)? = null
): RecipeExportItem {
    val embeddedPhotoBase64 = if (
        CocktailPhotoStorage.isUserPhotoUri(imageUri) &&
        encodeLocalPhoto != null
    ) {
        encodeLocalPhoto(imageUri!!)
            ?.takeIf { CocktailPhotoStorage.decodeEmbeddedWebpBase64(it) != null }
    } else {
        null
    }
    val resolvedStyles = styles
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return RecipeExportItem(
        name = name,
        description = description,
        category = category,
        styles = resolvedStyles,
        baseSpirit = baseSpirit,
        glassware = glassware,
        iconColor = iconColor,
        imageUri = null,
        imageAttribution = null,
        embeddedPhotoBase64 = embeddedPhotoBase64,
        garnish = garnish,
        instructions = instructions,
        isFavorite = if (includeFavorite) isFavorite else false,
        isCustom = isCustom,
        ingredients = ingredients
            .sortedBy { it.sortOrder }
            .map { item ->
                RecipeIngredientExportItem(
                    name = item.ingredient.name,
                    category = item.ingredient.category,
                    amount = item.amount,
                    isOptional = item.isOptional
                )
            }
    )
}

fun RecipeExportItem.toDraft(
    existingId: Long? = null,
    overrideName: String? = null,
    isFavoriteOverride: Boolean = isFavorite,
    isCustomOverride: Boolean = isCustom,
    imageUriOverride: String? = imageUri,
    imageAttributionOverride: String? = imageAttribution
): CocktailDraft {
    val resolvedStyles = styles
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return CocktailDraft(
        id = existingId,
        name = (overrideName ?: name).trim(),
        description = description.trim(),
        category = resolvePrimaryBuiltInCategory(resolvedStyles, fallback = category),
        styles = resolvedStyles,
        baseSpirit = baseSpirit.trim(),
        glassware = glassware,
        iconColor = iconColor,
        imageUri = imageUriOverride,
        imageAttribution = imageAttributionOverride,
        garnish = garnish.trim(),
        instructions = instructions.map { it.trim() }.filter { it.isNotEmpty() },
        ingredients = ingredients.map { item ->
            CocktailIngredientDraft(
                ingredientName = item.name.trim(),
                ingredientCategory = item.category,
                amount = item.amount.trim(),
                isOptional = item.isOptional
            )
        },
        isFavorite = isFavoriteOverride,
        isCustom = isCustomOverride
    )
}
