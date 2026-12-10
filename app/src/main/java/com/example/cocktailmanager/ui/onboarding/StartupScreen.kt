package com.example.cocktailmanager.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.ui.components.GlasswareBadge
import com.example.cocktailmanager.ui.theme.CocktailManagerTheme

@Composable
fun StartupScreen(
    uiState: StartupUiState,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    onChoosePreload: () -> Unit,
    onChooseStartFresh: () -> Unit,
    modifier: Modifier = Modifier,
    starterRecipeCount: Int = SeedData.starterRecipeCount,
    starterIngredientCount: Int = SeedData.starterIngredientCount
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlasswareBadge(
                            glassware = GlasswareType.ROCKS,
                            category = CocktailCategory.SPIRIT_FORWARD,
                            iconColor = DrinkColor.AMBER,
                            size = 56.dp,
                            cornerRadius = 18.dp
                        )
                        GlasswareBadge(
                            glassware = GlasswareType.COUPE,
                            category = CocktailCategory.SOUR,
                            iconColor = DrinkColor.RUBY,
                            size = 72.dp,
                            cornerRadius = 22.dp
                        )
                        GlasswareBadge(
                            glassware = GlasswareType.HIGHBALL,
                            category = CocktailCategory.REFRESHING,
                            iconColor = DrinkColor.LIME,
                            size = 56.dp,
                            cornerRadius = 18.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "Welcome to Cocktail Manager",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Choose how you'd like to set up your bar.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    StartupOptionCard(
                        icon = Icons.Rounded.AutoAwesome,
                        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "Load Starter Library",
                        badgeText = "$starterRecipeCount drinks • $starterIngredientCount ingredients",
                        subtitle = "Preload classic cocktail recipes and common bar ingredients so you can explore right away.",
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        isLoading = uiState.isApplyingChoice && uiState.selectedOption == StartupOption.PRELOAD,
                        enabled = !uiState.isApplyingChoice,
                        dimmed = uiState.isApplyingChoice && uiState.selectedOption != StartupOption.PRELOAD,
                        onClick = onChoosePreload
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    StartupOptionCard(
                        icon = Icons.Rounded.EditNote,
                        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Start Fresh",
                        badgeText = "Empty library",
                        subtitle = "Begin with no preloaded recipes or ingredients and build your own collection from scratch.",
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        isLoading = uiState.isApplyingChoice && uiState.selectedOption == StartupOption.FRESH,
                        enabled = !uiState.isApplyingChoice,
                        dimmed = uiState.isApplyingChoice && uiState.selectedOption != StartupOption.FRESH,
                        onClick = onChooseStartFresh
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "You can always add, edit, or delete recipes and ingredients—or import a backup—anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleDarkMode,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDarkMode) {
                        "Switch to light mode"
                    } else {
                        "Switch to dark mode"
                    }
                )
            }
        }
    }
}

@Composable
private fun StartupOptionCard(
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    title: String,
    badgeText: String,
    subtitle: String,
    borderColor: Color,
    isLoading: Boolean,
    enabled: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.55f else 1f),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = iconContainerColor,
                contentColor = iconContentColor,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Startup Screen - Dark")
@Composable
private fun StartupScreenDarkPreview() {
    CocktailManagerTheme(darkTheme = true, dynamicColor = false) {
        StartupScreen(
            uiState = StartupUiState(phase = StartupPhase.CHOOSE_SETUP),
            isDarkMode = true,
            onToggleDarkMode = {},
            onChoosePreload = {},
            onChooseStartFresh = {},
            starterRecipeCount = 30,
            starterIngredientCount = 48
        )
    }
}

@Preview(showBackground = true, name = "Startup Screen - Light")
@Composable
private fun StartupScreenLightPreview() {
    CocktailManagerTheme(darkTheme = false, dynamicColor = false) {
        StartupScreen(
            uiState = StartupUiState(phase = StartupPhase.CHOOSE_SETUP),
            isDarkMode = false,
            onToggleDarkMode = {},
            onChoosePreload = {},
            onChooseStartFresh = {},
            starterRecipeCount = 30,
            starterIngredientCount = 48
        )
    }
}
