package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.feature.clans.globalmap.SampleGlobalMap.point
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTimeout
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.random.Random

class GlobalMapLayoutTest {
    private val full = layOutGlobalMap(SampleGlobalMap.full)

    private fun GlobalMapLayout.territory(tag: String?) = territories.first { it.clan?.tag == tag }

    private fun MapTerritory.positions(): Map<String, Pair<Float, Float>> = dots.flatMap { batch ->
        batch.leaderboardIds.mapIndexed { i, id -> id to (batch.xy[2 * i] to batch.xy[2 * i + 1]) }
    }.toMap()

    private fun distance(a: Pair<Float, Float>, b: Pair<Float, Float>) = hypot(a.first - b.first, a.second - b.second)

    @Test
    fun `every map gets exactly one dot`() {
        val ids = full.territories.flatMap { it.positions().keys }

        assertEquals(SampleGlobalMap.full.points.map { it.leaderboardId }.sorted(), ids.sorted())
        assertEquals(3987, full.territories.sumOf { it.mapsCount })
    }

    @Test
    fun `order of the response does not change the layout`() {
        val shuffled = GlobalMap(
            points = SampleGlobalMap.full.points.shuffled(Random(7)),
            clans = SampleGlobalMap.full.clans.shuffled(Random(8)),
        )

        val other = layOutGlobalMap(shuffled)

        assertEquals(full.territories.map { it.clan?.tag }, other.territories.map { it.clan?.tag })
        full.territories.zip(other.territories).forEach { (a, b) ->
            assertEquals(a.positions(), b.positions())
            assertArrayEquals(a.dots.first().xy, b.dots.first().xy)
        }
    }

    @Test
    fun `territories do not overlap and hold their dots`() {
        full.territories.forEachIndexed { i, a ->
            full.territories.drop(i + 1).forEach { b ->
                val gap = distance(a.x to a.y, b.x to b.y) - a.radius - b.radius
                assertTrue(gap > 0f, "${a.clan?.tag} and ${b.clan?.tag} overlap by $gap")
            }
            a.dots.forEach { batch ->
                for (k in batch.leaderboardIds.indices) {
                    val r = distance(a.x to a.y, batch.xy[2 * k] to batch.xy[2 * k + 1])
                    assertTrue(r + batch.size.radius <= a.radius, "${a.clan?.tag} dot is outside")
                }
            }
        }
    }

    @Test
    fun `territory area grows with the number of maps`() {
        val perMap = full.territories.map { PI * it.radius * it.radius / it.mapsCount }

        assertTrue(perMap.max() / perMap.min() < 1.2, perMap.toString())
    }

    @Test
    fun `dots of one clan do not touch each other`() {
        val dots = full.territory("GENX").positions().values.toList()
        val closest = dots.indices.minOf { i -> dots.indices.filter { it != i }.minOf { distance(dots[i], dots[it]) } }

        assertTrue(closest >= 2 * DotSize.Huge.radius, "closest dots are $closest apart")
    }

    @Test
    fun `server coordinates set the relative position`() {
        val luck = full.territory("LUCK")
        val genx = full.territory("GENX")
        val crab = full.territory("CRAB")

        assertTrue(genx.x < luck.x)
        assertTrue(genx.y < luck.y)
        assertTrue(crab.y > luck.y)
    }

    @Test
    fun `clans without coordinates touch the others instead of piling up`() {
        listOf("CATT", "NFL").forEach { tag ->
            val clan = full.territory(tag)
            val nearest = full.territories.filter { it !== clan }
                .minOf { distance(it.x to it.y, clan.x to clan.y) - it.radius - clan.radius }
            assertTrue(nearest in 0f..3f, "$tag is $nearest away from the map")
        }
    }

    @Test
    fun `clans with equal or no coordinates at all still get separate places`() {
        val clans = List(5) { SampleGlobalMap.catt.copy(id = it, tag = "C$it") }
        val same = clans.map { it.copy(x = 50.0, y = 50.0) }
        val points = clans.flatMap { clan -> List(10) { point("${clan.id}-$it", clan.id) } }

        listOf(clans, same).forEach { set ->
            val places = layOutGlobalMap(GlobalMap(points, set)).territories

            assertEquals(5, places.size)
            places.forEachIndexed { i, a ->
                places.drop(i + 1).forEach { b ->
                    assertTrue(distance(a.x to a.y, b.x to b.y) > a.radius + b.radius)
                }
            }
        }
    }

    @Test
    fun `clans almost at the same place and far from zero keep their dots apart`() {
        listOf(0.001, 0.5, 3.0).forEach { shift ->
            val clans = listOf(
                SampleGlobalMap.luck.copy(x = 5e6, y = 5e6),
                SampleGlobalMap.genx.copy(x = 5e6 + shift, y = 5e6),
                SampleGlobalMap.crab.copy(x = -5e6, y = 0.0),
                SampleGlobalMap.catt,
            )
            // Чем раньше в списке, тем больше карт: два первых клана — самые крупные.
            val points = clans.flatMapIndexed { i, clan -> List(240 - 20 * i) { point("${clan.id}-$it", clan.id) } }

            val layout = layOutGlobalMap(GlobalMap(points, clans))

            assertEquals(4, layout.territories.size)
            layout.territories.forEach { territory ->
                val dots = territory.positions().values.toList()
                val closest = dots.minOf { a -> dots.filter { it !== a }.minOf { distance(a, it) } }
                assertTrue(closest > 1.5f, "${territory.clan?.tag}: dots are $closest apart at shift $shift")
            }
            assertTrue(layout.right - layout.left < 200f, "width ${layout.right - layout.left}")
        }
    }

