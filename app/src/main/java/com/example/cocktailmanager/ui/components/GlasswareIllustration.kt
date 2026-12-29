package com.example.cocktailmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType
import com.example.cocktailmanager.domain.model.StyleOption

@Composable
fun drinkColorSwatch(color: DrinkColor): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (color) {
        DrinkColor.AMBER -> if (isDark) Color(0xFFE89B3C) else Color(0xFFD6811E)
        DrinkColor.RUBY -> if (isDark) Color(0xFFE65363) else Color(0xFFC93446)
        DrinkColor.ROSE -> if (isDark) SpritzAccentDark else SpritzAccentLight
        DrinkColor.PEACH -> if (isDark) Color(0xFFF07852) else Color(0xFFD95932)
        DrinkColor.CITRUS -> if (isDark) Color(0xFFF2BC38) else Color(0xFFDFA112)
        DrinkColor.LIME -> if (isDark) Color(0xFF63C76A) else Color(0xFF3E9E47)
        DrinkColor.TEAL -> if (isDark) TropicalAccentDark else TropicalAccentLight
        DrinkColor.BLUE -> if (isDark) Color(0xFF34B3E8) else Color(0xFF198CC2)
        DrinkColor.INDIGO -> if (isDark) ClassicAccentDark else ClassicAccentLight
        DrinkColor.BERRY -> if (isDark) Color(0xFFB374E0) else Color(0xFF8C4BBF)
        DrinkColor.CREAM -> if (isDark) Color(0xFFEBD9BE) else Color(0xFFCBB18A)
        DrinkColor.ESPRESSO -> if (isDark) Color(0xFF8D5B3A) else Color(0xFF643B20)
    }
}

data class StyleColorPair(
    val container: Color,
    val accent: Color
)

private val ClassicContainerLight = Color(0xFFE6E0F7)
private val ClassicContainerDark = Color(0xFF33284F)
private val ClassicAccentLight = Color(0xFF5B4794)
private val ClassicAccentDark = Color(0xFFC4B5F7)

private val SpiritForwardContainerLight = Color(0xFFFFDBCE)
private val SpiritForwardContainerDark = Color(0xFF5B230B)
private val SpiritForwardAccentLight = Color(0xFF9A4522)
private val SpiritForwardAccentDark = Color(0xFFFFB59A)

private val SourContainerLight = Color(0xFFF5DFAA)
private val SourContainerDark = Color(0xFF3E2F14)
private val SourAccentLight = Color(0xFF9A5E00)
private val SourAccentDark = Color(0xFFF0B429)

private val RefreshingContainerLight = Color(0xFFC8EDD6)
private val RefreshingContainerDark = Color(0xFF1A3E2C)
private val RefreshingAccentLight = Color(0xFF2B6F4B)
private val RefreshingAccentDark = Color(0xFF7ED6A4)

private val TropicalContainerLight = Color(0xFFC6ECEB)
private val TropicalContainerDark = Color(0xFF133B3F)
private val TropicalAccentLight = Color(0xFF007782)
private val TropicalAccentDark = Color(0xFF3FD0C9)

private val SpritzContainerLight = Color(0xFFFFD9E2)
private val SpritzContainerDark = Color(0xFF531B2D)
private val SpritzAccentLight = Color(0xFFC4345D)
private val SpritzAccentDark = Color(0xFFFF8DA9)

fun categoryDefaultColors(category: CocktailCategory, isDark: Boolean): StyleColorPair =
    when (category) {
        CocktailCategory.CLASSIC -> StyleColorPair(
            container = if (isDark) ClassicContainerDark else ClassicContainerLight,
            accent = if (isDark) ClassicAccentDark else ClassicAccentLight
        )
        CocktailCategory.SPIRIT_FORWARD -> StyleColorPair(
            container = if (isDark) SpiritForwardContainerDark else SpiritForwardContainerLight,
            accent = if (isDark) SpiritForwardAccentDark else SpiritForwardAccentLight
        )
        CocktailCategory.SOUR -> StyleColorPair(
            container = if (isDark) SourContainerDark else SourContainerLight,
            accent = if (isDark) SourAccentDark else SourAccentLight
        )
        CocktailCategory.REFRESHING -> StyleColorPair(
            container = if (isDark) RefreshingContainerDark else RefreshingContainerLight,
            accent = if (isDark) RefreshingAccentDark else RefreshingAccentLight
        )
        CocktailCategory.TROPICAL -> StyleColorPair(
            container = if (isDark) TropicalContainerDark else TropicalContainerLight,
            accent = if (isDark) TropicalAccentDark else TropicalAccentLight
        )
        CocktailCategory.SPRITZ -> StyleColorPair(
            container = if (isDark) SpritzContainerDark else SpritzContainerLight,
            accent = if (isDark) SpritzAccentDark else SpritzAccentLight
        )
    }

