package com.example.cocktailmanager.ui.transfer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.transfer.ImportMode
import com.example.cocktailmanager.data.transfer.ImportPreview
import com.example.cocktailmanager.ui.components.bottomSheetVerticalScroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndImportBottomSheet(
    isBusy: Boolean,
    showImportStarterLibrary: Boolean = true,
    onDismiss: () -> Unit,
    onSaveBackupToFile: () -> Unit,
    onShareBackupFile: () -> Unit,
    onImportFromFile: () -> Unit,
    onImportStarterLibrary: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bottomSheetVerticalScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Backup & Import",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Backups include all recipes, custom photos, favorites, bar shelves, and ingredient inventory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            TransferActionCard(
                icon = Icons.Rounded.Download,
                title = "Save Backup File",
                subtitle = "Save a .json backup to Downloads or cloud storage",
                enabled = !isBusy,
                onClick = {
                    onDismiss()
                    onSaveBackupToFile()
                }
            )

            TransferActionCard(
                icon = Icons.Rounded.Share,
                title = "Share Backup File",
                subtitle = "Send your full backup via Quick Share, email, or messaging",
                enabled = !isBusy,
                onClick = {
                    onDismiss()
                    onShareBackupFile()
                }
            )

            TransferActionCard(
                icon = Icons.Rounded.FileUpload,
                title = "Import Recipe or Backup",
                subtitle = "Open a shared recipe or backup .json file",
                enabled = !isBusy,
                onClick = {
                    onDismiss()
                    onImportFromFile()
                }
            )

            if (showImportStarterLibrary) {
                TransferActionCard(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Import Starter Library",
                    subtitle = "Add ${SeedData.starterRecipeCount} classic recipes and ${SeedData.starterIngredientCount} common bar ingredients",
                    enabled = !isBusy,
                    onClick = {
                        onDismiss()
                        onImportStarterLibrary()
                    }
                )
            }

            Text(
                text = "Tip: You can also tap a received .json recipe or backup file directly to open it in Cocktail Manager.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun ImportStarterLibraryDialog(
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    starterRecipeCount: Int = SeedData.starterRecipeCount,
    starterIngredientCount: Int = SeedData.starterIngredientCount
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Import Starter Library?") },
        text = {
            Text(
                text = "This adds any missing recipes and ingredients from the starter library ($starterRecipeCount classic drinks and $starterIngredientCount common ingredients). Your existing recipes, favorites, and bar shelves won't be overwritten."
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isBusy
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareRecipeBottomSheet(
    recipeName: String,
    onDismiss: () -> Unit,
    onShareAsText: () -> Unit,
    onShareAsFile: () -> Unit,
    hasCustomPhoto: Boolean = false,
    recipeCount: Int = 1
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isBulk = recipeCount > 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isBulk) "Share $recipeCount Recipes" else "Share $recipeName",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            TransferActionCard(
                icon = Icons.AutoMirrored.Rounded.TextSnippet,
                title = "Share as Text",
                subtitle = if (isBulk) {
                    "Readable list of all $recipeCount recipes for messages, notes, or email"
                } else {
                    "Readable recipe for messages, notes, or email"
                },
                enabled = true,
                onClick = {
                    onDismiss()
                    onShareAsText()
                }
            )

            TransferActionCard(
                icon = Icons.Rounded.Description,
                title = if (isBulk) "Share Recipes File (.json)" else "Share Recipe File (.json)",
                subtitle = if (isBulk) {
                    "Importable file another Cocktail Manager user can tap to add all $recipeCount recipes"
                } else {
                    "Importable file another Cocktail Manager user can tap to add"
                },
                enabled = true,
                onClick = {
                    onDismiss()
                    onShareAsFile()
                }
            )

            Text(
                text = if (hasCustomPhoto) {
                    if (isBulk) {
                        "Shared .json recipe files include ingredients, steps, and custom cocktail photos."
                    } else {
                        "Shared .json recipe files include ingredients, steps, and your custom cocktail photo."
                    }
                } else {
                    "Shared .json recipe files include ingredients, steps, and glassware style."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun ImportPreviewDialog(
    preview: ImportPreview,
    selectedMode: ImportMode,
    isBusy: Boolean,
    onSelectMode: (ImportMode) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val payload = preview.payload
    val isSingleRecipe = payload.isSingleRecipeShare
    val isMultiRecipeShare = payload.isMultiRecipeShare
    val singleRecipe = payload.recipes.firstOrNull()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = when {
                    isSingleRecipe && singleRecipe != null -> "Import \"${singleRecipe.name}\"?"
                    isMultiRecipeShare -> "Import ${payload.recipes.size} Recipes?"
                    else -> "Import Backup?"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isSingleRecipe && singleRecipe != null) {
                    val ingredientCount = singleRecipe.ingredients.size
                    val ingredientLabel = if (ingredientCount == 1) "ingredient" else "ingredients"
                    val summaryParts = buildList {
                        if (singleRecipe.styles.isNotEmpty()) {
                            add(singleRecipe.styles.joinToString(" / "))
                        }
                        add(singleRecipe.glassware.displayName)
                        add("$ingredientCount $ingredientLabel")
                        if (singleRecipe.embeddedPhotoBase64 != null) {
                            add("Custom photo")
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (singleRecipe.description.isNotBlank()) {
                        Text(
                            text = singleRecipe.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (preview.matchingRecipeCount > 0) {
                        Text(
                            text = "You already have a recipe with this name.",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        ImportModeOption(
                            selected = selectedMode == ImportMode.IMPORT_AS_COPY,
                            title = "Import as copy",
                            subtitle = "Keep your existing recipe and save this as a separate copy",
                            enabled = !isBusy,
                            onClick = { onSelectMode(ImportMode.IMPORT_AS_COPY) }
                        )
                        ImportModeOption(
                            selected = selectedMode == ImportMode.MERGE_UPDATE,
                            title = "Replace existing",
                            subtitle = "Update your existing \"${singleRecipe.name}\" recipe with this version",
                            enabled = !isBusy,
                            onClick = { onSelectMode(ImportMode.MERGE_UPDATE) }
                        )
                    }
                } else {
                    val totalRecipes = preview.newRecipeCount + preview.matchingRecipeCount
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$totalRecipes recipes (${preview.newRecipeCount} new, ${preview.matchingRecipeCount} matching)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (preview.shelfCount > 0) {
                                val shelfWord = if (preview.shelfCount == 1) "bar shelf" else "bar shelves"
                                Text(
                                    text = "${preview.shelfCount} $shelfWord",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (preview.totalInventoryCount > 0) {
                                Text(
                                    text = "${preview.totalInventoryCount} bar inventory items (${preview.onHandInventoryCount} on hand)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (preview.customPhotoCount > 0) {
                                val photoWord = if (preview.customPhotoCount == 1) "custom photo" else "custom photos"
                                Text(
                                    text = "Includes ${preview.customPhotoCount} $photoWord",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    ImportModeOption(
                        selected = selectedMode == ImportMode.MERGE_UPDATE,
                        title = "Merge & update (Recommended)",
                        subtitle = if (isMultiRecipeShare) {
                            "Adds new recipes and updates any matching recipes without deleting your existing collection."
                        } else {
                            "Adds new recipes, updates matching recipes & favorites, and merges bar shelves without deleting extra local items."
                        },
                        enabled = !isBusy,
                        onClick = { onSelectMode(ImportMode.MERGE_UPDATE) }
                    )

                    if (!isMultiRecipeShare) {
                        ImportModeOption(
                            selected = selectedMode == ImportMode.REPLACE_ALL,
                            title = "Replace everything",
                            subtitle = "Clears your current recipes, shelves, and bar inventory and restores this exact backup snapshot.",
                            enabled = !isBusy && (
                                totalRecipes > 0 ||
                                    preview.totalInventoryCount > 0 ||
                                    preview.shelfCount > 0
                                ),
                            onClick = { onSelectMode(ImportMode.REPLACE_ALL) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !isBusy
            ) {
                Text(
                    text = when {
                        isSingleRecipe -> "Import"
                        selectedMode == ImportMode.REPLACE_ALL -> "Replace All"
                        else -> "Import Backup"
                    },
                    color = if (selectedMode == ImportMode.REPLACE_ALL && !isSingleRecipe) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TransferActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ImportModeOption(
    selected: Boolean,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                enabled = enabled
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
