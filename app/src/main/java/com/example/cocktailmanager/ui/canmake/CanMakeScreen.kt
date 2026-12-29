package com.example.cocktailmanager.ui.canmake

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Liquor
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cocktailmanager.ui.components.ActiveShelfPill
import com.example.cocktailmanager.ui.components.CocktailCard
import com.example.cocktailmanager.ui.components.EmptyStateCard
import com.example.cocktailmanager.ui.components.LazyListFastScroller
import com.example.cocktailmanager.ui.components.fastScrollSectionLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanMakeScreen(
    viewModel: CanMakeViewModel,
    bottomBarPadding: PaddingValues,
    onCocktailClick: (Long) -> Unit,
    onGoToMyBar: () -> Unit,
    modifier: Modifier = Modifier,
    showPhotosInLists: Boolean = true,
    onCreateRecipeClick: (() -> Unit)? = null,
    onOpenShelfSwitcher: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    var isAlmostThereExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text("Can Make Now") },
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
        val (fastScrollHeaderCount, fastScrollLabels) = remember(
            uiState.totalCocktailCount,
            uiState.onHandIngredientCount,
            uiState.readyToMake,
            uiState.almostThere,
            isAlmostThereExpanded
        ) {
            when {
                uiState.totalCocktailCount == 0 || uiState.onHandIngredientCount == 0 ->
                    0 to emptyList()
                uiState.readyToMake.isNotEmpty() -> {
                    val labels = buildList {
                        uiState.readyToMake.forEach { add(fastScrollSectionLabel(it.cocktail.name)) }
                        if (uiState.almostThere.isNotEmpty() && isAlmostThereExpanded) {
                            add("")
                            uiState.almostThere.forEach { add(fastScrollSectionLabel(it.cocktail.name)) }
                        }
                    }
                    2 to labels
                }
                uiState.almostThere.isNotEmpty() && isAlmostThereExpanded ->
                    3 to uiState.almostThere.map { fastScrollSectionLabel(it.cocktail.name) }
                else ->
                    0 to emptyList()
            }
        }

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
            item(key = "summary_banner") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (uiState.readyToMake.isNotEmpty()) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (uiState.readyToMake.isNotEmpty()) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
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
                                    text = when (val count = uiState.readyToMake.size) {
                                        0 -> "No full matches yet"
                                        1 -> "1 cocktail ready to pour"
                                        else -> "$count cocktails ready to pour"
                                    },
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (uiState.onHandIngredientCount == 0) {
                                        "Select ingredients on hand in ${uiState.activeShelfName}."
                                    } else {
                                        "${uiState.onHandIngredientCount} of ${uiState.totalIngredientCount} ingredients selected"
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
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

            if (uiState.totalCocktailCount == 0) {
                item(key = "empty_recipes") {
                    Spacer(modifier = Modifier.height(8.dp))
                    EmptyStateCard(
                        icon = Icons.Rounded.LocalBar,
                        title = "No recipes yet",
                        subtitle = "Add your first cocktail recipe to see what you can pour from ${uiState.activeShelfName}.",
                        actionLabel = if (onCreateRecipeClick != null) "Add Recipe" else null,
                        onActionClick = onCreateRecipeClick
                    )
                }
            } else if (uiState.onHandIngredientCount == 0) {
                item(key = "empty_bar") {
                    Spacer(modifier = Modifier.height(8.dp))
                    EmptyStateCard(
                        icon = Icons.Rounded.Liquor,
                        title = "Stock ${uiState.activeShelfName}",
                        subtitle = "Pick the spirits, mixers, syrups, and garnishes you have on hand and we'll immediately surface every cocktail you can make.",
                        actionLabel = "Select Ingredients",
                        onActionClick = onGoToMyBar
                    )
                }
            } else {
                if (uiState.readyToMake.isNotEmpty()) {
                    item(key = "ready_header") {
                        SectionTitle(
                            title = "Ready to Make",
                            subtitle = "You have every required ingredient",
                            count = uiState.readyToMake.size
                        )
                    }
                    items(
                        items = uiState.readyToMake,
                        key = { "ready_${it.cocktail.id}" }
                    ) { match ->
                        CocktailCard(
                            match = match,
                            showMatchStatus = true,
                            showPhoto = showPhotosInLists,
                            onClick = { onCocktailClick(match.cocktail.id) },
                            onToggleFavorite = {
                                viewModel.toggleFavorite(
                                    match.cocktail.id,
                                    match.cocktail.isFavorite
                                )
                            }
                        )
                    }
                } else {
                    item(key = "no_ready_yet") {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Almost there!",
                            subtitle = "None of your recipes have 100% of their ingredients selected yet. Expand 'Almost There' below or add a couple more staples.",
                            actionLabel = "Update My Bar",
                            onActionClick = onGoToMyBar
                        )
                    }
                }

                if (uiState.almostThere.isNotEmpty()) {
                    item(key = "almost_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        CollapsibleSectionHeader(
                            title = "Almost There",
                            subtitle = "Just 1 or 2 ingredients away",
                            count = uiState.almostThere.size,
                            expanded = isAlmostThereExpanded,
                            onToggle = { isAlmostThereExpanded = !isAlmostThereExpanded }
                        )
                    }
                    if (isAlmostThereExpanded) {
                        items(
                            items = uiState.almostThere,
                            key = { "almost_${it.cocktail.id}" }
                        ) { match ->
                            CocktailCard(
                                match = match,
                                showMatchStatus = true,
                                showMissingList = true,
                                showPhoto = showPhotosInLists,
                                onClick = { onCocktailClick(match.cocktail.id) },
                                onToggleFavorite = {
                                    viewModel.toggleFavorite(
                                        match.cocktail.id,
                                        match.cocktail.isFavorite
                                    )
                                }
                            )
                        }
                    }
                }
            }
            }

            LazyListFastScroller(
                listState = listState,
                itemCount = fastScrollLabels.size,
                headerItemCount = fastScrollHeaderCount,
                sectionLabelForItem = { index ->
                    fastScrollLabels.getOrNull(index).orEmpty()
                },
                topPadding = innerPadding.calculateTopPadding() + 8.dp,
                bottomPadding = combinedBottomPadding,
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
}

@Composable
private fun SectionTitle(
    title: String,
    subtitle: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    subtitle: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (expanded) subtitle else "$subtitle • Tap to show",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
