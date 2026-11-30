package com.example.cocktailmanager.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.R
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.CocktailMatcher
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.theme.CocktailManagerTheme

private val previewCocktails = listOf(
    Cocktail(
        id = 1L,
        name = "Old Fashioned",
        description = "A timeless, spirit-forward whiskey classic balanced with rich sweetness and aromatic bitters.",
        category = CocktailCategory.SPIRIT_FORWARD,
        baseSpirit = "Whiskey",
        glassware = GlasswareType.ROCKS,
        garnish = "Expressed orange peel",
        instructions = listOf("Stir with ice and strain."),
        isFavorite = true,
        isCustom = false,
        ingredients = listOf(
            CocktailIngredientItem(
                Ingredient(1, "Bourbon", IngredientCategory.SPIRITS, isOnHand = true),
                "2 oz"
            ),
            CocktailIngredientItem(
                Ingredient(2, "Simple Syrup", IngredientCategory.SYRUPS, isOnHand = true),
                "0.25 oz"
            ),
            CocktailIngredientItem(
                Ingredient(3, "Angostura Bitters", IngredientCategory.BITTERS_GARNISH, isOnHand = true),
                "2 dashes"
            )
        )
    ),
    Cocktail(
        id = 2L,
        name = "Negroni",
        description = "Equal parts bold, bittersweet, and botanical—the iconic Italian aperitivo.",
        category = CocktailCategory.SPIRIT_FORWARD,
        baseSpirit = "Gin",
        glassware = GlasswareType.COUPE,
        garnish = "Orange peel",
        instructions = listOf("Stir and strain over ice."),
        isFavorite = false,
        isCustom = false,
        ingredients = listOf(
            CocktailIngredientItem(
                Ingredient(4, "Gin", IngredientCategory.SPIRITS, isOnHand = true),
                "1 oz"
            ),
            CocktailIngredientItem(
                Ingredient(5, "Campari", IngredientCategory.LIQUEURS, isOnHand = false),
                "1 oz"
            ),
            CocktailIngredientItem(
                Ingredient(6, "Sweet Vermouth", IngredientCategory.LIQUEURS, isOnHand = true),
                "1 oz"
            )
        )
    ),
    Cocktail(
        id = 3L,
        name = "Mojito",
        description = "Cool garden mint, crisp lime, and sparkling soda make this Cuban highball endlessly refreshing.",
        category = CocktailCategory.REFRESHING,
        baseSpirit = "Rum",
        glassware = GlasswareType.HIGHBALL,
        garnish = "Fresh mint sprig",
        instructions = listOf("Muddle mint, add rum and soda."),
        isFavorite = false,
        isCustom = true,
        ingredients = listOf(
            CocktailIngredientItem(
                Ingredient(7, "White Rum", IngredientCategory.SPIRITS, isOnHand = true),
                "2 oz"
            ),
            CocktailIngredientItem(
                Ingredient(8, "Lime Juice", IngredientCategory.JUICES_MIXERS, isOnHand = false),
                "0.75 oz"
            ),
            CocktailIngredientItem(
                Ingredient(9, "Club Soda", IngredientCategory.JUICES_MIXERS, isOnHand = false),
                "2 oz"
            )
        )
    )
)

@Preview(name = "Cocktail Cards Light", showBackground = true)
@Composable
fun CocktailCardsLightPreview() {
    CocktailManagerTheme(darkTheme = false, dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                previewCocktails.forEach { cocktail ->
                    CocktailCard(
                        match = CocktailMatcher.evaluate(cocktail),
                        showMatchStatus = true,
                        showMissingList = true,
                        onClick = {},
                        onToggleFavorite = {}
                    )
                }
            }
        }
    }
}

@Preview(name = "Cocktail Cards Dark", showBackground = true)
@Composable
fun CocktailCardsDarkPreview() {
    CocktailManagerTheme(darkTheme = true, dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                previewCocktails.forEach { cocktail ->
                    CocktailCard(
                        match = CocktailMatcher.evaluate(cocktail),
                        showMatchStatus = true,
                        showMissingList = true,
                        onClick = {},
                        onToggleFavorite = {}
                    )
                }
            }
        }
    }
}

@Preview(name = "App Icon Preview", showBackground = true)
@Composable
fun AppIconPreview() {
    Row(
        modifier = Modifier
            .background(Color(0xFF1F1F1F))
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Circle mask (typical Android launcher)
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "App icon circle",
                modifier = Modifier.fillMaxSize()
            )
        }
        // Rounded square mask
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "App icon squircle",
                modifier = Modifier.fillMaxSize()
            )
        }
        // Android 13+ monochrome themed icon preview
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color(0xFF3E2D26))
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_monochrome),
                contentDescription = "App icon monochrome",
                colorFilter = ColorFilter.tint(Color(0xFFFFDBCE)),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
