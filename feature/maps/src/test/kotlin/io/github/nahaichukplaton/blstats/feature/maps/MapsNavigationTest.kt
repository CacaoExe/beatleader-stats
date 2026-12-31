package io.github.nahaichukplaton.blstats.feature.maps

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.model.MapListSection
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.events.EventDestination
import io.github.nahaichukplaton.blstats.feature.maps.events.EventsDestination
import io.github.nahaichukplaton.blstats.feature.maps.events.MaxDescriptionLength
import io.github.nahaichukplaton.blstats.feature.maps.events.navigateToEvent
import io.github.nahaichukplaton.blstats.feature.maps.events.navigateToEvents
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapsDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.mapListSection
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMap
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMapList
import io.github.nahaichukplaton.blstats.feature.maps.navigation.navigateToMaps
import io.github.nahaichukplaton.blstats.feature.maps.playlists.PlaylistsDestination
import io.github.nahaichukplaton.blstats.feature.maps.playlists.navigateToPlaylists
import io.github.nahaichukplaton.blstats.feature.maps.trending.TrendingDestination
import io.github.nahaichukplaton.blstats.feature.maps.trending.navigateToTrending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Переходы раздела без экранов: им нужен Hilt. */
@RunWith(RobolectricTestRunner::class)
class MapsNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    @Before
    fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = Start) {
                composable(Start) {}
                composable<MapsDestination> {}
                composable<MapListDestination> {}
                composable<MapDestination> {}
                composable<TrendingDestination> {}
                composable<PlaylistsDestination> {}
                composable<EventsDestination> {}
                composable<EventDestination> {}
            }
        }
    }

    private fun current(): NavBackStackEntry = checkNotNull(navController.currentBackStackEntry)

    @Test
    fun `a double tap opens a screen once`() {
        val opens = listOf<NavHostController.() -> Unit>(
            { navigateToMaps() },
            { navigateToMapList(MapListSection.Ranked) },
            { navigateToMap(SampleData.beatMaps.first()) },
            { navigateToTrending() },
            { navigateToPlaylists() },
            { navigateToEvents() },
            { navigateToEvent(SampleData.events.first()) },
        )
        opens.forEach { open ->
            composeRule.runOnIdle {
                navController.open()
                navController.open()
            }
            composeRule.runOnIdle {
                navController.popBackStack()
                assertEquals(Start, current().destination.route)
            }
        }
    }

    @Test
    fun `the list knows its section`() {
        composeRule.runOnIdle {
            assertNull(current().mapListSection())
            navController.navigateToMapList(MapListSection.Curated)
        }

        composeRule.runOnIdle {
            assertEquals(MapListSection.Curated, current().mapListSection())
            assertEquals(MapListSection.Curated.name, current().savedStateHandle[MapListDestination.ARG_SECTION])
        }
    }

    @Test
    fun `any name reaches the map page unchanged`() {
        val sample = SampleData.beatMaps.first()
        val odd = sample.copy(
            info = sample.info.copy(
                name = "50% off / what? #1 & \"more\" 春",
                author = "",
                mapper = "a/b?c=d",
                coverUrl = "https://cdn.example.com/a b.jpg?x=1&y=2",
            ),
        )
        composeRule.runOnIdle { navController.navigateToMap(odd) }

        composeRule.runOnIdle {
            assertEquals(MapDestination(odd), current().toRoute<MapDestination>())
            navController.popBackStack()
            navController.navigateToMap(sample.copy(info = sample.info.copy(coverUrl = null)))
        }
        composeRule.runOnIdle { assertNull(current().toRoute<MapDestination>().coverUrl) }
    }

    @Test
    fun `any event reaches its page unchanged`() {
        val sample = SampleData.events.first()
        val odd = sample.copy(
            name = "50% off / what? #1 & \"more\" 春",
            scoreUnit = EventScoreUnit.Points,
            description = "Line one\n\n+1 a/b?c=d&e=f 100% \uD83C\uDF89 {id}",
            imageUrl = "https://cdn.example.com/a b.jpg?x=1&y=2",
        )
        val longest = odd.copy(description = "春".repeat(MaxDescriptionLength))
        val bare = sample.copy(description = "", imageUrl = null, endsAt = null, playlistId = null)
        listOf(odd, longest, bare).forEach { event ->
            composeRule.runOnIdle { navController.navigateToEvent(event) }
            composeRule.runOnIdle {
                assertEquals(EventDestination(event), current().toRoute<EventDestination>())
                navController.popBackStack()
            }
        }
    }

    private companion object {
        const val Start = "start"
    }
}
