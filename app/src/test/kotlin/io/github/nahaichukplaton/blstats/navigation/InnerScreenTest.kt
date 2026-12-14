package io.github.nahaichukplaton.blstats.navigation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InnerScreenTest {
    @Test
    fun `tab roots are not inner screens`() {
        assertNull(innerScreen { it == HomeDestination::class })
        assertNull(innerScreen { it == MyProfileDestination::class })
    }

    @Test
    fun `every inner screen has its own route and title`() {
        val screens = InnerScreen.entries
        assertEquals(screens.size, screens.map { it.route }.toSet().size)
        assertEquals(screens.size, screens.map { it.titleRes }.toSet().size)
    }

    @Test
    fun `inner screens show the back arrow`() {
        InnerScreen.entries.forEach { screen ->
            assertTrue(showsBackArrow(screen, openedByMyProfileTab = false), screen.name)
        }
    }

    @Test
    fun `pinned profile is the content of its tab and has nowhere to go back to`() {
        assertFalse(showsBackArrow(InnerScreen.Profile, openedByMyProfileTab = true))
    }
}
