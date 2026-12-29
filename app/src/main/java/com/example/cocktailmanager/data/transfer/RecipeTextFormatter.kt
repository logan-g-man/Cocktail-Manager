package com.example.cocktailmanager.data.transfer

import com.example.cocktailmanager.domain.model.Cocktail

object RecipeTextFormatter {

    fun format(cocktail: Cocktail): String = buildString {
        appendLine(cocktail.name.trim())

        val metaParts = buildList {
            if (cocktail.styles.isNotEmpty()) {
                add(cocktail.styles.joinToString(" / "))
            }
            add(cocktail.glassware.displayName)
            if (cocktail.garnish.isNotBlank()) {
                add("Garnish: ${cocktail.garnish.trim()}")
            }
        }
        appendLine(metaParts.joinToString(" • "))

        if (cocktail.description.isNotBlank()) {
            appendLine()
            appendLine(cocktail.description.trim())
        }

        val sortedIngredients = cocktail.ingredients.sortedBy { it.sortOrder }
        if (sortedIngredients.isNotEmpty()) {
            appendLine()
            appendLine("Ingredients:")
            sortedIngredients.forEach { item ->
                val amountPart = item.amount.trim()
                val optionalSuffix = if (item.isOptional) " (optional)" else ""
                val line = if (amountPart.isNotEmpty()) {
                    "• $amountPart ${item.ingredient.name.trim()}$optionalSuffix"
                } else {
                    "• ${item.ingredient.name.trim()}$optionalSuffix"
                }
                appendLine(line)
            }
        }

        val steps = cocktail.instructions.map { it.trim() }.filter { it.isNotEmpty() }
        if (steps.isNotEmpty()) {
            appendLine()
            appendLine("Instructions:")
            steps.forEachIndexed { index, step ->
                appendLine("${index + 1}. $step")
            }
        }
    }.trimEnd()
}
