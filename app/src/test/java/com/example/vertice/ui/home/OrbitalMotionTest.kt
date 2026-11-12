package com.example.vertice.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class OrbitalMotionTest {
    @Test fun dragIsLinearBeyondTheOldClampAndReversesWithoutJumping() {
        val first = draggedOrbitRotation(0f, -100f, 200f)
        val second = draggedOrbitRotation(first, -100f, 200f)
        assertEquals(60f, first, .001f)
        assertEquals(120f, second, .001f)
        assertEquals(0f, draggedOrbitRotation(second, 200f, 200f), .001f)
    }
    @Test fun releaseSnapsToNearestStepAndSupportsSeveralTurns() {
        assertEquals(0, settledOrbitStep(50f, 0f, 200f))
        assertEquals(1, settledOrbitStep(70f, 0f, 200f))
        assertEquals(-1, settledOrbitStep(-70f, 0f, 200f))
        assertEquals(4, settledOrbitStep(480f, 0f, 200f))
    }
    @Test fun velocityProjectionIsDirectionalAndBounded() {
        assertEquals(1, settledOrbitStep(40f, -500f, 200f))
        assertEquals(0, settledOrbitStep(80f, 500f, 200f))
        assertEquals(1, settledOrbitStep(120f, -100_000f, 200f))
        assertEquals(1, settledOrbitStep(147f, -10_000f, 200f))
        assertEquals(-1, settledOrbitStep(-147f, 10_000f, 200f))
        val fullWidthSwipe = draggedOrbitRotation(0f, -1000f, 850f)
        assertEquals(1, settledOrbitStep(fullWidthSwipe, -5000f, 850f))
    }
}
