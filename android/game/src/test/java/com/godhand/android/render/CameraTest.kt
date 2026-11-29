package com.godhand.android.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraTest {
    @Test fun zoomKeepsPointUnderFingers() {
        val cam = Camera(4096f, 4096f)
        cam.setView(2400, 1080)
        cam.centerOn(2000f, 2000f, 1f)
        val wx = cam.toWorldX(900f)
        val wy = cam.toWorldY(300f)
        cam.zoomAt(2f, 900f, 300f)
        assertEquals(wx, cam.toWorldX(900f), 0.01f)
        assertEquals(wy, cam.toWorldY(300f), 0.01f)
    }

    @Test fun strictCameraNeverShowsVoid() {
        val cam = Camera(4096f, 4096f, strict = true)
        cam.setView(2400, 1080)
        cam.zoom = cam.minZoom
        for (z in listOf(0.1f, 0.6f, 1f, 4f)) {
            cam.zoomAt(z / cam.zoom, 0f, 0f)
            cam.panPixels(1e6f, -1e6f)
            assertTrue(cam.toWorldX(0f) >= -0.01f && cam.toWorldX(2400f) <= 4096.01f)
            assertTrue(cam.toWorldY(0f) >= -0.01f && cam.toWorldY(1080f) <= 4096.01f)
            cam.panPixels(-1e6f, 1e6f)
            assertTrue(cam.toWorldX(0f) >= -0.01f && cam.toWorldX(2400f) <= 4096.01f)
            assertTrue(cam.toWorldY(0f) >= -0.01f && cam.toWorldY(1080f) <= 4096.01f)
        }
    }

    @Test fun minZoomCoversScreen() {
        val cam = Camera(4096f, 4096f, strict = true)
        cam.setView(2400, 1080)
        assertEquals(2400f / 4096f, cam.minZoom, 1e-4f)
    }
}
