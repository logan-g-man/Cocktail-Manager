package com.example.cocktailmanager.ui.styles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.data.local.entity.normalizeIngredientName
import com.example.cocktailmanager.data.repository.StyleOperationResult
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CustomStyle
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.ui.components.GlasswareBadge
import com.example.cocktailmanager.ui.components.bottomSheetVerticalScroll
import com.example.cocktailmanager.ui.components.bringIntoViewOnFocus
import com.example.cocktailmanager.ui.components.categoryAccentColor
import com.example.cocktailmanager.ui.components.drinkColorSwatch

@Composable
fun GlasswareColorSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    isAuto: Boolean,
    onClick: () -> Unit
) {
    val iconTint = if (color.luminance() > 0.5f) Color(0xFF1A110F) else Color(0xFFFFFFFF)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = CircleShape
            )
            .semantics {
                this.contentDescription = label
                this.selected = selected
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        } else if (isAuto) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleEditorDialog(
    initialStyle: CustomStyle? = null,
    previewGlassware: GlasswareType = GlasswareType.ROCKS,
    onDismiss: () -> Unit,
    onSubmit: (name: String, defaultColor: DrinkColor, onError: (String) -> Unit) -> Unit
) {
    val isEditMode = initialStyle != null
    var name by remember(initialStyle?.id) { mutableStateOf(initialStyle?.name.orEmpty()) }
    var selectedColor by remember(initialStyle?.id) {
        mutableStateOf(initialStyle?.defaultColor ?: DrinkColor.AMBER)
    }
    var errorMessage by remember(initialStyle?.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditMode) "Edit Style" else "New Cocktail Style") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Style name") },
                    placeholder = { Text("e.g., Smoky, Spritz, Dessert") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus(),
                    shape = RoundedCornerShape(14.dp)
                )

                Text(
                    text = "Default glassware color",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DrinkColor.entries.forEach { drinkColor ->
                        GlasswareColorSwatch(
                            color = drinkColorSwatch(drinkColor),
                            label = drinkColor.displayName,
                            selected = selectedColor == drinkColor,
                            isAuto = false,
                            onClick = { selectedColor = drinkColor }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlasswareBadge(
                            glassware = previewGlassware,
                            category = CocktailCategory.CLASSIC,
                            iconColor = selectedColor,
                            size = 44.dp,
                            cornerRadius = 12.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = name.trim().ifEmpty { if (isEditMode) "Style" else "New Style" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Default color: ${selectedColor.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(name, selectedColor) { err -> errorMessage = err }
                }
            ) {
                Text(if (isEditMode) "Save" else "Create")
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
fun DeleteStyleConfirmationDialog(
    style: CustomStyle,
    recipeCount: Int,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val recipeWord = if (recipeCount == 1) "recipe" else "recipes"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"${style.name}\"?") },
        text = {
            Text(
                if (recipeCount > 0) {
                    "This style is used on $recipeCount $recipeWord. Deleting it will remove \"${style.name}\" from those $recipeWord."
                } else {
                    "This custom style will be permanently removed."
                }
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageStylesBottomSheet(
    customStyles: List<CustomStyle>,
    usageCountsByNormalizedName: Map<String, Int>,
    previewGlassware: GlasswareType = GlasswareType.ROCKS,
    onCreateStyle: (name: String, defaultColor: DrinkColor, onResult: (StyleOperationResult) -> Unit) -> Unit,
    onUpdateStyle: (style: CustomStyle, newName: String, newDefaultColor: DrinkColor, onResult: (StyleOperationResult) -> Unit) -> Unit,
    onDeleteStyle: (style: CustomStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingStyle by remember { mutableStateOf<CustomStyle?>(null) }
    var deletingStyle by remember { mutableStateOf<CustomStyle?>(null) }

    fun usageCount(styleName: String): Int =
        usageCountsByNormalizedName[normalizeIngredientName(styleName)] ?: 0

    fun formatUsage(count: Int): String = when (count) {
        0 -> "Not used in any recipes"
        1 -> "Used in 1 recipe"
        else -> "Used in $count recipes"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .bottomSheetVerticalScroll()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Manage Styles",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Style")
                }
            }

            Text(
                text = "Custom Styles",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (customStyles.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No custom styles yet. Tap \"New Style\" to create one with its own default glassware color.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    customStyles.forEach { style ->
                        val count = usageCount(style.name)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(drinkColorSwatch(style.defaultColor))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = style.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${style.defaultColor.displayName} • ${formatUsage(count)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingStyle = style }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${style.name}",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { deletingStyle = style }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${style.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Text(
                text = "Built-in Styles",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CocktailCategory.entries.forEach { category ->
                    val count = usageCount(category.displayName)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(categoryAccentColor(category))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Built-in • ${formatUsage(count)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        StyleEditorDialog(
            initialStyle = null,
            previewGlassware = previewGlassware,
            onDismiss = { showCreateDialog = false },
            onSubmit = { name, color, onError ->
                onCreateStyle(name, color) { result ->
                    when (result) {
                        is StyleOperationResult.Success -> showCreateDialog = false
                        is StyleOperationResult.DuplicateName -> {
                            onError("\"${result.existingName}\" already exists.")
                        }
                        is StyleOperationResult.Invalid -> onError(result.message)
                    }
                }
            }
        )
    }

    editingStyle?.let { target ->
        StyleEditorDialog(
            initialStyle = target,
            previewGlassware = previewGlassware,
            onDismiss = { editingStyle = null },
            onSubmit = { name, color, onError ->
                onUpdateStyle(target, name, color) { result ->
                    when (result) {
                        is StyleOperationResult.Success -> editingStyle = null
                        is StyleOperationResult.DuplicateName -> {
                            onError("\"${result.existingName}\" already exists.")
                        }
                        is StyleOperationResult.Invalid -> onError(result.message)
                    }
                }
            }
        )
    }

    deletingStyle?.let { target ->
        DeleteStyleConfirmationDialog(
            style = target,
            recipeCount = usageCount(target.name),
            onDismiss = { deletingStyle = null },
            onConfirmDelete = {
                onDeleteStyle(target)
                deletingStyle = null
            }
        )
    }
}
