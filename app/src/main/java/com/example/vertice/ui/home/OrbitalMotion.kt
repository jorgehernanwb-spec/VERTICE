package com.example.vertice.ui.home

import kotlin.math.roundToInt

internal const val ORBIT_STEP_DEGREES = 120f

/** Screen pixels map directly to rotation; no clamping or per-event tween. */
internal fun draggedOrbitRotation(start: Float, deltaPixels: Float, pixelsPerStep: Float): Float =
    start - deltaPixels / pixelsPerStep * ORBIT_STEP_DEGREES

/** A short velocity projection makes release natural without an uncontrolled fling. */
internal fun settledOrbitStep(rotation: Float, velocityPixels: Float, pixelsPerStep: Float): Int =
    ((rotation - (velocityPixels * .12f / pixelsPerStep).coerceIn(-.20f, .20f) * ORBIT_STEP_DEGREES) /
        ORBIT_STEP_DEGREES).roundToInt()
