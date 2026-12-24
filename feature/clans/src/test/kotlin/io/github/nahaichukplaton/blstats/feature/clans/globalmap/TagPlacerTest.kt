package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.hypot

class TagPlacerTest {
    /** Клан из двух карт, зажатый между крупными: под его участком для тега почти нет места. */
    private val crowded = GlobalMap(
        points = SampleGlobalMap.full.points +
            List(2) { SampleGlobalMap.point("small-$it", SampleGlobalMap.gp.id) },
        clans = SampleGlobalMap.full.clans.map { clan ->
            if (clan.id == SampleGlobalMap.gp.id) clan.copy(x = 0.0, y = 0.0) else clan
        },
    )
    private val layout = layOutGlobalMap(crowded)
    private val viewport = MapViewport(width = 360f, height = 600f, layout = layout, padding = 12f, maxScale = 26f)
    private val whole = viewport.clamp(MapCamera())

    private fun index(tag: String) = layout.territories.indexOfFirst { it.clan?.tag == tag }

    /** Все теги одного размера; у каждого есть уменьшенный вдвое вариант. */
    private fun placer(width: Float, height: Float) = TagPlacer(
        layout = layout,
        sizes = layout.territories.map { TagSizes(floatArrayOf(width, width / 2), floatArrayOf(height, height / 2)) },
    )

    private class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        fun overlaps(other: Rect): Boolean =
            right >= other.left && other.right >= left && bottom >= other.top && other.bottom >= top
    }

    private fun TagPlacer.rect(i: Int, width: Float, height: Float): Rect {
        val shrink = if (levelOf(i) == 0) 1f else 2f
        return Rect(leftOf(i), topOf(i), leftOf(i) + width / shrink, topOf(i) + height / shrink)
    }

    @Test
    fun `tag of a small clan is hidden on the whole map and appears closer`() {
        val placer = placer(width = 40f, height = 16f)
        val small = index("GP")
        placer.place(viewport, whole)
        assertEquals(TagPlacer.Hidden, placer.levelOf(small))

        val territory = layout.territories[small]
        val close = viewport.clamp(MapCamera(viewport.maxZoom, territory.x, territory.y))
        placer.place(viewport, close)

        assertEquals(0, placer.levelOf(small))
        val bottom = viewport.screenY(close, territory.y + territory.radius)
        assertTrue(placer.topOf(small) >= bottom - 0.5f, "tag is not under the territory")
    }

    /** Обходит карту на разных приближениях: в кадре по очереди каждый участок, немного не по середине. */
    private fun forEachView(placer: TagPlacer, check: (MapCamera, List<Int>) -> Unit) {
        val cameras = listOf(1f, 1.5f, 2f, 3f, 5f, 9f).flatMap { zoom ->
            layout.territories.map { viewport.clamp(MapCamera(zoom, it.x + it.radius / 2, it.y)) }
        }
        cameras.forEach { camera ->
            placer.place(viewport, camera)
            check(camera, layout.territories.indices.filter { placer.levelOf(it) != TagPlacer.Hidden })
        }
    }

    @Test
    fun `tag never covers another territory`() {
        val placer = placer(width = 60f, height = 20f)
        forEachView(placer) { camera, shown ->
            shown.forEach { i ->
                val rect = placer.rect(i, 60f, 20f)
                val covers = layout.touchesOtherTerritory(
                    own = layout.territories[i],
                    left = viewport.mapX(camera, rect.left),
                    top = viewport.mapY(camera, rect.top),
                    right = viewport.mapX(camera, rect.right),
                    bottom = viewport.mapY(camera, rect.bottom),
                )
                assertFalse(covers, "${layout.territories[i].clan?.tag} covers a neighbour at $camera")
            }
        }
    }

    @Test
    fun `tags do not overlap`() {
        val placer = placer(width = 60f, height = 20f)
        forEachView(placer) { camera, shown ->
            val rects = shown.map { placer.rect(it, 60f, 20f) }
            val pairs = rects.flatMapIndexed { i, a -> rects.drop(i + 1).map { a to it } }
            assertTrue(pairs.none { (a, b) -> a.overlaps(b) }, "tags overlap at $camera")
        }
    }

    @Test
    fun `full tag never sticks out of its territory`() {
        val placer = placer(width = 60f, height = 20f)
        forEachView(placer) { camera, shown ->
            val inside = shown.filter { layout.territories[it].radius >= 5f && placer.levelOf(it) == 0 }
            inside.forEach { i ->
                val diameter = 2 * layout.territories[i].radius * viewport.scale(camera)
                assertTrue(diameter >= 60f, "${layout.territories[i].clan?.tag} is only $diameter wide at $camera")
            }
        }
    }

    @Test
    fun `wide tag shrinks to leave room for the neighbours`() {
        // На общем виде участок CATT около 60 пикселей в ширину.
        val placer = placer(width = 90f, height = 20f)
        placer.place(viewport, whole)

        assertEquals(1, placer.levelOf(index("CATT")))
        assertEquals(0, placer.levelOf(index("LUCK")))
    }

    @Test
    fun `tag of a large clan stays in the visible part of its territory`() {
        val luck = layout.territories[index("LUCK")]
        val placer = placer(width = 60f, height = 20f)
        // Середина участка далеко за краем экрана, а сам он занимает весь экран.
        val camera = viewport.clamp(MapCamera(zoom = 9f, centerX = luck.x + luck.radius / 2, centerY = luck.y))
        assertTrue(viewport.screenX(camera, luck.x) < -100f)

        placer.place(viewport, camera)

        val level = placer.levelOf(index("LUCK"))
        assertNotEquals(TagPlacer.Hidden, level)
        val rect = placer.rect(index("LUCK"), 60f, 20f)
        assertTrue(rect.left >= 0 && rect.right <= viewport.width, "tag is cut by the edge")
        val x = viewport.mapX(camera, (rect.left + rect.right) / 2)
        val y = viewport.mapY(camera, (rect.top + rect.bottom) / 2)
        assertTrue(hypot(x - luck.x, y - luck.y) <= luck.radius, "tag left its territory")
    }

    @Test
    fun `territory without a tag and one off the screen show nothing`() {
        val sizes = layout.territories.map { TagSizes(floatArrayOf(40f), floatArrayOf(16f)) }
        val placer = TagPlacer(layout, sizes.mapIndexed { i, size -> size.takeIf { i != index("GENX") } })
        placer.place(viewport, whole)
        assertEquals(TagPlacer.Hidden, placer.levelOf(index("GENX")))

        val luck = layout.territories[index("LUCK")]
        placer.place(viewport, viewport.clamp(MapCamera(viewport.maxZoom, luck.x, luck.y)))
        assertEquals(TagPlacer.Hidden, placer.levelOf(index("CRAB")))
        assertEquals(0, placer.levelOf(index("LUCK")))
    }
}
