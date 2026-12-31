package io.github.nahaichukplaton.blstats.feature.maps.description

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LimitDescriptionTest {
    @Test
    fun `description that fits is passed as is`() {
        val text = "a".repeat(MaxLength)

        assertEquals(text, limit(text))
        assertEquals("", limit(""))
    }

    @Test
    fun `long description ends at a whole word`() {
        val short = limit("word ".repeat(MaxLength))

        assertTrue(short.length <= MaxLength)
        assertTrue(short.endsWith("word…"), short.takeLast(10))
    }

    @Test
    fun `an address on the cut is dropped and not turned into another one`() {
        val text = "a".repeat(MaxLength - 15) + " https://good.com.evil.com/path"

        val short = limit(text)

        assertFalse("https" in short)
        assertEquals(emptyList<DescriptionLink>(), descriptionLinks(short))
    }

    @Test
    fun `text without spaces is cut between characters`() {
        // Место для многоточия делает предел нечётным, и граница попадает в середину пары суррогатов.
        val fire = "\uD83D\uDD25"

        assertEquals(fire.repeat(MaxLength / 2 - 1) + "…", limit(fire.repeat(MaxLength)))
    }

    private fun limit(text: String): String = limitDescription(text, MaxLength)

    private companion object {
        const val MaxLength = 200
    }
}
