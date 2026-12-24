package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val Epsilon = 0.05f

class MapViewportTest {
    private val layout = layOutGlobalMap(SampleGlobalMap.full)
    private val portrait = viewport(1080f, 1800f)

    private fun viewport(width: Float, height: Float) =
        MapViewport(width = width, height = height, layout = layout, padding = 40f, maxScale = 90f)

    private fun MapViewport.assertAllVisible(camera: MapCamera) {
        assertTrue(screenX(camera, layout.left) >= padding - Epsilon)
        assertTrue(screenX(camera, layout.right) <= width - padding + Epsilon)
        assertTrue(screenY(camera, layout.top) >= padding - Epsilon)
        assertTrue(screenY(camera, layout.bottom) <= height - padding + Epsilon)
    }

    @Test
    fun `initial view holds the whole map in any orientation`() {
        listOf(portrait, viewport(2000f, 700f)).forEach { it.assertAllVisible(it.clamp(MapCamera())) }
    }

    @Test
    fun `zoom keeps the map under the fingers`() {
        val start = portrait.clamp(MapCamera(zoom = 4f, centerX = 10f, centerY = 10f))
        val x = portrait.mapX(start, 700f)
        val y = portrait.mapY(start, 900f)

        val zoomed = portrait.zoomTo(start, zoom = 7f, focusX = 700f, focusY = 900f)

        assertEquals(7f, zoomed.zoom)
        assertEquals(700f, portrait.screenX(zoomed, x), Epsilon)
        assertEquals(900f, portrait.screenY(zoomed, y), Epsilon)
    }

    @Test
    fun `zoom stays between the whole map and the closest view`() {
        val closest = portrait.zoomTo(MapCamera(), zoom = 1000f, focusX = 500f, focusY = 500f)

        assertEquals(portrait.maxZoom, closest.zoom)
        assertEquals(90f, portrait.scale(closest), Epsilon)
        portrait.assertAllVisible(portrait.zoomTo(closest, zoom = 0.1f, focusX = 0f, focusY = 0f))
    }

    @Test
    fun `pan follows the finger and stops at the border`() {
        val start = portrait.clamp(MapCamera(zoom = 6f, centerX = 0f, centerY = 10f))
        val x = portrait.mapX(start, 500f)

        assertEquals(530f, portrait.screenX(portrait.pan(start, 30f, 0f), x), Epsilon)

        val pushed = portrait.pan(start, 1e6f, -1e6f)
        assertEquals(portrait.padding, portrait.screenX(pushed, layout.left), 0.5f)
        assertEquals(portrait.height - portrait.padding, portrait.screenY(pushed, layout.bottom), 0.5f)
    }

    @Test
    fun `whole map does not move with the finger`() {
        val start = portrait.clamp(MapCamera())

        assertEquals(start, portrait.pan(start, 300f, 300f))
    }

    @Test
    fun `rotation keeps the same place in the middle`() {
        val camera = portrait.clamp(MapCamera(zoom = 8f, centerX = 12f, centerY = 15f))
        val landscape = viewport(2000f, 700f)

        val rotated = landscape.clamp(camera)

        assertEquals(12f, landscape.mapX(rotated, 1000f), Epsilon)
        assertEquals(15f, landscape.mapY(rotated, 350f), Epsilon)
    }

    @Test
    fun `few maps are not blown up beyond the closest view`() {
        val tiny = layOutGlobalMap(SampleGlobalMap.tiny)
        val viewport = MapViewport(width = 1080f, height = 1800f, layout = tiny, padding = 40f, maxScale = 90f)

        assertEquals(1f, viewport.maxZoom)
        assertEquals(90f, viewport.scale(viewport.clamp(MapCamera())), Epsilon)
    }

    @Test
    fun `viewport without size does not break the camera`() {
        val camera = viewport(0f, 0f).clamp(MapCamera(zoom = 3f, centerX = 5f, centerY = 5f))

        assertTrue(camera.centerX.isFinite() && camera.centerY.isFinite() && camera.zoom >= 1f)
    }
}
