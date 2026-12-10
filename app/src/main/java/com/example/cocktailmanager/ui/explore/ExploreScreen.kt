package com.example.cocktailmanager.ui.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailCard
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: ExploreViewModel,
    bottomBarPadding: PaddingValues,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onOpenBackupClick: () -> Unit,
    onCocktailClick: (Long) -> Unit,
    onCreateRecipeClick: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenShelfSwitcher: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val focusManager = LocalFocusManager.current
    val searchFocusController = rememberOutsideTapFocusController()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clearFocusOnOutsideTap(searchFocusController, focusManager)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(text = "Cocktail Manager")
                },
                actions = {
                    IconButton(onClick = onOpenBackupClick) {
                        Icon(
                            imageVector = Icons.Rounded.ImportExport,
                            contentDescription = "Backup and import"
                        )
                    }
                    IconButton(onClick = onToggleDarkMode) {
                        Icon(
                            imageVector = if (isDarkMode) {
                                Icons.Rounded.LightMode
                            } else {
                                Icons.Rounded.DarkMode
                            },
                            contentDescription = if (isDarkMode) {
                                "Switch to light mode"
                            } else {
                                "Switch to dark mode"
                            }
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

        val combinedBottomPadding = bottomBarPadding.calculateBottomPadding() + 88.dp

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

            item(key = "filter_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedFilter == ExploreFilter.All,
                            onClick = { viewModel.onFilterSelected(ExploreFilter.All) },
                            label = { Text("All (${uiState.totalRecipeCount})") }
                        )
                    }
                    if (uiState.onHandIngredientCount > 0) {
                        item {
                            FilterChip(
                                selected = uiState.selectedFilter == ExploreFilter.ReadyToMake,
                                onClick = { viewModel.onFilterSelected(ExploreFilter.ReadyToMake) },
                                label = { Text("Can Make (${uiState.readyToMakeCount})") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = uiState.selectedFilter == ExploreFilter.Favorites,
                            onClick = { viewModel.onFilterSelected(ExploreFilter.Favorites) },
                            label = { Text("Favorites") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                    items(uiState.availableSpirits, key = { "spirit_$it" }) { spirit ->
                        val filter = ExploreFilter.Spirit(spirit)
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.onFilterSelected(filter) },
                            label = { Text(spirit) }
                        )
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
                        text = when (val f = uiState.selectedFilter) {
                            ExploreFilter.All -> "All Recipes"
                            ExploreFilter.Favorites -> "Favorite Recipes"
                            ExploreFilter.ReadyToMake -> "Ready With ${uiState.activeShelfName}"
                            is ExploreFilter.Spirit -> "${f.name} Cocktails"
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
                        uiState.selectedFilter != ExploreFilter.All
                    EmptyStateCard(
                        icon = if (hasFilters) Icons.Rounded.SearchOff else Icons.Rounded.LocalBar,
                        title = if (hasFilters) "No matching cocktails" else "No recipes yet",
                        subtitle = if (hasFilters) {
                            "Try clearing your search or choosing a different spirit filter."
                        } else {
                            "Create your first signature cocktail recipe to get started."
                        },
                        actionLabel = if (hasFilters) "Reset Filters" else "Add Recipe",
                        onActionClick = {
                            if (hasFilters) {
                                viewModel.onSearchQueryChange("")
                                viewModel.onFilterSelected(ExploreFilter.All)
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
                    CocktailCard(
                        match = match,
                        showMatchStatus = uiState.onHandIngredientCount > 0,
                        onClick = { onCocktailClick(match.cocktail.id) },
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
    }
}
