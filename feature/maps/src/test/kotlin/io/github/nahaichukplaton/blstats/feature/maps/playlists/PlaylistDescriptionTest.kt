package io.github.nahaichukplaton.blstats.feature.maps.playlists

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlaylistDescriptionTest {
    @Test
    fun `description that fits is passed as is`() {
        val text = "a".repeat(MaxRouteDescriptionLength)

        assertEquals(text, routeDescription(text))
        assertEquals("", routeDescription(""))
    }

    @Test
    fun `long description ends at a whole word`() {
        val short = routeDescription("word ".repeat(MaxRouteDescriptionLength))

        assertTrue(short.length <= MaxRouteDescriptionLength)
        assertTrue(short.endsWith("word…"), short.takeLast(10))
    }

    @Test
    fun `an address on the cut is dropped and not turned into another one`() {
        val text = "a".repeat(MaxRouteDescriptionLength - 15) + " https://good.com.evil.com/path"

        val short = routeDescription(text)

        assertFalse("https" in short)
        assertEquals(emptyList<DescriptionLink>(), descriptionLinks(short))
    }

    @Test
    fun `text without spaces is cut between characters`() {
        // Нечётное начало ставит границу в середину пары суррогатов.
        val short = routeDescription("a" + "\uD83D\uDD25".repeat(MaxRouteDescriptionLength))

        assertTrue(short.endsWith("\uD83D\uDD25…"))
    }

    @Test
    fun `invisible characters and outer spaces are removed`() {
        assertEquals("one\ntwo", cleanDescription("  o\u202Ene\ntwo\u200B \n"))
    }
}
