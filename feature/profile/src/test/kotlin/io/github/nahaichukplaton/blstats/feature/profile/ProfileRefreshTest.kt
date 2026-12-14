package io.github.nahaichukplaton.blstats.feature.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProfileRefreshTest {
    @Test
    fun `refresh asks the view model and the section to reload`() {
        val events = mutableListOf<ProfileEvent>()
        var refreshed = false
        val section = ProfileSection(refresh = { refreshed = true }, items = {})

        refreshProfile(onEvent = { events += it }, section = section)

        assertEquals(listOf<ProfileEvent>(ProfileEvent.Refresh), events)
        assertTrue(refreshed)
    }
}
