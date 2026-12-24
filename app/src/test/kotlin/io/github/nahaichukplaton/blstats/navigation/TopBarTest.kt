package io.github.nahaichukplaton.blstats.navigation

import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.feature.clans.navigation.GlobalMapDestination
import io.github.nahaichukplaton.blstats.feature.highlights.navigation.HighlightDestination
import io.github.nahaichukplaton.blstats.feature.notifications.NotificationsDestination
import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.scores.navigation.ScoreDetailsDestination
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.reflect.KClass

class TopBarTest {
    private fun topBar(route: KClass<*>, openedByMyProfileTab: Boolean = false) =
        topBarFor(isCurrent = { it == route }, openedByMyProfileTab = openedByMyProfileTab)

    @Test
    fun `home has the app name and the settings action`() {
        assertEquals(
            TopBar.Title(R.string.app_name, showBack = false, showSettings = true),
            topBar(HomeDestination::class),
        )
    }

    @Test
    fun `my profile has its title and the settings action`() {
        assertEquals(
            TopBar.Title(R.string.nav_my_profile, showBack = false, showSettings = true),
            topBar(MyProfileDestination::class),
        )
    }

    @Test
    fun `pinned profile inside my profile tab has the settings action instead of the back arrow`() {
        assertEquals(
            TopBar.Title(R.string.screen_profile, showBack = false, showSettings = true),
            topBar(ProfileDestination::class, openedByMyProfileTab = true),
        )
    }

    @Test
    fun `profile opened from elsewhere has the back arrow only`() {
        assertEquals(
            TopBar.Title(R.string.screen_profile, showBack = true, showSettings = false),
            topBar(ProfileDestination::class, openedByMyProfileTab = false),
        )
    }

    @Test
    fun `settings has the back arrow and no settings action`() {
        assertEquals(
            TopBar.Title(R.string.screen_settings, showBack = true, showSettings = false),
            topBar(SettingsDestination::class),
        )
    }

    @Test
    fun `compare, leaderboard, follows and followed activity have the back arrow and the settings action`() {
        listOf(
            CompareDestination::class,
            LeaderboardDestination::class,
            FollowsDestination::class,
            FollowedActivityDestination::class,
        ).forEach { route ->
            val bar = checkNotNull(topBar(route)) { route.simpleName.orEmpty() }
            assertEquals(true, bar.showBack, route.simpleName)
            assertEquals(true, bar.showSettings, route.simpleName)
        }
    }

    @Test
    fun `global map has its title and only the back arrow`() {
        assertEquals(
            TopBar.Title(R.string.screen_global_map, showBack = true, showSettings = false),
            topBar(GlobalMapDestination::class),
        )
    }

    @Test
    fun `other inner screens have the back arrow and no settings action`() {
        listOf(
            ScoreDetailsDestination::class,
            HighlightDestination::class,
            ComparePickDestination::class,
            ProfileDestination::class,
            SettingsDestination::class,
        ).forEach { route ->
            val bar = checkNotNull(topBar(route)) { route.simpleName.orEmpty() }
            assertEquals(true, bar.showBack, route.simpleName)
            assertEquals(false, bar.showSettings, route.simpleName)
        }
    }

    @Test
    fun `unknown route has no top bar`() {
        assertNull(topBar(String::class))
    }

    @Test
    fun `the bell stands wherever the settings gear does`() {
        listOf(
            HomeDestination::class,
            MyProfileDestination::class,
            CompareDestination::class,
            LeaderboardDestination::class,
        ).forEach { route ->
            assertEquals(true, checkNotNull(topBar(route)).showNotifications, route.simpleName)
        }
        val pinnedProfile = checkNotNull(topBar(ProfileDestination::class, openedByMyProfileTab = true))
        assertEquals(true, pinnedProfile.showNotifications)
    }

    @Test
    fun `screens without the gear have no bell`() {
        listOf(ScoreDetailsDestination::class, SettingsDestination::class).forEach { route ->
            assertEquals(false, checkNotNull(topBar(route)).showNotifications, route.simpleName)
        }
    }

    @Test
    fun `notifications screen has the back arrow and neither the bell nor the gear`() {
        assertEquals(
            TopBar.Title(R.string.screen_notifications, showBack = true, showSettings = false, showClearAll = true),
            topBar(NotificationsDestination::class),
        )
        assertEquals(false, checkNotNull(topBar(NotificationsDestination::class)).showNotifications)
    }

    @Test
    fun `only the notifications screen has the clear all action`() {
        InnerScreen.entries.forEach { screen ->
            val bar = checkNotNull(topBar(screen.route)) { screen.name }
            assertEquals(screen == InnerScreen.Notifications, bar.showClearAll, screen.name)
        }
        assertEquals(false, checkNotNull(topBar(HomeDestination::class)).showClearAll)
    }
}
