package com.mediasieve.app.domain

import com.mediasieve.app.data.model.SwipeDirection
import kotlin.math.abs

data class PanBoundsResult(
    val x: Float,
    val y: Float
)

/**
 * Pure Kotlin math helpers for TriageScreen zoom-panning and 4-way swipe recognition.
 * Kept Android-free so every gesture behavior is covered by fast JVM unit tests.
 */
object TriageGestureMath {

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 5f
    const val ZOOM_ACTIVE_EPSILON = 1.02f

    /**
     * Applies a 1:1 physical screen-pixel pan delta to the current translation offset
     * and clamps cleanly to the visible zoomed image bounds.
     *
     * Because the pointer detector runs on the UNSCALED outer container, panX/panY
     * are already in screen pixels — panning speed stays exactly 1:1 with the finger
     * at 1.5x, 2.5x, 4x, or 5x zoom.
     */
    fun applyZoomedPan(
        currentX: Float,
        currentY: Float,
        panScreenX: Float,
        panScreenY: Float,
        scale: Float,
        containerWidth: Float,
        containerHeight: Float
    ): PanBoundsResult {
        if (scale <= ZOOM_ACTIVE_EPSILON || containerWidth <= 0f || containerHeight <= 0f) {
            return PanBoundsResult(0f, 0f)
        }
        val maxOffsetX = (containerWidth * (scale - 1f)) / 2f
        val maxOffsetY = (containerHeight * (scale - 1f)) / 2f
        val nextX = (currentX + panScreenX).coerceIn(-maxOffsetX, maxOffsetX)
        val nextY = (currentY + panScreenY).coerceIn(-maxOffsetY, maxOffsetY)
        return PanBoundsResult(nextX, nextY)
    }

    /**
     * Resolves a completed single-finger drag into one of the 4 swipe directions
     * if displacement exceeds [thresholdPx] along the dominant axis.
     */
    fun resolveSwipeDirection(
        totalDragX: Float,
        totalDragY: Float,
        thresholdPx: Float
    ): SwipeDirection? {
        val absX = abs(totalDragX)
        val absY = abs(totalDragY)
        return when {
            absX >= absY && absX >= thresholdPx ->
                if (totalDragX < 0f) SwipeDirection.LEFT else SwipeDirection.RIGHT
            absY > absX && absY >= thresholdPx ->
                if (totalDragY < 0f) SwipeDirection.UP else SwipeDirection.DOWN
            else -> null
        }
    }

    /**
     * Resolves an in-progress drag preview hint once finger has moved at least [previewThresholdPx].
     */
    fun resolveActivePreviewDirection(
        dragX: Float,
        dragY: Float,
        previewThresholdPx: Float = 48f
    ): SwipeDirection? {
        return resolveSwipeDirection(dragX, dragY, previewThresholdPx)
    }

    fun computeSwipeThreshold(containerWidthPx: Float): Float {
        if (containerWidthPx <= 0f) return 140f
        return (containerWidthPx * 0.20f).coerceIn(110f, 210f)
    }
}
