package com.example.cocktailmanager.ui.settings

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CocktailImageDisplayMode(
    val prefValue: String,
    val title: String,
    val subtitle: String
) {
    PHOTOS_EVERYWHERE(
        prefValue = "photos_everywhere",
        title = "Show Custom Photos",
        subtitle = "Show your cocktail photos in lists and recipe details, with icons otherwise"
    ),
    DETAIL_PHOTOS_ONLY(
        prefValue = "detail_photos_only",
        title = "Icons in Lists",
        subtitle = "Show icons in lists and your photos on recipe details"
    ),
    ICONS_ONLY(
        prefValue = "icons_only",
        title = "Icons Everywhere",
        subtitle = "Always display icons instead of photos"
    );

    val showPhotosInLists: Boolean
        get() = this == PHOTOS_EVERYWHERE

    val showPhotosInDetails: Boolean
        get() = this == PHOTOS_EVERYWHERE || this == DETAIL_PHOTOS_ONLY

    companion object {
        val DEFAULT: CocktailImageDisplayMode = PHOTOS_EVERYWHERE

        fun fromPrefValue(raw: String?): CocktailImageDisplayMode =
            entries.firstOrNull { it.prefValue == raw } ?: DEFAULT
    }
}

class DisplayPreferences(
    private val preferences: SharedPreferences
) {
    private val _imageDisplayMode = MutableStateFlow(
        CocktailImageDisplayMode.fromPrefValue(
            preferences.getString(KEY_IMAGE_DISPLAY_MODE, null)
        )
    )
    val imageDisplayMode: StateFlow<CocktailImageDisplayMode> = _imageDisplayMode.asStateFlow()

    fun setImageDisplayMode(mode: CocktailImageDisplayMode) {
        if (_imageDisplayMode.value == mode) return
        preferences.edit { putString(KEY_IMAGE_DISPLAY_MODE, mode.prefValue) }
        _imageDisplayMode.value = mode
    }

    companion object {
        private const val KEY_IMAGE_DISPLAY_MODE = "cocktail_image_display_mode"
    }
}
