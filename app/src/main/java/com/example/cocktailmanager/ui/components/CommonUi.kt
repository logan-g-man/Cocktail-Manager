package com.example.cocktailmanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.cocktailmanager.domain.model.CocktailMatch
import com.example.cocktailmanager.domain.model.CocktailMatchStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MatchStatusBadge(
    match: CocktailMatch,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val (baseContainerColor, baseContentColor, icon, text) = when (match.status) {
        CocktailMatchStatus.CAN_MAKE -> Quadruple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.CheckCircle,
            "Ready to make"
        )
        CocktailMatchStatus.ALMOST_THERE -> Quadruple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.Schedule,
            "Missing ${match.missingCount}"
        )
        CocktailMatchStatus.MISSING_MORE -> Quadruple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.LocalBar,
            "${match.onHandRequiredCount}/${match.requiredCount} on hand"
        )
    }

    val containerColor = if (selected) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        baseContainerColor
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        baseContentColor
    }
    val border = if (selected) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
    } else {
        null
    }

    val badgeContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = containerColor,
            contentColor = contentColor,
            border = border,
            content = badgeContent
        )
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = containerColor,
            contentColor = contentColor,
            border = border,
            content = badgeContent
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onActionClick) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

class OutsideTapFocusController {
    private class TargetState {
        var boundsInRoot: Rect? = null
        var isFocused: Boolean = false
    }

    var containerOriginInRoot: Offset = Offset.Zero
    private val targets = mutableMapOf<Any, TargetState>()

    internal fun updateBounds(key: Any, bounds: Rect) {
        targets.getOrPut(key) { TargetState() }.boundsInRoot = bounds
    }

    internal fun updateFocus(key: Any, isFocused: Boolean) {
        targets.getOrPut(key) { TargetState() }.isFocused = isFocused
    }

    internal fun unregister(key: Any) {
        targets.remove(key)
    }

    internal val hasFocusedTarget: Boolean
        get() = targets.values.any { it.isFocused }

    internal fun containsPoint(pointInRoot: Offset): Boolean =
        targets.values.any { target ->
            val bounds = target.boundsInRoot
            bounds != null && bounds.contains(pointInRoot)
        }
}

@Composable
fun rememberOutsideTapFocusController(): OutsideTapFocusController =
    remember { OutsideTapFocusController() }

fun Modifier.clearFocusOnOutsideTap(
    controller: OutsideTapFocusController,
    focusManager: FocusManager
): Modifier = this
    .onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) {
            controller.containerOriginInRoot = coordinates.positionInRoot()
        }
    }
    .pointerInput(controller, focusManager) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            if (!controller.hasFocusedTarget) return@awaitEachGesture
            val downInRoot = down.position + controller.containerOriginInRoot
            if (controller.containsPoint(downInRoot)) return@awaitEachGesture

            var dragged = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > touchSlop) {
                    dragged = true
                }
                if (change.changedToUpIgnoreConsumed()) {
                    // Only clear focus on an unconsumed tap outside any focus target so
                    // scrolling and tapping interactive controls (like suggestion chips) work cleanly.
                    if (!dragged && !change.isConsumed && controller.hasFocusedTarget) {
                        val upInRoot = change.position + controller.containerOriginInRoot
                        if (!controller.containsPoint(upInRoot)) {
                            focusManager.clearFocus()
                        }
                    }
                    break
                }
                if (!change.pressed) break
            }
        }
    }

@Composable
fun Modifier.outsideTapFocusTarget(
    controller: OutsideTapFocusController
): Modifier {
    val key = remember { Any() }
    DisposableEffect(controller, key) {
        onDispose { controller.unregister(key) }
    }
    return this
        .onGloballyPositioned { coordinates ->
            if (coordinates.isAttached) {
                controller.updateBounds(key, coordinates.boundsInRoot())
            }
        }
        .onFocusChanged { state ->
            controller.updateFocus(key, state.hasFocus)
        }
}

/**
 * Ensures the decorated input field scrolls into view above the soft keyboard when focused,
 * while the IME animates open, and while its size/content grows (e.g. multiline fields).
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(
    extraBottomMargin: Dp = 28.dp,
    scrollKey: Any? = null
): Modifier = composed {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var isFocused by remember { mutableStateOf(false) }
    var layoutSize by remember { mutableStateOf(IntSize.Zero) }

    suspend fun requestVisible() {
        val extraPx = with(density) { extraBottomMargin.toPx() }
        val rect = if (layoutSize.width > 0 && layoutSize.height > 0) {
            Rect(
                left = 0f,
                top = 0f,
                right = layoutSize.width.toFloat(),
                bottom = layoutSize.height.toFloat() + extraPx
            )
        } else {
            null
        }
        bringIntoViewRequester.bringIntoView(rect)
    }

    LaunchedEffect(isFocused, imeBottomPx, scrollKey, layoutSize) {
        if (isFocused) {
            if (imeBottomPx > 0) {
                withFrameNanos { }
                requestVisible()
            } else {
                delay(80)
                requestVisible()
            }
        }
    }

    this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onSizeChanged { layoutSize = it }
        .onFocusEvent { focusState ->
            val nowFocused = focusState.isFocused
            val gained = nowFocused && !isFocused
            isFocused = nowFocused
            if (gained) {
                coroutineScope.launch {
                    withFrameNanos { }
                    requestVisible()
                }
            }
        }
}
