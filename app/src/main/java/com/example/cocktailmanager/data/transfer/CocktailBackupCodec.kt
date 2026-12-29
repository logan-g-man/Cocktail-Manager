package com.example.cocktailmanager.data.transfer

import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object CocktailBackupCodec {

    private const val KEY_SCHEMA_VERSION = "schemaVersion"
    private const val KEY_TYPE = "type"
    private const val KEY_EXPORTED_AT = "exportedAt"
    private const val KEY_RECIPES = "recipes"
    private const val KEY_BAR_INGREDIENTS = "barIngredients"
    private const val KEY_BAR_SHELVES = "barShelves"
    private const val KEY_CUSTOM_STYLES = "customStyles"

    private const val KEY_NAME = "name"
    private const val KEY_DESCRIPTION = "description"
    private const val KEY_CATEGORY = "category"
    private const val KEY_STYLES = "styles"
    private const val KEY_DEFAULT_COLOR = "defaultColor"
    private const val KEY_BASE_SPIRIT = "baseSpirit"
    private const val KEY_GLASSWARE = "glassware"
    private const val KEY_ICON_COLOR = "iconColor"
    private const val KEY_CUSTOM_PHOTO_BASE64 = "customPhotoBase64"
    private const val KEY_GARNISH = "garnish"
    private const val KEY_INSTRUCTIONS = "instructions"
    private const val KEY_IS_FAVORITE = "isFavorite"
    private const val KEY_IS_CUSTOM = "isCustom"
    private const val KEY_INGREDIENTS = "ingredients"
    private const val KEY_AMOUNT = "amount"
    private const val KEY_IS_OPTIONAL = "isOptional"
    private const val KEY_IS_ON_HAND = "isOnHand"
    private const val KEY_IS_ACTIVE = "isActive"
    private const val KEY_ON_HAND_INGREDIENTS = "onHandIngredients"

    private const val MAX_RECIPES = 2_000
    private const val MAX_BAR_INGREDIENTS = 5_000
    private const val MAX_BAR_SHELVES = 200
    private const val MAX_CUSTOM_STYLES = 200
    private const val MAX_STYLES_PER_RECIPE = 30
    private const val MAX_INGREDIENTS_PER_RECIPE = 100
    private const val MAX_INSTRUCTIONS_PER_RECIPE = 100
    private const val MAX_SHORT_TEXT_LENGTH = 500
    private const val MAX_LONG_TEXT_LENGTH = 8_000
    private const val MAX_EMBEDDED_PHOTOS_PER_PAYLOAD = 100

    fun encodeFullBackup(
        cocktails: List<Cocktail>,
        ingredients: List<Ingredient>,
        barShelves: List<BarShelfExportItem> = emptyList(),
        customStyles: List<CustomStyleExportItem> = emptyList(),
        exportedAt: Long = System.currentTimeMillis(),
        encodeLocalPhoto: ((String) -> String?)? = null
    ): String {
        val payload = CocktailBackupPayload(
            schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
            type = BackupPayloadType.BACKUP,
            exportedAt = exportedAt,
            recipes = cocktails.map {
                it.toExportItem(
                    includeFavorite = true,
                    encodeLocalPhoto = encodeLocalPhoto
                )
            },
            barIngredients = ingredients.map { it.toExportItem() },
            barShelves = barShelves,
            customStyles = customStyles
        )
        return encodePayload(payload)
    }

    fun encodeSingleRecipe(
        cocktail: Cocktail,
        exportedAt: Long = System.currentTimeMillis(),
        encodeLocalPhoto: ((String) -> String?)? = null
    ): String = encodeRecipes(
        cocktails = listOf(cocktail),
        exportedAt = exportedAt,
        encodeLocalPhoto = encodeLocalPhoto
    )

    fun encodeRecipes(
        cocktails: List<Cocktail>,
        exportedAt: Long = System.currentTimeMillis(),
        encodeLocalPhoto: ((String) -> String?)? = null
    ): String {
        val payload = CocktailBackupPayload(
            schemaVersion = CocktailBackupPayload.CURRENT_SCHEMA_VERSION,
            type = BackupPayloadType.RECIPE,
            exportedAt = exportedAt,
            recipes = cocktails.map {
                it.toExportItem(
                    includeFavorite = false,
                    encodeLocalPhoto = encodeLocalPhoto
                )
            },
            barIngredients = emptyList(),
            barShelves = emptyList()
        )
        return encodePayload(payload)
    }

    fun encodePayload(payload: CocktailBackupPayload): String {
        val root = JSONObject().apply {
            put(KEY_SCHEMA_VERSION, payload.schemaVersion)
            put(KEY_TYPE, payload.type.wireValue)
            put(KEY_EXPORTED_AT, payload.exportedAt)

            val recipesArray = JSONArray()
            payload.recipes.forEach { recipe ->
                recipesArray.put(encodeRecipe(recipe))
            }
            put(KEY_RECIPES, recipesArray)

            if (payload.type == BackupPayloadType.BACKUP || payload.barIngredients.isNotEmpty()) {
                val barArray = JSONArray()
                payload.barIngredients.forEach { item ->
                    barArray.put(
                        JSONObject().apply {
                            put(KEY_NAME, item.name)
                            put(KEY_CATEGORY, item.category.name)
                            put(KEY_IS_ON_HAND, item.isOnHand)
                        }
                    )
                }
                put(KEY_BAR_INGREDIENTS, barArray)
            }

            if (payload.barShelves.isNotEmpty()) {
                val shelvesArray = JSONArray()
                payload.barShelves.forEach { shelf ->
                    val onHandArray = JSONArray()
                    shelf.onHandIngredients.forEach { onHandArray.put(it) }
                    shelvesArray.put(
                        JSONObject().apply {
                            put(KEY_NAME, shelf.name)
                            put(KEY_IS_ACTIVE, shelf.isActive)
                            put(KEY_ON_HAND_INGREDIENTS, onHandArray)
                        }
                    )
                }
                put(KEY_BAR_SHELVES, shelvesArray)
            }

            if (payload.customStyles.isNotEmpty()) {
                val stylesArray = JSONArray()
                payload.customStyles.forEach { style ->
                    stylesArray.put(
                        JSONObject().apply {
                            put(KEY_NAME, style.name)
                            put(KEY_DEFAULT_COLOR, style.defaultColor.name)
                        }
                    )
                }
                put(KEY_CUSTOM_STYLES, stylesArray)
            }
        }
        return root.toString(2)
    }

    fun decode(json: String): Result<CocktailBackupPayload> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected file is empty."))
        }
        return try {
            val root = JSONObject(trimmed)
            if (!root.has(KEY_SCHEMA_VERSION)) {
                return Result.failure(
                    IllegalArgumentException("Not a valid Cocktail Manager file.")
                )
            }
            val schemaVersion = root.optInt(KEY_SCHEMA_VERSION, -1)
            if (schemaVersion < 1) {
                return Result.failure(
                    IllegalArgumentException("Not a valid Cocktail Manager file.")
                )
            }
            if (schemaVersion > CocktailBackupPayload.CURRENT_SCHEMA_VERSION) {
                return Result.failure(
                    IllegalArgumentException(
                        "This file was created with a newer version of Cocktail Manager."
                    )
                )
            }

            if (!root.has(KEY_RECIPES) || root.optJSONArray(KEY_RECIPES) == null) {
                return Result.failure(
                    IllegalArgumentException("This file does not contain recipe data.")
                )
            }

            val type = BackupPayloadType.fromWireValue(root.optString(KEY_TYPE, "backup"))
            val exportedAt = root.optLong(KEY_EXPORTED_AT, 0L)

            val recipesArray = root.getJSONArray(KEY_RECIPES)
            if (recipesArray.length() > MAX_RECIPES) {
                return Result.failure(
                    IllegalArgumentException("Backup contains too many recipes to import.")
                )
            }
            var embeddedPhotoCount = 0
            val recipes = buildList {
                for (i in 0 until recipesArray.length()) {
                    val obj = recipesArray.optJSONObject(i) ?: continue
                    val allowEmbeddedPhoto = embeddedPhotoCount < MAX_EMBEDDED_PHOTOS_PER_PAYLOAD
                    val parsed = decodeRecipe(obj, allowEmbeddedPhoto) ?: continue
                    if (parsed.embeddedPhotoBase64 != null) {
                        embeddedPhotoCount++
                    }
                    add(parsed)
                }
            }

            val barArray = root.optJSONArray(KEY_BAR_INGREDIENTS)
            if (barArray != null && barArray.length() > MAX_BAR_INGREDIENTS) {
                return Result.failure(
                    IllegalArgumentException("Backup contains too many bar ingredients to import.")
                )
            }
            val barIngredients = buildList {
                if (barArray != null) {
                    for (i in 0 until barArray.length()) {
                        val obj = barArray.optJSONObject(i) ?: continue
                        val name = sanitizeText(obj.optString(KEY_NAME, ""), MAX_SHORT_TEXT_LENGTH)
                        if (name.isEmpty()) continue
                        val category = parseEnum(
                            raw = obj.optString(KEY_CATEGORY, ""),
                            values = IngredientCategory.entries,
                            default = IngredientCategory.SPIRITS
                        )
                        val isOnHand = obj.optBoolean(KEY_IS_ON_HAND, false)
                        add(
                            BarIngredientExportItem(
                                name = name,
                                category = category,
                                isOnHand = isOnHand
                            )
                        )
                    }
                }
            }

            val shelvesArray = root.optJSONArray(KEY_BAR_SHELVES)
            if (shelvesArray != null && shelvesArray.length() > MAX_BAR_SHELVES) {
                return Result.failure(
                    IllegalArgumentException("Backup contains too many bar shelves to import.")
                )
            }
            val barShelves = buildList {
                if (shelvesArray != null) {
                    for (i in 0 until shelvesArray.length()) {
                        val obj = shelvesArray.optJSONObject(i) ?: continue
                        val name = sanitizeText(obj.optString(KEY_NAME, ""), MAX_SHORT_TEXT_LENGTH)
                        if (name.isEmpty()) continue
                        val isActive = obj.optBoolean(KEY_IS_ACTIVE, false)
                        val onHandArray = obj.optJSONArray(KEY_ON_HAND_INGREDIENTS)
                        val onHandNames = buildList {
                            if (onHandArray != null) {
                                val limit = minOf(onHandArray.length(), MAX_BAR_INGREDIENTS)
                                for (j in 0 until limit) {
                                    val ingName = sanitizeText(
                                        onHandArray.optString(j, ""),
                                        MAX_SHORT_TEXT_LENGTH
                                    )
                                    if (ingName.isNotEmpty()) add(ingName)
                                }
                            }
                        }
                        add(
                            BarShelfExportItem(
                                name = name,
                                isActive = isActive,
                                onHandIngredients = onHandNames
                            )
                        )
                    }
                }
            }

            val customStylesArray = root.optJSONArray(KEY_CUSTOM_STYLES)
            val customStyles = buildList {
                if (customStylesArray != null) {
                    val limit = minOf(customStylesArray.length(), MAX_CUSTOM_STYLES)
                    for (i in 0 until limit) {
                        val obj = customStylesArray.optJSONObject(i) ?: continue
                        val name = sanitizeText(obj.optString(KEY_NAME, ""), MAX_SHORT_TEXT_LENGTH)
                        if (name.isEmpty()) continue
                        val color = parseEnum(
                            raw = obj.optString(KEY_DEFAULT_COLOR, ""),
                            values = DrinkColor.entries,
                            default = DrinkColor.AMBER
                        )
                        add(CustomStyleExportItem(name = name, defaultColor = color))
                    }
                }
            }

            if (recipes.isEmpty() && barIngredients.isEmpty() && barShelves.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("No recipes or bar ingredients were found in this file.")
                )
            }

            Result.success(
                CocktailBackupPayload(
                    schemaVersion = schemaVersion,
                    type = type,
                    exportedAt = exportedAt,
                    recipes = recipes,
                    barIngredients = barIngredients,
                    barShelves = barShelves,
                    customStyles = customStyles
                )
            )
        } catch (_: JSONException) {
            Result.failure(
                IllegalArgumentException("Could not read this file. Please choose a valid Cocktail Manager JSON file.")
            )
        } catch (_: StackOverflowError) {
            Result.failure(
                IllegalArgumentException("Could not read this file. Please choose a valid Cocktail Manager JSON file.")
            )
        }
    }

    private fun encodeRecipe(recipe: RecipeExportItem): JSONObject = JSONObject().apply {
        put(KEY_NAME, recipe.name)
        put(KEY_DESCRIPTION, recipe.description)
        put(KEY_CATEGORY, recipe.category.name)
        val stylesArray = JSONArray()
        recipe.styles
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { stylesArray.put(it) }
        put(KEY_STYLES, stylesArray)
        put(KEY_BASE_SPIRIT, recipe.baseSpirit)
        put(KEY_GLASSWARE, recipe.glassware.name)
        if (recipe.iconColor != null) {
            put(KEY_ICON_COLOR, recipe.iconColor.name)
        } else {
            put(KEY_ICON_COLOR, JSONObject.NULL)
        }
        val safeEmbeddedPhoto = recipe.embeddedPhotoBase64
            ?.takeIf { CocktailPhotoStorage.decodeEmbeddedWebpBase64(it) != null }
        if (safeEmbeddedPhoto != null) {
            put(KEY_CUSTOM_PHOTO_BASE64, safeEmbeddedPhoto)
        }
        put(KEY_GARNISH, recipe.garnish)
        put(KEY_IS_FAVORITE, recipe.isFavorite)
        put(KEY_IS_CUSTOM, recipe.isCustom)

        val instructionsArray = JSONArray()
        recipe.instructions.forEach { step -> instructionsArray.put(step) }
        put(KEY_INSTRUCTIONS, instructionsArray)

        val ingredientsArray = JSONArray()
        recipe.ingredients.forEach { item ->
            ingredientsArray.put(
                JSONObject().apply {
                    put(KEY_NAME, item.name)
                    put(KEY_CATEGORY, item.category.name)
                    put(KEY_AMOUNT, item.amount)
                    put(KEY_IS_OPTIONAL, item.isOptional)
                }
            )
        }
        put(KEY_INGREDIENTS, ingredientsArray)
    }

    private fun decodeRecipe(obj: JSONObject, allowEmbeddedPhoto: Boolean): RecipeExportItem? {
        val name = sanitizeText(obj.optString(KEY_NAME, ""), MAX_SHORT_TEXT_LENGTH)
        if (name.isEmpty()) return null

        val category = parseEnum(
            raw = obj.optString(KEY_CATEGORY, ""),
            values = CocktailCategory.entries,
            default = CocktailCategory.CLASSIC
        )
        val stylesArray = obj.optJSONArray(KEY_STYLES)
        val styles = if (stylesArray != null) {
            buildList {
                val limit = minOf(stylesArray.length(), MAX_STYLES_PER_RECIPE)
                for (i in 0 until limit) {
                    val styleName = sanitizeText(stylesArray.optString(i, ""), MAX_SHORT_TEXT_LENGTH)
                    if (styleName.isNotEmpty()) add(styleName)
                }
            }
        } else {
            listOf(category.displayName)
        }

        val glassware = parseEnum(
            raw = obj.optString(KEY_GLASSWARE, ""),
            values = GlasswareType.entries,
            default = GlasswareType.ROCKS
        )
        val iconColorRaw = if (obj.isNull(KEY_ICON_COLOR)) null else obj.optString(KEY_ICON_COLOR, "")
        val iconColor = iconColorRaw
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> DrinkColor.entries.find { it.name.equals(raw, ignoreCase = true) } }

        val instructionsArray = obj.optJSONArray(KEY_INSTRUCTIONS)
        val instructions = buildList {
            if (instructionsArray != null) {
                val limit = minOf(instructionsArray.length(), MAX_INSTRUCTIONS_PER_RECIPE)
                for (i in 0 until limit) {
                    val step = sanitizeText(instructionsArray.optString(i, ""), MAX_LONG_TEXT_LENGTH)
                    if (step.isNotEmpty()) add(step)
                }
            }
        }

        val ingredientsArray = obj.optJSONArray(KEY_INGREDIENTS)
        val ingredients = buildList {
            if (ingredientsArray != null) {
                val limit = minOf(ingredientsArray.length(), MAX_INGREDIENTS_PER_RECIPE)
                for (i in 0 until limit) {
                    val ingObj = ingredientsArray.optJSONObject(i) ?: continue
                    val ingName = sanitizeText(ingObj.optString(KEY_NAME, ""), MAX_SHORT_TEXT_LENGTH)
                    if (ingName.isEmpty()) continue
                    val ingCategory = parseEnum(
                        raw = ingObj.optString(KEY_CATEGORY, ""),
                        values = IngredientCategory.entries,
                        default = IngredientCategory.SPIRITS
                    )
                    add(
                        RecipeIngredientExportItem(
                            name = ingName,
                            category = ingCategory,
                            amount = sanitizeText(ingObj.optString(KEY_AMOUNT, ""), MAX_SHORT_TEXT_LENGTH),
                            isOptional = ingObj.optBoolean(KEY_IS_OPTIONAL, false)
                        )
                    )
                }
            }
        }

        val rawEmbeddedPhoto = if (
            allowEmbeddedPhoto &&
            !obj.isNull(KEY_CUSTOM_PHOTO_BASE64)
        ) {
            obj.optString(KEY_CUSTOM_PHOTO_BASE64, "")
        } else {
            null
        }
        val safeEmbeddedPhoto = rawEmbeddedPhoto
            ?.filterNot { it.isWhitespace() }
            ?.takeIf { CocktailPhotoStorage.decodeEmbeddedWebpBase64(it) != null }

        return RecipeExportItem(
            name = name,
            description = sanitizeText(obj.optString(KEY_DESCRIPTION, ""), MAX_LONG_TEXT_LENGTH),
            category = category,
            styles = styles,
            baseSpirit = sanitizeText(obj.optString(KEY_BASE_SPIRIT, ""), MAX_SHORT_TEXT_LENGTH),
            glassware = glassware,
            iconColor = iconColor,
            imageUri = null,
            imageAttribution = null,
            embeddedPhotoBase64 = safeEmbeddedPhoto,
            garnish = sanitizeText(obj.optString(KEY_GARNISH, ""), MAX_SHORT_TEXT_LENGTH),
            instructions = instructions,
            isFavorite = obj.optBoolean(KEY_IS_FAVORITE, false),
            isCustom = obj.optBoolean(KEY_IS_CUSTOM, true),
            ingredients = ingredients
        )
    }

    private fun sanitizeText(raw: String, maxLength: Int): String =
        raw.replace("\u0000", "")
            .replace("\u001F", " ")
            .trim()
            .take(maxLength)

    private fun <T : Enum<T>> parseEnum(raw: String, values: List<T>, default: T): T =
        values.find { it.name.equals(raw.trim(), ignoreCase = true) } ?: default
}
