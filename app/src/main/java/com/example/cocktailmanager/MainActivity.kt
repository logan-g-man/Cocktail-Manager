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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import com.example.cocktailmanager.ui.navigation.CocktailApp
import com.example.cocktailmanager.ui.onboarding.StartupPhase
import com.example.cocktailmanager.ui.onboarding.StartupScreen
import com.example.cocktailmanager.ui.onboarding.StartupViewModel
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
        val displayPreferences = container.displayPreferences
        val shoppingPreferences = container.shoppingPreferences

        applySystemBarStyle(themePreferences.isDarkMode.value)

        setContent {
            val isDarkMode by themePreferences.isDarkMode.collectAsStateWithLifecycle()
            val imageDisplayMode by displayPreferences.imageDisplayMode.collectAsStateWithLifecycle()
            val pendingImportUri by incomingImportUri.collectAsStateWithLifecycle()
            val startupViewModel: StartupViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { StartupViewModel(repository) }
                }
            )
            val startupState by startupViewModel.uiState.collectAsStateWithLifecycle()

            DisposableEffect(isDarkMode) {
                applySystemBarStyle(isDarkMode)
                onDispose {}
            }

            CocktailManagerTheme(darkTheme = isDarkMode) {
                when (startupState.phase) {
                    StartupPhase.LOADING -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                        )
                    }
                    StartupPhase.CHOOSE_SETUP -> {
                        StartupScreen(
                            uiState = startupState,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = themePreferences::toggleDarkMode,
                            onChoosePreload = startupViewModel::choosePreloadStarterData,
                            onChooseStartFresh = startupViewModel::chooseStartFresh
                        )
                    }
                    StartupPhase.READY -> {
                        CocktailApp(
                            repository = repository,
                            explorePreferences = displayPreferences,
                            shoppingPreferences = shoppingPreferences,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = themePreferences::toggleDarkMode,
                            imageDisplayMode = imageDisplayMode,
                            onSelectImageDisplayMode = displayPreferences::setImageDisplayMode,
                            incomingImportUri = pendingImportUri,
                            onConsumeIncomingImportUri = { incomingImportUri.value = null }
                        )
                    }
                }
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
        val clipUri = runCatching {
            intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        }.getOrNull()
        val uri = try {
            when (intent.action) {
                Intent.ACTION_VIEW -> intent.data ?: clipUri
                Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                ) ?: clipUri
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
