package com.example.cocktailmanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.ui.theme.CocktailManagerTheme
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val THUMB_HIDE_DELAY_MS = 1_400L
private const val BUBBLE_HIDE_AFTER_FLING_DELAY_MS = 450L
private const val FAST_SCROLL_ITEMS_PER_SECOND = 6.5f
private const val FAST_SCROLL_MIN_DISPLACEMENT_ITEMS = 2.0f

/**
 * Extracts a normalized fast-scroll section label (A-Z, or "#" for non-letters/blank)
 * from an item name.
 */
fun fastScrollSectionLabel(name: String): String {
    val trimmed = name.trimStart()
    if (trimmed.isEmpty()) return "#"
    val firstChar = trimmed.first()
    val baseChar = Normalizer.normalize(firstChar.toString(), Normalizer.Form.NFD)
        .firstOrNull { it.category != CharCategory.NON_SPACING_MARK }
        ?: firstChar
    return if (baseChar.isLetter()) {
        baseChar.uppercaseChar().toString()
    } else {
        "#"
    }
}

/**
 * Computes a normalized 0f..1f scroll progress fraction from list layout metrics.
 */
internal fun computeFastScrollFraction(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    firstItemSizeWithSpacing: Int,
    totalItemsCount: Int,
    estimatedVisibleItems: Float,
    canScrollBackward: Boolean,
    canScrollForward: Boolean
): Float {
    if (totalItemsCount <= 1 || (!canScrollBackward && !canScrollForward)) return 0f
    if (!canScrollBackward) return 0f
    if (!canScrollForward) return 1f

    val safeItemSize = firstItemSizeWithSpacing.coerceAtLeast(1).toFloat()
    val exactIndex = firstVisibleItemIndex + (firstVisibleItemScrollOffset / safeItemSize)
    val maxScrollableIndex = (totalItemsCount - estimatedVisibleItems.coerceAtLeast(1f)).coerceAtLeast(1f)
    return (exactIndex / maxScrollableIndex).coerceIn(0f, 1f)
}

/**
 * Maps a 0f..1f drag fraction onto a LazyColumn index, accounting for leading header items.
 * Dragging all the way to 0f snaps to index 0 so leading headers (e.g. search bar) stay accessible.
 */
internal fun fractionToListIndex(
    fraction: Float,
    itemCount: Int,
    headerItemCount: Int
): Int {
    if (itemCount <= 0) return 0
    val clamped = fraction.coerceIn(0f, 1f)
    if (clamped <= 0f) return 0
    val safeHeaders = headerItemCount.coerceAtLeast(0)
    val recipeIndex = fractionToDataIndex(clamped, itemCount)
    return safeHeaders + recipeIndex
}

/**
 * Maps a 0f..1f fraction onto a 0-based index within the data items list.
 */
