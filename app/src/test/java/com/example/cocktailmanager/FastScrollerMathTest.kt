package com.example.cocktailmanager

import com.example.cocktailmanager.ui.components.computeFastScrollFraction
import com.example.cocktailmanager.ui.components.fastScrollSectionLabel
import com.example.cocktailmanager.ui.components.fractionToDataIndex
import com.example.cocktailmanager.ui.components.fractionToListIndex
import com.example.cocktailmanager.ui.components.resolveVisibleDataIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class FastScrollerMathTest {

    @Test
    fun `fastScrollSectionLabel normalizes letters, whitespace, accents, and symbols`() {
        assertEquals("M", fastScrollSectionLabel("Margarita"))
        assertEquals("N", fastScrollSectionLabel("negroni"))
        assertEquals("A", fastScrollSectionLabel("   Aviation"))
        assertEquals("A", fastScrollSectionLabel("À la Louisiane"))
        assertEquals("E", fastScrollSectionLabel("Éclair Martini"))
        assertEquals("#", fastScrollSectionLabel("20th Century"))
        assertEquals("#", fastScrollSectionLabel("75"))
        assertEquals("#", fastScrollSectionLabel("!Special"))
        assertEquals("#", fastScrollSectionLabel(""))
        assertEquals("#", fastScrollSectionLabel("   "))
    }

    @Test
    fun `fractionToDataIndex maps boundaries and clamps safely`() {
        assertEquals(0, fractionToDataIndex(0f, 100))
        assertEquals(0, fractionToDataIndex(-0.5f, 100))
        assertEquals(99, fractionToDataIndex(1f, 100))
        assertEquals(99, fractionToDataIndex(1.5f, 100))
        assertEquals(50, fractionToDataIndex(0.5f, 101))
        assertEquals(0, fractionToDataIndex(0.5f, 1))
        assertEquals(0, fractionToDataIndex(0.5f, 0))
    }

    @Test
    fun `fractionToListIndex accounts for dynamic header counts and snaps top to 0`() {
        // 3 headers (search, filter chips, results header)
        assertEquals(0, fractionToListIndex(0f, itemCount = 50, headerItemCount = 3))
        assertEquals(3, fractionToListIndex(0.001f, itemCount = 50, headerItemCount = 3))
        assertEquals(52, fractionToListIndex(1f, itemCount = 50, headerItemCount = 3))

        // 5 headers (active shelf bar + active filter summary enabled)
        assertEquals(0, fractionToListIndex(0f, itemCount = 50, headerItemCount = 5))
        assertEquals(5, fractionToListIndex(0.001f, itemCount = 50, headerItemCount = 5))
        assertEquals(54, fractionToListIndex(1f, itemCount = 50, headerItemCount = 5))

        // Empty list
        assertEquals(0, fractionToListIndex(0.5f, itemCount = 0, headerItemCount = 4))
    }

    @Test
    fun `computeFastScrollFraction handles top, bottom, middle, and non-scrollable lists`() {
        // Non-scrollable
        assertEquals(
            0f,
            computeFastScrollFraction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                firstItemSizeWithSpacing = 200,
                totalItemsCount = 3,
                estimatedVisibleItems = 5f,
                canScrollBackward = false,
                canScrollForward = false
            ),
            0.0001f
        )

        // At top
        assertEquals(
            0f,
            computeFastScrollFraction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                firstItemSizeWithSpacing = 200,
                totalItemsCount = 104,
                estimatedVisibleItems = 4f,
                canScrollBackward = false,
                canScrollForward = true
            ),
            0.0001f
        )

        // Midpoint: 100 scrollable indices, at index 50
        assertEquals(
            0.5f,
            computeFastScrollFraction(
                firstVisibleItemIndex = 50,
                firstVisibleItemScrollOffset = 0,
                firstItemSizeWithSpacing = 200,
                totalItemsCount = 104,
                estimatedVisibleItems = 4f,
                canScrollBackward = true,
                canScrollForward = true
            ),
            0.0001f
        )

        // Fractional offset within an item
        assertEquals(
            0.505f,
            computeFastScrollFraction(
                firstVisibleItemIndex = 50,
                firstVisibleItemScrollOffset = 100,
                firstItemSizeWithSpacing = 200,
                totalItemsCount = 104,
                estimatedVisibleItems = 4f,
                canScrollBackward = true,
                canScrollForward = true
            ),
            0.0001f
        )

        // At bottom
        assertEquals(
            1f,
            computeFastScrollFraction(
                firstVisibleItemIndex = 99,
                firstVisibleItemScrollOffset = 120,
                firstItemSizeWithSpacing = 200,
                totalItemsCount = 104,
                estimatedVisibleItems = 4f,
                canScrollBackward = true,
                canScrollForward = false
            ),
            0.0001f
        )
    }

    @Test
    fun `resolveVisibleDataIndex transitions from first to last visible item smoothly`() {
        assertEquals(
            0,
            resolveVisibleDataIndex(
                firstVisibleDataIndex = 0,
                lastVisibleDataIndex = 4,
                scrollFraction = 0f,
                itemCount = 50
            )
        )
        assertEquals(
            22,
            resolveVisibleDataIndex(
                firstVisibleDataIndex = 20,
                lastVisibleDataIndex = 24,
                scrollFraction = 0.5f,
                itemCount = 50
            )
        )
        assertEquals(
            49,
            resolveVisibleDataIndex(
                firstVisibleDataIndex = 45,
                lastVisibleDataIndex = 49,
                scrollFraction = 1f,
                itemCount = 50
            )
        )
    }
}
