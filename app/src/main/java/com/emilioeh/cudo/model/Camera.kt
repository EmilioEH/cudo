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
    fun toScreenX(worldX: Float, width: Float) = (worldX - centerX) * zoom + width / 2f
    fun toScreenY(worldY: Float, height: Float) = (worldY - centerY) * zoom + height / 2f
    fun toWorldX(screenX: Float, width: Float) = (screenX - width / 2f) / zoom + centerX
    fun toWorldY(screenY: Float, height: Float) = (screenY - height / 2f) / zoom + centerY

    /** Moves the view along with a finger that dragged by dx, dy screen pixels. */
    fun panBy(dx: Float, dy: Float): Camera {
        if (!dx.isFinite() || !dy.isFinite()) return this
        return copy(centerX = centerX - dx / zoom, centerY = centerY - dy / zoom)
    }

    /** Zooms by [factor], keeping the board point under ([focusX], [focusY]) where it is on screen. */
    fun zoomAround(factor: Float, focusX: Float, focusY: Float, width: Float, height: Float): Camera {
        if (!factor.isFinite() || factor <= 0f) return this
        val newZoom = clampZoom(zoom * factor)
        if (newZoom == zoom) return this
        val worldX = toWorldX(focusX, width)
        val worldY = toWorldY(focusY, height)
        return Camera(
            centerX = worldX - (focusX - width / 2f) / newZoom,
            centerY = worldY - (focusY - height / 2f) / newZoom,
            zoom = newZoom,
        )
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