internal fun fractionToDataIndex(
    fraction: Float,
    itemCount: Int
): Int {
    if (itemCount <= 1) return 0
    return (fraction.coerceIn(0f, 1f) * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
}

/**
 * Chooses the data item index that best represents the thumb's current position during normal scrolling,
 * interpolating smoothly from the top visible data item (near the top) to the bottom visible data item
 * (near the bottom) so the popup letter reaches both the first and last letters naturally.
 */
internal fun resolveVisibleDataIndex(
    firstVisibleDataIndex: Int,
    lastVisibleDataIndex: Int,
    scrollFraction: Float,
    itemCount: Int
): Int {
    if (itemCount <= 1) return 0
    val safeFirst = firstVisibleDataIndex.coerceIn(0, itemCount - 1)
    val safeLast = lastVisibleDataIndex.coerceIn(safeFirst, itemCount - 1)
    val interpolated = safeFirst + ((safeLast - safeFirst) * scrollFraction.coerceIn(0f, 1f)).roundToInt()
    return interpolated.coerceIn(0, itemCount - 1)
}

@Composable
fun LazyListFastScroller(
    listState: LazyListState,
    itemCount: Int,
    sectionLabelForItem: (Int) -> String,
    modifier: Modifier = Modifier,
    headerItemCount: Int = 0,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    minItemsToEnable: Int = 12,
    onDragStart: () -> Unit = {},
    onScrollToListIndex: ((Int) -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentItemCount by rememberUpdatedState(itemCount)
    val currentHeaderCount by rememberUpdatedState(headerItemCount.coerceAtLeast(0))
    val currentSectionLabelForItem by rememberUpdatedState(sectionLabelForItem)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnScrollToListIndex by rememberUpdatedState(onScrollToListIndex)

    val isEnabled by remember(minItemsToEnable) {
        derivedStateOf {
            currentItemCount >= minItemsToEnable &&
                (listState.canScrollForward || listState.canScrollBackward)
        }
    }

    val scrollFraction by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) return@derivedStateOf 0f

            val spacing = layoutInfo.mainAxisItemSpacing
            val firstItemSize = visibleItems.first().size + spacing
            val avgItemSize = visibleItems
                .map { it.size + spacing }
                .average()
                .toFloat()
                .coerceAtLeast(1f)
            val usableViewport = (
                layoutInfo.viewportEndOffset -
                    layoutInfo.viewportStartOffset -
                    layoutInfo.beforeContentPadding -
                    layoutInfo.afterContentPadding
                ).coerceAtLeast(1)
            val estimatedVisible = (usableViewport / avgItemSize).coerceAtLeast(1f)

            computeFastScrollFraction(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                firstItemSizeWithSpacing = firstItemSize,
                totalItemsCount = layoutInfo.totalItemsCount,
                estimatedVisibleItems = estimatedVisible,
                canScrollBackward = listState.canScrollBackward,
                canScrollForward = listState.canScrollForward
            )
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var isThumbVisible by remember { mutableStateOf(false) }
    var isFastFlinging by remember { mutableStateOf(false) }
    var lastHapticLabel by remember { mutableStateOf<String?>(null) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var lastRequestedListIndex by remember { mutableStateOf<Int?>(null) }

    // Keep track of scroll activity and fast-scroll speed without causing outer recompositions.
    LaunchedEffect(listState, isEnabled) {
        if (!isEnabled) {
            isThumbVisible = false
            isFastFlinging = false
            isDragging = false
            return@LaunchedEffect
        }

        var lastExactPosition: Float? = null
        var lastTimestampNs = 0L
        var gestureStartPosition: Float? = null

        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
            val itemSpan = ((firstVisible?.size ?: 1) + layoutInfo.mainAxisItemSpacing).coerceAtLeast(1)
            val exactPos = listState.firstVisibleItemIndex +
                (listState.firstVisibleItemScrollOffset / itemSpan.toFloat())
            listState.isScrollInProgress to exactPos
        }.collect { (scrolling, exactPos) ->
            val nowNs = System.nanoTime()
            if (scrolling) {
                isThumbVisible = true
                if (gestureStartPosition == null) {
                    gestureStartPosition = exactPos
                }
                val prevPos = lastExactPosition
                if (prevPos != null && lastTimestampNs > 0L) {
                    val dtSec = (nowNs - lastTimestampNs) / 1_000_000_000f
                    if (dtSec >= 0.008f) {
                        val speedItemsPerSec = abs(exactPos - prevPos) / dtSec
                        val totalGestureDisplacement = abs(exactPos - (gestureStartPosition ?: exactPos))
                        if (speedItemsPerSec >= FAST_SCROLL_ITEMS_PER_SECOND &&
                            totalGestureDisplacement >= FAST_SCROLL_MIN_DISPLACEMENT_ITEMS
                        ) {
                            isFastFlinging = true
                        }
                    }
                }
                lastExactPosition = exactPos
                lastTimestampNs = nowNs
            } else {
                lastExactPosition = null
                lastTimestampNs = 0L
                gestureStartPosition = null
            }
        }
    }

    // Auto-hide the thumb after inactivity once scrolling and dragging have ended.
    LaunchedEffect(listState.isScrollInProgress, isDragging, isThumbVisible) {
        if (!isThumbVisible) return@LaunchedEffect
        if (!listState.isScrollInProgress && !isDragging) {
            delay(THUMB_HIDE_DELAY_MS)
            if (!listState.isScrollInProgress && !isDragging) {
                isThumbVisible = false
            }
        }
    }

    // Fade out the fling letter bubble shortly after a fast fling settles.
    LaunchedEffect(listState.isScrollInProgress, isFastFlinging) {
        if (!isFastFlinging) return@LaunchedEffect
        if (!listState.isScrollInProgress) {
            delay(BUBBLE_HIDE_AFTER_FLING_DELAY_MS)
            if (!listState.isScrollInProgress) {
                isFastFlinging = false
            }
        }
    }

    if (!isEnabled) return

    val activeFraction = if (isDragging) dragFraction else scrollFraction

    val activeLabel by remember {
        derivedStateOf {
            val count = currentItemCount
            if (count <= 0) return@derivedStateOf ""

            val dataIndex = if (isDragging) {
                fractionToDataIndex(dragFraction, count)
            } else {
                val headers = currentHeaderCount
                val visibleDataIndices = listState.layoutInfo.visibleItemsInfo
                    .asSequence()
                    .map { it.index - headers }
                    .filter { it in 0 until count }
                    .toList()
                if (visibleDataIndices.isEmpty()) {
                    0
                } else {
                    resolveVisibleDataIndex(
                        firstVisibleDataIndex = visibleDataIndices.first(),
                        lastVisibleDataIndex = visibleDataIndices.last(),
                        scrollFraction = scrollFraction,
                        itemCount = count
                    )
                }
            }
            currentSectionLabelForItem(dataIndex)
        }
    }

    val showBubble = (isDragging || isFastFlinging) && activeLabel.isNotEmpty()
    val thumbAlpha by animateFloatAsState(
        targetValue = if (isThumbVisible || isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = if (isThumbVisible || isDragging) 150 else 280),
        label = "fastScrollThumbAlpha"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = tween(durationMillis = 120),
        label = "fastScrollThumbWidth"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 56.dp else 46.dp,
        animationSpec = tween(durationMillis = 120),
        label = "fastScrollThumbHeight"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging || isFastFlinging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "fastScrollThumbColor"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = topPadding, bottom = bottomPadding)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        val usableTrackPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val latestUsableTrackPx by rememberUpdatedState(usableTrackPx)
        val latestThumbHeightPx by rememberUpdatedState(thumbHeightPx)

        val thumbOffsetYPx = (activeFraction.coerceIn(0f, 1f) * usableTrackPx).roundToInt()

        val bubbleSize = 56.dp
        val bubbleSizePx = with(density) { bubbleSize.toPx() }
        val maxBubbleOffsetYPx = (trackHeightPx - bubbleSizePx).coerceAtLeast(0f)
        val bubbleOffsetYPx = (thumbOffsetYPx + (thumbHeightPx - bubbleSizePx) / 2f)
            .coerceIn(0f, maxBubbleOffsetYPx)
            .roundToInt()

        fun scrubToPointerY(pointerY: Float) {
            val currentTrack = latestUsableTrackPx
            val currentThumbHeight = latestThumbHeightPx
            val newFraction = ((pointerY - currentThumbHeight / 2f) / currentTrack).coerceIn(0f, 1f)
            dragFraction = newFraction
            val count = currentItemCount
            if (count <= 0) return

            val dataIndex = fractionToDataIndex(newFraction, count)
            val label = currentSectionLabelForItem(dataIndex)
            if (label.isNotEmpty() && label != lastHapticLabel) {
                if (lastHapticLabel != null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                lastHapticLabel = label
            }

            val targetListIndex = fractionToListIndex(
                fraction = newFraction,
                itemCount = count,
                headerItemCount = currentHeaderCount
            )
            if (targetListIndex != lastRequestedListIndex) {
                lastRequestedListIndex = targetListIndex
                currentOnScrollToListIndex?.invoke(targetListIndex)
                scrollJob?.cancel()
                scrollJob = coroutineScope.launch {
                    listState.scrollToItem(targetListIndex)
                }
            }
        }

        // Floating first-letter bubble positioned to the start of the thumb.
        AnimatedVisibility(
            visible = showBubble,
            enter = fadeIn(tween(120)) + scaleIn(
                initialScale = 0.78f,
                transformOrigin = TransformOrigin(1f, 0.5f),
                animationSpec = tween(140)
            ),
            exit = fadeOut(tween(180)) + scaleOut(
                targetScale = 0.78f,
                transformOrigin = TransformOrigin(1f, 0.5f),
                animationSpec = tween(180)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 28.dp)
                .offset { IntOffset(x = 0, y = bubbleOffsetYPx) }
        ) {
            FastScrollSectionBubble(
                letter = activeLabel,
                size = bubbleSize
            )
        }

        // Trailing-edge touch strip (kept at 32dp wide so it clears card action buttons like favorites).
        val interactiveModifier = if (isThumbVisible || isDragging) {
            Modifier.pointerInput(listState) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    isThumbVisible = true
                    lastHapticLabel = null
                    lastRequestedListIndex = null
                    currentOnDragStart()
                    scrubToPointerY(down.position.y)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChange().y != 0f) {
                            change.consume()
                            scrubToPointerY(change.position.y)
                        }
                    }

                    isDragging = false
                    lastHapticLabel = null
                    lastRequestedListIndex = null
                }
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .width(32.dp)
                .then(interactiveModifier)
                .semantics {
                    contentDescription = if (activeLabel.isNotEmpty()) {
                        "Fast scroll, letter $activeLabel"
                    } else {
                        "Fast scroll"
                    }
                }
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp)
                    .offset { IntOffset(x = 0, y = thumbOffsetYPx) }
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .alpha(thumbAlpha),
                shape = RoundedCornerShape(50),
                color = thumbColor,
                shadowElevation = if (isDragging) 4.dp else 0.dp
            ) {}
        }
    }
}

