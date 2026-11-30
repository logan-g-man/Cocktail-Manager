package com.example.cocktailmanager.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditableIngredientRow(
    val rowId: Int,
    val name: String = "",
    val amount: String = "",
    val category: IngredientCategory = IngredientCategory.SPIRITS,
    val isOptional: Boolean = false
)

data class EditableStepRow(
    val rowId: Int,
    val text: String = ""
)

data class RecipeEditorUiState(
    val isEditMode: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val name: String = "",
    val description: String = "",
    val baseSpirit: String = "",
    val garnish: String = "",
    val category: CocktailCategory = CocktailCategory.CLASSIC,
    val glassware: GlasswareType = GlasswareType.ROCKS,
    val iconColor: DrinkColor? = null,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = true,
    val ingredients: List<EditableIngredientRow> = listOf(EditableIngredientRow(rowId = 1)),
    val steps: List<EditableStepRow> = listOf(EditableStepRow(rowId = 1)),
    val knownIngredients: List<Ingredient> = emptyList(),
    val nameError: String? = null,
    val ingredientsError: String? = null,
    val instructionsError: String? = null
)

class RecipeEditorViewModel(
    private val cocktailId: Long?,
    private val repository: CocktailRepository
) : ViewModel() {

    private var nextRowId = 100

    private val formState = MutableStateFlow(
        RecipeEditorUiState(
            isEditMode = cocktailId != null,
            isLoading = cocktailId != null
        )
    )

    val uiState: StateFlow<RecipeEditorUiState> = combine(
        formState,
        repository.observeAllIngredients()
    ) { form, known ->
        form.copy(knownIngredients = known)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = formState.value
    )

    init {
        if (cocktailId != null) {
            viewModelScope.launch {
                val existing = repository.getCocktail(cocktailId)
                if (existing != null) {
                    val ingredientRows = existing.ingredients.map { item ->
                        EditableIngredientRow(
                            rowId = nextRowId++,
                            name = item.ingredient.name,
                            amount = item.amount,
                            category = item.ingredient.category,
                            isOptional = item.isOptional
                        )
                    }.ifEmpty { listOf(EditableIngredientRow(rowId = nextRowId++)) }

                    val stepRows = existing.instructions.map { step ->
                        EditableStepRow(rowId = nextRowId++, text = step)
                    }.ifEmpty { listOf(EditableStepRow(rowId = nextRowId++)) }

                    formState.update {
                        it.copy(
                            isEditMode = true,
                            isLoading = false,
                            name = existing.name,
                            description = existing.description,
                            baseSpirit = existing.baseSpirit,
                            garnish = existing.garnish,
                            category = existing.category,
                            glassware = existing.glassware,
                            iconColor = existing.iconColor,
                            isFavorite = existing.isFavorite,
                            isCustom = existing.isCustom,
                            ingredients = ingredientRows,
                            steps = stepRows
                        )
                    }
                } else {
                    formState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onNameChange(value: String) {
        formState.update { it.copy(name = value, nameError = null) }
    }

    fun onDescriptionChange(value: String) {
        formState.update { it.copy(description = value) }
    }

    fun onBaseSpiritChange(value: String) {
        formState.update { it.copy(baseSpirit = value) }
    }

    fun onCategoryChange(category: CocktailCategory) {
        formState.update { it.copy(category = category) }
    }

    fun onGlasswareChange(glassware: GlasswareType) {
        formState.update { it.copy(glassware = glassware) }
    }

    fun onIconColorChange(iconColor: DrinkColor?) {
        formState.update { it.copy(iconColor = iconColor) }
    }

    fun addIngredientRow() {
        formState.update {
            it.copy(
                ingredients = it.ingredients + EditableIngredientRow(rowId = nextRowId++),
                ingredientsError = null
            )
        }
    }

    fun removeIngredientRow(rowId: Int) {
        formState.update { state ->
            val updated = state.ingredients.filterNot { it.rowId == rowId }
            state.copy(
                ingredients = updated.ifEmpty { listOf(EditableIngredientRow(rowId = nextRowId++)) }
            )
        }
    }

    fun updateIngredientName(rowId: Int, name: String) {
        val knownMatch = uiState.value.knownIngredients.find {
            it.name.equals(name.trim(), ignoreCase = true)
        }
        formState.update { state ->
            state.copy(
                ingredientsError = null,
                ingredients = state.ingredients.map { row ->
                    if (row.rowId == rowId) {
                        row.copy(
                            name = name,
                            category = knownMatch?.category ?: row.category
                        )
                    } else {
                        row
                    }
                }
            )
        }
    }

    fun selectSuggestedIngredient(rowId: Int, ingredient: Ingredient) {
        formState.update { state ->
            state.copy(
                ingredientsError = null,
                ingredients = state.ingredients.map { row ->
                    if (row.rowId == rowId) {
                        row.copy(name = ingredient.name, category = ingredient.category)
                    } else {
                        row
                    }
                }
            )
        }
    }

    fun updateIngredientAmount(rowId: Int, amount: String) {
        formState.update { state ->
            state.copy(
                ingredients = state.ingredients.map { row ->
                    if (row.rowId == rowId) row.copy(amount = amount) else row
                }
            )
        }
    }

    fun updateIngredientCategory(rowId: Int, category: IngredientCategory) {
        formState.update { state ->
            state.copy(
                ingredients = state.ingredients.map { row ->
                    if (row.rowId == rowId) row.copy(category = category) else row
                }
            )
        }
    }

    fun updateIngredientOptional(rowId: Int, isOptional: Boolean) {
        formState.update { state ->
            state.copy(
                ingredients = state.ingredients.map { row ->
                    if (row.rowId == rowId) row.copy(isOptional = isOptional) else row
                }
            )
        }
    }

    fun addStepRow() {
        formState.update {
            it.copy(
                steps = it.steps + EditableStepRow(rowId = nextRowId++),
                instructionsError = null
            )
        }
    }

    fun removeStepRow(rowId: Int) {
        formState.update { state ->
            val updated = state.steps.filterNot { it.rowId == rowId }
            state.copy(steps = updated.ifEmpty { listOf(EditableStepRow(rowId = nextRowId++)) })
        }
    }

    fun updateStepText(rowId: Int, text: String) {
        formState.update { state ->
            state.copy(
                instructionsError = null,
                steps = state.steps.map { row ->
                    if (row.rowId == rowId) row.copy(text = text) else row
                }
            )
        }
    }

    fun moveStep(index: Int, delta: Int) {
        formState.update { state ->
            val target = index + delta
            if (index !in state.steps.indices || target !in state.steps.indices) return@update state
            val mutable = state.steps.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            state.copy(steps = mutable)
        }
    }

    fun save(onSaved: (Long) -> Unit) {
        val current = formState.value
        val trimmedName = current.name.trim()
        val validIngredients = current.ingredients
            .map { it.copy(name = it.name.trim(), amount = it.amount.trim()) }
            .filter { it.name.isNotEmpty() }
        val validSteps = current.steps
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }

        val nameErr = if (trimmedName.isEmpty()) "Please enter a cocktail name" else null
        val ingErr = if (validIngredients.isEmpty()) "Add at least one ingredient" else null
        val stepErr = if (validSteps.isEmpty()) "Add at least one preparation step" else null

        if (nameErr != null || ingErr != null || stepErr != null) {
            formState.update {
                it.copy(
                    nameError = nameErr,
                    ingredientsError = ingErr,
                    instructionsError = stepErr
                )
            }
            return
        }

        val inferredSpirit = current.baseSpirit.trim().ifEmpty {
            validIngredients.firstOrNull { it.category == IngredientCategory.SPIRITS }?.name
                ?: "Mixed"
        }

        val draft = CocktailDraft(
            id = cocktailId,
            name = trimmedName,
            description = current.description.trim(),
            category = current.category,
            baseSpirit = inferredSpirit,
            glassware = current.glassware,
            iconColor = current.iconColor,
            garnish = current.garnish.trim(),
            instructions = validSteps,
            ingredients = validIngredients.map { row ->
                CocktailIngredientDraft(
                    ingredientName = row.name,
                    ingredientCategory = row.category,
                    amount = row.amount,
                    isOptional = row.isOptional
                )
            },
            isFavorite = current.isFavorite,
            isCustom = if (cocktailId == null) true else current.isCustom
        )

        formState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val savedId = repository.saveCocktail(draft)
            formState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }
}
