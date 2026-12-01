package com.example.cocktailmanager.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.cocktailmanager.data.repository.CocktailRepository
import com.example.cocktailmanager.ui.canmake.CanMakeScreen
import com.example.cocktailmanager.ui.canmake.CanMakeViewModel
import com.example.cocktailmanager.ui.detail.CocktailDetailScreen
import com.example.cocktailmanager.ui.detail.CocktailDetailViewModel
import com.example.cocktailmanager.ui.editor.RecipeEditorScreen
import com.example.cocktailmanager.ui.editor.RecipeEditorViewModel
import com.example.cocktailmanager.ui.explore.ExploreScreen
import com.example.cocktailmanager.ui.explore.ExploreViewModel
import com.example.cocktailmanager.ui.mybar.MyBarScreen
import com.example.cocktailmanager.ui.mybar.MyBarViewModel
import com.example.cocktailmanager.ui.shopping.ShoppingPreferences
import com.example.cocktailmanager.ui.shopping.ShoppingScreen
import com.example.cocktailmanager.ui.shopping.ShoppingViewModel

private enum class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE(
        route = "explore",
        label = "Explore",
        selectedIcon = Icons.Rounded.LocalBar,
        unselectedIcon = Icons.Outlined.LocalBar
    ),
    CAN_MAKE(
        route = "can_make",
        label = "Can Make",
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    ),
    SHOP(
        route = "shopping",
        label = "Shop",
        selectedIcon = Icons.Rounded.ShoppingCart,
        unselectedIcon = Icons.Outlined.ShoppingCart
    ),
    MY_BAR(
        route = "my_bar",
        label = "My Bar",
        selectedIcon = Icons.Rounded.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2
    )
}

private object Routes {
    const val DETAIL = "detail/{cocktailId}"
    const val EDITOR = "editor?cocktailId={cocktailId}"

    fun detail(cocktailId: Long) = "detail/$cocktailId"
    fun editor(cocktailId: Long? = null) =
        if (cocktailId == null) "editor" else "editor?cocktailId=$cocktailId"
}

@Composable
fun CocktailApp(
    repository: CocktailRepository,
    shoppingPreferences: ShoppingPreferences? = null,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val topLevelRoutes = TopLevelTab.entries.map { it.route }.toSet()
    val currentRoute = currentDestination?.route
    val showBottomBar = currentRoute in topLevelRoutes
    val showCreateFab = currentRoute == TopLevelTab.EXPLORE.route ||
        currentRoute == TopLevelTab.CAN_MAKE.route

    fun navigateToTab(tab: TopLevelTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == tab.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showCreateFab) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(Routes.editor()) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null
                        )
                    },
                    text = { Text("New Recipe") }
                )
            }
        }
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelTab.EXPLORE.route
        ) {
            composable(TopLevelTab.EXPLORE.route) {
                val vm: ExploreViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { ExploreViewModel(repository) }
                    }
                )
                ExploreScreen(
                    viewModel = vm,
                    bottomBarPadding = PaddingValues(bottom = outerPadding.calculateBottomPadding()),
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onCocktailClick = { id -> navController.navigate(Routes.detail(id)) },
                    onCreateRecipeClick = { navController.navigate(Routes.editor()) }
                )
            }

            composable(TopLevelTab.CAN_MAKE.route) {
                val vm: CanMakeViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { CanMakeViewModel(repository) }
                    }
                )
                CanMakeScreen(
                    viewModel = vm,
                    bottomBarPadding = PaddingValues(bottom = outerPadding.calculateBottomPadding()),
                    onCocktailClick = { id -> navController.navigate(Routes.detail(id)) },
                    onGoToMyBar = { navigateToTab(TopLevelTab.MY_BAR) }
                )
            }

            composable(TopLevelTab.SHOP.route) {
                val vm: ShoppingViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { ShoppingViewModel(repository, shoppingPreferences) }
                    }
                )
                ShoppingScreen(
                    viewModel = vm,
                    bottomBarPadding = PaddingValues(bottom = outerPadding.calculateBottomPadding()),
                    onCocktailClick = { id -> navController.navigate(Routes.detail(id)) },
                    onGoToMyBar = { navigateToTab(TopLevelTab.MY_BAR) },
                    onGoToCanMake = { navigateToTab(TopLevelTab.CAN_MAKE) }
                )
            }

            composable(TopLevelTab.MY_BAR.route) {
                val vm: MyBarViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { MyBarViewModel(repository) }
                    }
                )
                MyBarScreen(
                    viewModel = vm,
                    bottomBarPadding = PaddingValues(bottom = outerPadding.calculateBottomPadding()),
                    onGoToCanMake = { navigateToTab(TopLevelTab.CAN_MAKE) }
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("cocktailId") { type = NavType.LongType })
            ) { entry ->
                val cocktailId = entry.arguments?.getLong("cocktailId") ?: return@composable
                val vm: CocktailDetailViewModel = viewModel(
                    key = "detail_$cocktailId",
                    factory = viewModelFactory {
                        initializer { CocktailDetailViewModel(cocktailId, repository) }
                    }
                )
                CocktailDetailScreen(
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() },
                    onEditClick = { id -> navController.navigate(Routes.editor(id)) }
                )
            }

            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("cocktailId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val rawId = entry.arguments?.getLong("cocktailId") ?: -1L
                val editId = if (rawId > 0L) rawId else null
                val vm: RecipeEditorViewModel = viewModel(
                    key = "editor_${editId ?: "new"}",
                    factory = viewModelFactory {
                        initializer { RecipeEditorViewModel(editId, repository) }
                    }
                )
                RecipeEditorScreen(
                    viewModel = vm,
                    onNavigateBack = { navController.popBackStack() },
                    onSaved = { savedId ->
                        if (editId == null) {
                            navController.navigate(Routes.detail(savedId)) {
                                popUpTo(Routes.EDITOR) { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                )
            }
        }
    }
}
