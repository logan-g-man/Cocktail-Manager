package com.example.cocktailmanager.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.domain.model.BarShelf

@Composable
fun ActiveShelfPill(
    shelfName: String,
    shelfCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = shelfName,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (shelfCount > 1) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "$shelfCount",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = "Switch bar shelf",
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarShelfSwitcherBottomSheet(
    shelves: List<BarShelf>,
    onDismiss: () -> Unit,
    onSelectShelf: (BarShelf) -> Unit,
    onRequestCreateShelf: () -> Unit,
    onRequestDuplicateShelf: (BarShelf) -> Unit,
    onRequestRenameShelf: (BarShelf) -> Unit,
    onRequestDeleteShelf: (BarShelf) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canDelete = shelves.size > 1

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Bar Shelves",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Switch between separate bar inventories for different homes, trips, or parties. Recipes and ingredients stay shared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            shelves.forEach { shelf ->
                var menuExpanded by remember(shelf.id) { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (shelf.isActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = if (shelf.isActive) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectShelf(shelf)
                            onDismiss()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (shelf.isActive) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.Layers
                            },
                            contentDescription = if (shelf.isActive) "Active shelf" else null,
                            tint = if (shelf.isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = shelf.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (shelf.isActive) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(
                                                horizontal = 8.dp,
                                                vertical = 2.dp
                                            )
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when (shelf.onHandCount) {
                                    0 -> "No ingredients on hand"
                                    1 -> "1 ingredient on hand"
                                    else -> "${shelf.onHandCount} ingredients on hand"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options for ${shelf.name}"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRequestRenameShelf(shelf)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onRequestDuplicateShelf(shelf)
                                    }
                                )
                                if (canDelete) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Delete",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onRequestDeleteShelf(shelf)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onRequestCreateShelf,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("New Shelf")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateBarShelfDialog(
    existingShelves: List<BarShelf>,
    initialCopyFromShelfId: Long? = null,
    onDismiss: () -> Unit,
    onCreate: (name: String, copyFromShelfId: Long?, onError: (String) -> Unit) -> Unit
) {
    val sourceShelf = existingShelves.find { it.id == initialCopyFromShelfId }
    val initialSuggestedName = if (sourceShelf != null) {
        "${sourceShelf.name} Copy"
    } else {
        ""
    }

    var name by rememberSaveable(initialCopyFromShelfId) { mutableStateOf(initialSuggestedName) }
    var copyEnabled by rememberSaveable(initialCopyFromShelfId) {
        mutableStateOf(initialCopyFromShelfId != null)
    }
    var selectedCopySourceId by rememberSaveable(initialCopyFromShelfId) {
        mutableStateOf(
            initialCopyFromShelfId
                ?: existingShelves.firstOrNull { it.isActive }?.id
                ?: existingShelves.firstOrNull()?.id
        )
    }
    var errorMessage by rememberSaveable(initialCopyFromShelfId) { mutableStateOf<String?>(null) }

    val existingNormalizedNames = remember(existingShelves) {
        existingShelves.map { normalizeIngredientName(it.name) }.toSet()
    }
    val trimmedName = name.trim()
    val isDuplicate = trimmedName.isNotEmpty() &&
        normalizeIngredientName(trimmedName) in existingNormalizedNames

    val suggestions = remember(existingNormalizedNames) {
        listOf("Party", "Vacation", "Cabin", "Host's Bar")
            .filter { normalizeIngredientName(it) !in existingNormalizedNames }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (sourceShelf != null) "Duplicate Shelf" else "New Bar Shelf")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Shelf name") },
                    placeholder = { Text("e.g. Lake House, Sarah's Party") },
                    singleLine = true,
                    isError = errorMessage != null || isDuplicate,
                    supportingText = when {
                        errorMessage != null -> {
                            { Text(errorMessage!!) }
                        }
                        isDuplicate -> {
                            { Text("A shelf with this name already exists.") }
                        }
                        else -> null
                    },
                    trailingIcon = if (name.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = {
                                    name = ""
                                    errorMessage = null
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear name"
                                )
                            }
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (sourceShelf == null && suggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { suggestion ->
                            AssistChip(
                                onClick = {
                                    name = suggestion
                                    errorMessage = null
                                },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }

                if (existingShelves.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Starting inventory",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { copyEnabled = false },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = !copyEnabled,
                                onClick = { copyEnabled = false }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Start empty",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Great for a party or new location",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { copyEnabled = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = copyEnabled,
                                onClick = { copyEnabled = true }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Copy from an existing shelf",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Keep similar staples as a starting point",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (copyEnabled) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                            ) {
                                existingShelves.forEach { shelf ->
                                    FilterChip(
                                        selected = selectedCopySourceId == shelf.id,
                                        onClick = { selectedCopySourceId = shelf.id },
                                        label = { Text("${shelf.name} (${shelf.onHandCount})") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val copyFrom = if (copyEnabled) selectedCopySourceId else null
                    onCreate(trimmedName, copyFrom) { err -> errorMessage = err }
                },
                enabled = trimmedName.isNotEmpty() && !isDuplicate
            ) {
                Text(if (sourceShelf != null) "Duplicate" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RenameBarShelfDialog(
    shelf: BarShelf,
    existingShelves: List<BarShelf>,
    onDismiss: () -> Unit,
    onRename: (newName: String, onError: (String) -> Unit) -> Unit
) {
    var name by rememberSaveable(shelf.id) { mutableStateOf(shelf.name) }
    var errorMessage by rememberSaveable(shelf.id) { mutableStateOf<String?>(null) }

    val otherNormalizedNames = remember(existingShelves, shelf.id) {
        existingShelves
            .filter { it.id != shelf.id }
            .map { normalizeIngredientName(it.name) }
            .toSet()
    }
    val trimmedName = name.trim()
    val isDuplicate = trimmedName.isNotEmpty() &&
        normalizeIngredientName(trimmedName) in otherNormalizedNames
    val hasChanged = trimmedName != shelf.name

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Shelf") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text("Shelf name") },
                singleLine = true,
                isError = errorMessage != null || isDuplicate,
                supportingText = when {
                    errorMessage != null -> {
                        { Text(errorMessage!!) }
                    }
                    isDuplicate -> {
                        { Text("A shelf with this name already exists.") }
                    }
                    else -> null
                },
                trailingIcon = if (name.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                name = ""
                                errorMessage = null
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Clear name"
                            )
                        }
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRename(trimmedName) { err -> errorMessage = err }
                },
                enabled = trimmedName.isNotEmpty() && !isDuplicate && hasChanged
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteBarShelfDialog(
    shelf: BarShelf,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"${shelf.name}\"?") },
        text = {
            val countText = when (shelf.onHandCount) {
                0 -> "This shelf has no selected ingredients."
                1 -> "This removes 1 stocked ingredient selection on this shelf."
                else -> "This removes ${shelf.onHandCount} stocked ingredient selections on this shelf."
            }
            Text("$countText Its shopping list will also be cleared. Your recipes, master ingredients, and other shelves won't be affected.")
        },
        confirmButton = {
            TextButton(onClick = onConfirmDelete) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
