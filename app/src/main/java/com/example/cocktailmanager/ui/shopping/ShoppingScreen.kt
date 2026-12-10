package com.example.cocktailmanager.ui.shopping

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailThumbnail
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController
import kotlinx.coroutines.launch

private enum class ShoppingSectionTab {
    PICK_COCKTAILS,
    SHOPPING_LIST
}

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

    var activeTab by rememberSaveable { mutableStateOf(ShoppingSectionTab.PICK_COCKTAILS) }
    var showClearSelectionDialog by rememberSaveable { mutableStateOf(false) }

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
                title = { Text("Shopping List") },
                actions = {
                    if (uiState.selectedCocktails.isNotEmpty()) {
                        IconButton(onClick = { showClearSelectionDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear selected cocktails"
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

        val combinedBottomPadding = bottomBarPadding.calculateBottomPadding() + 28.dp

        LazyColumn(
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
                                        uiState.selectedCocktails.isEmpty() ->
                                            "Plan your next bar run"
                                        uiState.totalItemsToBuy == 0 ->
                                            "Nothing new to buy!"
                                        uiState.totalItemsToBuy == 1 ->
                                            "1 new ingredient to buy"
                                        else ->
                                            "${uiState.totalItemsToBuy} new ingredients to buy"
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
                                                    "cocktail selected"
                                                } else {
                                                    "cocktails selected"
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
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
                        items(ShoppingCocktailFilter.entries) { filterOption ->
                            val label = if (filterOption == ShoppingCocktailFilter.SELECTED &&
                                uiState.selectedCocktails.isNotEmpty()
                            ) {
                                "${filterOption.label} (${uiState.selectedCocktails.size})"
                            } else {
                                filterOption.label
                            }
                            FilterChip(
                                selected = uiState.filter == filterOption,
                                onClick = { viewModel.onFilterChange(filterOption) },
                                label = { Text(label) }
                            )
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
                                "Try clearing your search or switching the filter."
                            },
                            actionLabel = if (isCatalogEmpty) {
                                if (onCreateRecipeClick != null) "Add Recipe" else null
                            } else {
                                "Reset Filters"
                            },
                            onActionClick = if (isCatalogEmpty) {
                                onCreateRecipeClick
                            } else {
                                {
                                    viewModel.onSearchQueryChange("")
                                    viewModel.onFilterChange(ShoppingCocktailFilter.ALL)
                                }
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
                            hasAnySelected = uiState.selectedCocktails.isNotEmpty(),
                            showPhoto = showPhotosInLists,
                            onToggleSelect = { viewModel.toggleCocktailSelected(item.cocktail.id) },
                            onOpenRecipe = { onCocktailClick(item.cocktail.id) }
                        )
                    }
                }
            } else {
                // Shopping List tab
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
                    uiState.selectedCocktails.isEmpty() -> {
                        item(key = "empty_no_selection") {
                            Spacer(modifier = Modifier.height(6.dp))
                            EmptyStateCard(
                                icon = Icons.Rounded.ShoppingCart,
                                title = "Pick cocktails to make",
                                subtitle = "Select the drinks you want to make and we'll list only the new ingredients you don't already have in ${uiState.activeShelfName}.",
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
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    viewModel.toggleItemChecked(item.ingredient.id)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                                        }
                                                    )
                                                    if (item.isOptionalOnly) {
                                                        Surface(
                                                            shape = RoundedCornerShape(50),
                                                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                                                        ) {
                                                            Text(
                                                                text = "Optional",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.padding(
                                                                    horizontal = 8.dp,
                                                                    vertical = 2.dp
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = "For ${item.neededForCocktails.joinToString(", ")}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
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
    }

    if (showClearSelectionDialog) {
        AlertDialog(
            onDismissRequest = { showClearSelectionDialog = false },
            title = { Text("Clear shopping list?") },
            text = {
                Text(
                    if (uiState.shelfCount > 1) {
                        "This will deselect all ${uiState.selectedCocktails.size} planned cocktails for \"${uiState.activeShelfName}\"."
                    } else {
                        "This will deselect all ${uiState.selectedCocktails.size} planned cocktails."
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
private fun SelectableShoppingCocktailCard(
    item: ShoppingCocktailItem,
    hasAnySelected: Boolean,
    showPhoto: Boolean,
    onToggleSelect: () -> Unit,
    onOpenRecipe: () -> Unit
) {
    val cocktail = item.cocktail
    val containerColor = if (item.isSelected) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (item.isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = border,
        modifier = Modifier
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
                iconColor = cocktail.iconColor,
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
