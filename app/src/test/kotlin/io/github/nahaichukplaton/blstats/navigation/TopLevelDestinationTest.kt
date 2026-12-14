package io.github.nahaichukplaton.blstats.navigation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TopLevelDestinationTest {
    @Test
    fun `every tab has its own route, label and icon`() {
        val tabs = TopLevelDestination.entries
        assertEquals(tabs.size, tabs.map { it.route }.toSet().size)
        assertEquals(tabs.size, tabs.map { it.labelRes }.toSet().size)
        assertEquals(tabs.size, tabs.map { it.iconRes }.toSet().size)
    }

    @Test
    fun `home is selected when no other tab is on the back stack`() {
        assertEquals(TopLevelDestination.Home, selectedTab { it == TopLevelDestination.Home })
    }

    @Test
    fun `my profile is selected when it is on the back stack above home`() {
        val onStack = setOf(TopLevelDestination.Home, TopLevelDestination.MyProfile)

        assertEquals(TopLevelDestination.MyProfile, selectedTab { it in onStack })
    }

    @Test
    fun `my profile tab is reopened from scratch so that it follows the pinned player`() {
        assertFalse(TopLevelDestination.MyProfile.restoresState)
        assertTrue(TopLevelDestination.Home.restoresState)
    }

    @Test
    fun `tapping home while on home pops to its root`() {
        val click = tabClick(selected = TopLevelDestination.Home, tapped = TopLevelDestination.Home)

        assertEquals(TabClick.PopToRoot, click)
    }

    @Test
    fun `other taps switch the tab`() {
        assertEquals(
            TabClick.Switch,
            tabClick(selected = TopLevelDestination.MyProfile, tapped = TopLevelDestination.MyProfile),
        )
        assertEquals(
            TabClick.Switch,
            tabClick(selected = TopLevelDestination.MyProfile, tapped = TopLevelDestination.Home),
        )
        assertEquals(
            TabClick.Switch,
            tabClick(selected = TopLevelDestination.Home, tapped = TopLevelDestination.MyProfile),
        )
    }
}
