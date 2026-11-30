package com.example.cocktailmanager.domain.model

enum class CocktailCategory(val displayName: String) {
    CLASSIC("Classic"),
    REFRESHING("Refreshing"),
    SPIRIT_FORWARD("Spirit-Forward"),
    SOUR("Sour"),
    TROPICAL("Tropical"),
    SPRITZ("Spritz & Bubbly")
}

enum class GlasswareType(val displayName: String) {
    ROCKS("Rocks Glass"),
    COUPE("Coupe Glass"),
    HIGHBALL("Highball Glass"),
    MARTINI("Martini Glass"),
    COPPER_MUG("Copper Mug"),
    HURRICANE("Hurricane Glass"),
    WINE("Wine Glass")
}

enum class IngredientCategory(val displayName: String) {
    SPIRITS("Spirits"),
    LIQUEURS("Liqueurs & Aperitifs"),
    JUICES_MIXERS("Juices & Mixers"),
    SYRUPS("Syrups & Sweeteners"),
    BITTERS_GARNISH("Bitters & Garnishes")
}

enum class DrinkColor(val displayName: String) {
    AMBER("Amber"),
    RUBY("Ruby"),
    CITRUS("Citrus"),
    LIME("Lime"),
    BLUE("Ocean Blue"),
    BERRY("Berry"),
    PEACH("Sunset"),
    CREAM("Cream"),
    ESPRESSO("Espresso")
}
