package com.mediasieve.app

import com.mediasieve.app.data.model.SwipeDirection
import com.mediasieve.app.domain.TriageGestureMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TriageGestureMathTest {

    @Test
    fun `zoomed pan tracks screen pixels 1-to-1 regardless of zoom level and clamps to bounds`() {
        // At 4x zoom in a 1000x2000 container, maxOffsetX = 1500, maxOffsetY = 3000
        val at4x = TriageGestureMath.applyZoomedPan(
            currentX = 0f,
            currentY = 0f,
            panScreenX = 120f,
            panScreenY = -85f,
            scale = 4.0f,
            containerWidth = 1000f,
            containerHeight = 2000f
        )
        assertEquals(120f, at4x.x, 0.001f)
        assertEquals(-85f, at4x.y, 0.001f)

        // At 2x zoom, same 120px finger movement STILL moves exactly 120px (no zoom slow-down)
        val at2x = TriageGestureMath.applyZoomedPan(
            currentX = 0f,
            currentY = 0f,
            panScreenX = 120f,
            panScreenY = -85f,
            scale = 2.0f,
            containerWidth = 1000f,
            containerHeight = 2000f
        )
        assertEquals(120f, at2x.x, 0.001f)
        assertEquals(-85f, at2x.y, 0.001f)

        // Exceeding bounds clamps cleanly to edge (at 2x, maxOffsetX = 500, maxOffsetY = 1000)
        val clamped = TriageGestureMath.applyZoomedPan(
            currentX = 450f,
            currentY = -950f,
            panScreenX = 200f,
            panScreenY = -200f,
            scale = 2.0f,
            containerWidth = 1000f,
            containerHeight = 2000f
        )
        assertEquals(500f, clamped.x, 0.001f)
        assertEquals(-1000f, clamped.y, 0.001f)

        // At 1x zoom, offset always resets to 0
        val reset = TriageGestureMath.applyZoomedPan(
            currentX = 100f,
            currentY = 100f,
            panScreenX = 50f,
            panScreenY = 50f,
            scale = 1.0f,
            containerWidth = 1000f,
            containerHeight = 2000f
        )
        assertEquals(0f, reset.x, 0.001f)
        assertEquals(0f, reset.y, 0.001f)
    }

    @Test
    fun `resolves all four swipe directions and ignores tiny drags below threshold`() {
        val threshold = TriageGestureMath.computeSwipeThreshold(1080f)
        assertEquals(SwipeDirection.LEFT, TriageGestureMath.resolveSwipeDirection(-threshold - 10f, 30f, threshold))
        assertEquals(SwipeDirection.RIGHT, TriageGestureMath.resolveSwipeDirection(threshold + 10f, -20f, threshold))
        assertEquals(SwipeDirection.UP, TriageGestureMath.resolveSwipeDirection(25f, -threshold - 15f, threshold))
        assertEquals(SwipeDirection.DOWN, TriageGestureMath.resolveSwipeDirection(-15f, threshold + 15f, threshold))
        assertNull(TriageGestureMath.resolveSwipeDirection(threshold * 0.5f, threshold * 0.4f, threshold))
    }
}
