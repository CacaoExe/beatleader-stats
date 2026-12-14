package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PinStateTest {
    private val pinned = PinnedComparison("1", "2")

    @Test
    fun `unavailable until two different players are picked`() {
        assertEquals(PinState.Unavailable, pinState(null, "2", null))
        assertEquals(PinState.Unavailable, pinState("1", null, null))
        assertEquals(PinState.Unavailable, pinState("1", "1", null))
    }

    @Test
    fun `can pin two different players`() {
        assertEquals(PinState.CanPin, pinState("1", "2", null))
    }

    @Test
    fun `the pinned pair stays pinned when the slots are swapped`() {
        assertEquals(PinState.Pinned, pinState("1", "2", pinned))
        assertEquals(PinState.Pinned, pinState("2", "1", pinned))
    }

    @Test
    fun `another pair can replace the pin`() {
        assertEquals(PinState.CanPin, pinState("1", "3", pinned))
    }
}
