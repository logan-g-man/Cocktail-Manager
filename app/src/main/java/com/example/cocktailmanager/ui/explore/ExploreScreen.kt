package com.example.cocktailmanager.ui.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.transfer.CocktailBackupCodec
import com.example.cocktailmanager.data.transfer.RecipeTextFormatter
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.StyleOption
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailCard
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.LazyListFastScroller
import com.example.cocktailmanager.ui.components.bottomSheetVerticalScroll
import com.example.cocktailmanager.ui.components.bringIntoViewOnFocus
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.fastScrollSectionLabel
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController
import com.example.cocktailmanager.ui.components.styleOptionAccentColor
import com.example.cocktailmanager.ui.transfer.ShareRecipeBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ExploreFilterTab(val label: String) {
    MAIN_SPIRIT("Base"),
    STYLE("Style"),
    INGREDIENTS("Ingredients")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    bottomBarPadding: PaddingValues,
    onOpenBackupClick: () -> Unit,
    onCocktailClick: (Long) -> Unit,
    onCreateRecipeClick: () -> Unit,
    modifier: Modifier = Modifier,
    showPhotosInLists: Boolean = true,
    onOpenDisplaySettingsClick: () -> Unit = {},
    onOpenShelfSwitcher: () -> Unit = {},
    onSelectionModeChange: (Boolean) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val searchFocusController = rememberOutsideTapFocusController()
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showBulkDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkShareSheet by rememberSaveable { mutableStateOf(false) }

    val ingredientsById = remember(uiState.availableIngredients) {
        uiState.availableIngredients.associateBy { it.id }
    }

    BackHandler(enabled = uiState.isSelectionMode) {
        viewModel.clearSelection()
    }

    LaunchedEffect(uiState.isSelectionMode) {
        onSelectionModeChange(uiState.isSelectionMode)
    }

    DisposableEffect(Unit) {
        onDispose { onSelectionModeChange(false) }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnOutsideTap(searchFocusController, focusManager)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (uiState.isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${uiState.selectedCocktailIds.size} selected",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel selection"
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::toggleSelectAllVisible) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = if (uiState.allVisibleSelected) {
                                    "Deselect all visible"
                                } else {
                                    "Select all visible"
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.toggleFavoriteSelected { favorited, count ->
                                    val word = if (count == 1) "recipe" else "recipes"
                                    onShowMessage(
                                        if (favorited) {
                                            "Added $count $word to favorites"
                                        } else {
                                            "Removed $count $word from favorites"
                                        }
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (uiState.allSelectedAreFavorites) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = if (uiState.allSelectedAreFavorites) {
                                    "Remove selected from favorites"
                                } else {
                                    "Add selected to favorites"
                                },
                                tint = if (uiState.allSelectedAreFavorites) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(onClick = { showBulkShareSheet = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share selected recipes"
                            )
                        }
                        IconButton(onClick = { showBulkDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete selected recipes"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            } else {
                LargeTopAppBar(
                    title = {
                        Text(text = "Cocktail Manager")
                    },
                    actions = {
                        IconButton(onClick = onOpenDisplaySettingsClick) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Display preferences"
                            )
                        }
                        IconButton(onClick = onOpenBackupClick) {
                            Icon(
                                imageVector = Icons.Rounded.ImportExport,
                                contentDescription = "Backup and import"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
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
        val extraBottomSpace = if (uiState.isSelectionMode) 28.dp else 88.dp
        val combinedBottomPadding =
            (bottomBarPadding.calculateBottomPadding() - imeBottomDp).coerceAtLeast(0.dp) + extraBottomSpace
        val headerItemCount = 3 +
            (if (uiState.shelfCount > 1) 1 else 0) +
            (if (uiState.hasActiveFilters) 1 else 0)
        val isAlphabeticalOrder = uiState.searchQuery.isBlank()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = imeBottomDp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = combinedBottomPadding,
                    start = 16.dp,
                    end = 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.shelfCount > 1) {
                    item(key = "active_shelf_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ActiveShelfPill(
                                shelfName = uiState.activeShelfName,
                                shelfCount = uiState.shelfCount,
                                onClick = onOpenShelfSwitcher,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "${uiState.onHandIngredientCount} on hand",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "search_bar") {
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

                item(key = "filter_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "scope_all") {
                            ExploreScopeChip(
                                scope = ExploreScope.ALL,
                                label = "All",
                                leadingIcon = null,
                                selected = uiState.selectedScope == ExploreScope.ALL,
                                isDefault = uiState.defaultScope == ExploreScope.ALL,
                                onSelect = { viewModel.onScopeSelected(ExploreScope.ALL) },
                                onSetDefault = {
                                    viewModel.setDefaultScope(ExploreScope.ALL)
                                    onShowMessage("\"All\" set as default Explore view")
                                }
                            )
                        }
                        item(key = "scope_can_make") {
                            ExploreScopeChip(
                                scope = ExploreScope.CAN_MAKE,
                                label = "Can Make (${uiState.readyToMakeCount})",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                selected = uiState.selectedScope == ExploreScope.CAN_MAKE,
                                isDefault = uiState.defaultScope == ExploreScope.CAN_MAKE,
                                onSelect = { viewModel.onScopeSelected(ExploreScope.CAN_MAKE) },
                                onSetDefault = {
                                    viewModel.setDefaultScope(ExploreScope.CAN_MAKE)
                                    onShowMessage("\"Can Make\" set as default Explore view")
                                }
                            )
                        }
                        item(key = "scope_favorites") {
                            ExploreScopeChip(
                                scope = ExploreScope.FAVORITES,
                                label = "Favorites",
                                leadingIcon = Icons.Rounded.Favorite,
                                selected = uiState.selectedScope == ExploreScope.FAVORITES,
                                isDefault = uiState.defaultScope == ExploreScope.FAVORITES,
                                onSelect = { viewModel.onScopeSelected(ExploreScope.FAVORITES) },
                                onSetDefault = {
                                    viewModel.setDefaultScope(ExploreScope.FAVORITES)
                                    onShowMessage("\"Favorites\" set as default Explore view")
                                }
                            )
                        }
                        item(key = "open_filter") {
                            FilterChip(
                                selected = uiState.hasActiveFilters,
                                onClick = { showFilterSheet = true },
                                label = {
                                    Text(
                                        if (uiState.activeFilterCount > 0) {
                                            "Filter (${uiState.activeFilterCount})"
                                        } else {
                                            "Filter"
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                if (uiState.hasActiveFilters) {
                    item(key = "active_filter_summary") {
                        val selectedSpirits = uiState.filters.spirits.sortedBy { it.lowercase() }
                        val selectedStyles = uiState.availableStyles.filter { option ->
                            uiState.filters.styles.any { it.equals(option.name, ignoreCase = true) }
                        }
                        val selectedIngredients = uiState.filters.ingredientIds
                            .mapNotNull { ingredientsById[it] }
                            .sortedBy { it.name.lowercase() }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(selectedSpirits, key = { "active_spirit_$it" }) { spirit ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.onToggleSpiritFilter(spirit) },
                                    label = { Text(spirit) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $spirit filter",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                            items(selectedStyles, key = { "active_style_${it.name}" }) { style ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.onToggleStyleFilter(style.name) },
                                    label = { Text(style.name) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove ${style.name} filter",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                            items(selectedIngredients, key = { "active_ing_${it.id}" }) { ingredient ->
                                InputChip(
                                    selected = true,
                                    onClick = { viewModel.onToggleIngredientFilter(ingredient.id) },
                                    label = { Text(ingredient.name) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove ${ingredient.name} filter",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                            item(key = "clear_active_filters") {
                                AssistChip(
                                    onClick = viewModel::clearFilters,
                                    label = { Text("Clear") }
                                )
                            }
                        }
                    }
                }

                item(key = "results_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                uiState.selectedScope == ExploreScope.CAN_MAKE && uiState.hasActiveFilters ->
                                    "Filtered • Ready With ${uiState.activeShelfName}"
                                uiState.selectedScope == ExploreScope.CAN_MAKE ->
                                    "Ready With ${uiState.activeShelfName}"
                                uiState.selectedScope == ExploreScope.FAVORITES && uiState.hasActiveFilters ->
                                    "Filtered • Favorite Recipes"
                                uiState.selectedScope == ExploreScope.FAVORITES ->
                                    "Favorite Recipes"
                                uiState.hasActiveFilters ->
                                    "Filtered Recipes"
                                else ->
                                    "All Recipes"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${uiState.matches.size} shown",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.matches.isEmpty()) {
                    item(key = "empty_explore") {
                        Spacer(modifier = Modifier.height(12.dp))
                        val hasFilters = uiState.searchQuery.isNotBlank() ||
                            uiState.selectedScope != ExploreScope.ALL ||
                            uiState.hasActiveFilters
                        EmptyStateCard(
                            icon = if (hasFilters) Icons.Rounded.SearchOff else Icons.Rounded.LocalBar,
                            title = if (hasFilters) "No matching cocktails" else "No recipes yet",
                            subtitle = when {
                                uiState.selectedScope == ExploreScope.CAN_MAKE && uiState.onHandIngredientCount == 0 ->
                                    "Add ingredients to ${uiState.activeShelfName} in My Bar to see drinks you can make, or switch back to All."
                                uiState.selectedScope == ExploreScope.FAVORITES && !uiState.hasActiveFilters && uiState.searchQuery.isBlank() ->
                                    "Tap the heart on any cocktail to save it to your favorites."
                                hasFilters ->
                                    "Try clearing your search or adjusting your base, style, or ingredient filters."
                                else ->
                                    "Create your first signature cocktail recipe to get started."
                            },
                            actionLabel = if (hasFilters) "Reset Filters" else "Add Recipe",
                            onActionClick = {
                                if (hasFilters) {
                                    viewModel.resetAllFilters()
                                } else {
                                    onCreateRecipeClick()
                                }
                            }
                        )
                    }
                } else {
                    items(
                        items = uiState.matches,
                        key = { it.cocktail.id }
                    ) { match ->
                        val isSelected = match.cocktail.id in uiState.selectedCocktailIds
                        CocktailCard(
                            match = match,
                            showMatchStatus = uiState.onHandIngredientCount > 0,
                            showPhoto = showPhotosInLists,
                            matchedIngredients = uiState.matchedIngredientsByCocktailId[match.cocktail.id].orEmpty(),
                            isSelectionMode = uiState.isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (uiState.isSelectionMode) {
                                    viewModel.toggleCocktailSelection(match.cocktail.id)
                                } else {
                                    onCocktailClick(match.cocktail.id)
                                }
                            },
                            onLongClick = {
                                focusManager.clearFocus()
                                if (uiState.isSelectionMode) {
                                    viewModel.toggleCocktailSelection(match.cocktail.id)
                                } else {
                                    viewModel.enterSelectionMode(match.cocktail.id)
                                }
                            },
                            onToggleFavorite = {
                                viewModel.toggleFavorite(
                                    cocktailId = match.cocktail.id,
                                    currentlyFavorite = match.cocktail.isFavorite
                                )
                            }
                        )
                    }
                }
            }

            LazyListFastScroller(
                listState = listState,
                itemCount = uiState.matches.size,
                headerItemCount = headerItemCount,
                sectionLabelForItem = { index ->
                    if (!isAlphabeticalOrder) {
                        ""
                    } else {
                        uiState.matches.getOrNull(index)
                            ?.let { fastScrollSectionLabel(it.cocktail.name) }
                            .orEmpty()
                    }
                },
                topPadding = innerPadding.calculateTopPadding() + 8.dp,
                bottomPadding = combinedBottomPadding,
                onDragStart = { focusManager.clearFocus() },
                onScrollToListIndex = { targetIndex ->
                    if (targetIndex == 0) {
                        scrollBehavior.state.heightOffset = 0f
                    } else if (scrollBehavior.state.heightOffsetLimit < 0f) {
                        scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
                    }
                },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }
    }

    if (showFilterSheet) {
        ExploreFilterBottomSheet(
            filters = uiState.filters,
            availableSpirits = uiState.availableSpirits,
            availableStyles = uiState.availableStyles,
            availableIngredients = uiState.availableIngredients,
            matchingCount = uiState.matches.size,
            onToggleSpirit = viewModel::onToggleSpiritFilter,
            onToggleStyle = { viewModel.onToggleStyleFilter(it) },
            onToggleIngredient = viewModel::onToggleIngredientFilter,
            onClearFilters = viewModel::clearFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showBulkDeleteDialog && uiState.selectedCocktailIds.isNotEmpty()) {
        val count = uiState.selectedCocktailIds.size
        val recipeWord = if (count == 1) "recipe" else "recipes"
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = { Text("Delete $count $recipeWord?") },
            text = {
                Text(
                    if (count == 1) {
                        "This recipe will be permanently removed from your collection."
                    } else {
                        "These $count recipes will be permanently removed from your collection."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBulkDeleteDialog = false
                        viewModel.deleteSelectedCocktails { deletedCount ->
                            val word = if (deletedCount == 1) "recipe" else "recipes"
                            onShowMessage("Deleted $deletedCount $word")
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkShareSheet && uiState.selectedCocktails.isNotEmpty()) {
        val selectedList = uiState.selectedCocktails
        val hasAnyCustomPhoto = selectedList.any { CocktailPhotoStorage.isUserPhotoUri(it.imageUri) }
        ShareRecipeBottomSheet(
            recipeName = selectedList.first().name,
            recipeCount = selectedList.size,
            hasCustomPhoto = hasAnyCustomPhoto,
            onDismiss = { showBulkShareSheet = false },
            onShareAsText = {
                val formatted = selectedList.joinToString("\n\n---\n\n") {
                    RecipeTextFormatter.format(it)
                }
                val subject = if (selectedList.size == 1) {
                    selectedList.first().name
                } else {
                    "${selectedList.size} Cocktail Recipes"
                }
                ShareFileHelper.sharePlainText(
                    context = context,
                    subject = subject,
                    text = formatted
                )
                viewModel.clearSelection()
            },
            onShareAsFile = {
                coroutineScope.launch {
                    val json = withContext(Dispatchers.IO) {
                        CocktailBackupCodec.encodeRecipes(
                            cocktails = selectedList,
                            encodeLocalPhoto = { uri ->
                                CocktailPhotoStorage.readUserPhotoAsBase64(context, uri)
                            }
                        )
                    }
                    val fileName = if (selectedList.size == 1) {
                        ShareFileHelper.recipeFileName(selectedList.first().name)
                    } else {
                        ShareFileHelper.recipesFileName(selectedList.size)
                    }
                    val chooserTitle = if (selectedList.size == 1) {
                        "Share ${selectedList.first().name}"
                    } else {
                        "Share ${selectedList.size} Recipes"
                    }
                    ShareFileHelper.shareJsonFile(
                        context = context,
                        fileName = fileName,
                        json = json,
                        chooserTitle = chooserTitle
                    ).onSuccess {
                        viewModel.clearSelection()
                    }.onFailure { error ->
                        onShowMessage(error.message ?: "Could not share recipe file.")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExploreScopeChip(
    scope: ExploreScope,
    label: String,
    leadingIcon: ImageVector?,
    selected: Boolean,
    isDefault: Boolean,
    onSelect: () -> Unit,
    onSetDefault: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    Box {
        Surface(
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    },
                    onLongClickLabel = "Set ${scope.label} as default view"
                )
        ) {
            Row(
                modifier = Modifier.padding(
                    start = if (leadingIcon != null) 8.dp else 12.dp,
                    end = 12.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            if (isDefault) {
                DropdownMenuItem(
                    text = { Text("Current default view") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    enabled = false,
                    onClick = { showMenu = false }
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Set as default view") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        showMenu = false
                        onSetDefault()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExploreFilterBottomSheet(
    filters: ExploreFilters,
    availableSpirits: List<String>,
    availableStyles: List<StyleOption>,
    availableIngredients: List<Ingredient>,
    matchingCount: Int,
    onToggleSpirit: (String) -> Unit,
    onToggleStyle: (String) -> Unit,
    onToggleIngredient: (Long) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableStateOf(ExploreFilterTab.MAIN_SPIRIT) }
    var spiritSearch by rememberSaveable { mutableStateOf("") }
    var ingredientSearch by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Filter Recipes",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onClearFilters,
                    enabled = filters.isActive
                ) {
                    Text("Clear all")
                }
            }

            SecondaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                ExploreFilterTab.entries.forEach { tab ->
                    val count = when (tab) {
                        ExploreFilterTab.MAIN_SPIRIT -> filters.spirits.size
                        ExploreFilterTab.STYLE -> filters.styles.size
                        ExploreFilterTab.INGREDIENTS -> filters.ingredientIds.size
                    }
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 140.dp, max = 320.dp)
            ) {
                when (selectedTab) {
                    ExploreFilterTab.MAIN_SPIRIT -> {
                        val filteredSpirits = remember(availableSpirits, spiritSearch) {
                            if (spiritSearch.isBlank()) {
                                availableSpirits
                            } else {
                                availableSpirits
                                    .mapNotNull { spirit ->
                                        val score = CocktailSearchEngine.evaluateText(spirit, spiritSearch)
                                            ?: return@mapNotNull null
                                        spirit to score
                                    }
                                    .sortedWith(
                                        compareBy<Pair<String, Int>> { it.second }
                                            .thenBy { it.first.lowercase() }
                                    )
                                    .map { it.first }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (availableSpirits.size > 12) {
                                OutlinedTextField(
                                    value = spiritSearch,
                                    onValueChange = { spiritSearch = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bringIntoViewOnFocus(),
                                    placeholder = { Text("Search base spirits & liqueurs...") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null
                                        )
                                    },
                                    trailingIcon = {
                                        if (spiritSearch.isNotEmpty()) {
                                            IconButton(onClick = { spiritSearch = "" }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Clear,
                                                    contentDescription = "Clear base search"
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                )
                            }

                            if (filteredSpirits.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching spirits or liqueurs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .bottomSheetVerticalScroll()
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        filteredSpirits.forEach { spirit ->
                                            val selected = filters.spirits.any {
                                                it.equals(spirit, ignoreCase = true)
                                            }
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onToggleSpirit(spirit) },
                                                label = { Text(spirit) },
                                                leadingIcon = if (selected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else {
                                                    null
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ExploreFilterTab.STYLE -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .bottomSheetVerticalScroll(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Select one or more cocktail styles",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                availableStyles.forEach { style ->
                                    val selected = filters.styles.any {
                                        it.equals(style.name, ignoreCase = true)
                                    }
                                    val accent = styleOptionAccentColor(style)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToggleStyle(style.name) },
                                        label = { Text(style.name) },
                                        leadingIcon = {
                                            if (selected) {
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
                                                        .background(accent)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ExploreFilterTab.INGREDIENTS -> {
                        val selectedIngredients = remember(availableIngredients, filters.ingredientIds) {
                            availableIngredients.filter { it.id in filters.ingredientIds }
                        }
                        val filteredIngredients = remember(availableIngredients, ingredientSearch) {
                            if (ingredientSearch.isBlank()) {
                                availableIngredients
                            } else {
                                availableIngredients
                                    .mapNotNull { ingredient ->
                                        val score = CocktailSearchEngine.evaluateIngredient(
                                            ingredient = ingredient,
                                            rawQuery = ingredientSearch,
                                            includeCategory = false
                                        ) ?: return@mapNotNull null
                                        ingredient to score
                                    }
                                    .sortedWith(
                                        compareBy<Pair<Ingredient, Int>> { it.second }
                                            .thenBy { it.first.name.lowercase() }
                                    )
                                    .map { it.first }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = ingredientSearch,
                                onValueChange = { ingredientSearch = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewOnFocus(),
                                placeholder = { Text("Search ingredients...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (ingredientSearch.isNotEmpty()) {
                                        IconButton(onClick = { ingredientSearch = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Clear,
                                                contentDescription = "Clear ingredient search"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences
                                ),
                                shape = RoundedCornerShape(16.dp)
                            )

                            if (selectedIngredients.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(selectedIngredients, key = { "sel_ing_${it.id}" }) { ingredient ->
                                        InputChip(
                                            selected = true,
                                            onClick = { onToggleIngredient(ingredient.id) },
                                            label = { Text(ingredient.name) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove ${ingredient.name}",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            if (filteredIngredients.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching ingredients",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    items(filteredIngredients, key = { it.id }) { ingredient ->
                                        val isSelected = ingredient.id in filters.ingredientIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleIngredient(ingredient.id) }
                                                .padding(horizontal = 4.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = null
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ingredient.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = ingredient.category.displayName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (ingredient.isOnHand) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                ) {
                                                    Text(
                                                        text = "On hand",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(
                                                            horizontal = 8.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (matchingCount == 1) {
                        "Show 1 recipe"
                    } else {
                        "Show $matchingCount recipes"
                    }
                )
            }
        }
    }
}
