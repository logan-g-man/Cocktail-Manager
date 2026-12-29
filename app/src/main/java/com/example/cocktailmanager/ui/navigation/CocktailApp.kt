package com.example.cocktailmanager.ui.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.cocktailmanager.data.repository.ShelfOperationResult
import com.example.cocktailmanager.data.transfer.ShareFileHelper
import com.example.cocktailmanager.ui.canmake.CanMakeScreen
import com.example.cocktailmanager.ui.canmake.CanMakeViewModel
import com.example.cocktailmanager.ui.components.BarShelfSwitcherBottomSheet
import com.example.cocktailmanager.ui.components.CreateBarShelfDialog
import com.example.cocktailmanager.ui.components.DeleteBarShelfDialog
import com.example.cocktailmanager.ui.components.RenameBarShelfDialog
import com.example.cocktailmanager.ui.detail.CocktailDetailScreen
import com.example.cocktailmanager.ui.detail.CocktailDetailViewModel
import com.example.cocktailmanager.ui.editor.RecipeEditorScreen
import com.example.cocktailmanager.ui.editor.RecipeEditorViewModel
import com.example.cocktailmanager.ui.explore.ExploreScreen
import com.example.cocktailmanager.ui.explore.ExploreViewModel
import com.example.cocktailmanager.ui.mybar.MyBarScreen
import com.example.cocktailmanager.ui.mybar.MyBarViewModel
import com.example.cocktailmanager.ui.settings.CocktailImageDisplayMode
import com.example.cocktailmanager.ui.settings.ExplorePreferencesStore
import com.example.cocktailmanager.ui.settings.SettingsScreen
import com.example.cocktailmanager.ui.settings.TipsScreen
import com.example.cocktailmanager.ui.shelves.BarShelvesViewModel
import com.example.cocktailmanager.ui.shopping.ShoppingPreferences
import com.example.cocktailmanager.ui.shopping.ShoppingScreen
import com.example.cocktailmanager.ui.shopping.ShoppingViewModel
import com.example.cocktailmanager.ui.styles.ManageStylesBottomSheet
import com.example.cocktailmanager.ui.styles.ManageStylesViewModel
import com.example.cocktailmanager.ui.transfer.BackupAndImportBottomSheet
import com.example.cocktailmanager.ui.transfer.BackupTransferViewModel
import com.example.cocktailmanager.ui.transfer.ImportPreviewDialog
import com.example.cocktailmanager.ui.transfer.ImportStarterLibraryDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    const val SETTINGS = "settings"
    const val TIPS = "tips"

    fun detail(cocktailId: Long) = "detail/$cocktailId"
    fun editor(cocktailId: Long? = null) =
        if (cocktailId == null) "editor" else "editor?cocktailId=$cocktailId"
}

