package com.example.cocktailmanager.ui.editor

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.data.repository.StyleOperationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.domain.model.StyleOption
import com.example.cocktailmanager.domain.model.buildAvailableStyles
import com.example.cocktailmanager.domain.model.findBuiltInCategoryByStyleName
import com.example.cocktailmanager.domain.model.resolvePrimaryBuiltInCategory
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
    val baseSpiritCategory: IngredientCategory = IngredientCategory.SPIRITS,
    val garnish: String = "",
    val category: CocktailCategory = CocktailCategory.CLASSIC,
    val selectedStyles: List<String> = emptyList(),
    val availableStyles: List<StyleOption> = buildAvailableStyles(emptyList()),
    val customStyles: List<CustomStyle> = emptyList(),
    val styleUsageCounts: Map<String, Int> = emptyMap(),
    val glassware: GlasswareType = GlasswareType.ROCKS,
    val iconColor: DrinkColor? = null,
    val imageUri: String? = null,
    val imageAttribution: String? = null,
    val isProcessingPhoto: Boolean = false,
    val photoError: String? = null,
    val isFavorite: Boolean = false,
    val isCustom: Boolean = true,
    val ingredients: List<EditableIngredientRow> = listOf(EditableIngredientRow(rowId = 1)),
    val steps: List<EditableStepRow> = listOf(EditableStepRow(rowId = 1)),
    val knownIngredients: List<Ingredient> = emptyList(),
    val nameError: String? = null,
    val baseSpiritError: String? = null,
    val ingredientsError: String? = null,
    val unmatchedIngredientRowIds: Set<Int> = emptySet()
) {
    val knownBaseOptions: List<Ingredient>
        get() = knownIngredients
            .filter { it.category.isBaseSpiritOrLiqueur() }
            .sortedBy { it.name.lowercase() }

    val knownSpirits: List<Ingredient>
        get() = knownBaseOptions

    val primaryStyleName: String?
        get() = selectedStyles.firstOrNull()?.takeIf { it.isNotBlank() }

    val primaryStyleOption: StyleOption?
        get() {
            val primary = primaryStyleName ?: return null
            return availableStyles.find { it.name.equals(primary, ignoreCase = true) }
                ?: StyleOption(
                    name = primary,
                    builtInCategory = findBuiltInCategoryByStyleName(primary),
                    customColor = null
                )
        }

    val resolvedAutoIconColor: DrinkColor?
        get() = iconColor ?: primaryStyleOption?.customColor
}

