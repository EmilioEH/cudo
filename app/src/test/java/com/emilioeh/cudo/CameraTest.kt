package com.emilioeh.cudo

import com.emilioeh.cudo.model.Camera
import org.junit.Assert.assertEquals
import org.junit.Test

class CameraTest {
    private val eps = 0.001f

    @Test fun screenAndBoardPointsRoundTrip() {
        val cam = Camera(centerX = 120f, centerY = -40f, zoom = 2.5f)
        val sx = cam.toScreenX(300f, 1000f)
        val sy = cam.toScreenY(75f, 800f)
        assertEquals(300f, cam.toWorldX(sx, 1000f), eps)
        assertEquals(75f, cam.toWorldY(sy, 800f), eps)
    }

    @Test fun middleOfScreenShowsTheCenterPoint() {
        val cam = Camera(centerX = 50f, centerY = 60f, zoom = 3f)
        assertEquals(50f, cam.toWorldX(500f, 1000f), eps)
        assertEquals(60f, cam.toWorldY(400f, 800f), eps)
    }

    @Test fun dragMovesTheBoardWithTheFinger() {
        val cam = Camera(zoom = 2f)
        val before = cam.toWorldX(300f, 1000f)
        val moved = cam.panBy(dx = 100f, dy = 0f)
        // the board point that was at x=300 is now under the finger at x=400
        assertEquals(before, moved.toWorldX(400f, 1000f), eps)
    }

    @Test fun pinchKeepsThePointUnderTheFingersInPlace() {
        val cam = Camera(centerX = 10f, centerY = 20f, zoom = 1f)
        val focusX = 830f
        val focusY = 120f
        val wx = cam.toWorldX(focusX, 1000f)
        val wy = cam.toWorldY(focusY, 800f)
        val zoomed = cam.zoomAround(2f, focusX, focusY, 1000f, 800f)
        assertEquals(2f, zoomed.zoom, eps)
        assertEquals(focusX, zoomed.toScreenX(wx, 1000f), eps)
        assertEquals(focusY, zoomed.toScreenY(wy, 800f), eps)
    }

    @Test fun zoomStaysWithinLimits() {
        val cam = Camera(zoom = 1f)
        assertEquals(Camera.MAX_ZOOM, cam.zoomAround(1000f, 0f, 0f, 100f, 100f).zoom, eps)
        assertEquals(Camera.MIN_ZOOM, cam.zoomAround(0.0001f, 0f, 0f, 100f, 100f).zoom, eps)
        assertEquals(cam, cam.zoomAround(Float.NaN, 0f, 0f, 100f, 100f))
        assertEquals(cam, cam.panBy(Float.NaN, 1f))
    }

    @Test fun foldingKeepsTheSameMiddle() {
        // Same camera on the cover screen and the inner screen: the middle board point is the same.
        val cam = Camera(centerX = 333f, centerY = 444f, zoom = 1.7f)
        assertEquals(cam.toWorldX(416f / 2f, 416f), cam.toWorldX(816f / 2f, 816f), eps)
        assertEquals(cam.toWorldY(657f / 2f, 657f), cam.toWorldY(616f / 2f, 616f), eps)
    }

    @Test fun zoomButtonsStepThroughLevels() {
        assertEquals(1.5f, Camera.nextStepUp(1f), eps)
        assertEquals(0.75f, Camera.nextStepDown(1f), eps)
        assertEquals(1f, Camera.nextStepUp(0.8f), eps)
        assertEquals(Camera.MAX_ZOOM, Camera.nextStepUp(8f), eps)
        assertEquals(Camera.MIN_ZOOM, Camera.nextStepDown(0.1f), eps)
        assertEquals(100, Camera(zoom = 0.999f).zoomPercent)
    }
}