@Composable
fun CocktailApp(
    repository: CocktailRepository,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier,
    imageDisplayMode: CocktailImageDisplayMode = CocktailImageDisplayMode.DEFAULT,
    onSelectImageDisplayMode: (CocktailImageDisplayMode) -> Unit = {},
    explorePreferences: ExplorePreferencesStore? = null,
    shoppingPreferences: ShoppingPreferences? = null,
    incomingImportUri: Uri? = null,
    onConsumeIncomingImportUri: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val transferViewModel: BackupTransferViewModel = viewModel(
        factory = viewModelFactory {
            initializer { BackupTransferViewModel(repository) }
        }
    )
    val transferState by transferViewModel.uiState.collectAsStateWithLifecycle()

    val shelvesViewModel: BarShelvesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { BarShelvesViewModel(repository) }
        }
    )
    val shelvesState by shelvesViewModel.uiState.collectAsStateWithLifecycle()

    val stylesViewModel: ManageStylesViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ManageStylesViewModel(repository) }
        }
    )
    val stylesState by stylesViewModel.uiState.collectAsStateWithLifecycle()

    var showBackupSheet by rememberSaveable { mutableStateOf(false) }
    var showManageStylesSheet by rememberSaveable { mutableStateOf(false) }
    var showStarterImportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingSaveBackupJson by remember { mutableStateOf<String?>(null) }

    var showShelfSwitcher by rememberSaveable { mutableStateOf(false) }
    var showCreateShelfDialog by rememberSaveable { mutableStateOf(false) }
    var duplicateSourceShelfId by rememberSaveable { mutableStateOf<Long?>(null) }
    var renamingShelfId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingShelfId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isExploreSelectionMode by rememberSaveable { mutableStateOf(false) }

    val shelvesById = remember(shelvesState.shelves) {
        shelvesState.shelves.associateBy { it.id }
    }
    val renamingShelf = renamingShelfId?.let { shelvesById[it] }
    val deletingShelf = deletingShelfId?.let { shelvesById[it] }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ShareFileHelper.JSON_MIME_TYPE)
    ) { destinationUri ->
        val jsonToWrite = pendingSaveBackupJson
        pendingSaveBackupJson = null
        if (destinationUri == null || jsonToWrite == null) return@rememberLauncherForActivityResult

        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                ShareFileHelper.writeTextToUri(context, destinationUri, jsonToWrite)
            }
            if (result.isSuccess) {
                transferViewModel.showFeedback("Backup saved")
            } else {
                transferViewModel.showFeedback(
                    result.exceptionOrNull()?.message ?: "Failed to save backup file."
                )
            }
        }
    }

    val openImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                ShareFileHelper.readTextFromUri(context, sourceUri)
            }
            transferViewModel.inspectIncomingJson(readResult)
        }
    }

    LaunchedEffect(incomingImportUri) {
        val uri = incomingImportUri ?: return@LaunchedEffect
        onConsumeIncomingImportUri()
        coroutineScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                ShareFileHelper.readTextFromUri(context, uri)
            }
            transferViewModel.inspectIncomingJson(readResult)
        }
    }

    LaunchedEffect(transferState.feedback) {
        val feedback = transferState.feedback ?: return@LaunchedEffect
        transferViewModel.dismissFeedback()
        coroutineScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = feedback.message,
                actionLabel = if (feedback.openCocktailId != null) "View" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && feedback.openCocktailId != null) {
                navController.navigate(Routes.detail(feedback.openCocktailId))
            }
        }
    }

    LaunchedEffect(shelvesState.statusMessage) {
        val message = shelvesState.statusMessage ?: return@LaunchedEffect
        shelvesViewModel.dismissStatusMessage()
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    LaunchedEffect(stylesState.statusMessage) {
        val message = stylesState.statusMessage ?: return@LaunchedEffect
        stylesViewModel.dismissStatusMessage()
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    val topLevelRoutes = TopLevelTab.entries.map { it.route }.toSet()
    val currentRoute = currentDestination?.route
    val showBottomBar = currentRoute in topLevelRoutes
    val showCreateFab = (currentRoute == TopLevelTab.EXPLORE.route && !isExploreSelectionMode) ||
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
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                        initializer { ExploreViewModel(repository, explorePreferences) }
                    }
                )
                ExploreScreen(
                    viewModel = vm,
                    bottomBarPadding = PaddingValues(bottom = outerPadding.calculateBottomPadding()),
                    onOpenBackupClick = { showBackupSheet = true },
                    showPhotosInLists = imageDisplayMode.showPhotosInLists,
                    onOpenDisplaySettingsClick = { navController.navigate(Routes.SETTINGS) },
                    onCocktailClick = { id -> navController.navigate(Routes.detail(id)) },
                    onCreateRecipeClick = { navController.navigate(Routes.editor()) },
                    onOpenShelfSwitcher = { showShelfSwitcher = true },
                    onSelectionModeChange = { isExploreSelectionMode = it },
                    onShowMessage = { message -> transferViewModel.showFeedback(message) }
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
                    onGoToMyBar = { navigateToTab(TopLevelTab.MY_BAR) },
                    showPhotosInLists = imageDisplayMode.showPhotosInLists,
                    onCreateRecipeClick = { navController.navigate(Routes.editor()) },
                    onOpenShelfSwitcher = { showShelfSwitcher = true }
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
                    onGoToCanMake = { navigateToTab(TopLevelTab.CAN_MAKE) },
                    showPhotosInLists = imageDisplayMode.showPhotosInLists,
                    onCreateRecipeClick = { navController.navigate(Routes.editor()) },
                    onOpenShelfSwitcher = { showShelfSwitcher = true }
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
                    onGoToCanMake = { navigateToTab(TopLevelTab.CAN_MAKE) },
                    onOpenShelfSwitcher = { showShelfSwitcher = true }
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
                    onEditClick = { id -> navController.navigate(Routes.editor(id)) },
                    showPhoto = imageDisplayMode.showPhotosInDetails,
                    onShareError = { message -> transferViewModel.showFeedback(message) }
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

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    imageDisplayMode = imageDisplayMode,
                    isDarkMode = isDarkMode,
                    onSelectImageDisplayMode = onSelectImageDisplayMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onOpenManageStylesClick = { showManageStylesSheet = true },
                    onOpenTipsClick = { navController.navigate(Routes.TIPS) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Routes.TIPS) {
                TipsScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }

    if (showShelfSwitcher) {
        BarShelfSwitcherBottomSheet(
            shelves = shelvesState.shelves,
            onDismiss = { showShelfSwitcher = false },
            onSelectShelf = shelvesViewModel::selectShelf,
            onRequestCreateShelf = {
                showShelfSwitcher = false
                duplicateSourceShelfId = null
                showCreateShelfDialog = true
            },
            onRequestDuplicateShelf = { shelf ->
                showShelfSwitcher = false
                duplicateSourceShelfId = shelf.id
                showCreateShelfDialog = true
            },
            onRequestRenameShelf = { shelf ->
                showShelfSwitcher = false
                renamingShelfId = shelf.id
            },
            onRequestDeleteShelf = { shelf ->
                showShelfSwitcher = false
                deletingShelfId = shelf.id
            }
        )
    }

    if (showCreateShelfDialog) {
        CreateBarShelfDialog(
            existingShelves = shelvesState.shelves,
            initialCopyFromShelfId = duplicateSourceShelfId,
            onDismiss = {
                showCreateShelfDialog = false
                duplicateSourceShelfId = null
            },
            onCreate = { name, copyFromShelfId, onError ->
                shelvesViewModel.createShelf(
                    name = name,
                    copyFromShelfId = copyFromShelfId
                ) { result ->
                    when (result) {
                        is ShelfOperationResult.Success -> {
                            showCreateShelfDialog = false
                            duplicateSourceShelfId = null
                        }
                        is ShelfOperationResult.DuplicateName -> {
                            onError("\"${result.existingName}\" already exists.")
                        }
                        is ShelfOperationResult.Invalid -> {
                            onError(result.message)
                        }
                        ShelfOperationResult.CannotDeleteLastShelf -> Unit
                    }
                }
            }
        )
    }

    if (renamingShelf != null) {
        RenameBarShelfDialog(
            shelf = renamingShelf,
            existingShelves = shelvesState.shelves,
            onDismiss = { renamingShelfId = null },
            onRename = { newName, onError ->
                shelvesViewModel.renameShelf(renamingShelf, newName) { result ->
                    when (result) {
                        is ShelfOperationResult.Success -> renamingShelfId = null
                        is ShelfOperationResult.DuplicateName -> {
                            onError("\"${result.existingName}\" already exists.")
                        }
                        is ShelfOperationResult.Invalid -> onError(result.message)
                        ShelfOperationResult.CannotDeleteLastShelf -> Unit
                    }
                }
            }
        )
    }

    if (deletingShelf != null) {
        DeleteBarShelfDialog(
            shelf = deletingShelf,
            onDismiss = { deletingShelfId = null },
            onConfirmDelete = {
                shelvesViewModel.deleteShelf(deletingShelf) {
                    deletingShelfId = null
                }
            }
        )
    }

    if (showBackupSheet) {
        BackupAndImportBottomSheet(
            isBusy = transferState.isBusy,
            showImportStarterLibrary = !transferState.isStarterLibraryImported,
            onDismiss = { showBackupSheet = false },
            onSaveBackupToFile = {
                transferViewModel.prepareBackupJson { fileName, json ->
                    pendingSaveBackupJson = json
                    saveBackupLauncher.launch(fileName)
                }
            },
            onShareBackupFile = {
                transferViewModel.prepareBackupJson { fileName, json ->
                    val shareResult = ShareFileHelper.shareJsonFile(
                        context = context,
                        fileName = fileName,
                        json = json,
                        chooserTitle = "Share Cocktail Manager Backup"
                    )
                    shareResult.onFailure { error ->
                        transferViewModel.showFeedback(
                            error.message ?: "Could not share backup file."
                        )
                    }
                }
            },
            onImportFromFile = {
                openImportLauncher.launch(ShareFileHelper.IMPORT_MIME_TYPES)
            },
            onImportStarterLibrary = {
                showStarterImportDialog = true
            }
        )
    }

    if (showManageStylesSheet) {
        ManageStylesBottomSheet(
            customStyles = stylesState.customStyles,
            usageCountsByNormalizedName = stylesState.usageCountsByNormalizedName,
            onCreateStyle = { name, color, onResult ->
                stylesViewModel.createStyle(name, color, onResult)
            },
            onUpdateStyle = { style, newName, newColor, onResult ->
                stylesViewModel.updateStyle(style.id, newName, newColor, onResult)
            },
            onDeleteStyle = { style ->
                stylesViewModel.deleteStyle(style)
            },
            onDismiss = { showManageStylesSheet = false }
        )
    }

    if (showStarterImportDialog) {
        ImportStarterLibraryDialog(
            isBusy = transferState.isBusy,
            onConfirm = {
                showStarterImportDialog = false
                transferViewModel.importStarterLibrary()
            },
            onDismiss = { showStarterImportDialog = false }
        )
    }

    transferState.pendingImport?.let { preview ->
        ImportPreviewDialog(
            preview = preview,
            selectedMode = transferState.selectedMode,
            isBusy = transferState.isBusy,
            onSelectMode = transferViewModel::selectImportMode,
            onConfirm = transferViewModel::confirmImport,
            onDismiss = transferViewModel::dismissImportPreview
        )
    }
}