class RecipeEditorViewModel(
    private val cocktailId: Long?,
    private val repository: CocktailRepository
) : ViewModel() {

    private var nextRowId = 100
    private var initialBaseSpirit: String? = null
    private var didSave = false
    private val sessionCreatedPhotoFiles = mutableListOf<Pair<Context, String>>()

    private val formState = MutableStateFlow(
        RecipeEditorUiState(
            isEditMode = cocktailId != null,
            isLoading = cocktailId != null
        )
    )

    val uiState: StateFlow<RecipeEditorUiState> = combine(
        formState,
        repository.observeAllIngredients(),
        repository.observeCustomStyles(),
        repository.observeAllCocktails()
    ) { form, known, customStyles, cocktails ->
        val knownByNormalized = known.associateBy { normalizeIngredientName(it.name) }
        val prunedUnmatchedRows = form.unmatchedIngredientRowIds.filter { rowId ->
            val row = form.ingredients.find { it.rowId == rowId }
            row != null &&
                row.name.trim().isNotEmpty() &&
                normalizeIngredientName(row.name) !in knownByNormalized
        }.toSet()

        val trimmedBaseSpirit = form.baseSpirit.trim()
        val matchesInitialBaseSpirit = cocktailId != null &&
            initialBaseSpirit != null &&
            trimmedBaseSpirit.equals(initialBaseSpirit, ignoreCase = true)
        val baseSpiritMatched = trimmedBaseSpirit.isEmpty() ||
            matchesInitialBaseSpirit ||
            knownByNormalized[normalizeIngredientName(trimmedBaseSpirit)]
                ?.category
                ?.isBaseSpiritOrLiqueur() == true

        val builtStyles = buildAvailableStyles(customStyles)
        val extraSelectedStyles = form.selectedStyles
            .filter { selected ->
                builtStyles.none { it.name.equals(selected, ignoreCase = true) }
            }
            .map { orphanName ->
                StyleOption(name = orphanName, builtInCategory = null, customColor = null)
            }

        val usageCounts = mutableMapOf<String, Int>()
        cocktails.forEach { cocktail ->
            cocktail.styles
                .map { normalizeIngredientName(it) }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { key ->
                    usageCounts[key] = (usageCounts[key] ?: 0) + 1
                }
        }

        form.copy(
            knownIngredients = known,
            availableStyles = builtStyles + extraSelectedStyles,
            customStyles = customStyles,
            styleUsageCounts = usageCounts,
            baseSpiritError = if (baseSpiritMatched) null else form.baseSpiritError,
            unmatchedIngredientRowIds = prunedUnmatchedRows,
            ingredientsError = if (
                form.ingredientsError != null &&
                prunedUnmatchedRows.isEmpty() &&
                form.ingredients.any { it.name.trim().isNotEmpty() }
            ) {
                null
            } else {
                form.ingredientsError
            }
        )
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

                    initialBaseSpirit = existing.baseSpirit.trim()
                    val activeImageUri = existing.imageUri
                        ?.takeUnless { CocktailPhotoStorage.isBundledAssetUri(it) }
                    val activeAttribution = if (activeImageUri != null) existing.imageAttribution else null

                    val loadedStyles = existing.styles
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }

                    formState.update {
                        it.copy(
                            isEditMode = true,
                            isLoading = false,
                            name = existing.name,
                            description = existing.description,
                            baseSpirit = existing.baseSpirit,
                            garnish = existing.garnish,
                            category = existing.category,
                            selectedStyles = loadedStyles,
                            glassware = existing.glassware,
                            iconColor = existing.iconColor,
                            imageUri = activeImageUri,
                            imageAttribution = activeAttribution,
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
        formState.update { it.copy(baseSpirit = value, baseSpiritError = null) }
    }

    fun onBaseSpiritCategoryChange(category: IngredientCategory) {
        if (!category.isBaseSpiritOrLiqueur()) return
        formState.update { it.copy(baseSpiritCategory = category) }
    }

    fun onSelectBaseSpirit(spirit: Ingredient) {
        formState.update {
            it.copy(
                baseSpirit = spirit.name,
                baseSpiritCategory = if (spirit.category.isBaseSpiritOrLiqueur()) {
                    spirit.category
                } else {
                    it.baseSpiritCategory
                },
                baseSpiritError = null
            )
        }
    }

    fun createBaseSpirit() {
        val trimmed = formState.value.baseSpirit.trim()
        if (trimmed.isEmpty()) return
        val normalized = normalizeIngredientName(trimmed)
        val existing = uiState.value.knownIngredients.find {
            normalizeIngredientName(it.name) == normalized
        }
        if (existing != null) {
            if (existing.category.isBaseSpiritOrLiqueur()) {
                formState.update {
                    it.copy(
                        baseSpirit = existing.name,
                        baseSpiritCategory = existing.category,
                        baseSpiritError = null
                    )
                }
            } else {
                formState.update {
                    it.copy(
                        baseSpiritError = "\"${existing.name}\" already exists under ${existing.category.displayName}"
                    )
                }
            }
            return
        }

        val targetCategory = formState.value.baseSpiritCategory
            .takeIf { it.isBaseSpiritOrLiqueur() }
            ?: IngredientCategory.SPIRITS

        viewModelScope.launch {
            repository.addIngredient(
                name = trimmed,
                category = targetCategory,
                isOnHand = false
            )
            formState.update { it.copy(baseSpirit = trimmed, baseSpiritError = null) }
        }
    }

    fun onCategoryChange(category: CocktailCategory) {
        formState.update {
            it.copy(
                category = category,
                selectedStyles = listOf(category.displayName)
            )
        }
    }

    fun onToggleStyle(styleName: String) {
        val cleaned = styleName.trim()
        if (cleaned.isEmpty()) return
        formState.update { state ->
            val existing = state.selectedStyles.find { it.equals(cleaned, ignoreCase = true) }
            val updated = if (existing != null) {
                state.selectedStyles.filterNot { it.equals(cleaned, ignoreCase = true) }
            } else {
                state.selectedStyles + cleaned
            }
            state.copy(
                selectedStyles = updated,
                category = resolvePrimaryBuiltInCategory(updated, fallback = CocktailCategory.CLASSIC)
            )
        }
    }

    fun createCustomStyle(
        name: String,
        defaultColor: DrinkColor,
        onResult: (StyleOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.createCustomStyle(name = name, defaultColor = defaultColor)
            if (result is StyleOperationResult.Success) {
                formState.update { state ->
                    val alreadySelected = state.selectedStyles.any {
                        it.equals(result.style.name, ignoreCase = true)
                    }
                    val updated = if (alreadySelected) {
                        state.selectedStyles
                    } else {
                        state.selectedStyles + result.style.name
                    }
                    state.copy(
                        selectedStyles = updated,
                        category = resolvePrimaryBuiltInCategory(updated, fallback = CocktailCategory.CLASSIC)
                    )
                }
            }
            onResult(result)
        }
    }

    fun updateCustomStyle(
        style: CustomStyle,
        newName: String,
        newDefaultColor: DrinkColor,
        onResult: (StyleOperationResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.updateCustomStyle(
                styleId = style.id,
                newName = newName,
                newDefaultColor = newDefaultColor
            )
            if (result is StyleOperationResult.Success) {
                formState.update { state ->
                    val updated = state.selectedStyles
                        .map { selected ->
                            if (selected.equals(style.name, ignoreCase = true)) {
                                result.style.name
                            } else {
                                selected
                            }
                        }
                        .distinctBy { normalizeIngredientName(it) }
                    state.copy(
                        selectedStyles = updated,
                        category = resolvePrimaryBuiltInCategory(updated, fallback = CocktailCategory.CLASSIC)
                    )
                }
            }
            onResult(result)
        }
    }

    fun deleteCustomStyle(style: CustomStyle) {
        viewModelScope.launch {
            repository.deleteCustomStyle(style.id)
            formState.update { state ->
                val updated = state.selectedStyles.filterNot {
                    it.equals(style.name, ignoreCase = true)
                }
                state.copy(
                    selectedStyles = updated,
                    category = resolvePrimaryBuiltInCategory(updated, fallback = CocktailCategory.CLASSIC)
                )
            }
        }
    }

    fun onGlasswareChange(glassware: GlasswareType) {
        formState.update { it.copy(glassware = glassware) }
    }

    fun onIconColorChange(iconColor: DrinkColor?) {
        formState.update { it.copy(iconColor = iconColor) }
    }

    fun onPhotoPicked(context: Context, sourceUri: Uri) {
        val appContext = context.applicationContext
        formState.update { it.copy(isProcessingPhoto = true, photoError = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                CocktailPhotoStorage.saveUserPhotoFromUri(appContext, sourceUri)
            }
            result.onSuccess { savedUri ->
                sessionCreatedPhotoFiles.add(appContext to savedUri)
                formState.update {
                    it.copy(
                        imageUri = savedUri,
                        imageAttribution = null,
                        isProcessingPhoto = false,
                        photoError = null
                    )
                }
            }.onFailure { error ->
                formState.update {
                    it.copy(
                        isProcessingPhoto = false,
                        photoError = error.message ?: "Could not load selected photo."
                    )
                }
            }
        }
    }

    fun onRemovePhoto() {
        formState.update {
            it.copy(
                imageUri = null,
                imageAttribution = null,
                photoError = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (!didSave) {
            sessionCreatedPhotoFiles.forEach { (ctx, uri) ->
                CocktailPhotoStorage.deleteUserPhotoIfOwned(ctx, uri)
            }
        }
        sessionCreatedPhotoFiles.clear()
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
            val remainingUnmatched = state.unmatchedIngredientRowIds - rowId
            state.copy(
                ingredients = updated.ifEmpty { listOf(EditableIngredientRow(rowId = nextRowId++)) },
                unmatchedIngredientRowIds = remainingUnmatched,
                ingredientsError = if (remainingUnmatched.isEmpty()) null else state.ingredientsError
            )
        }
    }

    fun updateIngredientName(rowId: Int, name: String) {
        val normalized = normalizeIngredientName(name)
        val knownMatch = if (normalized.isNotEmpty()) {
            uiState.value.knownIngredients.find {
                normalizeIngredientName(it.name) == normalized
            }
        } else {
            null
        }
        formState.update { state ->
            state.copy(
                ingredientsError = null,
                unmatchedIngredientRowIds = state.unmatchedIngredientRowIds - rowId,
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
                unmatchedIngredientRowIds = state.unmatchedIngredientRowIds - rowId,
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

    fun createIngredient(rowId: Int) {
        val row = formState.value.ingredients.find { it.rowId == rowId } ?: return
        val trimmed = row.name.trim()
        if (trimmed.isEmpty()) return
        val normalized = normalizeIngredientName(trimmed)
        val existing = uiState.value.knownIngredients.find {
            normalizeIngredientName(it.name) == normalized
        }
        if (existing != null) {
            selectSuggestedIngredient(rowId, existing)
            return
        }

        val category = row.category
        viewModelScope.launch {
            repository.addIngredient(
                name = trimmed,
                category = category,
                isOnHand = false
            )
            formState.update { state ->
                val remainingUnmatched = state.unmatchedIngredientRowIds - rowId
                state.copy(
                    unmatchedIngredientRowIds = remainingUnmatched,
                    ingredientsError = if (remainingUnmatched.isEmpty()) null else state.ingredientsError,
                    ingredients = state.ingredients.map { item ->
                        if (item.rowId == rowId) {
                            item.copy(name = trimmed, category = category)
                        } else {
                            item
                        }
                    }
                )
            }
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
                steps = it.steps + EditableStepRow(rowId = nextRowId++)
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
        val knownIngredients = uiState.value.knownIngredients
        val knownByNormalized = knownIngredients.associateBy { normalizeIngredientName(it.name) }

        val trimmedName = current.name.trim()
        val nonEmptyIngredients = current.ingredients
            .map { it.copy(name = it.name.trim(), amount = it.amount.trim()) }
            .filter { it.name.isNotEmpty() }
        val validSteps = current.steps
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }

        val nameErr = if (trimmedName.isEmpty()) "Please enter a cocktail name" else null

        val trimmedBaseSpirit = current.baseSpirit.trim()
        val matchesInitialBaseSpirit = cocktailId != null &&
            initialBaseSpirit != null &&
            trimmedBaseSpirit.equals(initialBaseSpirit, ignoreCase = true)
        val matchedBaseSpirit = if (trimmedBaseSpirit.isNotEmpty()) {
            knownByNormalized[normalizeIngredientName(trimmedBaseSpirit)]
        } else {
            null
        }
        val baseSpiritErr = when {
            trimmedBaseSpirit.isEmpty() -> null
            matchesInitialBaseSpirit -> null
            matchedBaseSpirit == null ->
                "Select an existing spirit/liqueur or create \"$trimmedBaseSpirit\" first"
            !matchedBaseSpirit.category.isBaseSpiritOrLiqueur() ->
                "\"${matchedBaseSpirit.name}\" is in ${matchedBaseSpirit.category.displayName}, not Spirits or Liqueurs & Aperitifs"
            else -> null
        }

        val unmatchedRowIds = nonEmptyIngredients
            .filter { normalizeIngredientName(it.name) !in knownByNormalized }
            .map { it.rowId }
            .toSet()

        val ingErr = when {
            nonEmptyIngredients.isEmpty() -> "Add at least one ingredient"
            unmatchedRowIds.isNotEmpty() ->
                "Select existing ingredients or create new ones before saving"
            else -> null
        }

        if (nameErr != null || baseSpiritErr != null || ingErr != null) {
            formState.update {
                it.copy(
                    nameError = nameErr,
                    baseSpiritError = baseSpiritErr,
                    ingredientsError = ingErr,
                    unmatchedIngredientRowIds = unmatchedRowIds
                )
            }
            return
        }

        val resolvedIngredients = nonEmptyIngredients.map { row ->
            val existing = knownByNormalized.getValue(normalizeIngredientName(row.name))
            CocktailIngredientDraft(
                ingredientName = existing.name,
                ingredientCategory = existing.category,
                amount = row.amount,
                isOptional = row.isOptional
            )
        }

        val resolvedBaseSpirit = when {
            trimmedBaseSpirit.isEmpty() -> ""
            matchedBaseSpirit != null -> matchedBaseSpirit.name
            matchesInitialBaseSpirit -> trimmedBaseSpirit
            else -> ""
        }

        val resolvedStyles = current.selectedStyles
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalizeIngredientName(it) }

        val finalImageUri = current.imageUri?.trim()?.takeIf { it.isNotEmpty() }
        val draft = CocktailDraft(
            id = cocktailId,
            name = trimmedName,
            description = current.description.trim(),
            category = resolvePrimaryBuiltInCategory(resolvedStyles, fallback = CocktailCategory.CLASSIC),
            styles = resolvedStyles,
            baseSpirit = resolvedBaseSpirit,
            glassware = current.glassware,
            iconColor = current.iconColor,
            imageUri = finalImageUri,
            imageAttribution = if (finalImageUri != null) current.imageAttribution else null,
            garnish = current.garnish.trim(),
            instructions = validSteps,
            ingredients = resolvedIngredients,
            isFavorite = current.isFavorite,
            isCustom = if (cocktailId == null) true else current.isCustom
        )

        formState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val savedId = repository.saveCocktail(draft)
            didSave = true
            sessionCreatedPhotoFiles.forEach { (ctx, uri) ->
                if (uri != finalImageUri) {
                    CocktailPhotoStorage.deleteUserPhotoIfOwned(ctx, uri)
                }
            }
            sessionCreatedPhotoFiles.clear()
            formState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }
}
