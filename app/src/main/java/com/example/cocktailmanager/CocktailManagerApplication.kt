package com.example.cocktailmanager

import android.app.Application
import android.content.Context
import com.example.cocktailmanager.data.local.CocktailDatabase
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.RoomCocktailRepository
import com.example.cocktailmanager.ui.shopping.ShoppingPreferences
import com.example.cocktailmanager.ui.theme.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database: CocktailDatabase by lazy {
        CocktailDatabase.getInstance(application)
    }

    private val preferences by lazy {
        application.getSharedPreferences("cocktail_manager_prefs", Context.MODE_PRIVATE)
    }

    val repository: CocktailRepository by lazy {
        RoomCocktailRepository(database, preferences)
    }

    val themePreferences: ThemePreferences by lazy {
        ThemePreferences(preferences)
    }

    val shoppingPreferences: ShoppingPreferences by lazy {
        ShoppingPreferences(preferences)
    }
}

class CocktailManagerApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        applicationScope.launch {
            container.repository.seedIfEmpty()
        }
    }
}
