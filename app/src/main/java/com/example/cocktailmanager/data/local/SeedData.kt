package com.example.cocktailmanager.data.local

import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.IngredientCategory
import org.json.JSONArray
import org.json.JSONObject

object RecipeTextSanitizer {
    private val numericDecimalEntity = Regex("&#(\\d+);")
    private val numericHexEntity = Regex("&#[xX]([0-9a-fA-F]+);")
    private val htmlTagRegex = Regex("</?[a-zA-Z][^>]*>")
    private val markdownLinkRegex = Regex("\\[([^]]+)]\\([^)]+\\)")
    private val markdownHeadingRegex = Regex("(?m)^[ \\t]*#{1,6}[ \\t]+")
    private val indentedBulletRegex = Regex("(?m)^[ \\t]{2,}- ")
    private val boldStarRegex = Regex("\\*\\*([^*\\n]+?)\\*\\*")
    private val brokenBoldStartRegex = Regex("(?<!\\*)\\*([^*\\n]+?)\\*\\*")
    private val brokenBoldEndRegex = Regex("\\*\\*([^*\\n]+?)\\*(?!\\*)")
    private val italicStarRegex = Regex("(?<!\\*)\\*(?!\\*)([^*\\n]+?)(?<!\\*)\\*(?!\\*)")
    private val boldUnderscoreRegex = Regex("__([^_\\n]+?)__")
    private val italicUnderscoreRegex = Regex("(?<!\\w)_([^_\\n]+?)_(?!\\w)")
    private val strikeRegex = Regex("~~([^~\\n]+?)~~")
    private val inlineCodeRegex = Regex("`([^`\\n]+?)`")
    private val trailingFootnoteStarRegex = Regex("([.!?)”\"])\\*(?=\\s|$)")

    private val namedEntities = listOf(
        "&amp;" to "&",
        "&quot;" to "\"",
        "&apos;" to "'",
        "&lt;" to "<",
        "&gt;" to ">",
        "&nbsp;" to " ",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&frasl;" to "/",
        "&hellip;" to "…",
        "&lsquo;" to "‘",
        "&rsquo;" to "’",
        "&ldquo;" to "“",
        "&rdquo;" to "”"
    )

    fun sanitize(raw: String): String {
        if (raw.isEmpty()) return raw
        var text = raw

        // Decode HTML entities up to two passes to catch double-encoded entities (e.g. &amp;#039;)
        repeat(2) {
            val decoded = decodeHtmlEntities(text)
            if (decoded == text) return@repeat
            text = decoded
        }

        text = htmlTagRegex.replace(text, "")
        text = markdownLinkRegex.replace(text, "$1")
        text = markdownHeadingRegex.replace(text, "")
        text = indentedBulletRegex.replace(text, "- ")
        text = boldStarRegex.replace(text, "$1")
        text = brokenBoldStartRegex.replace(text, "$1")
        text = brokenBoldEndRegex.replace(text, "$1")
        text = italicStarRegex.replace(text, "$1")
        text = boldUnderscoreRegex.replace(text, "$1")
        text = italicUnderscoreRegex.replace(text, "$1")
        text = strikeRegex.replace(text, "$1")
        text = inlineCodeRegex.replace(text, "$1")
        text = trailingFootnoteStarRegex.replace(text, "$1")
        text = text.replace('\u00A0', ' ')

        return text.trim()
    }

    private fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var text = input
        for ((entity, replacement) in namedEntities) {
            if (text.contains(entity)) {
                text = text.replace(entity, replacement)
            }
        }
        text = numericDecimalEntity.replace(text) { match ->
            val codePoint = match.groupValues[1].toIntOrNull()
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        text = numericHexEntity.replace(text) { match ->
            val codePoint = match.groupValues[1].toIntOrNull(16)
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        return text
    }
}

object SeedData {

    const val CURRENT_SEED_VERSION = 5
    private const val STARTER_RESOURCE_PATH = "starter_library.json"

    val initialRecipes: List<CocktailDraft> by lazy {
        loadStarterRecipes()
    }

    val starterRecipeCount: Int
        get() = initialRecipes.size

    val starterIngredientCount: Int by lazy {
        initialRecipes
            .asSequence()
            .flatMap { it.ingredients.asSequence() }
            .map { normalizeIngredientName(it.ingredientName) }
            .filter { it.isNotEmpty() }
            .toSet()
            .size
    }

    fun recipesAddedSince(version: Int): List<CocktailDraft> =
        if (version < CURRENT_SEED_VERSION) initialRecipes else emptyList()

    private fun loadStarterRecipes(): List<CocktailDraft> {
        val stream = SeedData::class.java.classLoader?.getResourceAsStream(STARTER_RESOURCE_PATH)
            ?: SeedData::class.java.getResourceAsStream("/$STARTER_RESOURCE_PATH")
            ?: error("Missing bundled starter library resource: $STARTER_RESOURCE_PATH")

        val rawJson = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val rootArray = JSONArray(rawJson)

        return buildList(rootArray.length()) {
            for (i in 0 until rootArray.length()) {
                val obj = rootArray.optJSONObject(i) ?: continue
                parseRecipe(obj)?.let(::add)
            }
        }
    }

    private fun parseRecipe(obj: JSONObject): CocktailDraft? {
        val name = obj.optString("name", "").trim()
        if (name.isEmpty()) return null

        val category = parseEnum(
            raw = obj.optString("category", ""),
            values = CocktailCategory.entries,
            default = CocktailCategory.CLASSIC
        )
        val glassware = parseEnum(
            raw = obj.optString("glassware", ""),
            values = GlasswareType.entries,
            default = GlasswareType.ROCKS
        )

        val instructionsArray = obj.optJSONArray("instructions")
        val instructions = buildList {
            if (instructionsArray != null) {
                for (i in 0 until instructionsArray.length()) {
                    val step = RecipeTextSanitizer.sanitize(instructionsArray.optString(i, ""))
                    if (step.isNotEmpty()) add(step)
                }
            }
        }

        val ingredientsArray = obj.optJSONArray("ingredients")
        val ingredients = buildList {
            if (ingredientsArray != null) {
                for (i in 0 until ingredientsArray.length()) {
                    val ingObj = ingredientsArray.optJSONObject(i) ?: continue
                    val ingName = ingObj.optString("name", "").trim()
                    if (ingName.isEmpty()) continue
                    val ingCategory = parseEnum(
                        raw = ingObj.optString("category", ""),
                        values = IngredientCategory.entries,
                        default = IngredientCategory.BITTERS_GARNISH
                    )
                    add(
                        CocktailIngredientDraft(
                            ingredientName = ingName,
                            ingredientCategory = ingCategory,
                            amount = ingObj.optString("amount", "").trim(),
                            isOptional = ingObj.optBoolean("isOptional", false)
                        )
                    )
                }
            }
        }
        if (ingredients.isEmpty()) return null

        return CocktailDraft(
            name = name,
            description = RecipeTextSanitizer.sanitize(obj.optString("description", "")),
            category = category,
            baseSpirit = obj.optString("baseSpirit", "").trim().ifEmpty { "Mixed" },
            glassware = glassware,
            garnish = RecipeTextSanitizer.sanitize(obj.optString("garnish", "")),
            instructions = instructions,
            ingredients = ingredients,
            isFavorite = false,
            isCustom = false
        )
    }

    private fun <T : Enum<T>> parseEnum(raw: String, values: List<T>, default: T): T =
        values.find { it.name.equals(raw.trim(), ignoreCase = true) } ?: default
}
