package com.example.cocktailmanager.data.local

import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailDraft
import com.example.cocktailmanager.domain.model.CocktailIngredientDraft
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.IngredientCategory

object SeedData {

    private fun ing(
        name: String,
        category: IngredientCategory,
        amount: String,
        isOptional: Boolean = false
    ) = CocktailIngredientDraft(
        ingredientName = name,
        ingredientCategory = category,
        amount = amount,
        isOptional = isOptional
    )

    const val CURRENT_SEED_VERSION = 2

    private val v1Recipes: List<CocktailDraft> = listOf(
        CocktailDraft(
            name = "Old Fashioned",
            description = "A timeless, spirit-forward whiskey classic balanced with rich sweetness and aromatic bitters.",
            category = CocktailCategory.SPIRIT_FORWARD,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.ROCKS,
            garnish = "Expressed orange peel & cocktail cherry",
            instructions = listOf(
                "Add simple syrup and Angostura bitters to a mixing glass or directly into a rocks glass.",
                "Pour in the bourbon and add a large ice cube.",
                "Stir gently for 20 to 30 seconds until well chilled and lightly diluted.",
                "Express an orange peel over the top, drop it in, and add a cocktail cherry if desired."
            ),
            ingredients = listOf(
                ing("Bourbon", IngredientCategory.SPIRITS, "2 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.25 oz"),
                ing("Angostura Bitters", IngredientCategory.BITTERS_GARNISH, "2 dashes"),
                ing("Orange Peel", IngredientCategory.BITTERS_GARNISH, "1 twist", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Margarita",
            description = "Crisp, bright, and perfectly tart—blanco tequila paired with fresh lime and orange liqueur.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Tequila",
            glassware = GlasswareType.ROCKS,
            garnish = "Lime wheel & salted rim",
            instructions = listOf(
                "Run a lime wedge around the rim of a rocks glass and dip into coarse salt if desired.",
                "Combine tequila, triple sec, lime juice, and agave syrup in a cocktail shaker with ice.",
                "Shake vigorously for 12 to 15 seconds until thoroughly chilled.",
                "Strain over fresh ice and garnish with a lime wheel."
            ),
            ingredients = listOf(
                ing("Tequila", IngredientCategory.SPIRITS, "2 oz"),
                ing("Triple Sec", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "1 oz"),
                ing("Agave Syrup", IngredientCategory.SYRUPS, "0.25 oz", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Negroni",
            description = "Equal parts bold, bittersweet, and botanical—the iconic Italian aperitivo.",
            category = CocktailCategory.SPIRIT_FORWARD,
            baseSpirit = "Gin",
            glassware = GlasswareType.ROCKS,
            garnish = "Orange peel",
            instructions = listOf(
                "Combine gin, Campari, and sweet vermouth in a mixing glass filled with ice.",
                "Stir until chilled and silky, about 25 seconds.",
                "Strain into a rocks glass over a single large ice cube.",
                "Express an orange peel over the drink and tuck it along the side."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "1 oz"),
                ing("Campari", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Sweet Vermouth", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Orange Peel", IngredientCategory.BITTERS_GARNISH, "1 twist", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Daiquiri",
            description = "Clean, zesty, and razor-sharp—white rum elevated with fresh lime and simple syrup.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Rum",
            glassware = GlasswareType.COUPE,
            garnish = "Lime wheel",
            instructions = listOf(
                "Add white rum, fresh lime juice, and simple syrup to a cocktail shaker.",
                "Fill with ice and shake hard for 12 to 15 seconds.",
                "Double-strain into a chilled coupe glass.",
                "Garnish with a thin lime wheel on the rim."
            ),
            ingredients = listOf(
                ing("White Rum", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "1 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.75 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Mojito",
            description = "Cool garden mint, crisp lime, and sparkling soda make this Cuban highball endlessly refreshing.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Rum",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Fresh mint sprig & lime wheel",
            instructions = listOf(
                "Gently press fresh mint leaves with simple syrup and lime juice at the bottom of a highball glass.",
                "Add white rum and fill the glass with ice.",
                "Top with club soda and give a gentle lift with a barspoon to combine.",
                "Garnish with a slapped mint sprig and a lime wheel."
            ),
            ingredients = listOf(
                ing("White Rum", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.5 oz"),
                ing("Fresh Mint", IngredientCategory.BITTERS_GARNISH, "8 leaves"),
                ing("Club Soda", IngredientCategory.JUICES_MIXERS, "2 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Whiskey Sour",
            description = "Velvety, citrus-forward bourbon sour with bright lemon and a touch of aromatic bitters.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.ROCKS,
            garnish = "Lemon wheel & cocktail cherry",
            instructions = listOf(
                "Combine bourbon, fresh lemon juice, simple syrup, and optional egg white in a shaker.",
                "If using egg white, dry shake without ice for 10 seconds to build foam.",
                "Add ice and shake briskly for 12 to 15 seconds.",
                "Strain over fresh ice in a rocks glass and garnish with lemon and a dash of bitters."
            ),
            ingredients = listOf(
                ing("Bourbon", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lemon Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.75 oz"),
                ing("Egg White", IngredientCategory.BITTERS_GARNISH, "0.5 oz", isOptional = true),
                ing("Angostura Bitters", IngredientCategory.BITTERS_GARNISH, "1 dash", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Dry Martini",
            description = "Ice-cold, crystal-clear, and aromatic—a benchmark of classic cocktail minimalism.",
            category = CocktailCategory.CLASSIC,
            baseSpirit = "Gin",
            glassware = GlasswareType.MARTINI,
            garnish = "Lemon twist or green olives",
            instructions = listOf(
                "Chill a martini glass thoroughly beforehand.",
                "Pour gin, dry vermouth, and optional orange bitters into a mixing glass with plenty of ice.",
                "Stir smoothly for 30 seconds until frigid.",
                "Strain into the chilled martini glass and garnish with a lemon twist or olives."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "2.5 oz"),
                ing("Dry Vermouth", IngredientCategory.LIQUEURS, "0.5 oz"),
                ing("Orange Bitters", IngredientCategory.BITTERS_GARNISH, "1 dash", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Manhattan",
            description = "Spicy rye whiskey meets lush sweet vermouth and bitters for a rich, poised evening sipper.",
            category = CocktailCategory.SPIRIT_FORWARD,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.COUPE,
            garnish = "Maraschino cherry",
            instructions = listOf(
                "Add rye whiskey, sweet vermouth, and Angostura bitters to a mixing glass filled with ice.",
                "Stir steadily for 25 to 30 seconds until well chilled.",
                "Strain into a chilled coupe glass.",
                "Garnish with a dark cocktail cherry."
            ),
            ingredients = listOf(
                ing("Rye Whiskey", IngredientCategory.SPIRITS, "2 oz"),
                ing("Sweet Vermouth", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Angostura Bitters", IngredientCategory.BITTERS_GARNISH, "2 dashes")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Espresso Martini",
            description = "Velvety crema, bold roasted coffee, and smooth vodka for an energizing after-dinner cocktail.",
            category = CocktailCategory.CLASSIC,
            baseSpirit = "Vodka",
            glassware = GlasswareType.COUPE,
            garnish = "Three coffee beans",
            instructions = listOf(
                "Brew fresh espresso and let it cool slightly.",
                "Add vodka, coffee liqueur, espresso, and simple syrup to a shaker packed with ice.",
                "Shake hard for 15 seconds to create a rich, frothy crema.",
                "Fine-strain into a chilled coupe glass and float three coffee beans on top."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "2 oz"),
                ing("Coffee Liqueur", IngredientCategory.LIQUEURS, "0.5 oz"),
                ing("Espresso", IngredientCategory.JUICES_MIXERS, "1 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.25 oz", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Aperol Spritz",
            description = "Sunlit bittersweet orange, crisp prosecco, and a sparkling splash of soda.",
            category = CocktailCategory.SPRITZ,
            baseSpirit = "Aperitif",
            glassware = GlasswareType.WINE,
            garnish = "Fresh orange slice",
            instructions = listOf(
                "Fill a large wine glass generously with ice cubes.",
                "Pour in prosecco first, followed by Aperol, then top with club soda.",
                "Give one gentle stir from bottom to top to preserve carbonation.",
                "Garnish with a bright slice of orange."
            ),
            ingredients = listOf(
                ing("Prosecco", IngredientCategory.LIQUEURS, "3 oz"),
                ing("Aperol", IngredientCategory.LIQUEURS, "2 oz"),
                ing("Club Soda", IngredientCategory.JUICES_MIXERS, "1 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Moscow Mule",
            description = "Zingy ginger beer and bright fresh lime make vodka sparkle in a frosty copper mug.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Vodka",
            glassware = GlasswareType.COPPER_MUG,
            garnish = "Lime wedge & mint sprig",
            instructions = listOf(
                "Fill a chilled copper mug or highball glass with ice.",
                "Pour in vodka and fresh lime juice.",
                "Top with cold ginger beer and stir lightly.",
                "Garnish with a lime wedge and fresh mint."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz"),
                ing("Ginger Beer", IngredientCategory.JUICES_MIXERS, "4 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Gin & Tonic",
            description = "Botanical gin lifted by crisp, effervescent tonic water and fresh citrus.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Gin",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Lime wedge",
            instructions = listOf(
                "Fill a highball glass to the top with cold, clear ice.",
                "Pour in the gin and slowly top with chilled tonic water.",
                "Squeeze a lime wedge over the drink, drop it in, and stir once gently."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "2 oz"),
                ing("Tonic Water", IngredientCategory.JUICES_MIXERS, "4 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.25 oz", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Paloma",
            description = "Mexico's beloved highball—bright grapefruit, tart lime, and earthy tequila.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Tequila",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Grapefruit wedge & salted rim",
            instructions = listOf(
                "Optionally rim a highball glass with salt and fill with ice.",
                "Add tequila, fresh lime juice, and grapefruit juice.",
                "Top with club soda and stir gently to blend.",
                "Garnish with a grapefruit wedge."
            ),
            ingredients = listOf(
                ing("Tequila", IngredientCategory.SPIRITS, "2 oz"),
                ing("Grapefruit Juice", IngredientCategory.JUICES_MIXERS, "2 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz"),
                ing("Club Soda", IngredientCategory.JUICES_MIXERS, "2 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Gimlet",
            description = "Crisp botanical gin sharpened with lime juice and a whisper of sweetness.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Gin",
            glassware = GlasswareType.COUPE,
            garnish = "Lime wheel",
            instructions = listOf(
                "Add gin, fresh lime juice, and simple syrup to a shaker with ice.",
                "Shake briskly until well chilled.",
                "Strain into a chilled coupe glass and garnish with a lime wheel."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.75 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Tom Collins",
            description = "Sparkling, lemony, and effortlessly drinkable—a classic tall gin sour topped with soda.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Gin",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Lemon wheel & cherry",
            instructions = listOf(
                "Shake gin, fresh lemon juice, and simple syrup with ice until chilled.",
                "Strain into a highball glass filled with fresh ice.",
                "Top with club soda and give a gentle stir.",
                "Garnish with a lemon wheel."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "2 oz"),
                ing("Lemon Juice", IngredientCategory.JUICES_MIXERS, "1 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.75 oz"),
                ing("Club Soda", IngredientCategory.JUICES_MIXERS, "3 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "French 75",
            description = "Effervescent and celebratory—citrusy gin sour crowned with dry sparkling wine.",
            category = CocktailCategory.SPRITZ,
            baseSpirit = "Gin",
            glassware = GlasswareType.COUPE,
            garnish = "Lemon twist",
            instructions = listOf(
                "Shake gin, lemon juice, and simple syrup with ice until cold.",
                "Strain into a chilled coupe or flute glass.",
                "Top slowly with chilled prosecco or Champagne.",
                "Garnish with a long lemon twist."
            ),
            ingredients = listOf(
                ing("Gin", IngredientCategory.SPIRITS, "1 oz"),
                ing("Lemon Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.5 oz"),
                ing("Prosecco", IngredientCategory.LIQUEURS, "3 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Boulevardier",
            description = "The Negroni's richer autumn cousin, swapping botanical gin for warm bourbon.",
            category = CocktailCategory.SPIRIT_FORWARD,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.ROCKS,
            garnish = "Orange peel",
            instructions = listOf(
                "Combine bourbon, Campari, and sweet vermouth in a mixing glass with ice.",
                "Stir smoothly for 25 to 30 seconds until chilled.",
                "Strain over a large ice cube in a rocks glass and garnish with orange peel."
            ),
            ingredients = listOf(
                ing("Bourbon", IngredientCategory.SPIRITS, "1.5 oz"),
                ing("Campari", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Sweet Vermouth", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Orange Peel", IngredientCategory.BITTERS_GARNISH, "1 twist", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Cosmopolitan",
            description = "Ruby-tinted, lively, and crisp with citrus vodka, orange liqueur, cranberry, and lime.",
            category = CocktailCategory.CLASSIC,
            baseSpirit = "Vodka",
            glassware = GlasswareType.MARTINI,
            garnish = "Expressed orange peel or lime wheel",
            instructions = listOf(
                "Add vodka, triple sec, cranberry juice, and fresh lime juice to a shaker with ice.",
                "Shake vigorously for 12 to 15 seconds until icy cold.",
                "Strain into a chilled martini glass and garnish with an orange twist."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "1.5 oz"),
                ing("Triple Sec", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Cranberry Juice", IngredientCategory.JUICES_MIXERS, "1 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Dark 'n' Stormy",
            description = "Rich dark rum floated over spicy ginger beer with a bright hit of fresh lime.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Rum",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Lime wedge",
            instructions = listOf(
                "Fill a highball glass with ice.",
                "Pour in ginger beer and fresh lime juice.",
                "Slowly float dark rum over the top for a dramatic layered look.",
                "Garnish with a lime wedge."
            ),
            ingredients = listOf(
                ing("Dark Rum", IngredientCategory.SPIRITS, "2 oz"),
                ing("Ginger Beer", IngredientCategory.JUICES_MIXERS, "4 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Mai Tai",
            description = "A lush tiki classic marrying aged rum, nutty orgeat, orange curaçao, and bright lime.",
            category = CocktailCategory.TROPICAL,
            baseSpirit = "Rum",
            glassware = GlasswareType.ROCKS,
            garnish = "Mint bouquet & spent lime shell",
            instructions = listOf(
                "Combine dark rum, triple sec, fresh lime juice, and orgeat syrup in a shaker with ice.",
                "Shake thoroughly until well chilled.",
                "Strain into a rocks glass packed with crushed ice.",
                "Garnish generously with fresh mint and a lime shell."
            ),
            ingredients = listOf(
                ing("Dark Rum", IngredientCategory.SPIRITS, "2 oz"),
                ing("Triple Sec", IngredientCategory.LIQUEURS, "0.5 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz"),
                ing("Orgeat Syrup", IngredientCategory.SYRUPS, "0.5 oz"),
                ing("Fresh Mint", IngredientCategory.BITTERS_GARNISH, "1 sprig", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Piña Colada",
            description = "Creamy coconut, bright tropical pineapple, and smooth rum—an instant vacation in a glass.",
            category = CocktailCategory.TROPICAL,
            baseSpirit = "Rum",
            glassware = GlasswareType.HURRICANE,
            garnish = "Pineapple wedge & cherry",
            instructions = listOf(
                "Add white rum, pineapple juice, cream of coconut, and lime juice to a shaker or blender with ice.",
                "Shake hard (or blend briefly until slushy) until frothy and cold.",
                "Pour into a chilled hurricane glass over crushed ice.",
                "Garnish with a pineapple wedge."
            ),
            ingredients = listOf(
                ing("White Rum", IngredientCategory.SPIRITS, "2 oz"),
                ing("Pineapple Juice", IngredientCategory.JUICES_MIXERS, "3 oz"),
                ing("Cream of Coconut", IngredientCategory.SYRUPS, "1.5 oz"),
                ing("Lime Juice", IngredientCategory.JUICES_MIXERS, "0.25 oz", isOptional = true)
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Mint Julep",
            description = "Chilled bourbon, fragrant garden mint, and a touch of sweetness over mounds of crushed ice.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.COPPER_MUG,
            garnish = "Generous fresh mint bouquet",
            instructions = listOf(
                "Gently muddle mint leaves with simple syrup at the bottom of a julep cup or rocks glass.",
                "Add bourbon and fill the cup halfway with crushed ice, stirring until frosty.",
                "Pack with more crushed ice to form a dome and tuck in a big sprig of fresh mint."
            ),
            ingredients = listOf(
                ing("Bourbon", IngredientCategory.SPIRITS, "2.5 oz"),
                ing("Simple Syrup", IngredientCategory.SYRUPS, "0.5 oz"),
                ing("Fresh Mint", IngredientCategory.BITTERS_GARNISH, "10 leaves")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Sidecar",
            description = "Warm cognac, bright orange liqueur, and fresh lemon shaken into a silky sour.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Brandy",
            glassware = GlasswareType.COUPE,
            garnish = "Orange twist & sugar rim",
            instructions = listOf(
                "Optionally coat half the rim of a chilled coupe glass with fine sugar.",
                "Shake cognac, triple sec, and fresh lemon juice with ice until cold.",
                "Double-strain into the coupe glass and express an orange twist over the top."
            ),
            ingredients = listOf(
                ing("Cognac", IngredientCategory.SPIRITS, "2 oz"),
                ing("Triple Sec", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Lemon Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Paper Plane",
            description = "A modern four-equal-parts classic balancing bourbon, bittersweet Aperol, amaro, and lemon.",
            category = CocktailCategory.SOUR,
            baseSpirit = "Whiskey",
            glassware = GlasswareType.COUPE,
            garnish = "Mini paper plane or lemon twist",
            instructions = listOf(
                "Measure equal parts bourbon, Aperol, Amaro Nonino, and fresh lemon juice into a shaker.",
                "Add plenty of ice and shake vigorously until well chilled.",
                "Double-strain into a chilled coupe glass."
            ),
            ingredients = listOf(
                ing("Bourbon", IngredientCategory.SPIRITS, "0.75 oz"),
                ing("Aperol", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Amaro Nonino", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Lemon Juice", IngredientCategory.JUICES_MIXERS, "0.75 oz")
            ),
            isCustom = false
        )
    )

    private val v2AddedRecipes: List<CocktailDraft> = listOf(
        CocktailDraft(
            name = "White Russian",
            description = "Rich, creamy, and indulgent—vodka and coffee liqueur (Kahlúa) layered with silky heavy cream over ice.",
            category = CocktailCategory.CLASSIC,
            baseSpirit = "Vodka",
            glassware = GlasswareType.ROCKS,
            garnish = "",
            instructions = listOf(
                "Fill a rocks glass with ice.",
                "Pour in the vodka and coffee liqueur (such as Kahlúa) and stir gently to combine.",
                "Slowly float the heavy cream over the top, or stir lightly for a swirled finish."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "2 oz"),
                ing("Coffee Liqueur", IngredientCategory.LIQUEURS, "1 oz"),
                ing("Heavy Cream", IngredientCategory.JUICES_MIXERS, "1 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Screwdriver",
            description = "Crisp, sunny, and effortless—chilled vodka paired with bright orange juice over plenty of ice.",
            category = CocktailCategory.REFRESHING,
            baseSpirit = "Vodka",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Orange slice",
            instructions = listOf(
                "Fill a highball glass with ice.",
                "Pour in the vodka and top with chilled orange juice.",
                "Stir gently to combine and garnish with a fresh orange slice."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "2 oz"),
                ing("Orange Juice", IngredientCategory.JUICES_MIXERS, "4 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Mimi",
            description = "Smooth vodka shaken with velvety cream of coconut and bright pineapple juice for a light, tropical sipper.",
            category = CocktailCategory.TROPICAL,
            baseSpirit = "Vodka",
            glassware = GlasswareType.ROCKS,
            garnish = "Pineapple wedge",
            instructions = listOf(
                "Add vodka, cream of coconut, and pineapple juice to a cocktail shaker filled with ice.",
                "Shake vigorously for 12 to 15 seconds until cold and frothy.",
                "Strain over fresh ice in a rocks glass and garnish with a pineapple wedge."
            ),
            ingredients = listOf(
                ing("Vodka", IngredientCategory.SPIRITS, "1.75 oz"),
                ing("Cream of Coconut", IngredientCategory.SYRUPS, "0.5 oz"),
                ing("Pineapple Juice", IngredientCategory.JUICES_MIXERS, "1.75 oz")
            ),
            isCustom = false
        ),
        CocktailDraft(
            name = "Ocean Breeze",
            description = "A vibrant azure tropical cooler blending white rum, sweet almond amaretto, blue curaçao, pineapple juice, and club soda.",
            category = CocktailCategory.TROPICAL,
            baseSpirit = "Rum",
            glassware = GlasswareType.HIGHBALL,
            garnish = "Pineapple wedge & cherry",
            instructions = listOf(
                "Add white rum, amaretto, blue curaçao, and pineapple juice to a shaker filled with ice.",
                "Shake briefly until well chilled.",
                "Strain into a highball glass filled with fresh ice and top with club soda.",
                "Give a gentle stir and garnish with a pineapple wedge and cherry."
            ),
            ingredients = listOf(
                ing("White Rum", IngredientCategory.SPIRITS, "0.75 oz"),
                ing("Amaretto", IngredientCategory.LIQUEURS, "0.75 oz"),
                ing("Blue Curaçao", IngredientCategory.LIQUEURS, "0.5 oz"),
                ing("Pineapple Juice", IngredientCategory.JUICES_MIXERS, "0.5 oz"),
                ing("Club Soda", IngredientCategory.JUICES_MIXERS, "1 oz")
            ),
            isCustom = false
        )
    )

    val initialRecipes: List<CocktailDraft> = v1Recipes + v2AddedRecipes

    fun recipesAddedSince(version: Int): List<CocktailDraft> = buildList {
        if (version < 2) addAll(v2AddedRecipes)
    }
}
