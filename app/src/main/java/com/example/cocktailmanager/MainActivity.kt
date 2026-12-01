package com.example.cocktailmanager

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.ui.navigation.CocktailApp
import com.example.cocktailmanager.ui.theme.CocktailManagerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as CocktailManagerApplication).container
        val repository = container.repository
        val themePreferences = container.themePreferences
        val shoppingPreferences = container.shoppingPreferences

        applySystemBarStyle(themePreferences.isDarkMode.value)

        setContent {
            val isDarkMode by themePreferences.isDarkMode.collectAsStateWithLifecycle()

            DisposableEffect(isDarkMode) {
                applySystemBarStyle(isDarkMode)
                onDispose {}
            }

            CocktailManagerTheme(darkTheme = isDarkMode) {
                CocktailApp(
                    repository = repository,
                    shoppingPreferences = shoppingPreferences,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = themePreferences::toggleDarkMode
                )
            }
        }
    }

    private fun applySystemBarStyle(isDarkMode: Boolean) {
        val barStyle = if (isDarkMode) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }
}
