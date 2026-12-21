package com.sanddogfx.sdsound.core

import kotlin.test.Test
import kotlin.test.assertEquals

class BookThicknessTest {
    private val min = 60_000L
    private val hour = 60 * min

    @Test fun shortFilesAreFlat() {
        assertEquals(0, BookThickness.pages(0))
        assertEquals(0, BookThickness.pages(25 * min))
        assertEquals(0, BookThickness.pages(hour - 1))
    }

    @Test fun linesGrowStepByStep() {
        assertEquals(1, BookThickness.pages(hour))
        assertEquals(1, BookThickness.pages(4 * hour))
        assertEquals(2, BookThickness.pages(5 * hour))
        assertEquals(2, BookThickness.pages(11 * hour))
        assertEquals(3, BookThickness.pages(12 * hour))
        assertEquals(3, BookThickness.pages(300 * hour))
        assertEquals(3, BookThickness.maxPages)
    }

    @Test fun wholeBookFromChapter() {
        assertEquals(40 * min, BookThickness.estimateTotal(40 * min, 0))
        assertEquals(40 * min, BookThickness.estimateTotal(40 * min, 1))
        assertEquals(32 * 40 * min, BookThickness.estimateTotal(40 * min, 32))
        assertEquals(0, BookThickness.estimateTotal(0, 32))
    }
}
