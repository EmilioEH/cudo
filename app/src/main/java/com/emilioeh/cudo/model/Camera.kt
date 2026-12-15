package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable

/**
 * Where a board is being looked at: the board point shown in the middle of the screen, and the zoom.
 *
 * Keeping the middle point (not the top-left corner) means folding or unfolding the phone, which
 * changes the screen size, keeps the same part of the board in the middle of the screen.
 */
@Serializable
data class Camera(
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val zoom: Float = 1f,
) {
    // Board units are dp, so [density] (screen pixels per dp) turns them into pixels.
    fun toScreenX(worldX: Float, width: Float, density: Float = 1f) = (worldX - centerX) * zoom * density + width / 2f
    fun toScreenY(worldY: Float, height: Float, density: Float = 1f) = (worldY - centerY) * zoom * density + height / 2f
    fun toWorldX(screenX: Float, width: Float, density: Float = 1f) = (screenX - width / 2f) / (zoom * density) + centerX
    fun toWorldY(screenY: Float, height: Float, density: Float = 1f) = (screenY - height / 2f) / (zoom * density) + centerY

    /** Moves the view along with a finger that dragged by dx, dy screen pixels. */
    fun panBy(dx: Float, dy: Float, density: Float = 1f): Camera {
        if (!dx.isFinite() || !dy.isFinite()) return this
        return copy(centerX = centerX - dx / (zoom * density), centerY = centerY - dy / (zoom * density))
    }

    /** Zooms by [factor], keeping the board point under ([focusX], [focusY]) where it is on screen. */
    fun zoomAround(
        factor: Float,
        focusX: Float,
        focusY: Float,
        width: Float,
        height: Float,
        density: Float = 1f,
    ): Camera {
        if (!factor.isFinite() || factor <= 0f) return this
        val newZoom = clampZoom(zoom * factor)
        if (newZoom == zoom) return this
        val worldX = toWorldX(focusX, width, density)
        val worldY = toWorldY(focusY, height, density)
        return Camera(
            centerX = worldX - (focusX - width / 2f) / (newZoom * density),
            centerY = worldY - (focusY - height / 2f) / (newZoom * density),
            zoom = newZoom,
        )
    }

    /** A view that shows the board rectangle (left, top, right, bottom) in a [width] by [height] pixel area. */
    fun fitting(bounds: FloatArray, width: Float, height: Float, density: Float, margin: Float = 0.1f): Camera {
        val bw = (bounds[2] - bounds[0]).coerceAtLeast(1f)
        val bh = (bounds[3] - bounds[1]).coerceAtLeast(1f)
        val z = minOf(width / (bw * density), height / (bh * density)) * (1f - 2 * margin)
        return Camera((bounds[0] + bounds[2]) / 2f, (bounds[1] + bounds[3]) / 2f, z.coerceIn(0.001f, MAX_ZOOM))
    }

    /** Sets the zoom to [newZoom], keeping the middle of the screen where it is. */
    fun withZoom(newZoom: Float) = copy(zoom = clampZoom(newZoom))

    val zoomPercent: Int get() = Math.round(zoom * 100f)

    companion object {
        const val MIN_ZOOM = 0.1f
        const val MAX_ZOOM = 8f

        fun clampZoom(z: Float): Float = if (!z.isFinite()) 1f else z.coerceIn(MIN_ZOOM, MAX_ZOOM)

        /** The zoom steps used by the zoom buttons. */
        val STEPS = listOf(0.1f, 0.25f, 0.5f, 0.75f, 1f, 1.5f, 2f, 3f, 4f, 6f, 8f)

        fun nextStepUp(z: Float) = STEPS.firstOrNull { it > z + 0.001f } ?: MAX_ZOOM
        fun nextStepDown(z: Float) = STEPS.lastOrNull { it < z - 0.001f } ?: MIN_ZOOM
    }
}
