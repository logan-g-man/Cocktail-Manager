package com.example.cocktailmanager.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/**
 * Workaround for Material 3 ModalBottomSheet nested-scroll jitter/bounce (b/486562294):
 * swallows leftover upward scroll/fling deltas (and residual downward deltas after inner
 * scrolling just reached the top) so they never fight the sheet's anchored draggable spring,
 * while keeping swipe-down-to-dismiss working smoothly when dragging from the top.
 */
@Composable
fun rememberBottomSheetNestedScrollConnection(): NestedScrollConnection = remember {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset = when {
            available.y < 0f -> available
            available.y > 0f && consumed.y > 0f -> available
            else -> Offset.Zero
        }

        override suspend fun onPostFling(
            consumed: Velocity,
            available: Velocity
        ): Velocity = when {
            available.y < 0f -> available
            available.y > 0f && consumed.y > 0f -> available
            else -> Velocity.Zero
        }
    }
}

fun Modifier.bottomSheetVerticalScroll(
    state: ScrollState? = null
): Modifier = composed {
    val scrollState = state ?: rememberScrollState()
    val connection = rememberBottomSheetNestedScrollConnection()
    this
        .nestedScroll(connection)
        .verticalScroll(state = scrollState, overscrollEffect = null)
}
