package com.example.cocktailmanager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp

private data class AppTipItem(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val section: String
)

private val AppTips = listOf(
    AppTipItem(
        icon = Icons.Rounded.Highlight,
        title = "Highlight missing ingredients on a recipe",
        body = "Tap the \"X/Y on hand\" badge at the top of any cocktail recipe to highlight the ingredients you don't have in red. You can also check off ingredients as you make a drink without changing your bar stock.",
        section = "Recipes"
    ),
    AppTipItem(
        icon = Icons.Rounded.Inventory2,
        title = "Create and switch between multiple bars",
        body = "Tap the active bar pill (like \"My Bar\") at the top of Explore, Can Make, Shop, or My Bar to add a new bar (such as Home, Cabin, or Party), copy stock from an existing bar, rename, or switch anytime.",
        section = "Bars & Stock"
    ),
    AppTipItem(
        icon = Icons.Rounded.PushPin,
        title = "Set your default Explore view",
        body = "Long-press \"Can Make\", \"Favorites\", or \"All\" on the Explore screen to set that view as the default whenever you open the app.",
        section = "Explore"
    ),
    AppTipItem(
        icon = Icons.Rounded.Checklist,
        title = "Bulk-select recipes to favorite, share, or delete",
        body = "Long-press any cocktail card on Explore to enter multi-select mode, then select multiple recipes to like/unlike, share together as text or JSON, or delete at once.",
        section = "Explore"
    ),
    AppTipItem(
        icon = Icons.Rounded.ShoppingCart,
        title = "Mix cocktail planning with regular shopping items",
        body = "Select cocktails in Shop to auto-build your buy list, and tap \"Add Specific Ingredient\" on the To Buy tab to add individual bottles, mixers, or restock items. Check off items as you shop and tap \"Add Checked\" to stock your active bar.",
        section = "Shopping"
    ),
    AppTipItem(
        icon = Icons.Rounded.Tune,
        title = "Filter Shop by ingredients needed & fast scroll",
        body = "Tap the \"Needed\" chip in Shop and use +, −, or type a number (for example, 3) to see cocktails needing that many ingredients or fewer. Drag the right-edge scroll handle in Explore, Can Make, or Shop to jump alphabetically.",
        section = "Shopping"
    ),
    AppTipItem(
        icon = Icons.Rounded.Palette,
        title = "Use multiple styles & manage custom styles",
        body = "In the recipe editor, select one or more styles (or leave styles blank) and tap \"+ New Style\" or \"Manage\" to create, edit, or delete custom styles with their own default glassware colors. You can also manage styles anytime from Settings.",
        section = "Recipes"
    ),
    AppTipItem(
        icon = Icons.Rounded.AutoAwesome,
        title = "Merge duplicate ingredients in My Bar",
        body = "Tap the edit icon on any ingredient in My Bar to rename it, move its category, or merge duplicates (such as \"Fresh Lime Juice\" into \"Lime Juice\") across all recipes and bars automatically.",
        section = "Bars & Stock"
    ),
    AppTipItem(
        icon = Icons.Rounded.ImportExport,
        title = "Back up your bars or share recipes",
        body = "Tap the backup icon in Explore to export a full backup (recipes, custom styles, custom photos, and all bars), or share recipes with friends as readable text or importable JSON files.",
        section = "Backup & Sharing"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            LargeTopAppBar(
                title = { Text("Tips & Tricks") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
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
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "tips_intro") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Get more out of Cocktail Manager",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Shortcuts and handy features across recipes, bars, and shopping.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            items(
                items = AppTips,
                key = { it.title }
            ) { tip ->
                TipCard(tip = tip)
            }
        }
    }
}

@Composable
private fun TipCard(tip: AppTipItem) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = tip.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tip.section.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tip.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tip.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
