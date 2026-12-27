package com.walker.smarterisland.model

import org.junit.Assert.assertEquals
import org.junit.Test

class IdleRotationStepTest {

    private val a = IdleWidgetKind.Clock
    private val b = IdleWidgetKind.Date
    private val c = IdleWidgetKind.Weather
    private val d = IdleWidgetKind.Battery

    @Test
    fun unchangedListKeepsTheStep() {
        assertEquals(7, IdleWidgets.adjustedStep(listOf(a, b, c), listOf(a, b, c), 7))
    }

    @Test
    fun growthKeepsShowingTheSameWidgetThenMovesOn() {
        // Step 4 of 3 widgets shows b; a fourth widget becomes available.
        val adjusted = IdleWidgets.adjustedStep(listOf(a, b, c), listOf(a, b, c, d), 4)
        assertEquals(b, IdleWidgets.pick(listOf(a, b, c, d), adjusted))
        assertEquals(c, IdleWidgets.pick(listOf(a, b, c, d), adjusted + 1))
    }

    @Test
    fun losingTheShownWidgetLandsOnItsSuccessor() {
        // Step 5 of 4 widgets shows b; b is no longer available, c takes its place.
        val adjusted = IdleWidgets.adjustedStep(listOf(a, b, c, d), listOf(a, c, d), 5)
        assertEquals(c, IdleWidgets.pick(listOf(a, c, d), adjusted))
    }

    @Test
    fun losingTheLastWidgetLandsOnTheNewLast() {
        // Step 3 of 4 widgets shows d; d is no longer available.
        val adjusted = IdleWidgets.adjustedStep(listOf(a, b, c, d), listOf(a, b, c), 3)
        assertEquals(c, IdleWidgets.pick(listOf(a, b, c), adjusted))
    }
}
