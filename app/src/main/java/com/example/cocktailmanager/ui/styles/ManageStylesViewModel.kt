package com.example.cocktailmanager.ui.styles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ManageStylesUiState(
    val customStyles: List<CustomStyle> = emptyList(),
    val usageCountsByNormalizedName: Map<String, Int> = emptyMap(),
    val statusMessage: String? = null
) {
    fun usageCountFor(styleName: String): Int =
        usageCountsByNormalizedName[normalizeIngredientName(styleName)] ?: 0

    fun usageCountFor(category: CocktailCategory): Int =
        usageCountFor(category.displayName)
}

class ManageStylesViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ManageStylesUiState> = combine(
        repository.observeCustomStyles(),
        repository.observeAllCocktails(),
        statusMessage
    ) { customStyles, cocktails, message ->
        val counts = mutableMapOf<String, Int>()
        cocktails.forEach { cocktail ->
            cocktail.styles
                .map { normalizeIngredientName(it) }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { key ->
                    counts[key] = (counts[key] ?: 0) + 1
                }
        }
        ManageStylesUiState(
            customStyles = customStyles,
            usageCountsByNormalizedName = counts,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ManageStylesUiState()
    )

    fun createStyle(
        name: String,
        defaultColor: DrinkColor,
        onResult: (StyleOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.createCustomStyle(name = name, defaultColor = defaultColor)
            if (result is StyleOperationResult.Success) {
                statusMessage.value = "Created style \"${result.style.name}\""
            }
            onResult(result)
        }
    }

    fun updateStyle(
        styleId: Long,
        newName: String,
        newDefaultColor: DrinkColor,
        onResult: (StyleOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.updateCustomStyle(
                styleId = styleId,
                newName = newName,
                newDefaultColor = newDefaultColor
            )
            if (result is StyleOperationResult.Success) {
                statusMessage.value = "Updated style \"${result.style.name}\""
            }
            onResult(result)
        }
    }

    fun deleteStyle(
        style: CustomStyle,
        onDeleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.deleteCustomStyle(style.id)
            statusMessage.value = "Deleted style \"${style.name}\""
            onDeleted()
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }
}
