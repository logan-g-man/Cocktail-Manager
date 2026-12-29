package com.example.cocktailmanager.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.components.CocktailHeroPhoto
import com.example.cocktailmanager.ui.components.GlasswareBadge
import com.example.cocktailmanager.ui.components.OutsideTapFocusController
import com.example.cocktailmanager.ui.components.bringIntoViewOnFocus
import com.example.cocktailmanager.ui.components.categoryAccentColor
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.drinkColorSwatch
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController
import com.example.cocktailmanager.ui.components.styleOptionAccentColor
import com.example.cocktailmanager.ui.styles.GlasswareColorSwatch
import com.example.cocktailmanager.ui.styles.ManageStylesBottomSheet
import com.example.cocktailmanager.ui.styles.StyleEditorDialog

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeEditorScreen(
    viewModel: RecipeEditorViewModel,
    onNavigateBack: () -> Unit,
    onSaved: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusController = rememberOutsideTapFocusController()
    val density = LocalDensity.current
    var showCreateStyleDialog by remember { mutableStateOf(false) }
    var showManageStylesSheet by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            viewModel.onPhotoPicked(context, pickedUri)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnOutsideTap(focusController, focusManager),
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            TopAppBar(
                title = {
                    Text(if (uiState.isEditMode) "Edit Recipe" else "New Recipe")
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Discard and close"
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { viewModel.save(onSaved) },
                        enabled = !uiState.isSaving && !uiState.isLoading,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(if (uiState.isSaving) "Saving..." else "Save")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val imeBottomDp = with(density) { WindowInsets.ime.getBottom(this).toDp() }
        val listBottomPadding =
            (innerPadding.calculateBottomPadding() - imeBottomDp).coerceAtLeast(0.dp) + 32.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = listBottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "photo_section") {
                EditorSectionCard(title = "Cocktail Photo") {
                    val currentPhotoUri = uiState.imageUri?.trim()?.takeIf { it.isNotEmpty() }
                    if (currentPhotoUri != null) {
                        CocktailHeroPhoto(
                            imageUri = currentPhotoUri,
                            cocktailName = uiState.name.ifBlank { "Cocktail" },
                            attribution = uiState.imageAttribution,
                            height = 200.dp,
                            cornerRadius = 18.dp
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                GlasswareBadge(
                                    glassware = uiState.glassware,
                                    category = uiState.category,
                                    iconColor = uiState.resolvedAutoIconColor,
                                    size = 56.dp,
                                    cornerRadius = 14.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "No photo selected",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Using cocktail icon. Add a photo from your device anytime.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.photoError != null) {
                        Text(
                            text = uiState.photoError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !uiState.isProcessingPhoto && !uiState.isSaving
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                when {
                                    uiState.isProcessingPhoto -> "Loading photo..."
                                    currentPhotoUri != null -> "Change Photo"
                                    else -> "Add Photo"
                                }
                            )
                        }

                        if (currentPhotoUri != null) {
                            OutlinedButton(
                                onClick = viewModel::onRemovePhoto,
                                enabled = !uiState.isProcessingPhoto && !uiState.isSaving
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Remove Photo")
                            }
                        }
                    }

                    if (CocktailPhotoStorage.isUserPhotoUri(currentPhotoUri)) {
                        Text(
                            text = "Custom photos are stored on your device and embedded when you back up or share this recipe as a .json file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "basics_section") {
                EditorSectionCard(title = "Details") {
                    OutlinedTextField(
                        value = uiState.name,
                        onValueChange = viewModel::onNameChange,
                        label = { Text("Cocktail name *") },
                        placeholder = { Text("e.g., Spicy Mango Margarita") },
                        isError = uiState.nameError != null,
                        supportingText = uiState.nameError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                            .outsideTapFocusTarget(focusController),
                        shape = RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = uiState.description,
                        onValueChange = viewModel::onDescriptionChange,
                        label = { Text("Description") },
                        placeholder = { Text("Flavor profile, origin, or tasting notes") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus(scrollKey = uiState.description.length)
                            .outsideTapFocusTarget(focusController),
                        shape = RoundedCornerShape(16.dp)
                    )

                    BaseSpiritEditorField(
                        value = uiState.baseSpirit,
                        selectedCreateCategory = uiState.baseSpiritCategory,
                        error = uiState.baseSpiritError,
                        knownBaseOptions = uiState.knownBaseOptions,
                        knownIngredients = uiState.knownIngredients,
                        focusController = focusController,
                        onValueChange = viewModel::onBaseSpiritChange,
                        onSelectBaseOption = viewModel::onSelectBaseSpirit,
                        onCreateCategoryChange = viewModel::onBaseSpiritCategoryChange,
                        onCreateBaseOption = viewModel::createBaseSpirit
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Styles (optional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { showManageStylesSheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Manage")
                            }
                        }
                        Text(
                            text = "Tap any style to select or deselect; the first selected style sets the default icon color",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.availableStyles.forEach { option ->
                            val isSelected = uiState.selectedStyles.any {
                                it.equals(option.name, ignoreCase = true)
                            }
                            val accentColor = styleOptionAccentColor(option)
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.onToggleStyle(option.name) },
                                label = { Text(option.name) },
                                leadingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                    }
                                }
                            )
                        }
                        AssistChip(
                            onClick = { showCreateStyleDialog = true },
                            label = { Text("New Style") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    Text(
                        text = "Glassware",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlasswareType.entries.forEach { glass ->
                            FilterChip(
                                selected = uiState.glassware == glass,
                                onClick = { viewModel.onGlasswareChange(glass) },
                                label = { Text(glass.displayName) }
                            )
                        }
                    }

                    Text(
                        text = "Glassware color",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val autoSwatchColor = uiState.primaryStyleOption
                            ?.let { styleOptionAccentColor(it) }
                            ?: categoryAccentColor(CocktailCategory.CLASSIC)
                        GlasswareColorSwatch(
                            color = autoSwatchColor,
                            label = "Auto (Style color)",
                            selected = uiState.iconColor == null,
                            isAuto = true,
                            onClick = { viewModel.onIconColorChange(null) }
                        )
                        DrinkColor.entries.forEach { drinkColor ->
                            GlasswareColorSwatch(
                                color = drinkColorSwatch(drinkColor),
                                label = drinkColor.displayName,
                                selected = uiState.iconColor == drinkColor,
                                isAuto = false,
                                onClick = { viewModel.onIconColorChange(drinkColor) }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            GlasswareBadge(
                                glassware = uiState.glassware,
                                category = uiState.category,
                                iconColor = uiState.resolvedAutoIconColor,
                                size = 60.dp,
                                cornerRadius = 16.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Icon preview",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(uiState.glassware.displayName)
                                        append(" • ")
                                        append(
                                            uiState.iconColor?.displayName
                                                ?: uiState.primaryStyleName?.let { "$it (Auto)" }
                                                ?: "Default (Auto)"
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item(key = "ingredients_section") {
                EditorSectionCard(title = "Ingredients") {
                    if (uiState.ingredientsError != null) {
                        Text(
                            text = uiState.ingredientsError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    uiState.ingredients.forEachIndexed { index, row ->
                        IngredientEditorRow(
                            row = row,
                            index = index,
                            canRemove = uiState.ingredients.size > 1,
                            isUnmatchedError = row.rowId in uiState.unmatchedIngredientRowIds,
                            knownIngredients = uiState.knownIngredients,
                            focusController = focusController,
                            onNameChange = { viewModel.updateIngredientName(row.rowId, it) },
                            onSelectSuggestion = { viewModel.selectSuggestedIngredient(row.rowId, it) },
                            onCreateIngredient = { viewModel.createIngredient(row.rowId) },
                            onAmountChange = { viewModel.updateIngredientAmount(row.rowId, it) },
                            onCategoryChange = { viewModel.updateIngredientCategory(row.rowId, it) },
                            onOptionalChange = { viewModel.updateIngredientOptional(row.rowId, it) },
                            onRemove = { viewModel.removeIngredientRow(row.rowId) }
                        )
                        if (index < uiState.ingredients.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = viewModel::addIngredientRow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Ingredient")
                    }
                }
            }

            item(key = "instructions_section") {
                EditorSectionCard(title = "Preparation Steps") {
                    Text(
                        text = "Optional — leave blank to save with ingredients only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    uiState.steps.forEachIndexed { index, stepRow ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Step ${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row {
                                    IconButton(
                                        onClick = { viewModel.moveStep(index, -1) },
                                        enabled = index > 0,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Move step up",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveStep(index, 1) },
                                        enabled = index < uiState.steps.lastIndex,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Move step down",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (uiState.steps.size > 1 || stepRow.text.isNotBlank()) {
                                        IconButton(
                                            onClick = { viewModel.removeStepRow(stepRow.rowId) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove step",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = stepRow.text,
                                onValueChange = { viewModel.updateStepText(stepRow.rowId, it) },
                                placeholder = { Text("Describe this preparation step...") },
                                minLines = 2,
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewOnFocus(
                                        extraBottomMargin = 36.dp,
                                        scrollKey = stepRow.text.length
                                    )
                                    .outsideTapFocusTarget(focusController),
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = viewModel::addStepRow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Step")
                    }
                }
            }
        }
    }

    if (showCreateStyleDialog) {
        StyleEditorDialog(
            initialStyle = null,
            previewGlassware = uiState.glassware,
            onDismiss = { showCreateStyleDialog = false },
            onSubmit = { name, defaultColor, onError ->
                viewModel.createCustomStyle(name, defaultColor) { result ->
                    when (result) {
                        is StyleOperationResult.Success -> showCreateStyleDialog = false
                        is StyleOperationResult.DuplicateName -> {
                            onError("\"${result.existingName}\" already exists.")
                        }
                        is StyleOperationResult.Invalid -> onError(result.message)
                    }
                }
            }
        )
    }

    if (showManageStylesSheet) {
        ManageStylesBottomSheet(
            customStyles = uiState.customStyles,
            usageCountsByNormalizedName = uiState.styleUsageCounts,
            previewGlassware = uiState.glassware,
            onCreateStyle = { name, defaultColor, onResult ->
                viewModel.createCustomStyle(name, defaultColor, onResult)
            },
            onUpdateStyle = { style, newName, newDefaultColor, onResult ->
                viewModel.updateCustomStyle(style, newName, newDefaultColor, onResult)
            },
            onDeleteStyle = { style ->
                viewModel.deleteCustomStyle(style)
            },
            onDismiss = { showManageStylesSheet = false }
        )
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

@Composable
private fun BaseSpiritEditorField(
    value: String,
    selectedCreateCategory: IngredientCategory,
    error: String?,
    knownBaseOptions: List<Ingredient>,
    knownIngredients: List<Ingredient>,
    focusController: OutsideTapFocusController,
    onValueChange: (String) -> Unit,
    onSelectBaseOption: (Ingredient) -> Unit,
    onCreateCategoryChange: (IngredientCategory) -> Unit,
    onCreateBaseOption: () -> Unit
) {
    var isFieldFocused by remember { mutableStateOf(false) }
    var dismissedQuery by remember { mutableStateOf<String?>(null) }

    val trimmedQuery = value.trim()
    val normalizedQuery = normalizeIngredientName(value)
    val exactBaseMatch = if (trimmedQuery.isNotEmpty()) {
        knownBaseOptions.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val nonBaseMatch = if (trimmedQuery.isNotEmpty() && exactBaseMatch == null) {
        knownIngredients.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val baseSuggestions = if (trimmedQuery.isNotEmpty()) {
        knownBaseOptions
            .asSequence()
            .filter { exactBaseMatch == null || it.id != exactBaseMatch.id }
            .mapNotNull { candidate ->
                val score = CocktailSearchEngine.evaluateIngredient(
                    ingredient = candidate,
                    rawQuery = trimmedQuery,
                    includeCategory = false
                ) ?: return@mapNotNull null
                candidate to score
            }
            .sortedWith(
                compareBy<Pair<Ingredient, Int>> { it.second }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first }
            .take(10)
            .toList()
    } else {
        emptyList()
    }
    val showSuggestions = baseSuggestions.isNotEmpty() &&
        (exactBaseMatch == null || (isFieldFocused && dismissedQuery != normalizedQuery))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                dismissedQuery = null
                onValueChange(it)
            },
            label = { Text("Base spirit / liqueur (optional)") },
            placeholder = { Text("e.g., Gin, Bourbon, Campari, Aperol") },
            isError = error != null,
            supportingText = when {
                error != null -> {
                    { Text(error) }
                }
                nonBaseMatch != null -> {
                    {
                        Text(
                            "\"${nonBaseMatch.name}\" is in ${nonBaseMatch.category.displayName}, not Spirits or Liqueurs & Aperitifs."
                        )
                    }
                }
                trimmedQuery.isEmpty() -> {
                    { Text("Leave blank for no base spirit or liqueur.") }
                }
                else -> null
            },
            trailingIcon = when {
                exactBaseMatch != null -> {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Matched base spirit or liqueur",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            IconButton(
                                onClick = {
                                    dismissedQuery = null
                                    onValueChange("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear base spirit or liqueur",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                value.isNotEmpty() -> {
                    {
                        IconButton(
                            onClick = {
                                dismissedQuery = null
                                onValueChange("")
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear base spirit or liqueur",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                else -> null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus(extraBottomMargin = 56.dp)
                .onFocusChanged { isFieldFocused = it.isFocused }
                .outsideTapFocusTarget(focusController),
            shape = RoundedCornerShape(16.dp)
        )

        if (showSuggestions) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(baseSuggestions, key = { "base_sug_${it.id}" }) { suggestion ->
                    SuggestionChip(
                        onClick = {
                            dismissedQuery = normalizeIngredientName(suggestion.name)
                            onSelectBaseOption(suggestion)
                        },
                        label = { Text(suggestion.name) }
                    )
                }
            }
        } else if (trimmedQuery.isEmpty() || exactBaseMatch != null) {
            if (knownBaseOptions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(knownBaseOptions, key = { it.id }) { option ->
                        val isSelected = exactBaseMatch?.id == option.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    dismissedQuery = null
                                    onValueChange("")
                                } else {
                                    dismissedQuery = normalizeIngredientName(option.name)
                                    onSelectBaseOption(option)
                                }
                            },
                            label = { Text(option.name) }
                        )
                    }
                }
            }
        }

        if (trimmedQuery.isNotEmpty() && exactBaseMatch == null && nonBaseMatch == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New base spirit / liqueur",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Add \"$trimmedQuery\" to My Bar (${selectedCreateCategory.displayName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                dismissedQuery = normalizedQuery
                                onCreateBaseOption()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            IngredientCategory.SPIRITS,
                            IngredientCategory.LIQUEURS
                        ).forEach { category ->
                            FilterChip(
                                selected = selectedCreateCategory == category,
                                onClick = { onCreateCategoryChange(category) },
                                label = { Text(category.displayName) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IngredientEditorRow(
    row: EditableIngredientRow,
    index: Int,
    canRemove: Boolean,
    isUnmatchedError: Boolean,
    knownIngredients: List<Ingredient>,
    focusController: OutsideTapFocusController,
    onNameChange: (String) -> Unit,
    onSelectSuggestion: (Ingredient) -> Unit,
    onCreateIngredient: () -> Unit,
    onAmountChange: (String) -> Unit,
    onCategoryChange: (IngredientCategory) -> Unit,
    onOptionalChange: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    var isNameFocused by remember(row.rowId) { mutableStateOf(false) }
    var dismissedQuery by remember(row.rowId) { mutableStateOf<String?>(null) }

    val trimmedQuery = row.name.trim()
    val normalizedQuery = normalizeIngredientName(row.name)
    val exactMatch = if (trimmedQuery.isNotEmpty()) {
        knownIngredients.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val suggestions = if (trimmedQuery.isNotEmpty()) {
        knownIngredients
            .asSequence()
            .filter { exactMatch == null || it.id != exactMatch.id }
            .mapNotNull { ingredient ->
                val score = CocktailSearchEngine.evaluateIngredient(
                    ingredient = ingredient,
                    rawQuery = trimmedQuery,
                    includeCategory = false
                ) ?: return@mapNotNull null
                ingredient to score
            }
            .sortedWith(
                compareBy<Pair<Ingredient, Int>> { it.second }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first }
            .take(10)
            .toList()
    } else {
        emptyList()
    }
    val showSuggestions = suggestions.isNotEmpty() &&
        (exactMatch == null || (isNameFocused && dismissedQuery != normalizedQuery))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ingredient ${index + 1}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (canRemove) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ingredient",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = row.name,
                onValueChange = {
                    dismissedQuery = null
                    onNameChange(it)
                },
                label = { Text("Ingredient") },
                placeholder = { Text("e.g., Bourbon") },
                isError = isUnmatchedError && exactMatch == null,
                trailingIcon = when {
                    exactMatch != null -> {
                        {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Matched ingredient",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    row.name.isNotEmpty() -> {
                        {
                            IconButton(
                                onClick = {
                                    dismissedQuery = null
                                    onNameChange("")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear ingredient",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    else -> null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .weight(1.4f)
                    .bringIntoViewOnFocus(extraBottomMargin = 56.dp)
                    .onFocusChanged { isNameFocused = it.isFocused }
                    .outsideTapFocusTarget(focusController),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedTextField(
                value = row.amount,
                onValueChange = onAmountChange,
                label = { Text("Amount") },
                placeholder = { Text("2 oz") },
                singleLine = true,
                modifier = Modifier
                    .weight(0.9f)
                    .bringIntoViewOnFocus()
                    .outsideTapFocusTarget(focusController),
                shape = RoundedCornerShape(14.dp)
            )
        }

        if (isUnmatchedError && trimmedQuery.isNotEmpty() && exactMatch == null) {
            Text(
                text = "Select an existing ingredient or tap Create to add \"$trimmedQuery\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (showSuggestions) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(suggestions, key = { it.id }) { suggestion ->
                    SuggestionChip(
                        onClick = {
                            dismissedQuery = normalizeIngredientName(suggestion.name)
                            onSelectSuggestion(suggestion)
                        },
                        label = { Text(suggestion.name) }
                    )
                }
            }
        }

        if (trimmedQuery.isNotEmpty() && exactMatch == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New bar item",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Choose a category and create \"$trimmedQuery\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                dismissedQuery = normalizedQuery
                                onCreateIngredient()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(IngredientCategory.entries) { category ->
                            FilterChip(
                                selected = row.category == category,
                                onClick = { onCategoryChange(category) },
                                label = { Text(category.displayName) }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Optional (garnish / not required to make)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Switch(
                checked = row.isOptional,
                onCheckedChange = onOptionalChange
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
