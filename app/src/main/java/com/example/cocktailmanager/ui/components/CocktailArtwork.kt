package com.example.cocktailmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.cocktailmanager.domain.model.CocktailCategory
import com.example.cocktailmanager.domain.model.DrinkColor
import com.example.cocktailmanager.domain.model.GlasswareType

@Composable
fun CocktailThumbnail(
    imageUri: String?,
    glassware: GlasswareType,
    category: CocktailCategory,
    showPhoto: Boolean,
    modifier: Modifier = Modifier,
    iconColor: DrinkColor? = null,
    contentDescription: String? = null,
    size: Dp = 60.dp,
    cornerRadius: Dp = 16.dp
) {
    val cleanUri = imageUri?.trim()?.takeIf { it.isNotEmpty() }
    var loadFailed by remember(cleanUri) { mutableStateOf(false) }

    if (!showPhoto || cleanUri == null || loadFailed) {
        GlasswareBadge(
            glassware = glassware,
            category = category,
            iconColor = iconColor,
            size = size,
            cornerRadius = cornerRadius,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val request = remember(context, cleanUri) {
        ImageRequest.Builder(context)
            .data(cleanUri)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        GlasswareBadge(
            glassware = glassware,
            category = category,
            iconColor = iconColor,
            size = size,
            cornerRadius = cornerRadius
        )
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onError = { loadFailed = true },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun CocktailHeroPhoto(
    imageUri: String,
    cocktailName: String,
    attribution: String?,
    modifier: Modifier = Modifier,
    height: Dp = 240.dp,
    cornerRadius: Dp = 22.dp,
    onLoadFailed: () -> Unit = {}
) {
    val context = LocalContext.current
    val request = remember(context, imageUri) {
        ImageRequest.Builder(context)
            .data(imageUri)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        AsyncImage(
            model = request,
            contentDescription = "$cocktailName photo",
            contentScale = ContentScale.Crop,
            onError = { onLoadFailed() },
            modifier = Modifier.fillMaxSize()
        )

        if (!attribution.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Photo: $attribution",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
