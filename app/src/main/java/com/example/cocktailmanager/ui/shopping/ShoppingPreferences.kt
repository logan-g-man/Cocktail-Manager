package com.example.cocktailmanager.ui.shopping

import android.content.SharedPreferences
import androidx.core.content.edit

interface ShoppingStateStore {
    fun loadSelectedCocktailIds(shelfId: Long): Set<Long>
    fun saveSelectedCocktailIds(shelfId: Long, ids: Set<Long>)
    fun loadManualIngredientIds(shelfId: Long): Set<Long> = emptySet()
    fun saveManualIngredientIds(shelfId: Long, ids: Set<Long>) {}
    fun loadCheckedIngredientIds(shelfId: Long): Set<Long>
    fun saveCheckedIngredientIds(shelfId: Long, ids: Set<Long>)
    fun clearShelf(shelfId: Long)
}

class ShoppingPreferences(
    private val preferences: SharedPreferences
) : ShoppingStateStore {

    override fun loadSelectedCocktailIds(shelfId: Long): Set<Long> {
        migrateLegacyIfNeeded(shelfId)
        val raw = preferences.getStringSet(selectedKey(shelfId), emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    override fun saveSelectedCocktailIds(shelfId: Long, ids: Set<Long>) {
        preferences.edit {
            putBoolean(KEY_LEGACY_MIGRATED, true)
            putStringSet(selectedKey(shelfId), ids.map { it.toString() }.toSet())
        }
    }

    override fun loadManualIngredientIds(shelfId: Long): Set<Long> {
        migrateLegacyIfNeeded(shelfId)
        val raw = preferences.getStringSet(manualKey(shelfId), emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    override fun saveManualIngredientIds(shelfId: Long, ids: Set<Long>) {
        preferences.edit {
            putBoolean(KEY_LEGACY_MIGRATED, true)
            putStringSet(manualKey(shelfId), ids.map { it.toString() }.toSet())
        }
    }

    override fun loadCheckedIngredientIds(shelfId: Long): Set<Long> {
        migrateLegacyIfNeeded(shelfId)
        val raw = preferences.getStringSet(checkedKey(shelfId), emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    override fun saveCheckedIngredientIds(shelfId: Long, ids: Set<Long>) {
        preferences.edit {
            putBoolean(KEY_LEGACY_MIGRATED, true)
            putStringSet(checkedKey(shelfId), ids.map { it.toString() }.toSet())
        }
    }

    override fun clearShelf(shelfId: Long) {
        clearShelf(preferences, shelfId)
    }

    private fun migrateLegacyIfNeeded(targetShelfId: Long) {
        if (preferences.getBoolean(KEY_LEGACY_MIGRATED, false)) return
        val hasLegacySelected = preferences.contains(LEGACY_KEY_SELECTED_COCKTAILS)
        val hasLegacyChecked = preferences.contains(LEGACY_KEY_CHECKED_INGREDIENTS)
        preferences.edit {
            if (hasLegacySelected && !preferences.contains(selectedKey(targetShelfId))) {
                val legacySelected = preferences
                    .getStringSet(LEGACY_KEY_SELECTED_COCKTAILS, emptySet())
                    .orEmpty()
                putStringSet(selectedKey(targetShelfId), legacySelected.toSet())
            }
            if (hasLegacyChecked && !preferences.contains(checkedKey(targetShelfId))) {
                val legacyChecked = preferences
                    .getStringSet(LEGACY_KEY_CHECKED_INGREDIENTS, emptySet())
                    .orEmpty()
                putStringSet(checkedKey(targetShelfId), legacyChecked.toSet())
            }
            remove(LEGACY_KEY_SELECTED_COCKTAILS)
            remove(LEGACY_KEY_CHECKED_INGREDIENTS)
            putBoolean(KEY_LEGACY_MIGRATED, true)
        }
    }

    companion object {
        private const val LEGACY_KEY_SELECTED_COCKTAILS = "shopping_selected_cocktail_ids"
        private const val LEGACY_KEY_CHECKED_INGREDIENTS = "shopping_checked_ingredient_ids"
        private const val KEY_LEGACY_MIGRATED = "shopping_prefs_migrated_to_shelves"

        private fun selectedKey(shelfId: Long) = "shopping_selected_cocktail_ids_shelf_$shelfId"
        private fun manualKey(shelfId: Long) = "shopping_manual_ingredient_ids_shelf_$shelfId"
        private fun checkedKey(shelfId: Long) = "shopping_checked_ingredient_ids_shelf_$shelfId"

        fun clearShelf(preferences: SharedPreferences, shelfId: Long) {
            preferences.edit {
                remove(selectedKey(shelfId))
                remove(manualKey(shelfId))
                remove(checkedKey(shelfId))
            }
        }
    }
}
