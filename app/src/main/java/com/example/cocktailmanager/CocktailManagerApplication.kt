package com.example.cocktailmanager

import android.app.Application
import android.content.Context
import com.example.cocktailmanager.data.local.CocktailDatabase
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.RoomCocktailRepository
import com.example.cocktailmanager.ui.settings.DisplayPreferences
import com.example.cocktailmanager.ui.shopping.ShoppingPreferences
import com.example.cocktailmanager.ui.theme.ThemePreferences

class AppContainer(application: Application) {
    private val database: CocktailDatabase by lazy {
        CocktailDatabase.getInstance(application)
    }

    private val preferences by lazy {
        application.getSharedPreferences("cocktail_manager_prefs", Context.MODE_PRIVATE)
    }

    val repository: CocktailRepository by lazy {
        RoomCocktailRepository(
            database = database,
            preferences = preferences,
            onDeleteLocalPhoto = { uri ->
                CocktailPhotoStorage.deleteUserPhotoIfOwned(application, uri)
            },
            onEncodeLocalPhoto = { uri ->
                CocktailPhotoStorage.readUserPhotoAsBase64(application, uri)
            },
            onDecodeLocalPhoto = { base64 ->
                CocktailPhotoStorage.saveUserPhotoFromBase64(application, base64).getOrNull()
            }
        )
    }

    val themePreferences: ThemePreferences by lazy {
        ThemePreferences(preferences)
    }

    val displayPreferences: DisplayPreferences by lazy {
        DisplayPreferences(preferences)
    }

    val shoppingPreferences: ShoppingPreferences by lazy {
        ShoppingPreferences(preferences)
    }
}

class CocktailManagerApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