@Composable
private fun FastScrollSectionBubble(
    letter: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(
            topStart = 28.dp,
            topEnd = 28.dp,
            bottomStart = 28.dp,
            bottomEnd = 6.dp
        ),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = letter,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Preview(name = "Fast Scroll Bubble - Dark", showBackground = true)
@Composable
private fun FastScrollPreviewDark() {
    CocktailManagerTheme(darkTheme = true, dynamicColor = false) {
        FastScrollPreviewContent()
    }
}

@Preview(name = "Fast Scroll Bubble - Light", showBackground = true)
@Composable
private fun FastScrollPreviewLight() {
    CocktailManagerTheme(darkTheme = false, dynamicColor = false) {
        FastScrollPreviewContent()
    }
}

@Composable
private fun FastScrollPreviewContent() {
    val sampleCocktails = remember {
        listOf(
            "Aviation", "Boulevardier", "Corpse Reviver #2", "Daiquiri",
            "Espresso Martini", "French 75", "Gimlet", "Hemingway Daiquiri",
            "Last Word", "Manhattan", "Margarita", "Martini", "Mojito",
            "Negroni", "Old Fashioned", "Paper Plane", "Sazerac", "Vesper"
        )
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = 9)
    Surface(color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(sampleCocktails) { name ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
            ) {
                FastScrollSectionBubble(
                    letter = "M",
                    size = 56.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 24.dp)
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(10.dp)
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp
                ) {}
            }
        }
    }
}
