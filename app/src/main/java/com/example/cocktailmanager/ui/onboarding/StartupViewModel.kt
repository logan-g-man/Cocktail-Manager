package com.example.cocktailmanager.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StartupPhase {
    LOADING,
    CHOOSE_SETUP,
    READY
}

enum class StartupOption {
    PRELOAD,
    FRESH
}

data class StartupUiState(
    val phase: StartupPhase = StartupPhase.LOADING,
    val isApplyingChoice: Boolean = false,
    val selectedOption: StartupOption? = null
)

class StartupViewModel(
    private val repository: CocktailRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(StartupUiState())
    val uiState: StateFlow<StartupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val needsChoice = withContext(ioDispatcher) {
                repository.resolveInitialStartup()
            }
            _uiState.update {
                it.copy(
                    phase = if (needsChoice) StartupPhase.CHOOSE_SETUP else StartupPhase.READY
                )
            }
        }
    }

    fun choosePreloadStarterData() {
        applySetupChoice(StartupOption.PRELOAD)
    }

    fun chooseStartFresh() {
        applySetupChoice(StartupOption.FRESH)
    }

    private fun applySetupChoice(option: StartupOption) {
        val current = _uiState.value
        if (current.phase != StartupPhase.CHOOSE_SETUP || current.isApplyingChoice) return

        _uiState.update {
            it.copy(
                isApplyingChoice = true,
                selectedOption = option
            )
        }

        viewModelScope.launch {
            try {
                withContext(ioDispatcher) {
                    repository.completeInitialSetup(
                        preloadStarterData = option == StartupOption.PRELOAD
                    )
                }
                _uiState.update {
                    it.copy(
                        phase = StartupPhase.READY,
                        isApplyingChoice = false
                    )
                }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isApplyingChoice = false,
                        selectedOption = null
                    )
                }
            }
        }
    }
}
