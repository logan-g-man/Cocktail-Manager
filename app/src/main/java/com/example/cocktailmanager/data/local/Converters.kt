package com.example.cocktailmanager.data.local

import androidx.room.TypeConverter
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.IngredientCategory

private const val STEP_DELIMITER = "\u001F"

class Converters {

    @TypeConverter
    fun fromInstructionsList(steps: List<String>): String =
        steps.joinToString(separator = STEP_DELIMITER)

    @TypeConverter
    fun toInstructionsList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.split(STEP_DELIMITER)

    @TypeConverter
    fun fromCocktailCategory(category: CocktailCategory): String = category.name

    @TypeConverter
    fun toCocktailCategory(value: String): CocktailCategory =
        CocktailCategory.entries.find { it.name == value } ?: CocktailCategory.CLASSIC

    @TypeConverter
    fun fromGlasswareType(glassware: GlasswareType): String = glassware.name

    @TypeConverter
    fun toGlasswareType(value: String): GlasswareType =
        GlasswareType.entries.find { it.name == value } ?: GlasswareType.ROCKS

    @TypeConverter
    fun fromIngredientCategory(category: IngredientCategory): String = category.name

    @TypeConverter
    fun toIngredientCategory(value: String): IngredientCategory =
        IngredientCategory.entries.find { it.name == value } ?: IngredientCategory.SPIRITS

    @TypeConverter
    fun fromDrinkColor(color: DrinkColor?): String? = color?.name

    @TypeConverter
    fun toDrinkColor(value: String?): DrinkColor? =
        value?.let { name -> DrinkColor.entries.find { it.name == name } }
}