@Composable
fun categoryContainerColor(category: CocktailCategory): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return categoryDefaultColors(category, isDark).container
}

@Composable
fun categoryAccentColor(category: CocktailCategory): Color {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return categoryDefaultColors(category, isDark).accent
}

@Composable
fun styleOptionAccentColor(option: StyleOption): Color =
    when {
        option.customColor != null -> drinkColorSwatch(option.customColor)
        option.builtInCategory != null -> categoryAccentColor(option.builtInCategory)
        else -> categoryAccentColor(CocktailCategory.CLASSIC)
    }

@Composable
fun GlasswareBadge(
    glassware: GlasswareType,
    category: CocktailCategory,
    modifier: Modifier = Modifier,
    iconColor: DrinkColor? = null,
    size: Dp = 64.dp,
    cornerRadius: Dp = 18.dp
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val customSwatch = iconColor?.let { drinkColorSwatch(it) }
    val containerColor = if (customSwatch != null) {
        lerp(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            customSwatch,
            if (isDark) 0.24f else 0.20f
        )
    } else {
        categoryContainerColor(category)
    }
    val liquidColor = if (customSwatch != null) {
        customSwatch.copy(alpha = 0.72f)
    } else {
        categoryAccentColor(category).copy(alpha = if (isDark) 0.72f else 0.76f)
    }
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        GlasswareIllustration(
            glassware = glassware,
            liquidColor = liquidColor,
            strokeColor = outlineColor,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}

@Composable
fun GlasswareIllustration(
    glassware: GlasswareType,
    liquidColor: Color,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = (w * 0.065f).coerceAtLeast(2.2f)
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when (glassware) {
            GlasswareType.ROCKS -> {
                val liquid = Path().apply {
                    moveTo(w * 0.24f, h * 0.45f)
                    lineTo(w * 0.76f, h * 0.45f)
                    lineTo(w * 0.72f, h * 0.84f)
                    lineTo(w * 0.28f, h * 0.84f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                // Ice cube hint
                drawRoundRect(
                    color = strokeColor.copy(alpha = 0.35f),
                    topLeft = Offset(w * 0.38f, h * 0.50f),
                    size = Size(w * 0.24f, h * 0.22f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = strokeWidth * 0.7f)
                )
                val outline = Path().apply {
                    moveTo(w * 0.20f, h * 0.22f)
                    lineTo(w * 0.27f, h * 0.86f)
                    lineTo(w * 0.73f, h * 0.86f)
                    lineTo(w * 0.80f, h * 0.22f)
                }
                drawPath(outline, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(w * 0.27f, h * 0.78f), Offset(w * 0.73f, h * 0.78f), strokeWidth * 0.6f)
            }

            GlasswareType.MARTINI -> {
                val liquid = Path().apply {
                    moveTo(w * 0.25f, h * 0.30f)
                    lineTo(w * 0.75f, h * 0.30f)
                    lineTo(w * 0.50f, h * 0.56f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                val bowl = Path().apply {
                    moveTo(w * 0.16f, h * 0.20f)
                    lineTo(w * 0.84f, h * 0.20f)
                    lineTo(w * 0.50f, h * 0.56f)
                    close()
                }
                drawPath(bowl, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(w * 0.50f, h * 0.56f), Offset(w * 0.50f, h * 0.88f), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(w * 0.30f, h * 0.88f), Offset(w * 0.70f, h * 0.88f), strokeWidth, StrokeCap.Round)
            }

            GlasswareType.COUPE -> {
                val liquid = Path().apply {
                    moveTo(w * 0.20f, h * 0.34f)
                    lineTo(w * 0.80f, h * 0.34f)
                    cubicTo(w * 0.78f, h * 0.54f, w * 0.64f, h * 0.58f, w * 0.50f, h * 0.58f)
                    cubicTo(w * 0.36f, h * 0.58f, w * 0.22f, h * 0.54f, w * 0.20f, h * 0.34f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                val bowl = Path().apply {
                    moveTo(w * 0.16f, h * 0.26f)
                    cubicTo(w * 0.16f, h * 0.54f, w * 0.34f, h * 0.58f, w * 0.50f, h * 0.58f)
                    cubicTo(w * 0.66f, h * 0.58f, w * 0.84f, h * 0.54f, w * 0.84f, h * 0.26f)
                }
                drawPath(bowl, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.88f), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(w * 0.30f, h * 0.88f), Offset(w * 0.70f, h * 0.88f), strokeWidth, StrokeCap.Round)
            }

            GlasswareType.HIGHBALL -> {
                val liquid = Path().apply {
                    moveTo(w * 0.31f, h * 0.30f)
                    lineTo(w * 0.69f, h * 0.30f)
                    lineTo(w * 0.66f, h * 0.88f)
                    lineTo(w * 0.34f, h * 0.88f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                // Straw
                drawLine(strokeColor.copy(alpha = 0.75f), Offset(w * 0.56f, h * 0.52f), Offset(w * 0.72f, h * 0.10f), strokeWidth * 0.85f, StrokeCap.Round)
                val glass = Path().apply {
                    moveTo(w * 0.28f, h * 0.16f)
                    lineTo(w * 0.33f, h * 0.90f)
                    lineTo(w * 0.67f, h * 0.90f)
                    lineTo(w * 0.72f, h * 0.16f)
                }
                drawPath(glass, color = strokeColor, style = stroke)
            }

            GlasswareType.COPPER_MUG -> {
                val body = Path().apply {
                    moveTo(w * 0.22f, h * 0.32f)
                    lineTo(w * 0.66f, h * 0.32f)
                    lineTo(w * 0.64f, h * 0.84f)
                    lineTo(w * 0.24f, h * 0.84f)
                    close()
                }
                drawPath(body, color = liquidColor)
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(w * 0.22f, h * 0.24f),
                    size = Size(w * 0.44f, h * 0.62f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = stroke
                )
                // Handle
                val handle = Path().apply {
                    moveTo(w * 0.66f, h * 0.36f)
                    cubicTo(w * 0.88f, h * 0.36f, w * 0.88f, h * 0.72f, w * 0.66f, h * 0.72f)
                }
                drawPath(handle, color = strokeColor, style = stroke)
            }

            GlasswareType.HURRICANE -> {
                val liquid = Path().apply {
                    moveTo(w * 0.30f, h * 0.34f)
                    lineTo(w * 0.70f, h * 0.34f)
                    cubicTo(w * 0.78f, h * 0.56f, w * 0.70f, h * 0.74f, w * 0.50f, h * 0.74f)
                    cubicTo(w * 0.30f, h * 0.74f, w * 0.22f, h * 0.56f, w * 0.30f, h * 0.34f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                val outline = Path().apply {
                    moveTo(w * 0.26f, h * 0.16f)
                    cubicTo(w * 0.34f, h * 0.34f, w * 0.20f, h * 0.56f, w * 0.34f, h * 0.72f)
                    quadraticTo(w * 0.50f, h * 0.78f, w * 0.66f, h * 0.72f)
                    cubicTo(w * 0.80f, h * 0.56f, w * 0.66f, h * 0.34f, w * 0.74f, h * 0.16f)
                }
                drawPath(outline, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(w * 0.50f, h * 0.75f), Offset(w * 0.50f, h * 0.90f), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(w * 0.32f, h * 0.90f), Offset(w * 0.68f, h * 0.90f), strokeWidth, StrokeCap.Round)
            }

            GlasswareType.WINE -> {
                val liquid = Path().apply {
                    moveTo(w * 0.26f, h * 0.36f)
                    lineTo(w * 0.74f, h * 0.36f)
                    cubicTo(w * 0.74f, h * 0.56f, w * 0.62f, h * 0.62f, w * 0.50f, h * 0.62f)
                    cubicTo(w * 0.38f, h * 0.62f, w * 0.26f, h * 0.56f, w * 0.26f, h * 0.36f)
                    close()
                }
                drawPath(liquid, color = liquidColor)
                val bowl = Path().apply {
                    moveTo(w * 0.28f, h * 0.16f)
                    cubicTo(w * 0.22f, h * 0.44f, w * 0.32f, h * 0.62f, w * 0.50f, h * 0.62f)
                    cubicTo(w * 0.68f, h * 0.62f, w * 0.78f, h * 0.44f, w * 0.72f, h * 0.16f)
                }
                drawPath(bowl, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.50f, h * 0.88f), strokeWidth, StrokeCap.Round)
                drawLine(strokeColor, Offset(w * 0.32f, h * 0.88f), Offset(w * 0.68f, h * 0.88f), strokeWidth, StrokeCap.Round)
            }
        }
    }
}
