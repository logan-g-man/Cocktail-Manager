package com.example.cocktailmanager.ui.mybar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.IngredientOperationResult
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.bottomSheetVerticalScroll
import com.example.cocktailmanager.ui.components.bringIntoViewOnFocus
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MyBarScreen(
    viewModel: MyBarViewModel,
    bottomBarPadding: PaddingValues,
    onGoToCanMake: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenShelfSwitcher: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val focusManager = LocalFocusManager.current
    val searchFocusController = rememberOutsideTapFocusController()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddIngredientSheet by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var isManageMode by rememberSaveable { mutableStateOf(false) }
    var managingIngredientId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingIngredientId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showMergeSheet by rememberSaveable { mutableStateOf(false) }
    var mergeSourceId by rememberSaveable { mutableStateOf<Long?>(null) }

    val ingredientsById = remember(uiState.allIngredients) {
        uiState.allIngredients.associateBy { it.id }
    }
    val managingIngredient = managingIngredientId?.let { ingredientsById[it] }
    val deletingIngredient = deletingIngredientId?.let { ingredientsById[it] }
    val mergeSource = mergeSourceId?.let { ingredientsById[it] }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissStatusMessage()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnOutsideTap(searchFocusController, focusManager)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomBarPadding.calculateBottomPadding())
            )
        },
        topBar = {
            LargeTopAppBar(
                title = { Text(if (isManageMode) "Manage Ingredients" else "My Bar") },
                actions = {
                    if (isManageMode) {
                        if (uiState.totalCount >= 2) {
                            IconButton(
                                onClick = {
                                    mergeSourceId = null
                                    showMergeSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Merge,
                                    contentDescription = "Merge duplicate ingredients"
                                )
                            }
                        }
                        TextButton(onClick = { isManageMode = false }) {
                            Text("Done")
                        }
                    } else {
                        if (uiState.onHandCount > 0) {
                            IconButton(onClick = { showClearDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear selected ingredients"
                                )
                            }
                        }
                        if (uiState.totalCount > 0) {
                            IconButton(onClick = { isManageMode = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Manage ingredients"
                                )
                            }
                        }
                        IconButton(onClick = { showAddIngredientSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add custom ingredient"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                scrollBehavior = scrollBehavior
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

        val density = LocalDensity.current
        val imeBottomDp = with(density) { WindowInsets.ime.getBottom(this).toDp() }
        val combinedBottomPadding =
            (bottomBarPadding.calculateBottomPadding() - imeBottomDp).coerceAtLeast(0.dp) + 28.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = imeBottomDp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = combinedBottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!isManageMode) {
                item(key = "bar_status") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ActiveShelfPill(
                                shelfName = uiState.activeShelfName,
                                shelfCount = uiState.shelfCount,
                                onClick = onOpenShelfSwitcher
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${uiState.onHandCount} ingredients on hand",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = when {
                                            uiState.makeableCocktailsCount > 0 ->
                                                "${uiState.makeableCocktailsCount} cocktails ready to make"
                                            uiState.totalCount == 0 ->
                                                "Add ingredients below to stock ${uiState.activeShelfName}"
                                            else ->
                                                "Tap items below to stock ${uiState.activeShelfName}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (uiState.makeableCocktailsCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(onClick = onGoToCanMake) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalBar,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Drinks")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (uiState.shelfCount > 1) {
                item(key = "manage_shared_note") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Renaming, merging, or deleting ingredients updates your shared ingredient catalog across all ${uiState.shelfCount} shelves.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            item(key = "ingredient_search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .outsideTapFocusTarget(searchFocusController),
                    placeholder = { Text("Search") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            }

            if (uiState.groups.isEmpty()) {
                item(key = "empty_ingredients") {
                    val hasSearch = uiState.searchQuery.isNotBlank()
                    EmptyStateCard(
                        icon = if (hasSearch) Icons.Rounded.SearchOff else Icons.Rounded.Inventory2,
                        title = if (hasSearch) "No ingredients found" else "No ingredients yet",
                        subtitle = if (hasSearch) {
                            "Want to add \"${uiState.searchQuery.trim()}\" to your bar?"
                        } else {
                            "Add spirits, mixers, syrups, and garnishes to start stocking ${uiState.activeShelfName}."
                        },
                        actionLabel = "Add Ingredient",
                        onActionClick = { showAddIngredientSheet = true }
                    )
                }
            } else {
                items(
                    items = uiState.groups,
                    key = { it.category.name }
                ) { group ->
                    IngredientCategorySectionCard(
                        group = group,
                        isManageMode = isManageMode,
                        onToggleCollapsed = { viewModel.toggleCategoryCollapsed(group.category) },
                        onToggleIngredient = { ingredient ->
                            viewModel.toggleIngredient(
                                ingredientId = ingredient.id,
                                currentlyOnHand = ingredient.isOnHand
                            )
                        },
                        onManageIngredient = { ingredient ->
                            managingIngredientId = ingredient.id
                        }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear \"${uiState.activeShelfName}\"?") },
            text = {
                Text(
                    if (uiState.shelfCount > 1) {
                        "This will deselect all ${uiState.onHandCount} on-hand ingredients on \"${uiState.activeShelfName}\". Your other shelves and recipes won't be affected."
                    } else {
                        "This will deselect all ${uiState.onHandCount} on-hand ingredients. Your recipes won't be affected."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllOnHand()
                        showClearDialog = false
                    }
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddIngredientSheet) {
        AddIngredientBottomSheet(
            initialName = uiState.searchQuery.trim(),
            onDismiss = { showAddIngredientSheet = false },
            onAdd = { name, category ->
                viewModel.addCustomIngredient(name, category)
                showAddIngredientSheet = false
            }
        )
    }

    if (managingIngredient != null) {
        val usageCount = uiState.recipeCountByIngredientId[managingIngredient.id] ?: 0
        ManageIngredientBottomSheet(
            ingredient = managingIngredient,
            allIngredients = uiState.allIngredients,
            usageCount = usageCount,
            canMerge = uiState.totalCount >= 2,
            onDismiss = { managingIngredientId = null },
            onSave = { newName, newCategory, onError ->
                viewModel.renameIngredient(
                    ingredient = managingIngredient,
                    newName = newName,
                    newCategory = newCategory
                ) { result ->
                    when (result) {
                        IngredientOperationResult.Success -> managingIngredientId = null
                        is IngredientOperationResult.DuplicateName ->
                            onError("\"${result.existing.name}\" already exists. Merge instead.")
                        is IngredientOperationResult.Invalid -> onError(result.message)
                    }
                }
            },
            onMergeDirectlyInto = { target ->
                viewModel.mergeIngredients(managingIngredient, target) { result ->
                    if (result is IngredientOperationResult.Success) {
                        managingIngredientId = null
                    }
                }
            },
            onOpenMergePicker = {
                mergeSourceId = managingIngredient.id
                managingIngredientId = null
                showMergeSheet = true
            },
            onRequestDelete = {
                deletingIngredientId = managingIngredient.id
                managingIngredientId = null
            }
        )
    }

    if (deletingIngredient != null) {
        val usageCount = uiState.recipeCountByIngredientId[deletingIngredient.id] ?: 0
        AlertDialog(
            onDismissRequest = { deletingIngredientId = null },
            title = { Text("Delete \"${deletingIngredient.name}\"?") },
            text = {
                Text(
                    if (usageCount > 0) {
                        val recipeWord = if (usageCount == 1) "recipe" else "recipes"
                        "\"${deletingIngredient.name}\" is used in $usageCount $recipeWord. Deleting it will remove it from those $recipeWord and from My Bar."
                    } else {
                        "This will permanently remove \"${deletingIngredient.name}\" from My Bar."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteIngredient(deletingIngredient)
                        deletingIngredientId = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingIngredientId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showMergeSheet) {
        MergeIngredientBottomSheet(
            initialSource = mergeSource,
            allIngredients = uiState.allIngredients,
            recipeCountByIngredientId = uiState.recipeCountByIngredientId,
            onDismiss = {
                showMergeSheet = false
                mergeSourceId = null
            },
            onMerge = { source, target ->
                viewModel.mergeIngredients(source, target) { result ->
                    if (result is IngredientOperationResult.Success) {
                        showMergeSheet = false
                        mergeSourceId = null
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientCategorySectionCard(
    group: IngredientCategoryGroup,
    isManageMode: Boolean,
    onToggleCollapsed: () -> Unit,
    onToggleIngredient: (Ingredient) -> Unit,
    onManageIngredient: (Ingredient) -> Unit
) {
    val displayedIngredients = remember(group.ingredients, isManageMode) {
        if (isManageMode) {
            group.ingredients.sortedBy { it.name.lowercase() }
        } else {
            group.ingredients
        }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (group.isCollapsed) 0f else 180f,
        label = "section_chevron_${group.category.name}"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        stateDescription = if (group.isCollapsed) "Collapsed" else "Expanded"
                    }
                    .clickable(
                        onClickLabel = if (group.isCollapsed) {
                            "Expand ${group.category.displayName}"
                        } else {
                            "Collapse ${group.category.displayName}"
                        },
                        onClick = onToggleCollapsed
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = group.category.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isManageMode) {
                            "${group.ingredients.size} items"
                        } else {
                            "${group.onHandCount}/${group.ingredients.size}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (!isManageMode && group.onHandCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = !group.isCollapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    displayedIngredients.forEach { ingredient ->
                        if (isManageMode) {
                            FilterChip(
                                selected = false,
                                onClick = { onManageIngredient(ingredient) },
                                label = { Text(ingredient.name) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Manage ${ingredient.name}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        } else {
                            FilterChip(
                                selected = ingredient.isOnHand,
                                onClick = { onToggleIngredient(ingredient) },
                                label = { Text(ingredient.name) },
                                leadingIcon = if (ingredient.isOnHand) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ManageIngredientBottomSheet(
    ingredient: Ingredient,
    allIngredients: List<Ingredient>,
    usageCount: Int,
    canMerge: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, IngredientCategory, (String) -> Unit) -> Unit,
    onMergeDirectlyInto: (Ingredient) -> Unit,
    onOpenMergePicker: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(ingredient.id) { mutableStateOf(ingredient.name) }
    var selectedCategory by rememberSaveable(ingredient.id) { mutableStateOf(ingredient.category) }
    var errorMessage by rememberSaveable(ingredient.id) { mutableStateOf<String?>(null) }

    val trimmedName = name.trim()
    val normalizedName = normalizeIngredientName(name)
    val duplicateMatch = remember(normalizedName, allIngredients, ingredient.id) {
        if (normalizedName.isEmpty()) {
            null
        } else {
            allIngredients.find {
                it.id != ingredient.id && normalizeIngredientName(it.name) == normalizedName
            }
        }
    }
    val hasChanges = trimmedName != ingredient.name || selectedCategory != ingredient.category
    val canSave = trimmedName.isNotEmpty() && duplicateMatch == null && hasChanges

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .bottomSheetVerticalScroll()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Manage Ingredient",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (usageCount > 0) {
                        val recipeWord = if (usageCount == 1) "recipe" else "recipes"
                        "${ingredient.category.displayName} • Used in $usageCount $recipeWord"
                    } else {
                        "${ingredient.category.displayName} • Not used in any recipes"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Ingredient name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                isError = errorMessage != null || duplicateMatch != null,
                supportingText = when {
                    errorMessage != null -> {
                        { Text(errorMessage!!) }
                    }
                    duplicateMatch != null -> {
                        { Text("\"${duplicateMatch.name}\" already exists.") }
                    }
                    else -> null
                },
                trailingIcon = if (name.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                name = ""
                                errorMessage = null
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear name"
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(),
                shape = RoundedCornerShape(16.dp)
            )

            if (duplicateMatch != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                text = "Duplicate name found",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Merge \"${ingredient.name}\" into \"${duplicateMatch.name}\" instead?",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onMergeDirectlyInto(duplicateMatch) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Merge,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Merge")
                        }
                    }
                }
            }

            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IngredientCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.displayName) }
                    )
                }
            }

            Button(
                onClick = {
                    onSave(trimmedName, selectedCategory) { err -> errorMessage = err }
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Changes")
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            if (canMerge) {
                FilledTonalButton(
                    onClick = onOpenMergePicker,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Merge,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Merge into another ingredient...")
                }
            }

            OutlinedButton(
                onClick = onRequestDelete,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete \"${ingredient.name}\"")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MergeIngredientBottomSheet(
    initialSource: Ingredient?,
    allIngredients: List<Ingredient>,
    recipeCountByIngredientId: Map<Long, Int>,
    onDismiss: () -> Unit,
    onMerge: (source: Ingredient, target: Ingredient) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sourceId by rememberSaveable(initialSource?.id) { mutableStateOf(initialSource?.id) }
    var targetId by rememberSaveable(initialSource?.id) { mutableStateOf<Long?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val ingredientsById = remember(allIngredients) { allIngredients.associateBy { it.id } }
    val source = sourceId?.let { ingredientsById[it] }
    val target = targetId?.let { ingredientsById[it] }

    val isPickingSource = source == null
    val trimmedQuery = searchQuery.trim().lowercase()

    val suggestedTargets = remember(source, allIngredients, trimmedQuery) {
        if (source == null || trimmedQuery.isNotEmpty()) {
            emptyList()
        } else {
            findSimilarIngredients(source, allIngredients)
        }
    }
    val suggestedIds = remember(suggestedTargets) { suggestedTargets.map { it.id }.toSet() }

    val candidates = remember(source, allIngredients, searchQuery, suggestedIds) {
        val eligible = allIngredients.filter { candidate ->
            source == null || candidate.id != source.id
        }
        if (searchQuery.isBlank()) {
            eligible.sortedWith(
                compareBy<Ingredient> { candidate ->
                    when {
                        source != null && candidate.category == source.category -> 0
                        else -> 1
                    }
                }.thenBy { it.name.lowercase() }
            )
        } else {
            eligible
                .mapNotNull { candidate ->
                    val score = CocktailSearchEngine.evaluateIngredient(
                        ingredient = candidate,
                        rawQuery = searchQuery,
                        includeCategory = true
                    ) ?: return@mapNotNull null
                    candidate to score
                }
                .sortedWith(
                    compareBy<Pair<Ingredient, Int>> { it.second }
                        .thenBy { (candidate, _) ->
                            if (source != null && candidate.category == source.category) 0 else 1
                        }
                        .thenBy { it.first.name.lowercase() }
                )
                .map { it.first }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isPickingSource) {
                    "Merge Duplicates"
                } else {
                    "Merge \"${source.name}\""
                },
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = if (isPickingSource) {
                    "Step 1: Choose the duplicate ingredient or spirit to remove."
                } else {
                    "Choose the item to keep. All recipes and base spirits using \"${source.name}\" will update to it."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (source != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    sourceId = null
                                    targetId = null
                                    searchQuery = ""
                                }
                        ) {
                            Text(
                                text = "Remove (tap to change)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (target != null) {
                            IconButton(
                                onClick = {
                                    val oldSource = sourceId
                                    sourceId = targetId
                                    targetId = oldSource
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Swap source and target",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Keep",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = target?.name ?: "Select below",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (target != null) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (isPickingSource) {
                            "Search duplicate to remove..."
                        } else {
                            "Search item to keep..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(),
                shape = RoundedCornerShape(16.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 120.dp, max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (suggestedTargets.isNotEmpty()) {
                    item(key = "suggested_header") {
                        Text(
                            text = "Suggested matches",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(suggestedTargets, key = { "suggested_${it.id}" }) { candidate ->
                        MergeCandidateRow(
                            ingredient = candidate,
                            usageCount = recipeCountByIngredientId[candidate.id] ?: 0,
                            selected = targetId == candidate.id,
                            highlighted = true,
                            onClick = { targetId = candidate.id }
                        )
                    }
                    item(key = "all_header") {
                        Text(
                            text = "All ingredients",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                }

                val remainingCandidates = if (suggestedIds.isNotEmpty()) {
                    candidates.filterNot { it.id in suggestedIds }
                } else {
                    candidates
                }

                items(remainingCandidates, key = { "cand_${it.id}" }) { candidate ->
                    MergeCandidateRow(
                        ingredient = candidate,
                        usageCount = recipeCountByIngredientId[candidate.id] ?: 0,
                        selected = !isPickingSource && targetId == candidate.id,
                        highlighted = false,
                        onClick = {
                            if (isPickingSource) {
                                sourceId = candidate.id
                                targetId = null
                                searchQuery = ""
                            } else {
                                targetId = candidate.id
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (source != null && target != null) {
                            onMerge(source, target)
                        }
                    },
                    enabled = source != null && target != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Merge,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Merge")
                }
            }
        }
    }
}

@Composable
private fun MergeCandidateRow(
    ingredient: Ingredient,
    usageCount: Int,
    selected: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        highlighted -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ingredient.name,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = buildString {
                        append(ingredient.category.displayName)
                        if (usageCount > 0) {
                            append(" • ")
                            append(usageCount)
                            append(if (usageCount == 1) " recipe" else " recipes")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddIngredientBottomSheet(
    initialName: String,
    onDismiss: () -> Unit,
    onAdd: (String, IngredientCategory) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf(initialName) }
    var selectedCategory by rememberSaveable { mutableStateOf(IngredientCategory.SPIRITS) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .bottomSheetVerticalScroll()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Add Ingredient to Bar",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ingredient name") },
                placeholder = { Text("e.g., Mezcal, Elderflower Liqueur") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(),
                shape = RoundedCornerShape(16.dp)
            )

            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IngredientCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onAdd(name, selectedCategory) },
                    enabled = name.trim().isNotEmpty()
                ) {
                    Text("Add")
                }
            }
        }
    }
}
