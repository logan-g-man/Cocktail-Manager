package com.example.cocktailmanager.ui.shelves

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.ShelfOperationResult
import com.example.cocktailmanager.domain.model.BarShelf
import com.example.cocktailmanager.domain.model.DEFAULT_BAR_SHELF_NAME
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BarShelvesUiState(
    val shelves: List<BarShelf> = emptyList(),
    val activeShelf: BarShelf? = null,
    val statusMessage: String? = null
) {
    val activeShelfName: String
        get() = activeShelf?.name ?: DEFAULT_BAR_SHELF_NAME
}

class BarShelvesViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BarShelvesUiState> = combine(
        repository.observeBarShelves(),
        statusMessage
    ) { shelves, message ->
        val active = shelves.firstOrNull { it.isActive } ?: shelves.firstOrNull()
        BarShelvesUiState(
            shelves = shelves,
            activeShelf = active,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BarShelvesUiState()
    )

    fun selectShelf(shelf: BarShelf) {
        if (shelf.isActive) return
        viewModelScope.launch {
            repository.setActiveShelf(shelf.id)
            statusMessage.value = "Switched to \"${shelf.name}\""
        }
    }

    fun createShelf(
        name: String,
        copyFromShelfId: Long? = null,
        onResult: (ShelfOperationResult) -> Unit = {}
    ) {
        val trimmed = name.trim()
        viewModelScope.launch {
            val result = repository.createShelf(
                name = trimmed,
                copyFromShelfId = copyFromShelfId,
                activate = true
            )
            if (result is ShelfOperationResult.Success) {
                statusMessage.value = if (copyFromShelfId != null) {
                    "Created \"$trimmed\" with copied ingredients"
                } else {
                    "Switched to new shelf \"$trimmed\""
                }
            }
            onResult(result)
        }
    }

    fun renameShelf(
        shelf: BarShelf,
        newName: String,
        onResult: (ShelfOperationResult) -> Unit = {}
    ) {
        val trimmed = newName.trim()
        viewModelScope.launch {
            val result = repository.renameShelf(shelf.id, trimmed)
            if (result is ShelfOperationResult.Success) {
                statusMessage.value = "Renamed \"${shelf.name}\" to \"$trimmed\""
            }
            onResult(result)
        }
    }

    fun deleteShelf(
        shelf: BarShelf,
        onResult: (ShelfOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.deleteShelf(shelf.id)
            when (result) {
                is ShelfOperationResult.Success -> {
                    statusMessage.value = "Deleted shelf \"${shelf.name}\""
                }
                ShelfOperationResult.CannotDeleteLastShelf -> {
                    statusMessage.value = "You need at least one bar shelf"
                }
                else -> Unit
            }
            onResult(result)
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }
}
