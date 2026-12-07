package com.example.cocktailmanager.ui.shopping

import android.content.SharedPreferences
import androidx.core.content.edit

class ShoppingPreferences(
    private val preferences: SharedPreferences
) {
    fun loadSelectedCocktailIds(): Set<Long> {
        val raw = preferences.getStringSet(KEY_SELECTED_COCKTAILS, emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun saveSelectedCocktailIds(ids: Set<Long>) {
        preferences.edit {
            putStringSet(KEY_SELECTED_COCKTAILS, ids.map { it.toString() }.toSet())
        }
    }

    fun loadCheckedIngredientIds(): Set<Long> {
        val raw = preferences.getStringSet(KEY_CHECKED_INGREDIENTS, emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun saveCheckedIngredientIds(ids: Set<Long>) {
        preferences.edit {
            putStringSet(KEY_CHECKED_INGREDIENTS, ids.map { it.toString() }.toSet())
        }
    }

    companion object {
        private const val KEY_SELECTED_COCKTAILS = "shopping_selected_cocktail_ids"
        private const val KEY_CHECKED_INGREDIENTS = "shopping_checked_ingredient_ids"
    }
}
