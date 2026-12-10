package com.example.cocktailmanager.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.components.CocktailHeroPhoto
import com.example.cocktailmanager.ui.components.GlasswareBadge
import com.example.cocktailmanager.ui.components.OutsideTapFocusController
import com.example.cocktailmanager.ui.components.categoryAccentColor
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.drinkColorSwatch
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController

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
        contentWindowInsets = WindowInsets.safeDrawing,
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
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
                                    iconColor = uiState.iconColor,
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
                        modifier = Modifier
                            .fillMaxWidth()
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .outsideTapFocusTarget(focusController),
                        shape = RoundedCornerShape(16.dp)
                    )

                    BaseSpiritEditorField(
                        value = uiState.baseSpirit,
                        error = uiState.baseSpiritError,
                        knownSpirits = uiState.knownSpirits,
                        knownIngredients = uiState.knownIngredients,
                        focusController = focusController,
                        onValueChange = viewModel::onBaseSpiritChange,
                        onSelectSpirit = viewModel::onSelectBaseSpirit,
                        onCreateSpirit = viewModel::createBaseSpirit
                    )

                    Text(
                        text = "Style",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CocktailCategory.entries.forEach { category ->
                            FilterChip(
                                selected = uiState.category == category,
                                onClick = { viewModel.onCategoryChange(category) },
                                label = { Text(category.displayName) }
                            )
                        }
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
                        GlasswareColorSwatch(
                            color = categoryAccentColor(uiState.category),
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
                                iconColor = uiState.iconColor,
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
                                                ?: "${uiState.category.displayName} (Auto)"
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
                                modifier = Modifier
                                    .fillMaxWidth()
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
private fun GlasswareColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    isAuto: Boolean,
    onClick: () -> Unit
) {
    val iconTint = if (color.luminance() > 0.5f) Color(0xFF1A110F) else Color(0xFFFFFFFF)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = CircleShape
            )
            .semantics {
                this.contentDescription = label
                this.selected = selected
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        } else if (isAuto) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun BaseSpiritEditorField(
    value: String,
    error: String?,
    knownSpirits: List<Ingredient>,
    knownIngredients: List<Ingredient>,
    focusController: OutsideTapFocusController,
    onValueChange: (String) -> Unit,
    onSelectSpirit: (Ingredient) -> Unit,
    onCreateSpirit: () -> Unit
) {
    val trimmedQuery = value.trim()
    val normalizedQuery = normalizeIngredientName(value)
    val exactSpiritMatch = if (trimmedQuery.isNotEmpty()) {
        knownSpirits.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val nonSpiritMatch = if (trimmedQuery.isNotEmpty() && exactSpiritMatch == null) {
        knownIngredients.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val spiritSuggestions = if (trimmedQuery.isNotEmpty() && exactSpiritMatch == null) {
        knownSpirits
            .mapNotNull { spirit ->
                val score = CocktailSearchEngine.evaluateIngredient(
                    ingredient = spirit,
                    rawQuery = trimmedQuery,
                    includeCategory = false
                ) ?: return@mapNotNull null
                spirit to score
            }
            .sortedWith(
                compareBy<Pair<Ingredient, Int>> { it.second }
                    .thenBy { it.first.name.lowercase() }
            )
            .map { it.first }
            .take(6)
    } else {
        emptyList()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Base spirit") },
            placeholder = { Text("e.g., Gin, Bourbon, Tequila") },
            isError = error != null,
            supportingText = when {
                error != null -> {
                    { Text(error) }
                }
                nonSpiritMatch != null -> {
                    {
                        Text(
                            "\"${nonSpiritMatch.name}\" is in ${nonSpiritMatch.category.displayName}, not Spirits."
                        )
                    }
                }
                else -> null
            },
            trailingIcon = when {
                exactSpiritMatch != null -> {
                    {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Matched spirit",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            IconButton(onClick = { onValueChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear base spirit",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                value.isNotEmpty() -> {
                    {
                        IconButton(onClick = { onValueChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear base spirit",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                else -> null
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .outsideTapFocusTarget(focusController),
            shape = RoundedCornerShape(16.dp)
        )

        if (trimmedQuery.isEmpty() || exactSpiritMatch != null) {
            if (knownSpirits.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(knownSpirits, key = { it.id }) { spirit ->
                        val isSelected = exactSpiritMatch?.id == spirit.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) onValueChange("") else onSelectSpirit(spirit)
                            },
                            label = { Text(spirit.name) }
                        )
                    }
                }
            }
        } else {
            if (spiritSuggestions.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(spiritSuggestions, key = { it.id }) { suggestion ->
                        SuggestionChip(
                            onClick = { onSelectSpirit(suggestion) },
                            label = { Text(suggestion.name) }
                        )
                    }
                }
            }

            if (nonSpiritMatch == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New spirit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Add \"$trimmedQuery\" to My Bar (Spirits)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onCreateSpirit,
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
    val trimmedQuery = row.name.trim()
    val normalizedQuery = normalizeIngredientName(row.name)
    val exactMatch = if (trimmedQuery.isNotEmpty()) {
        knownIngredients.find { normalizeIngredientName(it.name) == normalizedQuery }
    } else {
        null
    }
    val suggestions = if (trimmedQuery.isNotEmpty() && exactMatch == null) {
        knownIngredients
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
            .take(6)
    } else {
        emptyList()
    }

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
                onValueChange = onNameChange,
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
                            IconButton(onClick = { onNameChange("") }) {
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
                modifier = Modifier
                    .weight(1.4f)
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

        if (suggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(suggestions, key = { it.id }) { suggestion ->
                    SuggestionChip(
                        onClick = { onSelectSuggestion(suggestion) },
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
                            onClick = onCreateIngredient,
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
