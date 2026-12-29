package com.example.cocktailmanager.domain.model

import java.text.Normalizer
import java.util.Locale

data class CocktailSearchEvaluation(
    val score: Int,
    val matchedIngredients: List<String> = emptyList()
)

object CocktailSearchEngine {

    private val combiningMarksRegex = Regex("\\p{Mn}+")
    private val apostropheRegex = Regex("['\u2018\u2019\u02BC`]")
    private val nonAlnumRegex = Regex("[^a-z0-9]+")

    private data class IndexedIngredient(
        val displayName: String,
        val normalized: String,
        val tokens: List<String>
    )

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        val withoutAccents = combiningMarksRegex.replace(decomposed, "")
        val lower = withoutAccents.lowercase(Locale.ROOT)
        val withoutApostrophes = apostropheRegex.replace(lower, "")
        return nonAlnumRegex.replace(withoutApostrophes, " ").trim()
    }

    fun tokenize(normalized: String): List<String> {
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(' ').filter { it.isNotEmpty() }
    }

    /**
     * Evaluates how well [cocktail] matches [rawQuery] across structured fields only:
     * name, baseSpirit, ingredients, and style (category). Descriptions are excluded
     * to avoid unexpected matches on prose substrings.
     *
     * Returns null when [cocktail] does not match (or when [rawQuery] has no searchable tokens).
     * Lower [CocktailSearchEvaluation.score] values represent better matches.
     */
    fun evaluateCocktail(cocktail: Cocktail, rawQuery: String): CocktailSearchEvaluation? {
        val normalizedQuery = normalize(rawQuery)
        val queryTokens = tokenize(normalizedQuery)
        if (queryTokens.isEmpty()) return null

        val normalizedName = normalize(cocktail.name)
        val nameTokens = tokenize(normalizedName)

        val normalizedSpirit = normalize(cocktail.baseSpirit)
        val spiritTokens = tokenize(normalizedSpirit)

        val styleEntries = cocktail.styles
            .ifEmpty { listOf(cocktail.category.displayName) }
            .map { style ->
                val norm = normalize(style)
                norm to tokenize(norm)
            }
        val normalizedCategory = styleEntries.joinToString(" ") { it.first }
        val categoryTokens = styleEntries.flatMap { it.second }

        val indexedIngredients = cocktail.ingredients.map { item ->
            val norm = normalize(item.ingredient.name)
            IndexedIngredient(
                displayName = item.ingredient.name,
                normalized = norm,
                tokens = tokenize(norm)
            )
        }

        // 1. Whole-query match on cocktail name (highest priority)
        scoreWholeField(
            normalizedField = normalizedName,
            fieldTokens = nameTokens,
            normalizedQuery = normalizedQuery,
            queryTokens = queryTokens,
            exactScore = 0,
            startsWithBoundaryScore = 10,
            exactWordsScore = 15,
            startsWithScore = 20,
            wordPrefixesScore = 25,
            substringScore = 30,
            minSubstringLength = 3
        )?.let { nameScore ->
            return CocktailSearchEvaluation(score = nameScore)
        }

        // 2. Whole-query match on base spirit
        scoreWholeField(
            normalizedField = normalizedSpirit,
            fieldTokens = spiritTokens,
            normalizedQuery = normalizedQuery,
            queryTokens = queryTokens,
            exactScore = 35,
            startsWithBoundaryScore = 38,
            exactWordsScore = 40,
            startsWithScore = 43,
            wordPrefixesScore = 46,
            substringScore = 52,
            minSubstringLength = 4
        )?.let { spiritScore ->
            return CocktailSearchEvaluation(score = spiritScore)
        }

        // 3. Whole-query match on any ingredient
        var bestIngredientScore: Int? = null
        val matchedIngredientNames = LinkedHashSet<String>()
        for (ing in indexedIngredients) {
            val ingScore = scoreWholeField(
                normalizedField = ing.normalized,
                fieldTokens = ing.tokens,
                normalizedQuery = normalizedQuery,
                queryTokens = queryTokens,
                exactScore = 55,
                startsWithBoundaryScore = 58,
                exactWordsScore = 60,
                startsWithScore = 64,
                wordPrefixesScore = 67,
                substringScore = 73,
                minSubstringLength = 4
            )
            if (ingScore != null) {
                matchedIngredientNames.add(ing.displayName)
                if (bestIngredientScore == null || ingScore < bestIngredientScore) {
                    bestIngredientScore = ingScore
                }
            }
        }
        if (bestIngredientScore != null) {
            val allTokensVisible = queryTokens.all { token ->
                isTokenMatchedInVisibleFields(
                    token = token,
                    normalizedName = normalizedName,
                    nameTokens = nameTokens,
                    normalizedSpirit = normalizedSpirit,
                    spiritTokens = spiritTokens,
                    normalizedCategory = normalizedCategory,
                    categoryTokens = categoryTokens
                )
            }
            return CocktailSearchEvaluation(
                score = bestIngredientScore,
                matchedIngredients = if (allTokensVisible) emptyList() else matchedIngredientNames.toList()
            )
        }

        // 4. Whole-query match on any style / category
        styleEntries
            .mapNotNull { (normStyle, tokens) ->
                scoreWholeField(
                    normalizedField = normStyle,
                    fieldTokens = tokens,
                    normalizedQuery = normalizedQuery,
                    queryTokens = queryTokens,
                    exactScore = 78,
                    startsWithBoundaryScore = 80,
                    exactWordsScore = 82,
                    startsWithScore = 85,
                    wordPrefixesScore = 88,
                    substringScore = Int.MAX_VALUE,
                    minSubstringLength = Int.MAX_VALUE
                )
            }
            .minOrNull()
            ?.let { categoryScore ->
                return CocktailSearchEvaluation(score = categoryScore)
            }

        // 5. Cross-field multi-token AND match (e.g., "gin sour", "rum lime", "gin campari")
        if (queryTokens.size > 1) {
            var totalTokenCost = 0
            var worstTokenCost = 0
            val hiddenIngredientMatches = LinkedHashSet<String>()

            for (token in queryTokens) {
                val bestCost = bestSingleTokenCost(
                    token = token,
                    normalizedName = normalizedName,
                    nameTokens = nameTokens,
                    normalizedSpirit = normalizedSpirit,
                    spiritTokens = spiritTokens,
                    ingredients = indexedIngredients,
                    normalizedCategory = normalizedCategory,
                    categoryTokens = categoryTokens
                ) ?: return null

                totalTokenCost += bestCost
                if (bestCost > worstTokenCost) {
                    worstTokenCost = bestCost
                }

                val matchedVisible = isTokenMatchedInVisibleFields(
                    token = token,
                    normalizedName = normalizedName,
                    nameTokens = nameTokens,
                    normalizedSpirit = normalizedSpirit,
                    spiritTokens = spiritTokens,
                    normalizedCategory = normalizedCategory,
                    categoryTokens = categoryTokens
                )
                if (!matchedVisible) {
                    for (ing in indexedIngredients) {
                        if (matchTokenInField(ing.normalized, ing.tokens, token, minSubstringLength = 4) != null) {
                            hiddenIngredientMatches.add(ing.displayName)
                        }
                    }
                }
            }

            return CocktailSearchEvaluation(
                score = 100 + worstTokenCost + (totalTokenCost / queryTokens.size),
                matchedIngredients = hiddenIngredientMatches.toList()
            )
        }

        return null
    }

    /**
     * Evaluates how well [ingredient] matches [rawQuery] by name (and optionally category).
     * Lower return values represent better matches; null means no match.
     */
    fun evaluateIngredient(
        ingredient: Ingredient,
        rawQuery: String,
        includeCategory: Boolean = true
    ): Int? {
        val normalizedQuery = normalize(rawQuery)
        val queryTokens = tokenize(normalizedQuery)
        if (queryTokens.isEmpty()) return null

        val normalizedName = normalize(ingredient.name)
        val nameTokens = tokenize(normalizedName)

        scoreWholeField(
            normalizedField = normalizedName,
            fieldTokens = nameTokens,
            normalizedQuery = normalizedQuery,
            queryTokens = queryTokens,
            exactScore = 0,
            startsWithBoundaryScore = 10,
            exactWordsScore = 15,
            startsWithScore = 20,
            wordPrefixesScore = 25,
            substringScore = 30,
            minSubstringLength = 3
        )?.let { return it }

        if (!includeCategory) return null

        val normalizedCategory = normalize(ingredient.category.displayName)
        val categoryTokens = tokenize(normalizedCategory)

        scoreWholeField(
            normalizedField = normalizedCategory,
            fieldTokens = categoryTokens,
            normalizedQuery = normalizedQuery,
            queryTokens = queryTokens,
            exactScore = 45,
            startsWithBoundaryScore = 48,
            exactWordsScore = 50,
            startsWithScore = 54,
            wordPrefixesScore = 58,
            substringScore = Int.MAX_VALUE,
            minSubstringLength = Int.MAX_VALUE
        )?.let { return it }

        if (queryTokens.size > 1) {
            var total = 0
            var worst = 0
            for (token in queryTokens) {
                val cost = matchTokenInField(normalizedName, nameTokens, token, minSubstringLength = 3)
                    ?: matchTokenInField(
                        normalizedCategory,
                        categoryTokens,
                        token,
                        minSubstringLength = Int.MAX_VALUE
                    )?.plus(40)
                    ?: return null
                total += cost
                if (cost > worst) worst = cost
            }
            return 70 + worst + (total / queryTokens.size)
        }

        return null
    }

    /**
     * Evaluates how well a single label [text] (such as a spirit name) matches [rawQuery].
     * Lower return values represent better matches; null means no match.
     */
    fun evaluateText(text: String, rawQuery: String): Int? {
        val normalizedQuery = normalize(rawQuery)
        val queryTokens = tokenize(normalizedQuery)
        if (queryTokens.isEmpty()) return null

        val normalizedText = normalize(text)
        val textTokens = tokenize(normalizedText)

        return scoreWholeField(
            normalizedField = normalizedText,
            fieldTokens = textTokens,
            normalizedQuery = normalizedQuery,
            queryTokens = queryTokens,
            exactScore = 0,
            startsWithBoundaryScore = 10,
            exactWordsScore = 15,
            startsWithScore = 20,
            wordPrefixesScore = 25,
            substringScore = 30,
            minSubstringLength = 3
        )
    }

    private fun isTokenMatchedInVisibleFields(
        token: String,
        normalizedName: String,
        nameTokens: List<String>,
        normalizedSpirit: String,
        spiritTokens: List<String>,
        normalizedCategory: String,
        categoryTokens: List<String>
    ): Boolean {
        return matchTokenInField(normalizedName, nameTokens, token, minSubstringLength = 3) != null ||
            matchTokenInField(normalizedSpirit, spiritTokens, token, minSubstringLength = 4) != null ||
            matchTokenInField(normalizedCategory, categoryTokens, token, minSubstringLength = Int.MAX_VALUE) != null
    }

    private fun bestSingleTokenCost(
        token: String,
        normalizedName: String,
        nameTokens: List<String>,
        normalizedSpirit: String,
        spiritTokens: List<String>,
        ingredients: List<IndexedIngredient>,
        normalizedCategory: String,
        categoryTokens: List<String>
    ): Int? {
        var best: Int? = null

        fun consider(cost: Int?) {
            if (cost != null && (best == null || cost < best!!)) {
                best = cost
            }
        }

        consider(matchTokenInField(normalizedName, nameTokens, token, minSubstringLength = 3))
        consider(matchTokenInField(normalizedSpirit, spiritTokens, token, minSubstringLength = 4)?.plus(35))
        for (ing in ingredients) {
            consider(matchTokenInField(ing.normalized, ing.tokens, token, minSubstringLength = 4)?.plus(55))
        }
        consider(
            matchTokenInField(
                normalizedCategory,
                categoryTokens,
                token,
                minSubstringLength = Int.MAX_VALUE
            )?.plus(75)
        )

        return best
    }

    private fun scoreWholeField(
        normalizedField: String,
        fieldTokens: List<String>,
        normalizedQuery: String,
        queryTokens: List<String>,
        exactScore: Int,
        startsWithBoundaryScore: Int,
        exactWordsScore: Int,
        startsWithScore: Int,
        wordPrefixesScore: Int,
        substringScore: Int,
        minSubstringLength: Int
    ): Int? {
        if (normalizedField.isEmpty()) return null

        if (normalizedField == normalizedQuery) {
            return exactScore
        }

        if (normalizedField.startsWith(normalizedQuery) &&
            (normalizedField.length == normalizedQuery.length ||
                normalizedField[normalizedQuery.length] == ' ')
        ) {
            return startsWithBoundaryScore
        }

        if (queryTokens.all { qt -> fieldTokens.any { it == qt } }) {
            return exactWordsScore
        }

        if (normalizedField.startsWith(normalizedQuery)) {
            return startsWithScore
        }

        if (queryTokens.all { qt -> fieldTokens.any { it.startsWith(qt) } }) {
            return wordPrefixesScore
        }

        if (minSubstringLength != Int.MAX_VALUE) {
            val allTokensMatch = queryTokens.all { qt ->
                fieldTokens.any { it.startsWith(qt) } ||
                    (qt.length >= minSubstringLength && normalizedField.contains(qt))
            }
            if (allTokensMatch) {
                return substringScore
            }
        }

        return null
    }

    private fun matchTokenInField(
        normalizedField: String,
        fieldTokens: List<String>,
        token: String,
        minSubstringLength: Int
    ): Int? {
        if (normalizedField.isEmpty()) return null
        if (normalizedField == token) return 0
        if (normalizedField.startsWith(token) &&
            (normalizedField.length == token.length || normalizedField[token.length] == ' ')
        ) {
            return 2
        }
        if (fieldTokens.any { it == token }) return 4
        if (normalizedField.startsWith(token)) return 6
        if (fieldTokens.any { it.startsWith(token) }) return 8
        if (minSubstringLength != Int.MAX_VALUE &&
            token.length >= minSubstringLength &&
            normalizedField.contains(token)
        ) {
            return 14
        }
        return null
    }
}
