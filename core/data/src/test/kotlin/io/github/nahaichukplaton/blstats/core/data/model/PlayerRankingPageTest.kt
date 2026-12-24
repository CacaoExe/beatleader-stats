package io.github.nahaichukplaton.blstats.core.data.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerRankingPageTest {
    private fun pageCount(total: Int) = PlayerRankingPage(emptyList(), total).pageCount

    @Test
    fun `the last page may be incomplete`() {
        assertEquals(1, pageCount(50))
        assertEquals(2, pageCount(51))
        assertEquals(6_687, pageCount(334_323))
    }

    @Test
    fun `an empty ranking still has one page`() {
        assertEquals(1, pageCount(0))
    }
}
