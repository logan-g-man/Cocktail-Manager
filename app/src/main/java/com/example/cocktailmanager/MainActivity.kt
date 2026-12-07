package com.example.cocktailmanager

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.BadParcelableException
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import com.example.cocktailmanager.ui.navigation.CocktailApp
import com.example.cocktailmanager.ui.theme.CocktailManagerTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val incomingImportUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            extractIncomingUri(intent)?.let { uri ->
                incomingImportUri.value = uri
            }
        }

        val container = (application as CocktailManagerApplication).container
        val repository = container.repository
        val themePreferences = container.themePreferences
        val shoppingPreferences = container.shoppingPreferences

        applySystemBarStyle(themePreferences.isDarkMode.value)

        setContent {
            val isDarkMode by themePreferences.isDarkMode.collectAsStateWithLifecycle()
            val pendingImportUri by incomingImportUri.collectAsStateWithLifecycle()

            DisposableEffect(isDarkMode) {
                applySystemBarStyle(isDarkMode)
                onDispose {}
            }

            CocktailManagerTheme(darkTheme = isDarkMode) {
                CocktailApp(
                    repository = repository,
                    shoppingPreferences = shoppingPreferences,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = themePreferences::toggleDarkMode,
                    incomingImportUri = pendingImportUri,
                    onConsumeIncomingImportUri = { incomingImportUri.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingUri(intent)?.let { uri ->
            incomingImportUri.value = uri
        }
    }

    private fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        val uri = try {
            when (intent.action) {
                Intent.ACTION_VIEW -> intent.data
                Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                else -> null
            }
        } catch (_: BadParcelableException) {
            null
        } catch (_: RuntimeException) {
            null
        } ?: return null

        return uri.takeIf { ShareFileHelper.isAllowedIncomingUri(it, packageName) }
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
