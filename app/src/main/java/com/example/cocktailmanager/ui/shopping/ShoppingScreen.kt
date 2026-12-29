package com.example.cocktailmanager.ui.shopping

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailThumbnail
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.LazyListFastScroller
import com.example.cocktailmanager.ui.components.bringIntoViewOnFocus
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.fastScrollSectionLabel
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ShoppingSectionTab {
    PICK_COCKTAILS,
    SHOPPING_LIST
}

private data class SelectionPopupState(
    val cocktailId: Long?,
    val message: String,
    val wasSelected: Boolean,
    val isAlreadyOwnedNotice: Boolean = false,
    val nonce: Int
)

private const val SELECTION_POPUP_DURATION_MS = 2_200L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShoppingScreen(
    viewModel: ShoppingViewModel,
    bottomBarPadding: PaddingValues,
    onCocktailClick: (Long) -> Unit,
    onGoToMyBar: () -> Unit,
    onGoToCanMake: () -> Unit,
    modifier: Modifier = Modifier,
    showPhotosInLists: Boolean = true,
    onCreateRecipeClick: (() -> Unit)? = null,
    onOpenShelfSwitcher: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val focusManager = LocalFocusManager.current
    val searchFocusController = rememberOutsideTapFocusController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    var activeTab by rememberSaveable { mutableStateOf(ShoppingSectionTab.PICK_COCKTAILS) }
    var showClearSelectionDialog by rememberSaveable { mutableStateOf(false) }
    var showAddIngredientSheet by rememberSaveable { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var missingMenuExpanded by remember { mutableStateOf(false) }
    var selectionPopup by remember { mutableStateOf<SelectionPopupState?>(null) }
    var popupNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectionPopup?.nonce) {
        val current = selectionPopup ?: return@LaunchedEffect
        delay(SELECTION_POPUP_DURATION_MS)
        if (selectionPopup?.nonce == current.nonce) {
            selectionPopup = null
        }
    }

    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val effectiveBottomInset = maxOf(bottomBarPadding.calculateBottomPadding(), imeBottomDp)
    val combinedBottomPadding = effectiveBottomInset + 28.dp

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnOutsideTap(searchFocusController, focusManager)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = effectiveBottomInset)
            )
        },
        topBar = {
            LargeTopAppBar(
                title = { Text("Shopping List") },
                actions = {
                    if (uiState.hasAnyPlannedItems) {
                        IconButton(onClick = { showClearSelectionDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear shopping list"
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

        val cocktailHeaderItemCount = 4
        val isAlphabeticalOrder = uiState.searchQuery.isBlank() &&
            uiState.sortOrder == ShoppingSortOrder.ALPHABETICAL

        Box(modifier = Modifier.fillMaxSize()) {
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
                item(key = "shopping_summary") {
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
                                        text = when {
                                            !uiState.hasAnyPlannedItems ->
                                                "Plan your next bar run"
                                            uiState.totalItemsToBuy == 0 ->
                                                "Nothing new to buy!"
                                            uiState.totalItemsToBuy == 1 ->
                                                "1 ingredient to buy"
                                            else ->
                                                "${uiState.totalItemsToBuy} ingredients to buy"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = buildString {
                                            append("${uiState.onHandIngredientCount} in ${uiState.activeShelfName}")
                                            if (uiState.selectedCocktails.isNotEmpty()) {
                                                append(" • ${uiState.selectedCocktails.size} ")
                                                append(
                                                    if (uiState.selectedCocktails.size == 1) {
                                                        "cocktail"
                                                    } else {
                                                        "cocktails"
                                                    }
                                                )
                                            }
                                            if (uiState.manualIngredientIds.isNotEmpty()) {
                                                append(" • ${uiState.manualIngredientIds.size} ")
                                                append(
                                                    if (uiState.manualIngredientIds.size == 1) {
                                                        "custom item"
                                                    } else {
                                                        "custom items"
                                                    }
                                                )
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledTonalButton(onClick = onGoToMyBar) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Stock")
                                }
                            }
                        }
                    }
                }

                item(key = "mode_switcher") {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = activeTab == ShoppingSectionTab.PICK_COCKTAILS,
                            onClick = { activeTab = ShoppingSectionTab.PICK_COCKTAILS },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.LocalBar,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(
                                if (uiState.selectedCocktails.isNotEmpty()) {
                                    "Cocktails (${uiState.selectedCocktails.size})"
                                } else {
                                    "Cocktails"
                                }
                            )
                        }
                        SegmentedButton(
                            selected = activeTab == ShoppingSectionTab.SHOPPING_LIST,
                            onClick = { activeTab = ShoppingSectionTab.SHOPPING_LIST },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingCart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text("To Buy (${uiState.totalItemsToBuy})")
                        }
                    }
                }

                if (activeTab == ShoppingSectionTab.PICK_COCKTAILS) {
                    item(key = "cocktail_search") {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnFocus()
                                .outsideTapFocusTarget(searchFocusController),
                            placeholder = { Text("Search cocktails to make...") },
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

                    item(key = "cocktail_filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "filter_favorites") {
                                FilterChip(
                                    selected = uiState.favoritesOnly,
                                    onClick = viewModel::onToggleFavoritesOnly,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (uiState.favoritesOnly) {
                                                Icons.Rounded.Favorite
                                            } else {
                                                Icons.Rounded.FavoriteBorder
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Favorites") }
                                )
                            }

                            item(key = "sort_menu_chip") {
                                Box {
                                    FilterChip(
                                        selected = uiState.sortOrder != ShoppingSortOrder.ALPHABETICAL,
                                        onClick = { sortMenuExpanded = true },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.SwapVert,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Sort: ${uiState.sortOrder.label}") },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDropDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false }
                                    ) {
                                        ShoppingSortOrder.entries.forEach { order ->
                                            DropdownMenuItem(
                                                text = { Text(order.label) },
                                                trailingIcon = if (uiState.sortOrder == order) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    viewModel.onSortOrderChange(order)
                                                    sortMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "missing_menu_chip") {
                                Box {
                                    val maxMissing = uiState.maxMissingIngredients
                                    val isFiltered = maxMissing != null
                                    FilterChip(
                                        selected = isFiltered,
                                        onClick = { missingMenuExpanded = true },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                when (maxMissing) {
                                                    null -> "Needed"
                                                    0 -> "Needed: 0"
                                                    else -> "Needed: ≤ $maxMissing"
                                                }
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDropDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    )
                                    DropdownMenu(
                                        expanded = missingMenuExpanded,
                                        onDismissRequest = { missingMenuExpanded = false }
                                    ) {
                                        NeededFilterMenuContent(
                                            maxMissing = maxMissing,
                                            onIncrement = viewModel::incrementMaxMissingIngredients,
                                            onDecrement = viewModel::decrementMaxMissingIngredients,
                                            onValueChange = viewModel::onMaxMissingIngredientsChange,
                                            onDone = { missingMenuExpanded = false }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.cocktailItems.isEmpty()) {
                        item(key = "empty_cocktail_picker") {
                            val isCatalogEmpty = uiState.totalCocktailCount == 0
                            EmptyStateCard(
                                icon = if (isCatalogEmpty) Icons.Rounded.LocalBar else Icons.Rounded.SearchOff,
                                title = if (isCatalogEmpty) "No recipes yet" else "No matching cocktails",
                                subtitle = if (isCatalogEmpty) {
                                    "Add cocktail recipes to plan which ingredients you need to pick up."
                                } else {
                                    "Try clearing your search or adjusting the filters."
                                },
                                actionLabel = if (isCatalogEmpty) {
                                    if (onCreateRecipeClick != null) "Add Recipe" else null
                                } else {
                                    "Reset Filters"
                                },
                                onActionClick = if (isCatalogEmpty) {
                                    onCreateRecipeClick
                                } else {
                                    viewModel::resetCocktailFilters
                                }
                            )
                        }
                    } else {
                        items(
                            items = uiState.cocktailItems,
                            key = { "shop_cocktail_${it.cocktail.id}" }
                        ) { item ->
                            SelectableShoppingCocktailCard(
                                item = item,
                                hasAnySelected = uiState.hasAnyPlannedItems,
                                showPhoto = showPhotosInLists,
                                modifier = Modifier.animateItem(),
                                onToggleSelect = {
                                    if (!item.isSelected && item.alreadyMakeable) {
                                        popupNonce += 1
                                        selectionPopup = SelectionPopupState(
                                            cocktailId = null,
                                            message = "You already have all the ingredients",
                                            wasSelected = false,
                                            isAlreadyOwnedNotice = true,
                                            nonce = popupNonce
                                        )
                                    } else {
                                        val nowSelected = viewModel.toggleCocktailSelected(item.cocktail.id)
                                        popupNonce += 1
                                        val msg = if (nowSelected) {
                                            if (uiState.searchQuery.isBlank()) {
                                                "Selected ${item.cocktail.name} • Moved to top"
                                            } else {
                                                "Selected ${item.cocktail.name}"
                                            }
                                        } else {
                                            "Removed ${item.cocktail.name} from list"
                                        }
                                        selectionPopup = SelectionPopupState(
                                            cocktailId = item.cocktail.id,
                                            message = msg,
                                            wasSelected = nowSelected,
                                            isAlreadyOwnedNotice = false,
                                            nonce = popupNonce
                                        )
                                    }
                                },
                                onOpenRecipe = { onCocktailClick(item.cocktail.id) }
                            )
                        }
                    }
                } else {
                    // Shopping List (To Buy) tab
                    item(key = "add_specific_ingredient_action") {
                        FilledTonalButton(
                            onClick = { showAddIngredientSheet = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add Specific Ingredient")
                        }
                    }

                    item(key = "optional_toggle") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Include optional garnishes",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Show optional items not yet in ${uiState.activeShelfName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.includeOptional,
                                    onCheckedChange = viewModel::onIncludeOptionalChange
                                )
                            }
                        }
                    }

                    if (uiState.selectedCocktails.isNotEmpty()) {
                        item(key = "selected_cocktails_chips") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Selected cocktails",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    uiState.selectedCocktails.forEach { cocktail ->
                                        InputChip(
                                            selected = true,
                                            onClick = { viewModel.toggleCocktailSelected(cocktail.id) },
                                            label = { Text(cocktail.name) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove ${cocktail.name}",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when {
                        !uiState.hasAnyPlannedItems -> {
                            item(key = "empty_no_selection") {
                                Spacer(modifier = Modifier.height(6.dp))
                                EmptyStateCard(
                                    icon = Icons.Rounded.ShoppingCart,
                                    title = "Build your shopping list",
                                    subtitle = "Select cocktails you want to make or tap \"Add Specific Ingredient\" above to add individual bottles and mixers.",
                                    actionLabel = "Browse Cocktails",
                                    onActionClick = { activeTab = ShoppingSectionTab.PICK_COCKTAILS }
                                )
                            }
                        }
                        uiState.shoppingGroups.isEmpty() -> {
                            item(key = "empty_all_owned") {
                                Spacer(modifier = Modifier.height(6.dp))
                                EmptyStateCard(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "You already have everything!",
                                    subtitle = "All required ingredients for your selected cocktails are already stocked in ${uiState.activeShelfName}.",
                                    actionLabel = "Go to Can Make",
                                    onActionClick = onGoToCanMake
                                )
                            }
                        }
                        else -> {
                            item(key = "add_checked_to_bar_button") {
                                val targetShelfName = uiState.activeShelfName
                                Button(
                                    onClick = {
                                        viewModel.addCheckedItemsToMyBar { addedCount ->
                                            coroutineScope.launch {
                                                val itemWord = if (addedCount == 1) "ingredient" else "ingredients"
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    "Added $addedCount $itemWord to $targetShelfName"
                                                )
                                            }
                                        }
                                    },
                                    enabled = uiState.checkedItemsCount > 0,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        when (val count = uiState.checkedItemsCount) {
                                            0 -> "Add Checked to $targetShelfName"
                                            1 -> "Add 1 Checked Item to $targetShelfName"
                                            else -> "Add $count Checked Items to $targetShelfName"
                                        }
                                    )
                                }
                            }

                            items(
                                items = uiState.shoppingGroups,
                                key = { "shop_group_${it.category.name}" }
                            ) { group ->
                                val checkedInGroup = group.items.count { it.isChecked }
                                val remainingInGroup = group.items.size - checkedInGroup

                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(vertical = 14.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = group.category.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (checkedInGroup > 0) {
                                                    "$remainingInGroup left • $checkedInGroup checked"
                                                } else {
                                                    "${group.items.size} to buy"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (remainingInGroup > 0) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.secondary
                                                }
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))

                                        group.items.forEachIndexed { index, item ->
                                            val subtitle = when {
                                                item.isManual && item.neededForCocktails.isNotEmpty() ->
                                                    "Added manually • For ${item.neededForCocktails.joinToString(", ")}"
                                                item.isManual ->
                                                    "Added manually"
                                                else ->
                                                    "For ${item.neededForCocktails.joinToString(", ")}"
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.toggleItemChecked(item.ingredient.id)
                                                    }
                                                    .padding(
                                                        start = 10.dp,
                                                        end = if (item.isManual) 6.dp else 14.dp,
                                                        top = 6.dp,
                                                        bottom = 6.dp
                                                    ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = item.isChecked,
                                                    onCheckedChange = {
                                                        viewModel.toggleItemChecked(item.ingredient.id)
                                                    }
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = item.ingredient.name,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            textDecoration = if (item.isChecked) {
                                                                TextDecoration.LineThrough
                                                            } else {
                                                                TextDecoration.None
                                                            },
                                                            color = if (item.isChecked) {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            },
                                                            modifier = Modifier.weight(1f, fill = false),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (item.isAlreadyOnHand) {
                                                            ShoppingTagPill(
                                                                text = "In bar",
                                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                            )
                                                        }
                                                        if (item.isOptionalOnly) {
                                                            ShoppingTagPill(
                                                                text = "Optional",
                                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (item.isManual) {
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.removeManualIngredient(item.ingredient.id)
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Remove ${item.ingredient.name}",
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            if (index < group.items.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(horizontal = 18.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == ShoppingSectionTab.PICK_COCKTAILS) {
                LazyListFastScroller(
                    listState = listState,
                    itemCount = uiState.cocktailItems.size,
                    headerItemCount = cocktailHeaderItemCount,
                    sectionLabelForItem = { index ->
                        val item = uiState.cocktailItems.getOrNull(index) ?: return@LazyListFastScroller ""
                        if (index < uiState.pinnedSelectedCount) {
                            "✓"
                        } else {
                            when {
                                isAlphabeticalOrder -> fastScrollSectionLabel(item.cocktail.name)
                                uiState.searchQuery.isNotBlank() -> ""
                                uiState.sortOrder == ShoppingSortOrder.FAVORITES_FIRST ->
                                    if (item.cocktail.isFavorite) "♥" else fastScrollSectionLabel(item.cocktail.name)
                                uiState.sortOrder == ShoppingSortOrder.FEWEST_MISSING ||
                                    uiState.sortOrder == ShoppingSortOrder.MOST_MISSING ->
                                    "${item.missingIngredients.size}"
                                else -> ""
                            }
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

            // Auto-dismissing selection feedback popup
            AnimatedVisibility(
                visible = selectionPopup != null,
                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = effectiveBottomInset + 14.dp
                    )
            ) {
                selectionPopup?.let { popup ->
                    val targetCocktailId = popup.cocktailId
                    val canJumpToItem = targetCocktailId != null &&
                        uiState.cocktailItems.any { it.cocktail.id == targetCocktailId }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (canJumpToItem) {
                                        Modifier.clickable {
                                            val itemIndex = uiState.cocktailItems.indexOfFirst {
                                                it.cocktail.id == targetCocktailId
                                            }
                                            if (itemIndex >= 0) {
                                                focusManager.clearFocus()
                                                val switchedTab =
                                                    activeTab != ShoppingSectionTab.PICK_COCKTAILS
                                                if (switchedTab) {
                                                    activeTab = ShoppingSectionTab.PICK_COCKTAILS
                                                }
                                                val targetListIndex =
                                                    cocktailHeaderItemCount + itemIndex
                                                coroutineScope.launch {
                                                    if (switchedTab) {
                                                        withFrameNanos { }
                                                    }
                                                    listState.animateScrollToItem(targetListIndex)
                                                }
                                            }
                                            selectionPopup = null
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(
                                    start = 14.dp,
                                    end = if (popup.cocktailId != null) 6.dp else 14.dp,
                                    top = if (popup.cocktailId != null) 6.dp else 12.dp,
                                    bottom = if (popup.cocktailId != null) 6.dp else 12.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    popup.isAlreadyOwnedNotice -> Icons.Rounded.AutoAwesome
                                    popup.wasSelected -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inversePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = popup.message,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            popup.cocktailId?.let { idToUndo ->
                                TextButton(
                                    onClick = {
                                        viewModel.toggleCocktailSelected(idToUndo)
                                        selectionPopup = null
                                    }
                                ) {
                                    Text(
                                        text = "Undo",
                                        color = MaterialTheme.colorScheme.inversePrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddIngredientSheet) {
        AddShoppingIngredientBottomSheet(
            allIngredients = uiState.allIngredients,
            manualIngredientIds = uiState.manualIngredientIds,
            plannedIngredientIds = uiState.shoppingGroups
                .flatMap { it.items }
                .map { it.ingredient.id }
                .toSet(),
            onToggleManual = viewModel::toggleManualIngredient,
            onCreateAndAdd = { name, category ->
                viewModel.createAndAddManualIngredient(name, category) { addedName ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Added $addedName to shopping list")
                    }
                }
            },
            onDismiss = { showAddIngredientSheet = false }
        )
    }

    if (showClearSelectionDialog) {
        val parts = buildList {
            if (uiState.selectedCocktails.isNotEmpty()) {
                val n = uiState.selectedCocktails.size
                add("$n planned ${if (n == 1) "cocktail" else "cocktails"}")
            }
            if (uiState.manualIngredientIds.isNotEmpty()) {
                val n = uiState.manualIngredientIds.size
                add("$n custom ${if (n == 1) "ingredient" else "ingredients"}")
            }
        }.joinToString(" and ")

        AlertDialog(
            onDismissRequest = { showClearSelectionDialog = false },
            title = { Text("Clear shopping list?") },
            text = {
                Text(
                    if (uiState.shelfCount > 1) {
                        "This will clear $parts for \"${uiState.activeShelfName}\"."
                    } else {
                        "This will clear $parts from your shopping list."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearSelectedCocktails()
                        showClearSelectionDialog = false
                    }
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSelectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NeededFilterMenuContent(
    maxMissing: Int?,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onValueChange: (Int?) -> Unit,
    onDone: () -> Unit
) {
    var inputText by remember(maxMissing) {
        mutableStateOf(maxMissing?.toString().orEmpty())
    }

    Column(
        modifier = Modifier
            .width(248.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Ingredients needed",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Show cocktails needing this many or fewer",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            FilledTonalIconButton(
                onClick = onDecrement,
                enabled = maxMissing != null
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease max ingredients needed"
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { raw ->
                    val digitsOnly = raw.filter { it.isDigit() }.take(2)
                    inputText = digitsOnly
                    onValueChange(digitsOnly.toIntOrNull())
                },
                placeholder = {
                    Text(
                        text = "Any",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    textAlign = TextAlign.Center
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.width(84.dp)
            )

            FilledTonalIconButton(onClick = onIncrement) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase max ingredients needed"
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { onValueChange(null) },
                enabled = maxMissing != null
            ) {
                Text("Clear")
            }
            Button(
                onClick = onDone,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun ShoppingTagPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddShoppingIngredientBottomSheet(
    allIngredients: List<Ingredient>,
    manualIngredientIds: Set<Long>,
    plannedIngredientIds: Set<Long>,
    onToggleManual: (Long) -> Boolean,
    onCreateAndAdd: (String, IngredientCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf<IngredientCategory?>(null) }
    var createCategory by rememberSaveable { mutableStateOf(IngredientCategory.JUICES_MIXERS) }

    val trimmedQuery = searchQuery.trim()
    val normalizedQuery = remember(trimmedQuery) { normalizeIngredientName(trimmedQuery) }
    val hasExactIngredient = remember(allIngredients, normalizedQuery) {
        normalizedQuery.isNotEmpty() && allIngredients.any {
            normalizeIngredientName(it.name) == normalizedQuery
        }
    }

    val filteredIngredients = remember(allIngredients, searchQuery, selectedCategoryFilter) {
        val scoped = if (selectedCategoryFilter == null) {
            allIngredients
        } else {
            allIngredients.filter { it.category == selectedCategoryFilter }
        }
        if (searchQuery.isBlank()) {
            scoped.sortedWith(
                compareByDescending<Ingredient> { it.id in manualIngredientIds }
                    .thenBy { it.name.lowercase() }
            )
        } else {
            scoped.mapNotNull { ingredient ->
                val score = CocktailSearchEngine.evaluateIngredient(ingredient, searchQuery)
                    ?: return@mapNotNull null
                ingredient to score
            }
                .sortedWith(
                    compareBy<Pair<Ingredient, Int>> { it.second }
                        .thenBy { it.first.name.lowercase() }
                )
                .map { it.first }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Add Ingredients",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Tap items to add or restock on your shopping list",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(),
                placeholder = { Text("Search or create an ingredient...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(16.dp)
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "cat_all") {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("All") }
                    )
                }
                items(IngredientCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategoryFilter == category,
                        onClick = {
                            selectedCategoryFilter = if (selectedCategoryFilter == category) {
                                null
                            } else {
                                category
                            }
                        },
                        label = { Text(category.displayName) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 160.dp, max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (trimmedQuery.isNotEmpty() && !hasExactIngredient) {
                    item(key = "create_new_ingredient") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Add \"$trimmedQuery\" as new ingredient",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val chosenCategory = selectedCategoryFilter ?: createCategory
                                            onCreateAndAdd(trimmedQuery, chosenCategory)
                                            searchQuery = ""
                                            focusManager.clearFocus()
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add")
                                    }
                                }
                                if (selectedCategoryFilter == null) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(IngredientCategory.entries) { category ->
                                            FilterChip(
                                                selected = createCategory == category,
                                                onClick = { createCategory = category },
                                                label = { Text(category.displayName) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredIngredients.isEmpty() && trimmedQuery.isEmpty()) {
                    item(key = "no_ingredients_in_cat") {
                        Text(
                            text = "No ingredients in this category yet. Type a name above to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(
                        items = filteredIngredients,
                        key = { "pick_ing_${it.id}" }
                    ) { ingredient ->
                        val isManual = ingredient.id in manualIngredientIds
                        val isAlreadyInList = ingredient.id in plannedIngredientIds
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isManual) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = if (isManual) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleManual(ingredient.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ingredient.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (ingredient.isOnHand) {
                                            ShoppingTagPill(
                                                text = "In bar",
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!isManual && isAlreadyInList) {
                                            ShoppingTagPill(
                                                text = "In list",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Text(
                                        text = ingredient.category.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isManual) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.Add
                                    },
                                    contentDescription = if (isManual) "Added" else "Add to list",
                                    tint = if (isManual) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done (${manualIngredientIds.size})")
            }
        }
    }
}

@Composable
private fun SelectableShoppingCocktailCard(
    item: ShoppingCocktailItem,
    hasAnySelected: Boolean,
    showPhoto: Boolean,
    onToggleSelect: () -> Unit,
    onOpenRecipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cocktail = item.cocktail
    val containerColor by animateColorAsState(
        targetValue = if (item.isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(220),
        label = "shopping_card_container"
    )
    val border = if (item.isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CocktailThumbnail(
                imageUri = cocktail.imageUri,
                glassware = cocktail.glassware,
                category = cocktail.category,
                iconColor = cocktail.resolvedIconColor,
                showPhoto = showPhoto,
                contentDescription = cocktail.name,
                size = 52.dp,
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = cocktail.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cocktail.isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorite",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                val statusText = when {
                    item.alreadyMakeable -> "Already have all ingredients"
                    item.isSelected -> {
                        val names = item.missingIngredients.joinToString(", ") { it.name }
                        "Needs: $names"
                    }
                    hasAnySelected && item.additionalMissingCount == 0 ->
                        "Covered by your current list"
                    hasAnySelected && item.additionalMissingCount < item.missingIngredients.size ->
                        "+${item.additionalMissingCount} more to buy (${item.missingIngredients.size} missing total)"
                    else -> {
                        val names = item.missingIngredients.joinToString(", ") { it.name }
                        "Needs ${item.missingIngredients.size}: $names"
                    }
                }
                val statusColor = when {
                    item.alreadyMakeable -> MaterialTheme.colorScheme.secondary
                    hasAnySelected && !item.isSelected && item.additionalMissingCount == 0 ->
                        MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.matchedIngredients.isNotEmpty()) {
                    Text(
                        text = "Contains: ${item.matchedIngredients.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(
                onClick = onOpenRecipe,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text("View", style = MaterialTheme.typography.labelMedium)
            }
            Icon(
                imageVector = if (item.isSelected) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.RadioButtonUnchecked
                },
                contentDescription = if (item.isSelected) "Selected" else "Not selected",
                tint = if (item.isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