    @Test
    fun `absurd coordinates do not break the layout`() {
        val clans = listOf(
            SampleGlobalMap.luck,
            SampleGlobalMap.genx.copy(x = Double.MAX_VALUE, y = -Double.MAX_VALUE),
            SampleGlobalMap.crab.copy(x = Double.MAX_VALUE, y = Double.MAX_VALUE),
            SampleGlobalMap.catt,
        )
        val points = clans.flatMapIndexed { i, clan -> List(24 - i) { point("${clan.id}-$it", clan.id) } }

        val layout = layOutGlobalMap(GlobalMap(points, clans))

        assertTrue(layout.territories.all { it.x.isFinite() && it.y.isFinite() })
        assertTrue(layout.territories.map { it.x to it.y }.toSet().size == 4)
    }

    @Test
    fun `clan without maps is only in the list and does not stretch the map`() {
        assertTrue(full.territories.none { it.clan?.tag == "GP" })
        assertTrue(full.bottom - full.top < 400f, "height ${full.bottom - full.top}")
        assertEquals(ClanCaptures(SampleGlobalMap.gp, 0), full.clans.last())
        assertEquals(listOf("LUCK", "GENX", "CATT", "CRAB", "NFL", "GP"), full.clans.map { it.clan.tag })
        assertEquals(2300, full.clans.first().mapsCount)
    }

    @Test
    fun `maps with an unknown owner or without clans go to a nameless territory`() {
        val map = GlobalMap(
            points = listOf(point("a", owner = 5), point("b", owner = null), point("c", SampleGlobalMap.luck.id)),
            clans = listOf(SampleGlobalMap.luck),
        )

        val layout = layOutGlobalMap(map)

        assertEquals(setOf("a", "b"), layout.territory(null).positions().keys)
        assertEquals(listOf("LUCK"), layout.clans.map { it.clan.tag })
    }

    @Test
    fun `safest maps are in the middle and contested ones at the border`() {
        val luck = full.territory("LUCK")
        val dots = luck.positions()
        val center = luck.x to luck.y

        assertTrue(distance(center, dots.getValue("LUCK-2299")) < luck.radius / 10)
        assertTrue(distance(center, dots.getValue("LUCK-0")) > luck.radius * 0.9f)
    }

    @Test
    fun `dot size follows the stars and ties are kept apart`() {
        val map = GlobalMap(
            points = listOf(
                point("easy", SampleGlobalMap.luck.id, stars = 2.0),
                point("hard", SampleGlobalMap.luck.id, stars = 14.0),
                point("unrated", SampleGlobalMap.luck.id, stars = null),
                point("tie", SampleGlobalMap.luck.id, stars = 14.0, isTie = true),
            ),
            clans = listOf(SampleGlobalMap.luck),
        )

        val layout = layOutGlobalMap(map)
        val batches = layout.territories.single().dots.associate { (it.size to it.isTie) to it.leaderboardIds.toSet() }

        assertEquals(
            mapOf(
                (DotSize.Small to false) to setOf("easy", "unrated"),
                (DotSize.Huge to false) to setOf("hard"),
                (DotSize.Huge to true) to setOf("tie"),
            ),
            batches,
        )
        assertTrue(layout.hasTies)
        assertFalse(full.hasTies)
    }

    @Test
    fun `nearest map is found within the finger radius only`() {
        val genx = full.territory("GENX")
        val (id, place) = genx.positions().entries.first { it.key == "GENX-500" }

        assertEquals(id, full.nearestMap(place.first + 0.1f, place.second - 0.1f, maxDistance = 5f))
        assertNull(full.nearestMap(full.left - 50f, full.top - 50f, maxDistance = 5f))
    }

    @Test
    fun `tag next to a small territory is checked against the neighbours only`() {
        val luck = full.territory("LUCK")
        val genx = full.territory("GENX")

        assertFalse(full.touchesOtherTerritory(luck, luck.x - 1f, luck.y - 1f, luck.x + 1f, luck.y + 1f))
        assertTrue(full.touchesOtherTerritory(luck, genx.x - 1f, genx.y - 1f, genx.x + 1f, genx.y + 1f))
        assertTrue(full.touchesOtherTerritory(luck, genx.x - genx.radius - 5f, genx.y, luck.x, genx.y + 1f))
        assertFalse(full.touchesOtherTerritory(luck, full.left - 9f, full.top - 9f, full.left - 1f, full.top - 1f))
    }

    @Test
    fun `empty map has no territories`() {
        val layout = layOutGlobalMap(GlobalMap(points = emptyList(), clans = listOf(SampleGlobalMap.luck)))

        assertTrue(layout.territories.isEmpty())
        assertNull(layout.nearestMap(0f, 0f, maxDistance = 100f))
    }

    @Test
    fun `layout of four thousand maps is fast`() {
        assertTimeout(Duration.ofSeconds(2)) { repeat(5) { layOutGlobalMap(SampleGlobalMap.full) } }
    }
}
