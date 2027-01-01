package io.github.nahaichukplaton.blstats.feature.maps.events

import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.description.descriptionLinks
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EventDestinationTest {
    private val event = SampleData.events.first()

    private fun descriptionOf(raw: String) = EventDestination(event.copy(description = raw)).description

    @Test
    fun `missing date and playlist become zeros`() {
        val destination = EventDestination(event.copy(endsAt = null, playlistId = null))

        assertEquals(0L, destination.endsAt)
        assertEquals(0, destination.playlistId)
    }

    @Test
    fun `description becomes plain text and keeps its full length up to the limit`() {
        assertEquals("a\nb & c", descriptionOf("a<br>b &amp; c"))
        val longest = "x".repeat(MaxDescriptionLength)
        assertEquals(longest, descriptionOf(longest))
    }

    @Test
    fun `too long description is cut between words, so no address is left in half`() {
        val words = "word ".repeat(MaxDescriptionLength / 5 - 2)

        val cut = descriptionOf(words + "https://example.com/a-long-address and more")

        assertEquals(words.trimEnd() + "…", cut)
        assertTrue(descriptionLinks(cut).isEmpty())
    }

    @Test
    fun `an emoji is not cut in half`() {
        val cut = descriptionOf("x".repeat(MaxDescriptionLength - 1) + "\uD83C\uDF89\uD83C\uDF89")

        assertEquals("x".repeat(MaxDescriptionLength - 1) + "…", cut)
    }
}
