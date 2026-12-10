package com.example.cocktailmanager.ui.explore

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailSearchEngine
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailCard
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.LazyListFastScroller
import com.example.cocktailmanager.ui.components.categoryAccentColor
import com.example.cocktailmanager.ui.components.clearFocusOnOutsideTap
import com.example.cocktailmanager.ui.components.fastScrollSectionLabel
import com.example.cocktailmanager.ui.components.outsideTapFocusTarget
import com.example.cocktailmanager.ui.components.rememberOutsideTapFocusController

private enum class ExploreFilterTab(val label: String) {
    MAIN_SPIRIT("Main Spirit"),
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
    onOpenShelfSwitcher: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val searchFocusController = rememberOutsideTapFocusController()
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val ingredientsById = remember(uiState.availableIngredients) {
        uiState.availableIngredients.associateBy { it.id }
    }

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
        val headerItemCount = 3 +
            (if (uiState.shelfCount > 1) 1 else 0) +
            (if (uiState.hasActiveFilters) 1 else 0)
        val isAlphabeticalOrder = uiState.searchQuery.isBlank()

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
                    placeholder = { Text("Search name, spirit, or ingredient") },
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
                    item(key = "scope_all") {
                        FilterChip(
                            selected = uiState.selectedScope == ExploreScope.ALL,
                            onClick = { viewModel.onScopeSelected(ExploreScope.ALL) },
                            label = { Text("All") }
                        )
                    }
                    item(key = "scope_can_make") {
                        FilterChip(
                            selected = uiState.selectedScope == ExploreScope.CAN_MAKE,
                            onClick = { viewModel.onScopeSelected(ExploreScope.CAN_MAKE) },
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
                    item(key = "scope_favorites") {
                        FilterChip(
                            selected = uiState.selectedScope == ExploreScope.FAVORITES,
                            onClick = { viewModel.onScopeSelected(ExploreScope.FAVORITES) },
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
                    val selectedStyles = uiState.availableStyles.filter { it in uiState.filters.styles }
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
                                onClick = { viewModel.onToggleStyleFilter(style) },
                                label = { Text(style.displayName) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${style.displayName} filter",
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
                                "Try clearing your search or adjusting your main spirit, style, or ingredient filters."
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
                    CocktailCard(
                        match = match,
                        showMatchStatus = uiState.onHandIngredientCount > 0,
                        showPhoto = showPhotosInLists,
                        matchedIngredients = uiState.matchedIngredientsByCocktailId[match.cocktail.id].orEmpty(),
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
            onToggleStyle = viewModel::onToggleStyleFilter,
            onToggleIngredient = viewModel::onToggleIngredientFilter,
            onClearFilters = viewModel::clearFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExploreFilterBottomSheet(
    filters: ExploreFilters,
    availableSpirits: List<String>,
    availableStyles: List<CocktailCategory>,
    availableIngredients: List<Ingredient>,
    matchingCount: Int,
    onToggleSpirit: (String) -> Unit,
    onToggleStyle: (CocktailCategory) -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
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
                    .height(320.dp)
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
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text("Search main spirits...") },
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
                                                    contentDescription = "Clear spirit search"
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp)
                                )
                            }

                            if (filteredSpirits.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No matching spirits",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState())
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
                                .verticalScroll(rememberScrollState()),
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
                                    val selected = style in filters.styles
                                    val accent = categoryAccentColor(style)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToggleStyle(style) },
                                        label = { Text(style.displayName) },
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
                                modifier = Modifier.fillMaxWidth(),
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
