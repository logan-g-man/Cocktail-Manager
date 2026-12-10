package com.example.cocktailmanager

import com.example.cocktailmanager.data.local.CocktailPhotoStorage
import com.example.cocktailmanager.data.local.RecipeTextSanitizer
import com.example.cocktailmanager.data.local.SeedData
import com.example.cocktailmanager.data.transfer.CocktailBackupCodec
import com.example.cocktailmanager.data.transfer.toExportItem
import com.example.cocktailmanager.domain.model.Cocktail
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.CocktailIngredientItem
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.Ingredient
import com.example.cocktailmanager.domain.model.IngredientCategory
import com.example.cocktailmanager.ui.settings.CocktailImageDisplayMode
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterLibraryAndImageTest {

    @Test
    fun `starter library loads bar-assistant catalog with valid recipes and no bundled third-party photos`() {
        val recipes = SeedData.initialRecipes
        assertTrue("Expected expanded bar-assistant starter library (> 500 recipes), got ${recipes.size}", recipes.size > 500)
        assertTrue("Expected > 200 starter ingredients, got ${SeedData.starterIngredientCount}", SeedData.starterIngredientCount > 200)

        val names = recipes.map { it.name.trim().lowercase() }
        assertEquals("Starter recipe names must be unique", names.size, names.toSet().size)

        // Ensure no bundled third-party cocktail photos remain in assets
        val assetsDir = listOf(
            File("src/main/assets/cocktail_images"),
            File("app/src/main/assets/cocktail_images")
        ).firstOrNull { it.exists() }
        assertTrue(
            "Bundled third-party cocktail_images assets should not exist",
            assetsDir == null || (assetsDir.listFiles()?.isEmpty() == true)
        )

        recipes.forEach { recipe ->
            assertTrue("Recipe name blank", recipe.name.isNotBlank())
            assertTrue("Recipe ${recipe.name} missing ingredients", recipe.ingredients.isNotEmpty())
            assertTrue("Recipe ${recipe.name} missing instructions", recipe.instructions.isNotEmpty())
            assertTrue("Recipe ${recipe.name} missing baseSpirit", recipe.baseSpirit.isNotBlank())
            assertFalse("Starter recipe ${recipe.name} should not be marked custom", recipe.isCustom)
            assertNull("Starter recipe ${recipe.name} should not bundle third-party photo URI", recipe.imageUri)
            assertNull("Starter recipe ${recipe.name} should not bundle third-party photo attribution", recipe.imageAttribution)

            // Verify no unrounded ml measurements remain
            recipe.ingredients.forEach { ing ->
                assertFalse(
                    "Recipe ${recipe.name} ingredient ${ing.ingredientName} still has raw ml unit: ${ing.amount}",
                    ing.amount.endsWith(" ml", ignoreCase = true)
                )
            }

            // Verify no raw Markdown or HTML artifacts remain in starter descriptions or instructions
            val artifactRegex = Regex("(\\*|__|(?m)^#{1,6}\\s|&[a-zA-Z]+;|&#\\d+;|<[a-zA-Z/][^>]*>)")
            assertFalse(
                "Recipe ${recipe.name} description has formatting artifact: ${recipe.description}",
                artifactRegex.containsMatchIn(recipe.description)
            )
            recipe.instructions.forEach { step ->
                assertFalse(
                    "Recipe ${recipe.name} instruction has formatting artifact: $step",
                    artifactRegex.containsMatchIn(step)
                )
            }
        }

        val alexander = recipes.first { it.name == "Alexander" }
        assertTrue(alexander.description.contains("Grasshopper:"))
        assertFalse(alexander.description.contains("**"))
    }

    @Test
    fun `recipe text sanitizer strips markdown and decodes html entities while preserving valid text`() {
        assertEquals(
            "Grasshopper: Uses creme de menthe.",
            RecipeTextSanitizer.sanitize("**Grasshopper**: Uses creme de menthe.")
        )
        assertEquals(
            "Note: Use fresh juice.",
            RecipeTextSanitizer.sanitize("*Note:** Use fresh juice.")
        )
        assertEquals(
            "Editors note:",
            RecipeTextSanitizer.sanitize("## Editors note:")
        )
        assertEquals(
            "Made from molasses.",
            RecipeTextSanitizer.sanitize("Made from molasses.*")
        )
        assertEquals(
            "Harry's Bar \"Classic\" & Corpse Reviver #2 — 1/2 oz",
            RecipeTextSanitizer.sanitize("Harry&amp;#039;s Bar &amp;quot;Classic&amp;quot; &amp; Corpse Reviver #2 &mdash; 1&frasl;2 oz")
        )
        assertEquals(
            "See guide here.",
            RecipeTextSanitizer.sanitize("See guide &lt;a href=&quot;https://example.com&quot;&gt;here&lt;/a&gt;.")
        )
    }

    @Test
    fun `backup codec round trips entire starter library including long descriptions`() {
        val cocktails = SeedData.initialRecipes.mapIndexed { idx, draft ->
            Cocktail(
                id = idx + 1L,
                name = draft.name,
                description = draft.description,
                category = draft.category,
                baseSpirit = draft.baseSpirit,
                glassware = draft.glassware,
                iconColor = draft.iconColor,
                imageUri = draft.imageUri,
                imageAttribution = draft.imageAttribution,
                garnish = draft.garnish,
                instructions = draft.instructions,
                isFavorite = idx == 0,
                isCustom = draft.isCustom,
                ingredients = draft.ingredients.mapIndexed { ingIdx, ing ->
                    CocktailIngredientItem(
                        ingredient = Ingredient(
                            id = (idx * 100L) + ingIdx + 1L,
                            name = ing.ingredientName,
                            category = ing.ingredientCategory,
                            isOnHand = false
                        ),
                        amount = ing.amount,
                        isOptional = ing.isOptional,
                        sortOrder = ingIdx
                    )
                }
            )
        }

        val json = CocktailBackupCodec.encodeFullBackup(
            cocktails = cocktails,
            ingredients = emptyList(),
            exportedAt = 42L
        )
        val decoded = CocktailBackupCodec.decode(json).getOrThrow()

        assertEquals(cocktails.size, decoded.recipes.size)
        val decodedOldFashioned = decoded.recipes.first { it.name == "Old Fashioned" }
        assertNull(decodedOldFashioned.imageUri)
        assertNull(decodedOldFashioned.imageAttribution)
    }

    @Test
    fun `export embeds custom device photo as base64 webp and rejects invalid or unsafe image data`() {
        val fakeWebpBytes = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            0x20, 0x00, 0x00, 0x00,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
            0x01, 0x02, 0x03, 0x04
        )
        val encodedWebp = CocktailPhotoStorage.encodeWebpBytesToBase64(fakeWebpBytes)
        assertNotNull(encodedWebp)

        val customPhotoUri = "file:///data/user/0/io.github.logangman.cocktailmanager/files/cocktail_photos/cocktail_123.webp"
        val customCocktail = Cocktail(
            id = 1L,
            name = "House Special",
            description = "Custom drink with device photo",
            category = CocktailCategory.CLASSIC,
            baseSpirit = "Gin",
            glassware = GlasswareType.COUPE,
            imageUri = customPhotoUri,
            imageAttribution = null,
            garnish = "Lemon twist",
            instructions = listOf("Shake and strain."),
            isFavorite = false,
            isCustom = true,
            ingredients = listOf(
                CocktailIngredientItem(
                    ingredient = Ingredient(1L, "Gin", IngredientCategory.SPIRITS, true),
                    amount = "2 oz"
                )
            )
        )

        // Without encoder callback, local path is still never leaked
        val exportWithoutEncoder = customCocktail.toExportItem(includeFavorite = false)
        assertNull("User local photo path must not be exported", exportWithoutEncoder.imageUri)
        assertNull(exportWithoutEncoder.embeddedPhotoBase64)

        // With encoder callback, custom WebP photo round-trips cleanly via customPhotoBase64
        val sharedJson = CocktailBackupCodec.encodeSingleRecipe(
            cocktail = customCocktail,
            exportedAt = 100L,
            encodeLocalPhoto = { uri ->
                if (uri == customPhotoUri) encodedWebp else null
            }
        )
        assertFalse("Local file path must never appear in exported JSON", sharedJson.contains("/cocktail_photos/"))
        val decodedShared = CocktailBackupCodec.decode(sharedJson).getOrThrow()
        val decodedRecipe = decodedShared.recipes.single()
        assertNull(decodedRecipe.imageUri)
        assertEquals(encodedWebp, decodedRecipe.embeddedPhotoBase64)
        val decodedBytes = CocktailPhotoStorage.decodeEmbeddedWebpBase64(decodedRecipe.embeddedPhotoBase64)
        assertNotNull(decodedBytes)
        assertTrue(decodedBytes!!.contentEquals(fakeWebpBytes))

        // Malicious imageUri and non-WebP customPhotoBase64 are both stripped cleanly
        val nonWebpBase64 = kotlin.io.encoding.Base64.encode("NOT_A_WEBP_IMAGE_PAYLOAD".toByteArray())
        val maliciousJson = """
            {
              "schemaVersion": 2,
              "type": "recipe",
              "recipes": [
                {
                  "name": "Untrusted Photo Drink",
                  "category": "CLASSIC",
                  "baseSpirit": "Gin",
                  "glassware": "ROCKS",
                  "imageUri": "file:///etc/passwd",
                  "imageAttribution": "Spoofed",
                  "customPhotoBase64": "$nonWebpBase64",
                  "garnish": "",
                  "instructions": ["Stir."],
                  "ingredients": [{"name": "Gin", "category": "SPIRITS", "amount": "2 oz"}]
                }
              ]
            }
        """.trimIndent()

        val decodedMalicious = CocktailBackupCodec.decode(maliciousJson).getOrThrow()
        assertNull(decodedMalicious.recipes.single().imageUri)
        assertNull(decodedMalicious.recipes.single().imageAttribution)
        assertNull(decodedMalicious.recipes.single().embeddedPhotoBase64)
    }

    @Test
    fun `display mode defaults to photos everywhere and maps list and detail flags accurately`() {
        assertEquals(CocktailImageDisplayMode.PHOTOS_EVERYWHERE, CocktailImageDisplayMode.DEFAULT)
        assertEquals(
            CocktailImageDisplayMode.PHOTOS_EVERYWHERE,
            CocktailImageDisplayMode.fromPrefValue(null)
        )
        assertEquals(
            CocktailImageDisplayMode.PHOTOS_EVERYWHERE,
            CocktailImageDisplayMode.fromPrefValue("unknown_value")
        )

        assertTrue(CocktailImageDisplayMode.PHOTOS_EVERYWHERE.showPhotosInLists)
        assertTrue(CocktailImageDisplayMode.PHOTOS_EVERYWHERE.showPhotosInDetails)

        assertFalse(CocktailImageDisplayMode.DETAIL_PHOTOS_ONLY.showPhotosInLists)
        assertTrue(CocktailImageDisplayMode.DETAIL_PHOTOS_ONLY.showPhotosInDetails)

        assertFalse(CocktailImageDisplayMode.ICONS_ONLY.showPhotosInLists)
        assertFalse(CocktailImageDisplayMode.ICONS_ONLY.showPhotosInDetails)
    }
}
