package com.example.cocktailmanager.ui.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.StarterImportResult
import com.example.cocktailmanager.data.transfer.CocktailBackupCodec
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.data.transfer.ImportResult
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransferFeedback(
    val message: String,
    val openCocktailId: Long? = null
)

data class BackupTransferUiState(
    val isBusy: Boolean = false,
    val pendingImport: ImportPreview? = null,
    val selectedMode: ImportMode = ImportMode.MERGE_UPDATE,
    val feedback: TransferFeedback? = null,
    val isStarterLibraryImported: Boolean = true
)

class BackupTransferViewModel(
    private val repository: CocktailRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupTransferUiState())
    val uiState: StateFlow<BackupTransferUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeStarterLibraryImported().collect { imported ->
                _uiState.update { it.copy(isStarterLibraryImported = imported) }
            }
        }
    }

    fun prepareBackupJson(onReady: (fileName: String, json: String) -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val payload = repository.exportFullBackup()
                val json = CocktailBackupCodec.encodePayload(payload)
                val fileName = ShareFileHelper.defaultBackupFileName(payload.exportedAt)
                _uiState.update { it.copy(isBusy = false) }
                onReady(fileName, json)
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = "Failed to create backup."
                        )
                    )
                }
            }
        }
    }

    fun inspectIncomingJson(jsonResult: Result<String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val json = jsonResult.getOrElse { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = error.message ?: "Could not read the selected file."
                        )
                    )
                }
                return@launch
            }

            val payload = CocktailBackupCodec.decode(json).getOrElse { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = error.message ?: "Invalid Cocktail Manager file."
                        )
                    )
                }
                return@launch
            }

            try {
                val preview = repository.previewImport(payload)
                val defaultMode = if (payload.isSingleRecipeShare && preview.matchingRecipeCount > 0) {
                    ImportMode.IMPORT_AS_COPY
                } else {
                    ImportMode.MERGE_UPDATE
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingImport = preview,
                        selectedMode = defaultMode
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = "Unable to inspect backup file."
                        )
                    )
                }
            }
        }
    }

    fun selectImportMode(mode: ImportMode) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun dismissImportPreview() {
        _uiState.update { it.copy(pendingImport = null) }
    }

    fun confirmImport() {
        val current = _uiState.value
        val preview = current.pendingImport ?: return
        if (current.isBusy) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val result = repository.importBackup(preview.payload, current.selectedMode)
                val message = formatImportMessage(preview, result)
                val openId = if (preview.payload.isSingleRecipeShare) {
                    result.singleImportedCocktailId
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingImport = null,
                        feedback = TransferFeedback(
                            message = message,
                            openCocktailId = openId
                        )
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingImport = null,
                        feedback = TransferFeedback(
                            message = "Import failed."
                        )
                    )
                }
            }
        }
    }

    fun importStarterLibrary() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val result = repository.importStarterLibrary()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = formatStarterImportMessage(result)
                        )
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedback = TransferFeedback(
                            message = "Failed to import starter library."
                        )
                    )
                }
            }
        }
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedback = TransferFeedback(message)) }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    private fun formatStarterImportMessage(result: StarterImportResult): String {
        if (result.addedRecipes == 0 && result.addedIngredients == 0) {
            return "Starter library is already in your bar"
        }

        val parts = buildList {
            if (result.addedRecipes > 0) {
                val label = if (result.addedRecipes == 1) "starter recipe" else "starter recipes"
                add("${result.addedRecipes} $label")
            }
            if (result.addedIngredients > 0) {
                val label = if (result.addedIngredients == 1) "ingredient" else "ingredients"
                add("${result.addedIngredients} $label")
            }
        }
        return "Imported ${parts.joinToString(" • ")}"
    }

    private fun formatImportMessage(preview: ImportPreview, result: ImportResult): String {
        if (preview.payload.isSingleRecipeShare) {
            val recipeName = preview.payload.recipes.firstOrNull()?.name ?: "recipe"
            return if (result.updatedRecipes > 0) {
                "Updated $recipeName"
            } else {
                "Imported $recipeName"
            }
        }

        val parts = buildList {
            if (result.addedRecipes > 0 && result.updatedRecipes > 0) {
                add("${result.addedRecipes} added, ${result.updatedRecipes} updated")
            } else if (result.addedRecipes > 0) {
                val label = if (result.addedRecipes == 1) "recipe" else "recipes"
                add("${result.addedRecipes} $label restored")
            } else if (result.updatedRecipes > 0) {
                val label = if (result.updatedRecipes == 1) "recipe" else "recipes"
                add("${result.updatedRecipes} $label updated")
            }

            if (result.shelvesRestored > 1) {
                add("${result.shelvesRestored} shelves")
            }

            if (result.totalInventoryRestored > 0) {
                add("${result.totalInventoryRestored} bar items (${result.onHandRestored} on hand)")
            }
        }
        return if (parts.isEmpty()) {
            "Import complete"
        } else {
            "Imported ${parts.joinToString(" • ")}"
        }
    }
}
